package id.streakwick.app.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakJsOriginValidatorTest {

    @Test
    fun allowsHttpsTikTokDomainsOnly() {
        assertTrue(StreakJsOriginValidator.isTrustedTikTokUrl("https://www.tiktok.com/messages?lang=en"))
        assertTrue(StreakJsOriginValidator.isTrustedTikTokUrl("https://tiktok.com/login"))
        assertTrue(StreakJsOriginValidator.isTrustedTikTokUrl("https://m.tiktok.com/messages"))
    }

    @Test
    fun rejectsNonHttpsOrLookalikeHosts() {
        assertFalse(StreakJsOriginValidator.isTrustedTikTokUrl(null))
        assertFalse(StreakJsOriginValidator.isTrustedTikTokUrl(""))
        assertFalse(StreakJsOriginValidator.isTrustedTikTokUrl("http://www.tiktok.com/messages"))
        assertFalse(StreakJsOriginValidator.isTrustedTikTokUrl("https://evil-tiktok.com/messages"))
        assertFalse(StreakJsOriginValidator.isTrustedTikTokUrl("https://tiktok.com.evil.com/messages"))
        assertFalse(StreakJsOriginValidator.isTrustedTikTokUrl("javascript:alert(1)"))
    }
}
