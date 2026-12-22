package id.streakwick.app.scheduler

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import id.streakwick.app.StreakWickApp
import id.streakwick.app.engine.NotificationChannels

/**
 * Safe WorkManager fallback used only when exact alarm permission is revoked (TDD 3.1).
 *
 * Hard rule: never calls startForegroundService() or setForeground() from background.
 * Instead posts a high-priority prompt notification that launches MainActivity so the
 * foreground service can start legally from the foreground.
 */
class FallbackStreakWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? StreakWickApp ?: return Result.success()
        val prefs = app.container.preferencesDataSource.getSnapshot()
        if (!prefs.isScheduleActive) {
            return Result.success()
        }

        NotificationChannels.postFallbackRunPrompt(applicationContext)
        return Result.success()
    }
}
