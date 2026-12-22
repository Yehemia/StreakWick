package id.streakwick.app.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class DiagnosticLogBufferTest {

    @Test
    fun redactsSensitiveSessionAndCookieTokens() {
        val buffer = DiagnosticLogBuffer(zoneId = ZoneOffset.UTC)
        buffer.append(
            "INFO",
            "Header Cookie: sessionid=secret123; sid_tt=abc999 Authorization: Bearer eyJhbGciOi",
            timestampEpochMs = 0L,
        )
        val output = buffer.snapshot()
        assertFalse(output.contains("secret123"))
        assertFalse(output.contains("abc999"))
        assertFalse(output.contains("eyJhbGciOi"))
        assertTrue(output.contains("[DISARING]"))
    }

    @Test
    fun enforcesMaximumByteLimit() {
        val buffer = DiagnosticLogBuffer(maxBytes = 256, zoneId = ZoneOffset.UTC)
        repeat(50) { idx ->
            buffer.append("INFO", "Baris diagnostik nomor $idx untuk uji batas kapasitas", 0L)
        }
        val bytes = buffer.snapshot().toByteArray(Charsets.UTF_8).size
        assertTrue("Expected <= 256 bytes, got $bytes", bytes <= 256)
        assertTrue(buffer.snapshot().contains("LOG TERPOTONG"))
    }
}
