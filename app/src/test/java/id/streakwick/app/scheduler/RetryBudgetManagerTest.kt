package id.streakwick.app.scheduler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryBudgetManagerTest {

    @Test
    fun allowsExactlyThreeOfflineRetriesPerLocalCalendarDay() {
        val today = 20_800L

        val first = RetryBudgetManager.evaluateOfflineRetry(0L, 0, today)
        assertTrue(first.shouldScheduleRetry)
        assertEquals(1, first.nextRetryCountToday)
        assertEquals(today, first.retryEpochDay)

        val second = RetryBudgetManager.evaluateOfflineRetry(first.retryEpochDay, first.nextRetryCountToday, today)
        assertTrue(second.shouldScheduleRetry)
        assertEquals(2, second.nextRetryCountToday)

        val third = RetryBudgetManager.evaluateOfflineRetry(second.retryEpochDay, second.nextRetryCountToday, today)
        assertTrue(third.shouldScheduleRetry)
        assertEquals(3, third.nextRetryCountToday)

        val fourth = RetryBudgetManager.evaluateOfflineRetry(third.retryEpochDay, third.nextRetryCountToday, today)
        assertFalse(fourth.shouldScheduleRetry)
        assertEquals(3, fourth.nextRetryCountToday)
    }

    @Test
    fun resetsBudgetAutomaticallyOnNextCalendarDay() {
        val yesterday = 20_800L
        val today = yesterday + 1L

        assertEquals(0, RetryBudgetManager.currentCountForDay(yesterday, 3, today))

        val decision = RetryBudgetManager.evaluateOfflineRetry(yesterday, 3, today)
        assertTrue(decision.shouldScheduleRetry)
        assertEquals(1, decision.nextRetryCountToday)
        assertEquals(today, decision.retryEpochDay)
    }
}
