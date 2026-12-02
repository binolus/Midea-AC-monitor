package store

import (
	"encoding/json"
	"math"
	"os"
	"path/filepath"
	"sort"
	"sync"
	"time"

	"midea-monitor/midea"
)

var wibLoc = time.FixedZone("WIB", 7*3600)

// Sample is a single in-memory telemetry point for the live chart.
type Sample struct {
	TS              int64    `json:"ts"`
	Power           bool     `json:"power"`
	IndoorTemp      float64  `json:"indoor_temp"`
	OutdoorTemp     float64  `json:"outdoor_temp"`
	TargetTemp      float64  `json:"target_temp"`
	IndoorCoilTemp  float64  `json:"indoor_coil_temp"`
	OutdoorCoilTemp float64  `json:"outdoor_coil_temp"`
	CompressorFreq  int      `json:"compressor_freq"`
	IndoorFanRPM    int      `json:"indoor_fan_rpm"`
	TotalEnergyKWh  float64  `json:"total_energy_kwh"`
	EstimatedWatt   *float64 `json:"estimated_watt"`
}

// DayRecord tracks energy per calendar day (WIB) persisted to disk.
type DayRecord struct {
	Date     string      `json:"date"`
	StartKWh float64     `json:"start_kwh"`
	EndKWh   float64     `json:"end_kwh"`
	UsedKWh  float64     `json:"used_kwh"`
	Hours    [24]float64 `json:"hours"`
}

type persistedHistory struct {
	Days map[string]*DayRecord `json:"days"`
}

// Diagnosis explains real-time inverter/thermostat behavior from live sensors and recent trend.
type Diagnosis struct {
	Code          string  `json:"code"` // "standby" | "fan_only" | "cutoff" | "overcool" | "throttled" | "heavy_cool" | "cooling" | "holding" | "coil_weak"
	Tone          string  `json:"tone"` // "neutral" | "cool" | "warn"
	Title         string  `json:"title"`
	Summary       string  `json:"summary"`
	Hint          string  `json:"hint"`
	DeltaTarget   float64 `json:"delta_target"`  // T1 - Target
	DeltaCoil     float64 `json:"delta_coil"`    // T1 - T2
	DeltaOutdoor  float64 `json:"delta_outdoor"` // T3 - T4
	TrendLabel    string  `json:"trend_label"`   // "Turun" | "Naik" | "Stabil" | "Mengamati"
	TrendDelta10m float64 `json:"trend_delta_10m"`
	CoilHealth    string  `json:"coil_health"` // "Normal" | "Lemah" | "Standby"
}

// StatusSnapshot is returned by GET /api/status.
type StatusSnapshot struct {
	Online            bool             `json:"online"`
	LastError         string           `json:"last_error"`
	LastUpdated       int64            `json:"last_updated"`
	State             midea.ACState    `json:"state"`
	EstimatedWatt     *float64         `json:"estimated_watt"`
	CostPerHourIDR    *float64         `json:"cost_per_hour_idr"`
	WattSource        string           `json:"watt_source"` // "direct" | "delta" | "standby" | "measuring"
	WattUpdatedAt     int64            `json:"watt_updated_at"`
	WattWaitSec       int              `json:"watt_wait_sec"`
	TodayKWh          float64          `json:"today_kwh"`
	TodayCostIDR      float64          `json:"today_cost_idr"`
	MonthKWh          float64          `json:"month_kwh"`
	MonthCostIDR      float64          `json:"month_cost_idr"`
	TariffIDR         float64          `json:"tariff_idr"`
	BeepOn            bool             `json:"beep_on"`
	DeviceName        string           `json:"device_name"`
	DeviceIP          string           `json:"device_ip"`
	DeviceSN          string           `json:"device_sn"`
	SampleCount       int              `json:"sample_count"`
	TimerOffAt        int64            `json:"timer_off_at"`
	TimerRemainingSec int64            `json:"timer_remaining_sec"`
	Automation        AutomationStatus `json:"automation"`
	Diagnosis         Diagnosis        `json:"diagnosis"`

	FollowMeTemp         float64 `json:"follow_me_temp"`
	FollowMeHumidity     float64 `json:"follow_me_humidity"`
	FollowMeUpdatedAt    int64   `json:"follow_me_updated_at"`
	FollowMeManualOff    bool    `json:"follow_me_manual_off"`
	FollowMeEspOnline    bool    `json:"follow_me_esp_online"`
	FollowMeSensorOnline bool    `json:"follow_me_sensor_online"`
	FollowMeBattery      float64 `json:"follow_me_battery"`
	FollowMeSeenAgo      int64   `json:"follow_me_seen_ago_sec"`
}

