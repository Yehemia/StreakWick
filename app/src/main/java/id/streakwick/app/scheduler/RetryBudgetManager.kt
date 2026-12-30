package id.streakwick.app.scheduler

data class OfflineRetryDecision(
    val shouldScheduleRetry: Boolean,
    val nextRetryCountToday: Int,
    val retryEpochDay: Long,
)

/**
 * Enforces the daily offline auto-retry budget (PRD F-05, approved Option A):
 * at most 3 automatic +1h retries per local calendar day, resetting automatically at midnight.
 */
object RetryBudgetManager {

    const val MAX_OFFLINE_RETRIES_PER_DAY = 3

    fun currentCountForDay(
        savedRetryEpochDay: Long,
        savedRetryCountToday: Int,
        todayLocalEpochDay: Long,
    ): Int {
        if (savedRetryEpochDay != todayLocalEpochDay) return 0
        return savedRetryCountToday.coerceIn(0, MAX_OFFLINE_RETRIES_PER_DAY)
    }

    fun evaluateOfflineRetry(
        savedRetryEpochDay: Long,
        savedRetryCountToday: Int,
        todayLocalEpochDay: Long,
    ): OfflineRetryDecision {
        val usedToday = currentCountForDay(
            savedRetryEpochDay = savedRetryEpochDay,
            savedRetryCountToday = savedRetryCountToday,
            todayLocalEpochDay = todayLocalEpochDay,
        )
        return if (usedToday < MAX_OFFLINE_RETRIES_PER_DAY) {
            OfflineRetryDecision(
                shouldScheduleRetry = true,
                nextRetryCountToday = usedToday + 1,
                retryEpochDay = todayLocalEpochDay,
            )
        } else {
            OfflineRetryDecision(
                shouldScheduleRetry = false,
                nextRetryCountToday = MAX_OFFLINE_RETRIES_PER_DAY,
                retryEpochDay = todayLocalEpochDay,
            )
        }
    }
}
