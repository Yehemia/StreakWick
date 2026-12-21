# Automation Playbook: Injeksi JavaScript TikTok Web

Dokumen ini menjelaskan cara `StreakForegroundService` mengendalikan halaman `https://www.tiktok.com/messages` di dalam off-screen `WebView`. Baca bersama [TDD.md](../TDD.md) bagian 3.3.

> [!IMPORTANT]
> Selektor DOM TikTok Web **berubah tanpa pemberitahuan**. Semua selektor di dokumen ini adalah titik awal yang diamati dari implementasi referensi dan **wajib diverifikasi ulang** di perangkat nyata sebelum milestone otomasi dinyatakan selesai. Jangan pernah menganggap selektor benar tanpa log bukti.

---

## 1. Prinsip Keras

1. **Satu halaman, banyak target.** Muat `/messages` satu kali per sesi run. Untuk target berikutnya, suntik ulang skrip di SPA yang sama tanpa `reload`.
2. **Tidak menyentuh API privat.** Tidak memanggil endpoint internal, tidak membaca/menyusun `X-Bogus`, `msToken`, atau parameter tanda tangan lain. Semua interaksi lewat DOM seperti pengguna.
3. **Tidak mengakali CAPTCHA.** Jika indikator verifikasi muncul, laporkan `CAPTCHA_DETECTED` dan berhenti. Jangan klik, geser, atau menunggu tantangan selesai sendiri.
4. **Tidak pernah melaporkan sukses tanpa verifikasi.** Lihat bagian 6.
5. **Skrip idempoten dan terisolasi.** Bungkus dalam IIFE, tanpa variabel global kecuali satu namespace `window.__streakPulse` untuk status sesi. Setiap injeksi membawa `runToken` unik; callback dengan token kedaluwarsa diabaikan di sisi Kotlin.

---

## 2. Kontrak Jembatan Kotlin ⇄ JS

Nama objek yang didaftarkan via `addJavascriptInterface`: **`StreakBridge`**.

| Arah | Fungsi | Payload |
| :--- | :--- | :--- |
| JS → Kotlin | `StreakBridge.onTargetResult(json: String)` | Hasil akhir satu target (lihat skema di bawah). |
| JS → Kotlin | `StreakBridge.onPageState(json: String)` | Status halaman: `READY`, `LOGIN_REQUIRED`, `CAPTCHA_DETECTED`, `NO_CHAT_LIST`. |
| JS → Kotlin | `StreakBridge.log(level: String, message: String)` | Jejak diagnostik. Kotlin memotong total log per run di 64 KB dan menyaring string yang mirip cookie/token. |

Skema `onTargetResult`:

```json
{
  "runToken": "c1f4...",
  "targetId": "uuid-target",
  "status": "SUCCESS | FAILED",
  "errorCode": null,
  "detail": "Terkirim dan editor kosong setelah 800 ms",
  "attempt": 1
}
```

Parameter target **tidak** disisipkan dengan `String.replace` ke template skrip. Kotlin mengirim satu objek konfigurasi lewat `JSONObject.quote()` / `org.json` sehingga karakter kutip, backslash, emoji, dan baris baru aman:

```kotlin
val config = JSONObject()
    .put("runToken", runToken)
    .put("targetId", target.id)
    .put("type", target.type)            // "DM" | "GROUP"
    .put("username", target.username)    // lowercase, tanpa "@"
    .put("groupName", target.displayName)
    .put("message", messageText)
    .put("selectors", selectorsJson)     // isi tiktok_selectors.json
webView.evaluateJavascript("window.__streakPulseRun($config);", null)
```

`tiktok_automation.js` dimuat sekali setelah `onPageFinished` untuk `/messages` dan mendefinisikan `window.__streakPulseRun`.

### Kode Error Terstruktur

