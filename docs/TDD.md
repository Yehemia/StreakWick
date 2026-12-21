# Technical Design Document (TDD): StreakPulse

- **Platform & Bahasa:** Android Native, **100% Kotlin (`2.0+`)**
- **UI Toolkit:** **Jetpack Compose** (pondasi layout & aksesibilitas Compose Material 3 dengan sistem token kustom `StreakPulseTheme` sesuai `DESIGN.md`)
- **Konfigurasi SDK:** `minSdk = 24` (Android 7.0), `compileSdk = 35`, `targetSdk = 35` (target uji perangkat utama: **Android 13 / API 33**, kompatibel penuh dengan batasan FGS Android 14-16)
- **Toolchain Build:** OpenJDK 21, Android Gradle Plugin (AGP 8.7+), Gradle Kotlin DSL (`build.gradle.kts`), R8 aktif untuk `release`

---

## 1. Tinjauan Arsitektur Sistem

StreakPulse berjalan **100% lokal di perangkat** tanpa komponen backend. Aplikasi memisahkan secara tegas antara **Lapisan UI (Compose + ViewModel)**, **Lapisan Data Lokal (Room + Preferences DataStore)**, **Lapisan Penjadwal (`AlarmScheduler` + `WorkManager` Fallback)**, dan **Mesin Otomasi Latar (`StreakForegroundService` + Off-Screen `WebView`)**.

```mermaid
flowchart TD
    UI["UI Layer (Jetpack Compose 4 Tab + LoginWebView)"]
    VM["ViewModels + RunStateHolder (StateFlow)"]
    DS["Preferences DataStore (Jadwal, Sesi, Pengaturan)"]
    DB["Room Database (Targets, MessagePool, RunLogs)"]
    AS["AlarmScheduler (AlarmClock / ExactIdle / WorkManager Fallback)"]
    BR["BootReceiver & PermissionReceiver"]
    AR["AlarmReceiver (BroadcastReceiver)"]
    FGS["StreakForegroundService (type=dataSync + PartialWakeLock)"]
    WV["Off-Screen WebView (Main Looper, 1920x1080 Scaled, Desktop UA)"]
    TT["https://www.tiktok.com/messages"]

    UI --> VM
    VM --> DS
    VM --> DB
    VM --> AS
    VM -->|"Jalankan Sekarang / Hentikan"| FGS
    BR -->|"Hanya daftar ulang jadwal"| AS
    AS -->|"RTC_WAKEUP PendingIntent"| AR
    AR -->|"startForegroundService()"| FGS
    FGS --> DS
    FGS --> DB
    FGS -->|"Update status live"| VM
    FGS -->|"Buat di Main Thread"| WV
    WV <-->|"CookieManager + Injeksi JS"| TT
    FGS -->|"Jadwalkan run/retry berikutnya"| AS
```

### Keputusan Teknis Kunci
1. **Tanpa Framework Cross-Platform:** Memakai Kotlin Native menjaga ukuran APK rilis di kisaran **5 sampai 8 MB** dan menekan pemakaian RAM `StreakForegroundService` sehingga jauh lebih aman dari *Low Memory Killer* Android saat layar mati.
2. **Dependency Injection Ringan (`AppContainer`):** Menggunakan kontainer singleton berbasis `Application` (`StreakPulseApp.container`) dibandingkan kode refleksi berat. Pendekatan ini memudahkan `BroadcastReceiver` dan `Service` mengakses repository secara instan pada *cold start* di bawah batas waktu ANR Android.
3. **Pemisahan Room vs DataStore:**
   - **Preferences DataStore** menyimpan seluruh state skalar dan jadwal menggunakan tipe eksplisit (`longPreferencesKey`, `intPreferencesKey`, `booleanPreferencesKey`) untuk mengeliminasi bug `ClassCastException` yang sering terjadi pada `SharedPreferences`.
   - **Room SQLite** menyimpan entitas berelasi (daftar teman/grup, *pool* variasi pesan, dan histori log eksekusi per kontak).

