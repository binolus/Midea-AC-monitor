package main

import (
	"context"
	"embed"
	"encoding/json"
	"flag"
	"io/fs"
	"log"
	"net/http"
	"os"
	"os/signal"
	"path/filepath"
	"sync"
	"syscall"
	"time"

	"midea-monitor/midea"
	"midea-monitor/store"
)

//go:embed web/*
var webFS embed.FS

type Config struct {
	IP              string  `json:"ip"`
	Port            int     `json:"port"`
	ID              uint64  `json:"id"`
	SN              string  `json:"sn"`
	Name            string  `json:"name"`
	Version         int     `json:"version"`
	Token           string  `json:"token"`
	Key             string  `json:"key"`
	Listen          string  `json:"listen"`
	TariffIDR       float64 `json:"tariff_idr"`
	PollIntervalSec int     `json:"poll_interval_sec"`
	BeepOn          bool    `json:"beep_on"`
	DataDir         string  `json:"data_dir"`
	LivePath        string  `json:"live_path"`
	AntiBego        bool    `json:"anti_bego"`
	AntiOvercool    bool    `json:"anti_overcool"`
}

type autoRuntime struct {
	mu               sync.Mutex
	stuckSince       time.Time
	overcoolSince    time.Time
	boostActive      bool
	boostStartedAt   time.Time
	guardActive      bool
	guardSavedTarget float64
	guardAppliedTemp float64
	guardStartedAt   time.Time
	cooldownUntil    time.Time
	lastActionAt     int64
	note             string
}

type App struct {
	cfgMu   sync.RWMutex
	cfgPath string
	cfg     Config
	client  *midea.Client
	store   *store.Store
	auto    autoRuntime

	sensorMu             sync.RWMutex
	followMeTemp         float64
	followMeHumidity     float64
	followMeAt           int64
	followMeManualOff    bool
	followMeSensorOnline bool
	followMeBattery      float64
	followMeSeenAgo      int64
}

func loadConfig(path string) (Config, error) {
	raw, err := os.ReadFile(path)
	if err != nil {
		return Config{}, err
	}
	var cfg Config
	if err := json.Unmarshal(raw, &cfg); err != nil {
		return Config{}, err
	}
	if cfg.Port == 0 {
		cfg.Port = 6444
	}
	if cfg.Listen == "" {
		cfg.Listen = ":14123"
	}
	if cfg.TariffIDR <= 0 {
		cfg.TariffIDR = 1444.70
	}
	if cfg.PollIntervalSec < 5 {
		cfg.PollIntervalSec = 10
	}
	if cfg.DataDir == "" {
		cfg.DataDir = filepath.Dir(path)
	}
	if cfg.LivePath == "" {
		cfg.LivePath = filepath.Join(os.TempDir(), "midea-monitor-live.json")
	}
	return cfg, nil
}

func (a *App) saveConfigLocked() error {
	b, err := json.MarshalIndent(a.cfg, "", "  ")
	if err != nil {
		return err
	}
	tmp := a.cfgPath + ".tmp"
	if err := os.WriteFile(tmp, b, 0o600); err != nil {
		return err
	}
	return os.Rename(tmp, a.cfgPath)
}

func (a *App) pollOnce() {
	prev, online := a.store.CurrentState()
	var prevPtr *midea.ACState
	if online {
		prevPtr = &prev
	}
	st, err := a.client.PollAll(prevPtr)
	if err != nil {
		log.Printf("[poll] error: %v", err)
		a.store.RecordError(err)
		return
	}
	now := time.Now()
	a.store.RecordState(st, now)
	a.evaluateAutomation(st, now)
}

