package id.streakwick.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.streakwick.app.data.db.entity.RunLogWithItems
import id.streakwick.app.data.domain.RunStatus
import id.streakwick.app.data.domain.SessionIssueState
import id.streakwick.app.data.preferences.AppPreferences
import id.streakwick.app.data.preferences.AppPreferencesDataSource
import id.streakwick.app.data.repository.RunLogRepository
import id.streakwick.app.data.repository.TargetRepository
import id.streakwick.app.engine.LiveRunState
import id.streakwick.app.engine.RunStateHolder
import id.streakwick.app.scheduler.AlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val prefs: AppPreferences = AppPreferences(),
    val enabledTargetCount: Int = 0,
    val sentTodayCount: Int = 0,
    val liveRunState: LiveRunState = LiveRunState.Idle,
    val latestRun: RunLogWithItems? = null,
) {
    val failedTargetIdsInLatestRun: List<String>
        get() {
            val latest = latestRun ?: return emptyList()
            val status = RunStatus.fromWire(latest.runLog.status)
            if (status != RunStatus.PARTIAL && status != RunStatus.FAILED) return emptyList()
            return latest.items.filter { !it.success }.map { it.targetId }.distinct()
        }

    val failedTargetLabelsInLatestRun: List<String>
        get() = latestRun?.items?.filter { !it.success }?.map { it.targetLabel }?.distinct().orEmpty()

    val allEnabledSentToday: Boolean
        get() = enabledTargetCount > 0 && sentTodayCount >= enabledTargetCount

    val needsLogin: Boolean
        get() = !prefs.sessionValid && prefs.sessionIssueState != SessionIssueState.CAPTCHA_REQUIRED
}

class HomeViewModel(
    private val preferencesDataSource: AppPreferencesDataSource,
    private val targetRepository: TargetRepository,
    private val runLogRepository: RunLogRepository,
    private val runStateHolder: RunStateHolder,
    private val alarmScheduler: AlarmScheduler,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        observeHomeData()
    }

    fun observeHomeData() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                targetRepository.observeAll(),
                runLogRepository.observeLatestWithItems(),
                runStateHolder.state,
            ) { prefs, targets, latestRun, liveState ->
                val todayEpochDay = LocalDate.now().toEpochDay()
                val enabledTargets = targets.filter { it.isEnabled }
                val sentToday = enabledTargets.count { it.lastSentLocalEpochDay == todayEpochDay }
                HomeUiState(
                    isLoading = false,
                    errorMessage = null,
                    prefs = prefs,
                    enabledTargetCount = enabledTargets.size,
                    sentTodayCount = sentToday,
                    liveRunState = liveState,
                    latestRun = latestRun,
                )
            }
                .catch {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Data jadwal tidak terbaca. Coba buka ulang aplikasi.",
                    )
                }
                .collect { state ->
                    _uiState.value = state
                }
        }
    }

    fun enableSchedule() {
        viewModelScope.launch {
            preferencesDataSource.setScheduleActive(true)
            alarmScheduler.scheduleNextRegular()
        }
    }
}
