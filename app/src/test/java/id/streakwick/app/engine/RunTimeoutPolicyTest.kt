package id.streakwick.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunTimeoutPolicyTest {

    @Test
    fun enforces15MinuteFloorForSmallQueues() {
        assertEquals(
            15L * 60_000L,
            RunTimeoutPolicy.calculateSessionTimeoutMs(targetCount = 1, maxDelaySeconds = 9),
        )
        assertEquals(
            15L * 60_000L,
            RunTimeoutPolicy.calculateSessionTimeoutMs(targetCount = 5, maxDelaySeconds = 9),
        )
    }

    @Test
    fun expandsSessionTimeoutFor20TargetsAndClampsAt35Minutes() {
        val twentyDefaultDelay = RunTimeoutPolicy.calculateSessionTimeoutMs(
            targetCount = 20,
            maxDelaySeconds = 9,
        )
        assertEquals(19L * 60_000L, twentyDefaultDelay)

        val fiftyMaxDelay = RunTimeoutPolicy.calculateSessionTimeoutMs(
            targetCount = 50,
            maxDelaySeconds = 20,
        )
        assertEquals(35L * 60_000L, fiftyMaxDelay)
    }

    @Test
    fun wakeLockAlwaysHasFiveMinuteBufferAboveSessionTimeout() {
        val sessionMs = 22L * 60_000L
        assertEquals(
            27L * 60_000L,
            RunTimeoutPolicy.calculateWakeLockTimeoutMs(sessionMs),
        )
    }

    @Test
    fun classifiesNetworkErrorCodesAndBailsOutOnSecondConsecutiveFailure() {
        assertTrue(RunTimeoutPolicy.isNetworkErrorCode(RunTimeoutPolicy.ERROR_BAD_CONNECTION))
        assertTrue(RunTimeoutPolicy.isNetworkErrorCode(RunTimeoutPolicy.ERROR_TARGET_TIMEOUT))
        assertTrue(RunTimeoutPolicy.isNetworkErrorCode(RunTimeoutPolicy.ERROR_CHAT_LIST_EMPTY))
        assertFalse(RunTimeoutPolicy.isNetworkErrorCode("USER_NOT_FOUND"))

        assertFalse(RunTimeoutPolicy.shouldBailOutForBadConnection(0))
        assertFalse(RunTimeoutPolicy.shouldBailOutForBadConnection(1))
        assertTrue(RunTimeoutPolicy.shouldBailOutForBadConnection(2))
        assertTrue(RunTimeoutPolicy.shouldBailOutForBadConnection(3))
    }
}