func (a *App) snapshot() store.StatusSnapshot {
	a.cfgMu.RLock()
	cfg := a.cfg
	a.cfgMu.RUnlock()
	snap := a.store.Snapshot(cfg.TariffIDR, cfg.BeepOn, cfg.Name, cfg.IP, cfg.SN)

	a.sensorMu.RLock()
	snap.FollowMeTemp = a.followMeTemp
	snap.FollowMeHumidity = a.followMeHumidity
	snap.FollowMeUpdatedAt = a.followMeAt
	snap.FollowMeManualOff = a.followMeManualOff
	snap.FollowMeSensorOnline = a.followMeSensorOnline
	snap.FollowMeBattery = a.followMeBattery
	snap.FollowMeSeenAgo = a.followMeSeenAgo
	snap.FollowMeEspOnline = a.followMeAt > 0 && time.Now().Unix()-a.followMeAt < 180
	a.sensorMu.RUnlock()

	a.auto.mu.Lock()
	act := ""
	note := a.auto.note
	saved := 0.0
	if a.auto.boostActive {
		act = "boost"
	} else if a.auto.guardActive {
		act = "guard"
		saved = a.auto.guardSavedTarget
	}
	if note == "" {
		if cfg.AntiBego || cfg.AntiOvercool {
			note = "Siaga memantau suhu dan frekuensi kompresor"
		} else {
			note = "Nonaktif (kontrol manual sepenuhnya)"
		}
	}
	snap.Automation = store.AutomationStatus{
		AntiBego:     cfg.AntiBego,
		AntiOvercool: cfg.AntiOvercool,
		ActiveAction: act,
		Note:         note,
		SavedTarget:  saved,
		LastActionAt: a.auto.lastActionAt,
	}
	a.auto.mu.Unlock()
	return snap
}

func (a *App) clearAutoOverrides(reason string) {
	a.auto.mu.Lock()
	defer a.auto.mu.Unlock()
	a.auto.stuckSince = time.Time{}
	a.auto.overcoolSince = time.Time{}
	a.auto.boostActive = false
	a.auto.guardActive = false
	a.auto.guardSavedTarget = 0
	a.auto.guardAppliedTemp = 0
	a.auto.cooldownUntil = time.Now().Add(3 * time.Minute)
	if reason != "" {
		a.auto.note = reason
	}
}