---

## 2. Struktur Paket Proyek

```text
app/src/main/
├── AndroidManifest.xml
├── assets/
│   ├── automation/
│   │   ├── tiktok_selectors.json      # Konfigurasi selektor DOM default (dapat di-override lokal)
│   │   └── tiktok_automation.js       # Mesin injeksi DOM, scroll, Draft.js paste, & verifikasi
│   └── seed/
│       └── default_messages_id.json   # 50 variasi pesan singkat bawaan Bahasa Indonesia
└── java/id/streakpulse/app/
    ├── StreakPulseApp.kt              # Application class & AppContainer initialization
    ├── di/
    │   └── AppContainer.kt
    ├── data/
    │   ├── db/
    │   │   ├── StreakPulseDatabase.kt
    │   │   ├── dao/
    │   │   │   ├── TargetDao.kt
    │   │   │   ├── MessageTemplateDao.kt
    │   │   │   └── RunLogDao.kt
    │   │   └── entity/
    │   │       ├── TargetEntity.kt
    │   │       ├── MessageTemplateEntity.kt
    │   │       ├── RunLogEntity.kt
    │   │       └── RunLogItemEntity.kt
    │   ├── preferences/
    │   │   └── AppPreferencesDataSource.kt
    │   ├── backup/
    │   │   └── BackupJsonManager.kt
    │   └── repository/
    │       ├── TargetRepository.kt
    │       ├── MessagePoolRepository.kt
    │       ├── RunLogRepository.kt
    │       └── SessionRepository.kt
    ├── scheduler/
    │   ├── AlarmScheduler.kt
    │   ├── ScheduleCalculator.kt      # Pure Kotlin class (100% unit-testable)
    │   └── FallbackStreakWorker.kt    # WorkManager fallback bila izin exact alarm dicabut
    ├── receiver/
    │   ├── AlarmReceiver.kt
    │   ├── BootReceiver.kt
    │   └── ExactAlarmPermissionReceiver.kt
    ├── engine/
    │   ├── StreakForegroundService.kt
    │   ├── OffScreenWebViewRunner.kt
    │   ├── StreakJsBridge.kt
    │   ├── RunStateHolder.kt          # In-memory StateFlow mutex + live progress untuk UI
    │   ├── NetworkChecker.kt
    │   └── NotificationHelper.kt
    └── ui/
        ├── MainActivity.kt
        ├── navigation/
        │   └── StreakNavHost.kt
        ├── theme/
        │   ├── ColorTokens.kt
        │   ├── Typography.kt
        │   ├── TactileModifiers.kt    # Modifier custom Tactile Neumorphism hemat GPU
        │   └── StreakPulseTheme.kt
        └── screens/
            ├── home/                  # Tab 1: Beranda
            ├── targets/               # Tab 2: Teman & Grup
            ├── history/               # Tab 3: Riwayat
            ├── settings/              # Tab 4: Pengaturan & Panel Izin
            ├── login/                 # Modal penuh: LoginWebViewScreen
            └── messages/              # Sub-layar: MessagePoolScreen
```

---

## 3. Siklus Hidup Penjadwalan & Layanan Latar

### 3.1 Strategi `AlarmScheduler` & Kepatuhan Android 12-16

Sejak Android 12 (API 31), sistem melempar `ForegroundServiceStartNotAllowedException` jika aplikasi mencoba memanggil `startForegroundService()` dari latar belakang tanpa pengecualian resmi. **Hanya *Exact Alarm* (`setAlarmClock` / `setExactAndAllowWhileIdle`) yang memberikan jendela pengecualian peluncuran FGS dari latar belakang.**

Oleh karena itu, `AlarmScheduler.scheduleAt(triggerEpochMs)` wajib mengikuti pohon keputusan berikut:

