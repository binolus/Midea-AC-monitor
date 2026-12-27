# Changelog

All notable changes to **Midea AC Monitor** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [0.3.2] - 2026-12-27

### Fixed
- **Ignore standby hourly ticks below `0.10 kWh` (PWA + Android)**: calendar active-hour count, hourly breakdown chips, hourly bar chart, and hourly table now ignore standby noise under `0.10 kWh` while preserving total meter kWh and cost.
- **Zoomed chart horizontal panning (`ChartsTab.kt`, `app.js`)**: replaced child `detectTapGestures` (which consumed pointer `DOWN` and blocked `horizontalScroll`) with a non-consuming tap detector, fixed auto-scroll on zoom change, widened Android Live chart right padding so `90Hz` labels do not clip, and added mouse drag-to-pan on zoomed PWA charts.

### Added
- **PWA period comparison deltas (`Daya & Biaya`)**: compares today's kWh against yesterday and this month against last month when prior history is available.
- **PWA sortable telemetry & CSV export (`Grafik & Tabel`)**: clickable column sort headers, sticky first column for horizontal mobile scrolling, and one-click client-side CSV export (`Ekspor CSV`).
- **PWA Sensor attention badge & Follow Me ESP32 warning**: surfaces a warning dot on the `Sensor` tab when inverter diagnostics flag `Attention` and an inline warning banner when Follow Me is active with ESP32 offline.
- **PWA Settings Appearance toggle & skeleton loading**: added `Terang` / `Gelap` segmented toggle inside Settings, sticky dialog action footer, dark scrollbar, skeleton loading bars, and a `Refresh` button in empty chart states.

### Changed
- **PWA mobile topbar, status strip, and chart axes (`390px`)**: kept header on a single row, shortened `Kompresor` to `Komp` and forced single-line `RPM` values, and widened right-axis padding on Live charts so `Hz` labels no longer clip alongside `W` scale ticks.
- **PWA desktop Follow Me card & setpoint input**: laid out Follow Me horizontally on desktop so `Arah Swing` fits above the fold, tightened `target_temp` input width with a dashed underline cue, and unified `W` unit spacing.
- **Android version bump**: updated to `0.3.2` (`versionCode 7`) for in-place APK upgrades via persistent release signing.

## [0.3.1] - 2026-12-03

### Added
- **Android Follow Me card & toggle (`RemoteTab.kt`)**: positioned above temperature control with ESP32 online status, Xiaomi sensor connection and battery %, fresh external humidity (`<300s`), and persistent Follow Me toggle button.
- **Dedicated Android Sensor tab (`SensorTab.kt`, `AppShell.kt`)**: moved 6-sensor PCB grid and Inverter Diagnostics out of Power & Cost into a 4th bottom dock tab (`Sensor`).

### Changed
- **Android room temperature precision**: displays raw `0.1 °C` Xiaomi sensor temperature across Remote, Status Strip, Sensor tab, Home Widget, and Quick Settings Tile while Follow Me is active and fresh.
- **Android version bump**: updated to `0.3.1` (`versionCode 6`) for in-place APK upgrades via persistent release signing.

## [0.3.0] - 2026-12-03

### Added
- **Automatic Follow Me off when the Xiaomi sensor disconnects**: the daemon returns to the AC sensor when the ESP32 reports the sensor offline. It re-enables Follow Me when the sensor returns, unless the user turned it off manually.
- **ESP32 and Xiaomi sensor status in the PWA**: the Follow Me card reports whether the ESP32 bridge is online (last POST under 3 minutes) and whether the Xiaomi sensor is connected, with battery level.
- **Follow Me toggle in the PWA**: one button turns Follow Me on and off. Manual off stays off even while the ESP32 keeps posting sensor readings, until the button is used again.
- **External sensor humidity**: `POST /api/follow-me` accepts optional `humidity` (`0` to `100` %RH). The daemon keeps the last reading with a timestamp and exposes `follow_me_temp`, `follow_me_humidity`, and `follow_me_updated_at` in `/api/status`.
- **PWA Follow Me card**: shows sensor humidity when Follow Me is active and the reading is under 5 minutes old, and hides it when off or stale.
- **ROADMAP.md**: added to track the completed external room sensor bridge.

### Changed
- **Sensor tab**: room and mechanical sensors plus AC diagnostics moved out of Power & Cost into their own tab.
- **Follow Me card position**: moved to the top of the Remote view, above the temperature control, so the room sensor status and toggle are reachable first.
- **PWA room temperature reading**: with Follow Me active and a fresh sensor reading, the status shows the raw Xiaomi temperature at 0.1 °C. The value sent to the AC stays rounded to 0.5 °C. When Follow Me is off or the reading is stale, the AC sensor temperature is shown as before.
- **ESP32 bridge**: sends the measured humidity alongside temperature in every Follow Me POST.

## [0.2.2] - 2026-12-01

### Fixed
- **Android disconnect banner after switching apps**: made polling lifecycle-aware (`onStart` / `onStop`), closed stale HTTP keep-alive sockets (`Connection: close`), added fast automatic retry on resume, and suppressed false single-glitch offline banners when returning from background.
- **Inverter Diagnostics card colors (`PowerTab.kt`, `Theme.kt`)**: replaced clashing tinted outer card and black/white inner tiles with a unified tonal surface (`surface` + `surfaceLow` body + `surfaceHigh` metric tiles) and warm amber semantic badge/icon.
- **Light / Dark theme toggle (`themes.xml`, `MainActivity.kt`, `SettingsDialog.kt`)**: disabled OEM Force Dark (`android:forceDarkAllowed=false` on API 29+), dynamically synced status/nav bar styles to app theme, and applied Light/Dark/System, Dynamic Color, Language, and Status Strip toggles live immediately on tap.

