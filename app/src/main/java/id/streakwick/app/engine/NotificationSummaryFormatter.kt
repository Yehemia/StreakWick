package id.streakwick.app.engine

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pure formatting helpers for notification summaries and Indonesian 24h dot clock format
 * (PRD F-06, DESIGN.md sections 8 and 9).
 */
object NotificationSummaryFormatter {

    const val MAX_NAMED_FAILURES = 5
    private val CLOCK_DOT_FORMATTER = DateTimeFormatter.ofPattern("HH.mm")

    fun formatClock24Dot(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        CLOCK_DOT_FORMATTER.format(Instant.ofEpochMilli(epochMs).atZone(zoneId))

    fun formatFailedTargetsList(failedTargetLabels: List<String>): String {
        if (failedTargetLabels.isEmpty()) return ""
        val displayed = failedTargetLabels.take(MAX_NAMED_FAILURES).joinToString(", ")
        val remaining = failedTargetLabels.size - MAX_NAMED_FAILURES
        return if (remaining > 0) {
            "$displayed +$remaining lainnya"
        } else {
            displayed
        }
    }

    fun formatRunResultSummary(
        sentCount: Int,
        totalEligible: Int,
        failedTargetLabels: List<String>,
        autoDisabledLabels: List<String> = emptyList(),
    ): String {
        val base = if (failedTargetLabels.isEmpty()) {
            "Semua $sentCount target terkirim"
        } else {
            val failedList = formatFailedTargetsList(failedTargetLabels)
            "Selesai: $sentCount dari $totalEligible terkirim. Gagal: $failedList"
        }
        return if (autoDisabledLabels.isEmpty()) {
            base
        } else {
            "$base. Dinonaktifkan otomatis: ${formatFailedTargetsList(autoDisabledLabels)}"
        }
    }
}