1. **Periksa Kelayakan Exact Alarm:**
   - Pada `Build.VERSION.SDK_INT < 31`: selalu diizinkan (`true`).
   - Pada `Build.VERSION.SDK_INT >= 31`: panggil `alarmManager.canScheduleExactAlarms()`. *(Catatan perangkat target pengguna: pada **Android 13 / API 33**, izin `SCHEDULE_EXACT_ALARM` diberikan otomatis saat instalasi, sedangkan pada Android 14+ harus diaktifkan pengguna satu kali lewat layar pengaturan.)*
2. **Jalur Utama (Jika `canScheduleExactAlarms == true`):**
   - Bila pengguna memilih `ALARM_CLOCK` (bawaan): panggil `alarmManager.setAlarmClock(AlarmClockInfo(triggerEpochMs, showMainPendingIntent), alarmReceiverPendingIntent)`. Dibungkus `try/catch (SecurityException)` karena sebagian ROM kustom bisa menolak `setAlarmClock`.
   - Bila pengguna memilih `EXACT_IDLE` (atau `setAlarmClock` melempar eksepsi): panggil `alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerEpochMs, alarmReceiverPendingIntent)`.
3. **Jalur Fallback Aman (Jika `canScheduleExactAlarms == false`):**
   - **DILARANG** memakai `setAndAllowWhileIdle()` yang memicu `startForegroundService()` karena pasti menyebabkan crash di latar belakang pada Android 12-16.
   - Sebagai gantinya, jadwalkan `OneTimeWorkRequestBuilder<FallbackStreakWorker>()` melalui `WorkManager` dengan `setInitialDelay(delayMs, TimeUnit.MILLISECONDS)` dan constraint `NetworkType.CONNECTED`, serta tampilkan banner peringatan di Beranda agar pengguna menyalakan kembali izin *Alarm & Pengingat*.
   - `FallbackStreakWorker` **tidak** menyalakan `StreakForegroundService` dan tidak memanggil `setForeground()` (keduanya bisa ditolak sistem dari latar belakang). Worker hanya memposting notifikasi saluran `perlu_tindakan`: *"Waktunya kirim streak. Ketuk untuk mengirim sekarang."* Ketukan membuka `MainActivity` dengan aksi `RUN_NOW`, dan servis dinyalakan dari aktivitas yang sedang di depan (diizinkan). Run dari jalur ini dicatat dengan `triggerSource = FALLBACK_WORKER`.

### 3.2 `BootReceiver` & Pemulihan Jadwal
`BootReceiver` mendengarkan:
- `android.intent.action.BOOT_COMPLETED`
- `android.intent.action.QUICKBOOT_POWERON`
- `android.intent.action.MY_PACKAGE_REPLACED`
- `android.intent.action.TIME_SET` dan `android.intent.action.TIMEZONE_CHANGED`

**Aturan Keras (Kompatibilitas Android 15+):** `BootReceiver` **tidak boleh** menyalakan `StreakForegroundService`. Tugasnya murni memanggil `goAsync()`, membaca `isScheduleActive` dan `nextRunEpochMs` dari DataStore, lalu:
- Jika `nextRunEpochMs` masih di masa depan: daftarkan ulang alarm pada `nextRunEpochMs` tersebut.
- Jika `nextRunEpochMs` sudah terlewat saat HP mati: jadwalkan alarm *exact* dalam `60_000L` (1 menit setelah *boot* selesai) agar jaringan seluler/Wi-Fi sempat tersambung lebih dulu sebelum `AlarmReceiver` mengeksekusi servis.

### 3.3 `StreakForegroundService` & Siklus Hidup `Off-Screen WebView`

