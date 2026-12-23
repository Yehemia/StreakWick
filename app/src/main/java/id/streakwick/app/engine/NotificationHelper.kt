package id.streakwick.app.engine

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.streakwick.app.R
import id.streakwick.app.scheduler.StreakIntentContract

class NotificationHelper(context: Context) {

    private val appContext = context.applicationContext

    fun buildRunningNotification(
        currentIndex: Int,
        totalTargets: Int,
        currentTargetLabel: String,
    ): Notification {
        NotificationChannels.ensureCreated(appContext)

        val openAppIntent = PendingIntent.getActivity(
            appContext,
            REQUEST_OPEN_MAIN,
            StreakIntentContract.createMainActivityIntent(appContext),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopServiceIntent = Intent(appContext, StreakForegroundService::class.java).apply {
            action = StreakIntentContract.ACTION_STOP_SERVICE_RUN
        }
        val stopPendingIntent = PendingIntent.getService(
            appContext,
            REQUEST_STOP_SERVICE,
            stopServiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val contentText = if (totalTargets > 0 && currentTargetLabel.isNotBlank()) {
            appContext.getString(
                R.string.notif_running_progress,
                currentIndex,
                totalTargets,
                currentTargetLabel,
            )
        } else {
            appContext.getString(R.string.notif_running_preparing)
        }

        val builder = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_notification_streakwick)
            .setContentTitle(appContext.getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                appContext.getString(R.string.action_stop_short),
                stopPendingIntent,
            )

        if (totalTargets > 0) {
            builder.setProgress(totalTargets, currentIndex.coerceIn(0, totalTargets), false)
        } else {
            builder.setProgress(0, 0, true)
        }

        return builder.build()
    }

    fun updateRunningNotification(
        currentIndex: Int,
        totalTargets: Int,
        currentTargetLabel: String,
    ) {
        if (!NotificationChannels.canPostNotifications(appContext)) return
        val notification = buildRunningNotification(currentIndex, totalTargets, currentTargetLabel)
        safeNotify(NotificationChannels.NOTIF_ID_RUNNING, notification)
    }

    fun postResultNotification(
        runLogId: Long,
        summaryText: String,
    ) {
        NotificationChannels.ensureCreated(appContext)
        if (!NotificationChannels.canPostNotifications(appContext)) return

        val openHistoryIntent = PendingIntent.getActivity(
            appContext,
            REQUEST_OPEN_HISTORY,
            StreakIntentContract.createMainActivityIntent(
                context = appContext,
                action = StreakIntentContract.ACTION_OPEN_HISTORY,
                runLogId = runLogId,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_RESULT)
            .setSmallIcon(R.drawable.ic_notification_streakwick)
            .setContentTitle(appContext.getString(R.string.app_name))
            .setContentText(summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summaryText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openHistoryIntent)
            .build()

        safeNotify(NotificationChannels.NOTIF_ID_RESULT, notification)
    }

    fun postOfflineNotification(
        nextRetryEpochMs: Long?,
        retryAttempt: Int,
        maxRetries: Int,
    ) {
        NotificationChannels.ensureCreated(appContext)
        if (!NotificationChannels.canPostNotifications(appContext)) return

        val text = if (nextRetryEpochMs != null) {
            appContext.getString(
                R.string.notif_offline_retry_scheduled,
                NotificationSummaryFormatter.formatClock24Dot(nextRetryEpochMs),
                retryAttempt,
                maxRetries,
            )
        } else {
            appContext.getString(R.string.notif_offline_retry_exhausted)
        }

        val openMainIntent = PendingIntent.getActivity(
            appContext,
            REQUEST_OPEN_MAIN,
            StreakIntentContract.createMainActivityIntent(appContext),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_ACTION_REQUIRED)
            .setSmallIcon(R.drawable.ic_notification_streakwick)
            .setContentTitle(appContext.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openMainIntent)
            .build()

        safeNotify(NotificationChannels.NOTIF_ID_ACTION_REQUIRED, notification)
    }

    fun postBadConnectionNotification(
        runLogId: Long,
        sentCount: Int,
        totalEligible: Int,
        nextRetryEpochMs: Long?,
        retryAttempt: Int,
        maxRetries: Int,
    ) {
        NotificationChannels.ensureCreated(appContext)
        if (!NotificationChannels.canPostNotifications(appContext)) return

        val text = if (nextRetryEpochMs != null) {
            appContext.getString(
                R.string.notif_bad_connection_retry,
                sentCount,
                totalEligible,
                NotificationSummaryFormatter.formatClock24Dot(nextRetryEpochMs),
                retryAttempt,
                maxRetries,
            )
        } else {
            appContext.getString(
                R.string.notif_bad_connection_stopped,
                sentCount,
                totalEligible,
            )
        }

        val openHistoryIntent = PendingIntent.getActivity(
            appContext,
            REQUEST_OPEN_HISTORY,
            StreakIntentContract.createMainActivityIntent(
                context = appContext,
                action = StreakIntentContract.ACTION_OPEN_HISTORY,
                runLogId = runLogId,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_ACTION_REQUIRED)
            .setSmallIcon(R.drawable.ic_notification_streakwick)
            .setContentTitle(appContext.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openHistoryIntent)
            .build()

        safeNotify(NotificationChannels.NOTIF_ID_ACTION_REQUIRED, notification)
    }

    fun postAuthRequiredNotification() {
        postLoginActionNotification(appContext.getString(R.string.notif_session_expired))
    }

    fun postCaptchaRequiredNotification() {
        postLoginActionNotification(appContext.getString(R.string.notif_captcha_required))
    }

    private fun postLoginActionNotification(message: String) {
        NotificationChannels.ensureCreated(appContext)
        if (!NotificationChannels.canPostNotifications(appContext)) return

        val openLoginIntent = PendingIntent.getActivity(
            appContext,
            REQUEST_OPEN_LOGIN,
            StreakIntentContract.createMainActivityIntent(
                context = appContext,
                action = StreakIntentContract.ACTION_OPEN_LOGIN,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, NotificationChannels.CHANNEL_ACTION_REQUIRED)
            .setSmallIcon(R.drawable.ic_notification_streakwick)
            .setContentTitle(appContext.getString(R.string.app_name))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openLoginIntent)
            .build()

        safeNotify(NotificationChannels.NOTIF_ID_ACTION_REQUIRED, notification)
    }

    private fun safeNotify(id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(appContext).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission can be revoked while running on Android 13+.
        }
    }

    companion object {
        private const val REQUEST_OPEN_MAIN = 3001
        private const val REQUEST_STOP_SERVICE = 3002
        private const val REQUEST_OPEN_HISTORY = 3003
        private const val REQUEST_OPEN_LOGIN = 3004
    }
}