func (a *App) evaluateAutomation(st midea.ACState, now time.Time) {
	a.cfgMu.RLock()
	antiBego := a.cfg.AntiBego
	antiOvercool := a.cfg.AntiOvercool
	a.cfgMu.RUnlock()

	if !antiBego && !antiOvercool {
		return
	}

	if !st.Power || st.Mode != 2 {
		a.auto.mu.Lock()
		a.auto.stuckSince = time.Time{}
		a.auto.overcoolSince = time.Time{}
		a.auto.boostActive = false
		a.auto.guardActive = false
		a.auto.note = "Siaga (aktif hanya di mode Cool saat AC menyala)"
		a.auto.mu.Unlock()
		return
	}

	var actionReq *midea.ControlRequest
	var logMsg string

	a.auto.mu.Lock()

	// 1. Active Anti-Bego boost completion
	if a.auto.boostActive {
		elapsed := now.Sub(a.auto.boostStartedAt)
		if !antiBego || !st.Turbo || st.IndoorTemp <= st.TargetTemp || elapsed >= 15*time.Minute {
			a.auto.boostActive = false
			a.auto.stuckSince = time.Time{}
			a.auto.cooldownUntil = now.Add(10 * time.Minute)
			a.auto.lastActionAt = now.Unix()
			if st.Turbo {
				off := false
				actionReq = &midea.ControlRequest{Turbo: &off}
				logMsg = "[auto] Anti-Bego selesai, matikan Turbo kembali ke normal"
				a.auto.note = "Boost selesai, kembali ke mode normal (jeda 10 mnt)"
			} else {
				a.auto.note = "Siaga memantau suhu dan frekuensi kompresor"
			}
		} else {
			rem := int((15*time.Minute - elapsed).Minutes()) + 1
			a.auto.note = "Anti-Bego aktif: Turbo nyala dorong kompresor (maks " + itoa(rem) + " mnt lagi)"
		}
	}

	// 2. Active Anti-Overcool guard restore
	if actionReq == nil && a.auto.guardActive {
		if !antiOvercool || (a.auto.guardAppliedTemp > 0 && st.TargetTemp != a.auto.guardAppliedTemp) {
			a.auto.guardActive = false
			a.auto.overcoolSince = time.Time{}
			a.auto.note = "Anti-Overcool berhenti mengikuti perubahan target manual"
		} else {
			elapsed := now.Sub(a.auto.guardStartedAt)
			if (st.IndoorTemp >= a.auto.guardSavedTarget+0.5 && elapsed >= 3*time.Minute) || elapsed >= 30*time.Minute {
				restore := a.auto.guardSavedTarget
				a.auto.guardActive = false
				a.auto.overcoolSince = time.Time{}
				a.auto.cooldownUntil = now.Add(10 * time.Minute)
				a.auto.lastActionAt = now.Unix()
				actionReq = &midea.ControlRequest{TargetTemp: &restore}
				logMsg = "[auto] Anti-Overcool selesai, kembalikan target suhu asli"
				a.auto.note = "Target dikembalikan ke setelan asli (jeda 10 mnt)"
			} else {
				a.auto.note = "Anti-Overcool aktif: target digeser +1 °C sementara agar kompresor cut-off"
			}
		}
	}

	// 3. New triggers if idle and outside cooldown
	if actionReq == nil && !a.auto.boostActive && !a.auto.guardActive {
		if now.Before(a.auto.cooldownUntil) {
			rem := int(a.auto.cooldownUntil.Sub(now).Minutes()) + 1
			a.auto.note = "Siaga (jeda keamanan " + itoa(rem) + " mnt)"
		} else {
			delta := st.IndoorTemp - st.TargetTemp

			// Anti-Bego: T1 > Target + 1.0 C (strictly above +1 C) for 4 min while compressor <= 35 Hz
			if antiBego && delta > 1.0 && st.CompressorFreq > 0 && st.CompressorFreq <= 35 && !st.Turbo {
				if a.auto.stuckSince.IsZero() {
					a.auto.stuckSince = now
				}
				dur := now.Sub(a.auto.stuckSince)
				if dur >= 4*time.Minute {
					on := true
					actionReq = &midea.ControlRequest{Turbo: &on}
					a.auto.boostActive = true
					a.auto.boostStartedAt = now
					a.auto.lastActionAt = now.Unix()
					logMsg = "[auto] Anti-Bego aktif: suhu tertahan di atas target & kompresor <= 35 Hz, nyalakan Turbo"
					a.auto.note = "Anti-Bego aktif: menyalakan Turbo sementara"
				} else {
					remSec := int((4*time.Minute - dur).Seconds())
					if remSec < 1 {
						remSec = 1
					}
					a.auto.note = "Anti-Bego mengamati kompresor tertahan (" + itoa(remSec/60) + "m " + itoa(remSec%60) + "d sebelum Turbo)"
				}
			} else {
				a.auto.stuckSince = time.Time{}
			}

			// Anti-Overcool: compressor at floor 1..19 Hz while T1 <= Target - 0.5 C for 5 min
			if actionReq == nil && antiOvercool && delta <= -0.5 && st.CompressorFreq > 0 && st.CompressorFreq <= 19 && st.TargetTemp < 29.0 {
				if a.auto.overcoolSince.IsZero() {
					a.auto.overcoolSince = now
				}
				dur := now.Sub(a.auto.overcoolSince)
				if dur >= 5*time.Minute {
					nextTarget := st.TargetTemp + 1.0
					if nextTarget > 30.0 {
						nextTarget = 30.0
					}
					a.auto.guardActive = true
					a.auto.guardSavedTarget = st.TargetTemp
					a.auto.guardAppliedTemp = nextTarget
					a.auto.guardStartedAt = now
					a.auto.lastActionAt = now.Unix()
					actionReq = &midea.ControlRequest{TargetTemp: &nextTarget}
					logMsg = "[auto] Anti-Overcool aktif: kompresor mentok bawah & kamar dingin, geser target +1 C"
					a.auto.note = "Anti-Overcool aktif: target digeser +1 °C sementara"
				} else {
					rem := int((5*time.Minute - dur).Minutes()) + 1
					a.auto.note = "Anti-Overcool mengamati batas bawah inverter (" + itoa(rem) + " mnt)"
				}
			} else if actionReq == nil {
				a.auto.overcoolSince = time.Time{}
				if a.auto.stuckSince.IsZero() {
					a.auto.note = "Siaga memantau suhu dan frekuensi kompresor"
				}
			}
		}
	}

	a.auto.mu.Unlock()

	if actionReq != nil {
		log.Println(logMsg)
		silent := false
		actionReq.BeepOn = &silent
		if updated, err := a.client.ApplyControl(st, *actionReq, false); err != nil {
			log.Printf("[auto] gagal kirim perintah otomatis: %v", err)
		} else {
			a.store.RecordState(updated, time.Now())
		}
	}
}