```mermaid
sequenceDiagram
    participant AR as AlarmReceiver / UI
    participant FGS as StreakForegroundService
    participant WL as PartialWakeLock
    participant WV as OffScreenWebView (Main)
    participant DB as Room + DataStore
    participant AS as AlarmScheduler

    AR->>FGS: startForegroundService(intent)
    FGS->>FGS: startForeground(NOTIF_ID, progressNotif, TYPE_DATA_SYNC)
    FGS->>FGS: Cek Atomic Mutex (RunStateHolder.tryAcquire())
    FGS->>WL: acquire(20 menit timeout)
    FGS->>DB: Ambil target aktif yg belum terkirim hari ini
    alt Daftar target kosong (semua sudah terkirim hari ini)
        FGS->>AS: Jadwalkan slot reguler berikutnya
        FGS->>FGS: Release mutex, WakeLock, stopForeground, stopSelf()
    else Tidak ada koneksi internet
        FGS->>DB: Simpan RunLog(status = OFFLINE)
        FGS->>AS: Jadwalkan retry +1 jam (maks 3x/hari)
        FGS->>FGS: Kirim notif Offline, release & stopSelf()
    else Siap kirim
        FGS->>WV: Init WebView di Main Looper + layout(1920*d, 1080*d) + resumeTimers()
        WV->>WV: loadUrl("https://www.tiktok.com/messages?lang=en")
        loop Untuk setiap target dalam antrean
            FGS->>WV: evaluateJavascript(script untuk target)
            WV-->>FGS: StreakBridge.onTargetResult(status, detail)
            FGS->>DB: Simpan RunLogItem + update consecutiveFailures / lastSentEpochDay
            FGS->>FGS: Tunggu jeda acak (4..9 detik)
        end
        FGS->>DB: Finalisasi RunLog
        FGS->>AS: Semua sukses -> jadwal normal; Ada gagal -> retry +1 jam (maks 3x)
        FGS->>WV: stopLoading(), loadUrl("about:blank"), destroy()
        FGS->>WL: release()
        FGS->>FGS: Release mutex, kirim notif ringkasan, stopForeground, stopSelf()
    end
```

#### Detail Kritis Implementasi `Off-Screen WebView`
1. **Wajib Main Thread (`Dispatchers.Main.immediate`):** Pembuatan objek `WebView(applicationContext)`, konfigurasi `settings`, pemanggilan `loadUrl`, `evaluateJavascript`, hingga `destroy()` wajib dieksekusi di UI/Main Looper. Beberapa ROM Android 13+ (khususnya MIUI/HyperOS dan ColorOS) langsung crash apabila `WebView` dibuat di background thread.
2. **Simulasi Viewport Desktop untuk Virtualized List TikTok:**
   ```kotlin
   val density = resources.displayMetrics.density.coerceAtLeast(1f)
   val widthPx = (1920 * density).toInt()
   val heightPx = (1080 * density).toInt()
   webView.measure(
       View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
       View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
   )
   webView.layout(0, 0, widthPx, heightPx)
   webView.resumeTimers()
   ```
   Tanpa `measure()` dan `layout()` eksplisit ini, `window.innerHeight` di dalam `WebView` bernilai `0`, sehingga komponen daftar percakapan virtual React TikTok tidak merender satu pun item DOM.
3. **Batas Waktu (*Watchdog Timer*):**
   - Batas tunggu muat halaman awal `/messages`: **25 detik** (termasuk 1x muat ulang otomatis pada detik ke-10 bila URL belum berada di `/messages`).
   - Batas tunggu eksekusi per target kontak: **60 detik**. Jika jembatan JS tidak memanggil callback dalam 60 detik, coroutine *watchdog* memutus tunggu, mencatat `TARGET_TIMEOUT`, dan lanjut ke target berikutnya.
   - Batas waktu keseluruhan sesi servis: **15 menit** (di bawah batas `WakeLock` 20 menit).
