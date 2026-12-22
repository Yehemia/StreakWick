# DESIGN.md: StreakWick

Arah visual dan sistem desain untuk UI Jetpack Compose. Dokumen ini adalah sumber kebenaran untuk warna, tipografi, bentuk, gerak, dan isi setiap layar. Baca bersama [PRD.md](docs/PRD.md) bagian 4.

---

## 1. Identitas

**Design read:** utilitas pribadi Android yang dibuka sebentar setiap hari untuk satu pertanyaan, *"streak hari ini sudah aman belum?"*. Gaya **Tactile Neumorphism terukur** di atas **Dark Wine** tetap. Dial: ENERGY 2 / RHYTHM 2 / MOTION 1.

| Keputusan | Alasan |
| :--- | :--- |
| Tema gelap tetap, tanpa mode terang | Keputusan pemilik produk. Palet anggur pekat adalah identitas, dan aplikasi dibuka singkat sehingga satu tema yang dirawat baik lebih bernilai daripada dua tema setengah jadi. Tercatat sebagai override sadar untuk audit antislop. |
| Palet anggur, bukan hitam-merah-cyan TikTok | Membedakan dari aplikasi TikTok dan menghindari kesan klon. |
| Tactile hanya pada elemen yang ditekan atau jadi fokus | Bayangan ganda di semua elemen menghapus hierarki dan berat di-render pada daftar panjang. |
| Bahasa Indonesia sehari-hari | Pengguna utama berbahasa Indonesia; label harus terbaca tanpa terjemahan mental. |

**Motif identitas:** tepi atas berkilau tipis 1dp pada permukaan timbul, seperti pantulan cahaya pada kepingan palet. Motif ini hanya muncul di elemen tactile, jadi kemunculannya sendiri menandakan "ini bisa ditekan atau ini yang penting".

**Satu fokus per layar:** Beranda = Kartu Jadwal. Teman = daftar target. Riwayat = run terbaru. Pengaturan = kartu Sesi TikTok.

---

## 2. Warna

### 2.1 Palet Inti (dari pemilik produk)

| Token | Hex | Peran |
| :--- | :--- | :--- |
| `wine950` | `#1D1015` | Latar aplikasi |
| `wine800` | `#421B29` | Permukaan timbul (kartu fokus, nav bar, tombol sekunder) |
| `wine600` | `#702B40` | Tombol aksi utama, track switch aktif |
| `wine400` | `#A64C61` | Garis batas interaktif, ikon aktif, indikator tab terpilih. **Bukan untuk teks.** |
| `rose300` | `#D28B96` | Teks sekunder, focus ring |
| `blush100` | `#F1DDE0` | Teks utama, ikon utama |

### 2.2 Token Turunan

| Token | Hex | Peran |
| :--- | :--- | :--- |
| `wine900` | `#2A141D` | Permukaan datar (baris daftar, input, sheet) |
| `wine850` | `#351722` | Permukaan cekung saat ditekan |
| `outlineMuted` | `#5A2A3A` | Pemisah dekoratif antar baris (bukan batas kontrol) |
| `highlightEdge` | `#F1DDE0` @ 14% alpha | Kilau tepi atas permukaan timbul |
| `shadowDeep` | `#0D0609` @ 60% alpha | Bayangan jatuh permukaan timbul |

### 2.3 Warna Semantik Status

Selalu dipasangkan dengan **ikon + label teks**. Warna tidak pernah menjadi satu-satunya pembawa arti.

| Token | Hex | Label & ikon | Dipakai untuk |
| :--- | :--- | :--- | :--- |
| `statusOk` | `#5EBD8C` | "Aman" + ikon centang | 0 gagal beruntun, run sukses |
| `statusWarn` | `#E6B455` | "Perlu cek" + ikon segitiga seru | 1 sampai 2 gagal beruntun, run sebagian, offline |
| `statusBad` | `#FF6B6B` | "Bermasalah" / "Nonaktif" + ikon silang | 3+ gagal beruntun, run gagal, sesi habis, CAPTCHA |

### 2.4 Kontras Terukur (WCAG 2.x, dihitung, bukan perkiraan)