| Kode | Arti | Dihitung ke `consecutiveFailures`? |
| :--- | :--- | :--- |
| `USER_NOT_FOUND` | Target tidak ditemukan setelah scroll habis. | Ya, dan dasar auto-nonaktif 3x. |
| `CHAT_LIST_EMPTY` | Daftar percakapan tidak muncul dalam 10 detik. | Tidak (masalah halaman, bukan target). |
| `INPUT_NOT_FOUND` | Editor pesan tidak ditemukan setelah chat terbuka. | Ya. |
| `TYPE_FAILED` | Teks tidak masuk ke editor. | Ya. |
| `SEND_UNVERIFIED` | Aksi kirim dipicu tapi verifikasi gagal. | Ya. |
| `TARGET_TIMEOUT` | Callback tidak datang dalam 60 detik (diisi Kotlin). | Ya. |
| `LOGIN_REQUIRED` | Halaman berpindah ke login. | Tidak, hentikan seluruh run. |
| `CAPTCHA_DETECTED` | Indikator verifikasi muncul. | Tidak, hentikan seluruh run. |
| `SCRIPT_ERROR` | Eksepsi JS tak terduga. | Ya. |

---

## 3. Konfigurasi Selektor (`assets/automation/tiktok_selectors.json`)

Selektor disimpan terpisah dari logika agar bisa diganti tanpa mengubah alur (fondasi fitur F-08). Setiap kunci berisi daftar dicoba berurutan; yang pertama memberi hasil dipakai dan dicatat di log.

```json
{
  "version": 1,
  "chatItems": [
    "[data-e2e*='dm-new-conversation-item']",
    "[data-e2e*='conversation-item']",
    "[data-e2e*='chat-list-item']",
    "a[href*='/messages/']",
    "[class*='ConversationItem']"
  ],
  "chatHeader": [
    "[data-e2e='chat-header']",
    "[class*='DivChatHeader']",
    "[class*='ChatHeader']"
  ],
  "messageInput": [
    "[class*='DraftEditor-editorContainer'] [contenteditable='true']",
    "[class*='DraftEditor-root'] [contenteditable='true']",
    "div[contenteditable='true'][role='textbox']",
    "div[contenteditable='true']"
  ],
  "sendButton": [
    "[data-e2e*='send']",
    "button[type='submit']"
  ],
  "messageBubbles": [
    "[data-e2e*='chat-item']",
    "[class*='DivChatItemWrapper']",
    "[class*='MessageItem']"
  ],
  "sendFailedIndicator": [
    "[data-e2e*='fail']",
    "[class*='Fail']",
    "[class*='Resend']"
  ],
  "captchaIndicators": [
    "#captcha_container",
    "[id*='captcha']",
    "[class*='captcha']",
    "[class*='Captcha']",
    "iframe[src*='captcha']",
    "[class*='secsdk-captcha']"
  ]
}
```

Selektor kelas bergaya `[class*='...']` rapuh karena TikTok memakai nama kelas hasil kompilasi CSS-in-JS. Prioritaskan `data-e2e`, `role`, dan atribut `href`.

---

## 4. Alur Per Target

```mermaid
flowchart TD
    S["__streakPulseRun(config)"] --> G{"Halaman sehat?"}
    G -->|"URL /login"| LR["onPageState LOGIN_REQUIRED"]
    G -->|"captcha terdeteksi"| CD["onPageState CAPTCHA_DETECTED"]
    G -->|"OK"| P{"Chat target sudah terbuka?"}
    P -->|"Ya"| T["Ketik pesan"]
    P -->|"Tidak"| W["Tunggu chatItems (cek 4 dtk lalu 10 dtk)"]
    W -->|"kosong"| E1["FAILED CHAT_LIST_EMPTY"]
    W -->|"ada"| SC["Pindai item terlihat"]
    SC -->|"cocok pra-klik"| O["Klik item, tunggu header"]
    SC -->|"perlu klik untuk cek"| O
    O -->|"header cocok"| T
    O -->|"tidak cocok"| SC
    SC -->|"habis"| SR["Scroll 1x tinggi kontainer"]
    SR -->|"scrollTop bertambah"| SC
    SR -->|"mentok / 50x"| E2["FAILED USER_NOT_FOUND"]
    T -->|"gagal"| E3["FAILED TYPE_FAILED / INPUT_NOT_FOUND"]
    T -->|"teks masuk"| K["Picu kirim"]
    K --> V{"Verifikasi"}
    V -->|"lolos"| OK["SUCCESS"]
    V -->|"gagal"| E4["FAILED SEND_UNVERIFIED"]
```

