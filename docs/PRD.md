# Product Requirements Document (PRD): StreakPulse

- **Nama Produk (Kerja):** StreakPulse *(dapat diganti sebelum rilis publik)*
- **Platform Target:** Android (`minSdk 24` / Android 7.0 ke atas; dioptimalkan utama untuk **Android 13 / API 33**, kompatibel penuh hingga Android 14-16 / `targetSdk 35`)
- **Tech Stack:** 100% Kotlin Native + Jetpack Compose + Room + Preferences DataStore + Android System `WebView`
- **Bahasa Antarmuka:** Bahasa Indonesia
- **Model Distribusi:** Berkas `.apk` mandiri melalui GitHub Releases (100% lokal di perangkat, tanpa server eksternal)

---

## 1. Visi & Tujuan Produk

**StreakPulse** adalah aplikasi utilitas Android pribadi yang mengirim pesan langsung (DM) maupun pesan grup TikTok secara otomatis satu kali setiap hari dari akun pengguna sendiri di latar belakang perangkat. Aplikasi memastikan giliran pengiriman pesan harian pengguna selalu tercatat sebelum pukul `23:59` waktu lokal, bahkan ketika layar ponsel terkunci dan aplikasi dalam keadaan tertutup.

### Masalah yang Diselesaikan
1. Pengguna kehilangan hitungan streak TikTok puluhan hingga ratusan hari hanya karena lupa menekan tombol kirim di hari yang sibuk.
2. Solusi bot berbasis server pihak ketiga berbahaya bagi keamanan akun karena meminta kredensial/cookie ke server luar dan memalsukan tanda tangan API internal TikTok.

### Konteks Aturan Streak TikTok (Fakta Produk)
- Siklus harian streak TikTok dihitung berdasarkan **hari kalender zona waktu lokal perangkat** (batas akhir pukul `23:59:59` waktu lokal).
- Streak TikTok bersifat **dua arah (*two-way*)**: agar streak tetap menyala, pengguna **dan** teman lawan bicara masing-masing wajib mengirim minimal satu pesan di hari kalender yang sama.
- StreakPulse menjamin **giliran pengiriman dari sisi pengguna** tidak pernah terlewat. Aplikasi tidak mengklaim dapat mempertahankan streak seorang diri apabila lawan bicara tidak membalas di hari tersebut.

---

## 2. Sasaran, Non-Sasaran, & Batasan Keras (Anti-Goals)

### 2.1 Sasaran Utama (Goals)
- **Otomasi latar belakang mandiri:** Berjalan tepat waktu melalui `AlarmManager` + `ForegroundService` + `WebView` tanpa membuka layar, lalu segera mematikan layanan begitu seluruh antrean selesai untuk menghemat baterai dan RAM.
- **Privasi lokal penuh:** Seluruh sesi cookie, daftar target, variasi pesan, dan riwayat eksekusi hanya tersimpan di ruang penyimpanan internal aplikasi di ponsel pengguna.
- **Ketahanan operasional:** Menangani kondisi perangkat tanpa internet (*offline*), ponsel *restart*, kegagalan pencarian kontak sementara, sesi login kedaluwarsa, hingga kemunculan halaman verifikasi/CAPTCHA tanpa membuat jadwal hari berikutnya macet.
- **Transparansi hasil:** Pengguna dapat melihat dalam 3 detik di halaman Beranda kapan jadwal berikutnya berjalan, berapa target yang sudah terkirim hari ini, dan kontak mana saja yang gagal beserta penyebab pastinya.

### 2.2 Bukan Sasaran (Non-Goals)
- Bukan bot *auto-reply* atau pembaca pesan masuk.
- Bukan alat pemasaran atau pengiriman pesan masal (*spam*). Aplikasi dirancang untuk pemakaian wajar lingkaran pertemanan pribadi (rekomendasi aktif <= 25 target, batas maksimum sistem 50 target).
- Tidak mendukung multi-akun TikTok secara bersamaan dalam satu instalasi.
- Tidak menargetkan platform iOS atau web desktop.

