package id.streakwick.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.streakwick.app.data.domain.ScheduleMode
import id.streakwick.app.data.preferences.AppPreferences
import id.streakwick.app.data.preferences.AppPreferencesDataSource
import id.streakwick.app.data.repository.MessagePoolRepository
import id.streakwick.app.data.repository.SessionRepository
import id.streakwick.app.scheduler.AlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class SettingsUiState(
    val prefs: AppPreferences = AppPreferences(),
    val activeMessageCount: Int = 0,
    val snackbarMessage: String? = null,
)

class SettingsViewModel(
    private val preferencesDataSource: AppPreferencesDataSource,
    private val sessionRepository: SessionRepository,
    private val messagePoolRepository: MessagePoolRepository,
    private val alarmScheduler: AlarmScheduler,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                messagePoolRepository.observeAll(),
            ) { prefs, messages ->
                _uiState.value.copy(
                    prefs = prefs,
                    activeMessageCount = messages.count { it.isEnabled },
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun setScheduleActive(active: Boolean) {
        viewModelScope.launch {
            preferencesDataSource.setScheduleActive(active)
            if (active) {
                alarmScheduler.scheduleNextRegular()
            } else {
                alarmScheduler.cancelAll()
            }
        }
    }

    fun setScheduleMode(mode: ScheduleMode) {
        viewModelScope.launch {
            val current = _uiState.value.prefs
            preferencesDataSource.updateScheduleConfig(
                mode = mode,
                intervalHours = current.intervalHours,
                fixedTimeHour = current.fixedTimeHour,
                fixedTimeMinute = current.fixedTimeMinute,
                alarmClockMode = current.alarmClockMode,
            )
            if (current.isScheduleActive) {
                alarmScheduler.scheduleNextRegular()
            }
        }
    }

    fun setIntervalHours(hours: Int) {
        viewModelScope.launch {
            val current = _uiState.value.prefs
            preferencesDataSource.updateScheduleConfig(
                mode = current.scheduleMode,
                intervalHours = hours,
                fixedTimeHour = current.fixedTimeHour,
                fixedTimeMinute = current.fixedTimeMinute,
                alarmClockMode = current.alarmClockMode,
            )
            if (current.isScheduleActive) {
                alarmScheduler.scheduleNextRegular()
            }
        }
    }

    fun setFixedTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = _uiState.value.prefs
            preferencesDataSource.updateScheduleConfig(
                mode = ScheduleMode.FIXED_TIME,
                intervalHours = current.intervalHours,
                fixedTimeHour = hour,
                fixedTimeMinute = minute,
                alarmClockMode = current.alarmClockMode,
            )
            if (current.isScheduleActive) {
                alarmScheduler.scheduleNextRegular()
            }
        }
    }

    fun setAlarmClockMode(enabled: Boolean) {
        viewModelScope.launch {
            val current = _uiState.value.prefs
            preferencesDataSource.updateScheduleConfig(
                mode = current.scheduleMode,
                intervalHours = current.intervalHours,
                fixedTimeHour = current.fixedTimeHour,
                fixedTimeMinute = current.fixedTimeMinute,
                alarmClockMode = enabled,
            )
            if (current.isScheduleActive) {
                alarmScheduler.resyncActiveSchedule()
            }
        }
    }

    fun setDelayRangeSeconds(minSec: Int, maxSec: Int) {
        viewModelScope.launch {
            preferencesDataSource.setDelayRangeSeconds(minSec, maxSec)
        }
    }

    fun setAutoDisableAfterThreeMisses(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataSource.setAutoDisableAfterThreeMisses(enabled)
        }
    }

    fun logoutAndClearSession() {
        viewModelScope.launch {
            sessionRepository.clearSessionAndDisableSchedule(
                onScheduleDisabled = { alarmScheduler.cancelAll() },
            )
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "Sesi TikTok dihapus dan jadwal dimatikan.",
            )
        }
    }

    fun clearSnackbar() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }
}
