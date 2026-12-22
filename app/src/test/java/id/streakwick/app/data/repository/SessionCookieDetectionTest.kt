package id.streakwick.app.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionCookieDetectionTest {

    @Test
    fun detectsValidTikTokSessionCookies() {
        assertTrue(SessionRepository.hasTikTokSessionCookie("ttwid=abc; sessionid=xyz123; msToken=foo"))
        assertTrue(SessionRepository.hasTikTokSessionCookie("sessionid_ss=abc999"))
        assertTrue(SessionRepository.hasTikTokSessionCookie("foo=1; sid_tt=token_val"))
    }

    @Test
    fun ignoresMissingOrEmptySessionCookies() {
        assertFalse(SessionRepository.hasTikTokSessionCookie(null))
        assertFalse(SessionRepository.hasTikTokSessionCookie(""))
        assertFalse(SessionRepository.hasTikTokSessionCookie("ttwid=abc; msToken=xyz"))
        assertFalse(SessionRepository.hasTikTokSessionCookie("sessionid=; sid_tt=   "))
    }
}
