package id.streakwick.app.ui.screens.targets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.streakwick.app.data.backup.BackupFormatException
import id.streakwick.app.data.backup.BackupImportMode
import id.streakwick.app.data.db.entity.TargetEntity
import id.streakwick.app.data.domain.ChatPriorityOrder
import id.streakwick.app.data.domain.MessageMode
import id.streakwick.app.data.domain.TargetPrioritySorter
import id.streakwick.app.data.domain.TargetType
import id.streakwick.app.data.preferences.AppPreferencesDataSource
import id.streakwick.app.data.repository.TargetMutationResult
import id.streakwick.app.data.repository.TargetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class TargetsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val targets: List<TargetEntity> = emptyList(),
    val priorityOrder: ChatPriorityOrder = ChatPriorityOrder.MIXED,
    val snackbarMessage: String? = null,
    val sheetError: String? = null,
    val pendingImportJson: String? = null,
) {
    val activeCount: Int get() = targets.count { it.isEnabled }
    val friendCount: Int get() = targets.count { TargetType.fromWire(it.type) == TargetType.DM }
    val groupCount: Int get() = targets.count { TargetType.fromWire(it.type) == TargetType.GROUP }
}

class TargetsViewModel(
    private val targetRepository: TargetRepository,
    private val preferencesDataSource: AppPreferencesDataSource,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TargetsUiState())
    val uiState: StateFlow<TargetsUiState> = _uiState.asStateFlow()

    init {
        observeTargets()
    }

    fun observeTargets() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            combine(
                targetRepository.observeAll(),
                preferencesDataSource.preferencesFlow,
            ) { targets, prefs ->
                val sorted = TargetPrioritySorter.sort(targets, prefs.chatPriorityOrder)
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = null,
                    targets = sorted,
                    priorityOrder = prefs.chatPriorityOrder,
                )
            }
                .catch {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Daftar target tidak terbaca. Coba muat ulang.",
                    )
                }
                .collect { state ->
                    _uiState.value = state
                }
        }
    }

    fun setPriorityOrder(order: ChatPriorityOrder) {
        viewModelScope.launch {
            preferencesDataSource.setChatPriorityOrder(order)
        }
    }

    fun setTargetEnabled(targetId: String, enabled: Boolean) {
        viewModelScope.launch {
            targetRepository.setEnabled(targetId, enabled)
        }
    }

    fun saveTarget(
        existing: TargetEntity?,
        type: TargetType,
        rawUsername: String,
        rawDisplayName: String,
        messageMode: MessageMode,
        rawCustomMessage: String?,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = if (existing == null) {
                targetRepository.addTarget(
                    type = type,
                    rawUsername = rawUsername,
                    rawDisplayName = rawDisplayName,
                    messageMode = messageMode,
                    rawCustomMessage = rawCustomMessage,
                )
            } else {
                targetRepository.updateTarget(
                    existingTarget = existing,
                    type = type,
                    rawUsername = rawUsername,
                    rawDisplayName = rawDisplayName,
                    messageMode = messageMode,
                    rawCustomMessage = rawCustomMessage,
                )
            }

            when (result) {
                is TargetMutationResult.Success -> {
                    _uiState.value = _uiState.value.copy(sheetError = null)
                    onSuccess()
                }
                TargetMutationResult.InvalidUsername -> {
                    _uiState.value = _uiState.value.copy(
                        sheetError = "Username hanya boleh huruf, angka, titik, dan garis bawah.",
                    )
                }
                TargetMutationResult.InvalidGroupName -> {
                    _uiState.value = _uiState.value.copy(
                        sheetError = "Nama grup tidak boleh kosong.",
                    )
                }
                TargetMutationResult.InvalidCustomMessage -> {
                    _uiState.value = _uiState.value.copy(
                        sheetError = "Pesan khusus wajib diisi (maks 280 karakter).",
                    )
                }
                TargetMutationResult.DuplicateTarget -> {
                    _uiState.value = _uiState.value.copy(
                        sheetError = "Target ini sudah ada di daftar.",
                    )
                }
                TargetMutationResult.LimitReached -> {
                    _uiState.value = _uiState.value.copy(
                        sheetError = "Batas maksimum 50 target sudah tercapai.",
                    )
                }
            }
        }
    }

    fun deleteTarget(target: TargetEntity) {
        viewModelScope.launch {
            targetRepository.deleteTarget(target.id)
        }
    }

    fun clearSheetError() {
        _uiState.value = _uiState.value.copy(sheetError = null)
    }

    suspend fun exportBackupJson(): String = targetRepository.exportBackupJson()

    fun onImportFileRead(rawJson: String) {
        _uiState.value = _uiState.value.copy(pendingImportJson = rawJson)
    }

    fun cancelPendingImport() {
        _uiState.value = _uiState.value.copy(pendingImportJson = null)
    }

    fun confirmImport(mode: BackupImportMode) {
        val rawJson = _uiState.value.pendingImportJson ?: return
        _uiState.value = _uiState.value.copy(pendingImportJson = null)
        viewModelScope.launch {
            try {
                val plan = targetRepository.importBackupJson(rawJson, mode)
                val summary = if (plan.skippedDuplicateCount > 0) {
                    "${plan.importedTargetCount} target diimpor, ${plan.skippedDuplicateCount} dilewati karena sudah ada."
                } else {
                    "${plan.importedTargetCount} target diimpor."
                }
                _uiState.value = _uiState.value.copy(snackbarMessage = summary)
            } catch (_: BackupFormatException) {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = "File ini bukan cadangan StreakWick yang valid.",
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = "Gagal membaca file cadangan.",
                )
            }
        }
    }

    fun showMessage(message: String) {
        _uiState.value = _uiState.value.copy(snackbarMessage = message)
    }

    fun clearSnackbar() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }
}
