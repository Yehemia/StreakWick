package id.streakwick.app.engine

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Bounded per-run diagnostic log buffer (max 64 KB) that strips cookie/token-like values
 * before persisting to Room (TDD 4.1, Playbook section 2).
 */
class DiagnosticLogBuffer(
    private val maxBytes: Int = MAX_BYTES,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val builder = StringBuilder()
    private var currentBytes = 0
    private var truncated = false

    @Synchronized
    fun append(level: String, message: String, timestampEpochMs: Long = System.currentTimeMillis()) {
        if (truncated) return
        val sanitized = sanitize(message)
        val timeText = TIME_FORMATTER.format(Instant.ofEpochMilli(timestampEpochMs).atZone(zoneId))
        val line = "[$timeText] [$level] $sanitized\n"
        val lineBytes = line.toByteArray(Charsets.UTF_8).size
        if (currentBytes + lineBytes > maxBytes) {
            truncated = true
            val marker = "[LOG TERPOTONG: batas 64 KB tercapai]\n"
            if (currentBytes + marker.toByteArray(Charsets.UTF_8).size <= maxBytes) {
                builder.append(marker)
                currentBytes += marker.toByteArray(Charsets.UTF_8).size
            }
            return
        }
        builder.append(line)
        currentBytes += lineBytes
    }

    @Synchronized
    fun snapshot(): String = builder.toString()

    companion object {
        const val MAX_BYTES = 64 * 1024

        private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss")

        private val SENSITIVE_KEY_VALUE_REGEX = Regex(
            pattern = "(?i)(sessionid_ss|sessionid|sid_tt|ttwid|msToken|passport_csrf_token|cookie|authorization)\\s*([=:])\\s*[^;\\s\"']+",
        )
        private val BEARER_REGEX = Regex(
            pattern = "(?i)Bearer\\s+[A-Za-z0-9._\\-]+",
        )

        fun sanitize(raw: String): String {
            var cleaned = BEARER_REGEX.replace(raw, "Bearer [DISARING]")
            cleaned = SENSITIVE_KEY_VALUE_REGEX.replace(cleaned) { match ->
                "${match.groupValues[1]}${match.groupValues[2]}[DISARING]"
            }
            return cleaned
        }
    }
}