### 2.3 Batasan Keras / Anti-Goals (Kondisi Gagal Produk)
Produk dianggap gagal meskipun secara teknis dapat mengirim pesan apabila melakukan salah satu hal berikut:
1. Membaca, merekam, atau menyimpan password/OTP TikTok pengguna.
2. Mengirim cookie sesi, daftar kontak, atau telemetri apa pun ke server eksternal.
3. Menggunakan *reverse-engineering* terhadap endpoint atau parameter enkripsi privat TikTok (`X-Bogus`, `X-Argus`, `msToken`).
4. Mencoba menyelesaikan, mengklik, atau mengakali tantangan CAPTCHA / verifikasi anti-bot secara otomatis. Saat CAPTCHA terdeteksi, aplikasi **wajib** menghentikan eksekusi dan meminta pengguna menyelesaikannya secara manual lewat layar `WebView`.
5. Membiarkan `ForegroundService` atau `WakeLock` tetap hidup di latar belakang setelah siklus pengiriman berakhir.

---

## 3. Ruang Lingkup Fitur

### 3.1 Tahap 1: MVP (Wajib Agar Jalan Otomatis & Stabil)

#### F-01: Login & Manajemen Sesi Lokal 1x (`LoginWebView`)
- Menyediakan layar penuh `WebView` internal yang memuat `https://www.tiktok.com/login`.
- Mengunci satu string *User-Agent* Chrome Desktop sejak saat login dan menyimpannya ke DataStore agar selalu dipakai identik oleh `WebView` latar belakang.
- Menahan semua *redirect* skema aplikasi native (`snssdk1180://`, `snssdk1233://`, `aweme://`, `tiktok://`, `intent://`) agar pengguna tidak terlempar ke aplikasi TikTok bawaan HP. Jika URL skema kustom membawa parameter `params_url=https://...`, ekstrak URL HTTPS tersebut dan muat tetap di dalam `WebView`.
- Mendeteksi keberhasilan login secara otomatis dengan memeriksa ketersediaan cookie sesi (`sessionid`, `sessionid_ss`, atau `sid_tt`) pada `CookieManager` untuk domain `.tiktok.com`, lalu segera memanggil `CookieManager.flush()`.
- Berfungsi ganda sebagai **Layar Pemulihan Sesi & Verifikasi Manual** saat sesi keluar atau ketika pengguna harus menyelesaikan CAPTCHA.
- Menyediakan aksi `Keluar & Hapus Sesi` di Pengaturan yang menghapus seluruh cookie `WebView` dan menonaktifkan jadwal aktif.

#### F-02: Manajemen Daftar Target (Teman DM & Grup Chat)
- Operasi CRUD lengkap (Tambah, Ubah, Hapus, Aktif/Nonaktif) untuk dua jenis target:
  - **Teman (`DM`):** diidentifikasi melalui `username` TikTok (input `@username` otomatis dibersihkan dari karakter `@` di depan dan spasi; pencocokan tidak peka huruf besar/kecil) serta `displayName` opsional sebagai label tampilan.
  - **Grup (`GROUP`):** diidentifikasi melalui `displayName` yang dicocokkan terhadap teks judul header grup di TikTok Web (pencocokan *substring case-insensitive* setelah *trim*, karena grup TikTok tidak memiliki `@username`).
- Pengaturan urutan prioritas pengiriman:
  - **Campuran (`MIXED`):** mengikuti urutan daftar yang disusun pengguna.
  - **Teman Dulu (`FRIENDS_FIRST`):** memproses semua target `DM` aktif terlebih dahulu, baru target `GROUP`.
  - **Grup Dulu (`GROUPS_FIRST`):** memproses semua target `GROUP` aktif terlebih dahulu, baru target `DM`.
- **Perlindungan Anti-Kirim-Ganda Harian:** pada eksekusi terjadwal maupun tombol utama `Jalankan Sekarang`, target yang sudah memiliki catatan berhasil terkirim di tanggal kalender lokal hari ini (`lastSentEpochDay == todayEpochDay`) otomatis dilewati dan dihitung sebagai *"Sudah terkirim hari ini"*. Pengguna tetap bisa memicu pengiriman paksa satu kontak lewat menu opsi pada baris kontak di tab Teman.

#### F-03: Pesan Khusus & Pool Variasi Pesan Acak
- Menyediakan **Pool Variasi Pesan Acak Global** berisi bawaan 50 teks pendek kasual Bahasa Indonesia (contoh: `"pagi"`, `"streak"`, `"hadir"`, `"absen hari ini"`, `"aman"`, dll. tanpa bergantung pada teks panjang yang kaku).
- Pengguna dapat menambah, mengubah, mengaktifkan/menonaktifkan, atau menghapus item di dalam *pool* melalui sub-layar `Kelola Variasi Pesan` (wajib menyisakan minimal 1 variasi aktif).
- Saat run dimulai, daftar variasi aktif diacak (*Fisher-Yates shuffle*) sehingga kontak ke-1, ke-2, dan seterusnya menerima variasi yang berbeda dalam satu sesi.
- Setiap target di tab Teman memiliki pilihan sumber pesan:
  - `Pakai Variasi Acak` (mengambil dari *pool* global).
  - `Pesan Khusus` (mengirim teks kustom tetap milik target tersebut, maksimal 280 karakter).

