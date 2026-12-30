package id.streakwick.app.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Indonesian date, clock (24h with dot), and countdown formatting helpers (DESIGN.md section 9).
 */
object DateTimeFormatters {

    private val INDONESIAN_MONTHS = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agt", "Sep", "Okt", "Nov", "Des",
    )

    private val CLOCK_DOT_FORMATTER = DateTimeFormatter.ofPattern("HH.mm", Locale.ROOT)

    fun formatClock(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        CLOCK_DOT_FORMATTER.format(Instant.ofEpochMilli(epochMs).atZone(zoneId))

    fun formatShortDate(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        return "${date.dayOfMonth} ${INDONESIAN_MONTHS[date.monthValue - 1]}"
    }

    fun formatRelativeDayAndClock(
        epochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val targetDate = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val clock = formatClock(epochMs, zoneId)
        return when (targetDate) {
            today -> "Hari ini, $clock"
            today.plusDays(1) -> "Besok, $clock"
            today.minusDays(1) -> "Kemarin, $clock"
            else -> "${formatShortDate(epochMs, zoneId)}, $clock"
        }
    }

    fun formatRelativeDayShort(
        epochMs: Long,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val targetDate = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        return when (targetDate) {
            today -> "Hari ini"
            today.minusDays(1) -> "Kemarin"
            else -> formatShortDate(epochMs, zoneId)
        }
    }

    fun formatCountdown(targetEpochMs: Long, nowEpochMs: Long): String {
        val remainingMs = (targetEpochMs - nowEpochMs).coerceAtLeast(0L)
        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        val seconds = (remainingMs / 1_000L) % 60L
        return when {
            hours > 0 -> "${hours}j ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}d"
            remainingMs > 0L -> "${seconds}d"
            else -> "Sebentar lagi"
        }
    }
}
