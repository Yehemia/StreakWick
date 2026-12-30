package id.streakwick.app.data.domain

import id.streakwick.app.data.backup.JsonParseException
import id.streakwick.app.data.backup.SimpleJson

data class AccountIdentity(
    val username: String,
    val displayName: String = "",
) {
    fun formatLabel(): String = when {
        displayName.isNotBlank() && !displayName.equals(username, ignoreCase = true) ->
            "$displayName (@$username)"
        else -> "@$username"
    }
}

/**
 * Extracts and formats the currently signed-in TikTok account handle from public page DOM /
 * hydration state (never reads cookies, passwords, or private APIs).
 */
object AccountIdentityParser {

    /**
     * Evaluates inside WebView and returns a JSON string like {"username":"budi","displayName":"Budi"}
     * or empty string when not detectable yet.
     */
    const val EXTRACT_IDENTITY_JS: String = """
        (function () {
          try {
            var username = '';
            var displayName = '';
            var scriptEl = document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__');
            if (scriptEl && scriptEl.textContent) {
              var data = JSON.parse(scriptEl.textContent);
              var appCtx = data && data.__DEFAULT_SCOPE__ && data.__DEFAULT_SCOPE__['webapp.app-context'];
              var user = appCtx && appCtx.user;
              if (user && user.uniqueId) {
                username = String(user.uniqueId);
                if (user.nickName) displayName = String(user.nickName);
              }
            }
            if (!username) {
              var navLink = document.querySelector("a[data-e2e='nav-profile']") ||
                document.querySelector("nav a[href*='/@']");
              if (navLink) {
                var href = navLink.getAttribute('href') || '';
                var match = href.match(/\/@([^\/?#]+)/);
                if (match && match[1]) username = match[1];
              }
            }
            if (!username) return '';
            return JSON.stringify({ username: username, displayName: displayName });
          } catch (_) {
            return '';
          }
        })();
    """

    /**
     * Parses the string returned by WebView.evaluateJavascript (which may itself be JSON-quoted).
     */
    fun parseFromEvaluateResult(rawJsResult: String?): AccountIdentity? {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return null
        val unwrapped = try {
            val parsed = SimpleJson.parse(rawJsResult)
            parsed as? String ?: return null
        } catch (_: JsonParseException) {
            return null
        }
        if (unwrapped.isBlank()) return null

        val obj = try {
            SimpleJson.parseObject(unwrapped)
        } catch (_: JsonParseException) {
            return null
        }

        val rawUsername = obj["username"] as? String ?: return null
        val normalized = UsernameNormalizer.normalizeUsername(rawUsername)
        if (!UsernameNormalizer.isValidUsername(normalized)) return null

        val displayName = (obj["displayName"] as? String)
            ?.let { UsernameNormalizer.normalizeGroupName(it) }
            .orEmpty()

        return AccountIdentity(
            username = normalized,
            displayName = displayName,
        )
    }
}
