package id.streakwick.app.scheduler

import id.streakwick.app.data.domain.ScheduleMode
import id.streakwick.app.data.preferences.AppPreferences
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

object ScheduleCalculator {

    const val ONE_HOUR_MS = 3_600_000L
    const val BOOT_RECOVERY_DELAY_MS = 60_000L
    const val NEAR_MIDNIGHT_WARNING_HOUR = 21
    private const val MIN_FUTURE_LEAD_MS = 1_000L

    /**
     * Computes the next regular run epoch timestamp (ms) according to PRD F-04.
     *
     * - INTERVAL: [intervalHours] after [lastCompletedRunEpochMs] when that slot is still in the
     *   future; otherwise [intervalHours] after [nowEpochMs].
     * - FIXED_TIME: today at [fixedTimeHour]:[fixedTimeMinute] in [zoneId] if still ahead of
     *   [nowEpochMs] by at least 1 second; otherwise tomorrow at the same local clock time.
     */
    fun calculateNextRegularRun(
        prefs: AppPreferences,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        return when (prefs.scheduleMode) {
            ScheduleMode.INTERVAL -> {
                val intervalMs = prefs.intervalHours.coerceIn(1, 23) * ONE_HOUR_MS
                val candidateFromLast = if (prefs.lastCompletedRunEpochMs > 0L) {
                    prefs.lastCompletedRunEpochMs + intervalMs
                } else {
                    0L
                }
                if (candidateFromLast > nowEpochMs + MIN_FUTURE_LEAD_MS) {
                    candidateFromLast
                } else {
                    nowEpochMs + intervalMs
                }
            }

            ScheduleMode.FIXED_TIME -> {
                val hour = prefs.fixedTimeHour.coerceIn(0, 23)
                val minute = prefs.fixedTimeMinute.coerceIn(0, 59)
                val nowZoned = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowEpochMs), zoneId)
                val todayTarget = nowZoned.toLocalDate()
                    .atTime(hour, minute)
                    .atZone(zoneId)
                val todayTargetMs = todayTarget.toInstant().toEpochMilli()
                if (todayTargetMs > nowEpochMs + MIN_FUTURE_LEAD_MS) {
                    todayTargetMs
                } else {
                    nowZoned.toLocalDate()
                        .plusDays(1)
                        .atTime(hour, minute)
                        .atZone(zoneId)
                        .toInstant()
                        .toEpochMilli()
                }
            }
        }
    }

    /**
     * PRD F-04: Warn when fixed daily time is 21:00 or later (under 3 hours before midnight).
     */
    fun isNearMidnightWarning(fixedTimeHour: Int): Boolean =
        fixedTimeHour >= NEAR_MIDNIGHT_WARNING_HOUR

    /**
     * TDD 3.2: After device reboot, keep [savedNextEpochMs] if it is still comfortably in the
     * future; if missed while powered off, schedule 60 seconds from [nowEpochMs] so networking
     * can come online before AlarmReceiver triggers the service.
     */
    fun calculateBootRecoveryRun(
        savedNextEpochMs: Long,
        nowEpochMs: Long,
    ): Long {
        val earliestSafeEpochMs = nowEpochMs + BOOT_RECOVERY_DELAY_MS
        return if (savedNextEpochMs > earliestSafeEpochMs) {
            savedNextEpochMs
        } else {
            earliestSafeEpochMs
        }
    }

    /**
     * PRD F-05 (Opsi A): Offline auto-retry runs 1 hour after the offline detection.
     */
    fun calculateOfflineRetryRun(nowEpochMs: Long): Long = nowEpochMs + ONE_HOUR_MS
}