| Pasangan | Rasio | Status |
| :--- | :--- | :--- |
| `blush100` di `wine950` | 14.21 | Teks normal lulus |
| `blush100` di `wine900` | 13.29 | Teks normal lulus |
| `blush100` di `wine800` | 11.38 | Teks normal lulus |
| `blush100` di `wine600` | 7.66 | Label tombol utama lulus |
| `rose300` di `wine950` | 6.92 | Teks sekunder lulus |
| `rose300` di `wine900` | 6.47 | Teks sekunder lulus |
| `rose300` di `wine800` | 5.54 | Teks sekunder lulus |
| `rose300` di `wine600` | 3.73 | **Hanya teks besar (18sp+) atau ikon** |
| `blush100` di `wine400` | 4.22 | **Dilarang untuk teks normal** |
| `wine400` di `wine950` (batas kontrol) | 3.37 | Non-teks lulus (min 3:1) |
| `wine400` di `wine900` (batas kontrol) | 3.15 | Non-teks lulus |
| `statusOk` / `statusWarn` / `statusBad` di `wine900` | 7.51 / 9.06 / 6.22 | Teks status lulus |
| `statusOk` / `statusWarn` / `statusBad` di `wine800` | 6.43 / 7.76 / 5.33 | Teks status lulus |
| `statusBad` di `wine600` | 3.59 | **Jangan taruh teks status di atas tombol utama** |
| `outlineMuted` di `wine950` | 1.61 | Dekoratif saja, tidak boleh jadi satu-satunya batas kontrol |

Aturan turunan:
- Batas kontrol interaktif (input, switch off, tombol sekunder, chip) memakai `wine400`.
- Pasangan baru yang tidak ada di tabel wajib dihitung dulu sebelum dipakai.

---

## 3. Tipografi

**Typeface:** **Plus Jakarta Sans** (OFL), dibundel di `res/font/`, berat 400, 500, 600, 700. Dibuat oleh studio Indonesia untuk identitas kota Jakarta; huruf terbuka dan lebar sehingga label Bahasa Indonesia yang cenderung panjang tetap terbaca di layar kecil. Sertakan `OFL.txt`.

| Gaya | Ukuran / Tinggi baris | Berat | Pemakaian |
| :--- | :--- | :--- | :--- |
| `countdown` | 40sp / 44sp | 700, `fontFeatureSettings = "tnum"` | Hitung mundur di Kartu Jadwal |
| `titleL` | 22sp / 28sp | 700 | Judul layar |
| `titleM` | 18sp / 24sp | 600 | Judul kartu, judul sheet |
| `body` | 16sp / 24sp | 400 | Teks utama, isi baris |
| `bodyStrong` | 16sp / 24sp | 600 | Nama target, label tombol |
| `label` | 14sp / 20sp | 500 | Label input, teks sekunder, status |
| `caption` | 12sp / 16sp | 500 | Jam kirim terakhir, catatan kecil |

- Semua ukuran memakai `sp` dan tata letak harus tetap utuh pada skala font sistem 200% (teks membungkus, tidak terpotong).
- Angka yang berubah (hitung mundur, `7 dari 8`, jam) memakai `tnum` agar tidak bergoyang.
- Tanpa huruf kapital semua dengan tracking lebar. Kapitalisasi kalimat biasa.

---

## 4. Bentuk, Ruang, dan Elevasi

### 4.1 Radius

| Token | Nilai | Pemakaian |
| :--- | :--- | :--- |
| `radiusCard` | 20dp | Kartu fokus, kartu pengaturan, bottom sheet (sudut atas) |
| `radiusRow` | 12dp | Baris daftar, input, chip filter |
| `radiusPill` | 50% | Tombol aksi utama, switch, indikator tab terpilih |

### 4.2 Skala Ruang
`4, 8, 12, 16, 24, 32, 48` dp. Margin layar 16dp. Jarak antar kartu besar 24dp, antar baris daftar 8dp. Ruang kosong dipakai untuk memisahkan kelompok, bukan garis.

### 4.3 Tiga Tingkat Permukaan

| Tingkat | Tampilan | Dipakai di |
| :--- | :--- | :--- |
| **Datar** | `wine900`, tanpa bayangan, pemisah `outlineMuted` opsional | Baris Teman, baris Riwayat, input, sheet |
| **Timbul** | `wine800` + kilau `highlightEdge` 1dp di tepi atas + bayangan `shadowDeep` (offset y 6dp, blur 14dp) | Kartu Jadwal, nav bar, kartu Sesi TikTok, tombol utama |
| **Cekung** | `wine850` + bayangan dalam tipis di tepi atas, kilau hilang | Keadaan ditekan dari elemen timbul, track switch off |

