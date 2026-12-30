<p align="center">
  <img src="branding/logo.svg" alt="StreakWick" width="320" />
</p>

<p align="center">
  Aplikasi Android lokal untuk menjaga giliran kirim pesan streak TikTok harian secara otomatis, langsung dari perangkatmu sendiri.
</p>

<p align="center">
  <a href="https://github.com/Yehemia/StreakTiktok/releases/latest"><strong>Unduh APK Terbaru (GitHub Releases)</strong></a>
</p>

---

## Tentang StreakWick

StreakWick membantu kamu mengirim pesan harian ke **Teman (DM)** maupun **Grup** TikTok sekali sehari melalui `WebView` lokal di latar belakang. Cocok buat kamu yang sering lupa kirim pesan sebelum jam `23:59`, tanpa harus menyerahkan akun atau cookie ke bot/server pihak ketiga.

> **Penting soal aturan streak TikTok:** streak bersifat dua arah. StreakWick memastikan giliran kirim dari akun kamu tidak terlewat, tetapi tidak bisa mempertahankan streak sendirian jika lawan bicara tidak membalas di hari yang sama.

## Fitur Utama

- **Otomatis di latar belakang:** berjalan menggunakan `AlarmManager` (`Mode jam weker` atau `Mode presisi standar`) + `ForegroundService` + off-screen `WebView`, lalu langsung berhenti begitu antrean selesai agar hemat baterai.
- **100% lokal & transparan:** seluruh sesi `WebView`, daftar target, variasi pesan, dan riwayat tersimpan di penyimpanan internal ponsel (`allowBackup="false"`). Tidak ada server eksternal, analitik, atau crash reporting pihak ketiga.
- **Login resmi lewat WebView:** tidak pernah membaca atau menyimpan password/OTP TikTok. Sesi login hanya dipakai oleh `WebView` lokal.
- **Dukungan Teman & Grup:** pilih urutan kirim (`Campuran`, `Teman dulu`, `Grup dulu`), batas maksimal 50 target (disarankan aktif paling banyak 25).
- **Variasi pesan & pesan khusus:** tersedia 48 variasi pesan bawaan Bahasa Indonesia yang diacak per sesi, bisa ditambah/ubah sendiri, atau pakai pesan khusus per target.
- **Tahan kendala harian:**
  - Anti-kirim-ganda dalam satu hari kalender lokal.
  - Deteksi offline dan koneksi buruk dengan percobaan ulang otomatis (+1 jam, maksimal 3x sehari).
  - Verifikasi kirim nyata sebelum melaporkan `Terkirim`.
  - Penanda kesehatan 3 tingkat (`Aman`, `Perlu cek`, `Bermasalah`) dan opsi nonaktifkan otomatis setelah 3x tidak ditemukan.
  - Berhenti otomatis jika sesi keluar atau TikTok meminta CAPTCHA/verifikasi, lalu memunculkan notifikasi untuk diselesaikan manual.
- **Cadangan lokal JSON:** ekspor dan impor daftar target + variasi pesan tanpa menyertakan cookie atau data sesi.

## Hal yang Tidak Dilakukan Aplikasi Ini

StreakWick sengaja tidak melakukan:

- Membaca, menyimpan, atau mengirim password/OTP/cookie ke server luar.
- Memanggil atau me-reverse-engineer API privat TikTok (`X-Bogus`, `X-Argus`, `msToken`).
- Mengakali atau menyelesaikan CAPTCHA secara otomatis.
- Menjadi bot auto-reply atau alat kirim pesan massal (spam).

## Persyaratan

- Android 7.0 (`minSdk 24`) ke atas. Dioptimalkan utama untuk Android 13 (`API 33`) sampai Android 15 (`targetSdk 35`).
- Koneksi internet untuk memuat TikTok Web saat login dan pengiriman.

## Cara Install & Mulai Pakai

1. Unduh file `.apk` terbaru dari halaman [Releases](https://github.com/Yehemia/StreakTiktok/releases/latest) dan install di ponsel Android.
2. Buka **StreakWick**, lalu masuk ke tab **Pengaturan** > **Buka WebView TikTok** untuk login ke akun TikTok milikmu (cukup sekali selama sesi masih aktif).
3. Di tab **Teman**, tekan **Tambah Target** untuk memasukkan username teman (tanpa perlu mengetik `@`) atau nama grup sesuai judul di TikTok Web.
4. Di tab **Pengaturan**, pastikan izin sistem aktif:
   - **Notifikasi** (agar tahu hasil pengiriman atau jika perlu verifikasi).
   - **Alarm presisi** (agar jadwal tidak meleset).
   - **Optimasi baterai** diatur tidak dibatasi.
   - **Panduan autostart** (ikuti langkah sesuai merek HP, terutama Xiaomi/MIUI/HyperOS, Oppo, Vivo, Realme).
5. Atur **Jadwal** (mode **Interval** atau **Jam tetap**) dan coba kirim pertama lewat tombol **Jalankan Sekarang** di tab **Beranda**.

> **Tips untuk HP Xiaomi / POCO / Redmi:** selain mengaktifkan Autostart dan mematikan pembatasan baterai, kunci aplikasi StreakWick di menu Recent Apps supaya tidak ikut dimatikan sistem saat layar mati lama.

## Build dari Source

### Prasyarat

- JDK 17 atau JDK 21 (misalnya Android Studio JBR 21).
- Android SDK dengan platform 35 dan build-tools 35.0.1.

### Perintah Build (PowerShell / Windows)

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
```

Hasil debug APK tersedia di `app/build/outputs/apk/debug/app-debug.apk`.

### Build Release Signed (Opsional)

Untuk membuat APK release yang bisa diperbarui (*overwrite install*) tanpa kehilangan data:

1. Salin `keystore.properties.example` menjadi `keystore.properties` (file ini sudah diabaikan oleh `.gitignore`).
2. Isi lokasi file `.jks`, password, dan alias keystore milikmu (simpan file keystore **di luar** folder repo).
3. Jalankan:

```powershell
.\gradlew.bat :app:assembleRelease
```

Gradle juga mendukung environment variable `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD`. Jika tidak diisi, `:app:assembleRelease` tetap berhasil tetapi menghasilkan APK *unsigned*.

## Teknologi

- Kotlin 2.x & Jetpack Compose (Material 3)
- Room Database & Preferences DataStore
- WorkManager (fallback saja) & AlarmManager
- Android System `WebView`
- Tipografi: [Plus Jakarta Sans](app/src/main/assets/licenses/OFL-PlusJakartaSans.txt) (SIL Open Font License)

## Lisensi & Disclaimer

Kode sumber StreakWick dilisensikan di bawah [MIT License](LICENSE).

StreakWick adalah proyek independen dan tidak berafiliasi dengan, disponsori oleh, atau didukung oleh TikTok maupun ByteDance. Gunakan secara wajar untuk keperluan pribadi dan patuhi ketentuan layanan platform yang berlaku. Pengembang tidak bertanggung jawab atas perubahan tampilan TikTok Web, pembatasan akun, atau hilangnya streak.
