package id.streakwick.app.ui.screens.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.RenderProcessGoneDetail
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import id.streakwick.app.BuildConfig
import id.streakwick.app.R
import id.streakwick.app.data.domain.AccountIdentityParser
import id.streakwick.app.data.repository.SessionRepository
import id.streakwick.app.ui.components.StreakPrimaryButton
import id.streakwick.app.ui.components.StreakSecondaryButton
import id.streakwick.app.ui.components.StreakTextButton
import id.streakwick.app.ui.theme.StreakDimens
import id.streakwick.app.ui.theme.StreakTheme

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginWebViewScreen(
    viewModel: LoginViewModel,
    verificationMode: Boolean,
    onBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    onVerificationSuccess: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = StreakTheme.colors

    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var hasLoadError by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val startUrl = if (verificationMode) LoginUrlPolicy.MESSAGES_URL else LoginUrlPolicy.LOGIN_URL

    LaunchedEffect(uiState.sessionSaved) {
        if (uiState.sessionSaved) {
            onLoginSuccess()
        }
    }

    LaunchedEffect(uiState.verificationCleared) {
        if (uiState.verificationCleared) {
            onVerificationSuccess()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                try {
                    wv.stopLoading()
                    wv.webChromeClient = null
                    wv.webViewClient = WebViewClient()
                    wv.loadUrl("about:blank")
                    wv.destroy()
                } catch (_: Exception) {
                    // Safe teardown.
                }
            }
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.wine950),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.wine800)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = StreakDimens.Space8, vertical = StreakDimens.Space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StreakDimens.Space4),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(StreakDimens.MinTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.blush100,
                )
            }
            Text(
                text = stringResource(
                    if (verificationMode) R.string.login_title_verify else R.string.login_title_sign_in,
                ),
                style = StreakTheme.text.titleM,
                color = colors.blush100,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StreakTextButton(
                label = stringResource(R.string.action_reload),
                onClick = {
                    hasLoadError = false
                    isLoading = true
                    webViewRef?.reload()
                },
                color = colors.blush100,
            )
        }

        if (isLoading && !hasLoadError) {
            LinearProgressIndicator(
                progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = colors.wine400,
                trackColor = colors.wine900,
            )
        }

        if (uiState.sessionCheckMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.wine900)
                    .padding(horizontal = StreakDimens.Space16, vertical = StreakDimens.Space8),
            ) {
                Text(
                    text = uiState.sessionCheckMessage.orEmpty(),
                    style = StreakTheme.text.label,
                    color = colors.statusWarn,
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding(),
        ) {
            if (!uiState.ready) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.state_loading),
                        style = StreakTheme.text.body,
                        color = colors.rose300,
                    )
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
                        WebView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            // Software layer avoids black WebView surface caused by Mali EGLImage BAD ALLOC on MIUI.
                            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                            setBackgroundColor(Color.WHITE)
                            isFocusable = true
                            isFocusableInTouchMode = true

                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.userAgentString = uiState.lockedUserAgent
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                settings.isAlgorithmicDarkeningAllowed = false
                            }

                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress < 100
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val url = request?.url?.toString()
                                    val decision = LoginUrlPolicy.evaluateNavigation(url)
                                    if (BuildConfig.DEBUG && decision is LoginNavigationDecision.Block) {
                                        Log.d("StreakWickLogin", "Blocked nav host=${request?.url?.scheme}://${request?.url?.host}")
                                    }
                                    return when (decision) {
                                        LoginNavigationDecision.AllowInWebView -> false
                                        is LoginNavigationDecision.LoadExtractedUrl -> {
                                            view?.loadUrl(decision.url)
                                            true
                                        }
                                        LoginNavigationDecision.Block -> true
                                    }
                                }

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    if (BuildConfig.DEBUG) {
                                        Log.d("StreakWickLogin", "onPageStarted: ${url?.substringBefore('?')}")
                                    }
                                    isLoading = true
                                    hasLoadError = false
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (BuildConfig.DEBUG) {
                                        Log.d("StreakWickLogin", "onPageFinished: ${url?.substringBefore('?')}")
                                    }
                                    isLoading = false
                                    if (!verificationMode && view != null) {
                                        val cookie = try {
                                            CookieManager.getInstance().getCookie("https://www.tiktok.com")
                                        } catch (_: Exception) {
                                            null
                                        }
                                        if (SessionRepository.hasTikTokSessionCookie(cookie)) {
                                            view.evaluateJavascript(AccountIdentityParser.EXTRACT_IDENTITY_JS) { raw ->
                                                val identity = AccountIdentityParser.parseFromEvaluateResult(raw)
                                                viewModel.onPageFinishedCheckSession(
                                                    verificationMode = false,
                                                    identity = identity,
                                                )
                                            }
                                            return
                                        }
                                    }
                                    viewModel.onPageFinishedCheckSession(verificationMode = verificationMode)
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: WebResourceResponse?,
                                ) {
                                    if (BuildConfig.DEBUG && request?.isForMainFrame == true) {
                                        Log.w("StreakWickLogin", "HTTP error ${errorResponse?.statusCode}")
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        if (BuildConfig.DEBUG) {
                                            Log.w("StreakWickLogin", "Load error ${error?.errorCode}: ${error?.description}")
                                        }
                                        isLoading = false
                                        hasLoadError = true
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?,
                                ): Boolean {
                                    if (BuildConfig.DEBUG) {
                                        val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            detail?.didCrash()
                                        } else {
                                            null
                                        }
                                        Log.e("StreakWickLogin", "WebView render process gone (crash=$didCrash)")
                                    }
                                    isLoading = false
                                    hasLoadError = true
                                    return true
                                }
                            }

                            loadUrl(startUrl)
                            webViewRef = this
                        }
                    },
                )
            }

            if (hasLoadError) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.wine950)
                        .padding(StreakDimens.Space24),
                    verticalArrangement = Arrangement.spacedBy(StreakDimens.Space16, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = colors.statusWarn,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = stringResource(R.string.login_load_error),
                        style = StreakTheme.text.body,
                        color = colors.blush100,
                    )
                    StreakSecondaryButton(
                        label = stringResource(R.string.action_reload),
                        icon = Icons.Rounded.Refresh,
                        onClick = {
                            hasLoadError = false
                            isLoading = true
                            webViewRef?.loadUrl(startUrl)
                        },
                    )
                }
            }
        }

        if (verificationMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.wine800)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(StreakDimens.Space16),
            ) {
                StreakPrimaryButton(
                    label = stringResource(R.string.login_done_verification),
                    onClick = {
                        val wv = webViewRef
                        if (wv != null) {
                            wv.evaluateJavascript(AccountIdentityParser.EXTRACT_IDENTITY_JS) { raw ->
                                val identity = AccountIdentityParser.parseFromEvaluateResult(raw)
                                viewModel.confirmVerificationDone(identity = identity)
                            }
                        } else {
                            viewModel.confirmVerificationDone()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