## [0.2.1] - 2026-11-30

### Changed
- **Web / OpenWrt PWA Material 3 Expressive Redesign**: unified browser & PWA UI with Android v0.2.0 (`app.css`, `app.js`, `index.html`), adding tonal surface hierarchy, expressive connected button groups, morphing toggles, floating mobile pill dock, gradient live charts, capsule bar charts, and Android 16 grouped settings.
- **Persistent Android Release Signing**: configured permanent release keystore via GitHub Actions Secrets so future APK updates install smoothly in-place without uninstalling or losing saved settings.

## [0.2.0] - 2026-11-30

### Changed
- **Material 3 Expressive UI Redesign (Android)**: complete visual overhaul inspired by Material 3 Expressive and Morphe Manager design language:
  - **Material You Dynamic Color (Android 12+)**: adaptive wallpaper-driven color tokens with toggle in Settings and curated deep teal/slate fallback palette.
  - **Floating Pill Navigation Dock**: floating rounded bottom dock with spring-animated active pill and haptic feedback.
  - **Expressive Connected Button Groups & Morphing Toggles**: pill outer corners, crisp inner seams, spring-physics shape morphing on selection (`Mode`, `Fan`, `Swing`, `ECO`, `Turbo`, `Sleep`, `LED`, `Anti-Bego`, `Anti-Overcool`, `Timer`).
  - **Tonal Surface Hierarchy**: borderless nested `surfaceContainer` elevation cards (`28dp` / `22dp` radii), thick capsule compressor progress bar, gradient-filled live telemetry chart, capsule bar charts, and Android 16 grouped stack settings cards.

## [0.1.1] - 2026-11-30

### Fixed
- **Android crash after 5 seconds on launch / offline router**: replaced bare `async` inside `viewModelScope.launch` with `supervisorScope` + `runCatching` + `CoroutineExceptionHandler` so a 5s connection timeout or unreachable router never crashes the app.
- **First-launch polling**: paused automatic background polling until the user saves their router LAN/Tailscale URL in Settings.
- **R8 Serialization Safety**: hardened ProGuard/R8 keep rules for `com.binolus.mideaacmonitor.data.**` and added JUnit serialization tests in CI.

## [0.1.0] - 2026-11-30

First public release combining the zero-dependency OpenWrt Go monitoring daemon/PWA and the native Android client app.

### Added

#### Native Android App (`android/`, Jetpack Compose + Material 3)
- **Full Router-Connected Native Client**: talks directly to the OpenWrt daemon REST API with automatic **LAN -> Tailscale** fallback (fast 2.2s LAN timeout before switching to Tailscale when away from home).
- **Home Screen Widget**: live `T1`, `Target`, `Watt`, today's cost, compressor `Hz`, fan `RPM`, plus one-tap `Power`, `-0.5`, `+0.5`, and `Refresh` controls.
- **Quick Settings Tile**: pull down Android Quick Settings to inspect `T1` + `Watt` and toggle AC power in one tap.
- **3-Tab Dashboard**:
  - **Remote**: typable Target Temp (`16-30 °C`), `±0.5 °C` steppers, Mode, Fan Speed, 2-button Swing (`Off` / `Vertical`), `ECO`, `Turbo`, `Sleep`, `LED Display`, `Follow Me` sensor indicator, `Anti-Bego` / `Anti-Overcool` router automation, and live `Auto-Off Timer` countdown.
  - **Power & Cost**: real-time wattage & cost/hr, compressor load bar, Today / Month / Total meter stats, **10-Year Monthly Power & Cost Calendar** with per-day hourly breakdown, 6 PCB hardware sensors (`T1-T4`, `Hz`, `RPM`), and localized Inverter Diagnostics.
  - **Charts & Table**: interactive Compose Canvas charts (`Live` `30m / 1h / 4h`, `Hourly`, `30 Days`) with touch-drag scrubbing at `1x` zoom, `2x / 3x` horizontal zoom & pan, and summary data tables.
- **Bilingual & Customizable**: Bahasa Indonesia / English switcher, System / Light / Dark themes (WCAG AA palette), and customizable 5-item top status bar (`T1`, `Target`, `Watt`, `Hz`, `RPM`).

#### OpenWrt Go Daemon & Web PWA (`go-app/`)
- **Zero-Dependency Static Go Binary**: runs 24/7 on OpenWrt routers (`mipsle`, `arm64`, `amd64`) via `procd` with local Midea LAN V2/V3 protocol.
- **Flash-Safe Storage & 10-Year History**: 10s telemetry ring buffer in RAM (`/tmp`), daily + hourly kWh records retained up to `3,650 days` (10 years) on `/overlay` with minimal flash writes.
- **Router Automation**: `Anti-Bego` (Auto-Turbo when stalled `T1 - Target > +1.0 °C` at `1-35 Hz` for 4 min), `Anti-Overcool` (`+1 °C` guard at minimum floor), and persistent `Auto-Off Timer`.
- **Web PWA**: full 3-tab mobile/desktop interface with 10-year monthly cost calendar, touch-drag chart scrubbing, customizable status bar, and EN/ID toggle.

#### CI / CD (`.github/workflows/build-release.yml`)
- Automated GitHub Actions builds for signed Android APK (`midea-ac-monitor-v*.apk`) and OpenWrt static binaries (`mipsle`, `arm64`, `amd64`), with automatic GitHub Release publishing on version tags.

[0.3.2]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.3.2
[0.3.1]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.3.1
[0.3.0]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.3.0
[0.2.2]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.2.2
[0.2.1]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.2.1
[0.2.0]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.2.0
[0.1.1]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.1.1
[0.1.0]: https://github.com/binolus/Midea-AC-monitor/releases/tag/v0.1.0