4. **Kepatuhan Android 15+ (`onTimeout`):**
   ```kotlin
   override fun onTimeout(startId: Int, fgsType: Int) {
       serviceScope.launch {
           abortAndCleanup(RunStatus.TIMEOUT, "Batas waktu layanan latar sistem tercapai")
       }
   }
   ```
   Memastikan aplikasi tidak pernah terkena crash `RemoteServiceException` pada perangkat Android 15 dan 16.
5. **Pembersihan Memori (`onDestroy` Safety Net):**
   Blok `onDestroy()` wajib selalu mereset `RunStateHolder.forceRelease()`, melepas `WakeLock` jika `isHeld`, serta menghancurkan `WebView` (`removeJavascriptInterface`, `loadUrl("about:blank")`, `destroy()`) agar jadwal berikutnya tidak pernah terkunci permanen jika sistem membunuh proses di tengah jalan.

---

## 4. Skema Penyimpanan Lokal

### 4.1 Tabel Room (`StreakPulseDatabase`, Version = 1)

#### Tabel `targets` (`TargetEntity`)
| Kolom | Tipe Kotlin / SQLite | Keterangan |
| :--- | :--- | :--- |
| `id` | `String` (`PRIMARY KEY`) | UUID v4 stabil (dipakai juga untuk *targeted retry* dan pencocokan log). |
| `type` | `String` (`DM` / `GROUP`) | Jenis percakapan target. |
| `username` | `String` | Handle TikTok tanpa `@` dalam huruf kecil untuk `DM`; string kosong `""` untuk `GROUP`. |
| `displayName` | `String` | Nama tampilan teman, atau teks pencocokan header untuk `GROUP`. |
| `messageMode` | `String` (`GLOBAL_RANDOM` / `CUSTOM`) | Sumber teks pesan yang dikirim. |
| `customMessage` | `String?` | Teks pesan khusus apabila `messageMode == CUSTOM`. |
| `sortOrder` | `Int` | Urutan manual dalam daftar. |
| `isEnabled` | `Boolean` | Status aktif dalam antrean jadwal harian. |
| `consecutiveFailures` | `Int` | Jumlah sesi gagal beruntun (`0` = Aman, `1..2` = Kuning, `>=3` = Merah Koral). |
| `totalSuccessCount` | `Int` | Akumulasi pengiriman berhasil. |
| `totalFailureCount` | `Int` | Akumulasi pengiriman gagal. |
| `lastSentAtEpochMs` | `Long?` | Timestamp epoch ms saat terakhir berhasil terkirim. |
| `lastSentLocalEpochDay` | `Long?` | `LocalDate.now().toEpochDay()` waktu lokal untuk cek cepat anti-kirim-ganda harian. |
| `lastErrorNote` | `String?` | Ringkasan kegagalan terakhir pada kontak ini. |
| `createdAtEpochMs` | `Long` | Waktu pembuatan data. |

*Indeks:* `Index(value = ["type", "username"])`, `Index(value = ["isEnabled", "sortOrder"])`.

#### Tabel `message_templates` (`MessageTemplateEntity`)
| Kolom | Tipe Kotlin / SQLite | Keterangan |
| :--- | :--- | :--- |
| `id` | `Long` (`PRIMARY KEY AUTOINCREMENT`) | ID internal template pesan. |
| `content` | `String` | Isi teks singkat (1..280 karakter). |
| `isEnabled` | `Boolean` | Hanya variasi aktif yang masuk *pool* acak. |
| `isBuiltIn` | `Boolean` | Penanda 50 pesan bawaan agar mudah direset tanpa menghapus pesan buatan pengguna. |

