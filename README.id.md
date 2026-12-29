<p align="center">
  <img src="go-app/web/favicon.svg" alt="Ikon Midea AC Monitor pemantau daya dan remote LAN lokal AC Midea" width="96" />
</p>

<h1 align="center">Midea AC Monitor</h1>

<p align="center">
  <strong>Pemantau daya listrik (Watt &amp; tarif PLN), remote kontrol LAN, aplikasi Android native, dan otomasi 24/7 AC Inverter Midea 100% lokal di router OpenWrt dalam satu biner Go statis.</strong><br/>
  Tanpa Cloud • Tanpa Home Assistant • Ramah NAND Flash Router • Hitung Tarif PLN Real-Time.
</p>

<p align="center">
  <a href="https://binolus.loc.cc/Midea-AC-monitor/"><strong>Halaman Resmi (binolus.loc.cc/Midea-AC-monitor)</strong></a> •
  <a href="https://github.com/binolus/Midea-AC-monitor/releases/latest"><strong>Rilis Terbaru</strong></a> •
  <a href="README.md">English</a> • <strong>Bahasa Indonesia</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Go-1.24+-00ADD8?style=for-the-badge&logo=go&logoColor=white" alt="Go 1.24+" />
  <img src="https://img.shields.io/badge/Platform-OpenWrt%20%7C%20Linux%20%7C%20Android-0B6678?style=for-the-badge&logo=openwrt&logoColor=white" alt="OpenWrt, Linux, dan Android" />
  <img src="https://img.shields.io/badge/UI-PWA%20%26%20Jetpack%20Compose-1976D2?style=for-the-badge" alt="PWA dan Aplikasi Android Jetpack Compose" />
  <a href="LICENSE">
    <img src="https://img.shields.io/github/license/binolus/Midea-AC-monitor?color=1E9E5A&style=for-the-badge" alt="Lisensi MIT" />
  </a>
</p>

## Ringkasan Spesifikasi