func itoa(v int) string {
	if v <= 0 {
		return "0"
	}
	var buf [12]byte
	i := len(buf)
	for v > 0 {
		i--
		buf[i] = byte('0' + v%10)
		v /= 10
	}
	return string(buf[i:])
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}

func (a *App) handleStatus(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodGet {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	writeJSON(w, http.StatusOK, a.snapshot())
}

func (a *App) handleHistory(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodGet {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	a.cfgMu.RLock()
	tariff := a.cfg.TariffIDR
	a.cfgMu.RUnlock()
	writeJSON(w, http.StatusOK, a.store.History(tariff))
}

func (a *App) handleRefresh(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	a.pollOnce()
	writeJSON(w, http.StatusOK, a.snapshot())
}

func (a *App) handleControl(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	var req midea.ControlRequest
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json payload"})
		return
	}
	cur, online := a.store.CurrentState()
	if !online {
		st, err := a.client.PollAll(nil)
		if err != nil {
			a.store.RecordError(err)
			writeJSON(w, http.StatusBadGateway, map[string]string{"error": "AC tidak terjangkau: " + err.Error()})
			return
		}
		cur = st
	}

	a.cfgMu.RLock()
	defaultBeep := a.cfg.BeepOn
	a.cfgMu.RUnlock()

	updated, err := a.client.ApplyControl(cur, req, defaultBeep)
	if err != nil {
		a.store.RecordError(err)
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "Gagal kirim perintah ke AC: " + err.Error()})
		return
	}
	a.clearAutoOverrides("Jeda singkat setelah kontrol manual")
	a.store.RecordState(updated, time.Now())
	writeJSON(w, http.StatusOK, a.snapshot())
}

func (a *App) handleDisplay(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	cur, _ := a.store.CurrentState()
	a.cfgMu.RLock()
	beep := a.cfg.BeepOn
	a.cfgMu.RUnlock()

	updated, err := a.client.ToggleDisplay(cur, beep)
	if err != nil {
		a.store.RecordError(err)
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "Gagal ubah layar LED: " + err.Error()})
		return
	}
	a.store.RecordState(updated, time.Now())
	writeJSON(w, http.StatusOK, a.snapshot())
}

func (a *App) handleTimer(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	var body struct {
		Minutes int `json:"minutes"`
	}
	if err := json.NewDecoder(r.Body).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "format timer tidak valid"})
		return
	}
	if body.Minutes < 0 || body.Minutes > 720 {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "timer harus antara 0 hingga 720 menit (12 jam)"})
		return
	}
	a.store.SetTimerOff(body.Minutes)
	writeJSON(w, http.StatusOK, a.snapshot())
}

func (a *App) handleAutomation(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	var body struct {
		AntiBego     *bool `json:"anti_bego,omitempty"`
		AntiOvercool *bool `json:"anti_overcool,omitempty"`
	}
	if err := json.NewDecoder(r.Body).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "format otomasi tidak valid"})
		return
	}

	a.cfgMu.Lock()
	if body.AntiBego != nil {
		a.cfg.AntiBego = *body.AntiBego
	}
	if body.AntiOvercool != nil {
		a.cfg.AntiOvercool = *body.AntiOvercool
	}
	antiBego := a.cfg.AntiBego
	antiOvercool := a.cfg.AntiOvercool
	err := a.saveConfigLocked()
	a.cfgMu.Unlock()

	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "gagal simpan otomasi: " + err.Error()})
		return
	}

	a.auto.mu.Lock()
	if !antiBego {
		a.auto.stuckSince = time.Time{}
		a.auto.boostActive = false
	}
	if !antiOvercool {
		a.auto.overcoolSince = time.Time{}
		a.auto.guardActive = false
	}
	if !antiBego && !antiOvercool {
		a.auto.note = "Nonaktif (kontrol manual sepenuhnya)"
	} else {
		a.auto.cooldownUntil = time.Time{}
		a.auto.note = "Siaga memantau suhu dan frekuensi kompresor"
	}
	a.auto.mu.Unlock()

	writeJSON(w, http.StatusOK, a.snapshot())
}