// AutomationStatus reports router-side Anti-Bego & Anti-Overcool toggle states and active overrides.
type AutomationStatus struct {
	AntiBego     bool    `json:"anti_bego"`
	AntiOvercool bool    `json:"anti_overcool"`
	ActiveAction string  `json:"active_action"` // "" | "boost" | "guard"
	Note         string  `json:"note"`
	SavedTarget  float64 `json:"saved_target,omitempty"`
	LastActionAt int64   `json:"last_action_at,omitempty"`
}

// HistoryResponse is returned by GET /api/history.
type HistoryResponse struct {
	Live       []Sample    `json:"live"`
	TodayHours [24]float64 `json:"today_hours"`
	Daily      []DayRecord `json:"daily"`
	TariffIDR  float64     `json:"tariff_idr"`
}

type ramCache struct {
	SavedAt       int64    `json:"saved_at"`
	HasBaseKWh    bool     `json:"has_base_kwh"`
	KWhCalibrated bool     `json:"kwh_calibrated"`
	LastKWh       float64  `json:"last_kwh"`
	LastKWhTime   int64    `json:"last_kwh_time"`
	LastWatt      *float64 `json:"last_watt"`
	LastWattTime  int64    `json:"last_watt_time"`
	WattSource    string   `json:"watt_source"`
	TimerOffAt    int64    `json:"timer_off_at"`
	Samples       []Sample `json:"samples"`
}

// Store holds live RAM telemetry (backed by /tmp tmpfs) and flash-friendly persistent daily records.
type Store struct {
	mu          sync.RWMutex
	historyPath string
	livePath    string
	maxSamples  int

	online      bool
	lastErr     string
	lastUpdated time.Time
	state       midea.ACState

	// Delta-kWh watt calculation state
	hasBaseKWh    bool
	kwhCalibrated bool
	lastKWh       float64
	lastKWhTime   time.Time
	lastWatt      *float64
	lastWattTime  time.Time
	wattSource    string

	timerOffAt       int64
	samples          []Sample
	days             map[string]*DayRecord
	dirty            bool
	samplesSinceSave int
}

func New(dataDir, livePath string, maxSamples int) *Store {
	if maxSamples <= 0 {
		maxSamples = 1440
	}
	s := &Store{
		historyPath: filepath.Join(dataDir, "history.json"),
		livePath:    livePath,
		maxSamples:  maxSamples,
		wattSource:  "measuring",
		samples:     make([]Sample, 0, 256),
		days:        make(map[string]*DayRecord),
	}
	s.loadDisk()
	s.loadLiveRAM()
	return s
}

func (s *Store) loadDisk() {
	raw, err := os.ReadFile(s.historyPath)
	if err != nil {
		return
	}
	var h persistedHistory
	if err := json.Unmarshal(raw, &h); err == nil && h.Days != nil {
		s.days = h.Days
	}
}

