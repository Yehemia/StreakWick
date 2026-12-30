package id.streakwick.app.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

sealed interface LiveRunState {
    data object Idle : LiveRunState

    data class Running(
        val currentIndex: Int,
        val totalTargets: Int,
        val currentTargetLabel: String,
        val sentCount: Int,
        val failedCount: Int,
        val stopping: Boolean = false,
    ) : LiveRunState
}

/**
 * In-memory atomic mutex + live progress state for StreakForegroundService (AC-07, TDD 3.3).
 */
class RunStateHolder {
    private val runningMutex = AtomicBoolean(false)
    private val stopRequested = AtomicBoolean(false)

    private val _state = MutableStateFlow<LiveRunState>(LiveRunState.Idle)
    val state: StateFlow<LiveRunState> = _state.asStateFlow()

    fun tryAcquire(): Boolean {
        if (!runningMutex.compareAndSet(false, true)) {
            return false
        }
        stopRequested.set(false)
        return true
    }

    fun isRunning(): Boolean = runningMutex.get()

    fun isStopRequested(): Boolean = stopRequested.get()

    fun requestStop() {
        stopRequested.set(true)
        val current = _state.value
        if (current is LiveRunState.Running) {
            _state.value = current.copy(stopping = true)
        }
    }

    fun updateProgress(
        currentIndex: Int,
        totalTargets: Int,
        currentTargetLabel: String,
        sentCount: Int,
        failedCount: Int,
    ) {
        if (!runningMutex.get()) return
        _state.value = LiveRunState.Running(
            currentIndex = currentIndex,
            totalTargets = totalTargets,
            currentTargetLabel = currentTargetLabel,
            sentCount = sentCount,
            failedCount = failedCount,
            stopping = stopRequested.get(),
        )
    }

    fun release() {
        stopRequested.set(false)
        _state.value = LiveRunState.Idle
        runningMutex.set(false)
    }

    fun forceRelease() {
        release()
    }
}
