package id.streakwick.app.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import id.streakwick.app.BuildConfig
import id.streakwick.app.data.backup.SimpleJson
import id.streakwick.app.data.db.entity.TargetEntity
import id.streakwick.app.data.domain.AccountIdentity
import id.streakwick.app.data.domain.AccountIdentityParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

sealed interface PagePrepareResult {
    data object Ready : PagePrepareResult
    data object LoginRequired : PagePrepareResult
    data class BadConnection(val reason: String) : PagePrepareResult
    data class Failed(val reason: String) : PagePrepareResult
}

/**
 * Manages the off-screen WebView lifecycle strictly on the Main thread (TDD 3.3, TDD 5.2).
 */
class OffScreenWebViewRunner(
    private val context: Context,
    private val lockedUserAgent: String,
    private val logBuffer: DiagnosticLogBuffer,
) {
    private var webView: WebView? = null
    private var bridge: StreakJsBridge? = null
    private var pendingTargetDeferred: CompletableDeferred<JsTargetResult>? = null
    private var pageFinishedDeferred: CompletableDeferred<String>? = null
    private var lastObservedPageState: JsPageStateEvent? = null
    private var mainFrameNetworkError: String? = null
    private var selectorsMap: Map<String, Any?> = emptyMap()
    private var automationScript: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun prepareMessagesPage(): PagePrepareResult {
        loadAssets()

        val initialized = withContext(Dispatchers.Main.immediate) {
            val appCtx = context.applicationContext
            WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)

            val wv = WebView(appCtx)
            configureWebView(wv)
            simulateDesktopViewport(wv)

            val jsBridge = StreakJsBridge(
                currentUrlProvider = { wv.url },
                logBuffer = logBuffer,
                onTargetResultCallback = { result ->
                    pendingTargetDeferred?.complete(result)
                },
                onPageStateCallback = { event ->
                    lastObservedPageState = event
                    logBuffer.append("INFO", "PageState: ${event.state} (${event.detail})")
                },
            )
            wv.addJavascriptInterface(jsBridge, JS_BRIDGE_NAME)
            wv.webViewClient = createWebViewClient()

            webView = wv
            bridge = jsBridge
            wv
        }

        val loadResult = loadMessagesWithRetry(initialized)
        if (loadResult !is PagePrepareResult.Ready) {
            return loadResult
        }

        // Stabilization wait after onPageFinished (Playbook section 7).
        delay(POST_LOAD_STABILIZE_MS)

        val currentUrl = withContext(Dispatchers.Main.immediate) { initialized.url.orEmpty() }
        if (currentUrl.contains("/login", ignoreCase = true)) {
            logBuffer.append("WARN", "Dialihkan ke /login setelah stabilisasi")
            return PagePrepareResult.LoginRequired
        }

        val injected = withContext(Dispatchers.Main.immediate) {
            val evalDone = CompletableDeferred<Unit>()
            initialized.evaluateJavascript(automationScript) {
                evalDone.complete(Unit)
            }
            evalDone
        }
        withTimeoutOrNull(5_000L) { injected.await() }
        logBuffer.append("INFO", "Skrip otomasi berhasil dimuat ke halaman /messages")
        return PagePrepareResult.Ready
    }

    suspend fun detectLoggedInAccount(): AccountIdentity? {
        val wv = webView ?: return null
        val rawDeferred = withContext(Dispatchers.Main.immediate) {
            val done = CompletableDeferred<String?>()
            wv.evaluateJavascript(AccountIdentityParser.EXTRACT_IDENTITY_JS) { value ->
                done.complete(value)
            }
            done
        }
        val raw = withTimeoutOrNull(3_000L) { rawDeferred.await() }
        return AccountIdentityParser.parseFromEvaluateResult(raw)
    }

    suspend fun sendToTarget(
        target: TargetEntity,
        messageText: String,
    ): JsTargetResult {
        val wv = webView ?: return JsTargetResult(
            runToken = "",
            targetId = target.id,
            success = false,
            errorCode = "SCRIPT_ERROR",
            detail = "WebView belum siap",
            attempt = 1,
        )
        val jsBridge = bridge ?: return JsTargetResult(
            runToken = "",
            targetId = target.id,
            success = false,
            errorCode = "SCRIPT_ERROR",
            detail = "StreakBridge belum siap",
            attempt = 1,
        )

        val runToken = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<JsTargetResult>()
        val configPayload = buildTargetConfigJson(
            runToken = runToken,
            target = target,
            messageText = messageText,
        )

        withContext(Dispatchers.Main.immediate) {
            lastObservedPageState = null
            pendingTargetDeferred = deferred
            jsBridge.expectedRunToken = runToken
            wv.evaluateJavascript("window.__streakWickRun($configPayload);", null)
        }

        val result = withTimeoutOrNull(PER_TARGET_TIMEOUT_MS) {
            deferred.await()
        }

        withContext(Dispatchers.Main.immediate) {
            if (result == null) {
                wv.evaluateJavascript("window.__streakWickCancel && window.__streakWickCancel();", null)
            }
            if (pendingTargetDeferred === deferred) {
                pendingTargetDeferred = null
                jsBridge.expectedRunToken = null
            }
        }

        return result ?: JsTargetResult(
            runToken = runToken,
            targetId = target.id,
            success = false,
            errorCode = "TARGET_TIMEOUT",
            detail = "Tidak ada respons dari halaman dalam 60 detik",
            attempt = 1,
        )
    }

    suspend fun destroy() {
        withContext(Dispatchers.Main.immediate) {
            destroyOnMainThread()
        }
    }

    fun destroyOnMainThread() {
        pendingTargetDeferred?.cancel()
        pendingTargetDeferred = null
        pageFinishedDeferred?.cancel()
        pageFinishedDeferred = null
        bridge?.expectedRunToken = null
        bridge = null

        val wv = webView ?: return
        webView = null
        try {
            wv.evaluateJavascript("window.__streakWickCancel && window.__streakWickCancel();", null)
            wv.removeJavascriptInterface(JS_BRIDGE_NAME)
            wv.stopLoading()
            wv.webViewClient = WebViewClient()
            wv.loadUrl("about:blank")
            wv.clearHistory()
            wv.removeAllViews()
            wv.destroy()
        } catch (_: Exception) {
            // Defensive cleanup when service is torn down.
        }
    }

    private suspend fun loadAssets() = withContext(Dispatchers.IO) {
        val selectorsJson = context.assets.open(SELECTORS_ASSET_PATH).bufferedReader().use { it.readText() }
        selectorsMap = SimpleJson.parseObject(selectorsJson)
        automationScript = context.assets.open(SCRIPT_ASSET_PATH).bufferedReader().use { it.readText() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(wv: WebView) {
        val settings = wv.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.userAgentString = lockedUserAgent
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(wv, true)
    }

    private fun simulateDesktopViewport(wv: WebView) {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val widthPx = (1920 * density).toInt()
        val heightPx = (1080 * density).toInt()
        wv.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        wv.layout(0, 0, widthPx, heightPx)
        wv.resumeTimers()
    }

    private fun createWebViewClient(): WebViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString()
            // Strict domain allowlist for off-screen automation (TDD 5.2).
            val allowed = StreakJsOriginValidator.isTrustedTikTokUrl(url)
            if (!allowed) {
                logBuffer.append("WARN", "Menolak navigasi di luar tiktok.com")
            }
            return !allowed
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            val loadedUrl = url.orEmpty()
            logBuffer.append("INFO", "onPageFinished: ${loadedUrl.substringBefore('?')}")
            if (loadedUrl.contains("/messages", ignoreCase = true) ||
                loadedUrl.contains("/login", ignoreCase = true)
            ) {
                pageFinishedDeferred?.complete(loadedUrl)
            }
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            if (request?.isForMainFrame == true) {
                val code = error?.errorCode ?: 0
                val desc = error?.description?.toString().orEmpty()
                logBuffer.append("ERROR", "Gagal muat frame utama ($code): $desc")
                if (code in NETWORK_WEB_ERROR_CODES) {
                    mainFrameNetworkError = "Koneksi lambat atau terputus saat membuka TikTok."
                }
            }
        }
    }

    private suspend fun loadMessagesWithRetry(wv: WebView): PagePrepareResult {
        val firstDeferred = CompletableDeferred<String>()
        withContext(Dispatchers.Main.immediate) {
            mainFrameNetworkError = null
            pageFinishedDeferred = firstDeferred
            wv.loadUrl(TIKTOK_MESSAGES_URL)
        }

        val firstOutcome = withTimeoutOrNull(FIRST_LOAD_RETRY_MS) { firstDeferred.await() }
        if (firstOutcome != null) {
            mainFrameNetworkError?.let { return PagePrepareResult.BadConnection(it) }
            return evaluateLoadedUrl(firstOutcome)
        }

        mainFrameNetworkError?.let { netErr ->
            logBuffer.append("WARN", "Error jaringan saat muat awal, berhenti cepat: $netErr")
            return PagePrepareResult.BadConnection(netErr)
        }

        // Auto-reload once at 10s if not yet on /messages (TDD 3.3.3).
        logBuffer.append("WARN", "Belum mencapai /messages dalam 10 detik, memuat ulang 1x")
        val retryDeferred = CompletableDeferred<String>()
        withContext(Dispatchers.Main.immediate) {
            mainFrameNetworkError = null
            pageFinishedDeferred = retryDeferred
            wv.loadUrl(TIKTOK_MESSAGES_URL)
        }

        val remainingMs = (PAGE_LOAD_TOTAL_TIMEOUT_MS - FIRST_LOAD_RETRY_MS).coerceAtLeast(5_000L)
        val secondOutcome = withTimeoutOrNull(remainingMs) { retryDeferred.await() }
            ?: return PagePrepareResult.BadConnection(
                "Koneksi lambat. Halaman pesan TikTok tidak selesai dimuat dalam 25 detik.",
            )

        mainFrameNetworkError?.let { return PagePrepareResult.BadConnection(it) }
        return evaluateLoadedUrl(secondOutcome)
    }

    private fun evaluateLoadedUrl(url: String): PagePrepareResult {
        if (url.contains("/login", ignoreCase = true)) {
            return PagePrepareResult.LoginRequired
        }
        if (url.contains("/messages", ignoreCase = true)) {
            return PagePrepareResult.Ready
        }
        return PagePrepareResult.Failed("Halaman berakhir di URL tidak terduga")
    }

    private fun buildTargetConfigJson(
        runToken: String,
        target: TargetEntity,
        messageText: String,
    ): String {
        val config = LinkedHashMap<String, Any?>()
        config["runToken"] = runToken
        config["targetId"] = target.id
        config["type"] = target.type
        config["username"] = target.username
        config["groupName"] = target.displayName
        config["message"] = messageText
        config["selectors"] = selectorsMap
        return SimpleJson.stringify(config, prettyIndent = 0)
    }

    companion object {
        const val JS_BRIDGE_NAME = "StreakBridge"
        const val TIKTOK_MESSAGES_URL = "https://www.tiktok.com/messages?lang=en"
        const val SELECTORS_ASSET_PATH = "automation/tiktok_selectors.json"
        const val SCRIPT_ASSET_PATH = "automation/tiktok_automation.js"

        private const val FIRST_LOAD_RETRY_MS = 10_000L
        private const val PAGE_LOAD_TOTAL_TIMEOUT_MS = 25_000L
        private const val POST_LOAD_STABILIZE_MS = 3_000L
        private const val PER_TARGET_TIMEOUT_MS = 60_000L

        private val NETWORK_WEB_ERROR_CODES = setOf(
            WebViewClient.ERROR_HOST_LOOKUP,
            WebViewClient.ERROR_CONNECT,
            WebViewClient.ERROR_TIMEOUT,
            WebViewClient.ERROR_IO,
            WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
        )
    }
}