#### F-04: Penjadwalan Anti-Doze & Jeda Pengiriman Manusiawi
- Dua mode penjadwalan:
  1. **Interval Jam (`INTERVAL`):** rentang `1` hingga `23` jam dari waktu selesai run terakhir (nilai bawaan: **23 jam**).
  2. **Jam Harian Tetap (`FIXED_TIME`):** pemilihan jam dan menit tetap setiap hari (`00:00` sampai `23:59` waktu lokal).
- **Peringatan Batas Tengah Malam:** jika mode `FIXED_TIME` diatur pada pukul **`21:00` atau lebih malam** (kurang dari 3 jam sebelum pukul `00:00`), UI menampilkan peringatan langsung di bawah pemilih jam: *"Jadwal terlalu dekat tengah malam. Sisa waktu hari ini kurang dari 3 kali percobaan ulang jika internet sedang mati."*
- Dua mode pemicu alarm di Pengaturan:
  - **Mode Jam Weker (`ALARM_CLOCK` - Bawaan):** memakai `AlarmManager.setAlarmClock()`, paling tahan pembatasan baterai OEM di Android 13+, dengan keterangan jujur di UI bahwa sebagian ponsel menampilkan ikon jam kecil di status bar.
  - **Mode Presisi Standar (`EXACT_IDLE`):** memakai `AlarmManager.setExactAndAllowWhileIdle()` tanpa ikon jam weker di status bar.
- **Jeda Acak Antar-Chat (*Human Jitter*):** jeda waktu sebelum berpindah dari satu target ke target berikutnya dipilih secara acak dalam rentang `minDelaySeconds` hingga `maxDelaySeconds` (bawaan: **4 sampai 9 detik**, dapat diatur antara `3` hingga `20` detik).

#### F-05: Otomasi Latar, Verifikasi Pengiriman, & Resiliensi Kegagalan
- **Pemeriksaan Koneksi Pra-Eksekusi:** sebelum menginisialisasi `WebView`, servis memeriksa konektivitas aktif (`WIFI` atau `CELLULAR` dengan kapabilitas internet). Jika *offline*:
  - Lewati inisialisasi `WebView`.
  - Catat riwayat run berstatus `OFFLINE`.
  - Tampilkan notifikasi bahwa pengiriman ditunda karena tidak ada internet.
  - Jadwalkan *retry* otomatis **1 jam kemudian** (maksimal **3 kali *retry* per hari kalender**; jika kuota *retry* harian habis, kembalikan ke jadwal reguler berikutnya).
- **Verifikasi Pengiriman Nyata:** pesan baru dinyatakan `SUCCESS` apabila teks berhasil disuntikkan ke editor pesan TikTok, aksi kirim dipicu, **dan** skrip memverifikasi kotak editor kembali kosong (atau *bubble* pesan baru muncul di panel percakapan tanpa indikator gagal kirim).
- **Percobaan Ulang Dalam Sesi:** jika satu target gagal karena kendala DOM sementara, coba ulang hingga maksimal 3 kali di sesi yang sama sebelum menandainya gagal dan lanjut ke target berikutnya.
- **Tunda Penonaktifan Otomatis 3x Gagal:** apabila satu target gagal dengan kode `USER_NOT_FOUND` pada **3 sesi run berbeda secara berturut-turut** (`consecutiveFailures >= 3`) dan pengaturan *Nonaktifkan Otomatis Target Tak Ditemukan* menyala, target otomatis diubah menjadi nonaktif (`isEnabled = false`) dan dilaporkan di notifikasi selesai. Jika suatu run berhasil pada percobaan ke-2 atau ke-3, `consecutiveFailures` langsung direset ke `0`.
- **Deteksi Sesi Habis & CAPTCHA:** apabila `WebView` terlempar ke URL `/login` atau menemukan elemen CAPTCHA/verifikasi keamanan, servis langsung membatalkan sisa antrean, mencatat status `AUTH_REQUIRED` atau `CAPTCHA_DETECTED`, serta memunculkan notifikasi tindakan langsung menuju `LoginWebView`.
- **Aksi Manual di Beranda:**
  - `Jalankan Sekarang`: memicu `StreakForegroundService` seketika untuk semua target aktif yang belum terkirim hari ini.
  - `Hentikan Pengiriman`: tampil menggantikan tombol utama selama servis berjalan untuk membatalkan proses dengan bersih.
  - `Coba Ulang X Chat Gagal`: tampil pada kartu ringkasan apabila run terakhir berstatus `PARTIAL` atau `FAILED`, hanya memproses ID target yang gagal tanpa mengubah jam jadwal harian reguler.

