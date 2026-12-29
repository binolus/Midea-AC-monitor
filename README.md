<p align="center">
  <img src="go-app/web/favicon.svg" alt="Midea AC Monitor local LAN inverter AC dashboard icon" width="96" />
</p>

<h1 align="center">Midea AC Monitor</h1>

<p align="center">
  <strong>100% local Midea Inverter AC LAN monitor, real-time Watt &amp; electricity cost tracker, PWA remote control, native Android client, and 24/7 OpenWrt router automation in a single static Go binary.</strong><br/>
  Zero Cloud • No Home Assistant Required • Flash-Safe for Router NAND • Real-Time PLN Cost Tracking.
</p>

<p align="center">
  <a href="https://binolus.loc.cc/Midea-AC-monitor/"><strong>Official Page (binolus.loc.cc/Midea-AC-monitor)</strong></a> •
  <a href="https://github.com/binolus/Midea-AC-monitor/releases/latest"><strong>Latest Release</strong></a> •
  <strong>English</strong> • <a href="README.id.md">Bahasa Indonesia</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Go-1.24+-00ADD8?style=for-the-badge&logo=go&logoColor=white" alt="Go 1.24+" />
  <img src="https://img.shields.io/badge/Platform-OpenWrt%20%7C%20Linux%20%7C%20Android-0B6678?style=for-the-badge&logo=openwrt&logoColor=white" alt="OpenWrt, Linux, and Android" />
  <img src="https://img.shields.io/badge/UI-PWA%20%26%20Jetpack%20Compose-1976D2?style=for-the-badge" alt="PWA and Jetpack Compose Android UI" />
  <a href="LICENSE">
    <img src="https://img.shields.io/github/license/binolus/Midea-AC-monitor?color=1E9E5A&style=for-the-badge" alt="MIT License" />
  </a>
</p>

## Quick Specifications

