package id.streakwick.app.ui.screens.login

import java.net.URI
import java.net.URLDecoder

sealed interface LoginNavigationDecision {
    data object AllowInWebView : LoginNavigationDecision
    data class LoadExtractedUrl(val url: String) : LoginNavigationDecision
    data object Block : LoginNavigationDecision
}

/**
 * Pure URL allowlist and native-scheme redirect interceptor for LoginWebViewScreen
 * (Playbook section 8, PRD F-01).
 */
object LoginUrlPolicy {

    const val LOGIN_URL = "https://www.tiktok.com/login"
    const val MESSAGES_URL = "https://www.tiktok.com/messages?lang=en"

    private val NATIVE_APP_SCHEMES = setOf(
        "snssdk1180",
        "snssdk1233",
        "aweme",
        "tiktok",
        "intent",
        "market",
    )

    private val ALLOWED_EXACT_HOSTS = setOf(
        "tiktok.com",
        "appleid.apple.com",
        "accounts.google.com",
        "m.facebook.com",
        "www.facebook.com",
        "facebook.com",
        "api.twitter.com",
        "twitter.com",
        "x.com",
    )

    private val ALLOWED_SUFFIX_HOSTS = listOf(
        ".tiktok.com",
        ".tiktokv.com",
        ".google.com",
        ".facebook.com",
        ".twitter.com",
        ".x.com",
    )

    fun evaluateNavigation(rawUrl: String?): LoginNavigationDecision {
        if (rawUrl.isNullOrBlank()) return LoginNavigationDecision.Block

        val scheme = rawUrl.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme == "https") {
            return if (isAllowedHttpsUrl(rawUrl)) {
                LoginNavigationDecision.AllowInWebView
            } else {
                LoginNavigationDecision.Block
            }
        }

        if (scheme in NATIVE_APP_SCHEMES) {
            val extracted = extractParamsUrl(rawUrl)
            if (extracted != null && isAllowedHttpsUrl(extracted)) {
                return LoginNavigationDecision.LoadExtractedUrl(extracted)
            }
            return LoginNavigationDecision.Block
        }

        return LoginNavigationDecision.Block
    }

    fun isAllowedHttpsUrl(rawUrl: String): Boolean {
        val uri = try {
            URI(rawUrl)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (scheme != "https") return false
        if (host in ALLOWED_EXACT_HOSTS) return true
        return ALLOWED_SUFFIX_HOSTS.any { suffix -> host.endsWith(suffix) }
    }

    internal fun extractParamsUrl(rawUrl: String): String? {
        val queryStart = rawUrl.indexOf('?')
        if (queryStart == -1 || queryStart == rawUrl.lastIndex) return null
        val rawQuery = rawUrl.substring(queryStart + 1).substringBefore('#')
        for (pair in rawQuery.split('&')) {
            val eqIndex = pair.indexOf('=')
            if (eqIndex <= 0) continue
            val key = pair.substring(0, eqIndex).lowercase()
            if (key == "params_url") {
                val encoded = pair.substring(eqIndex + 1)
                return try {
                    URLDecoder.decode(encoded, "UTF-8").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }
            }
        }
        return null
    }
}