Implementasi di `ui/theme/TactileModifiers.kt`:
- `Modifier.tactileRaised(shape)` dan `Modifier.tactilePressed(shape)` digambar dengan `drawBehind` satu lapis bayangan (`Paint.setShadowLayer` pada API 28+, `Modifier.shadow` sebagai fallback API 24 sampai 27) dan satu stroke gradien tepi atas.
- **Dilarang** dipakai di dalam item `LazyColumn`. Daftar memakai permukaan datar.
- Batas per layar: maksimal 4 elemen timbul terlihat bersamaan.

---

## 5. Gerak

| Interaksi | Durasi | Detail |
| :--- | :--- | :--- |
| Tekan elemen tactile | 90ms masuk, 140ms keluar | Timbul ke cekung, skala 0.98 |
| Perubahan status kartu (siap ke mengirim) | 200ms | Crossfade isi, tinggi kartu animasi |
| Progres pengiriman | linier mengikuti data | Tanpa animasi dekoratif tambahan |
| Buka sheet / pindah tab | bawaan Compose | Tidak ada transisi kustom |

- Jika `Settings.Global.ANIMATOR_DURATION_SCALE` bernilai 0, semua animasi kustom langsung ke keadaan akhir.
- Tanpa animasi melayang, berdenyut, atau berputar terus-menerus. Indikator "sedang mengirim" memakai bilah progres, bukan spinner tanpa akhir.

---

## 6. Komponen

| Komponen | Spesifikasi |
| :--- | :--- |
| **Tombol utama** | Pill, `wine600`, label `bodyStrong` `blush100`, tinggi 56dp, tactile timbul. Disabled: `wine800`, label `rose300`, tanpa kilau. |
| **Tombol sekunder** | Pill, latar transparan, batas 1dp `wine400`, label `blush100`, tinggi 48dp, datar. |
| **Tombol teks** | Label `rose300` `label`, area sentuh minimal 48x48dp. |
| **Switch** | Track 52x32dp. Off: cekung `wine850` + batas `wine400`. On: `wine600`, thumb `blush100` dengan ikon centang kecil agar status tidak hanya warna. |
| **Input** | `wine900`, radius 12dp, batas `wine400`, fokus: batas 2dp `rose300`. Label di atas field, selalu terlihat. Error: teks `statusBad` di bawah field + ikon. |
| **Chip filter** | Radius 12dp, terpilih: `wine800` + batas `wine400` + ikon centang. |
| **Badge jenis** | Teks `caption` "DM" atau "Grup" di permukaan `wine800`, radius 6dp. Fungsional: membedakan cara pencocokan target. |
| **Penanda kesehatan** | Ikon 16dp + label `label` berwarna semantik. Tidak pakai titik warna saja. |
| **Banner peringatan** | Permukaan datar `wine900`, batas 1dp warna semantik, ikon + satu kalimat masalah + satu tombol aksi. Maksimal satu banner tampil; prioritas: sesi habis/CAPTCHA, lalu izin notifikasi, lalu alarm presisi, lalu baterai. |
| **Nav bar bawah** | Tactile timbul, 4 item ikon + label selalu terlihat. Terpilih: indikator pill `wine600` di belakang ikon, label `blush100` 600. Tidak terpilih: ikon & label `rose300`. |
| **Ikon** | Material Symbols Rounded, satu warna, 24dp. Dipilih karena relevansi: `home`, `group`, `history`, `settings`, `send`, `stop_circle`, `refresh`, `wifi_off`, `lock`, `check_circle`, `warning`, `cancel`. |

Focus ring untuk navigasi keyboard/D-pad: 2dp `rose300` dengan jarak 2dp dari tepi elemen.

---

## 7. Spesifikasi Layar

Setiap layar data wajib punya keadaan **kosong**, **memuat**, dan **error**.

### 7.1 Tab Beranda

