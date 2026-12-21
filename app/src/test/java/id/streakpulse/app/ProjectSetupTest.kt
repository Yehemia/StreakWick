package id.streakpulse.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProjectSetupTest {
    @Test
    fun localDateEpochDayRoundTrips() {
        val date = LocalDate.of(2026, 12, 21)
        assertEquals(date, LocalDate.ofEpochDay(date.toEpochDay()))
    }
}
