package id.streakwick.app.data.repository

import android.webkit.CookieManager
import id.streakwick.app.data.domain.SessionIssueState
import id.streakwick.app.data.preferences.AppPreferences
import id.streakwick.app.data.preferences.AppPreferencesDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class SessionRepository(
    private val preferencesDataSource: AppPreferencesDataSource,
) {
    val preferencesFlow: Flow<AppPreferences> = preferencesDataSource.preferencesFlow

    suspend fun getSnapshot(): AppPreferences = preferencesDataSource.getSnapshot()

    suspend fun markSessionValid(
        userAgent: String,
        loginEpochMs: Long = System.currentTimeMillis(),
        username: String? = null,
        displayName: String? = null,
    ) {
        preferencesDataSource.markSessionValid(
            userAgent = userAgent,
            loginEpochMs = loginEpochMs,
            username = username,
            displayName = displayName,
        )
    }

    suspend fun updateLoggedInAccount(username: String, displayName: String) {
        preferencesDataSource.updateLoggedInAccount(username = username, displayName = displayName)
    }

    suspend fun markSessionIssue(issueState: SessionIssueState) {
        preferencesDataSource.markSessionIssue(issueState)
    }

    /**
     * Clears WebView cookies on the Main thread (required by Android WebView rules)
     * and resets local session/schedule flags.
     */
    suspend fun clearSessionAndDisableSchedule(onScheduleDisabled: suspend () -> Unit = {}) {
        withContext(Dispatchers.Main.immediate) {
            val cookieManager = CookieManager.getInstance()
            suspendCancellableCoroutine { cont ->
                cookieManager.removeAllCookies {
                    cookieManager.flush()
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
        onScheduleDisabled()
        preferencesDataSource.clearSessionAndDisableSchedule()
    }

    companion object {
        private val SESSION_COOKIE_KEYS = setOf("sessionid", "sessionid_ss", "sid_tt")

        fun hasTikTokSessionCookie(cookieHeader: String?): Boolean {
            if (cookieHeader.isNullOrBlank()) return false
            return cookieHeader.split(';').any { part ->
                val eqIndex = part.indexOf('=')
                if (eqIndex <= 0) return@any false
                val key = part.substring(0, eqIndex).trim().lowercase()
                val value = part.substring(eqIndex + 1).trim()
                key in SESSION_COOKIE_KEYS && value.isNotEmpty()
            }
        }
    }
}
