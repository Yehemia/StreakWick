package id.streakwick.app.scheduler

import id.streakwick.app.data.domain.ScheduleMode
import id.streakwick.app.data.preferences.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleCalculatorTest {

    private val jakartaZone = ZoneId.of("Asia/Jakarta")

    @Test
    fun intervalModeSchedules23HoursFromNowWhenNoPriorRun() {
        val now = ZonedDateTime.of(2026, 12, 22, 8, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val prefs = AppPreferences(
            scheduleMode = ScheduleMode.INTERVAL,
            intervalHours = 23,
            lastCompletedRunEpochMs = 0L,
        )

        val next = ScheduleCalculator.calculateNextRegularRun(prefs, now, jakartaZone)
        assertEquals(now + 23L * ScheduleCalculator.ONE_HOUR_MS, next)
    }

    @Test
    fun intervalModeAnchoredToLastCompletedRunWhenStillFuture() {
        val lastRun = ZonedDateTime.of(2026, 12, 22, 7, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val now = ZonedDateTime.of(2026, 12, 22, 9, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val prefs = AppPreferences(
            scheduleMode = ScheduleMode.INTERVAL,
            intervalHours = 23,
            lastCompletedRunEpochMs = lastRun,
        )

        val next = ScheduleCalculator.calculateNextRegularRun(prefs, now, jakartaZone)
        assertEquals(lastRun + 23L * ScheduleCalculator.ONE_HOUR_MS, next)
    }

    @Test
    fun intervalModeFallsBackToNowWhenLastRunSlotAlreadyElapsed() {
        val oldRun = ZonedDateTime.of(2026, 12, 20, 7, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val now = ZonedDateTime.of(2026, 12, 22, 9, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val prefs = AppPreferences(
            scheduleMode = ScheduleMode.INTERVAL,
            intervalHours = 23,
            lastCompletedRunEpochMs = oldRun,
        )

        val next = ScheduleCalculator.calculateNextRegularRun(prefs, now, jakartaZone)
        assertEquals(now + 23L * ScheduleCalculator.ONE_HOUR_MS, next)
    }

    @Test
    fun fixedTimeSchedulesTodayWhenTargetTimeStillAhead() {
        val now = ZonedDateTime.of(2026, 12, 22, 7, 15, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val expected = ZonedDateTime.of(2026, 12, 22, 8, 30, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val prefs = AppPreferences(
            scheduleMode = ScheduleMode.FIXED_TIME,
            fixedTimeHour = 8,
            fixedTimeMinute = 30,
        )

        assertEquals(expected, ScheduleCalculator.calculateNextRegularRun(prefs, now, jakartaZone))
    }

    @Test
    fun fixedTimeCrossesMidnightWhenTargetTimeAlreadyPassed() {
        val now = ZonedDateTime.of(2026, 12, 22, 23, 50, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val expected = ZonedDateTime.of(2026, 12, 23, 0, 10, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val prefs = AppPreferences(
            scheduleMode = ScheduleMode.FIXED_TIME,
            fixedTimeHour = 0,
            fixedTimeMinute = 10,
        )

        assertEquals(expected, ScheduleCalculator.calculateNextRegularRun(prefs, now, jakartaZone))
    }

    @Test
    fun nearMidnightWarningTriggersAt2100AndLaterOnly() {
        assertFalse(ScheduleCalculator.isNearMidnightWarning(20))
        assertTrue(ScheduleCalculator.isNearMidnightWarning(21))
        assertTrue(ScheduleCalculator.isNearMidnightWarning(23))
        assertFalse(ScheduleCalculator.isNearMidnightWarning(0))
    }

    @Test
    fun bootRecoveryKeepsFutureScheduleAndDelaysMissedByOneMinute() {
        val now = 1_000_000_000L
        val future = now + 10L * 60_000L
        val missed = now - 5L * 60_000L

        assertEquals(future, ScheduleCalculator.calculateBootRecoveryRun(future, now))
        assertEquals(
            now + ScheduleCalculator.BOOT_RECOVERY_DELAY_MS,
            ScheduleCalculator.calculateBootRecoveryRun(missed, now),
        )
    }

    @Test
    fun offlineRetryAddsExactlyOneHour() {
        val now = 2_000_000_000L
        assertEquals(now + ScheduleCalculator.ONE_HOUR_MS, ScheduleCalculator.calculateOfflineRetryRun(now))
    }
}