func (s *Store) loadLiveRAM() {
	if s.livePath == "" {
		return
	}
	raw, err := os.ReadFile(s.livePath)
	if err != nil {
		return
	}
	var c ramCache
	if err := json.Unmarshal(raw, &c); err != nil {
		return
	}
	cutoff := time.Now().Add(-4 * time.Hour).Unix()
	for _, sm := range c.Samples {
		if sm.TS >= cutoff && sm.IndoorTemp > 0 && sm.TargetTemp >= 16 {
			s.samples = append(s.samples, sm)
		}
	}
	if len(s.samples) > s.maxSamples {
		s.samples = s.samples[len(s.samples)-s.maxSamples:]
	}
	// Restore Watt calibration state if cache is recent (< 15 min old)
	if time.Now().Unix()-c.SavedAt < 900 && c.HasBaseKWh {
		s.hasBaseKWh = c.HasBaseKWh
		s.kwhCalibrated = c.KWhCalibrated
		s.lastKWh = c.LastKWh
		s.lastKWhTime = time.Unix(c.LastKWhTime, 0)
		s.lastWatt = c.LastWatt
		s.lastWattTime = time.Unix(c.LastWattTime, 0)
		if c.WattSource != "" {
			s.wattSource = c.WattSource
		}
	}
	if c.TimerOffAt > time.Now().Unix() {
		s.timerOffAt = c.TimerOffAt
	}
}

func (s *Store) saveLiveRAMLocked() {
	if s.livePath == "" {
		return
	}
	c := ramCache{
		SavedAt:       time.Now().Unix(),
		HasBaseKWh:    s.hasBaseKWh,
		KWhCalibrated: s.kwhCalibrated,
		LastKWh:       s.lastKWh,
		LastKWhTime:   s.lastKWhTime.Unix(),
		LastWatt:      s.lastWatt,
		LastWattTime:  s.lastWattTime.Unix(),
		WattSource:    s.wattSource,
		TimerOffAt:    s.timerOffAt,
		Samples:       s.samples,
	}
	b, err := json.Marshal(c)
	if err != nil {
		return
	}
	tmp := s.livePath + ".tmp"
	if err := os.WriteFile(tmp, b, 0o644); err != nil {
		return
	}
	_ = os.Rename(tmp, s.livePath)
	s.samplesSinceSave = 0
}

func (s *Store) SetTimerOff(minutes int) int64 {
	s.mu.Lock()
	defer s.mu.Unlock()
	if minutes <= 0 {
		s.timerOffAt = 0
	} else {
		s.timerOffAt = time.Now().Add(time.Duration(minutes) * time.Minute).Unix()
	}
	s.saveLiveRAMLocked()
	return s.timerOffAt
}

// CheckTimerDue returns true once if an active auto-off timer has reached expiration and clears it.
func (s *Store) CheckTimerDue(now time.Time) bool {
	s.mu.Lock()
	defer s.mu.Unlock()
	if s.timerOffAt > 0 && now.Unix() >= s.timerOffAt {
		s.timerOffAt = 0
		s.saveLiveRAMLocked()
		return true
	}
	return false
}

func (s *Store) Flush() error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.saveLiveRAMLocked()
	if !s.dirty {
		return nil
	}
	return s.saveDiskLocked()
}

func (s *Store) saveDiskLocked() error {
	// Keep at most 3650 days (10 years, ~600 KB max) on OpenWrt NAND flash
	if len(s.days) > 3650 {
		keys := make([]string, 0, len(s.days))
		for k := range s.days {
			keys = append(keys, k)
		}
		sort.Strings(keys)
		for _, k := range keys[:len(keys)-3650] {
			delete(s.days, k)
		}
	}

	if err := os.MkdirAll(filepath.Dir(s.historyPath), 0o755); err != nil {
		return err
	}
	b, err := json.Marshal(persistedHistory{Days: s.days})
	if err != nil {
		return err
	}
	tmp := s.historyPath + ".tmp"
	if err := os.WriteFile(tmp, b, 0o644); err != nil {
		return err
	}
	if err := os.Rename(tmp, s.historyPath); err != nil {
		return err
	}
	s.dirty = false
	return nil
}

func round2(v float64) float64 {
	return math.Round(v*100) / 100
}

func (s *Store) RecordError(err error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.online = false
	s.lastErr = err.Error()
}