#### F-06: Notifikasi, Riwayat Run, & Indikator Kesehatan Kontak
- **Notifikasi Progres (Ongoing):** memperbarui teks dan bilah progres per target (`3/8: Mengirim ke @budi`), tenang tanpa bunyi/getar berulang.
- **Notifikasi Hasil Akhir:** menyebutkan total berhasil/target serta mencantumkan hingga **5 nama target yang gagal** (contoh: `Selesai: 6/8 terkirim, 2 gagal (@andi, Grup Kelas)` atau `+X lainnya`).
- **Indikator Kesehatan 3 Tingkat di Daftar Teman** (wajib menampilkan ikon + label teks + warna semantik):
  - **Aman** (Hijau): `0` kegagalan beruntun.
  - **Perlu Cek** (Kuning): `1` atau `2` kegagalan beruntun.
  - **Bermasalah / Nonaktif** (Merah Koral): `>= 3` kegagalan beruntun.
- **Tab Riwayat:** menyimpan daftar eksekusi per tanggal/jam dengan status (`SUCCESS`, `PARTIAL`, `FAILED`, `OFFLINE`, `AUTH_REQUIRED`, `CAPTCHA_DETECTED`, `CANCELLED`, `TIMEOUT`) beserta rincian per target yang dapat dibuka.

#### F-07: Cadangan Lokal JSON (Impor & Ekspor)
- Ekspor daftar target beserta *pool* variasi pesan ke berkas `.json` pilihan pengguna melalui pemilih dokumen standar Android (Storage Access Framework).
- Impor berkas `.json` dengan dua pilihan penggabungan: **Gabungkan (Lewati `@username`/grup yang sudah ada)** atau **Ganti Seluruh Daftar**.
- Berkas ekspor tidak pernah menyertakan cookie atau data sesi akun.

---

### 3.2 Tahap 2: Pengembangan Opsional (Pasca-MVP)

#### F-08: Konfigurasi Selektor JS Modular & Ekspor Log Eksekusi
- Memisahkan daftar selektor CSS/`data-e2e` TikTok Web ke berkas JSON konfigurasi lokal yang dapat diperbarui pengguna (lewat impor file JSON selektor baru) saat TikTok mengubah tampilan web tanpa perlu membangun ulang APK.
- Tombol `Ekspor Log Debug (.txt)` pada detail item Riwayat untuk menyimpan jejak langkah DOM tanpa menyertakan nilai cookie sensitif.

#### F-09: Pemeriksaan Pembaruan APK dari GitHub Releases
- Tombol `Cek Pembaruan Aplikasi` di tab Pengaturan yang memeriksa rilis terbaru dari endpoint GitHub Releases repo proyek, menampilkan catatan rilis (*changelog*), mengunduh aset `.apk`, dan meneruskannya ke installer sistem Android melalui `FileProvider`.

---

## 4. Peta Layar & Alur Pengguna

Aplikasi terdiri dari **4 Tab Navigasi Bawah** dan **2 Layar Pendukung**:

1. **Tab 1 - Beranda:**
   - Banner Peringatan Kontekstual (hanya muncul bila sesi belum login, terkena CAPTCHA, atau izin wajib Android 13+ seperti Notifikasi/Baterai belum aktif).
   - Kartu Fokus Utama: hitung mundur jadwal berikutnya dari waktu alarm yang benar-benar terdaftar, indikator jumlah target yang sudah terkirim hari ini, serta tombol utama `Jalankan Sekarang` (atau `Hentikan Pengiriman` saat aktif).
   - Kartu Ringkasan Run Terakhir beserta tombol `Coba Ulang X Chat Gagal` bila ada target yang belum berhasil.
