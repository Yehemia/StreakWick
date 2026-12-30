package id.streakwick.app.ui.screens.login

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginUrlPolicyTest {

    @Test
    fun allowsTikTokAndOfficialSocialLoginHttpsHosts() {
        assertEquals(
            LoginNavigationDecision.AllowInWebView,
            LoginUrlPolicy.evaluateNavigation("https://www.tiktok.com/login"),
        )
        assertEquals(
            LoginNavigationDecision.AllowInWebView,
            LoginUrlPolicy.evaluateNavigation("https://accounts.google.com/o/oauth2/v2/auth"),
        )
        assertEquals(
            LoginNavigationDecision.AllowInWebView,
            LoginUrlPolicy.evaluateNavigation("https://appleid.apple.com/auth/authorize"),
        )
        assertEquals(
            LoginNavigationDecision.AllowInWebView,
            LoginUrlPolicy.evaluateNavigation("https://m.facebook.com/login"),
        )
    }

    @Test
    fun blocksNativeAppSchemesWithoutAllowedParamsUrl() {
        assertEquals(
            LoginNavigationDecision.Block,
            LoginUrlPolicy.evaluateNavigation("snssdk1233://open?foo=bar"),
        )
        assertEquals(
            LoginNavigationDecision.Block,
            LoginUrlPolicy.evaluateNavigation("tiktok://messages"),
        )
        assertEquals(
            LoginNavigationDecision.Block,
            LoginUrlPolicy.evaluateNavigation("intent://evil.com/#Intent;end"),
        )
    }

    @Test
    fun extractsAllowedHttpsParamsUrlFromNativeSchemeRedirect() {
        val raw = "snssdk1180://webview?params_url=https%3A%2F%2Fwww.tiktok.com%2Flogin%2Fphone-or-email"
        val decision = LoginUrlPolicy.evaluateNavigation(raw)
        assertEquals(
            LoginNavigationDecision.LoadExtractedUrl("https://www.tiktok.com/login/phone-or-email"),
            decision,
        )
    }

    @Test
    fun blocksUntrustedParamsUrlInsideNativeScheme() {
        val raw = "snssdk1180://webview?params_url=https%3A%2F%2Fevil.example.com%2Fphish"
        assertEquals(LoginNavigationDecision.Block, LoginUrlPolicy.evaluateNavigation(raw))
    }

    @Test
    fun rejectsHttpAndLookalikeDomains() {
        assertFalse(LoginUrlPolicy.isAllowedHttpsUrl("http://www.tiktok.com/login"))
        assertFalse(LoginUrlPolicy.isAllowedHttpsUrl("https://tiktok.com.evil.com/login"))
        assertTrue(LoginUrlPolicy.isAllowedHttpsUrl("https://www.tiktok.com/messages?lang=en"))
    }
}