### 4.1 Pemeriksaan Kesehatan Halaman
Jalankan sebelum setiap target dan juga setelah setiap klik chat:
- `location.pathname` mengandung `/login` → `LOGIN_REQUIRED`.
- Salah satu `captchaIndicators` ada **dan terlihat** (`offsetWidth > 0 && offsetHeight > 0`) → `CAPTCHA_DETECTED`.
- Teks body pendek (< 200 karakter) yang mengandung kata kunci `verify`, `verifikasi`, `captcha`, `puzzle`, `slide` → `CAPTCHA_DETECTED`.

### 4.2 Menemukan Target DM
1. **Pra-klik:** dalam setiap item, cari `a[href*='/@']`, ambil handle via regex `/\/@([^\/?#]+)/`. Jika sama (case-insensitive) dengan `config.username`, klik item itu.
2. **Pasca-klik:** jika item tidak punya link profil, klik lalu tunggu 1.200 sampai 1.800 ms (acak), baca handle dari `chatHeader a[href*='/@']`. Abaikan link di dalam `nav` dan di dalam daftar chat (itu profil akun sendiri atau item lain).
3. Catat setiap handle yang sudah diperiksa di `Set` agar item hasil daur ulang list virtual tidak dicek dua kali.

### 4.3 Menemukan Target Grup
1. Lewati item yang memiliki link profil `/@` (itu DM).
2. Klik item, ambil `textContent` header. Header grup tidak memiliki link profil; penanda tambahan: teks `member`/`anggota`, atau lebih dari satu avatar.
3. Cocokkan dengan `normalize(header).includes(normalize(config.groupName))`, dengan `normalize` = `trim`, `toLowerCase`, dan menyatukan spasi berulang.

### 4.4 Scroll Daftar Virtual
- Temukan kontainer gulir: naik dari induk item pertama sampai elemen dengan `scrollHeight > clientHeight + 10`.
- Gulir **satu tinggi kontainer** per langkah (bukan langsung ke bawah), tunggu 1.500 sampai 2.500 ms, lalu ambil ulang `chatItems`.
- Berhenti bila `scrollTop` tidak bertambah (ujung daftar) atau sudah 50 langkah.
- Setelah scroll, mulai pemindaian dari beberapa item sebelum batas lama untuk menutup celah daur ulang DOM.

---

## 5. Mengetik ke Editor Draft.js

Editor pesan TikTok Web adalah komponen **Draft.js** yang dikendalikan state React. Mengisi `innerText` langsung tidak mengubah state, sehingga tombol kirim tetap mati dan teks hilang saat render ulang.

Urutan strategi, berhenti di yang pertama berhasil:

1. **Paste sintetis ke instance Draft.js.** Cari kunci `__reactFiber$...` atau `__reactInternalInstance$...` pada elemen editor, telusuri `fiber.return` sampai `stateNode.editor` ada, panggil `focus()`, lalu `_onPaste(new ClipboardEvent('paste', { clipboardData: dt, bubbles: true, cancelable: true }))` dengan `dt.setData('text/plain', message)`.
2. **`document.execCommand('insertText', false, message)`** setelah fokus dan menaruh range di akhir editor.
3. **`InputEvent('beforeinput', { inputType: 'insertText', data: message })`** yang dikirim ke editor.

Setelah tiap strategi, tunggu 300 ms dan cek `editor.textContent.trim()` memuat `message`. Jika ketiganya gagal → `TYPE_FAILED`.

> [!NOTE]
> Jalur 1 bergantung pada properti internal React yang bukan API publik. Ini paling sering rusak saat TikTok memperbarui versi React; karena itu jalur 2 dan 3 wajib tetap ada.

---

## 6. Mengirim dan Memverifikasi

