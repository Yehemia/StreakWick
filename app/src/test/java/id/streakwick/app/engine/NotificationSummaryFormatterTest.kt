package id.streakwick.app.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationSummaryFormatterTest {

    @Test
    fun formatsSuccessAndUpToFiveFailedTargetNames() {
        assertEquals(
            "Semua 8 target terkirim",
            NotificationSummaryFormatter.formatRunResultSummary(
                sentCount = 8,
                totalEligible = 8,
                failedTargetLabels = emptyList(),
            ),
        )

        assertEquals(
            "Selesai: 6 dari 8 terkirim. Gagal: @andi, Grup Kelas",
            NotificationSummaryFormatter.formatRunResultSummary(
                sentCount = 6,
                totalEligible = 8,
                failedTargetLabels = listOf("@andi", "Grup Kelas"),
            ),
        )
    }

    @Test
    fun truncatesFailedListAfterFiveTargetsWithRemainderCount() {
        val failed = listOf("@a", "@b", "@c", "@d", "@e", "@f", "@g")
        assertEquals(
            "@a, @b, @c, @d, @e +2 lainnya",
            NotificationSummaryFormatter.formatFailedTargetsList(failed),
        )
    }

    @Test
    fun formatsClockUsing24HourDotNotation() {
        val zone = ZoneId.of("Asia/Jakarta")
        val epochMs = ZonedDateTime.of(2026, 12, 22, 9, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals("09.30", NotificationSummaryFormatter.formatClock24Dot(epochMs, zone))
    }
}