#### Tabel `run_logs` (`RunLogEntity`)
| Kolom | Tipe Kotlin / SQLite | Keterangan |
| :--- | :--- | :--- |
| `id` | `Long` (`PRIMARY KEY AUTOINCREMENT`) | ID sesi eksekusi. |
| `triggerSource` | `String` | `SCHEDULED`, `MANUAL`, `RETRY_AUTO`, `RETRY_FAILED_ONLY`, `FALLBACK_WORKER`. |
| `startedAtEpochMs` | `Long` | Waktu mulai eksekusi. |
| `finishedAtEpochMs` | `Long?` | Waktu selesai eksekusi. |
| `status` | `String` | `RUNNING`, `SUCCESS`, `PARTIAL`, `FAILED`, `OFFLINE`, `AUTH_REQUIRED`, `CAPTCHA_DETECTED`, `CANCELLED`, `TIMEOUT`. |
| `totalEligible` | `Int` | Jumlah target yang masuk antrean pada run ini. |
| `sentCount` | `Int` | Jumlah target yang terverifikasi terkirim. |
| `failedCount` | `Int` | Jumlah target gagal. |
| `skippedAlreadySentCount` | `Int` | Jumlah target aktif yang dilewati karena sudah dikirimi hari ini. |
| `summaryNote` | `String?` | Catatan tingkat sesi (misal alasan gagal halaman atau daftar kontak dinonaktifkan). |
| `diagnosticLogText` | `String?` | Jejak log langkah DOM ringkas (maksimal 64 KB per run, sudah disanitasi dari data sesi). |

#### Tabel `run_log_items` (`RunLogItemEntity`)
| Kolom | Tipe Kotlin / SQLite | Keterangan |
| :--- | :--- | :--- |
| `id` | `Long` (`PRIMARY KEY AUTOINCREMENT`) | ID rincian hasil per kontak. |
| `runLogId` | `Long` (`FOREIGN KEY -> run_logs.id ON DELETE CASCADE`) | Relasi ke sesi eksekusi induk. |
| `targetId` | `String` | ID target saat eksekusi. |
| `targetLabel` | `String` | Snapshot `@username` atau nama grup saat run berlangsung. |
| `targetType` | `String` | `DM` atau `GROUP`. |
| `messageSent` | `String?` | Variasi pesan yang dikirimkan. |
| `success` | `Boolean` | Hasil akhir kontak ini. |
| `attemptsUsed` | `Int` | Jumlah percobaan dalam sesi (1..3). |
| `errorCode` | `String?` | Kode terstruktur (`USER_NOT_FOUND`, `INPUT_NOT_FOUND`, `SEND_UNVERIFIED`, `TARGET_TIMEOUT`, dll.). |
| `errorMessage` | `String?` | Penjelasan kegagalan yang ramah dibaca di UI. |
| `timestampEpochMs` | `Long` | Waktu selesai pemrosesan kontak. |

*Kebijakan Retensi:* setiap kali menyimpan `RunLogEntity` baru, jalankan query pembersihan otomatis untuk menghapus `run_logs` yang berusia lebih dari **60 hari** atau melebihi **200 entri terbaru**.

### 4.2 Kunci Preferences DataStore (`streak_pulse_prefs.preferences_pb`)

Seluruh angka waktu wajib bertipe **`Long`**:
- `is_schedule_active: Boolean` (default `false`)
- `schedule_mode: String` (`"INTERVAL"` atau `"FIXED_TIME"`, default `"INTERVAL"`)
- `interval_hours: Int` (1..23, default `23`)
- `fixed_time_hour: Int` (0..23, default `8`)
- `fixed_time_minute: Int` (0..59, default `0`)
- `alarm_clock_mode: Boolean` (default `true` untuk `setAlarmClock`)
- `next_scheduled_epoch_ms: Long` (default `0L`)
- `last_completed_run_epoch_ms: Long` (default `0L`)
- `retry_epoch_day: Long` (default `0L`)
- `retry_count_today: Int` (0..3, default `0`)
- `chat_priority_order: String` (`"MIXED"`, `"FRIENDS_FIRST"`, `"GROUPS_FIRST"`, default `"MIXED"`)
- `auto_disable_after_three_misses: Boolean` (default `true`)
- `min_delay_seconds: Int` (default `4`)
- `max_delay_seconds: Int` (default `9`)
- `session_valid: Boolean` (default `false`)
- `session_issue_state: String` (`"NONE"`, `"LOGGED_OUT"`, `"CAPTCHA_REQUIRED"`, default `"NONE"`)
- `locked_user_agent: String` (default Chrome Desktop UA konstan)
- `last_login_epoch_ms: Long` (default `0L`)