func (s *Store) RecordState(st midea.ACState, now time.Time) {
	s.mu.Lock()
	defer s.mu.Unlock()

	nowWIB := now.In(wibLoc)
	dateKey := nowWIB.Format("2006-01-02")
	hour := nowWIB.Hour()

	s.online = true
	s.lastErr = ""
	s.lastUpdated = now
	s.state = st

	// Compute watt and update daily/hourly energy buckets
	kwhChanged := false
	if st.TotalEnergyKWh > 0 {
		day, ok := s.days[dateKey]
		if !ok {
			day = &DayRecord{
				Date:     dateKey,
				StartKWh: st.TotalEnergyKWh,
				EndKWh:   st.TotalEnergyKWh,
			}
			s.days[dateKey] = day
			s.dirty = true
			kwhChanged = true
		}

		if !s.hasBaseKWh {
			s.hasBaseKWh = true
			s.lastKWh = st.TotalEnergyKWh
			s.lastKWhTime = now
		} else if st.TotalEnergyKWh > s.lastKWh+0.0001 {
			delta := round2(st.TotalEnergyKWh - s.lastKWh)
			dt := now.Sub(s.lastKWhTime).Seconds()
			if delta > 0 && delta <= 5.0 {
				day.Hours[hour] = round2(day.Hours[hour] + delta)
				if st.TotalEnergyKWh > day.EndKWh {
					day.EndKWh = st.TotalEnergyKWh
				}
				day.UsedKWh = round2(math.Max(0, day.EndKWh-day.StartKWh))
				s.dirty = true
				kwhChanged = true

				// First tick after boot only anchors the exact rollover timestamp (partial interval).
				// Subsequent ticks measure a true full +0.01 kWh window.
				if !s.kwhCalibrated {
					s.kwhCalibrated = true
				} else if dt >= 5.0 {
					w := math.Round((delta * 3600000.0) / dt)
					if w >= 0 && w <= 4500 {
						s.lastWatt = &w
						s.lastWattTime = now
						s.wattSource = "delta"
					}
				}
			}
			s.lastKWh = st.TotalEnergyKWh
			s.lastKWhTime = now
		} else if st.TotalEnergyKWh > day.EndKWh {
			day.EndKWh = st.TotalEnergyKWh
			day.UsedKWh = round2(math.Max(0, day.EndKWh-day.StartKWh))
			s.dirty = true
			kwhChanged = true
		}
	}

	// Determine effective watt reading for this sample
	var effWatt *float64
	if st.ReportedPowerW > 0 {
		w := math.Round(st.ReportedPowerW)
		effWatt = &w
		s.lastWatt = &w
		s.lastWattTime = now
		s.wattSource = "direct"
	} else if !st.Power && st.CompressorFreq == 0 {
		zero := 0.0
		effWatt = &zero
		s.wattSource = "standby"
	} else if s.lastWatt != nil {
		w := *s.lastWatt
		elapsed := now.Sub(s.lastKWhTime).Seconds()
		if elapsed > 20 {
			upper := math.Round(36000.0 / elapsed)
			if w > upper {
				w = upper
			}
		}
		effWatt = &w
		s.wattSource = "delta"
	} else {
		s.wattSource = "measuring"
	}

	var wattCopy *float64
	if effWatt != nil {
		v := *effWatt
		wattCopy = &v
	}

	sample := Sample{
		TS:              now.Unix(),
		Power:           st.Power,
		IndoorTemp:      st.IndoorTemp,
		OutdoorTemp:     st.OutdoorTemp,
		TargetTemp:      st.TargetTemp,
		IndoorCoilTemp:  st.IndoorCoilTemp,
		OutdoorCoilTemp: st.OutdoorCoilTemp,
		CompressorFreq:  st.CompressorFreq,
		IndoorFanRPM:    st.IndoorFanRPM,
		TotalEnergyKWh:  st.TotalEnergyKWh,
		EstimatedWatt:   wattCopy,
	}

	if sample.IndoorTemp > 0 && sample.TargetTemp >= 16 {
		if len(s.samples) >= s.maxSamples {
			copy(s.samples, s.samples[1:])
			s.samples[len(s.samples)-1] = sample
		} else {
			s.samples = append(s.samples, sample)
		}
	}

	// Save live RAM buffer to /tmp every ~60s (tmpfs, zero NAND flash wear)
	s.samplesSinceSave++
	if s.samplesSinceSave >= 6 || kwhChanged {
		s.saveLiveRAMLocked()
	}

	// Only flush NAND flash when kWh actually ticks (+0.01 kWh)
	if kwhChanged {
		_ = s.saveDiskLocked()
	}
}