| Aspek | Detail |
| :--- | :--- |
| **Server Router** | Satu biner statis Go 1.24+ (`CGO_ENABLED=0`, RAM < 10 MB di OpenWrt MT7621) |
| **Antarmuka Klien** | PWA 2 bahasa bawaan (ID/EN) + aplikasi Android native Kotlin Jetpack Compose & widget |
| **Protokol** | Midea LAN V3 lokal (`0xC0` / `0xC1`), tanpa cloud setelah ambil token sekali |
| **Halaman Resmi & Rilis** | [binolus.loc.cc/Midea-AC-monitor](https://binolus.loc.cc/Midea-AC-monitor/) · [GitHub Releases](https://github.com/binolus/Midea-AC-monitor/releases/latest) |
| **Lisensi** | Lisensi MIT ([LICENSE](LICENSE)) |

---

## Kenapa Proyek Ini Dibuat?

Banyak AC Inverter Midea (dan unit rebrand-nya) memiliki sensor telemetri lengkap di protokol LAN lokalnya — mulai dari frekuensi kompresor (Hz), RPM kipas, hingga 4 titik suhu koil — namun aplikasi bawaan pabrik lambat, bergantung cloud, dan tidak menghitung estimasi biaya listrik PLN per jam.

**Midea AC Monitor** membungkus seluruh server protokol Midea LAN V3 dan antarmuka web (PWA) ke dalam **satu file biner Go statis** yang cukup ringan untuk berjalan **24/7 langsung di router OpenWrt** (teruji di MT7621 MIPS 32-bit, RAM < 10 MB).

---

## Fitur Utama

- **Remote Kontrol LAN Responsif**: atur daya, target suhu (ketik langsung `16-30 °C` atau tombol `±0,5 °C`), mode (`Cool / Dry / Fan / Auto`), kecepatan kipas, swing vertikal, `ECO`, `Turbo`, `Sleep`, dan sakelar layar LED unit tanpa cloud.
- **Estimasi Daya (Watt) & Biaya Listrik PLN**: menghitung daya aktual dari laju kenaikan meteran internal AC (`+0,01 kWh`), menampilkan tarif berjalan `~Rp/jam`, total hari ini, dan akumulasi bulanan (mendukung preset tarif PLN R1 `Rp 1.444,70/kWh`, R2, maupun input bebas).
- **Telemetri Lengkap & Diagnosa Kerja Inverter**: membaca 6 sensor langsung dari PCB indoor/outdoor beserta analisa otomatis kondisi kerja AC (selisih target, kesehatan koil `T1 - T2`, pembuangan panas outdoor `T3 - T4`, dan tren suhu 10 menit).
- **Otomasi Router 24/7 (Berjalan Meski HP Ditutup)**:
  - **Anti-Bego**: mendeteksi saat kompresor inverter tertahan di putaran rendah padahal suhu ruang masih panas, lalu menyalakan `Turbo` sementara secara otomatis.
  - **Anti-Overcool**: mencegah kamar terlalu dingin saat kompresor enggan *cut-off* di frekuensi minimum dengan menggeser target sementara `+1 °C`.
  - **Timer Mati Otomatis**: jadwalkan AC mati dalam `1 / 2 / 4 / 6 jam` langsung dari router.
- **Kalender Daya & Biaya (Simpan 10 Tahun)**: telusuri bulan/tahun apa saja dan ketuk tanggal mana pun untuk melihat total `kWh`, estimasi Rupiah, angka meteran, serta rincian pemakaian per jam (kapasitas hingga 3.650 hari).
- **Grafik Interaktif (Seret & Zoom) + Tabel Rincian**: tab `Live` (rentang `30 Mnt / 1 Jam / 4 Jam`, seret jari langsung di `1x` dan geser lebar di `Zoom 2x / 3x`), `Per Jam`, dan `30 Hari`, lengkap dengan tabel ringkasan.
- **Indikator Sumber Sensor `T1`**: menampilkan apakah suhu ruang saat ini berasal dari **Sensor AC (Plafon)** atau **Sensor Remote (Follow Me)**, plus dukungan endpoint LAN `POST /api/follow-me`.
- **Desain Hemat NAND Flash OpenWrt**: sampel 10 detik disimpan di ring buffer RAM dan dicadangkan berkala ke `/tmp` (tmpfs/RAM); penyimpanan permanen hanya menulis saat meteran naik `+0,01 kWh`.
- **PWA 2 Bahasa & Bar Status Kustom**: ganti bahasa **Bahasa Indonesia / English** dan pilih metrik bar status atas (`T1`, `Target`, `Daya`, `Hz`, `RPM Kipas`) langsung dari Pengaturan, dengan tema Terang & Gelap (WCAG AA) serta navigasi bawah mobile.

---

## Sensor & Metrik yang Dipantau

| Kategori | Parameter | Sumber Data |
| :--- | :--- | :--- |
| **Suhu Ruang** | `T1` (Indoor / Follow Me) | Frame status `0xC0` (resolusi `0,5 °C`) |
| **Suhu Koil Indoor** | `T2` (Evaporator) | Telemetry Group 1 / `0xC1` |
| **Suhu Outdoor** | `T3` (Koil Kondensor) & `T4` (Udara Luar) | Telemetry Group 1 & `0xC0` |
| **Mekanik Inverter** | Frekuensi Kompresor (`Hz`) & Kipas Indoor (`RPM`) | Telemetry Group 1 & Group 2 |
| **Konsumsi Energi** | Total `kWh`, Estimasi `Watt`, Biaya `Rp/jam` | Counter BCD internal AC (`0xC1 Group 4`) |

---

## Cara Kerja Otomasi Router

| Fitur | Kondisi Pemicu | Aksi Otomatis | Kondisi Berhenti |
| :--- | :--- | :--- | :--- |
| **Anti-Bego** | Mode `Cool`, `T1 - Target > +1,0 °C`, kompresor `1-35 Hz` selama **4 menit** | Menyalakan `Turbo` diam-diam (tanpa beep) | `T1 <= Target` atau maks **15 menit** (jeda 10 menit) |
| **Anti-Overcool** | Mode `Cool`, `T1 <= Target - 0,5 °C`, kompresor `1-19 Hz` selama **5 menit** | Menggeser target sementara `+1 °C` agar kompresor *cut-off* | `T1 >= Target awal + 0,5 °C` (min 3 mnt) atau maks **30 menit** |

> Setiap aksi manual dari pengguna otomatis memberi jeda keamanan **3 menit** dan membatalkan penyesuaian target otomatis yang sedang berjalan.

---

## Persiapan: Ambil Token & Key AC Midea (Sekali Saja)

Protokol lokal Midea V3 membutuhkan pasangan `token` dan `key` yang diambil satu kali dari akun SmartHome / NetHomePlus Anda. Setelah didapat, server berjalan **100% lokal di LAN tanpa cloud**.

1. Pastikan Python 3.10+ terpasang di PC yang berada di jaringan Wi-Fi yang sama dengan AC.
2. Instal library `msmart-ng`:
   ```bash
   pip install msmart-ng
   ```
3. Jalankan skrip bantu `probe.py` (masukkan IP lokal AC saat diminta):
   ```bash
   python probe.py
   ```
4. Skrip akan menyimpan `id`, `sn`, `token`, dan `key` ke `config.json`. Salin struktur lengkapnya mengacu pada [`config.example.json`](config.example.json).

---

## Aplikasi Android Native (`android/`)

Aplikasi Android native (Kotlin + Jetpack Compose) yang terhubung langsung ke API router OpenWrt kamu dengan fitur khusus Android:

- **Otomatis LAN -> Tailscale**: mencoba alamat LAN rumah terlebih dulu, dan otomatis pindah ke IP Tailscale saat kamu di luar rumah.
- **Widget Layar Utama**: tampilkan `T1`, `Target`, `Watt`, biaya hari ini, `Hz`, `RPM`, lengkap dengan tombol langsung `Power`, `-0,5`, `+0,5`, dan `Refresh`.
- **Quick Settings Tile**: tarik panel notifikasi Android untuk lihat `T1` + `Watt` dan nyalakan/matikan AC dalam 1 ketuk.
- **Fitur Lengkap Setara PWA**: Remote, Kalender Daya & Biaya 10 tahun, Grafik interaktif (seret jari & zoom) + Tabel, Diagnosa, Bahasa ID/EN, dan bar status kustom.

Unduh APK siap pasang langsung dari halaman [GitHub Releases](https://github.com/binolus/Midea-AC-monitor/releases) (dibangun otomatis lewat GitHub Actions). Lihat [CHANGELOG.md](CHANGELOG.md) untuk daftar perubahan tiap versi.

## Build dari Source

Prasyarat: **Go 1.24+** (tanpa dependensi eksternal / zero third-party Go modules, `CGO_ENABLED=0`).

```bash
git clone https://github.com/binolus/Midea-AC-monitor.git
cd Midea-AC-monitor/go-app
```

### 1. Build untuk OpenWrt (MIPS Little-Endian / MT7621, contoh: JCG Q20, Xiaomi Mi Router 4A Gigabit)

```bash
GOOS=linux GOARCH=mipsle GOMIPS=softfloat CGO_ENABLED=0 \
  go build -trimpath -ldflags="-s -w" -o ../dist/midea-monitor-mipsle .
```

### 2. Build untuk OpenWrt ARM64 / Raspberry Pi / Linux Server

```bash
# ARM64 (OpenWrt ARM64, Raspberry Pi 3/4/5, NanoPi)
GOOS=linux GOARCH=arm64 CGO_ENABLED=0 \
  go build -trimpath -ldflags="-s -w" -o ../dist/midea-monitor-arm64 .

# Linux x86_64 (Mini PC / VM / STB x86)
GOOS=linux GOARCH=amd64 CGO_ENABLED=0 \
  go build -trimpath -ldflags="-s -w" -o ../dist/midea-monitor-amd64 .
```

---

## Instalasi di Router OpenWrt

1. Siapkan direktori konfigurasi di router dan salin file biner, konfigurasi, serta skrip layanan `procd`:
   ```bash
   ssh root@192.168.1.1 "mkdir -p /etc/midea-monitor"
   scp -O dist/midea-monitor-mipsle root@192.168.1.1:/usr/bin/midea-monitor
   scp -O config.json root@192.168.1.1:/etc/midea-monitor/config.json
   scp -O openwrt/midea-monitor.init root@192.168.1.1:/etc/init.d/midea-monitor
   ```
2. Aktifkan layanan agar otomatis menyala saat router reboot:
   ```bash
   ssh root@192.168.1.1 "chmod +x /usr/bin/midea-monitor /etc/init.d/midea-monitor && /etc/init.d/midea-monitor enable && /etc/init.d/midea-monitor start"
   ```
3. Buka dasbor di browser HP/PC:
   ```text
   http://<IP-ROUTER-ANDA>:14123
   ```

> **Tips Akses Jarak Jauh**: pasang **Tailscale** di router OpenWrt agar dasbor bisa diakses aman dari luar rumah tanpa *port forwarding*.

---

## Ringkasan REST API Lokal

| Endpoint | Method | Fungsi |
| :--- | :--- | :--- |
| `/api/status` | `GET` | Snapshot status AC, daya/biaya, diagnosa, timer, dan otomasi |
| `/api/history` | `GET` | Riwayat live RAM (hingga 1.440 sampel), konsumsi per jam, dan 30 hari |
| `/api/control` | `POST` | Kirim perintah daya, target suhu, mode, kipas, swing, ECO/Turbo/Sleep |
| `/api/display` | `POST` | Toggle lampu layar LED unit indoor |
| `/api/timer` | `POST` | Atur atau batalkan timer mati otomatis di router |
| `/api/automation` | `POST` | Aktifkan/matikan `anti_bego` dan `anti_overcool` |
| `/api/follow-me` | `POST` | Kirim suhu sensor eksternal (`enabled: true, temp`, opsional `humidity`) atau kembalikan ke sensor AC (`enabled: false`). Tambah `manual: true` untuk membatalkan mati manual. POST telemetri saja (`sensor_online`, `battery`, `seen_seconds_ago`) diterima tanpa `temp`. POST `sensor_online:false` mematikan Follow Me otomatis; `sensor_online:true` dengan `temp` menyalakan lagi kecuali sudah dimatikan manual |
| `/api/settings` | `POST` | Ubah tarif PLN (`tariff_idr`) dan suara beep unit (`beep_on`) |
| `/api/refresh` | `POST` | Paksa pembacaan ulang langsung ke unit AC |

---

## Roadmap

- [x] **Bridge Sensor Kamar Eksternal (ESP32 + Xiaomi Mijia 2 BLE)**: baca suhu ruang akurat (`0,1 °C`) & kelembapan (`%RH`) di dekat kasur secara nirkabel, lalu umpankan otomatis ke `/api/follow-me`.
- [ ] **Dukungan Multi-Unit AC**: kelola lebih dari satu unit AC Midea dalam satu dasbor.
- [ ] **Ekspor CSV Riwayat Harian**: unduh catatan pemakaian `kWh` dan biaya bulanan.

---

## Dibuat Dengan

Dibangun dengan **Antigravity Desktop App** di Windows dan diuji langsung pada perangkat nyata (router OpenWrt MT7621 + AC Inverter Midea).

## Catatan

Proyek ini dikembangkan untuk tujuan interoperabilitas lokal dan pemantauan energi mandiri. Tidak berafiliasi dengan Midea Group.

## Lisensi

Dirilis di bawah lisensi **MIT** — lihat file [LICENSE](LICENSE).
