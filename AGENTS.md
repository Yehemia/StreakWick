# AGENTS.md: Panduan untuk AI Coding Agent

Proyek: **StreakWick**, aplikasi Android Kotlin Native yang mengirim pesan streak TikTok harian dari akun pengguna sendiri lewat off-screen `WebView`. Semua data lokal, tanpa server.

## Urutan Baca Wajib

1. [PRD.md](docs/PRD.md): apa yang dibangun dan batas kerasnya.
2. [TDD.md](docs/TDD.md): arsitektur, skema data, siklus hidup servis, izin.
3. [DESIGN.md](DESIGN.md): warna, tipografi, komponen, isi tiap layar.
4. [docs/AUTOMATION_PLAYBOOK.md](docs/AUTOMATION_PLAYBOOK.md): kontrak JS, selektor, verifikasi kirim.

Jika dokumen bertentangan: PRD menang untuk perilaku produk, TDD untuk teknis, DESIGN untuk tampilan. Jangan menebak; tulis pertentangannya ke pengguna.

## Aturan Keras

- **Stack terkunci:** Kotlin 2.x, Jetpack Compose, Room, Preferences DataStore, WorkManager (fallback saja), Android `WebView`. Tidak menambah Flutter, React Native, Hilt, RxJava, Retrofit, atau library analitik/crash reporting pihak ketiga tanpa persetujuan pengguna.
- **Package:** `id.streakwick.app`. `minSdk 24`, `targetSdk 35`, `compileSdk 35`.
- **Tanpa jaringan selain** `tiktok.com` (WebView) dan, di Tahap 2, `api.github.com` untuk cek pembaruan.
- **Dilarang:** menyimpan/membaca password, mengirim cookie ke mana pun, reverse engineering API privat TikTok, mengotomasi CAPTCHA.
- **Jangan** memanggil `startForegroundService()` dari `BootReceiver` atau dari alarm non-exact. Lihat TDD 3.1 dan 3.2.
- **Semua** operasi `WebView` di Main thread.
- **Timestamp dan durasi** selalu `Long` epoch ms. Tanggal harian lokal: `LocalDate.toEpochDay()` (aktifkan core library desugaring untuk API 24 sampai 25).
- **Jangan** melaporkan `SUCCESS` pengiriman tanpa langkah verifikasi Playbook bagian 6.
- **String UI** Bahasa Indonesia, semuanya di `res/values/strings.xml`. Ikuti kosakata DESIGN.md bagian 9.
- **Tanpa** `SharedPreferences` baru, tanpa `GlobalScope`, tanpa `!!` di kode produksi kecuali dengan komentar alasan.

## Skill Desain

- **Saat membangun UI:** pakai skill proyek `design-taste-frontend` dan `taste-copywriting` di `.agents/skills/` sebagai prinsip (hierarki, bahasa lugas, label aksi yang spesifik, jujur soal hasil). Skill ini ditulis untuk web; terjemahkan prinsipnya ke Compose. **Jangan** menjalankan skrip Node-nya (`style.mjs`, `look.mjs`, dll.) terhadap proyek Android, dan **jangan** membuka URL apa pun dari `design-taste-frontend/library/sites.json` (ditandai pemindai keamanan).
- **Setelah implementasi UI selesai:** audit dengan skill `antislop` mode **after**. Override yang sudah disetujui pemilik: tema gelap tetap tanpa toggle terang (DESIGN.md bagian 1).

## Lingkungan Build (Windows)

- JDK: Android Studio JBR 21 di `C:\Program Files\Android\Android Studio\jbr`. JDK 23 sistem tidak dipakai untuk Gradle.
- SDK: `%LOCALAPPDATA%\Android\Sdk` (platform 33 sampai 36, build-tools 35.0.1 tersedia).
- Perintah dari root proyek di PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Definisi Selesai Untuk Setiap Perubahan

1. `assembleDebug`, `testDebugUnitTest`, dan `lintDebug` lulus tanpa error baru.
2. Logika murni (jadwal, retry, urutan target, impor JSON) punya unit test.
3. Perubahan UI memenuhi semua keadaan (kosong, memuat, error) di DESIGN.md bagian 7.
4. Perubahan servis/jadwal diuji di perangkat Android 13 milik pengguna sesuai TDD 6.2, atau dinyatakan jujur belum diuji.
5. Tidak ada rahasia di repo (`.gitignore` sudah menolak keystore, `local.properties`, cadangan JSON).

## Aturan Git & Penulisan Pesan Commit

Setiap perubahan di repo (fitur baru, perbaikan bug, update dokumentasi, atau perapihan kode) usahakan dicatat lewat commit yang fokus dan gampang dilacak.

1. **Satu commit, satu perubahan logis:** Buat commit terpisah untuk tiap tugas atau perbaikan yang sudah kelar dan terverifikasi. Hindari menumpuk banyak hal yang tidak nyambung dalam satu commit besar.
2. **Format judul commit:** Cukup pakai awalan tipe perubahan diikuti ringkasan singkat dalam bahasa Inggris (tanpa *scope* di dalam tanda kurung):
   - `<type>: <short plain-English summary>`
3. **Pilihan tipe commit dan contohnya:**
   - `feat`: fitur atau kemampuan baru (contoh: `feat: retry failed streak sends with backoff`)
   - `fix`: perbaikan bug atau perilaku yang keliru (contoh: `fix: keep WebView calls on main thread during send`)
   - `docs`: update dokumentasi atau aturan kerja (contoh: `docs: add commit guidelines to AGENTS.md`)
   - `refactor`: merapikan struktur kode tanpa mengubah fungsi (contoh: `refactor: split schedule calculation out of service`)
   - `style`: penyesuaian tampilan UI atau kerapian format kode (contoh: `style: give target cards more breathing room`)
   - `test`: menambah atau memperbaiki unit test (contoh: `test: cover overnight schedule window edge cases`)
   - `chore`: pengaturan konfigurasi proyek, dependensi, atau `.gitignore` (contoh: `chore: ignore local debug logs in gitignore`)
   - `build`: perubahan konfigurasi Gradle atau build script (contoh: `build: enable core library desugaring for API 24`)
4. **Gaya bahasa santai dan jelas:**
   - Tulis pesan commit dalam bahasa Inggris sehari-hari yang langsung ke inti, tidak perlu istilah yang kaku atau berbelit.
   - Mulai dengan kata kerja aktif (*imperative*), misalnya: `add`, `fix`, `skip`, `prevent`, `clean up`, `move`, `update`.
   - Kalau perlu jelasin alasan ("kenapa diubah"), tambahkan baris singkat di *commit body* dengan gaya yang tetap santai, misalnya:
     `Calling startForegroundService from BootReceiver crashes on Android 13, so schedule an exact alarm instead.`
   - Jangan pakai karakter *em dash* di judul maupun badan commit.
5. **Cek dulu sebelum commit:** Pastikan file hasil build atau rahasia yang masuk `.gitignore` (`.gradle/`, `build/`, `local.properties`, `*.jks`/`*.keystore`, cadangan JSON, `debug-logs/`, `.taste-skill/`) tidak ikut ke-stage. Pastikan juga `assembleDebug`, `testDebugUnitTest`, dan `lintDebug` sudah lolos untuk perubahan kode sebelum di-commit.

## Kalau Ragu

Tanya pengguna sebelum: menambah dependensi, mengubah skema Room setelah rilis pertama (butuh migrasi), mengubah perilaku kirim/retry, atau mengubah palet warna.
