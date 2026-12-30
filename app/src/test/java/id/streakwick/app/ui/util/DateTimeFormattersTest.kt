package id.streakwick.app.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class DateTimeFormattersTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    @Test
    fun formatsIndonesianDatesAndDotClock() {
        val dec21 = ZonedDateTime.of(2026, 12, 21, 7, 30, 0, 0, jakarta).toInstant().toEpochMilli()
        val dec22 = ZonedDateTime.of(2026, 12, 22, 8, 5, 0, 0, jakarta).toInstant().toEpochMilli()
        val dec23 = ZonedDateTime.of(2026, 12, 23, 9, 0, 0, 0, jakarta).toInstant().toEpochMilli()
        val dec15 = ZonedDateTime.of(2026, 12, 15, 21, 45, 0, 0, jakarta).toInstant().toEpochMilli()

        assertEquals("07.30", DateTimeFormatters.formatClock(dec21, jakarta))
        assertEquals("21 Des", DateTimeFormatters.formatShortDate(dec21, jakarta))
        assertEquals("Hari ini, 08.05", DateTimeFormatters.formatRelativeDayAndClock(dec22, dec22, jakarta))
        assertEquals("Kemarin, 07.30", DateTimeFormatters.formatRelativeDayAndClock(dec21, dec22, jakarta))
        assertEquals("Besok, 09.00", DateTimeFormatters.formatRelativeDayAndClock(dec23, dec22, jakarta))
        assertEquals("15 Des, 21.45", DateTimeFormatters.formatRelativeDayAndClock(dec15, dec22, jakarta))
    }

    @Test
    fun formatsCountdownAcrossHourMinuteAndSecondRanges() {
        val now = 1_000_000L
        assertEquals("14j 22m", DateTimeFormatters.formatCountdown(now + (14 * 60 + 22) * 60_000L, now))
        assertEquals("5m 12d", DateTimeFormatters.formatCountdown(now + (5 * 60 + 12) * 1_000L, now))
        assertEquals("9d", DateTimeFormatters.formatCountdown(now + 9_000L, now))
        assertEquals("Sebentar lagi", DateTimeFormatters.formatCountdown(now, now))
    }
}