type followMeBody struct {
	Enabled      *bool    `json:"enabled,omitempty"`
	Temp         *float64 `json:"temp,omitempty"`
	Humidity     *float64 `json:"humidity,omitempty"`
	Manual       *bool    `json:"manual,omitempty"`
	SensorOnline *bool    `json:"sensor_online,omitempty"`
	Battery      *float64 `json:"battery,omitempty"`
	SeenAgo      *int64   `json:"seen_seconds_ago,omitempty"`
}

func (a *App) recordFollowMeTelemetry(body followMeBody, withTemp bool) {
	a.sensorMu.Lock()
	defer a.sensorMu.Unlock()
	if body.SensorOnline != nil || body.Battery != nil || body.SeenAgo != nil {
		a.followMeAt = time.Now().Unix()
	}
	if body.SensorOnline != nil {
		a.followMeSensorOnline = *body.SensorOnline
	}
	if body.Battery != nil {
		a.followMeBattery = *body.Battery
	}
	if body.SeenAgo != nil {
		a.followMeSeenAgo = *body.SeenAgo
	}
	if withTemp {
		a.followMeTemp = *body.Temp
		a.followMeHumidity = 0
		if body.Humidity != nil {
			a.followMeHumidity = *body.Humidity
		}
	}
}

func (a *App) applyFollowMeOff(cur midea.ACState, markManual bool) (midea.ACState, error) {
	off := false
	silent := false
	updated, err := a.client.ApplyControl(cur, midea.ControlRequest{FollowMe: &off, BeepOn: &silent}, false)
	if err != nil {
		return cur, err
	}
	a.store.RecordState(updated, time.Now())
	if markManual {
		a.sensorMu.Lock()
		a.followMeManualOff = true
		a.sensorMu.Unlock()
	}
	return updated, nil
}

func (a *App) handleFollowMe(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	var body followMeBody
	if err := json.NewDecoder(r.Body).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "format follow-me tidak valid"})
		return
	}

	cur, _ := a.store.CurrentState()
	if body.Enabled != nil && !*body.Enabled {
		if _, err := a.applyFollowMeOff(cur, true); err != nil {
			writeJSON(w, http.StatusBadGateway, map[string]string{"error": "gagal matikan Follow-Me: " + err.Error()})
			return
		}
		writeJSON(w, http.StatusOK, a.snapshot())
		return
	}

	if body.SensorOnline != nil && !*body.SensorOnline {
		a.recordFollowMeTelemetry(body, false)
		a.sensorMu.Lock()
		manualOff := a.followMeManualOff
		a.sensorMu.Unlock()
		if !manualOff && cur.FollowMe {
			if _, err := a.applyFollowMeOff(cur, false); err != nil {
				writeJSON(w, http.StatusBadGateway, map[string]string{"error": "gagal matikan Follow-Me otomatis: " + err.Error()})
				return
			}
		}
		writeJSON(w, http.StatusOK, a.snapshot())
		return
	}

	if body.Temp == nil {
		a.recordFollowMeTelemetry(body, false)
		writeJSON(w, http.StatusOK, a.snapshot())
		return
	}

	if *body.Temp < 5 || *body.Temp > 45 {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "suhu temp harus antara 5 sampai 45 derajat C"})
		return
	}

	if body.Humidity != nil && (*body.Humidity < 0 || *body.Humidity > 100) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "kelembaban humidity harus antara 0 sampai 100 persen"})
		return
	}

	a.sensorMu.Lock()
	if body.Manual != nil && *body.Manual {
		a.followMeManualOff = false
	}
	manualOff := a.followMeManualOff
	a.sensorMu.Unlock()
	if manualOff {
		a.recordFollowMeTelemetry(body, true)
		writeJSON(w, http.StatusOK, a.snapshot())
		return
	}

	if !cur.FollowMe {
		on := true
		silent := false
		if updated, err := a.client.ApplyControl(cur, midea.ControlRequest{FollowMe: &on, BeepOn: &silent}, false); err == nil {
			cur = updated
		}
	}

	updated, err := a.client.SendFollowMe(cur, *body.Temp)
	if err != nil {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "gagal kirim suhu Follow-Me: " + err.Error()})
		return
	}
	a.store.RecordState(updated, time.Now())
	a.recordFollowMeTelemetry(body, true)
	writeJSON(w, http.StatusOK, a.snapshot())
}

