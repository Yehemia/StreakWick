package id.streakwick.app.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.data.preferences.AppPreferencesDataSource
import id.streakwick.app.receiver.AlarmReceiver
import java.time.ZoneId
import java.util.concurrent.TimeUnit

sealed interface ScheduleResult {
    data class ScheduledExact(
        val triggerEpochMs: Long,
        val usedAlarmClock: Boolean,
    ) : ScheduleResult

    data class ScheduledFallbackWorker(
        val triggerEpochMs: Long,
    ) : ScheduleResult

    data object Cancelled : ScheduleResult
}

class AlarmScheduler(
    context: Context,
    private val preferencesDataSource: AppPreferencesDataSource,
) {
    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager? =
        appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return alarmManager?.canScheduleExactAlarms() == true
    }

    suspend fun scheduleNextRegular(
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ScheduleResult {
        val prefs = preferencesDataSource.getSnapshot()
        if (!prefs.isScheduleActive) {
            cancelAll()
            return ScheduleResult.Cancelled
        }
        val nextEpochMs = ScheduleCalculator.calculateNextRegularRun(
            prefs = prefs,
            nowEpochMs = nowEpochMs,
            zoneId = zoneId,
        )
        return scheduleAt(
            triggerEpochMs = nextEpochMs,
            triggerSource = TriggerSource.SCHEDULED,
            alarmClockMode = prefs.alarmClockMode,
            nowEpochMs = nowEpochMs,
        )
    }

    suspend fun scheduleOfflineRetry(
        triggerEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ScheduleResult {
        val prefs = preferencesDataSource.getSnapshot()
        if (!prefs.isScheduleActive) {
            cancelAll()
            return ScheduleResult.Cancelled
        }
        return scheduleAt(
            triggerEpochMs = triggerEpochMs,
            triggerSource = TriggerSource.RETRY_AUTO,
            alarmClockMode = prefs.alarmClockMode,
            nowEpochMs = nowEpochMs,
        )
    }

    /**
     * Re-registers the stored schedule after reboot, package update, or clock/timezone change.
     * Never starts ForegroundService directly (TDD 3.2).
     */
    suspend fun rescheduleAfterSystemEvent(
        recalculateFromRules: Boolean,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ScheduleResult {
        val prefs = preferencesDataSource.getSnapshot()
        if (!prefs.isScheduleActive) {
            cancelAll()
            return ScheduleResult.Cancelled
        }

        val triggerEpochMs = if (recalculateFromRules || prefs.nextScheduledEpochMs <= 0L) {
            ScheduleCalculator.calculateNextRegularRun(
                prefs = prefs,
                nowEpochMs = nowEpochMs,
                zoneId = zoneId,
            )
        } else {
            ScheduleCalculator.calculateBootRecoveryRun(
                savedNextEpochMs = prefs.nextScheduledEpochMs,
                nowEpochMs = nowEpochMs,
            )
        }

        return scheduleAt(
            triggerEpochMs = triggerEpochMs,
            triggerSource = TriggerSource.SCHEDULED,
            alarmClockMode = prefs.alarmClockMode,
            nowEpochMs = nowEpochMs,
        )
    }

    suspend fun resyncActiveSchedule(
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ScheduleResult {
        val prefs = preferencesDataSource.getSnapshot()
        if (!prefs.isScheduleActive) {
            cancelAll()
            return ScheduleResult.Cancelled
        }
        val targetEpochMs = if (prefs.nextScheduledEpochMs > nowEpochMs + 1_000L) {
            prefs.nextScheduledEpochMs
        } else {
            ScheduleCalculator.calculateNextRegularRun(prefs, nowEpochMs, zoneId)
        }
        return scheduleAt(
            triggerEpochMs = targetEpochMs,
            triggerSource = TriggerSource.SCHEDULED,
            alarmClockMode = prefs.alarmClockMode,
            nowEpochMs = nowEpochMs,
        )
    }

    suspend fun scheduleAt(
        triggerEpochMs: Long,
        triggerSource: TriggerSource,
        alarmClockMode: Boolean,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ScheduleResult {
        val safeTriggerMs = triggerEpochMs.coerceAtLeast(nowEpochMs + 1_000L)
        val manager = alarmManager

        if (manager != null && canScheduleExactAlarms()) {
            cancelFallbackWorker()
            val alarmPendingIntent = buildAlarmPendingIntent(triggerSource)
            val scheduledExact = tryScheduleExact(
                manager = manager,
                triggerEpochMs = safeTriggerMs,
                alarmClockMode = alarmClockMode,
                alarmPendingIntent = alarmPendingIntent,
            )
            if (scheduledExact != null) {
                preferencesDataSource.setNextScheduledEpochMs(safeTriggerMs)
                return scheduledExact
            }
        }

        // Exact alarm unavailable or denied by OEM: use WorkManager fallback only (TDD 3.1).
        // Never use setAndAllowWhileIdle() to launch a ForegroundService from background.
        cancelExactAlarmOnly()
        enqueueFallbackWorker(safeTriggerMs, nowEpochMs)
        preferencesDataSource.setNextScheduledEpochMs(safeTriggerMs)
        return ScheduleResult.ScheduledFallbackWorker(safeTriggerMs)
    }

    suspend fun cancelAll() {
        cancelExactAlarmOnly()
        cancelFallbackWorker()
        preferencesDataSource.setNextScheduledEpochMs(0L)
    }

    private fun tryScheduleExact(
        manager: AlarmManager,
        triggerEpochMs: Long,
        alarmClockMode: Boolean,
        alarmPendingIntent: PendingIntent,
    ): ScheduleResult.ScheduledExact? {
        if (alarmClockMode) {
            try {
                val showIntent = PendingIntent.getActivity(
                    appContext,
                    REQUEST_CODE_SHOW_MAIN,
                    StreakIntentContract.createMainActivityIntent(appContext),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                manager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerEpochMs, showIntent),
                    alarmPendingIntent,
                )
                return ScheduleResult.ScheduledExact(
                    triggerEpochMs = triggerEpochMs,
                    usedAlarmClock = true,
                )
            } catch (_: SecurityException) {
                // Some custom OEM ROMs reject setAlarmClock; fall through to setExactAndAllowWhileIdle.
            }
        }

        return try {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerEpochMs,
                alarmPendingIntent,
            )
            ScheduleResult.ScheduledExact(
                triggerEpochMs = triggerEpochMs,
                usedAlarmClock = false,
            )
        } catch (_: SecurityException) {
            null
        }
    }

    private fun enqueueFallbackWorker(triggerEpochMs: Long, nowEpochMs: Long) {
        val delayMs = (triggerEpochMs - nowEpochMs).coerceAtLeast(0L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<FallbackStreakWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(
            FALLBACK_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun cancelExactAlarmOnly() {
        val manager = alarmManager ?: return
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = StreakIntentContract.ACTION_ALARM_TRIGGER
        }
        val existing = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            manager.cancel(existing)
            existing.cancel()
        }
    }

    private fun cancelFallbackWorker() {
        WorkManager.getInstance(appContext).cancelUniqueWork(FALLBACK_WORK_NAME)
    }

    private fun buildAlarmPendingIntent(triggerSource: TriggerSource): PendingIntent {
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = StreakIntentContract.ACTION_ALARM_TRIGGER
            putExtra(StreakIntentContract.EXTRA_TRIGGER_SOURCE, triggerSource.name)
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val REQUEST_CODE_ALARM = 2001
        private const val REQUEST_CODE_SHOW_MAIN = 2002
        const val FALLBACK_WORK_NAME = "streakwick_fallback_prompt_work"
    }
}
