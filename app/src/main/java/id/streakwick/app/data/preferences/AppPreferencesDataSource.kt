package id.streakwick.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.streakwick.app.data.domain.ChatPriorityOrder
import id.streakwick.app.data.domain.ScheduleMode
import id.streakwick.app.data.domain.SessionIssueState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.streakWickDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "streak_wick_prefs",
)

data class AppPreferences(
    val isScheduleActive: Boolean = false,
    val scheduleMode: ScheduleMode = ScheduleMode.INTERVAL,
    val intervalHours: Int = DEFAULT_INTERVAL_HOURS,
    val fixedTimeHour: Int = DEFAULT_FIXED_HOUR,
    val fixedTimeMinute: Int = DEFAULT_FIXED_MINUTE,
    val alarmClockMode: Boolean = true,
    val nextScheduledEpochMs: Long = 0L,
    val lastCompletedRunEpochMs: Long = 0L,
    val retryEpochDay: Long = 0L,
    val retryCountToday: Int = 0,
    val chatPriorityOrder: ChatPriorityOrder = ChatPriorityOrder.MIXED,
    val autoDisableAfterThreeMisses: Boolean = true,
    val minDelaySeconds: Int = DEFAULT_MIN_DELAY_SECONDS,
    val maxDelaySeconds: Int = DEFAULT_MAX_DELAY_SECONDS,
    val sessionValid: Boolean = false,
    val sessionIssueState: SessionIssueState = SessionIssueState.NONE,
    val lockedUserAgent: String = DEFAULT_DESKTOP_USER_AGENT,
    val lastLoginEpochMs: Long = 0L,
    val loggedInUsername: String = "",
    val loggedInDisplayName: String = "",
) {
    companion object {
        const val DEFAULT_INTERVAL_HOURS = 23
        const val DEFAULT_FIXED_HOUR = 8
        const val DEFAULT_FIXED_MINUTE = 0
        const val DEFAULT_MIN_DELAY_SECONDS = 4
        const val DEFAULT_MAX_DELAY_SECONDS = 9
        const val MIN_ALLOWED_DELAY_SECONDS = 3
        const val MAX_ALLOWED_DELAY_SECONDS = 20
        const val DEFAULT_DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}

class AppPreferencesDataSource(context: Context) {

    private val dataStore: DataStore<Preferences> = context.applicationContext.streakWickDataStore

    val preferencesFlow: Flow<AppPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toAppPreferences() }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun setScheduleActive(active: Boolean) {
        dataStore.edit { it[Keys.IS_SCHEDULE_ACTIVE] = active }
    }

    suspend fun updateScheduleConfig(
        mode: ScheduleMode,
        intervalHours: Int,
        fixedTimeHour: Int,
        fixedTimeMinute: Int,
        alarmClockMode: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.SCHEDULE_MODE] = mode.name
            prefs[Keys.INTERVAL_HOURS] = intervalHours.coerceIn(1, 23)
            prefs[Keys.FIXED_TIME_HOUR] = fixedTimeHour.coerceIn(0, 23)
            prefs[Keys.FIXED_TIME_MINUTE] = fixedTimeMinute.coerceIn(0, 59)
            prefs[Keys.ALARM_CLOCK_MODE] = alarmClockMode
        }
    }

    suspend fun setNextScheduledEpochMs(epochMs: Long) {
        dataStore.edit { it[Keys.NEXT_SCHEDULED_EPOCH_MS] = epochMs.coerceAtLeast(0L) }
    }

    suspend fun setLastCompletedRunEpochMs(epochMs: Long) {
        dataStore.edit { it[Keys.LAST_COMPLETED_RUN_EPOCH_MS] = epochMs.coerceAtLeast(0L) }
    }

    suspend fun updateRetryState(retryEpochDay: Long, retryCountToday: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.RETRY_EPOCH_DAY] = retryEpochDay
            prefs[Keys.RETRY_COUNT_TODAY] = retryCountToday.coerceIn(0, 3)
        }
    }

    suspend fun setChatPriorityOrder(order: ChatPriorityOrder) {
        dataStore.edit { it[Keys.CHAT_PRIORITY_ORDER] = order.name }
    }

    suspend fun setAutoDisableAfterThreeMisses(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_DISABLE_AFTER_THREE_MISSES] = enabled }
    }

    suspend fun setDelayRangeSeconds(minSeconds: Int, maxSeconds: Int) {
        val clampedMin = minSeconds.coerceIn(
            AppPreferences.MIN_ALLOWED_DELAY_SECONDS,
            AppPreferences.MAX_ALLOWED_DELAY_SECONDS,
        )
        val clampedMax = maxSeconds.coerceIn(clampedMin, AppPreferences.MAX_ALLOWED_DELAY_SECONDS)
        dataStore.edit { prefs ->
            prefs[Keys.MIN_DELAY_SECONDS] = clampedMin
            prefs[Keys.MAX_DELAY_SECONDS] = clampedMax
        }
    }

    suspend fun markSessionValid(
        userAgent: String,
        loginEpochMs: Long,
        username: String? = null,
        displayName: String? = null,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.SESSION_VALID] = true
            prefs[Keys.SESSION_ISSUE_STATE] = SessionIssueState.NONE.name
            prefs[Keys.LOCKED_USER_AGENT] = userAgent.ifBlank { AppPreferences.DEFAULT_DESKTOP_USER_AGENT }
            prefs[Keys.LAST_LOGIN_EPOCH_MS] = loginEpochMs
            if (!username.isNullOrBlank()) {
                prefs[Keys.LOGGED_IN_USERNAME] = username
                prefs[Keys.LOGGED_IN_DISPLAY_NAME] = displayName.orEmpty()
            }
        }
    }

    suspend fun updateLoggedInAccount(username: String, displayName: String) {
        if (username.isBlank()) return
        dataStore.edit { prefs ->
            prefs[Keys.LOGGED_IN_USERNAME] = username
            prefs[Keys.LOGGED_IN_DISPLAY_NAME] = displayName
        }
    }

    suspend fun markSessionIssue(issueState: SessionIssueState) {
        dataStore.edit { prefs ->
            prefs[Keys.SESSION_ISSUE_STATE] = issueState.name
            if (issueState == SessionIssueState.LOGGED_OUT) {
                prefs[Keys.SESSION_VALID] = false
            }
        }
    }

    suspend fun clearSessionAndDisableSchedule() {
        dataStore.edit { prefs ->
            prefs[Keys.SESSION_VALID] = false
            prefs[Keys.SESSION_ISSUE_STATE] = SessionIssueState.NONE.name
            prefs[Keys.LAST_LOGIN_EPOCH_MS] = 0L
            prefs[Keys.LOGGED_IN_USERNAME] = ""
            prefs[Keys.LOGGED_IN_DISPLAY_NAME] = ""
            prefs[Keys.IS_SCHEDULE_ACTIVE] = false
            prefs[Keys.NEXT_SCHEDULED_EPOCH_MS] = 0L
        }
    }

    private fun Preferences.toAppPreferences(): AppPreferences {
        val minDelay = (this[Keys.MIN_DELAY_SECONDS] ?: AppPreferences.DEFAULT_MIN_DELAY_SECONDS)
            .coerceIn(AppPreferences.MIN_ALLOWED_DELAY_SECONDS, AppPreferences.MAX_ALLOWED_DELAY_SECONDS)
        val maxDelay = (this[Keys.MAX_DELAY_SECONDS] ?: AppPreferences.DEFAULT_MAX_DELAY_SECONDS)
            .coerceIn(minDelay, AppPreferences.MAX_ALLOWED_DELAY_SECONDS)
        return AppPreferences(
            isScheduleActive = this[Keys.IS_SCHEDULE_ACTIVE] ?: false,
            scheduleMode = ScheduleMode.fromWire(this[Keys.SCHEDULE_MODE] ?: ScheduleMode.INTERVAL.name),
            intervalHours = (this[Keys.INTERVAL_HOURS] ?: AppPreferences.DEFAULT_INTERVAL_HOURS).coerceIn(1, 23),
            fixedTimeHour = (this[Keys.FIXED_TIME_HOUR] ?: AppPreferences.DEFAULT_FIXED_HOUR).coerceIn(0, 23),
            fixedTimeMinute = (this[Keys.FIXED_TIME_MINUTE] ?: AppPreferences.DEFAULT_FIXED_MINUTE).coerceIn(0, 59),
            alarmClockMode = this[Keys.ALARM_CLOCK_MODE] ?: true,
            nextScheduledEpochMs = this[Keys.NEXT_SCHEDULED_EPOCH_MS] ?: 0L,
            lastCompletedRunEpochMs = this[Keys.LAST_COMPLETED_RUN_EPOCH_MS] ?: 0L,
            retryEpochDay = this[Keys.RETRY_EPOCH_DAY] ?: 0L,
            retryCountToday = (this[Keys.RETRY_COUNT_TODAY] ?: 0).coerceIn(0, 3),
            chatPriorityOrder = ChatPriorityOrder.fromWire(
                this[Keys.CHAT_PRIORITY_ORDER] ?: ChatPriorityOrder.MIXED.name,
            ),
            autoDisableAfterThreeMisses = this[Keys.AUTO_DISABLE_AFTER_THREE_MISSES] ?: true,
            minDelaySeconds = minDelay,
            maxDelaySeconds = maxDelay,
            sessionValid = this[Keys.SESSION_VALID] ?: false,
            sessionIssueState = SessionIssueState.fromWire(
                this[Keys.SESSION_ISSUE_STATE] ?: SessionIssueState.NONE.name,
            ),
            lockedUserAgent = this[Keys.LOCKED_USER_AGENT]
                ?.takeIf { it.isNotBlank() }
                ?: AppPreferences.DEFAULT_DESKTOP_USER_AGENT,
            lastLoginEpochMs = this[Keys.LAST_LOGIN_EPOCH_MS] ?: 0L,
            loggedInUsername = this[Keys.LOGGED_IN_USERNAME].orEmpty(),
            loggedInDisplayName = this[Keys.LOGGED_IN_DISPLAY_NAME].orEmpty(),
        )
    }

    private object Keys {
        val IS_SCHEDULE_ACTIVE = booleanPreferencesKey("is_schedule_active")
        val SCHEDULE_MODE = stringPreferencesKey("schedule_mode")
        val INTERVAL_HOURS = intPreferencesKey("interval_hours")
        val FIXED_TIME_HOUR = intPreferencesKey("fixed_time_hour")
        val FIXED_TIME_MINUTE = intPreferencesKey("fixed_time_minute")
        val ALARM_CLOCK_MODE = booleanPreferencesKey("alarm_clock_mode")
        val NEXT_SCHEDULED_EPOCH_MS = longPreferencesKey("next_scheduled_epoch_ms")
        val LAST_COMPLETED_RUN_EPOCH_MS = longPreferencesKey("last_completed_run_epoch_ms")
        val RETRY_EPOCH_DAY = longPreferencesKey("retry_epoch_day")
        val RETRY_COUNT_TODAY = intPreferencesKey("retry_count_today")
        val CHAT_PRIORITY_ORDER = stringPreferencesKey("chat_priority_order")
        val AUTO_DISABLE_AFTER_THREE_MISSES = booleanPreferencesKey("auto_disable_after_three_misses")
        val MIN_DELAY_SECONDS = intPreferencesKey("min_delay_seconds")
        val MAX_DELAY_SECONDS = intPreferencesKey("max_delay_seconds")
        val SESSION_VALID = booleanPreferencesKey("session_valid")
        val SESSION_ISSUE_STATE = stringPreferencesKey("session_issue_state")
        val LOCKED_USER_AGENT = stringPreferencesKey("locked_user_agent")
        val LAST_LOGIN_EPOCH_MS = longPreferencesKey("last_login_epoch_ms")
        val LOGGED_IN_USERNAME = stringPreferencesKey("logged_in_username")
        val LOGGED_IN_DISPLAY_NAME = stringPreferencesKey("logged_in_display_name")
    }
}