```text
[Banner kondisional, maks 1]
┌ Kartu Jadwal (timbul) ─────────────────┐
│ Pengiriman berikutnya                  │
│ 14j 22m            (countdown)         │
│ Besok, 07.30 · Mode jam weker          │
│ Hari ini: 7 dari 8 target terkirim     │
│ [ Jalankan Sekarang ]  (pill penuh)    │
└────────────────────────────────────────┘
Run terakhir · Hari ini 08.30
7 berhasil · 1 gagal (@andi)
[ Coba Ulang 1 Chat Gagal ]  (sekunder)
```

| Keadaan | Isi |
| :--- | :--- |
| Belum login | Kartu Jadwal diganti: "Masuk ke TikTok dulu supaya pesan bisa dikirim." + `[ Buka Login TikTok ]` |
| Belum ada target | "Belum ada teman atau grup." + `[ Tambah Target ]` membuka tab Teman |
| Jadwal nonaktif | Countdown diganti "Jadwal mati" + `[ Nyalakan Jadwal ]` |
| Sedang mengirim | Countdown diganti `3 dari 8 · Mengirim ke @budi`, bilah progres, tombol berubah `[ Hentikan Pengiriman ]` (sekunder dengan batas `statusBad`) |
| Semua terkirim hari ini | Baris status `statusOk`: "Semua target sudah terkirim hari ini" |
| Memuat | Kerangka kartu `wine900` tanpa animasi kilau |
| Error baca data | "Data jadwal tidak terbaca. Coba buka ulang aplikasi." + `[ Muat Ulang ]` |

Teks banner:
- Sesi habis: "Sesi TikTok keluar. Pengiriman berhenti sampai kamu masuk lagi." `[ Masuk Lagi ]`
- CAPTCHA: "TikTok minta verifikasi. Selesaikan sekali, lalu pengiriman lanjut." `[ Buka Verifikasi ]`
- Notifikasi mati: "Izin notifikasi mati. Kamu tidak akan tahu kalau pengiriman gagal." `[ Izinkan ]`
- Alarm presisi mati: "Izin alarm presisi mati. Jadwal bisa terlambat." `[ Buka Pengaturan ]`
- Baterai dibatasi: "Penghemat baterai bisa menghentikan pengiriman." `[ Atur Baterai ]`

### 7.2 Tab Teman

```text
Teman & Grup                [Impor] [Ekspor]
8 aktif · 6 teman · 2 grup
Urutan kirim: (Campuran) (Teman dulu) (Grup dulu)
┌──────────────────────────────────────┐
│ Budi            DM          [switch] │
│ @budi.santoso · Variasi acak         │
│ ✓ Aman · Terkirim 08.31              │
└──────────────────────────────────────┘
┌──────────────────────────────────────┐
│ Grup Kelas      Grup        [switch] │
│ Pesan khusus: "absen"                │
│ ⚠ Perlu cek · 2x gagal               │
└──────────────────────────────────────┘
                     [ + Tambah Target ]
```

- Ketuk baris: bottom sheet edit (Jenis DM/Grup, Username atau Nama grup, Nama tampilan, Sumber pesan, Pesan khusus, `[ Simpan ]`, `[ Kirim Sekarang ]`, `[ Hapus ]` dengan dialog konfirmasi menyebut nama target).
- Validasi username: huruf, angka, titik, garis bawah; `@` di depan dibuang otomatis; error "Username hanya boleh huruf, angka, titik, dan garis bawah."
- Kosong: "Belum ada target. Tambahkan username teman atau nama grup TikTok." + `[ Tambah Target ]`.
- Impor sukses: snackbar "12 target diimpor, 3 dilewati karena sudah ada."
- Impor gagal: "File ini bukan cadangan StreakWick yang valid."

### 7.3 Tab Riwayat

- Filter chip: `Semua`, `Ada gagal`, `Offline`.
- Baris: tanggal & jam, status (ikon + label semantik), ringkasan `7/8 terkirim`, sumber (`Terjadwal`, `Manual`, `Coba ulang`).
- Detail run (layar penuh): daftar per target dengan pesan yang dikirim, hasil, jumlah percobaan, dan alasan dalam bahasa biasa. Contoh pemetaan kode:
  - `USER_NOT_FOUND`: "Chat tidak ditemukan di inbox. Cek apakah username masih sama."
  - `INPUT_NOT_FOUND`: "Kolom pesan tidak muncul. Tampilan TikTok Web mungkin berubah."
  - `SEND_UNVERIFIED`: "Pesan dikirim tapi tidak bisa dipastikan masuk."
  - `TARGET_TIMEOUT`: "Terlalu lama tanpa respons dari halaman."