### 4.3 Format JSON Cadangan Lokal (`schema_version = 1`)

```json
{
  "schema_version": 1,
  "exported_at_iso": "2026-12-21T17:00:00+07:00",
  "app_id": "id.streakpulse.app",
  "targets": [
    {
      "type": "DM",
      "username": "budi.santoso",
      "display_name": "Budi",
      "message_mode": "GLOBAL_RANDOM",
      "custom_message": null,
      "sort_order": 0,
      "is_enabled": true
    },
    {
      "type": "GROUP",
      "username": "",
      "display_name": "Grup Tongkrongan",
      "message_mode": "CUSTOM",
      "custom_message": "absen streak grup",
      "sort_order": 1,
      "is_enabled": true
    }
  ],
  "custom_message_pool": [
    "pagi",
    "streak aman"
  ]
}
```

---

## 5. Kebutuhan Izin `AndroidManifest.xml` & Hardening Keamanan

### 5.1 Matriks Izin & Perilaku di Android 13 vs Android 14-16

| Izin Manifest | Tujuan | Perilaku di Android 13 (API 33) | Perilaku di Android 14-16 (API 34-36) |
| :--- | :--- | :--- | :--- |
| `INTERNET` & `ACCESS_NETWORK_STATE` | Cek jaringan & muat `tiktok.com` | Aktif otomatis saat instal. | Aktif otomatis saat instal. |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_DATA_SYNC` | Menjalankan `StreakForegroundService` saat layar mati | Aktif otomatis saat instal. | Wajib deklarasi tipe `dataSync`; dibatasi kuota total 6 jam/24 jam + wajib override `onTimeout()` di Android 15+. |
| `WAKE_LOCK` | Menahan CPU tetap hidup selama kirim pesan | Aktif otomatis saat instal. | Aktif otomatis saat instal. |
| `RECEIVE_BOOT_COMPLETED` | Menjadwalkan ulang alarm sesudah HP *restart* | Aktif otomatis (kecuali diblokir fitur *Autostart* ROM OEM). | Tidak boleh menyalakan FGS `dataSync` langsung dari `BOOT_COMPLETED` (hanya boleh setel alarm). |
| `POST_NOTIFICATIONS` | Menampilkan progres & notifikasi gagal/selesai | **Runtime Permission (Mati default):** wajib minta dialog izin saat onboarding. | Sama seperti Android 13. |
| `SCHEDULE_EXACT_ALARM` | Memicu alarm presisi & pengecualian FGS latar | **Aktif default saat instal** di Android 13 (namun tetap cek `canScheduleExactAlarms()`). | **Mati default** saat instal baru; pengguna diarahkan ke `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Membuka dialog pengecualian Doze baterai aplikasi | Pengguna menyetujui 1x lewat dialog sistem *Unrestricted Battery*. | Sama seperti Android 13. |
| `REQUEST_INSTALL_PACKAGES` *(Tahap 2)* | Memasang update APK dari GitHub Releases | Izin per sumber saat pengguna memasang update. | Sama seperti Android 13. |

*(Catatan: Kita sengaja **tidak** mendeklarasikan `USE_EXACT_ALARM` agar patuh terhadap kebijakan aplikasi non-kalender/jam-weker Android.)*

