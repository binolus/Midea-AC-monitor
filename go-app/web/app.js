(() => {
  const $ = (id) => document.getElementById(id);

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

  const fmtIDR = (n) => "Rp " + Math.round(n || 0).toLocaleString("id-ID");
  const fmtNum = (n, dec = 1) =>
    typeof n === "number" && !Number.isNaN(n)
      ? n.toLocaleString("id-ID", { minimumFractionDigits: dec, maximumFractionDigits: dec })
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

  // Category view switcher (desktop top nav + mobile bottom nav)
  function setActiveView(view) {
    if (!["remote", "power", "charts"].includes(view)) view = "remote";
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
    $("theme-label").textContent = isDark ? "Terang" : "Gelap";
    $("icon-theme").innerHTML = isDark
      ? '<circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/>'
      : '<path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/>';
    const metaTheme = $("meta-theme-color");
    if (metaTheme) metaTheme.setAttribute("content", isDark ? "#11161C" : "#0B6678");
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

  function updateFollowMeBadges(isFollowMe) {
    const shortLabel = isFollowMe ? "Follow Me" : "Sensor AC";
    const fullLabel = isFollowMe ? "Sensor Remote (Follow Me)" : "Sensor AC (Plafon)";

    [$("q-fm-badge"), $("hero-fm-badge"), $("fm-card-badge")].forEach((el) => {
      if (!el) return;
      el.textContent = shortLabel;
      el.classList.toggle("is-followme", Boolean(isFollowMe));
    });

    const cardDesc = $("fm-card-desc");
    if (cardDesc) {
      cardDesc.textContent = isFollowMe
        ? "Mode Follow Me AKTIF. Suhu T1 dibaca dari sensor remote/eksternal, bukan dari unit AC di plafon."
        : "Mode Follow Me mati. Suhu T1 dibaca dari sensor bawaan unit indoor di plafon.";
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
      $("conn-text").textContent = "Terhubung LAN";
      errBanner.hidden = true;
    } else {
      badge.className = "status-badge is-offline";
      $("conn-text").textContent = "Terputus";
      errBanner.hidden = false;
      $("error-detail").textContent = data.last_error || "Unit AC tidak merespons di jaringan lokal.";
    }

    const st = data.state || {};
    const hz = Number(st.compressor_freq || 0);

    // Quick summary strip
    $("q-t1").textContent = fmtNum(st.indoor_temp, 1) + " °C";
    $("q-target").textContent = fmtNum(st.target_temp, 1) + " °C";
    $("q-watt").textContent = data.estimated_watt !== null && data.estimated_watt !== undefined
      ? Math.round(data.estimated_watt).toLocaleString("id-ID") + " W"
      : "-- W";
    $("q-hz").textContent = hz + " Hz";

    updateFollowMeBadges(Boolean(st.follow_me));

    // Remote panel
    $("hero-indoor").textContent = fmtNum(st.indoor_temp, 1) + " °C";

    const tempInput = $("target-temp-input");
    if (tempInput && document.activeElement !== tempInput) {
      tempInput.value = typeof st.target_temp === "number" && st.target_temp >= 16
        ? String(Number(st.target_temp.toFixed(1)))
        : "";
      $("btn-temp-apply").hidden = true;
    }

    const pwrBtn = $("btn-power");
    pwrBtn.setAttribute("aria-pressed", String(Boolean(st.power)));
    $("power-label").textContent = st.power ? "Nyala" : "Mati";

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
        // Treat bit 0x0C (vertical) as active for Vertikal, 0 for Mati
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
      $("watt-value").textContent = Math.round(data.estimated_watt).toLocaleString("id-ID");
      if (data.cost_per_hour_idr !== null && data.cost_per_hour_idr !== undefined) {
        $("watt-rate").textContent = "~" + fmtIDR(data.cost_per_hour_idr) + " / jam";
      } else {
        $("watt-rate").textContent = "-- / jam";
      }
    } else {
      $("watt-value").textContent = "--";
      $("watt-rate").textContent = "Menunggu daya...";
    }

    timerOffAt = Number(data.timer_off_at || 0);
    renderTimerCountdown();

    const au = data.automation || {};
    $("btn-anti-bego").setAttribute("aria-pressed", String(Boolean(au.anti_bego)));
    $("btn-anti-overcool").setAttribute("aria-pressed", String(Boolean(au.anti_overcool)));
    const aBadge = $("auto-badge");
    if (au.active_action === "boost") {
      aBadge.textContent = "Boost Aktif";
      aBadge.classList.add("is-active");
    } else if (au.active_action === "guard") {
      aBadge.textContent = "Guard Aktif";
      aBadge.classList.add("is-active");
    } else if (au.anti_bego || au.anti_overcool) {
      aBadge.textContent = "Siaga";
      aBadge.classList.add("is-active");
    } else {
      aBadge.textContent = "Manual";
      aBadge.classList.remove("is-active");
    }
    $("auto-note").textContent = au.note || "Nonaktif (kontrol manual sepenuhnya)";

    if (data.watt_source === "direct") {
      $("watt-source-note").textContent = "Pembacaan sensor watt langsung dari unit";
    } else if (data.watt_source === "standby") {
      $("watt-source-note").textContent = "AC mati / kompresor diam (standby)";
    } else if (data.watt_source === "delta") {
      $("watt-source-note").textContent = "Dihitung dari laju meteran (+0,01 kWh), " + data.watt_wait_sec + " dtk lalu";
    } else {
      $("watt-source-note").textContent = "Menunggu kenaikan meteran +0,01 kWh pertama (" + data.watt_wait_sec + " dtk)";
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
      $("last-updated-text").textContent = "Pembaruan: " + dt.toLocaleTimeString("id-ID");
    }

    // 6-sensor strip
    $("s-indoor").textContent = fmtNum(st.indoor_temp, 1) + " °C";
    $("s-evap").textContent = fmtNum(st.indoor_coil_temp, 1) + " °C";
    $("s-cond").textContent = fmtNum(st.outdoor_coil_temp, 1) + " °C";
    $("s-outdoor").textContent = fmtNum(st.outdoor_temp, 1) + " °C";
    $("s-comp").textContent = hz + " Hz";
    $("s-rpm").textContent = (st.indoor_fan_rpm || 0) + " RPM";

    // Diagnosis panel
    const dg = data.diagnosis || null;
    if (dg) {
      const dBadge = $("diag-badge");
      dBadge.className = "diag-badge" + (dg.tone === "cool" ? " tone-cool" : dg.tone === "warn" ? " tone-warn" : "");
      dBadge.textContent = dg.tone === "warn" ? "Perhatian" : dg.tone === "cool" ? "Normal" : "Standby";
      $("diag-title").textContent = dg.title || "--";
      $("diag-summary").textContent = dg.summary || "";
      $("diag-hint").textContent = dg.hint ? "Saran: " + dg.hint : "";

      const fmtSigned = (v) => (v > 0 ? "+" : "") + fmtNum(v, 1) + " °C";
      $("d-delta-target").textContent = fmtSigned(dg.delta_target);
      $("d-delta-coil").textContent = fmtNum(dg.delta_coil, 1) + " °C (" + (dg.coil_health || "--") + ")";
      $("d-delta-out").textContent = fmtSigned(dg.delta_outdoor);

      const trendText = dg.trend_label === "Mengamati"
        ? "Mengamati"
        : dg.trend_label + " (" + fmtSigned(dg.trend_delta_10m) + ")";
      $("d-trend").textContent = trendText;
      $("diag-trend-meta").textContent = "Tren suhu 10 menit: " + trendText;
    }

    // Device footer & modal info
    $("footer-device").textContent = data.device_ip ? "Midea LAN Monitor (" + data.device_ip + ")" : "Midea LAN Monitor";
    $("info-name").textContent = data.device_name || "--";
    $("info-ip").textContent = data.device_ip || "--";
    $("info-sn").textContent = data.device_sn || "--";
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
      const offTime = new Date(timerOffAt * 1000).toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit" });
      el.textContent = "Mati dalam " + formatCountdown(rem) + " (" + offTime + ")";
      el.classList.add("is-active");
      cancelBtn.hidden = false;
    } else {
      timerOffAt = 0;
      el.textContent = "Nonaktif";
      el.classList.remove("is-active");
      cancelBtn.hidden = true;
    }
  }
  setInterval(renderTimerCountdown, 1000);

  function renderTable(mode, payload) {
    const head = $("table-head");
    const body = $("table-body");
    const heading = $("table-heading");
    const meta = $("table-meta");

    if (mode === "live") {
      heading.textContent = "Tabel Riwayat Telemetri (" + (liveRangeMin === 240 ? "4 Jam" : liveRangeMin === 60 ? "1 Jam" : "30 Mnt") + ")";
      head.innerHTML = '<tr><th>Waktu</th><th class="num">Ruang (T1)</th><th class="num">Target</th><th class="num">Kompresor</th><th class="num">Daya</th></tr>';

      const pts = payload || [];
      if (pts.length === 0) {
        meta.textContent = "Belum ada sampel";
        body.innerHTML = '<tr><td colspan="5">Menunggu sampel data...</td></tr>';
        return;
      }

      // Downsample cleanly to ~20 readable rows (newest first)
      const step = Math.max(1, Math.floor(pts.length / 20));
      const rows = [];
      for (let i = pts.length - 1; i >= 0; i -= step) {
        rows.push(pts[i]);
        if (rows.length >= 24) break;
      }
      meta.textContent = rows.length + " titik terbaru";

      body.innerHTML = rows.map((p) => {
        const tm = new Date(p.ts * 1000).toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit", second: "2-digit" });
        const w = p.estimated_watt !== null && p.estimated_watt !== undefined ? Math.round(p.estimated_watt) + " W" : "--";
        return '<tr>' +
          '<td class="num">' + tm + '</td>' +
          '<td class="num">' + fmtNum(p.indoor_temp, 1) + ' °C</td>' +
          '<td class="num">' + fmtNum(p.target_temp, 1) + ' °C</td>' +
          '<td class="num">' + p.compressor_freq + ' Hz</td>' +
          '<td class="num">' + w + '</td>' +
          '</tr>';
      }).join("");
      return;
    }

    if (mode === "hourly") {
      heading.textContent = "Tabel Konsumsi Per Jam Hari Ini";
      head.innerHTML = '<tr><th>Jam (WIB)</th><th class="num">Energi (kWh)</th><th class="num">Estimasi Biaya</th></tr>';
      const hours = (payload && payload.hours) || [];
      const tariff = (payload && payload.tariff) || 0;
      const active = [];
      for (let h = 23; h >= 0; h--) {
        if ((hours[h] || 0) > 0) active.push({ h, kwh: hours[h] });
      }
      if (active.length === 0) {
        meta.textContent = "Belum ada pemakaian hari ini";
        body.innerHTML = '<tr><td colspan="3">Belum ada kenaikan meteran +0,01 kWh hari ini.</td></tr>';
        return;
      }
      meta.textContent = active.length + " jam aktif";
      body.innerHTML = active.map((r) =>
        '<tr>' +
          '<td class="num">' + String(r.h).padStart(2, "0") + ':00 - ' + String(r.h).padStart(2, "0") + ':59</td>' +
          '<td class="num">' + fmtNum(r.kwh, 2) + ' kWh</td>' +
          '<td class="num">' + fmtIDR(r.kwh * tariff) + '</td>' +
        '</tr>'
      ).join("");
      return;
    }

    heading.textContent = "Tabel Ringkasan Harian (30 Hari)";
    head.innerHTML = '<tr><th>Tanggal</th><th class="num">Energi (kWh)</th><th class="num">Estimasi Biaya</th></tr>';
    const daily = ((payload && payload.daily) || []).slice().reverse();
    const tariff = (payload && payload.tariff) || 0;
    if (daily.length === 0) {
      meta.textContent = "Belum ada catatan";
      body.innerHTML = '<tr><td colspan="3">Belum ada data harian tersimpan.</td></tr>';
      return;
    }
    meta.textContent = daily.length + " hari tercatat";
    body.innerHTML = daily.map((d) =>
      '<tr>' +
        '<td class="num">' + d.date + '</td>' +
        '<td class="num">' + fmtNum(d.used_kwh, 2) + ' kWh</td>' +
        '<td class="num">' + fmtIDR(d.used_kwh * tariff) + '</td>' +
      '</tr>'
    ).join("");
  }

  function renderChart() {
    const svg = $("chart-svg");
    const scrollEl = $("chart-scroll");
    const emptyEl = $("chart-empty");
    const legendEl = $("chart-legend");
    const readoutEl = $("chart-readout");
    const rangeGroup = $("range-group");
    chartMeta = null;

    if (rangeGroup) {
      rangeGroup.hidden = activeTab !== "live";
    }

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
      $("chart-empty-msg").textContent = "Memuat riwayat telemetri...";
      readoutEl.textContent = "";
      return;
    }

    // Match SVG width 1:1 to real container width to prevent SVG letterboxing & click offset
    const isNarrow = window.innerWidth <= 600;
    const containerW = scrollEl ? scrollEl.clientWidth : 0;
    const baseW = Math.max(isNarrow ? 320 : 600, Math.round(containerW || (isNarrow ? 360 : 960)));
    const H = isNarrow ? 250 : 270;
    const W = Math.round(baseW * chartZoom);
    const padL = isNarrow ? 38 : 46;
    const padR = isNarrow ? 42 : 48;
    const padT = 18;
    const padB = 30;
    const plotW = W - padL - padR;
    const plotH = H - padT - padB;
    const fontSz = isNarrow ? 11.5 : 11;

    svg.setAttribute("viewBox", "0 0 " + W + " " + H);
    svg.style.width = W + "px";
    svg.style.height = H + "px";

    if (activeTab === "live") {
      const rawPts = (currentHistory.live || []).filter((p) => p.indoor_temp > 0 && p.target_temp >= 16);
      const latestTS = rawPts.length > 0 ? rawPts[rawPts.length - 1].ts : Math.floor(Date.now() / 1000);
      const cutoffTS = latestTS - liveRangeMin * 60;
      const pts = rawPts.filter((p) => p.ts >= cutoffTS);

      $("chart-subtitle").textContent = "Geser kanan-kiri saat Zoom 2x/3x atau ketuk grafik untuk baca angka";
      const hasWatt = pts.some((p) => p.estimated_watt !== null && p.estimated_watt !== undefined);

      legendEl.innerHTML =
        '<span class="legend-item"><span class="legend-swatch" style="background:' + cAccent + '"></span>Ruang (°C)</span>' +
        '<span class="legend-item"><span class="legend-swatch" style="background:' + cThermal + '"></span>Target (°C)</span>' +
        '<span class="legend-item"><span class="legend-swatch" style="background:' + cPower + '"></span>Kompresor (Hz)</span>' +
        (hasWatt ? '<span class="legend-item"><span class="legend-swatch" style="background:' + cInk + '"></span>Daya (W)</span>' : "");

      renderTable("live", pts);

      if (pts.length < 2) {
        svg.hidden = true;
        emptyEl.hidden = false;
        $("chart-empty-msg").textContent = "Baru terkumpul " + pts.length + " sampel valid. Tunggu 10 sampai 20 detik.";
        readoutEl.textContent = "";
        return;
      }

      emptyEl.hidden = true;
      svg.hidden = false;

      const temps = pts.flatMap((p) => [p.indoor_temp, p.target_temp]).filter((v) => v > 0);
      const minT = Math.floor(Math.min(...temps, 18) - 1);
      const maxT = Math.ceil(Math.max(...temps, 30) + 1);
      const spanT = Math.max(2, maxT - minT);

      const maxW = Math.max(800, ...pts.map((p) => (p.estimated_watt || 0)));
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
        out += '<text x="' + (padL - 6) + '" y="' + (y + 4) + '" text-anchor="end" font-size="' + fontSz + '" fill="' + cMuted + '">' + tVal + '°</text>';
        out += '<text x="' + (W - padR + 6) + '" y="' + (y + 4) + '" text-anchor="start" font-size="' + fontSz + '" fill="' + cMuted + '">' + hVal + 'Hz</text>';
      }

      if (hasWatt) {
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

      out += '<path d="' + hzPath + '" fill="none" stroke="' + cPower + '" stroke-width="1.8" stroke-dasharray="4 3"/>';
      out += '<path d="' + targetPath + '" fill="none" stroke="' + cThermal + '" stroke-width="2"/>';
      out += '<path d="' + indoorPath + '" fill="none" stroke="' + cAccent + '" stroke-width="2.6"/>';

      const idx = selectedChartIdx !== null && selectedChartIdx >= 0 && selectedChartIdx < pts.length
        ? selectedChartIdx
        : pts.length - 1;
      const sel = pts[idx];
      const sx = xFor(idx);
      const syT = yTemp(sel.indoor_temp);

      out += '<line x1="' + sx.toFixed(1) + '" y1="' + padT + '" x2="' + sx.toFixed(1) + '" y2="' + (padT + plotH) + '" stroke="' + cMuted + '" stroke-width="1" stroke-dasharray="3 3"/>';
      out += '<circle cx="' + sx.toFixed(1) + '" cy="' + syT.toFixed(1) + '" r="4.5" fill="' + cAccent + '" stroke="' + cInk + '" stroke-width="1.5"/>';

      // Time axis labels (more ticks when zoomed)
      const labelCount = Math.max(3, 2 * chartZoom + 1);
      for (let t = 0; t < labelCount; t++) {
        const pi = Math.round((t / (labelCount - 1)) * (pts.length - 1));
        const tx = xFor(pi);
        const anchor = t === 0 ? "start" : t === labelCount - 1 ? "end" : "middle";
        const lbl = new Date(pts[pi].ts * 1000).toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit" });
        out += '<text x="' + tx.toFixed(1) + '" y="' + (H - 8) + '" text-anchor="' + anchor + '" font-size="' + fontSz + '" fill="' + cMuted + '">' + lbl + '</text>';
      }

      svg.innerHTML = out;
      chartMeta = { type: "live", count: pts.length, padL, plotW, W };

      const selTime = new Date(sel.ts * 1000).toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit", second: "2-digit" });
      const wStr = sel.estimated_watt !== null && sel.estimated_watt !== undefined
        ? ", Daya " + Math.round(sel.estimated_watt) + " W"
        : "";
      readoutEl.textContent = "Jam " + selTime + ": Ruang " + fmtNum(sel.indoor_temp, 1) + " °C, Target " + fmtNum(sel.target_temp, 1) + " °C, Kompresor " + sel.compressor_freq + " Hz" + wStr + ".";
      return;
    }

    if (activeTab === "hourly") {
      $("chart-subtitle").textContent = "Konsumsi listrik per jam hari ini (ketuk batang untuk lihat Rupiah)";
      legendEl.innerHTML = '<span class="legend-item"><span class="legend-swatch" style="background:' + cAccent + '"></span>Energi per Jam (kWh)</span>';

      const hours = currentHistory.today_hours || [];
      renderTable("hourly", { hours, tariff: currentHistory.tariff_idr });

      const maxKwh = Math.max(...hours, 0);
      if (maxKwh <= 0) {
        svg.hidden = true;
        emptyEl.hidden = false;
        $("chart-empty-msg").textContent = "Belum ada penambahan kWh tercatat hari ini.";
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
        out += '<text x="' + (padL - 6) + '" y="' + (y + 4) + '" text-anchor="end" font-size="' + fontSz + '" fill="' + cMuted + '">' + val + '</text>';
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
        out += '<rect data-idx="' + h + '" x="' + x.toFixed(1) + '" y="' + y.toFixed(1) + '" width="' + barW.toFixed(1) + '" height="' + Math.max(2, bh).toFixed(1) + '" rx="2" fill="' + fill + '"/>';
        const stepH = isNarrow && chartZoom === 1 ? 4 : 3;
        if (h % stepH === 0) {
          out += '<text x="' + (x + barW / 2).toFixed(1) + '" y="' + (H - 8) + '" text-anchor="middle" font-size="' + fontSz + '" fill="' + cMuted + '">' + String(h).padStart(2, "0") + '</text>';
        }
      });

      svg.innerHTML = out;
      chartMeta = { type: "hourly", count: 24, padL, plotW, W };

      if (selectedChartIdx !== null && selectedChartIdx >= 0 && selectedChartIdx < 24) {
        const v = hours[selectedChartIdx] || 0;
        readoutEl.textContent = "Jam " + String(selectedChartIdx).padStart(2, "0") + ":00 WIB: " + fmtNum(v, 2) + " kWh (" + fmtIDR(v * currentHistory.tariff_idr) + ").";
      } else {
        const totalToday = hours.reduce((a, b) => a + b, 0);
        readoutEl.textContent = "Total hari ini: " + fmtNum(totalToday, 2) + " kWh (" + fmtIDR(totalToday * currentHistory.tariff_idr) + ").";
      }
      return;
    }

    // Daily 30 days
    $("chart-subtitle").textContent = "Ringkasan kWh harian 30 hari terakhir (ketuk batang untuk lihat rincian)";
    legendEl.innerHTML = '<span class="legend-item"><span class="legend-swatch" style="background:' + cAccent + '"></span>Energi Harian (kWh)</span>';

    const daily = currentHistory.daily || [];
    renderTable("daily", { daily, tariff: currentHistory.tariff_idr });

    if (daily.length === 0) {
      svg.hidden = true;
      emptyEl.hidden = false;
      $("chart-empty-msg").textContent = "Belum ada catatan harian tersimpan di router.";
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
      out += '<text x="' + (padL - 6) + '" y="' + (y + 4) + '" text-anchor="end" font-size="' + fontSz + '" fill="' + cMuted + '">' + val + '</text>';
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
      out += '<rect data-idx="' + idx + '" x="' + x.toFixed(1) + '" y="' + y.toFixed(1) + '" width="' + barW.toFixed(1) + '" height="' + Math.max(2, bh).toFixed(1) + '" rx="3" fill="' + (isSel ? cThermal : cAccent) + '"/>';
      const stepLabel = daily.length > 10 ? 5 : 1;
      if (idx % stepLabel === 0 || idx === daily.length - 1) {
        out += '<text x="' + (x + barW / 2).toFixed(1) + '" y="' + (H - 8) + '" text-anchor="middle" font-size="' + fontSz + '" fill="' + cMuted + '">' + d.date.slice(5) + '</text>';
      }
    });

    svg.innerHTML = out;
    chartMeta = { type: "daily", count: daily.length, slots: Math.max(daily.length, 7), padL, plotW, W };

    if (selectedChartIdx !== null && selectedChartIdx >= 0 && selectedChartIdx < daily.length) {
      const d = daily[selectedChartIdx];
      readoutEl.textContent = "Tanggal " + d.date + ": " + fmtNum(d.used_kwh, 2) + " kWh (" + fmtIDR(d.used_kwh * currentHistory.tariff_idr) + ").";
    } else {
      const sum30 = daily.reduce((a, d) => a + d.used_kwh, 0);
      readoutEl.textContent = daily.length + " hari tercatat, total " + fmtNum(sum30, 2) + " kWh (" + fmtIDR(sum30 * currentHistory.tariff_idr) + ").";
    }

    if (scrollEl && chartZoom > 1) {
      scrollEl.scrollLeft = scrollEl.scrollWidth;
    }
  }

  function pickChartPoint(clientX, clientY, targetEl) {
    if (!chartMeta) return;
    if (targetEl && targetEl.dataset && targetEl.dataset.idx !== undefined) {
      selectedChartIdx = Number(targetEl.dataset.idx);
      renderChart();
      return;
    }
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
      selectedChartIdx = Math.round(rel * (chartMeta.count - 1));
    } else if (chartMeta.type === "hourly") {
      selectedChartIdx = Math.min(23, Math.floor(rel * 24));
    } else if (chartMeta.type === "daily") {
      const idx = Math.floor(rel * chartMeta.slots);
      selectedChartIdx = idx < chartMeta.count ? idx : chartMeta.count - 1;
    }
    renderChart();
  }

  // Click/tap to read exact values without interfering with horizontal scroll or pinch-zoom on mobile
  const chartSvg = $("chart-svg");
  let tapStartX = 0;
  let tapStartY = 0;
  chartSvg.addEventListener("pointerdown", (e) => {
    tapStartX = e.clientX;
    tapStartY = e.clientY;
  });
  chartSvg.addEventListener("pointerup", (e) => {
    if (Math.abs(e.clientX - tapStartX) < 10 && Math.abs(e.clientY - tapStartY) < 10) {
      pickChartPoint(e.clientX, e.clientY, e.target);
    }
  });
  chartSvg.addEventListener("pointermove", (e) => {
    if (e.pointerType === "mouse" && e.buttons === 1) {
      pickChartPoint(e.clientX, e.clientY, e.target);
    }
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
        scrollEl.scrollLeft = scrollEl.scrollWidth;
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
        if (activeView === "charts") renderChart();
      }
    } catch (err) {
      $("loading-panel").hidden = true;
      $("error-banner").hidden = false;
      $("conn-badge").className = "status-badge is-offline";
      $("conn-text").textContent = "Server Offline";
      $("error-detail").textContent = "Gagal menghubungi server monitor di router: " + err.message;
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
      if (!res.ok) throw new Error(data.error || "Gagal kirim perintah");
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
    sendControl({ power: next }, next ? "AC dinyalakan" : "AC dimatikan");
  });

  $("btn-temp-down").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = Math.max(16, (currentStatus.state.target_temp || 24) - 0.5);
    sendControl({ target_temp: next }, "Target suhu " + fmtNum(next, 1) + " °C");
  });

  $("btn-temp-up").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = Math.min(30, (currentStatus.state.target_temp || 24) + 0.5);
    sendControl({ target_temp: next }, "Target suhu " + fmtNum(next, 1) + " °C");
  });

  // Direct-typing Target Temp input
  const tempInput = $("target-temp-input");
  const applyTempBtn = $("btn-temp-apply");

  function commitTypedTemp() {
    if (!currentStatus) return;
    const raw = String(tempInput.value || "").replace(",", ".").trim();
    const parsed = Number(raw);
    if (!Number.isFinite(parsed) || parsed < 16 || parsed > 30) {
      showToast("Target suhu harus antara 16 sampai 30 °C");
      tempInput.value = String(Number((currentStatus.state.target_temp || 24).toFixed(1)));
      applyTempBtn.hidden = true;
      return;
    }
    const rounded = Math.round(parsed * 2) / 2;
    tempInput.value = String(rounded);
    applyTempBtn.hidden = true;
    if (rounded !== currentStatus.state.target_temp) {
      sendControl({ target_temp: rounded }, "Target suhu diatur ke " + fmtNum(rounded, 1) + " °C");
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
    // Allow click on Apply button before blur handler completes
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
      sendControl({ [key]: val }, btn.textContent + " dipilih");
    });
  });

  $("btn-eco").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = !currentStatus.state.eco;
    sendControl({ eco: next }, next ? "Mode ECO aktif" : "Mode ECO mati");
  });

  $("btn-turbo").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = !currentStatus.state.turbo;
    sendControl({ turbo: next }, next ? "Mode Turbo aktif" : "Mode Turbo mati");
  });

  $("btn-sleep").addEventListener("click", () => {
    if (!currentStatus) return;
    const next = !currentStatus.state.sleep;
    sendControl({ sleep: next }, next ? "Mode Sleep aktif" : "Mode Sleep mati");
  });

  $("btn-display").addEventListener("click", async () => {
    if (busy || !currentStatus) return;
    setControlsDisabled(true);
    try {
      const res = await fetch("/api/display", { method: "POST" });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Gagal ubah layar LED");
      renderStatus(data);
      showToast("Status layar LED diubah");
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
          if (activeView === "charts") renderChart();
        }
        showToast("Data AC diperbarui");
      }
    } catch (err) {
      showToast("Gagal segarkan: " + err.message);
    } finally {
      $("btn-refresh").disabled = false;
    }
  }

  $("btn-refresh").addEventListener("click", forceRefresh);
  $("btn-retry").addEventListener("click", forceRefresh);

  // Router automation toggles (Anti-Bego & Anti-Overcool)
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
      if (!res.ok) throw new Error(data.error || "Gagal ubah otomasi");
      renderStatus(data);
      const label = field === "anti_bego" ? "Anti-Bego" : "Anti-Overcool";
      showToast(label + (nextVal ? " diaktifkan" : " dimatikan"));
    } catch (err) {
      showToast("Error: " + err.message);
    }
  }

  $("btn-anti-bego").addEventListener("click", () => toggleAutomation("anti_bego"));
  $("btn-anti-overcool").addEventListener("click", () => toggleAutomation("anti_overcool"));

  // Auto-off timer buttons
  async function setAutoOffTimer(minutes) {
    try {
      const res = await fetch("/api/timer", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ minutes })
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Gagal atur timer");
      renderStatus(data);
      showToast(minutes > 0 ? "Timer mati diatur " + (minutes / 60) + " jam lagi" : "Timer mati dibatalkan");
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

  // Settings dialog
  const dialog = $("settings-dialog");
  const openSettings = () => {
    if (currentStatus) {
      $("tariff-input").value = currentStatus.tariff_idr;
      $("beep-input").checked = Boolean(currentStatus.beep_on);
    }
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
      fb.textContent = "Tarif harus angka antara 100 sampai 20.000.";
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
      if (!res.ok) throw new Error(data.error || "Gagal simpan pengaturan");
      renderStatus(data);
      closeSettings();
      showToast("Pengaturan tersimpan");
    } catch (err) {
      fb.textContent = err.message;
    } finally {
      $("btn-save-settings").disabled = false;
    }
  });

  // Initialize active category view and start polling loop
  setActiveView(activeView);
  fetchAll();
  setInterval(fetchAll, 10000);
})();
