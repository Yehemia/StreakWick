package id.streakwick.app.ui.components

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class SystemPermissionSnapshot(
    val notificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val batteryUnrestricted: Boolean,
)

data class AutostartGuideInfo(
    val brandLabel: String,
    val steps: List<String>,
)

object SystemPermissionHelper {

    fun checkPermissions(context: Context): SystemPermissionSnapshot {
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

        return SystemPermissionSnapshot(
            notificationsGranted = notificationsGranted,
            exactAlarmGranted = exactAlarmGranted,
            batteryUnrestricted = batteryUnrestricted,
        )
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            appDetailsIntent(context)
        }
        startSafely(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            appDetailsIntent(context)
        }
        startSafely(context, intent)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val requestIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        try {
            context.startActivity(requestIntent)
        } catch (_: Exception) {
            startSafely(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    fun openAppDetailsSettings(context: Context) {
        startSafely(context, appDetailsIntent(context))
    }

    fun autostartGuideForManufacturer(manufacturer: String = Build.MANUFACTURER.orEmpty()): AutostartGuideInfo {
        val normalized = manufacturer.lowercase()
        return when {
            normalized.contains("xiaomi") || normalized.contains("redmi") || normalized.contains("poco") ->
                AutostartGuideInfo(
                    brandLabel = "Xiaomi / Redmi / POCO",
                    steps = listOf(
                        "Buka Pengaturan HP > Aplikasi > Kelola aplikasi > StreakWick.",
                        "Aktifkan Mulai otomatis (Autostart).",
                        "Masuk ke Penghemat baterai, lalu pilih Tidak ada pembatasan.",
                        "Di layar Recent Apps, tekan lama kartu StreakWick lalu ketuk ikon gembok agar tidak ikut dimatikan saat menekan Bersihkan.",
                    ),
                )

            normalized.contains("oppo") || normalized.contains("realme") || normalized.contains("oneplus") ->
                AutostartGuideInfo(
                    brandLabel = "OPPO / realme / OnePlus",
                    steps = listOf(
                        "Buka Pengaturan HP > Aplikasi > Manajemen aplikasi > StreakWick.",
                        "Masuk ke Penggunaan baterai, aktifkan Izinkan aktivitas latar belakang.",
                        "Aktifkan juga Izinkan peluncuran otomatis jika tersedia.",
                    ),
                )

            normalized.contains("vivo") || normalized.contains("iqoo") ->
                AutostartGuideInfo(
                    brandLabel = "vivo / iQOO",
                    steps = listOf(
                        "Buka Pengaturan HP > Aplikasi > StreakWick.",
                        "Pilih Baterai > Penggunaan daya latar belakang tinggi (atau Tidak dibatasi).",
                        "Buka iManager > Pengelolaan aplikasi > Autostart, lalu aktifkan StreakWick.",
                    ),
                )

            normalized.contains("samsung") ->
                AutostartGuideInfo(
                    brandLabel = "Samsung",
                    steps = listOf(
                        "Buka Pengaturan HP > Aplikasi > StreakWick > Baterai.",
                        "Pilih Tanpa batasan (Unrestricted).",
                        "Buka Perawatan perangkat > Baterai > Batas penggunaan latar, pastikan StreakWick tidak masuk daftar tidur.",
                    ),
                )

            else ->
                AutostartGuideInfo(
                    brandLabel = manufacturer.ifBlank { "Perangkat Android" },
                    steps = listOf(
                        "Buka Pengaturan HP > Aplikasi > StreakWick > Baterai.",
                        "Pilih Tidak dibatasi (Unrestricted) agar alarm tidak ditunda.",
                        "Jika merek HP punya menu Autostart / Mulai otomatis, izinkan StreakWick berjalan di latar belakang.",
                    ),
                )
        }
    }

    private fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    private fun startSafely(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(appDetailsIntent(context))
            } catch (_: Exception) {
                // No settings handler available.
            }
        }
    }
}
