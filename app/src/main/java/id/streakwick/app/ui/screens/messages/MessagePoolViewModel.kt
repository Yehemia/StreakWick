package id.streakwick.app.ui.screens.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.streakwick.app.data.db.entity.MessageTemplateEntity
import id.streakwick.app.data.repository.MessagePoolRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class MessagePoolUiState(
    val isLoading: Boolean = true,
    val items: List<MessageTemplateEntity> = emptyList(),
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
) {
    val activeCount: Int get() = items.count { it.isEnabled }
}

class MessagePoolViewModel(
    private val messagePoolRepository: MessagePoolRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MessagePoolUiState())
    val uiState: StateFlow<MessagePoolUiState> = _uiState.asStateFlow()

    init {
        loadMessages()
    }

    fun loadMessages() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            try {
                messagePoolRepository.ensureSeeded()
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Daftar variasi pesan gagal dimuat.",
                )
                return@launch
            }
            messagePoolRepository.observeAll()
                .catch {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Daftar variasi pesan gagal dibaca.",
                    )
                }
                .collect { list ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        items = list,
                        errorMessage = null,
                    )
                }
        }
    }

    fun addMessage(content: String) {
        viewModelScope.launch {
            val saved = messagePoolRepository.addCustomMessage(content)
            _uiState.value = _uiState.value.copy(
                feedbackMessage = if (saved) null else "Isi variasi tidak boleh kosong (maks 280 karakter).",
            )
        }
    }

    fun updateMessage(item: MessageTemplateEntity, content: String) {
        viewModelScope.launch {
            val updated = messagePoolRepository.updateMessageContent(item, content)
            _uiState.value = _uiState.value.copy(
                feedbackMessage = if (updated) null else "Isi variasi tidak boleh kosong (maks 280 karakter).",
            )
        }
    }

    fun setEnabled(item: MessageTemplateEntity, enabled: Boolean) {
        viewModelScope.launch {
            val ok = messagePoolRepository.setEnabled(item, enabled)
            if (!ok) {
                _uiState.value = _uiState.value.copy(
                    feedbackMessage = "Minimal satu variasi harus aktif.",
                )
            }
        }
    }

    fun deleteMessage(item: MessageTemplateEntity) {
        viewModelScope.launch {
            val ok = messagePoolRepository.deleteMessage(item)
            if (!ok) {
                _uiState.value = _uiState.value.copy(
                    feedbackMessage = "Minimal satu variasi harus aktif.",
                )
            }
        }
    }

    fun restoreDefaults() {
        viewModelScope.launch {
            messagePoolRepository.restoreBuiltInDefaults()
            _uiState.value = _uiState.value.copy(
                feedbackMessage = "50 pesan bawaan dikembalikan. Variasi buatanmu tetap aman.",
            )
        }
    }

    fun clearFeedback() {
        _uiState.value = _uiState.value.copy(feedbackMessage = null)
    }
}
