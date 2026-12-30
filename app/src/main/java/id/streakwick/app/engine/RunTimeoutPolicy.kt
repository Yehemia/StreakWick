package id.streakwick.app.engine

/**
 * Pure Kotlin timeout sizing and bad-connection circuit-breaker policy.
 *
 * Keeps small queues at a 15-minute ceiling while giving 20 to 50 target queues enough room
 * without running past Android 14-16's 6h/24h dataSync quota.
 */
object RunTimeoutPolicy {

    const val MIN_SESSION_TIMEOUT_MS = 15L * 60L * 1000L
    const val MAX_SESSION_TIMEOUT_MS = 35L * 60L * 1000L
    const val WAKE_LOCK_BUFFER_MS = 5L * 60L * 1000L
    const val BAD_CONNECTION_CONSECUTIVE_LIMIT = 2

    private const val BASE_LOAD_BUDGET_MS = 60L * 1000L
    private const val PER_TARGET_BUDGET_MS = 45L * 1000L

    const val ERROR_BAD_CONNECTION = "BAD_CONNECTION"
    const val ERROR_TARGET_TIMEOUT = "TARGET_TIMEOUT"
    const val ERROR_CHAT_LIST_EMPTY = "CHAT_LIST_EMPTY"

    fun calculateSessionTimeoutMs(
        targetCount: Int,
        maxDelaySeconds: Int,
    ): Long {
        val safeCount = targetCount.coerceAtLeast(0)
        val safeDelayMs = maxDelaySeconds.coerceIn(0, 60) * 1000L
        val raw = BASE_LOAD_BUDGET_MS + safeCount * (PER_TARGET_BUDGET_MS + safeDelayMs)
        return raw.coerceIn(MIN_SESSION_TIMEOUT_MS, MAX_SESSION_TIMEOUT_MS)
    }

    fun calculateWakeLockTimeoutMs(sessionTimeoutMs: Long): Long =
        sessionTimeoutMs.coerceAtLeast(MIN_SESSION_TIMEOUT_MS) + WAKE_LOCK_BUFFER_MS

    fun isNetworkErrorCode(errorCode: String?): Boolean =
        errorCode == ERROR_BAD_CONNECTION ||
            errorCode == ERROR_TARGET_TIMEOUT ||
            errorCode == ERROR_CHAT_LIST_EMPTY

    fun shouldBailOutForBadConnection(consecutiveNetworkFailures: Int): Boolean =
        consecutiveNetworkFailures >= BAD_CONNECTION_CONSECUTIVE_LIMIT
}