### 5.2 Pengamanan Aplikasi (Security Hardening)
1. **Wajib HTTPS Penuh:** `<application android:usesCleartextTraffic="false" ... />` pada `AndroidManifest.xml`.
2. **Blokir Ekstraksi Cookie via Backup:** `<application android:allowBackup="false" android:dataExtractionRules="@xml/data_extraction_rules" ... />` agar direktori internal `app_webview/` yang menyimpan cookie sesi `sessionid` tidak pernah terunggah ke backup cloud atau tertarik lewat `adb backup`.
3. **Pembatasan Ketat `WebViewSettings`:**
   - `allowFileAccess = false`
   - `allowContentAccess = false`
   - `javaScriptCanOpenWindowsAutomatically = false`
   - `setSupportMultipleWindows(false)`
   - `mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW`
4. **Validasi Asal Domain pada `@JavascriptInterface` (`StreakJsBridge`):**
   - Setiap fungsi callback yang dipanggil dari JS memverifikasi di Main Thread bahwa URL aktif `WebView` saat itu memiliki skema `https` dan host berakhiran `tiktok.com`. Navigasi di `WebViewClient.shouldOverrideUrlLoading` menolak semua host di luar domain resmi login/web TikTok.
5. **Kebersihan Repositori Git (`.gitignore` Wajib):**
   - Menolak commit untuk `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, berkas ekspor `*backup*.json`, serta berkas dump log diagnostik pribadi.

---

## 6. Strategi Pengujian & Rilis

### 6.1 Unit Test (JVM Lokal)
- `ScheduleCalculatorTest`: menguji perhitungan interval 23 jam, lintas tengah malam pada `FIXED_TIME`, deteksi peringatan `< 3 jam` sebelum pukul `00:00` (`hour >= 21`), serta perhitungan ulang alarm yang terlewat saat HP mati.
- `RetryBudgetManagerTest`: memastikan *retry* +1 jam berhenti tepat setelah 3 kali kegagalan di hari kalender yang sama dan otomatis reset ke `0` saat tanggal berganti.
- `TargetPrioritySorterTest`: memverifikasi urutan stabil untuk mode `MIXED`, `FRIENDS_FIRST`, dan `GROUPS_FIRST` serta filter `lastSentLocalEpochDay == today`.
- `BackupJsonManagerTest`: memverifikasi impor mode gabung vs timpa, normalisasi `@username`, dan penolakan JSON rusak.

### 6.2 Uji Lapangan Perangkat Fisik Android 13 (via `adb`)
1. **Uji Paksa Doze Mode:**
   ```powershell
   adb shell dumpsys battery unplug
   adb shell dumpsys deviceidle force-idle
   ```
   Memastikan alarm `setAlarmClock()` tetap membangunkan `StreakForegroundService` saat layar terkunci dalam kondisi *deep idle*.
2. **Uji Pemulihan Reboot:**
   Me-restart perangkat fisik dan memastikan `adb shell dumpsys alarm` tetap mencatat `PendingIntent` milik `id.streakpulse.app`.
3. **Uji Mode Pesawat (*Offline Retry*):**
   Menyalakan Mode Pesawat sebelum jadwal tiba, memverifikasi log `OFFLINE` tercatat dalam < 3 detik tanpa membuat `WebView`, dan memastikan alarm +1 jam terdaftar.

### 6.3 Catatan Distribusi GitHub Releases & Kebijakan Verifikasi Android (Indonesia)
- Build rilis ditandatangani dengan *release keystore* V2 + V3 Signature Scheme yang konsisten agar pengguna dapat menginstal pembaruan APK di atas versi lama tanpa kehilangan sesi login TikTok.
- Mengingat kebijakan **Android Developer Verification** yang berlaku di Indonesia sejak September 2026 (dan meluas global pada 2027) untuk perangkat Android bersertifikasi, pendaftaran nama paket `id.streakpulse.app` pada akun gratis **Limited Distribution** (mendukung distribusi APK pribadi/komunitas kecil hingga 50 perangkat terotorisasi tanpa dokumen badan usaha) disarankan apabila APK ingin dibagikan ke perangkat teman di luar ponsel pengembang sendiri.
