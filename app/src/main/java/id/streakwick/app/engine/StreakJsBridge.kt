package id.streakwick.app.engine

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import id.streakwick.app.data.backup.JsonParseException
import id.streakwick.app.data.backup.SimpleJson
import java.net.URI

object StreakJsOriginValidator {

    fun isTrustedTikTokUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = try {
            URI(rawUrl)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (scheme != "https") return false
        return host == "tiktok.com" || host.endsWith(".tiktok.com")
    }
}

data class JsTargetResult(
    val runToken: String,
    val targetId: String,
    val success: Boolean,
    val errorCode: String?,
    val detail: String,
    val attempt: Int,
)

data class JsPageStateEvent(
    val runToken: String,
    val state: String,
    val detail: String,
)

/**
 * Kotlin <-> JS bridge registered as `StreakBridge` (Playbook section 2, TDD 5.2).
 * Every callback verifies the live WebView origin on the Main thread before forwarding.
 */
class StreakJsBridge(
    private val currentUrlProvider: () -> String?,
    private val logBuffer: DiagnosticLogBuffer,
    private val onTargetResultCallback: (JsTargetResult) -> Unit,
    private val onPageStateCallback: (JsPageStateEvent) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var expectedRunToken: String? = null

    @JavascriptInterface
    fun onTargetResult(json: String?) {
        if (json.isNullOrBlank()) return
        mainHandler.post {
            val currentUrl = currentUrlProvider()
            if (!StreakJsOriginValidator.isTrustedTikTokUrl(currentUrl)) {
                logBuffer.append("WARN", "Mengabaikan onTargetResult dari origin tidak tepercaya")
                return@post
            }
            val parsed = parseTargetResult(json) ?: return@post
            val activeToken = expectedRunToken
            if (activeToken == null || parsed.runToken != activeToken) {
                logBuffer.append("WARN", "Mengabaikan onTargetResult dengan runToken kedaluwarsa")
                return@post
            }
            onTargetResultCallback(parsed)
        }
    }

    @JavascriptInterface
    fun onPageState(json: String?) {
        if (json.isNullOrBlank()) return
        mainHandler.post {
            val currentUrl = currentUrlProvider()
            if (!StreakJsOriginValidator.isTrustedTikTokUrl(currentUrl)) {
                logBuffer.append("WARN", "Mengabaikan onPageState dari origin tidak tepercaya")
                return@post
            }
            val parsed = parsePageState(json) ?: return@post
            val activeToken = expectedRunToken
            if (activeToken != null && parsed.runToken.isNotBlank() && parsed.runToken != activeToken) {
                return@post
            }
            onPageStateCallback(parsed)
        }
    }

    @JavascriptInterface
    fun log(level: String?, message: String?) {
        if (message.isNullOrBlank()) return
        mainHandler.post {
            if (!StreakJsOriginValidator.isTrustedTikTokUrl(currentUrlProvider())) {
                return@post
            }
            logBuffer.append(level?.uppercase()?.take(10) ?: "INFO", message)
        }
    }

    private fun parseTargetResult(json: String): JsTargetResult? {
        return try {
            val obj = SimpleJson.parseObject(json)
            val runToken = obj["runToken"] as? String ?: return null
            val targetId = obj["targetId"] as? String ?: return null
            val status = (obj["status"] as? String)?.uppercase() ?: "FAILED"
            val errorCode = obj["errorCode"] as? String
            val detail = (obj["detail"] as? String).orEmpty()
            val attempt = (obj["attempt"] as? Number)?.toInt() ?: 1
            JsTargetResult(
                runToken = runToken,
                targetId = targetId,
                success = status == "SUCCESS",
                errorCode = errorCode,
                detail = detail,
                attempt = attempt,
            )
        } catch (_: JsonParseException) {
            logBuffer.append("WARN", "Gagal mengurai JSON onTargetResult")
            null
        }
    }

    private fun parsePageState(json: String): JsPageStateEvent? {
        return try {
            val obj = SimpleJson.parseObject(json)
            JsPageStateEvent(
                runToken = (obj["runToken"] as? String).orEmpty(),
                state = ((obj["state"] as? String) ?: "UNKNOWN").uppercase(),
                detail = (obj["detail"] as? String).orEmpty(),
            )
        } catch (_: JsonParseException) {
            null
        }
    }
}