- Kosong: "Belum ada riwayat. Riwayat muncul setelah pengiriman pertama."

### 7.4 Tab Pengaturan

Urutan kelompok:
1. **Sesi TikTok** (kartu timbul): status "Terhubung sejak 20 Des" / "Belum masuk", `[ Buka WebView TikTok ]`, `[ Keluar & Hapus Sesi ]` (dialog konfirmasi).
2. **Jadwal**: switch Jadwal aktif, segmented `Interval` / `Jam tetap`, slider interval 1 sampai 23 jam (label "Setiap 23 jam") atau pemilih jam, peringatan bila jam tetap >= 21.00, pilihan `Mode jam weker` / `Mode presisi standar` dengan penjelasan satu kalimat masing-masing.
3. **Pengiriman**: rentang jeda acak (range slider 3 sampai 20 detik), switch "Nonaktifkan target setelah 3x tidak ditemukan", baris `Kelola Variasi Pesan` dengan jumlah aktif.
4. **Izin sistem**: tiap izin satu baris dengan status (ikon + "Aktif"/"Mati") dan tombol aksi bila mati: Notifikasi, Alarm presisi, Optimasi baterai, Panduan autostart (membuka layar petunjuk sesuai merek HP dari `Build.MANUFACTURER`).
5. **Tentang**: versi aplikasi, `Cek Pembaruan` (Tahap 2).

### 7.5 Layar Login WebView

- Top bar: tombol kembali, judul "Masuk TikTok", `[ Muat Ulang ]`.
- Bilah progres tipis di bawah top bar saat halaman memuat.
- Saat sesi terdeteksi: layar tertutup otomatis dan Beranda menampilkan snackbar "Berhasil masuk ke TikTok."
- Gagal muat: "Halaman TikTok tidak bisa dibuka. Periksa internet lalu muat ulang."

### 7.6 Layar Kelola Variasi Pesan

- Daftar baris datar dengan switch per variasi, ketuk untuk edit inline, geser atau menu untuk hapus.
- `[ + Tambah Variasi ]` dan menu `Kembalikan 50 Pesan Bawaan` (dialog konfirmasi; pesan buatan pengguna tidak dihapus).
- Batas: tidak bisa menonaktifkan variasi terakhir; pesan "Minimal satu variasi harus aktif."

---

## 8. Notifikasi

| Saluran | Kepentingan | Isi |
| :--- | :--- | :--- |
| `pengiriman_berjalan` | Rendah, tanpa suara | "Mengirim streak · 3 dari 8 · @budi" + progres + aksi `Hentikan` |
| `hasil_pengiriman` | Default | "Selesai: 7 dari 8 terkirim. Gagal: @andi" / "Semua 8 target terkirim" |
| `perlu_tindakan` | Tinggi | "Sesi TikTok keluar. Ketuk untuk masuk lagi." / "TikTok minta verifikasi. Ketuk untuk membuka." / "Tidak ada internet. Dicoba lagi pukul 09.30 (1 dari 3)." |

Ikon notifikasi: siluet api satu warna `R.drawable.ic_notification_streakwick` (24dp).

---

## 9. Kosakata Antarmuka

| Pakai | Hindari |
| :--- | :--- |
| Target | Kontak, recipient |
| Teman / Grup | DM user, group chat |
| Jalankan Sekarang | Run Now, Mulai |
| Hentikan Pengiriman | Stop, Batal |
| Coba Ulang X Chat Gagal | Retry |
| Variasi pesan | Template, pool |
| Sesi TikTok | Cookie, token |
| Terkirim / Gagal / Dilewati | Success / Failed / Skipped |

Jam ditulis format 24 jam dengan titik (`07.30`). Tanggal: `21 Des`, `Kemarin`, `Hari ini`. Tidak ada emoji di teks UI.

---

## 10. Aset Merek

- **Ikon aplikasi dan logo:** sudah terpasang dari `branding/` ke `res/drawable/` (`ic_launcher_background`, `ic_launcher_foreground`, `ic_launcher_monochrome`, `ic_notification_streakwick`, `logo_streakwick`).
- **Nama aplikasi:** **StreakWick** (final); semua string nama tetap berasal dari `R.string.app_name`.