func (s *Store) CurrentState() (midea.ACState, bool) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	return s.state, s.online
}

func (s *Store) Snapshot(tariff float64, beepOn bool, name, ip, sn string) StatusSnapshot {
	s.mu.RLock()
	defer s.mu.RUnlock()

	now := time.Now()
	nowWIB := now.In(wibLoc)
	todayKey := nowWIB.Format("2006-01-02")
	monthPrefix := nowWIB.Format("2006-01")

	var todayKWh, monthKWh float64
	if d, ok := s.days[todayKey]; ok {
		todayKWh = d.UsedKWh
	}
	for k, d := range s.days {
		if len(k) >= 7 && k[:7] == monthPrefix {
			monthKWh += d.UsedKWh
		}
	}
	monthKWh = round2(monthKWh)

	var effWatt *float64
	src := s.wattSource
	if s.state.ReportedPowerW > 0 {
		w := math.Round(s.state.ReportedPowerW)
		effWatt = &w
		src = "direct"
	} else if !s.state.Power && s.state.CompressorFreq == 0 && s.online {
		z := 0.0
		effWatt = &z
		src = "standby"
	} else if s.lastWatt != nil {
		w := *s.lastWatt
		elapsed := now.Sub(s.lastKWhTime).Seconds()
		if elapsed > 20 {
			upper := math.Round(36000.0 / elapsed)
			if w > upper {
				w = upper
			}
		}
		effWatt = &w
		src = "delta"
	}

	waitSec := 0
	if s.hasBaseKWh {
		waitSec = int(now.Sub(s.lastKWhTime).Seconds())
	}

	var costPerHour *float64
	if effWatt != nil {
		cph := math.Round((*effWatt / 1000.0) * tariff)
		costPerHour = &cph
	}

	var timerRem int64
	timerOffAt := s.timerOffAt
	if timerOffAt > 0 {
		rem := timerOffAt - now.Unix()
		if rem > 0 {
			timerRem = rem
		} else {
			timerOffAt = 0
		}
	}

	diag := s.diagnoseLocked(now)

	return StatusSnapshot{
		Online:            s.online,
		LastError:         s.lastErr,
		LastUpdated:       s.lastUpdated.Unix(),
		State:             s.state,
		EstimatedWatt:     effWatt,
		CostPerHourIDR:    costPerHour,
		WattSource:        src,
		WattUpdatedAt:     s.lastWattTime.Unix(),
		WattWaitSec:       waitSec,
		TodayKWh:          todayKWh,
		TodayCostIDR:      math.Round(todayKWh * tariff),
		MonthKWh:          monthKWh,
		MonthCostIDR:      math.Round(monthKWh * tariff),
		TariffIDR:         tariff,
		BeepOn:            beepOn,
		DeviceName:        name,
		DeviceIP:          ip,
		DeviceSN:          sn,
		SampleCount:       len(s.samples),
		TimerOffAt:        timerOffAt,
		TimerRemainingSec: timerRem,
		Diagnosis:         diag,
	}
}