2. **Tab 2 - Teman:**
   - Ringkasan jumlah teman & grup aktif, pemilih urutan kirim (`Campuran`, `Teman Dulu`, `Grup Dulu`), aksi `Impor` / `Ekspor` di bilah atas.
   - Daftar target dengan badge `DM` / `Grup`, status kesehatan 3 tingkat, jam kirim terakhir, dan *switch* aktif/nonaktif.
   - Tombol `+ Tambah Target` dan *sheet* edit target (termasuk pemilihan `Pakai Variasi Acak` vs `Pesan Khusus` dan aksi `Kirim Paksa Sekarang`).
3. **Tab 3 - Riwayat:**
   - Daftar eksekusi terurut dari terbaru beserta filter ringkas (`Semua`, `Ada Gagal`, `Offline`).
   - Detail log per eksekusi yang menampilkan hasil tiap target dan alasan kegagalan spesifik.
4. **Tab 4 - Pengaturan:**
   - Kartu Sesi TikTok: indikator status sesi, tombol `Buka WebView TikTok` (login / re-login / selesaikan CAPTCHA), tombol `Keluar & Hapus Sesi`.
   - Menu `Kelola Variasi Pesan` (membuka layar pengelola *pool* pesan acak).
   - Pengaturan Jadwal (aktif/nonaktif jadwal, mode Interval vs Jam Tetap, Mode Jam Weker vs Presisi Standar) & Pengaturan Pengiriman (rentang jeda acak antar-chat, *toggle* nonaktifkan otomatis 3x gagal).
   - Panel Kesehatan Izin Sistem Android (*Notifikasi*, *Alarm Presisi*, *Optimasi Baterai*, dan *Panduan Autostart HP*).
5. **Layar Pendukung A - `LoginWebViewScreen`:** layar penuh login TikTok & penyelesaian CAPTCHA dengan tombol `Muat Ulang` dan indikator deteksi sesi otomatis.
6. **Layar Pendukung B - `MessagePoolScreen`:** pengelola daftar variasi pesan acak global beserta tombol `Kembalikan 50 Pesan Bawaan`.

---

## 5. Kriteria Penerimaan & Skenario Kasus Tepi (Edge Cases)

| ID | Skenario | Perilaku Wajib Sistem |
| :--- | :--- | :--- |
| **AC-01** | Layar HP Android 13 mati & terkunci selama > 6 jam saat jadwal tiba | Alarm membangunkan `AlarmReceiver`, menyalakan `StreakForegroundService` + `PARTIAL_WAKE_LOCK`, mengirim semua pesan via *off-screen* `WebView`, menjadwalkan alarm berikutnya, lalu mematikan servis sampai bersih. |
| **AC-02** | HP berada dalam Mode Pesawat / kuota habis saat alarm berbunyi | Servis mendeteksi tidak ada internet, tidak memuat `WebView`, mencatat log `OFFLINE`, mengirim notifikasi penundaan, menjadwalkan ulang +1 jam (maksimal 3x sehari), dan langsung berhenti. |
| **AC-03** | HP *restart* / habis baterai lalu dinyalakan kembali | `BootReceiver` menerima `BOOT_COMPLETED`, membaca konfigurasi jadwal dari DataStore, menghitung serta mendaftarkan kembali alarm berikutnya tanpa menyalakan `ForegroundService` secara langsung. |
| **AC-04** | Pengguna menekan `Jalankan Sekarang` padahal 5 dari 7 teman sudah terkirim pagi tadi | Servis hanya memproses 2 teman yang belum terkirim hari ini dan mencatat 5 teman lainnya sebagai dilewati (*sudah terkirim hari ini*). |
| **AC-05** | TikTok Web menampilkan *slider/puzzle CAPTCHA* saat membuka halaman pesan | Skrip mendeteksi indikator CAPTCHA, menghentikan proses saat itu juga, menyimpan log `CAPTCHA_DETECTED`, dan mengirim notifikasi `"Verifikasi TikTok diperlukan: Ketuk untuk membuka aplikasi"`. |
| **AC-06** | Teman mengganti `@username` sehingga tidak ditemukan di inbox | Run ke-1 dan ke-2 menaikkan status kontak menjadi Kuning (`Perlu Cek: 1x/2x gagal`). Pada run gagal ke-3 berturut-turut, kontak ditandai Merah Koral dan dinonaktifkan otomatis jika opsi auto-disable aktif. |
| **AC-07** | Pengguna menekan `Jalankan Sekarang` bertepatan detik alarm terjadwal berbunyi | Mutex eksekusi di `StreakForegroundService` menolak pemicu kedua tanpa memutus run pertama yang sedang berjalan. |