| Attribute | Details |
| :--- | :--- |
| **Server Runtime** | Single static Go 1.24+ binary (`CGO_ENABLED=0`, < 10 MB RAM on OpenWrt MT7621) |
| **Client Interfaces** | Built-in bilingual PWA (ID/EN) + native Kotlin Jetpack Compose Android app & widget |
| **Protocol** | Midea LAN V3 local network (`0xC0` / `0xC1`), zero cloud after one-time token fetch |
| **Official Page & Releases** | [binolus.loc.cc/Midea-AC-monitor](https://binolus.loc.cc/Midea-AC-monitor/) · [GitHub Releases](https://github.com/binolus/Midea-AC-monitor/releases/latest) |
| **License** | MIT License ([LICENSE](LICENSE)) |

---

## Why This Project Exists

Many Midea Inverter ACs (and OEM rebrands) expose rich hardware telemetry over their local LAN protocol — compressor frequency (Hz), indoor fan RPM, and 4 coil/air temperature sensors — yet the official mobile app relies on slow cloud servers and lacks real-time electricity cost tracking.

**Midea AC Monitor** compiles the entire Midea LAN V3 client, automation engine, and Progressive Web App (PWA) into **one dependency-free static Go binary** small enough to run **24/7 directly on an OpenWrt router** (tested on MT7621 MIPS 32-bit, < 10 MB RAM).

---

## Key Features

- **Fast Local LAN Remote Control**: toggle power, type target temperatures directly (`16-30 °C` or `±0.5 °C` steps), switch modes (`Cool / Dry / Fan / Auto`), fan speed, vertical swing, `ECO`, `Turbo`, `Sleep`, and indoor LED display with zero cloud round-trips.
- **Live Watt Estimation & Electricity Cost Tracking**: derives real-time Watts from full `+0.01 kWh` internal energy meter ticks, displaying live hourly cost, daily total, and monthly usage with editable electricity tariffs (includes Indonesian PLN presets).
- **Hardware Telemetry & Live Inverter Diagnostics**: reads 6 PCB sensors and automatically evaluates inverter health (target delta, evaporator coil split `T1 - T2`, outdoor condenser rejection `T3 - T4`, and 10-minute room temperature trend).
- **24/7 Router-Side Automations (Runs Even When Your Phone Is Off)**:
  - **Anti-Bego (Stall Boost)**: detects when the inverter gets stuck at low compressor Hz while the room stays warm, then temporarily enables `Turbo` silently.
  - **Anti-Overcool**: prevents overcooling when the compressor refuses to cut off at minimum Hz by temporarily shifting the setpoint `+1 °C`.
  - **Auto-Off Timer**: schedule `1 / 2 / 4 / 6 hour` shutoffs directly on the router.
- **10-Year Power & Cost Calendar**: browse any month and tap any date to inspect total `kWh`, estimated cost, meter range, and exact hourly usage breakdown (retains up to 3,650 days on flash).
- **Interactive Touch-Drag Charts & Data Tables**: `Live` (`30 Min / 1 Hr / 4 Hr` ranges with touch-drag scrubbing at `1x`, `2x / 3x` zoom + horizontal pan), `Hourly`, and `30-Day` views paired with readable summary tables.
- **Room Sensor Source Indicator (`T1`)**: shows whether `T1` comes from the **AC Ceiling Sensor** or **Remote / External Follow Me**, plus a `POST /api/follow-me` LAN endpoint for external sensors.
- **OpenWrt NAND Flash-Safe Storage**: 10-second live samples remain in an in-memory ring buffer backed up periodically to `/tmp` (tmpfs/RAM); persistent flash storage only flushes on `+0.01 kWh` increments.
- **Bilingual & Customizable PWA**: switch between **English** and **Bahasa Indonesia** in Settings, toggle which live metrics appear on the top status bar (`T1`, `Target`, `Watt`, `Hz`, `RPM`), with WCAG AA Light/Dark themes and fixed mobile bottom navigation.

---

## Monitored Sensors & Metrics

| Category | Metric | Protocol Source |
| :--- | :--- | :--- |
| **Room Temperature** | `T1` (Indoor / Follow Me) | `0xC0` status frame (`0.5 °C` resolution) |
| **Indoor Coil** | `T2` (Evaporator) | Telemetry Group 1 / `0xC1` |
| **Outdoor Temperatures** | `T3` (Condenser Coil) & `T4` (Ambient) | Telemetry Group 1 & `0xC0` |
| **Inverter Mechanics** | Compressor Frequency (`Hz`) & Indoor Fan (`RPM`) | Telemetry Group 1 & Group 2 |
| **Energy & Power** | Total `kWh`, Estimated `Watts`, Cost/hr | Internal BCD energy counter (`0xC1 Group 4`) |

---

## Router Automation Logic

| Automation | Trigger Condition | Automatic Action | Exit Condition |
| :--- | :--- | :--- | :--- |
| **Anti-Bego** | `Cool` mode, `T1 - Target > +1.0 °C`, compressor `1-35 Hz` continuously for **4 min** | Silently enables `Turbo` (no beep) | `T1 <= Target` or max **15 min** (10 min cooldown) |
| **Anti-Overcool** | `Cool` mode, `T1 <= Target - 0.5 °C`, compressor `1-19 Hz` continuously for **5 min** | Temporarily raises setpoint by `+1 °C` to trigger compressor cut-off | `T1 >= original target + 0.5 °C` (min 3 min) or max **30 min** |

> Any manual control action automatically triggers a **3-minute safety pause** and cancels active temporary setpoint overrides.

---

## One-Time Setup: Fetch Midea LAN Token & Key

Midea LAN V3 devices require a one-time `token` and `key` pair fetched from your SmartHome / NetHomePlus cloud account. Once saved, the Go server runs **100% locally on your LAN with no cloud dependency**.

1. Install Python 3.10+ on a computer connected to the same Wi-Fi network as the AC.
2. Install `msmart-ng`:
   ```bash
   pip install msmart-ng
   ```
3. Run the helper script `probe.py` (enter your AC's local IP when prompted):
   ```bash
   python probe.py
   ```
4. Copy the extracted `id`, `sn`, `token`, and `key` into your `config.json` using [`config.example.json`](config.example.json) as a template.

---

## Native Android App (`android/`)

A full native Kotlin + Jetpack Compose Android client connects directly to your OpenWrt router API and adds Android-native conveniences:

- **Automatic LAN -> Tailscale Fallback**: tries your home LAN router first, and falls back to your Tailscale IP when you are away from home.
- **Home Screen Widget**: live `T1`, `Target`, `Watt`, today's cost, `Hz`, `RPM`, plus one-tap `Power`, `-0.5`, `+0.5`, and `Refresh`.
- **Quick Settings Tile**: toggle AC power and inspect live `T1` + `Watt` directly from the Android notification shade.
- **Full Feature Parity**: Remote controls, 10-year Power & Cost Calendar, interactive touch-drag Charts + Tables, Diagnostics, EN/ID switcher, and customizable 5-item status bar.

Download the pre-built APK from the [GitHub Releases](https://github.com/binolus/Midea-AC-monitor/releases) page (built automatically by GitHub Actions). See [CHANGELOG.md](CHANGELOG.md) for release notes.

## Build from Source

Prerequisite: **Go 1.24+** (zero external Go dependencies, `CGO_ENABLED=0`).

```bash
git clone https://github.com/binolus/Midea-AC-monitor.git
cd Midea-AC-monitor/go-app
```

### 1. OpenWrt MIPS Little-Endian (MT7621 — e.g. JCG Q20, Xiaomi Mi Router 4A Gigabit)

```bash
GOOS=linux GOARCH=mipsle GOMIPS=softfloat CGO_ENABLED=0 \
  go build -trimpath -ldflags="-s -w" -o ../dist/midea-monitor-mipsle .
```

### 2. OpenWrt ARM64 / Raspberry Pi / Linux Server

```bash
# ARM64 (OpenWrt ARM64, Raspberry Pi 3/4/5, NanoPi)
GOOS=linux GOARCH=arm64 CGO_ENABLED=0 \
  go build -trimpath -ldflags="-s -w" -o ../dist/midea-monitor-arm64 .

# Linux x86_64 (Mini PC / VM / x86 Router)
GOOS=linux GOARCH=amd64 CGO_ENABLED=0 \
  go build -trimpath -ldflags="-s -w" -o ../dist/midea-monitor-amd64 .
```

---

## Deploying on OpenWrt

1. Create the config directory on your router and copy the binary, config, and `procd` init script:
   ```bash
   ssh root@192.168.1.1 "mkdir -p /etc/midea-monitor"
   scp -O dist/midea-monitor-mipsle root@192.168.1.1:/usr/bin/midea-monitor
   scp -O config.json root@192.168.1.1:/etc/midea-monitor/config.json
   scp -O openwrt/midea-monitor.init root@192.168.1.1:/etc/init.d/midea-monitor
   ```
2. Enable and start the background service:
   ```bash
   ssh root@192.168.1.1 "chmod +x /usr/bin/midea-monitor /etc/init.d/midea-monitor && /etc/init.d/midea-monitor enable && /etc/init.d/midea-monitor start"
   ```
3. Open the PWA dashboard in your phone or desktop browser:
   ```text
   http://<YOUR-ROUTER-IP>:14123
   ```

> **Remote Access Tip**: run **Tailscale** on your OpenWrt router to access the dashboard securely from anywhere without port forwarding.

---

## Local REST API Summary

| Endpoint | Method | Description |
| :--- | :--- | :--- |
| `/api/status` | `GET` | Live AC state, Watt/cost estimates, diagnostics, timer, and automation status |
| `/api/history` | `GET` | RAM live samples (up to 1,440 points), hourly kWh, and 30-day history |
| `/api/control` | `POST` | Send power, target temperature, mode, fan speed, swing, ECO/Turbo/Sleep commands |
| `/api/display` | `POST` | Toggle indoor unit LED display |
| `/api/timer` | `POST` | Set or cancel router-managed auto-off timer |
| `/api/automation` | `POST` | Toggle `anti_bego` and `anti_overcool` automations |
| `/api/follow-me` | `POST` | Push external room sensor temperature (`enabled: true, temp`, optional `humidity`) or revert to AC sensor (`enabled: false`). Add `manual: true` to override a manual off. Telemetry-only POSTs (`sensor_online`, `battery`, `seen_seconds_ago`) are accepted without `temp`. A `sensor_online:false` POST turns Follow Me off automatically; a fresh `sensor_online:true` with `temp` turns it back on unless manually off |
| `/api/settings` | `POST` | Update electricity tariff (`tariff_idr`) and unit beep setting (`beep_on`) |
| `/api/refresh` | `POST` | Force an immediate poll from the AC unit |

---

## Roadmap

- [x] **External Room Sensor Bridge (ESP32 + Xiaomi Mijia 2 BLE)**: wirelessly read accurate bedside temperature (`0.1 °C`) and humidity (`%RH`) and feed it automatically into `/api/follow-me`.
- [ ] **Multi-Unit AC Support**: monitor and control multiple Midea ACs from a single dashboard.
- [ ] **CSV Export**: export daily `kWh` and cost logs.

---

## Built With

Built with **Antigravity Desktop App** on Windows and tested directly on real hardware (OpenWrt MT7621 router + Midea Inverter AC).

## Disclaimer

Developed for local interoperability and personal energy monitoring. Not affiliated with or endorsed by Midea Group.

## License

Released under the **MIT License** — see [LICENSE](LICENSE).
