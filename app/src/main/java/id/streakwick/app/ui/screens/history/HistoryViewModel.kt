package id.streakwick.app.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.streakwick.app.data.db.entity.RunLogEntity
import id.streakwick.app.data.db.entity.RunLogWithItems
import id.streakwick.app.data.domain.RunStatus
import id.streakwick.app.data.repository.RunLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

enum class HistoryFilter {
    ALL,
    HAS_FAILURE,
    OFFLINE,
}

data class HistoryUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val allLogs: List<RunLogEntity> = emptyList(),
    val filter: HistoryFilter = HistoryFilter.ALL,
) {
    val filteredLogs: List<RunLogEntity>
        get() = when (filter) {
            HistoryFilter.ALL -> allLogs
            HistoryFilter.HAS_FAILURE -> allLogs.filter { log ->
                val status = RunStatus.fromWire(log.status)
                status == RunStatus.PARTIAL ||
                    status == RunStatus.FAILED ||
                    status == RunStatus.AUTH_REQUIRED ||
                    status == RunStatus.CAPTCHA_DETECTED ||
                    status == RunStatus.TIMEOUT ||
                    log.failedCount > 0
            }
            HistoryFilter.OFFLINE -> allLogs.filter { log ->
                RunStatus.fromWire(log.status) == RunStatus.OFFLINE
            }
        }
}

class HistoryViewModel(
    private val runLogRepository: RunLogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        loadLogs()
    }

    fun loadLogs() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            runLogRepository.observeAll()
                .catch {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Riwayat pengiriman tidak terbaca.",
                    )
                }
                .collect { logs ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        allLogs = logs,
                        errorMessage = null,
                    )
                }
        }
    }

    fun setFilter(filter: HistoryFilter) {
        _uiState.value = _uiState.value.copy(filter = filter)
    }

    fun observeDetail(runLogId: Long): Flow<RunLogWithItems?> =
        runLogRepository.observeByIdWithItems(runLogId)

    companion object {
        fun readableErrorMessage(errorCode: String?, fallback: String?): String = when (errorCode) {
            "USER_NOT_FOUND" -> "Chat tidak ditemukan di inbox. Cek apakah username masih sama."
            "INPUT_NOT_FOUND" -> "Kolom pesan tidak muncul. Tampilan TikTok Web mungkin berubah."
            "TYPE_FAILED" -> "Teks tidak berhasil masuk ke kolom pesan TikTok Web."
            "SEND_UNVERIFIED" -> "Pesan dikirim tapi tidak bisa dipastikan masuk."
            "BAD_CONNECTION" -> "Koneksi sedang lambat atau tidak stabil. Coba lagi saat sinyal membaik."
            "TARGET_TIMEOUT" -> "Koneksi lambat atau halaman terlalu lama merespons."
            "CHAT_LIST_EMPTY" -> "Daftar chat tidak muncul saat membuka halaman pesan."
            "LOGIN_REQUIRED" -> "Sesi TikTok keluar. Masuk lagi dari Pengaturan."
            "CAPTCHA_DETECTED" -> "TikTok meminta verifikasi sebelum pengiriman bisa lanjut."
            "SCRIPT_ERROR" -> fallback?.takeIf { it.isNotBlank() } ?: "Terjadi kendala saat menjalankan skrip."
            else -> fallback?.takeIf { it.isNotBlank() } ?: "Pengiriman gagal tanpa detail tambahan."
        }
    }
}
