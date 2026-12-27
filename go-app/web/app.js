(() => {
  const $ = (id) => document.getElementById(id);

  // Language & UI preferences
  let lang = localStorage.getItem("midea-lang") === "en" ? "en" : "id";
  const DEFAULT_STRIP = { t1: true, target: true, watt: true, hz: true, rpm: true };
  let stripPrefs = { ...DEFAULT_STRIP };
  try {
    const saved = JSON.parse(localStorage.getItem("midea-strip-prefs") || "null");
    if (saved && typeof saved === "object") {
      stripPrefs = { ...DEFAULT_STRIP, ...saved };
    }
  } catch {}

  let currentStatus = null;
  let currentHistory = null;
  let activeView = localStorage.getItem("midea-view") || "remote";
  let activeTab = "live";
  let liveRangeMin = 60;
  let chartZoom = 1;
  let busy = false;
  let toastTimer = null;
  let timerOffAt = 0;
  let selectedChartIdx = null;
  let chartMeta = null;
  let tableSort = { mode: null, col: null, dir: "desc" };
  let lastTableExport = { mode: "live", headers: [], rows: [] };

  const MIN_ACTIVE_HOUR_KWH = 0.0999;

  // Calendar state
  const initNow = new Date();
  let calYear = initNow.getFullYear();
  let calMonth = initNow.getMonth(); // 0..11
  let selectedCalDate = toLocalDateKey(initNow);

  function toLocalDateKey(dt) {
    const y = dt.getFullYear();
    const m = String(dt.getMonth() + 1).padStart(2, "0");
    const d = String(dt.getDate()).padStart(2, "0");
    return y + "-" + m + "-" + d;
  }

  const I18N = {
    id: {
      locale: "id-ID",
      skip_main: "Lewati ke konten utama",
      connecting: "Menghubungkan...",
      online: "Terhubung LAN",
      offline: "Terputus",
      server_offline: "Server Offline",
      btn_refresh: "Segarkan",
      btn_settings: "Pengaturan",
      theme_light: "Terang",
      theme_dark: "Gelap",
      err_conn_title: "Koneksi ke AC terganggu",
      err_conn_detail: "Tidak dapat membaca status dari unit AC di jaringan lokal.",
      btn_retry: "Coba Lagi",
      loading_title: "Membaca sensor AC dari jaringan lokal...",
      loading_sub: "Menunggu respons protokol LAN dari router.",
      nav_remote: "Remote",
      nav_power: "Daya & Biaya",
      nav_charts: "Grafik & Tabel",
      nav_sensor: "Sensor",
      nav_power_short: "Daya",
      nav_charts_short: "Grafik",
      q_target: "Target",
      q_watt: "Daya",
      q_hz: "Komp",
      q_rpm: "Kipas",
      temp_ctrl_title: "Kontrol Suhu",
      room_t1_prefix: "Ruang (T1):",
      power_on: "Nyala",
      power_off: "Mati",
      target_caption: "Target Suhu (ketik 16-30)",
      btn_apply_temp: "Terapkan Suhu",
      lbl_mode: "Mode Operasi",
      lbl_fan: "Kecepatan Kipas",
      lbl_swing: "Arah Swing",
      swing_off: "Mati",
      swing_vert: "Vertikal",
      lbl_feat: "Fitur Tambahan",
      btn_led: "Layar LED",
      auto_panel_title: "Otomasi & Timer Router",
      auto_panel_sub: "Berjalan 24/7 di OpenWrt meski HP ditutup",
      lbl_auto: "Otomasi Cerdas",
      anti_bego_sub: "Auto-Turbo jika tertahan",
      anti_overcool_sub: "Geser +1°C saat dingin",
      auto_manual: "Manual",
      auto_standby: "Siaga",
      auto_boost: "Boost Aktif",
      auto_guard: "Guard Aktif",
      auto_default_note: "Nonaktif (kontrol manual sepenuhnya)",
      lbl_timer: "Timer Mati Otomatis",
      timer_off: "Nonaktif",
      timer_in: "Mati dalam",
      t_1h: "1 Jam",
      t_2h: "2 Jam",
      t_4h: "4 Jam",
      t_6h: "6 Jam",
      btn_timer_cancel: "Batalkan Timer Mati",
      fm_card_title: "Status Sensor Suhu Ruang (T1)",
      fm_short_on: "Follow Me",
      fm_short_off: "Sensor AC",
      fm_full_on: "Sensor Remote (Follow Me)",
      fm_full_off: "Sensor AC (Plafon)",
      fm_desc_on: "Mode Follow Me AKTIF. Suhu T1 dibaca dari sensor remote/eksternal, bukan dari unit AC di plafon.",
      fm_desc_off: "Mode Follow Me mati. Suhu T1 dibaca dari sensor bawaan unit indoor di plafon.",
      fm_hum: "Kelembapan sensor: {hum} %RH",
      fm_btn_on: "Matikan Follow Me",
      fm_btn_off: "Aktifkan Follow Me",
      toast_fm_on: "Follow Me aktif",
      toast_fm_off: "Follow Me mati",
      err_fm_no_temp: "Suhu sensor belum tersedia",
      fm_esp_on: "ESP32: Online",
      fm_esp_off: "ESP32: Offline",
      fm_sensor_on: "Xiaomi: Terhubung",
      fm_sensor_off: "Xiaomi: Terputus",
      fm_battery: "Baterai {pct} %",
      fm_esp_warn: "Bridge ESP32 offline: suhu sensor belum diperbarui.",
      delta_vs_yday: "{pct} vs kemarin",
      delta_vs_prev_mo: "{pct} vs bulan lalu",
      power_title: "Daya dan Biaya Listrik",
      watt_est_lbl: "Estimasi Daya Saat Ini",
      per_hour: "/ jam",
      waiting_power: "Menunggu daya...",
      comp_load_lbl: "Beban Kompresor",
      cost_today: "Hari Ini",
      cost_month: "Bulan Ini",
      cost_total: "Meteran Total AC",
      updated_prefix: "Pembaruan:",
      watt_src_direct: "Pembacaan sensor watt langsung dari unit",
      watt_src_standby: "AC mati / kompresor diam (standby)",
      watt_src_delta: "Dihitung dari laju meteran (+0,01 kWh), {s} dtk lalu",
      watt_src_wait: "Menunggu kenaikan meteran +0,01 kWh pertama ({s} dtk)",
      cal_title: "Kalender Daya & Biaya",
      cal_today_btn: "Hari Ini",
      cal_month_sum: "Total {m}: {kwh} kWh ({cost}) pada {n} hari tercatat",
      cal_month_empty: "Belum ada catatan pemakaian di {m}",
      cal_stat_energy: "Total Energi",
      cal_stat_cost: "Estimasi Biaya",
      cal_stat_hours: "Jam Aktif",
      cal_hours_unit: "jam",
      cal_meter_range: "Meteran: {a} -> {b} kWh",
      cal_no_data: "Tidak ada data pemakaian tercatat pada tanggal ini.",
      cal_hours_title: "Rincian per jam pada tanggal ini:",
      weekdays: ["Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"],
      sensor_title: "Sensor Suhu dan Mekanik Unit",
      sensor_sub: "Pembacaan langsung dari PCB indoor dan outdoor",
      s_t1: "Ruang (T1)",
      s_t2: "Koil Evap (T2)",
      s_t3: "Koil Outdoor (T3)",
      s_t4: "Udara Luar (T4)",
      s_comp: "Kompresor",
      s_rpm: "Kipas Indoor",
      diag_title: "Diagnosa Kerja AC",
      diag_warn: "Perhatian",
      diag_cool: "Normal",
      diag_standby: "Standby",
      diag_hint_prefix: "Saran: ",
      diag_trend_prefix: "Tren suhu 10 menit: ",
      d_delta_target: "Selisih Target (T1 - Set)",
      d_delta_coil: "Beda Koil (T1 - T2)",
      d_delta_out: "Beda Outdoor (T3 - T4)",
      d_trend: "Tren 10 Menit",
      chart_title: "Grafik & Tabel Riwayat",
      tab_live: "Live",
      tab_hourly: "Per Jam",
      tab_daily: "30 Hari",
      lbl_range: "Rentang:",
      lbl_zoom: "Zoom:",
      r_30m: "30 Mnt",
      r_1h: "1 Jam",
      r_4h: "4 Jam",
      table_title: "Tabel Rincian",
      chart_loading: "Memuat riwayat telemetri...",
      chart_live_sub_1x: "Seret jari / mouse di grafik untuk membaca angka (Zoom 2x/3x untuk geser lebar)",
      chart_live_sub_zoom: "Geser kanan-kiri untuk jelajah grafik atau ketuk titik untuk baca angka",
      chart_live_wait: "Baru terkumpul {n} sampel valid. Tunggu 10 sampai 20 detik.",
      chart_hourly_sub: "Konsumsi listrik per jam hari ini (seret atau ketuk batang untuk lihat Rupiah)",
      chart_hourly_empty: "Belum ada penambahan kWh tercatat hari ini.",
      chart_daily_sub: "Ringkasan kWh harian 30 hari terakhir (seret atau ketuk batang untuk lihat rincian)",
      chart_daily_empty: "Belum ada catatan harian tersimpan di router.",
      leg_room: "Ruang (°C)",
      leg_target: "Target (°C)",
      leg_comp: "Kompresor (Hz)",
      leg_watt: "Daya (W)",
      leg_watt_max: "Daya (W, maks {w} W)",
      leg_hourly: "Energi per Jam (kWh)",
      leg_daily: "Energi Harian (kWh)",
      btn_export_csv: "Ekspor CSV",
      tbl_live_h: "Tabel Riwayat Telemetri ({r})",
      tbl_col_time: "Waktu",
      tbl_col_t1: "Ruang (T1)",
      tbl_col_tgt: "Target",
      tbl_col_comp: "Kompresor",
      tbl_col_watt: "Daya",
      tbl_no_sample: "Belum ada sampel",
      tbl_wait_sample: "Menunggu sampel data...",
      tbl_pts_meta: "{n} titik terbaru",
      tbl_hourly_h: "Tabel Konsumsi Per Jam Hari Ini",
      tbl_col_hour: "Jam (WIB)",
      tbl_col_kwh: "Energi (kWh)",
      tbl_col_cost: "Estimasi Biaya",
      tbl_hourly_empty_meta: "Belum ada pemakaian hari ini",
      tbl_hourly_empty_row: "Belum ada kenaikan meteran +0,01 kWh hari ini.",
      tbl_hourly_meta: "{n} jam aktif",
      tbl_daily_h: "Tabel Ringkasan Harian (30 Hari Terakhir)",
      tbl_col_date: "Tanggal",
      tbl_daily_empty_meta: "Belum ada catatan",
      tbl_daily_empty_row: "Belum ada data harian tersimpan.",
      tbl_daily_meta: "{n} hari tercatat",
      readout_live: "Jam {t}: Ruang {t1} °C, Target {tgt} °C, Kompresor {hz} Hz{w}.",
      readout_live_w: ", Daya {w} W",
      readout_hourly_sel: "Jam {h}:00 WIB: {kwh} kWh ({cost}).",
      readout_hourly_tot: "Total hari ini: {kwh} kWh ({cost}).",
      readout_daily_sel: "Tanggal {d}: {kwh} kWh ({cost}).",
      readout_daily_tot: "{n} hari tercatat, total {kwh} kWh ({cost}).",
      footer_local: "100% lokal di OpenWrt, tanpa cloud",
      dlg_title: "Pengaturan Monitor AC",
      btn_close: "Tutup",
      dlg_lang_lbl: "Bahasa Tampilan / Language",
      dlg_theme_lbl: "Tema Tampilan",
      dlg_strip_lbl: "Item Bar Status Atas",
      strip_opt_t1: "Suhu Ruang (T1)",
      strip_opt_target: "Target Suhu",
      strip_opt_watt: "Daya (Watt)",
      strip_opt_hz: "Kompresor (Hz)",
      strip_opt_rpm: "Kipas Indoor (RPM)",
      dlg_tariff_lbl: "Tarif Listrik PLN (Rp per kWh)",
      dlg_beep_lbl: "Bunyi beep unit AC saat perintah dikirim",
      dlg_dev_info: "Informasi Perangkat",
      dlg_dev_name: "Nama",
      dlg_dev_ip: "IP Lokal",
      dlg_dev_sn: "Serial Number",
      btn_cancel: "Batal",
      btn_save: "Simpan Pengaturan",
      toast_ac_on: "AC dinyalakan",
      toast_ac_off: "AC dimatikan",
      toast_tgt: "Target suhu {t} °C",
      toast_tgt_range: "Target suhu harus antara 16 sampai 30 °C",
      toast_selected: "{x} dipilih",
      toast_eco_on: "Mode ECO aktif",
      toast_eco_off: "Mode ECO mati",
      toast_turbo_on: "Mode Turbo aktif",
      toast_turbo_off: "Mode Turbo mati",
      toast_sleep_on: "Mode Sleep aktif",
      toast_sleep_off: "Mode Sleep mati",
      toast_led: "Status layar LED diubah",
      toast_refreshed: "Data AC diperbarui",
      toast_auto_on: "{x} diaktifkan",
      toast_auto_off: "{x} dimatikan",
      toast_timer_set: "Timer mati diatur {h} jam lagi",
      toast_timer_cancel: "Timer mati dibatalkan",
      toast_saved: "Pengaturan tersimpan",
      err_tariff: "Tarif harus angka antara 100 sampai 20.000.",
      err_server: "Gagal menghubungi server monitor di router: ",
      err_cmd: "Gagal kirim perintah",
      err_led: "Gagal ubah layar LED",
      err_refresh: "Gagal segarkan: ",
      err_auto: "Gagal ubah otomasi",
      err_timer: "Gagal atur timer",
      err_save: "Gagal simpan pengaturan"
    },
    en: {
      locale: "en-US",
      skip_main: "Skip to main content",
      connecting: "Connecting...",
      online: "LAN Connected",
      offline: "Disconnected",
      server_offline: "Server Offline",
      btn_refresh: "Refresh",
      btn_settings: "Settings",
      theme_light: "Light",
      theme_dark: "Dark",
      err_conn_title: "AC connection interrupted",
      err_conn_detail: "Unable to read status from the AC unit on the local network.",
      btn_retry: "Retry",
      loading_title: "Reading AC sensors from local network...",
      loading_sub: "Waiting for LAN protocol response from router.",
      nav_remote: "Remote",
      nav_power: "Power & Cost",
      nav_charts: "Charts & Table",
      nav_sensor: "Sensor",
      nav_power_short: "Power",
      nav_charts_short: "Charts",
      q_target: "Target",
      q_watt: "Power",
      q_hz: "Comp",
      q_rpm: "Fan",
      temp_ctrl_title: "Temperature Control",
      room_t1_prefix: "Room (T1):",
      power_on: "On",
      power_off: "Off",
      target_caption: "Target Temp (type 16-30)",
      btn_apply_temp: "Apply Temp",
      lbl_mode: "Operating Mode",
      lbl_fan: "Fan Speed",
      lbl_swing: "Swing",
      swing_off: "Off",
      swing_vert: "Vertical",
      lbl_feat: "Extra Features",
      btn_led: "LED Display",
      auto_panel_title: "Router Automation & Timer",
      auto_panel_sub: "Runs 24/7 on OpenWrt even when phone is off",
      lbl_auto: "Smart Automation",
      anti_bego_sub: "Auto-Turbo when stalled",
      anti_overcool_sub: "Shift +1°C when too cold",
      auto_manual: "Manual",
      auto_standby: "Standby",
      auto_boost: "Boost Active",
      auto_guard: "Guard Active",
      auto_default_note: "Disabled (full manual control)",
      lbl_timer: "Auto-Off Timer",
      timer_off: "Off",
      timer_in: "Off in",
      t_1h: "1 Hr",
      t_2h: "2 Hrs",
      t_4h: "4 Hrs",
      t_6h: "6 Hrs",
      btn_timer_cancel: "Cancel Auto-Off Timer",
      fm_card_title: "Room Temperature Sensor Source (T1)",
      fm_short_on: "Follow Me",
      fm_short_off: "AC Sensor",
      fm_full_on: "Remote Sensor (Follow Me)",
      fm_full_off: "AC Sensor (Ceiling)",
      fm_desc_on: "Follow Me mode ACTIVE. T1 is read from the remote/external sensor instead of the ceiling indoor unit.",
      fm_desc_off: "Follow Me is off. T1 is read from the built-in indoor unit ceiling sensor.",
      fm_hum: "Sensor humidity: {hum} %RH",
      fm_btn_on: "Turn Follow Me off",
      fm_btn_off: "Turn Follow Me on",
      toast_fm_on: "Follow Me on",
      toast_fm_off: "Follow Me off",
      err_fm_no_temp: "Sensor temperature not available yet",
      fm_esp_on: "ESP32: Online",
      fm_esp_off: "ESP32: Offline",
      fm_sensor_on: "Xiaomi: Connected",
      fm_sensor_off: "Xiaomi: Disconnected",
      fm_battery: "Battery {pct} %",
      fm_esp_warn: "ESP32 bridge offline: sensor temperature is not updating.",
      delta_vs_yday: "{pct} vs yesterday",
      delta_vs_prev_mo: "{pct} vs last month",
      power_title: "Power & Electricity Cost",
      watt_est_lbl: "Estimated Current Power",
      per_hour: "/ hr",
      waiting_power: "Waiting for load...",
      comp_load_lbl: "Compressor Load",
      cost_today: "Today",
      cost_month: "This Month",
      cost_total: "Total AC Meter",
      updated_prefix: "Updated:",
      watt_src_direct: "Direct wattage reading from AC unit",
      watt_src_standby: "AC off / compressor idle (standby)",
      watt_src_delta: "Derived from meter tick (+0.01 kWh), {s}s ago",
      watt_src_wait: "Waiting for first +0.01 kWh meter tick ({s}s)",
      cal_title: "Power & Cost Calendar",
      cal_today_btn: "Today",
      cal_month_sum: "{m} total: {kwh} kWh ({cost}) across {n} recorded days",
      cal_month_empty: "No energy records in {m}",
      cal_stat_energy: "Total Energy",
      cal_stat_cost: "Estimated Cost",
      cal_stat_hours: "Active Hours",
      cal_hours_unit: "hrs",
      cal_meter_range: "Meter: {a} -> {b} kWh",
      cal_no_data: "No usage data recorded on this date.",
      cal_hours_title: "Hourly breakdown on this date:",
      weekdays: ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"],
      sensor_title: "Temperature & Hardware Sensors",
      sensor_sub: "Live readings directly from indoor & outdoor PCBs",
      s_t1: "Room (T1)",
      s_t2: "Evap Coil (T2)",
      s_t3: "Outdoor Coil (T3)",
      s_t4: "Outdoor Air (T4)",
      s_comp: "Compressor",
      s_rpm: "Indoor Fan",
      diag_title: "Inverter Diagnostics",
      diag_warn: "Attention",
      diag_cool: "Normal",
      diag_standby: "Standby",
      diag_hint_prefix: "Tip: ",
      diag_trend_prefix: "10-min temp trend: ",
      d_delta_target: "Target Delta (T1 - Set)",
      d_delta_coil: "Coil Split (T1 - T2)",
      d_delta_out: "Outdoor Split (T3 - T4)",
      d_trend: "10-Min Trend",
      chart_title: "Charts & History Table",
      tab_live: "Live",
      tab_hourly: "Hourly",
      tab_daily: "30 Days",
      lbl_range: "Range:",
      lbl_zoom: "Zoom:",
      r_30m: "30 Min",
      r_1h: "1 Hr",
      r_4h: "4 Hrs",
      table_title: "Detailed Table",
      chart_loading: "Loading telemetry history...",
      chart_live_sub_1x: "Drag across the chart to inspect values (use 2x/3x Zoom to pan)",
      chart_live_sub_zoom: "Swipe left-right to pan zoomed chart, or tap any point to inspect",
      chart_live_wait: "Only {n} valid samples collected so far. Wait 10 to 20 seconds.",
      chart_hourly_sub: "Today's hourly electricity usage (drag or tap any bar for cost)",
      chart_hourly_empty: "No kWh usage recorded today yet.",
      chart_daily_sub: "Daily kWh summary for the last 30 days (drag or tap any bar for details)",
      chart_daily_empty: "No daily history stored on router yet.",
      leg_room: "Room (°C)",
      leg_target: "Target (°C)",
      leg_comp: "Compressor (Hz)",
      leg_watt: "Power (W)",
      leg_watt_max: "Power (W, max {w} W)",
      leg_hourly: "Hourly Energy (kWh)",
      leg_daily: "Daily Energy (kWh)",
      btn_export_csv: "Export CSV",
      tbl_live_h: "Telemetry Log ({r})",
      tbl_col_time: "Time",
      tbl_col_t1: "Room (T1)",
      tbl_col_tgt: "Target",
      tbl_col_comp: "Compressor",
      tbl_col_watt: "Power",
      tbl_no_sample: "No samples yet",
      tbl_wait_sample: "Waiting for telemetry samples...",
      tbl_pts_meta: "{n} latest points",
      tbl_hourly_h: "Today's Hourly Usage Table",
      tbl_col_hour: "Hour",
      tbl_col_kwh: "Energy (kWh)",
      tbl_col_cost: "Est. Cost",
      tbl_hourly_empty_meta: "No usage today yet",
      tbl_hourly_empty_row: "No +0.01 kWh meter increments recorded today yet.",
      tbl_hourly_meta: "{n} active hours",
      tbl_daily_h: "Daily Summary Table (Last 30 Days)",
      tbl_col_date: "Date",
      tbl_daily_empty_meta: "No records yet",
      tbl_daily_empty_row: "No daily records stored yet.",
      tbl_daily_meta: "{n} days recorded",
      readout_live: "Time {t}: Room {t1} °C, Target {tgt} °C, Compressor {hz} Hz{w}.",
      readout_live_w: ", Power {w} W",
      readout_hourly_sel: "Hour {h}:00: {kwh} kWh ({cost}).",
      readout_hourly_tot: "Today total: {kwh} kWh ({cost}).",
      readout_daily_sel: "Date {d}: {kwh} kWh ({cost}).",
      readout_daily_tot: "{n} days recorded, total {kwh} kWh ({cost}).",
      footer_local: "100% local on OpenWrt, zero cloud",
      dlg_title: "AC Monitor Settings",
      btn_close: "Close",
      dlg_lang_lbl: "Language / Bahasa",
      dlg_theme_lbl: "Appearance",
      dlg_strip_lbl: "Top Status Bar Items",
      strip_opt_t1: "Room Temp (T1)",
      strip_opt_target: "Target Temp",
      strip_opt_watt: "Power (Watt)",
      strip_opt_hz: "Compressor (Hz)",
      strip_opt_rpm: "Indoor Fan (RPM)",
      dlg_tariff_lbl: "Electricity Tariff (Rp per kWh)",
      dlg_beep_lbl: "AC unit beep sound when sending commands",
      dlg_dev_info: "Device Info",
      dlg_dev_name: "Name",
      dlg_dev_ip: "Local IP",
      dlg_dev_sn: "Serial Number",
      btn_cancel: "Cancel",
      btn_save: "Save Settings",
      toast_ac_on: "AC turned on",
      toast_ac_off: "AC turned off",
      toast_tgt: "Target temp set to {t} °C",
      toast_tgt_range: "Target temperature must be between 16 and 30 °C",
      toast_selected: "{x} selected",
      toast_eco_on: "ECO mode enabled",
      toast_eco_off: "ECO mode disabled",
      toast_turbo_on: "Turbo mode enabled",
      toast_turbo_off: "Turbo mode disabled",
      toast_sleep_on: "Sleep mode enabled",
      toast_sleep_off: "Sleep mode disabled",
      toast_led: "LED display toggled",
      toast_refreshed: "AC data refreshed",
      toast_auto_on: "{x} enabled",
      toast_auto_off: "{x} disabled",
      toast_timer_set: "Auto-off timer set for {h} hr(s)",
      toast_timer_cancel: "Auto-off timer cancelled",
      toast_saved: "Settings saved",
      err_tariff: "Tariff must be a number between 100 and 20,000.",
      err_server: "Failed to reach monitor server on router: ",
      err_cmd: "Failed to send command",
      err_led: "Failed to toggle LED display",
      err_refresh: "Refresh failed: ",
      err_auto: "Failed to update automation",
      err_timer: "Failed to set timer",
      err_save: "Failed to save settings"
    }
  };

  const DIAG_EN = {
    offline: {
      title: "Waiting for AC unit connection",
      summary: "PCB sensors are currently unreachable on the local network.",
      hint: "Verify the AC has power and is connected to the same Wi-Fi network as the router."
    },
    standby: {
      title: "AC Unit Off (Standby)",
      summary: "Compressor and fan are stopped. Only standby PCB circuits are drawing minimal power.",
      hint: "Turn on the AC from the Remote tab to start monitoring cooling telemetry."
    },
    fan_only: {
      title: "Fan Only Mode (No Compressor)",
      summary: "Unit is circulating room air without active refrigeration.",
      hint: "Switch to Cool or Dry mode to actively lower room temperature."
    },
    cutoff: {
      title: "Compressor Resting (Cut-Off)",
      summary: "Target temperature reached or compressor is in short-cycle protection pause.",
      hint: "Only the indoor fan is running, keeping power draw very low."
    },
    coil_weak: {
      title: "Weak Indoor Coil Cooling",
      summary: "Compressor is active, but the delta between room (T1) and evaporator coil (T2) is below 4 °C.",
      hint: "Check if the indoor filter is dirty, or wait a few minutes if the AC just started."
    },
    overcool: {
      title: "Inverter at Minimum Floor (Overcool Risk)",
      summary: "Compressor is at its minimum floor (16-20 Hz), yet the PCB has not cut off yet. Since T1 sits near the ceiling, bed level often feels colder.",
      hint: "Raise target by +0.5 or +1 °C if the room feels too cold, or enable Anti-Overcool."
    },
    throttled: {
      title: "Power-Capped / Conservative PID",
      summary: "Room temperature remains above target while compressor frequency stays capped under 35 Hz (often due to IR Gear 50%/75%, ECO mode, or conservative PID).",
      hint: "Disable Gear on the physical remote, raise fan to Med/High, or enable Anti-Bego."
    },
    heavy_cool: {
      title: "Full Cooling (High Load)",
      summary: "Compressor is ramping hard to reach the setpoint quickly. Power is temporarily high and will taper down near target.",
      hint: "Keep doors and windows closed so the inverter drops to efficient cruising speed sooner."
    },
    holding: {
      title: "Holding Setpoint Smoothly",
      summary: "Room temperature matches target and the inverter is modulating smoothly without frequent stop-start cycles.",
      hint: "Most efficient operating zone for steady comfort and low electricity cost."
    },
    cooling: {
      title: "Steady Cooling",
      summary: "Compressor is actively bringing room temperature down toward target at medium frequency.",
      hint: "Check the Live chart to monitor room temperature (T1) drop rate."
    }
  };

  function tr(key, vars) {
    let s = (I18N[lang] && I18N[lang][key]) || I18N.id[key] || key;
    if (vars) {
      for (const [k, v] of Object.entries(vars)) {
        s = s.replaceAll("{" + k + "}", String(v));
      }
    }
    return s;
  }

  function translateCoilHealth(v) {
    if (lang === "id") return v || "--";
    const map = { "Sangat Dingin": "Very Cold", "Baik": "Good", "Sedang": "Moderate", "Lemah": "Weak", "Standby": "Standby" };
    return map[v] || v || "--";
  }

  function translateTrendLabel(v) {
    if (lang === "id") return v || "Mengamati";
    const map = { "Mengamati": "Observing", "Turun": "Dropping", "Naik": "Rising", "Stabil": "Steady" };
    return map[v] || v || "Observing";
  }

  function translateAutoNote(note) {
    if (!note) return tr("auto_default_note");
    if (lang === "id") return note;
    if (note.includes("Nonaktif")) return "Disabled (full manual control)";
    if (note.includes("Siaga memantau")) return "Standby: monitoring temperature & compressor Hz";
    if (note.includes("jeda keamanan")) {
      const m = note.match(/(d+)s*mnt/);
      return "Standby (safety cooldown " + (m ? m[1] + " min" : "") + ")";
    }
    if (note.includes("mengamati kompresor tertahan")) {
      const m = note.match(/(([^)]+))/);
      const t = m ? m[1].replace("sebelum Turbo", "before Turbo").replace("d", "s") : "";
      return "Anti-Bego watching stalled compressor (" + t + ")";
    }
    if (note.includes("Anti-Bego aktif")) {
      const m = note.match(/(d+)s*mnt/);
      return "Anti-Bego active: Turbo boosting compressor" + (m ? " (max " + m[1] + " min left)" : "");
    }
    if (note.includes("Boost selesai")) return "Boost complete, returned to normal (cooldown)";
    if (note.includes("Anti-Overcool aktif")) return "Anti-Overcool active: target shifted +1 °C temporarily";
    if (note.includes("Anti-Overcool mengamati")) return "Anti-Overcool watching minimum floor compressor";
    if (note.includes("Jeda 3 mnt")) return "3-min safety pause after manual control";
    return note;
  }

  const fmtIDR = (n) => "Rp " + Math.round(n || 0).toLocaleString(I18N[lang].locale);
  const fmtNum = (n, dec = 1) =>
    typeof n === "number" && !Number.isNaN(n)
      ? n.toLocaleString(I18N[lang].locale, { minimumFractionDigits: dec, maximumFractionDigits: dec })
      : "--";

  function showToast(msg) {
    const el = $("toast");
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      el.hidden = true;
    }, 2800);
  }

  function applyStaticTranslations() {
    document.documentElement.lang = lang;
    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const key = el.getAttribute("data-i18n");
      if (key) el.textContent = tr(key);
    });
    const isDark = document.documentElement.getAttribute("data-theme") === "dark";
    $("theme-label").textContent = isDark ? tr("theme_light") : tr("theme_dark");
    $("btn-temp-down").textContent = lang === "en" ? "-0.5" : "-0,5";
    $("btn-temp-up").textContent = lang === "en" ? "+0.5" : "+0,5";

    document.querySelectorAll(".lang-btn").forEach((b) => {
      b.setAttribute("aria-pressed", String(b.dataset.lang === lang));
    });

    if (currentStatus) renderStatus(currentStatus);
    if (currentHistory) {
      renderCalendar();
      if (activeView === "charts") renderChart();
    }
  }

  function applyStripPrefs() {
    let anyVisible = false;
    document.querySelectorAll("#quick-strip .quick-item").forEach((el) => {
      const key = el.dataset.strip;
      const show = Boolean(stripPrefs[key]);
      el.hidden = !show;
      if (show) anyVisible = true;
    });
    const strip = $("quick-strip");
    if (strip) strip.hidden = !anyVisible;

    document.querySelectorAll(".strip-toggle").forEach((cb) => {
      cb.checked = Boolean(stripPrefs[cb.dataset.stripKey]);
    });
  }

  // Category view switcher (desktop top nav + mobile bottom nav)
  function setActiveView(view) {
    if (!["remote", "power", "sensor", "charts"].includes(view)) view = "remote";
    activeView = view;
    localStorage.setItem("midea-view", view);

    document.querySelectorAll(".view-pane").forEach((pane) => {
      pane.hidden = pane.dataset.viewPane !== view;
    });

    document.querySelectorAll(".nav-tab, .bnav-btn").forEach((btn) => {
      if (btn.dataset.view === view) {
        btn.setAttribute("aria-current", "page");
      } else {
        btn.removeAttribute("aria-current");
      }
    });

    if (view === "charts" && currentHistory) {
      renderChart();
    } else if (view === "power" && currentHistory) {
      renderCalendar();
    }
  }

  document.querySelectorAll(".nav-tab, .bnav-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      setActiveView(btn.dataset.view);
      window.scrollTo({ top: 0, behavior: "instant" });
    });
  });

  // Theme management
  function applyTheme(theme) {
    const isDark = theme === "dark";
    document.documentElement.setAttribute("data-theme", isDark ? "dark" : "light");
    $("btn-theme").setAttribute("aria-pressed", String(isDark));
    $("theme-label").textContent = isDark ? tr("theme_light") : tr("theme_dark");
    $("icon-theme").innerHTML = isDark
      ? '<circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/>'
      : '<path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/>';
    const metaTheme = $("meta-theme-color");
    if (metaTheme) metaTheme.setAttribute("content", isDark ? "#0E1417" : "#F5F8FA");
    document.querySelectorAll(".theme-opt-btn").forEach((b) => {
      b.setAttribute("aria-pressed", String(b.dataset.themeOpt === (isDark ? "dark" : "light")));
    });
    localStorage.setItem("midea-theme", isDark ? "dark" : "light");
    if (currentHistory && activeView === "charts") renderChart();
  }

  const savedTheme = localStorage.getItem("midea-theme") ||
    (window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light");
  applyTheme(savedTheme);

  $("btn-theme").addEventListener("click", () => {
    const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
    applyTheme(next);
  });

  function setControlsDisabled(disabled) {
    busy = disabled;
    document.querySelectorAll(".thermostat-panel button, .thermostat-panel input").forEach((el) => {
      el.disabled = disabled;
    });
  }

  function displayRoomTemp(data) {
    const st = data.state || {};
    const raw = Number(data.follow_me_temp || 0);
    const age = Date.now() / 1000 - Number((data.follow_me_updated_at || 0));
    const useSensor = Boolean(st.follow_me) && raw >= 5 && raw <= 45 && age >= 0 && age < 300 && data.follow_me_sensor_online !== false;
    return useSensor ? raw : Number(st.indoor_temp || 0);
  }

  function updateFollowMeBadges(isFollowMe, sensor) {
    const shortLabel = isFollowMe ? tr("fm_short_on") : tr("fm_short_off");
    const fullLabel = isFollowMe ? tr("fm_full_on") : tr("fm_full_off");

    [$("q-fm-badge"), $("hero-fm-badge"), $("fm-card-badge")].forEach((el) => {
      if (!el) return;
      el.textContent = shortLabel;
      el.classList.toggle("is-followme", Boolean(isFollowMe));
    });

    const cardBadge = $("fm-card-badge");
    const espOfflineWarn = Boolean(isFollowMe && sensor && !sensor.esp_online);
    if (cardBadge) {
      cardBadge.classList.toggle("is-warn", espOfflineWarn);
    }

    const warnEl = $("fm-card-warn");
    if (warnEl) {
      warnEl.hidden = !espOfflineWarn;
      if (espOfflineWarn) warnEl.textContent = tr("fm_esp_warn");
    }

    const cardDesc = $("fm-card-desc");
    if (cardDesc) {
      cardDesc.textContent = isFollowMe ? tr("fm_desc_on") : tr("fm_desc_off");
    }

    const humEl = $("fm-card-hum");
    if (humEl) {
      const age = Date.now() / 1000 - Number((sensor && sensor.updated_at) || 0);
      const humidity = age >= 0 && age < 300 ? Number((sensor && sensor.humidity) || 0) : 0;
      humEl.hidden = !(isFollowMe && humidity > 0);
      if (!humEl.hidden) humEl.textContent = tr("fm_hum", { hum: humidity.toFixed(1) });
    }

    const espEl = $("fm-esp-status");
    if (espEl && sensor) {
      const online = Boolean(sensor.esp_online);
      espEl.textContent = tr(online ? "fm_esp_on" : "fm_esp_off");
      espEl.classList.toggle("is-online", online);
    }

    const sensorEl = $("fm-sensor-status");
    if (sensorEl && sensor) {
      const online = Boolean(sensor.sensor_online);
      let text = tr(online ? "fm_sensor_on" : "fm_sensor_off");
      const pct = Number(sensor.battery || 0);
      if (online && pct > 0) text += " · " + tr("fm_battery", { pct: Math.round(pct) });
      sensorEl.textContent = text;
      sensorEl.classList.toggle("is-online", online);
    }

    const fmBtn = $("btn-followme");
    if (fmBtn) {
      fmBtn.textContent = isFollowMe ? tr("fm_btn_on") : tr("fm_btn_off");
      fmBtn.setAttribute("aria-pressed", String(Boolean(isFollowMe)));
    }

    const sensorSub = $("s-indoor-src");
    if (sensorSub) {
      sensorSub.textContent = fullLabel;
      sensorSub.classList.toggle("is-followme", Boolean(isFollowMe));
    }
  }

  function renderStatus(data) {
    currentStatus = data;
    $("loading-panel").hidden = true;
    $("dashboard").hidden = false;

    const badge = $("conn-badge");
    const errBanner = $("error-banner");

    if (data.online) {
      badge.className = "status-badge is-online";
      $("conn-text").textContent = tr("online");
      errBanner.hidden = true;
    } else {
      badge.className = "status-badge is-offline";
      $("conn-text").textContent = tr("offline");
      errBanner.hidden = false;
      $("error-detail").textContent = data.last_error || tr("err_conn_detail");
    }

    const st = data.state || {};
    const roomTemp = displayRoomTemp(data);
    const hz = Number(st.compressor_freq || 0);
    const rpm = Number(st.indoor_fan_rpm || 0);

    // Quick summary strip (5 items, toggleable in Settings)
    $("q-t1").textContent = fmtNum(roomTemp, 1) + " °C";
    $("q-target").textContent = fmtNum(st.target_temp, 1) + " °C";
    $("q-watt").textContent = data.estimated_watt !== null && data.estimated_watt !== undefined
      ? Math.round(data.estimated_watt).toLocaleString(I18N[lang].locale) + " W"
      : "-- W";
    $("q-hz").textContent = hz + " Hz";
    $("q-rpm").textContent = rpm + " RPM";

    updateFollowMeBadges(Boolean(st.follow_me), {
      humidity: data.follow_me_humidity,
      updated_at: data.follow_me_updated_at,
      esp_online: data.follow_me_esp_online,
      sensor_online: data.follow_me_sensor_online,
      battery: data.follow_me_battery,
    });

    // Remote panel
    $("hero-indoor").textContent = fmtNum(roomTemp, 1) + " °C";

    const tempInput = $("target-temp-input");
    if (tempInput && document.activeElement !== tempInput) {
      tempInput.value = typeof st.target_temp === "number" && st.target_temp >= 16
        ? String(Number(st.target_temp.toFixed(1)))
        : "";
      $("btn-temp-apply").hidden = true;
    }

    const pwrBtn = $("btn-power");
    pwrBtn.setAttribute("aria-pressed", String(Boolean(st.power)));
    $("power-label").textContent = st.power ? tr("power_on") : tr("power_off");

    // Segmented buttons
    document.querySelectorAll(".seg-btn").forEach((btn) => {
      const key = btn.dataset.control;
      const val = Number(btn.dataset.value);
      let active = false;
      if (key === "mode") active = st.mode === val;
      if (key === "fan_speed") {
        if (val === 102) active = st.fan_speed === 102;
        else if (val === 40) active = st.fan_speed > 0 && st.fan_speed <= 40;
        else if (val === 60) active = st.fan_speed > 40 && st.fan_speed <= 60;
        else if (val === 80) active = st.fan_speed > 60 && st.fan_speed <= 100;
      }
      if (key === "swing_mode") {
        active = val === 12 ? (st.swing_mode & 12) !== 0 : (st.swing_mode & 12) === 0;
      }
      btn.classList.toggle("is-active", active);
      btn.setAttribute("aria-pressed", String(active));
    });

    $("btn-eco").setAttribute("aria-pressed", String(Boolean(st.eco)));
    $("btn-turbo").setAttribute("aria-pressed", String(Boolean(st.turbo)));
    $("btn-sleep").setAttribute("aria-pressed", String(Boolean(st.sleep)));
    $("btn-display").setAttribute("aria-pressed", String(Boolean(st.display_on)));

    // Power & Cost
    $("tariff-chip").textContent = "Rp " + fmtNum(data.tariff_idr, 2) + "/kWh";

    if (data.estimated_watt !== null && data.estimated_watt !== undefined) {
      $("watt-value").textContent = Math.round(data.estimated_watt).toLocaleString(I18N[lang].locale);
      if (data.cost_per_hour_idr !== null && data.cost_per_hour_idr !== undefined) {
        $("watt-rate").textContent = "~" + fmtIDR(data.cost_per_hour_idr) + " " + tr("per_hour");
      } else {
        $("watt-rate").textContent = "-- " + tr("per_hour");
      }
    } else {
      $("watt-value").textContent = "--";
      $("watt-rate").textContent = tr("waiting_power");
    }

    timerOffAt = Number(data.timer_off_at || 0);
    renderTimerCountdown();

    const au = data.automation || {};
    $("btn-anti-bego").setAttribute("aria-pressed", String(Boolean(au.anti_bego)));
    $("btn-anti-overcool").setAttribute("aria-pressed", String(Boolean(au.anti_overcool)));
    const aBadge = $("auto-badge");
    if (au.active_action === "boost") {
      aBadge.textContent = tr("auto_boost");
      aBadge.classList.add("is-active");
    } else if (au.active_action === "guard") {
      aBadge.textContent = tr("auto_guard");
      aBadge.classList.add("is-active");
    } else if (au.anti_bego || au.anti_overcool) {
      aBadge.textContent = tr("auto_standby");
      aBadge.classList.add("is-active");
    } else {
      aBadge.textContent = tr("auto_manual");
      aBadge.classList.remove("is-active");
    }
    $("auto-note").textContent = translateAutoNote(au.note);

    if (data.watt_source === "direct") {
      $("watt-source-note").textContent = tr("watt_src_direct");
    } else if (data.watt_source === "standby") {
      $("watt-source-note").textContent = tr("watt_src_standby");
    } else if (data.watt_source === "delta") {
      $("watt-source-note").textContent = tr("watt_src_delta", { s: data.watt_wait_sec });
    } else {
      $("watt-source-note").textContent = tr("watt_src_wait", { s: data.watt_wait_sec });
    }

    $("comp-hz-hero").textContent = hz + " Hz";
    const pct = Math.min(100, Math.round((hz / 90) * 100));
    $("comp-bar-fill").style.width = pct + "%";
    $("comp-bar-track").setAttribute("aria-valuenow", String(hz));

    $("today-cost").textContent = fmtIDR(data.today_cost_idr);
    $("today-kwh").textContent = fmtNum(data.today_kwh, 2) + " kWh";
    $("month-cost").textContent = fmtIDR(data.month_cost_idr);
    $("month-kwh").textContent = fmtNum(data.month_kwh, 2) + " kWh";
    $("total-kwh").textContent = fmtNum(st.total_energy_kwh, 2) + " kWh";

    if (data.last_updated > 0) {
      const dt = new Date(data.last_updated * 1000);
      $("last-updated-text").textContent = tr("updated_prefix") + " " + dt.toLocaleTimeString(I18N[lang].locale);
    }

    // 6-sensor strip
    $("s-indoor").textContent = fmtNum(roomTemp, 1) + " °C";
    $("s-evap").textContent = fmtNum(st.indoor_coil_temp, 1) + " °C";
    $("s-cond").textContent = fmtNum(st.outdoor_coil_temp, 1) + " °C";
    $("s-outdoor").textContent = fmtNum(st.outdoor_temp, 1) + " °C";
    $("s-comp").textContent = hz + " Hz";
    $("s-rpm").textContent = rpm + " RPM";

    // Diagnosis panel
    const dg = data.diagnosis || null;
    if (dg) {
      const dBadge = $("diag-badge");
      dBadge.className = "diag-badge" + (dg.tone === "cool" ? " tone-cool" : dg.tone === "warn" ? " tone-warn" : "");
      dBadge.textContent = dg.tone === "warn" ? tr("diag_warn") : dg.tone === "cool" ? tr("diag_cool") : tr("diag_standby");

      const enPack = lang === "en" && DIAG_EN[dg.code] ? DIAG_EN[dg.code] : null;
      $("diag-title").textContent = enPack ? enPack.title : (dg.title || "--");
      $("diag-summary").textContent = enPack ? enPack.summary : (dg.summary || "");
      const hintTxt = enPack ? enPack.hint : dg.hint;
      $("diag-hint").textContent = hintTxt ? tr("diag_hint_prefix") + hintTxt : "";

      const fmtSigned = (v) => (v > 0 ? "+" : "") + fmtNum(v, 1) + " °C";
      $("d-delta-target").textContent = fmtSigned(dg.delta_target);
      $("d-delta-coil").textContent = fmtNum(dg.delta_coil, 1) + " °C (" + translateCoilHealth(dg.coil_health) + ")";
      $("d-delta-out").textContent = fmtSigned(dg.delta_outdoor);

      const tLbl = translateTrendLabel(dg.trend_label);
      const trendText = dg.trend_label === "Mengamati"
        ? tLbl
        : tLbl + " (" + fmtSigned(dg.trend_delta_10m) + ")";
      $("d-trend").textContent = trendText;
      $("diag-trend-meta").textContent = tr("diag_trend_prefix") + trendText;
    }

    const hasWarn = Boolean(dg && dg.tone === "warn");
    document.querySelectorAll('[data-view="sensor"] .nav-warn-dot').forEach((dot) => {
      dot.hidden = !hasWarn;
    });

    renderPeriodComparison();

    // Device footer & modal info
    $("footer-device").textContent = data.device_ip ? "Midea LAN Monitor (" + data.device_ip + ")" : "Midea LAN Monitor";
    $("info-name").textContent = data.device_name || "--";
    $("info-ip").textContent = data.device_ip || "--";
    $("info-sn").textContent = data.device_sn || "--";
  }

  function applyDeltaBadge(el, curVal, prevVal, key) {
    if (!el) return;
    if (!prevVal || prevVal <= 0 || typeof curVal !== "number") {
      el.hidden = true;
      el.className = "cost-delta num";
      return;
    }
    const pct = Math.round(((curVal - prevVal) / prevVal) * 100);
    const sign = pct > 0 ? "+" : "";
    el.textContent = tr(key, { pct: sign + pct + "%" });
    el.className = "cost-delta num" + (pct > 0 ? " is-up" : pct < 0 ? " is-down" : "");
    el.hidden = false;
  }

  function renderPeriodComparison() {
    if (!currentStatus || !currentHistory) return;
    const daily = currentHistory.daily || [];
    const ydayDate = new Date();
    ydayDate.setDate(ydayDate.getDate() - 1);
    const ydayKey = toLocalDateKey(ydayDate);
    const ydayRec = daily.find((d) => d.date === ydayKey);
    applyDeltaBadge($("today-delta"), currentStatus.today_kwh, ydayRec ? ydayRec.used_kwh : 0, "delta_vs_yday");

    const now = new Date();
    const pmDate = new Date(now.getFullYear(), now.getMonth() - 1, 1);
    const pmPrefix = pmDate.getFullYear() + "-" + String(pmDate.getMonth() + 1).padStart(2, "0");
    const prevMoKwh = daily.reduce((sum, d) => (d.date && d.date.startsWith(pmPrefix) ? sum + (d.used_kwh || 0) : sum), 0);
    applyDeltaBadge($("month-delta"), currentStatus.month_kwh, prevMoKwh, "delta_vs_prev_mo");
  }

  function formatCountdown(sec) {
    const s = Math.max(0, Math.floor(sec));
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const r = s % 60;
    return String(h).padStart(2, "0") + ":" + String(m).padStart(2, "0") + ":" + String(r).padStart(2, "0");
  }

  function renderTimerCountdown() {
    const el = $("timer-status");
    const cancelBtn = $("btn-timer-cancel");
    if (!el || !cancelBtn) return;
    const rem = timerOffAt > 0 ? timerOffAt - Math.floor(Date.now() / 1000) : 0;
    if (rem > 0) {
      const offTime = new Date(timerOffAt * 1000).toLocaleTimeString(I18N[lang].locale, { hour: "2-digit", minute: "2-digit" });
      el.textContent = tr("timer_in") + " " + formatCountdown(rem) + " (" + offTime + ")";
      el.classList.add("is-active");
      cancelBtn.hidden = false;
    } else {
      timerOffAt = 0;
      el.textContent = tr("timer_off");
      el.classList.remove("is-active");
      cancelBtn.hidden = true;
    }
  }
  setInterval(renderTimerCountdown, 1000);

  // =========================
  // MONTHLY POWER CALENDAR
  // =========================
  function renderCalendar() {
    const gridEl = $("cal-grid");
    const wdEl = $("cal-weekdays");
    const monthLbl = $("cal-month-label");
    const monthSum = $("cal-month-summary");
    if (!gridEl || !wdEl) return;

    const loc = I18N[lang].locale;
    const dailyList = (currentHistory && currentHistory.daily) || [];
    const tariff = (currentHistory && currentHistory.tariff_idr) || (currentStatus && currentStatus.tariff_idr) || 1444.7;

    const byDate = Object.create(null);
    dailyList.forEach((d) => {
      byDate[d.date] = d;
    });

    const firstDay = new Date(calYear, calMonth, 1);
    const monthName = firstDay.toLocaleDateString(loc, { month: "long", year: "numeric" });
    monthLbl.textContent = monthName;

    wdEl.innerHTML = I18N[lang].weekdays.map((w) => '<span class="cal-wd">' + w + "</span>").join("");

    // Monday-first weekday offset (0=Mon .. 6=Sun)
    const startPad = (firstDay.getDay() + 6) % 7;
    const daysInMonth = new Date(calYear, calMonth + 1, 0).getDate();
    const todayKey = toLocalDateKey(new Date());
    const monthPrefix = calYear + "-" + String(calMonth + 1).padStart(2, "0") + "-";

    let monthKwh = 0;
    let recordedDays = 0;
    let maxDayKwh = 0;
    for (let d = 1; d <= daysInMonth; d++) {
      const key = monthPrefix + String(d).padStart(2, "0");
      const rec = byDate[key];
      if (rec && rec.used_kwh > 0) {
        monthKwh += rec.used_kwh;
        recordedDays++;
        if (rec.used_kwh > maxDayKwh) maxDayKwh = rec.used_kwh;
      }
    }

    monthSum.textContent = recordedDays > 0
      ? tr("cal_month_sum", { m: monthName, kwh: fmtNum(monthKwh, 2), cost: fmtIDR(monthKwh * tariff), n: recordedDays })
      : tr("cal_month_empty", { m: monthName });

    let cells = "";
    for (let i = 0; i < startPad; i++) {
      cells += '<div class="cal-pad" aria-hidden="true"></div>';
    }

    for (let d = 1; d <= daysInMonth; d++) {
      const key = monthPrefix + String(d).padStart(2, "0");
      const rec = byDate[key];
      const kwh = rec ? Number(rec.used_kwh || 0) : 0;
      const cost = kwh * tariff;
      let cls = "cal-cell";
      if (kwh <= 0) {
        cls += " is-empty";
      } else if (kwh >= Math.max(4, maxDayKwh * 0.7)) {
        cls += " lvl-2";
      } else {
        cls += " lvl-1";
      }
      if (key === todayKey) cls += " is-today";
      if (key === selectedCalDate) cls += " is-selected";

      const valText = kwh > 0 ? fmtNum(kwh, 1) + "k" : "-";
      const subText = kwh > 0 ? Math.round(cost / 1000) + "rb" : "";
      cells +=
        '<button type="button" class="' + cls + '" data-cal-date="' + key + '" aria-pressed="' + String(key === selectedCalDate) + '">' +
          '<span class="cal-day-num num">' + d + "</span>" +
          '<span class="cal-day-val num">' + valText + "</span>" +
          (subText ? '<span class="cal-day-sub num">' + subText + "</span>" : "") +
        "</button>";
    }

    gridEl.innerHTML = cells;
    gridEl.querySelectorAll(".cal-cell").forEach((btn) => {
      btn.addEventListener("click", () => {
        selectedCalDate = btn.dataset.calDate;
        renderCalendar();
      });
    });

    // Selected date detail card
    const parts = (selectedCalDate || todayKey).split("-").map(Number);
    const selObj = parts.length === 3 ? new Date(parts[0], parts[1] - 1, parts[2]) : new Date();
    $("cal-detail-date").textContent = selObj.toLocaleDateString(loc, {
      weekday: "long",
      day: "numeric",
      month: "long",
      year: "numeric"
    });

    const selRec = byDate[selectedCalDate];
    if (!selRec || (selRec.used_kwh <= 0 && (!selRec.hours || !selRec.hours.some((v) => v >= MIN_ACTIVE_HOUR_KWH)))) {
      $("cal-detail-meter").textContent = "";
      $("cal-detail-kwh").textContent = "0,00 kWh".replace(",", lang === "en" ? "." : ",");
      $("cal-detail-cost").textContent = fmtIDR(0);
      $("cal-detail-hours-cnt").textContent = "0 " + tr("cal_hours_unit");
      $("cal-hours-wrap").innerHTML = '<p class="cal-hours-empty">' + tr("cal_no_data") + "</p>";
      return;
    }

    const hrs = selRec.hours || [];
    const activeHrs = [];
    for (let h = 0; h < 24; h++) {
      if ((hrs[h] || 0) >= MIN_ACTIVE_HOUR_KWH) activeHrs.push({ h, kwh: hrs[h] });
    }

    $("cal-detail-meter").textContent = selRec.start_kwh > 0
      ? tr("cal_meter_range", { a: fmtNum(selRec.start_kwh, 2), b: fmtNum(selRec.end_kwh, 2) })
      : "";
    $("cal-detail-kwh").textContent = fmtNum(selRec.used_kwh, 2) + " kWh";
    $("cal-detail-cost").textContent = fmtIDR(selRec.used_kwh * tariff);
    $("cal-detail-hours-cnt").textContent = activeHrs.length + " " + tr("cal_hours_unit");

    if (activeHrs.length === 0) {
      $("cal-hours-wrap").innerHTML = "";
    } else {
      $("cal-hours-wrap").innerHTML =
        '<p class="cal-hours-empty">' + tr("cal_hours_title") + "</p>" +
        '<div class="cal-hours-list">' +
        activeHrs.map((r) =>
          '<div class="cal-hour-chip num">' +
            "<span>" + String(r.h).padStart(2, "0") + ":00</span>" +
            "<strong>" + fmtNum(r.kwh, 2) + " kWh</strong>" +
          "</div>"
        ).join("") +
        "</div>";
    }
  }

  $("cal-prev").addEventListener("click", () => {
    calMonth--;
    if (calMonth < 0) {
      calMonth = 11;
      calYear--;
    }
    renderCalendar();
  });

  $("cal-next").addEventListener("click", () => {
    calMonth++;
    if (calMonth > 11) {
      calMonth = 0;
      calYear++;
    }
    renderCalendar();
  });

  $("cal-today").addEventListener("click", () => {
    const now = new Date();
    calYear = now.getFullYear();
    calMonth = now.getMonth();
    selectedCalDate = toLocalDateKey(now);
    renderCalendar();
  });

  // =========================
  // TABLES & CHARTS
  // =========================
  function sortArrow(col) {
    if (tableSort.col !== col) return "";
    return tableSort.dir === "asc" ? " \u2191" : " \u2193";
  }

  function sortTh(col, label, isNum) {
    return "<th" + (isNum ? ' class="num"' : "") + '><button type="button" class="th-sort" data-sort-col="' + col + '">' + label + sortArrow(col) + "</button></th>";
  }

  function renderTable(mode, payload) {
    const head = $("table-head");
    const body = $("table-body");
    const heading = $("table-heading");
    const meta = $("table-meta");
    const exportBtn = $("btn-export-csv");
    const loc = I18N[lang].locale;

    if (tableSort.mode !== mode) {
      tableSort = { mode, col: mode === "live" ? "ts" : mode === "hourly" ? "hour" : "date", dir: "desc" };
    }
    const mul = tableSort.dir === "asc" ? 1 : -1;

    if (mode === "live") {
      const rangeLbl = liveRangeMin === 240 ? tr("r_4h") : liveRangeMin === 60 ? tr("r_1h") : tr("r_30m");
      heading.textContent = tr("tbl_live_h", { r: rangeLbl });
      head.innerHTML =
        "<tr>" +
        sortTh("ts", tr("tbl_col_time"), false) +
        sortTh("indoor_temp", tr("tbl_col_t1"), true) +
        sortTh("target_temp", tr("tbl_col_tgt"), true) +
        sortTh("compressor_freq", tr("tbl_col_comp"), true) +
        sortTh("estimated_watt", tr("tbl_col_watt"), true) +
        "</tr>";

      const pts = payload || [];
      if (pts.length === 0) {
        meta.textContent = tr("tbl_no_sample");
        body.innerHTML = '<tr><td colspan="5">' + tr("tbl_wait_sample") + "</td></tr>";
        lastTableExport = { mode, headers: [], rows: [] };
        if (exportBtn) exportBtn.disabled = true;
        return;
      }

      const step = Math.max(1, Math.floor(pts.length / 20));
      const rows = [];
      for (let i = pts.length - 1; i >= 0; i -= step) {
        rows.push(pts[i]);
        if (rows.length >= 24) break;
      }
      rows.sort((a, b) => {
        const av = a[tableSort.col] ?? -1;
        const bv = b[tableSort.col] ?? -1;
        return (av - bv) * mul;
      });
      meta.textContent = tr("tbl_pts_meta", { n: rows.length });
      lastTableExport = {
        mode,
        headers: [tr("tbl_col_time"), tr("tbl_col_t1"), tr("tbl_col_tgt"), tr("tbl_col_comp"), tr("tbl_col_watt")],
        rows: rows.map((p) => [
          new Date(p.ts * 1000).toISOString(),
          p.indoor_temp,
          p.target_temp,
          p.compressor_freq,
          p.estimated_watt !== null && p.estimated_watt !== undefined ? Math.round(p.estimated_watt) : ""
        ])
      };
      if (exportBtn) exportBtn.disabled = false;

      body.innerHTML = rows.map((p) => {
        const tm = new Date(p.ts * 1000).toLocaleTimeString(loc, { hour: "2-digit", minute: "2-digit", second: "2-digit" });
        const w = p.estimated_watt !== null && p.estimated_watt !== undefined ? Math.round(p.estimated_watt) + " W" : "--";
        return "<tr>" +
          '<td class="num">' + tm + "</td>" +
          '<td class="num">' + fmtNum(p.indoor_temp, 1) + " °C</td>" +
          '<td class="num">' + fmtNum(p.target_temp, 1) + " °C</td>" +
          '<td class="num">' + p.compressor_freq + " Hz</td>" +
          '<td class="num">' + w + "</td>" +
          "</tr>";
      }).join("");
      return;
    }

    if (mode === "hourly") {
      heading.textContent = tr("tbl_hourly_h");
      head.innerHTML =
        "<tr>" +
        sortTh("hour", tr("tbl_col_hour"), false) +
        sortTh("kwh", tr("tbl_col_kwh"), true) +
        sortTh("cost", tr("tbl_col_cost"), true) +
        "</tr>";
      const hours = (payload && payload.hours) || [];
      const tariff = (payload && payload.tariff) || 0;
      const active = [];
      for (let h = 23; h >= 0; h--) {
        if ((hours[h] || 0) >= MIN_ACTIVE_HOUR_KWH) active.push({ hour: h, kwh: hours[h], cost: hours[h] * tariff });
      }
      if (active.length === 0) {
        meta.textContent = tr("tbl_hourly_empty_meta");
        body.innerHTML = '<tr><td colspan="3">' + tr("tbl_hourly_empty_row") + "</td></tr>";
        lastTableExport = { mode, headers: [], rows: [] };
        if (exportBtn) exportBtn.disabled = true;
        return;
      }
      active.sort((a, b) => ((a[tableSort.col] || 0) - (b[tableSort.col] || 0)) * mul);
      meta.textContent = tr("tbl_hourly_meta", { n: active.length });
      lastTableExport = {
        mode,
        headers: [tr("tbl_col_hour"), tr("tbl_col_kwh"), tr("tbl_col_cost")],
        rows: active.map((r) => [
          String(r.hour).padStart(2, "0") + ":00 - " + String(r.hour).padStart(2, "0") + ":59",
          r.kwh.toFixed(2),
          Math.round(r.cost)
        ])
      };
      if (exportBtn) exportBtn.disabled = false;
      body.innerHTML = active.map((r) =>
        "<tr>" +
          '<td class="num">' + String(r.hour).padStart(2, "0") + ":00 - " + String(r.hour).padStart(2, "0") + ":59</td>" +
          '<td class="num">' + fmtNum(r.kwh, 2) + " kWh</td>" +
          '<td class="num">' + fmtIDR(r.cost) + "</td>" +
        "</tr>"
      ).join("");
      return;
    }

    heading.textContent = tr("tbl_daily_h");
    head.innerHTML =
      "<tr>" +
      sortTh("date", tr("tbl_col_date"), false) +
      sortTh("used_kwh", tr("tbl_col_kwh"), true) +
      sortTh("cost", tr("tbl_col_cost"), true) +
      "</tr>";
    const tariff = (payload && payload.tariff) || 0;
    const daily = ((payload && payload.daily) || []).map((d) => ({
      date: d.date,
      used_kwh: d.used_kwh,
      cost: d.used_kwh * tariff
    }));
    if (daily.length === 0) {
      meta.textContent = tr("tbl_daily_empty_meta");
      body.innerHTML = '<tr><td colspan="3">' + tr("tbl_daily_empty_row") + "</td></tr>";
      lastTableExport = { mode, headers: [], rows: [] };
      if (exportBtn) exportBtn.disabled = true;
      return;
    }
    daily.sort((a, b) => {
      if (tableSort.col === "date") return a.date.localeCompare(b.date) * mul;
      return (a[tableSort.col] - b[tableSort.col]) * mul;
    });
    meta.textContent = tr("tbl_daily_meta", { n: daily.length });
    lastTableExport = {
      mode,
      headers: [tr("tbl_col_date"), tr("tbl_col_kwh"), tr("tbl_col_cost")],
      rows: daily.map((d) => [d.date, d.used_kwh.toFixed(2), Math.round(d.cost)])
    };
    if (exportBtn) exportBtn.disabled = false;
    body.innerHTML = daily.map((d) =>
      "<tr>" +
        '<td class="num">' + d.date + "</td>" +
        '<td class="num">' + fmtNum(d.used_kwh, 2) + " kWh</td>" +
        '<td class="num">' + fmtIDR(d.cost) + "</td>" +
      "</tr>"
    ).join("");
  }

  function renderChart() {
    const svg = $("chart-svg");
    const scrollEl = $("chart-scroll");
    const emptyEl = $("chart-empty");
    const legendEl = $("chart-legend");
    const readoutEl = $("chart-readout");
    const rangeGroup = $("range-group");
    const loc = I18N[lang].locale;
    chartMeta = null;

    if (rangeGroup) {
      rangeGroup.hidden = activeTab !== "live";
    }

    // At 1x zoom enable direct touch-drag scrubbing; at 2x/3x enable smooth horizontal panning
    if (scrollEl) scrollEl.classList.toggle("is-zoom-1", chartZoom === 1);
    svg.classList.toggle("is-scrub", chartZoom === 1);

    const cs = getComputedStyle(document.documentElement);
    const cAccent = cs.getPropertyValue("--accent").trim();
    const cThermal = cs.getPropertyValue("--thermal").trim();
    const cInk = cs.getPropertyValue("--ink").trim();
    const cMuted = cs.getPropertyValue("--ink-muted").trim();
    const cBorder = cs.getPropertyValue("--border").trim();
    const cPower = cs.getPropertyValue("--power-on").trim();

    if (!currentHistory) {
      svg.hidden = true;
      emptyEl.hidden = false;
      $("chart-empty-msg").textContent = tr("chart_loading");
      readoutEl.textContent = "";
      return;
    }

    const isNarrow = window.innerWidth <= 600;
    const containerW = scrollEl ? scrollEl.clientWidth : 0;
    const baseW = Math.max(isNarrow ? 320 : 600, Math.round(containerW || (isNarrow ? 360 : 960)));
    const H = isNarrow ? 250 : 270;
    const W = Math.round(baseW * chartZoom);
    const padL = isNarrow ? 38 : 46;
    const padR = isNarrow ? 50 : 56;
    const padT = 18;
    const padB = 30;
    const plotW = W - padL - padR;
    const plotH = H - padT - padB;
    const fontSz = isNarrow ? 10.5 : 11;

    svg.setAttribute("viewBox", "0 0 " + W + " " + H);
    svg.style.width = W + "px";
    svg.style.height = H + "px";

    if (activeTab === "live") {
      const rawPts = (currentHistory.live || []).filter((p) => p.indoor_temp > 0 && p.target_temp >= 16);
      const latestTS = rawPts.length > 0 ? rawPts[rawPts.length - 1].ts : Math.floor(Date.now() / 1000);
      const cutoffTS = latestTS - liveRangeMin * 60;
      const pts = rawPts.filter((p) => p.ts >= cutoffTS);

      $("chart-subtitle").textContent = chartZoom === 1 ? tr("chart_live_sub_1x") : tr("chart_live_sub_zoom");
      const hasWatt = pts.some((p) => p.estimated_watt !== null && p.estimated_watt !== undefined);
      const maxW = hasWatt ? Math.max(800, ...pts.map((p) => (p.estimated_watt || 0))) : 800;

      legendEl.innerHTML =
        '<span class="legend-item"><span class="legend-swatch" style="background:' + cAccent + '"></span>' + tr("leg_room") + "</span>" +
        '<span class="legend-item"><span class="legend-swatch" style="background:' + cThermal + '"></span>' + tr("leg_target") + "</span>" +
        '<span class="legend-item"><span class="legend-swatch" style="background:' + cPower + '"></span>' + tr("leg_comp") + "</span>" +
        (hasWatt ? '<span class="legend-item"><span class="legend-swatch" style="background:' + cInk + '"></span>' + tr("leg_watt_max", { w: Math.round(maxW) }) + "</span>" : "");

      renderTable("live", pts);

      if (pts.length < 2) {
        svg.hidden = true;
        emptyEl.hidden = false;
        $("chart-empty-msg").textContent = tr("chart_live_wait", { n: pts.length });
        readoutEl.textContent = "";
        return;
      }

      emptyEl.hidden = true;
      svg.hidden = false;

      const temps = pts.flatMap((p) => [p.indoor_temp, p.target_temp]).filter((v) => v > 0);
      const minT = Math.floor(Math.min(...temps, 18) - 1);
      const maxT = Math.ceil(Math.max(...temps, 30) + 1);
      const spanT = Math.max(2, maxT - minT);

      const xFor = (i) => padL + (i / (pts.length - 1)) * plotW;
      const yTemp = (t) => padT + plotH - ((t - minT) / spanT) * plotH;
      const yHz = (hz) => padT + plotH - (Math.min(90, hz) / 90) * plotH;
      const yWatt = (w) => padT + plotH - (Math.min(maxW, Math.max(0, w)) / maxW) * plotH;

      let out = "";
      for (let k = 0; k <= 4; k++) {
        const y = padT + (k / 4) * plotH;
        const tVal = (maxT - (k / 4) * spanT).toFixed(0);
        const hVal = Math.round(90 - (k / 4) * 90);
        out += '<line x1="' + padL + '" y1="' + y + '" x2="' + (W - padR) + '" y2="' + y + '" stroke="' + cBorder + '" stroke-width="1"/>';
        out += '<text x="' + (padL - 6) + '" y="' + (y + 4) + '" text-anchor="end" font-size="' + fontSz + '" fill="' + cMuted + '">' + tVal + "°</text>";
        out += '<text x="' + (W - padR + 5) + '" y="' + (y + 4) + '" text-anchor="start" font-size="' + fontSz + '" fill="' + cMuted + '">' + hVal + "Hz</text>";
      }

      if (hasWatt) {
        out += '<text x="' + (W - padR - 4) + '" y="' + (padT + 11) + '" text-anchor="end" font-size="' + (fontSz - 0.5) + '" fill="' + cInk + '" fill-opacity="0.65">' + Math.round(maxW) + "W</text>";
        out += '<text x="' + (W - padR - 4) + '" y="' + (padT + plotH / 2 - 4) + '" text-anchor="end" font-size="' + (fontSz - 0.5) + '" fill="' + cInk + '" fill-opacity="0.65">' + Math.round(maxW / 2) + "W</text>";
        let wattPath = "";
        let open = false;
        pts.forEach((p, i) => {
          if (p.estimated_watt !== null && p.estimated_watt !== undefined) {
            wattPath += (open ? " L" : "M") + xFor(i).toFixed(1) + "," + yWatt(p.estimated_watt).toFixed(1);
            open = true;
          } else {
            open = false;
          }
        });
        if (wattPath) {
          out += '<path d="' + wattPath + '" fill="none" stroke="' + cInk + '" stroke-width="1.6" stroke-opacity="0.7" stroke-dasharray="2 3"/>';
        }
      }

      const hzPath = pts.map((p, i) => (i === 0 ? "M" : "L") + xFor(i).toFixed(1) + "," + yHz(p.compressor_freq).toFixed(1)).join(" ");
      const targetPath = pts.map((p, i) => (i === 0 ? "M" : "L") + xFor(i).toFixed(1) + "," + yTemp(p.target_temp).toFixed(1)).join(" ");
      const indoorPath = pts.map((p, i) => (i === 0 ? "M" : "L") + xFor(i).toFixed(1) + "," + yTemp(p.indoor_temp).toFixed(1)).join(" ");

      const areaPath = indoorPath + " L" + xFor(pts.length - 1).toFixed(1) + "," + (padT + plotH).toFixed(1) + " L" + xFor(0).toFixed(1) + "," + (padT + plotH).toFixed(1) + " Z";
      out += '<defs><linearGradient id="t1-grad" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="' + cAccent + '" stop-opacity="0.26"/><stop offset="100%" stop-color="' + cAccent + '" stop-opacity="0"/></linearGradient></defs>';
      out += '<path d="' + areaPath + '" fill="url(#t1-grad)"/>';
      out += '<path d="' + hzPath + '" fill="none" stroke="' + cPower + '" stroke-width="1.9" stroke-linecap="round" stroke-dasharray="5 4"/>';
      out += '<path d="' + targetPath + '" fill="none" stroke="' + cThermal + '" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>';
      out += '<path d="' + indoorPath + '" fill="none" stroke="' + cAccent + '" stroke-width="2.9" stroke-linecap="round" stroke-linejoin="round"/>';

      const idx = selectedChartIdx !== null && selectedChartIdx >= 0 && selectedChartIdx < pts.length
        ? selectedChartIdx
        : pts.length - 1;
      const sel = pts[idx];
      const sx = xFor(idx);
      const syT = yTemp(sel.indoor_temp);

      out += '<line x1="' + sx.toFixed(1) + '" y1="' + padT + '" x2="' + sx.toFixed(1) + '" y2="' + (padT + plotH) + '" stroke="' + cMuted + '" stroke-width="1" stroke-dasharray="3 3"/>';
      out += '<circle cx="' + sx.toFixed(1) + '" cy="' + syT.toFixed(1) + '" r="4.5" fill="' + cAccent + '" stroke="' + cInk + '" stroke-width="1.5"/>';

      const labelCount = Math.max(3, 2 * chartZoom + 1);
      for (let t = 0; t < labelCount; t++) {
        const pi = Math.round((t / (labelCount - 1)) * (pts.length - 1));
        const tx = xFor(pi);
        const anchor = t === 0 ? "start" : t === labelCount - 1 ? "end" : "middle";
        const lbl = new Date(pts[pi].ts * 1000).toLocaleTimeString(loc, { hour: "2-digit", minute: "2-digit" });
        out += '<text x="' + tx.toFixed(1) + '" y="' + (H - 8) + '" text-anchor="' + anchor + '" font-size="' + fontSz + '" fill="' + cMuted + '">' + lbl + "</text>";
      }

      svg.innerHTML = out;
      chartMeta = { type: "live", count: pts.length, padL, plotW, W };

      const selTime = new Date(sel.ts * 1000).toLocaleTimeString(loc, { hour: "2-digit", minute: "2-digit", second: "2-digit" });
      const wStr = sel.estimated_watt !== null && sel.estimated_watt !== undefined
        ? tr("readout_live_w", { w: Math.round(sel.estimated_watt) })
        : "";
      readoutEl.textContent = tr("readout_live", {
        t: selTime,
        t1: fmtNum(sel.indoor_temp, 1),
        tgt: fmtNum(sel.target_temp, 1),
        hz: sel.compressor_freq,
        w: wStr
      });
      return;
    }

    if (activeTab === "hourly") {
      $("chart-subtitle").textContent = tr("chart_hourly_sub");
      legendEl.innerHTML = '<span class="legend-item"><span class="legend-swatch" style="background:' + cAccent + '"></span>' + tr("leg_hourly") + "</span>";

      const hours = (currentHistory.today_hours || []).map((v) => (v >= MIN_ACTIVE_HOUR_KWH ? v : 0));
      renderTable("hourly", { hours, tariff: currentHistory.tariff_idr });

      const maxKwh = Math.max(...hours, 0);
      if (maxKwh <= 0) {
        svg.hidden = true;
        emptyEl.hidden = false;
        $("chart-empty-msg").textContent = tr("chart_hourly_empty");
        readoutEl.textContent = "";
        return;
      }

      emptyEl.hidden = true;
      svg.hidden = false;

      const cap = Math.max(0.1, Math.ceil(maxKwh * 10) / 10);
      let out = "";
      for (let k = 0; k <= 4; k++) {
        const y = padT + (k / 4) * plotH;
        const val = (cap - (k / 4) * cap).toFixed(2);
        out += '<line x1="' + padL + '" y1="' + y + '" x2="' + (W - padR) + '" y2="' + y + '" stroke="' + cBorder + '" stroke-width="1"/>';
        out += '<text x="' + (padL - 6) + '" y="' + (y + 4) + '" text-anchor="end" font-size="' + fontSz + '" fill="' + cMuted + '">' + val + "</text>";
      }

      const barGap = plotW / 24;
      const barW = Math.max(6, barGap - 4);
      hours.forEach((v, h) => {
        const bh = (v / cap) * plotH;
        const slotX = padL + h * barGap;
        const x = slotX + (barGap - barW) / 2;
        const y = padT + plotH - bh;
        const isSel = selectedChartIdx === h;
        const fill = isSel ? cThermal : (v > 0 ? cAccent : cBorder);
        out += '<rect data-idx="' + h + '" x="' + slotX.toFixed(1) + '" y="' + padT + '" width="' + barGap.toFixed(1) + '" height="' + plotH + '" fill="transparent"/>';
        const rxH = Math.min(barW / 2, 8).toFixed(1);
        out += '<rect data-idx="' + h + '" x="' + x.toFixed(1) + '" y="' + y.toFixed(1) + '" width="' + barW.toFixed(1) + '" height="' + Math.max(4, bh).toFixed(1) + '" rx="' + rxH + '" fill="' + fill + '"/>';
        const stepH = isNarrow && chartZoom === 1 ? 4 : 3;
        if (h % stepH === 0) {
          out += '<text x="' + (x + barW / 2).toFixed(1) + '" y="' + (H - 8) + '" text-anchor="middle" font-size="' + fontSz + '" fill="' + cMuted + '">' + String(h).padStart(2, "0") + "</text>";
        }
      });

      svg.innerHTML = out;
      chartMeta = { type: "hourly", count: 24, padL, plotW, W };

      if (selectedChartIdx !== null && selectedChartIdx >= 0 && selectedChartIdx < 24) {
        const v = hours[selectedChartIdx] || 0;
        readoutEl.textContent = tr("readout_hourly_sel", {
          h: String(selectedChartIdx).padStart(2, "0"),
          kwh: fmtNum(v, 2),
          cost: fmtIDR(v * currentHistory.tariff_idr)
        });
      } else {
        const totalToday = hours.reduce((a, b) => a + b, 0);
        readoutEl.textContent = tr("readout_hourly_tot", {
          kwh: fmtNum(totalToday, 2),
          cost: fmtIDR(totalToday * currentHistory.tariff_idr)
        });
      }
      return;
    }

    // Daily last 30 days (calendar uses full history)
    $("chart-subtitle").textContent = tr("chart_daily_sub");
    legendEl.innerHTML = '<span class="legend-item"><span class="legend-swatch" style="background:' + cAccent + '"></span>' + tr("leg_daily") + "</span>";

    const daily = (currentHistory.daily || []).slice(-30);
    renderTable("daily", { daily, tariff: currentHistory.tariff_idr });

    if (daily.length === 0) {
      svg.hidden = true;
      emptyEl.hidden = false;
      $("chart-empty-msg").textContent = tr("chart_daily_empty");
      readoutEl.textContent = "";
      return;
    }

    emptyEl.hidden = true;
    svg.hidden = false;

    const maxD = Math.max(...daily.map((d) => d.used_kwh), 0.1);
    const cap = Math.ceil(maxD * 10) / 10;
    let out = "";
    for (let k = 0; k <= 4; k++) {
      const y = padT + (k / 4) * plotH;
      const val = (cap - (k / 4) * cap).toFixed(1);
      out += '<line x1="' + padL + '" y1="' + y + '" x2="' + (W - padR) + '" y2="' + y + '" stroke="' + cBorder + '" stroke-width="1"/>';
      out += '<text x="' + (padL - 6) + '" y="' + (y + 4) + '" text-anchor="end" font-size="' + fontSz + '" fill="' + cMuted + '">' + val + "</text>";
    }

    const slot = plotW / Math.max(daily.length, 7);
    const barW = Math.min(34, Math.max(8, slot - 6));
    daily.forEach((d, idx) => {
      const bh = (d.used_kwh / cap) * plotH;
      const slotX = padL + idx * slot;
      const x = slotX + (slot - barW) / 2;
      const y = padT + plotH - bh;
      const isSel = selectedChartIdx === idx;
      out += '<rect data-idx="' + idx + '" x="' + slotX.toFixed(1) + '" y="' + padT + '" width="' + slot.toFixed(1) + '" height="' + plotH + '" fill="transparent"/>';
      const rxD = Math.min(barW / 2, 10).toFixed(1);
      out += '<rect data-idx="' + idx + '" x="' + x.toFixed(1) + '" y="' + y.toFixed(1) + '" width="' + barW.toFixed(1) + '" height="' + Math.max(4, bh).toFixed(1) + '" rx="' + rxD + '" fill="' + (isSel ? cThermal : cAccent) + '"/>';
      const stepLabel = daily.length > 10 ? 5 : 1;
      if (idx % stepLabel === 0 || idx === daily.length - 1) {
        out += '<text x="' + (x + barW / 2).toFixed(1) + '" y="' + (H - 8) + '" text-anchor="middle" font-size="' + fontSz + '" fill="' + cMuted + '">' + d.date.slice(5) + "</text>";
      }
    });

    svg.innerHTML = out;
    chartMeta = { type: "daily", count: daily.length, slots: Math.max(daily.length, 7), padL, plotW, W };

    if (selectedChartIdx !== null && selectedChartIdx >= 0 && selectedChartIdx < daily.length) {
      const d = daily[selectedChartIdx];
      readoutEl.textContent = tr("readout_daily_sel", {
        d: d.date,
        kwh: fmtNum(d.used_kwh, 2),
        cost: fmtIDR(d.used_kwh * currentHistory.tariff_idr)
      });
    } else {
      const sum30 = daily.reduce((a, d) => a + d.used_kwh, 0);
      readoutEl.textContent = tr("readout_daily_tot", {
        n: daily.length,
        kwh: fmtNum(sum30, 2),
        cost: fmtIDR(sum30 * currentHistory.tariff_idr)
      });
    }
  }

  function pickChartPoint(clientX, clientY, targetEl) {
    if (!chartMeta) return;
    let nextIdx = null;
    if (targetEl && targetEl.dataset && targetEl.dataset.idx !== undefined) {
      nextIdx = Number(targetEl.dataset.idx);
    } else {
      const svg = $("chart-svg");
      let svgX = null;
      const ctm = svg.getScreenCTM && svg.getScreenCTM();
      if (ctm) {
        const pt = svg.createSVGPoint();
        pt.x = clientX;
        pt.y = clientY;
        svgX = pt.matrixTransform(ctm.inverse()).x;
      } else {
        const rect = svg.getBoundingClientRect();
        if (!rect.width) return;
        svgX = ((clientX - rect.left) / rect.width) * chartMeta.W;
      }
      const rel = Math.max(0, Math.min(1, (svgX - chartMeta.padL) / chartMeta.plotW));
      if (chartMeta.type === "live") {
        nextIdx = Math.round(rel * (chartMeta.count - 1));
      } else if (chartMeta.type === "hourly") {
        nextIdx = Math.min(23, Math.floor(rel * 24));
      } else if (chartMeta.type === "daily") {
        const idx = Math.floor(rel * chartMeta.slots);
        nextIdx = idx < chartMeta.count ? idx : chartMeta.count - 1;
      }
    }
    if (nextIdx !== null && nextIdx !== selectedChartIdx) {
      selectedChartIdx = nextIdx;
      renderChart();
    }
  }

  // Touch/mouse scrubbing at 1x zoom; horizontal pan + tap-to-inspect at 2x/3x zoom
  const chartSvg = $("chart-svg");
  let dragPointerId = null;
  let tapStartX = 0;
  let tapStartY = 0;
  let panStartScrollLeft = 0;
  let isTouchScrubbing = false;
  let isMousePanning = false;

  chartSvg.addEventListener("pointerdown", (e) => {
    dragPointerId = e.pointerId;
    tapStartX = e.clientX;
    tapStartY = e.clientY;
    isTouchScrubbing = false;
    isMousePanning = false;
    const scrollEl = $("chart-scroll");
    panStartScrollLeft = scrollEl ? scrollEl.scrollLeft : 0;
    if (e.pointerType === "mouse" && chartZoom === 1) {
      pickChartPoint(e.clientX, e.clientY, e.target);
    }
  });

  chartSvg.addEventListener("pointermove", (e) => {
    if (e.pointerType === "mouse" && e.buttons === 1 && e.pointerId === dragPointerId) {
      if (chartZoom > 1) {
        const dx = e.clientX - tapStartX;
        if (!isMousePanning && Math.abs(dx) > 4) {
          isMousePanning = true;
          try { chartSvg.setPointerCapture(e.pointerId); } catch {}
        }
        if (isMousePanning) {
          const scrollEl = $("chart-scroll");
          if (scrollEl) scrollEl.scrollLeft = panStartScrollLeft - dx;
        }
        return;
      }
      pickChartPoint(e.clientX, e.clientY, null);
      return;
    }
    if (e.pointerType === "touch" && chartZoom === 1 && e.pointerId === dragPointerId) {
      const dx = Math.abs(e.clientX - tapStartX);
      const dy = Math.abs(e.clientY - tapStartY);
      if (!isTouchScrubbing && dx > 6 && dx >= dy) {
        isTouchScrubbing = true;
        try { chartSvg.setPointerCapture(e.pointerId); } catch {}
      }
      if (isTouchScrubbing) {
        pickChartPoint(e.clientX, e.clientY, null);
      }
    }
  });

  function endChartPointer(e) {
    if (e.pointerId !== dragPointerId) return;
    if (!isTouchScrubbing && !isMousePanning && Math.abs(e.clientX - tapStartX) < 10 && Math.abs(e.clientY - tapStartY) < 10) {
      pickChartPoint(e.clientX, e.clientY, e.target);
    }
    isTouchScrubbing = false;
    isMousePanning = false;
    dragPointerId = null;
  }

  chartSvg.addEventListener("pointerup", endChartPointer);
  chartSvg.addEventListener("pointercancel", () => {
    isTouchScrubbing = false;
    isMousePanning = false;
    dragPointerId = null;
  });

  // Range & Zoom pill buttons
  document.querySelectorAll("[data-range]").forEach((btn) => {
    btn.addEventListener("click", () => {
      liveRangeMin = Number(btn.dataset.range);
      selectedChartIdx = null;
      document.querySelectorAll("[data-range]").forEach((b) => {
        b.setAttribute("aria-pressed", String(b === btn));
      });
      renderChart();
    });
  });

  document.querySelectorAll("[data-zoom]").forEach((btn) => {
    btn.addEventListener("click", () => {
      chartZoom = Number(btn.dataset.zoom);
      document.querySelectorAll("[data-zoom]").forEach((b) => {
        b.setAttribute("aria-pressed", String(b === btn));
      });
      renderChart();
      const scrollEl = $("chart-scroll");
      if (scrollEl && chartZoom > 1) {
        if (activeTab === "daily" && (currentHistory?.daily?.length || 0) <= 7) {
          scrollEl.scrollLeft = 0;
        } else {
          scrollEl.scrollLeft = scrollEl.scrollWidth;
        }
      }
    });
  });

  let resizeTimer = null;
  window.addEventListener("resize", () => {
    clearTimeout(resizeTimer);
    resizeTimer = setTimeout(() => {
      if (currentHistory && activeView === "charts") renderChart();
    }, 150);
  });

  async function fetchAll() {
    try {
      const [sRes, hRes] = await Promise.all([
        fetch("/api/status", { cache: "no-store" }),
        fetch("/api/history", { cache: "no-store" })
      ]);
      if (!sRes.ok) throw new Error("HTTP " + sRes.status);
      const status = await sRes.json();
      renderStatus(status);
      if (hRes.ok) {
        currentHistory = await hRes.json();
        renderPeriodComparison();
        renderCalendar();
        if (activeView === "charts") renderChart();
      }
    } catch (err) {
      $("loading-panel").hidden = true;
      $("error-banner").hidden = false;
      $("conn-badge").className = "status-badge is-offline";
      $("conn-text").textContent = tr("server_offline");
      $("error-detail").textContent = tr("err_server") + err.message;
    }
  }

  async function sendControl(payload, feedbackText) {
    if (busy || !currentStatus) return;
    setControlsDisabled(true);
    try {
      const res = await fetch("/api/control", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || tr("err_cmd"));
      renderStatus(data);
      if (feedbackText) showToast(feedbackText);
    } catch (err) {
      showToast("Error: " + err.message);
    } finally {
      setControlsDisabled(false);
    }
  }

  // Control listeners
  $("btn-power").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = !currentStatus.state.power;
    sendControl({ power: next }, next ? tr("toast_ac_on") : tr("toast_ac_off"));
  });

  $("btn-temp-down").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = Math.max(16, (currentStatus.state.target_temp || 24) - 0.5);
    sendControl({ target_temp: next }, tr("toast_tgt", { t: fmtNum(next, 1) }));
  });

  $("btn-temp-up").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = Math.min(30, (currentStatus.state.target_temp || 24) + 0.5);
    sendControl({ target_temp: next }, tr("toast_tgt", { t: fmtNum(next, 1) }));
  });

  // Direct-typing Target Temp input
  const tempInput = $("target-temp-input");
  const applyTempBtn = $("btn-temp-apply");

  function commitTypedTemp() {
    if (!currentStatus) return;
    const raw = String(tempInput.value || "").replace(",", ".").trim();
    const parsed = Number(raw);
    if (!Number.isFinite(parsed) || parsed < 16 || parsed > 30) {
      showToast(tr("toast_tgt_range"));
      tempInput.value = String(Number((currentStatus.state.target_temp || 24).toFixed(1)));
      applyTempBtn.hidden = true;
      return;
    }
    const rounded = Math.round(parsed * 2) / 2;
    tempInput.value = String(rounded);
    applyTempBtn.hidden = true;
    if (rounded !== currentStatus.state.target_temp) {
      sendControl({ target_temp: rounded }, tr("toast_tgt", { t: fmtNum(rounded, 1) }));
    }
  }

  tempInput.addEventListener("input", () => {
    applyTempBtn.hidden = false;
  });

  tempInput.addEventListener("keydown", (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      tempInput.blur();
    } else if (e.key === "Escape" && currentStatus) {
      tempInput.value = String(Number((currentStatus.state.target_temp || 24).toFixed(1)));
      applyTempBtn.hidden = true;
      tempInput.blur();
    }
  });

  tempInput.addEventListener("blur", () => {
    setTimeout(() => {
      if (document.activeElement !== applyTempBtn) {
        commitTypedTemp();
      }
    }, 120);
  });

  applyTempBtn.addEventListener("click", () => {
    commitTypedTemp();
  });

  document.querySelectorAll(".seg-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      const key = btn.dataset.control;
      const val = Number(btn.dataset.value);
      sendControl({ [key]: val }, tr("toast_selected", { x: btn.textContent }));
    });
  });

  $("btn-eco").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = !currentStatus.state.eco;
    sendControl({ eco: next }, next ? tr("toast_eco_on") : tr("toast_eco_off"));
  });

  $("btn-turbo").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = !currentStatus.state.turbo;
    sendControl({ turbo: next }, next ? tr("toast_turbo_on") : tr("toast_turbo_off"));
  });

  $("btn-sleep").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = !currentStatus.state.sleep;
    sendControl({ sleep: next }, next ? tr("toast_sleep_on") : tr("toast_sleep_off"));
  });

  $("btn-display").addEventListener("click", async () => {
    if (busy || !currentStatus) return;
    setControlsDisabled(true);
    try {
      const res = await fetch("/api/display", { method: "POST" });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || tr("err_led"));
      renderStatus(data);
      showToast(tr("toast_led"));
    } catch (err) {
      showToast("Error: " + err.message);
    } finally {
      setControlsDisabled(false);
    }
  });

  async function forceRefresh() {
    $("btn-refresh").disabled = true;
    try {
      const res = await fetch("/api/refresh", { method: "POST" });
      if (res.ok) {
        renderStatus(await res.json());
        const hRes = await fetch("/api/history", { cache: "no-store" });
        if (hRes.ok) {
          currentHistory = await hRes.json();
          renderPeriodComparison();
          renderCalendar();
          if (activeView === "charts") renderChart();
        }
        showToast(tr("toast_refreshed"));
      }
    } catch (err) {
      showToast(tr("err_refresh") + err.message);
    } finally {
      $("btn-refresh").disabled = false;
    }
  }

  $("btn-refresh").addEventListener("click", forceRefresh);
  $("btn-retry").addEventListener("click", forceRefresh);
  if ($("btn-empty-refresh")) $("btn-empty-refresh").addEventListener("click", forceRefresh);

  // Router automation toggles
  async function toggleAutomation(field) {
    const cur = (currentStatus && currentStatus.automation) || {};
    const nextVal = !cur[field];
    try {
      const res = await fetch("/api/automation", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ [field]: nextVal })
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || tr("err_auto"));
      renderStatus(data);
      const label = field === "anti_bego" ? "Anti-Bego" : "Anti-Overcool";
      showToast(tr(nextVal ? "toast_auto_on" : "toast_auto_off", { x: label }));
    } catch (err) {
      showToast("Error: " + err.message);
    }
  }

  $("btn-anti-bego").addEventListener("click", () => toggleAutomation("anti_bego"));
  $("btn-anti-overcool").addEventListener("click", () => toggleAutomation("anti_overcool"));

  function followMeSourceTemp() {
    const now = Date.now() / 1000;
    const fresh = currentStatus.follow_me_temp > 0 && now - (currentStatus.follow_me_updated_at || 0) < 300;
    const raw = fresh ? currentStatus.follow_me_temp : currentStatus.state.indoor_temp;
    const t = Number(raw);
    if (!Number.isFinite(t) || t < 5 || t > 45) return null;
    return Math.round(t * 10) / 10;
  }

  $("btn-followme").addEventListener("click", async () => {
    if (busy || !currentStatus) return;
    const next = !Boolean(currentStatus.state.follow_me);
    let payload = { enabled: false };
    if (next) {
      const temp = followMeSourceTemp();
      if (temp === null) {
        showToast(tr("err_fm_no_temp"));
        return;
      }
      payload = { enabled: true, temp, manual: true };
    }
    setControlsDisabled(true);
    try {
      const res = await fetch("/api/follow-me", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || tr("err_cmd"));
      renderStatus(data);
      showToast(tr(next ? "toast_fm_on" : "toast_fm_off"));
    } catch (err) {
      showToast("Error: " + err.message);
    } finally {
      setControlsDisabled(false);
    }
  });

  // Auto-off timer buttons
  async function setAutoOffTimer(minutes) {
    try {
      const res = await fetch("/api/timer", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ minutes })
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || tr("err_timer"));
      renderStatus(data);
      showToast(minutes > 0 ? tr("toast_timer_set", { h: minutes / 60 }) : tr("toast_timer_cancel"));
    } catch (err) {
      showToast("Error: " + err.message);
    }
  }

  document.querySelectorAll(".timer-btn").forEach((btn) => {
    btn.addEventListener("click", () => setAutoOffTimer(Number(btn.dataset.minutes)));
  });
  $("btn-timer-cancel").addEventListener("click", () => setAutoOffTimer(0));

  // Chart sub-tabs
  document.querySelectorAll(".tab-btn").forEach((tab) => {
    tab.addEventListener("click", () => {
      activeTab = tab.dataset.tab;
      selectedChartIdx = null;
      document.querySelectorAll(".tab-btn").forEach((t) => {
        t.setAttribute("aria-selected", String(t === tab));
      });
      renderChart();
    });
  });

  // Settings dialog: language + theme toggle + status strip checkboxes + tariff/beep
  document.querySelectorAll(".lang-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      lang = btn.dataset.lang === "en" ? "en" : "id";
      localStorage.setItem("midea-lang", lang);
      applyStaticTranslations();
    });
  });

  document.querySelectorAll(".theme-opt-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      applyTheme(btn.dataset.themeOpt === "dark" ? "dark" : "light");
    });
  });

  $("table-head").addEventListener("click", (e) => {
    const btn = e.target.closest(".th-sort");
    if (!btn || !currentHistory) return;
    const col = btn.dataset.sortCol;
    if (tableSort.col === col) {
      tableSort.dir = tableSort.dir === "asc" ? "desc" : "asc";
    } else {
      tableSort = { mode: activeTab, col, dir: col === "date" || col === "ts" || col === "hour" ? "desc" : "desc" };
    }
    renderChart();
  });

  $("btn-export-csv").addEventListener("click", () => {
    if (!lastTableExport.rows.length) return;
    const esc = (v) => '"' + String(v).replaceAll('"', '""') + '"';
    const lines = [lastTableExport.headers.map(esc).join(",")].concat(
      lastTableExport.rows.map((r) => r.map(esc).join(","))
    );
    const blob = new Blob([lines.join("\n")], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "midea-ac-" + lastTableExport.mode + "-" + toLocalDateKey(new Date()) + ".csv";
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  });

  document.querySelectorAll(".strip-toggle").forEach((cb) => {
    cb.addEventListener("change", () => {
      stripPrefs[cb.dataset.stripKey] = cb.checked;
      localStorage.setItem("midea-strip-prefs", JSON.stringify(stripPrefs));
      applyStripPrefs();
    });
  });

  const dialog = $("settings-dialog");
  const openSettings = () => {
    if (currentStatus) {
      $("tariff-input").value = currentStatus.tariff_idr;
      $("beep-input").checked = Boolean(currentStatus.beep_on);
    }
    applyStripPrefs();
    $("settings-feedback").textContent = "";
    dialog.showModal();
  };
  const closeSettings = () => dialog.close();

  $("btn-settings").addEventListener("click", openSettings);
  $("btn-close-dialog").addEventListener("click", closeSettings);
  $("btn-cancel-dialog").addEventListener("click", closeSettings);

  document.querySelectorAll(".preset-btn").forEach((b) => {
    b.addEventListener("click", () => {
      $("tariff-input").value = b.dataset.tariff;
    });
  });

  $("settings-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const tariff = Number($("tariff-input").value);
    const beep = $("beep-input").checked;
    const fb = $("settings-feedback");
    if (!Number.isFinite(tariff) || tariff < 100 || tariff > 20000) {
      fb.textContent = tr("err_tariff");
      return;
    }
    $("btn-save-settings").disabled = true;
    fb.textContent = "";
    try {
      const res = await fetch("/api/settings", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ tariff_idr: tariff, beep_on: beep })
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || tr("err_save"));
      renderStatus(data);
      if (currentHistory) {
        currentHistory.tariff_idr = data.tariff_idr;
        renderCalendar();
        if (activeView === "charts") renderChart();
      }
      closeSettings();
      showToast(tr("toast_saved"));
    } catch (err) {
      fb.textContent = err.message;
    } finally {
      $("btn-save-settings").disabled = false;
    }
  });

  // Initialize preferences, view, and polling
  applyStripPrefs();
  applyStaticTranslations();
  setActiveView(activeView);
  fetchAll();
  setInterval(fetchAll, 10000);
})();