func (s *Store) diagnoseLocked(now time.Time) Diagnosis {
	st := s.state
	deltaTarget := round2(st.IndoorTemp - st.TargetTemp)
	deltaCoil := round2(st.IndoorTemp - st.IndoorCoilTemp)
	deltaOutdoor := round2(st.OutdoorCoilTemp - st.OutdoorTemp)

	// Compute 10-minute trend and recent compressor ceiling from RAM ring buffer
	cutoff := now.Add(-10 * time.Minute).Unix()
	var firstRecent *Sample
	maxRecentHz := st.CompressorFreq
	minRecentHz := st.CompressorFreq
	recentCount := 0
	for i := range s.samples {
		if s.samples[i].TS >= cutoff {
			if firstRecent == nil {
				firstRecent = &s.samples[i]
			}
			hz := s.samples[i].CompressorFreq
			if hz > maxRecentHz {
				maxRecentHz = hz
			}
			if hz < minRecentHz {
				minRecentHz = hz
			}
			recentCount++
		}
	}

	trendLabel := "Mengamati"
	trendDelta := 0.0
	if firstRecent != nil && recentCount >= 6 {
		trendDelta = round2(st.IndoorTemp - firstRecent.IndoorTemp)
		if trendDelta <= -0.5 {
			trendLabel = "Turun"
		} else if trendDelta >= 0.5 {
			trendLabel = "Naik"
		} else {
			trendLabel = "Stabil"
		}
	}

	coilHealth := "Standby"
	if st.Power && st.CompressorFreq > 0 {
		if deltaCoil >= 7.0 {
			coilHealth = "Normal"
		} else if deltaCoil >= 4.0 {
			coilHealth = "Sedang"
		} else {
			coilHealth = "Lemah"
		}
	}

	base := Diagnosis{
		DeltaTarget:   deltaTarget,
		DeltaCoil:     deltaCoil,
		DeltaOutdoor:  deltaOutdoor,
		TrendLabel:    trendLabel,
		TrendDelta10m: trendDelta,
		CoilHealth:    coilHealth,
	}

	if !s.online {
		base.Code = "offline"
		base.Tone = "warn"
		base.Title = "Menunggu koneksi unit AC"
		base.Summary = "Sensor PCB belum terbaca dari jaringan lokal."
		base.Hint = "Pastikan AC mendapat listrik dan terhubung ke Wi-Fi yang sama dengan router."
		return base
	}

	if !st.Power {
		base.Code = "standby"
		base.Tone = "neutral"
		base.Title = "Unit AC Mati (Standby)"
		base.Summary = "Kompresor dan kipas berhenti. Konsumsi hanya rangkaian standby PCB."
		base.Hint = "Nyalakan AC dari panel kontrol di atas untuk memulai pemantauan pendinginan."
		return base
	}

	if st.Mode == 5 {
		base.Code = "fan_only"
		base.Tone = "neutral"
		base.Title = "Mode Kipas Saja (Tanpa Kompresor)"
		base.Summary = "Unit hanya mensirkulasikan udara ruang tanpa pendinginan freon."
		base.Hint = "Pindah ke mode Cool atau Dry jika ingin menurunkan suhu kamar."
		return base
	}

	if st.CompressorFreq == 0 {
		base.Code = "cutoff"
		base.Tone = "cool"
		base.Title = "Kompresor Istirahat (Cut-Off)"
		base.Summary = "Target suhu sudah tercapai atau sedang jeda proteksi kompresor sebelum start ulang."
		base.Hint = "Hanya kipas indoor yang berputar sehingga konsumsi daya sangat rendah."
		return base
	}

	// Coil cooling anomaly check (sustained compressor >= 25 Hz but evap barely cold)
	if st.CompressorFreq >= 25 && deltaCoil < 4.0 && recentCount >= 12 {
		base.Code = "coil_weak"
		base.Tone = "warn"
		base.Title = "Pendinginan Koil Indoor Lemah"
		base.Summary = "Kompresor aktif tetapi beda suhu ruang (T1) dan koil evap (T2) di bawah 4 derajat."
		base.Hint = "Cek filter indoor apakah kotor atau tunggu beberapa menit bila AC baru dinyalakan."
		return base
	}

	// Overcool risk: compressor at minimum inverter floor (<= 20 Hz) while room already at/below setpoint
	if st.CompressorFreq <= 20 && deltaTarget <= 0.5 {
		base.Code = "overcool"
		base.Tone = "warn"
		base.Title = "Inverter di Batas Minimum (Potensi Terlalu Dingin)"
		base.Summary = "Kompresor sudah di putaran terendah (16-20 Hz), tetapi PCB Midea belum cut-off sebelum suhu turun sekitar 1,5-2 derajat di bawah target. Selain itu sensor T1 ada di atas dekat plafon sehingga area bawah sering lebih dingin."
		base.Hint = "Jika kamar terasa kelewat dingin, naikkan target +1 derajat agar kompresor cut-off lebih cepat."
		return base
	}

	// Stuck above target while compressor capped / gentle PID
	if deltaTarget >= 1.0 && st.CompressorFreq <= 35 {
		base.Code = "throttled"
		base.Tone = "warn"
		base.Title = "Tertahan Batas Daya / PID Hemat"
		if st.IndoorFanRPM > 0 && st.IndoorFanRPM <= 820 {
			base.Summary = "Suhu ruang masih di atas target, namun kompresor tertahan di bawah 35 Hz dan kipas indoor rendah. Biasanya karena Gear 50%/75% aktif dari remote, ECO aktif, atau PID hemat Midea saat selisih suhu kecil."
		} else {
			base.Summary = "Suhu ruang masih di atas target, namun frekuensi kompresor tertahan di bawah 35 Hz. Kemungkinan batas daya Gear 50%/75% sedang aktif atau beban panas udara luar (T4) seimbang dengan output saat ini."
		}
		base.Hint = "Untuk turun lebih cepat: matikan Gear di remote fisik, naikkan kipas ke Med/High, atau turunkan target 1 derajat."
		return base
	}

	// Aggressive cooling
	if st.CompressorFreq >= 55 {
		base.Code = "heavy_cool"
		base.Tone = "cool"
		base.Title = "Pendinginan Penuh (Beban Tinggi)"
		base.Summary = "Kompresor bekerja kencang untuk mengejar suhu target dengan cepat. Watt sementara tinggi lalu akan turun bertahap saat suhu mendekati target."
		base.Hint = "Biarkan pintu dan jendela tertutup rapat agar inverter cepat turun ke frekuensi hemat."
		return base
	}

	// Holding setpoint nicely
	if deltaTarget >= -0.5 && deltaTarget <= 0.5 {
		base.Code = "holding"
		base.Tone = "cool"
		base.Title = "Stabil Menjaga Suhu Target"
		base.Summary = "Suhu ruang sudah sesuai target dan inverter mengatur frekuensi kompresor secara halus tanpa sering mati-nyala."
		base.Hint = "Kondisi paling efisien untuk menjaga suhu kamar tetap nyaman dan listrik stabil."
		return base
	}

	// Normal cooling
	if deltaTarget > 0.5 {
		base.Code = "cooling"
		base.Tone = "cool"
		base.Title = "Pendinginan Bertahap"
		base.Summary = "Kompresor sedang menurunkan suhu ruang menuju target pada frekuensi menengah."
		base.Hint = "Pantau grafik Live 4 Jam untuk melihat kecepatan penurunan suhu ruang (T1)."
		return base
	}

	// Below target but compressor > 20 Hz (ramping down)
	base.Code = "overcool"
	base.Tone = "warn"
	base.Title = "Suhu Di Bawah Target (Menuju Turun)"
	base.Summary = "Suhu ruang (T1) sudah lebih rendah dari target, kompresor sedang menurunkan putaran atau menunggu ambang cut-off PCB."
	base.Hint = "Naikkan target +0,5 atau +1 derajat jika terasa terlalu dingin."
	return base
}

func (s *Store) History(tariff float64) HistoryResponse {
	s.mu.RLock()
	defer s.mu.RUnlock()

	live := make([]Sample, len(s.samples))
	copy(live, s.samples)

	todayKey := time.Now().In(wibLoc).Format("2006-01-02")
	var todayHours [24]float64
	if d, ok := s.days[todayKey]; ok {
		todayHours = d.Hours
	}

	keys := make([]string, 0, len(s.days))
	for k := range s.days {
		keys = append(keys, k)
	}
	sort.Strings(keys)
	daily := make([]DayRecord, 0, len(keys))
	for _, k := range keys {
		daily = append(daily, *s.days[k])
	}

	return HistoryResponse{
		Live:       live,
		TodayHours: todayHours,
		Daily:      daily,
		TariffIDR:  tariff,
	}
}