func (a *App) handleSettings(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		return
	}
	var body struct {
		TariffIDR *float64 `json:"tariff_idr,omitempty"`
		BeepOn    *bool    `json:"beep_on,omitempty"`
	}
	if err := json.NewDecoder(r.Body).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "format pengaturan tidak valid"})
		return
	}

	a.cfgMu.Lock()
	if body.TariffIDR != nil {
		if *body.TariffIDR < 100 || *body.TariffIDR > 20000 {
			a.cfgMu.Unlock()
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "tarif harus antara Rp 100 hingga Rp 20.000 per kWh"})
			return
		}
		a.cfg.TariffIDR = *body.TariffIDR
	}
	if body.BeepOn != nil {
		a.cfg.BeepOn = *body.BeepOn
	}
	err := a.saveConfigLocked()
	a.cfgMu.Unlock()

	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "gagal simpan config: " + err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, a.snapshot())
}

func main() {
	cfgPath := flag.String("config", "config.json", "Path to config.json")
	flag.Parse()

	cfg, err := loadConfig(*cfgPath)
	if err != nil {
		log.Fatalf("Gagal baca config %s: %v", *cfgPath, err)
	}

	client, err := midea.NewClient(cfg.IP, cfg.Port, cfg.ID, cfg.Token, cfg.Key)
	if err != nil {
		log.Fatalf("Gagal inisialisasi Midea client: %v", err)
	}

	st := store.New(cfg.DataDir, cfg.LivePath, 1440)
	app := &App{
		cfgPath: *cfgPath,
		cfg:     cfg,
		client:  client,
		store:   st,
	}

	// Initial poll on startup + auto-off timer watcher
	go func() {
		app.pollOnce()
		ticker := time.NewTicker(time.Duration(cfg.PollIntervalSec) * time.Second)
		defer ticker.Stop()
		for range ticker.C {
			if app.store.CheckTimerDue(time.Now()) {
				log.Println("[timer] Timer mati otomatis tercapai, mematikan AC...")
				cur, _ := app.store.CurrentState()
				off := false
				app.cfgMu.RLock()
				beep := app.cfg.BeepOn
				app.cfgMu.RUnlock()
				if updated, err := app.client.ApplyControl(cur, midea.ControlRequest{Power: &off}, beep); err != nil {
					log.Printf("[timer] gagal matikan AC: %v", err)
				} else {
					app.store.RecordState(updated, time.Now())
					continue
				}
			}
			app.pollOnce()
		}
	}()

	mux := http.NewServeMux()
	mux.HandleFunc("/api/status", app.handleStatus)
	mux.HandleFunc("/api/history", app.handleHistory)
	mux.HandleFunc("/api/refresh", app.handleRefresh)
	mux.HandleFunc("/api/control", app.handleControl)
	mux.HandleFunc("/api/display", app.handleDisplay)
	mux.HandleFunc("/api/timer", app.handleTimer)
	mux.HandleFunc("/api/automation", app.handleAutomation)
	mux.HandleFunc("/api/follow-me", app.handleFollowMe)
	mux.HandleFunc("/api/settings", app.handleSettings)

	subFS, err := fs.Sub(webFS, "web")
	if err != nil {
		log.Fatalf("embed web fs: %v", err)
	}
	mux.HandleFunc("/favicon.ico", func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusNoContent)
	})
	fileServer := http.FileServer(http.FS(subFS))
	mux.Handle("/", fileServer)

	srv := &http.Server{
		Addr:              cfg.Listen,
		Handler:           mux,
		ReadHeaderTimeout: 5 * time.Second,
	}

	go func() {
		log.Printf("Midea AC Monitor aktif di http://0.0.0.0%s (target AC %s:%d)", cfg.Listen, cfg.IP, cfg.Port)
		if err := srv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			log.Fatalf("HTTP server error: %v", err)
		}
	}()

	sigCh := make(chan os.Signal, 1)
	signal.Notify(sigCh, syscall.SIGINT, syscall.SIGTERM)
	<-sigCh
	log.Println("Menutup server dan menyimpan histori...")
	_ = app.store.Flush()
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	_ = srv.Shutdown(ctx)
}
