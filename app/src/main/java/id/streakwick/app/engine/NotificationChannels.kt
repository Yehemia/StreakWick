package id.streakwick.app.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.streakwick.app.R
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.scheduler.StreakIntentContract

/**
 * Defines and creates the 3 notification channels specified in DESIGN.md section 8.
 */
object NotificationChannels {
    const val CHANNEL_RUNNING = "pengiriman_berjalan"
    const val CHANNEL_RESULT = "hasil_pengiriman"
    const val CHANNEL_ACTION_REQUIRED = "perlu_tindakan"

    const val NOTIF_ID_RUNNING = 1001
    const val NOTIF_ID_RESULT = 1002
    const val NOTIF_ID_ACTION_REQUIRED = 1003

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val runningChannel = NotificationChannel(
            CHANNEL_RUNNING,
            context.getString(R.string.notif_channel_running_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notif_channel_running_desc)
            setShowBadge(false)
        }

        val resultChannel = NotificationChannel(
            CHANNEL_RESULT,
            context.getString(R.string.notif_channel_result_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_result_desc)
        }

        val actionChannel = NotificationChannel(
            CHANNEL_ACTION_REQUIRED,
            context.getString(R.string.notif_channel_action_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_action_desc)
        }

        manager.createNotificationChannels(listOf(runningChannel, resultChannel, actionChannel))
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun postFallbackRunPrompt(context: Context) {
        ensureCreated(context)
        if (!canPostNotifications(context)) return

        val openIntent = StreakIntentContract.createMainActivityIntent(
            context = context,
            action = StreakIntentContract.ACTION_OPEN_RUN_NOW,
            triggerSource = TriggerSource.FALLBACK_WORKER,
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_ACTION_REQUIRED,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ACTION_REQUIRED)
            .setSmallIcon(R.drawable.ic_notification_streakwick)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.notif_fallback_run_prompt))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_ACTION_REQUIRED, notification)
        } catch (_: SecurityException) {
            // Permission may be revoked concurrently on Android 13+.
        }
    }
}
