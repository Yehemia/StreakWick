package id.streakwick.app.ui.screens.login

import android.webkit.CookieManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.streakwick.app.data.domain.AccountIdentity
import id.streakwick.app.data.domain.SessionIssueState
import id.streakwick.app.data.preferences.AppPreferences
import id.streakwick.app.data.repository.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val lockedUserAgent: String = AppPreferences.DEFAULT_DESKTOP_USER_AGENT,
    val ready: Boolean = false,
    val sessionSaved: Boolean = false,
    val verificationCleared: Boolean = false,
    val sessionCheckMessage: String? = null,
)

class LoginViewModel(
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val snapshot = sessionRepository.getSnapshot()
            _uiState.value = _uiState.value.copy(
                lockedUserAgent = snapshot.lockedUserAgent,
                ready = true,
            )
        }
    }

    fun onPageFinishedCheckSession(
        verificationMode: Boolean,
        identity: AccountIdentity? = null,
    ) {
        if (verificationMode || _uiState.value.sessionSaved) return
        val cookieHeader = try {
            CookieManager.getInstance().getCookie(TIKTOK_ROOT_URL)
        } catch (_: Exception) {
            null
        }
        if (SessionRepository.hasTikTokSessionCookie(cookieHeader)) {
            try {
                CookieManager.getInstance().flush()
            } catch (_: Exception) {
                // Ignore WebView flush race.
            }
            val ua = _uiState.value.lockedUserAgent
            viewModelScope.launch {
                sessionRepository.markSessionValid(
                    userAgent = ua,
                    username = identity?.username,
                    displayName = identity?.displayName,
                )
                _uiState.value = _uiState.value.copy(sessionSaved = true)
            }
        }
    }

    fun confirmVerificationDone(identity: AccountIdentity? = null) {
        val cookieHeader = try {
            CookieManager.getInstance().getCookie(TIKTOK_ROOT_URL)
        } catch (_: Exception) {
            null
        }
        if (!SessionRepository.hasTikTokSessionCookie(cookieHeader)) {
            _uiState.value = _uiState.value.copy(
                sessionCheckMessage = "Sesi TikTok belum terdeteksi. Silakan masuk terlebih dahulu.",
            )
            return
        }
        try {
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
            // Ignore WebView flush race.
        }
        val ua = _uiState.value.lockedUserAgent
        viewModelScope.launch {
            sessionRepository.markSessionValid(
                userAgent = ua,
                username = identity?.username,
                displayName = identity?.displayName,
            )
            sessionRepository.markSessionIssue(SessionIssueState.NONE)
            _uiState.value = _uiState.value.copy(
                verificationCleared = true,
                sessionCheckMessage = null,
            )
        }
    }

    fun clearSessionMessage() {
        _uiState.value = _uiState.value.copy(sessionCheckMessage = null)
    }

    companion object {
        private const val TIKTOK_ROOT_URL = "https://www.tiktok.com"
    }
}
