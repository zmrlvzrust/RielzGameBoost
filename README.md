# RielzGameBoost

Aplikasi **gaming booster Android non-root** berbasis **Shizuku** yang berfokus pada optimasi performa nyata, penghematan RAM latar belakang yang aman, dan telemetri asli perangkat — tanpa FPS/suhu/RAM palsu.

## Fitur Utama

### Manajemen RAM Aman & Anti Auto-Restart
- **Deep Safe RAM Purge:** Menghentikan aplikasi latar belakang di luar whitelist, menjalankan `am kill-all` (proses cached) dan `pm trim-caches`, serta membatasi sementara aplikasi non-penting (`RUN_ANY_IN_BACKGROUND=ignore` & `standby-bucket=restricted`) agar tidak bangun ulang selama bermain.
- **Reversibel Otomatis:** Setiap pembatasan aplikasi dan perubahan pengaturan sistem disimpan sebagai snapshot lokal (`restore_snapshots`) dan otomatis dipulihkan saat keluar game atau lewat tombol **Restore Darurat**.
- **Whitelist Ketat & Verifikasi Foreground:** Selalu melindungi aplikasi sistem inti & updated, **RielzGameBoost**, game target & semua game terdaftar, keyboard (IME), telepon/SMS, jaringan/Bluetooth/Wi-Fi, launcher, Shizuku, serta proses aktif (`TOP`/`PER`/`FGS`/`IMPF`). Jika foreground gagal diverifikasi, purge **otomatis dibatalkan** demi keamanan.
- **Deteksi Pemakan RAM Terbesar (Real PSS):** Membaca konsumsi RAM asli dari `dumpsys meminfo` sebelum purge (khusus aplikasi pengguna di luar whitelist).
- **Super Hemat RAM Internal:** Saat game aktif di layar depan, RielzGameBoost otomatis mengosongkan cache ikon, daftar aplikasi berat, memangkas riwayat terminal, dan memperlambat interval polling agar tidak ikut membebani RAM.

### RAM Guard Saat Main Game (3 Pilihan di Tab Boost)
- **Ringan Otomatis (`am kill-all`) — *Disarankan*:** Aktif saat game berjalan dan RAM bertahan ≥85% (jeda cooldown 75 detik). Hanya membuang proses cached nganggur tanpa `pm trim-caches` agar minim stutter.
- **Sniper Top 3 (>90%) — *Agresif*:** Aktif saat RAM ≥90% (tahan 8 detik, cooldown 2 menit, maks 3×/sesi) untuk `force-stop` maksimal 3 pemakan RAM non-sistem di luar whitelist & proses aktif (`FGS`). *Catatan: pastikan aplikasi penting seperti Discord/musik/screen recorder dikunci di Protected Apps.*
- **Manual / Awal Sesi Saja — *Pasif*:** Tidak melakukan kill otomatis di tengah game; hanya memberi notifikasi halus jika RAM ≥85%.

### Optimasi Game Berat (via Shizuku)
- **Android Game Mode API** (`performance` / `standard` / `battery`) untuk Android 12+.
- **GPU Resolution Downscale** per game untuk menurunkan beban GPU & suhu pada game 3D berat.
- **Pengaturan Refresh Rate** (target `peak_refresh_rate` & opsional kunci `min_refresh_rate`).
- **Fixed Performance Mode** & **ART Pre-Compile** (`speed-profile` / `speed`) untuk menekan micro-stutter.
- **Preset per Game:** `ECO`, `BALANCED`, `COMPETITIVE`, dan `EXTREME`.

### Telemetri & Overlay Ringan (Native View)
- **Telemetri Jujur:** Membaca FPS asli dari `SurfaceFlinger` / `gfxinfo`, RAM, suhu baterai, dan thermal zones. Jika tidak tersedia atau Shizuku belum aktif, aplikasi menampilkan `N/A`, `NO_GAME`, atau `NO_SHIZUKU` — tidak pernah memalsukan angka.
- **Floating HUD & Edge Sidebar Cockpit:** Overlay ringan berbasis Android `View` + `WindowManager`.
- **Crosshair Native** & **AFK Layar Gelap (OLED Anti Burn-in)** dengan pergeseran piksel otomatis.
- **Post-Match Report & Ekspor CSV:** Mencatat ringkasan FPS, 1% Low, frame time, jank, suhu puncak, dan RAM minimum per sesi game.

## Persyaratan

- **Android 7.0 (API 24) atau lebih baru** *(disarankan Android 12+ untuk Game Mode & fitur optimal)*.
- **Shizuku v11+** *(disarankan v13+)* — diaktifkan melalui Wireless Debugging atau ADB untuk membuka fitur penuh.

## Mode Tanpa Shizuku vs Dengan Shizuku

| Fitur | Tanpa Shizuku (Basic Mode) | Dengan Shizuku |
| --- | :---: | :---: |
| Volume Media & AFK Layar Gelap | ✅ | ✅ |
| Floating HUD & Crosshair | ✅ | ✅ |
| Fallback bersihkan RAM (`killBackgroundProcesses`) | ✅ | ✅ |
| Deep Safe Purge (`force-stop`, `am kill-all`, `pm trim-caches`) | ❌ | ✅ |
| Anti Auto-Restart (reversibel) & RAM Sniper | ❌ | ✅ |
| Game Mode, GPU Downscale, Fixed Perf, ART Compile | ❌ | ✅ |
| FPS asli (`SurfaceFlinger` / `gfxinfo`) & Thermal Zones | ❌ (`NO_SHIZUKU`) | ✅ |

## Cara Penggunaan Singkat

1. Pasang APK **RielzGameBoost** (rilis terbaru ada di halaman **Releases**).
2. *(Opsional tapi disarankan)* Pasang & aktifkan **Shizuku**, lalu berikan izin ke RielzGameBoost.
3. Aktifkan izin **Tampil di atas aplikasi lain** jika ingin memakai Floating HUD, Crosshair, atau AFK Layar Gelap.
4. Aktifkan izin **Akses Penggunaan (UsageStats)** agar deteksi aplikasi depan berjalan akurat.
5. Tambahkan game kamu di tab **Games**, kunci aplikasi yang tidak boleh disentuh (seperti Discord/Spotify/screen recorder) di **Protected Apps**, lalu pilih mode **RAM Guard** yang kamu mau di tab **Boost**.

## Catatan Jujur & Batasan

- Aplikasi ini **tidak membutuhkan root** dan **tidak menjamin angka FPS tertentu**.
- Jika di HP ber-RAM kecil kapasitas RAM sudah >85% murni karena game + sistem operasi sendiri, mode non-root tidak bisa memaksanya turun lebih jauh tanpa risiko force close.
- Perintah `pm trim-caches` membersihkan cache penyimpanan, bukan langsung RAM — karena itu mode **RAM Guard** di tengah game tidak menjalankan `pm trim-caches` otomatis untuk mencegah lag/stutter.
- Selalu gunakan **Restore Darurat** atau tunggu auto-restore saat keluar game untuk mengembalikan semua pengaturan sistem ke kondisi awal.

## Tautan

- Repository: https://github.com/zmrlvzrust/RielzGameBoost
- Releases: https://github.com/zmrlvzrust/RielzGameBoost/releases