### 6.1 Memicu Kirim
1. Klik tombol dari `sendButton` jika ada dan tidak `disabled` (`dispatchEvent(new MouseEvent('click', { bubbles: true }))`).
2. Jika tidak ada, kirim `keydown` + `keyup` `Enter` (`keyCode 13`) ke editor.

### 6.2 Verifikasi (wajib sebelum `SUCCESS`)
Sebelum memicu kirim, rekam `beforeCount` = jumlah `messageBubbles` di panel chat. Lalu cek tiap 400 ms sampai 6 detik:

- **Syarat A:** editor kosong (`textContent.trim() === ''`).
- **Syarat B:** jumlah bubble > `beforeCount`, **atau** bubble terakhir memuat teks `message`.
- **Syarat C:** tidak ada `sendFailedIndicator` yang terlihat di bubble terakhir.

`SUCCESS` hanya bila A dan C terpenuhi plus B. Jika A terpenuhi tapi B tidak bisa dipastikan karena selektor bubble tidak ditemukan sama sekali, laporkan `SUCCESS` dengan `detail` berisi `"verifikasi lemah: editor kosong, bubble tak terbaca"` agar terlihat di Riwayat. Selain itu → `SEND_UNVERIFIED`.

---

## 7. Waktu Tunggu dan Jeda

| Titik | Nilai |
| :--- | :--- |
| Stabilisasi setelah `onPageFinished` | 3 detik sebelum injeksi pertama |
| Cek pertama `chatItems` | 4 detik |
| Cek terakhir `chatItems` | 10 detik |
| Tunggu header setelah klik item | 1.200 sampai 1.800 ms (acak) |
| Tunggu setelah scroll | 1.500 sampai 2.500 ms (acak) |
| Polling verifikasi kirim | tiap 400 ms, maks 6 detik |
| Watchdog per target (Kotlin) | 60 detik |
| Jeda antar target (Kotlin) | `minDelaySeconds..maxDelaySeconds`, bawaan 4 sampai 9 detik |
| Retry dalam sesi untuk target sama | maks 3 percobaan, jeda 3 detik |

Semua jeda di sisi JS memakai nilai acak di dalam rentang agar ritme tidak identik setiap hari.

---

## 8. Login WebView: Penanganan Skema Native

Di `LoginWebViewScreen`, `shouldOverrideUrlLoading` harus:
1. Mengizinkan `https://` ke host `tiktok.com`, `*.tiktok.com`, dan host login pihak ketiga yang dipakai TikTok (Google, Apple, Facebook, X/Twitter) agar opsi login sosial tetap jalan.
2. Memblokir skema non-HTTP (`snssdk1180://`, `snssdk1233://`, `aweme://`, `tiktok://`, `intent://`, `market://`). Jika URL memuat `params_url=`, decode nilainya; bila hasilnya `https://` ke host yang diizinkan, muat di `WebView` yang sama.
3. Tidak pernah memanggil `startActivity` untuk URL dari halaman.

Deteksi login berhasil: setelah `onPageFinished`, cek `CookieManager.getCookie("https://www.tiktok.com")` memuat `sessionid=` atau `sessionid_ss=` atau `sid_tt=`. Jika ya: `flush()`, simpan `session_valid = true`, `session_issue_state = NONE`, `last_login_epoch_ms`, lalu tutup layar.

---

## 9. Prosedur Saat TikTok Mengubah Tampilan

1. Buka Riwayat, lihat `errorCode` dominan (biasanya `CHAT_LIST_EMPTY`, `INPUT_NOT_FOUND`, atau `TYPE_FAILED`).
2. Aktifkan remote debugging `WebView` pada build debug (`WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)`), buka `chrome://inspect` di PC, jalankan `Jalankan Sekarang`.
3. Cari atribut `data-e2e` baru pada elemen yang gagal, tambahkan **di depan** daftar terkait di `tiktok_selectors.json`, naikkan `version`.
4. Ulangi uji satu target, lalu seluruh daftar. Catat perubahan di `CHANGELOG.md`.
