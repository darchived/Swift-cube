package com.example.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

data class AssistantUiState(
    val messages: List<AssistantMessage> = emptyList(),
    val isResponding: Boolean = false,
    val providerModeLabel: String = "",
    val isCloudConnected: Boolean = false,
    val suggestedTopics: List<String> = emptyList(),
)

class AssistantViewModel(
    private val historyRepository: AssistantHistoryRepository,
    private val provider: AssistantProvider = OfflineSpeedcubingAssistantProvider(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            providerModeLabel = provider.modeLabel,
            isCloudConnected = provider.isCloudConnected,
            suggestedTopics = (provider as? OfflineSpeedcubingAssistantProvider)?.suggestedTopics.orEmpty(),
        ),
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = historyRepository.messages.first()
            _uiState.value = _uiState.value.copy(messages = saved)
        }
    }

    fun sendMessage(prompt: String, context: AssistantContextSnapshot) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _uiState.value.isResponding) return

        val now = System.currentTimeMillis()
        val userMsg = AssistantMessage(
            id = UUID.randomUUID().toString(),
            role = AssistantRole.USER,
            text = trimmed,
            timestampMs = now,
            isOfflineReply = false,
        )
        val afterUser = _uiState.value.messages + userMsg
        _uiState.value = _uiState.value.copy(messages = afterUser, isResponding = true)

        viewModelScope.launch {
            val reply = provider.respond(trimmed, context)
            val botMsg = AssistantMessage(
                id = UUID.randomUUID().toString(),
                role = AssistantRole.ASSISTANT,
                text = reply.text,
                timestampMs = System.currentTimeMillis(),
                actions = reply.actions,
                isOfflineReply = reply.isOfflineReply,
            )
            val updated = afterUser + botMsg
            _uiState.value = _uiState.value.copy(messages = updated, isResponding = false)
            historyRepository.saveMessages(updated)
        }
    }

    fun clearConversation() {
        _uiState.value = _uiState.value.copy(messages = emptyList())
        viewModelScope.launch {
            historyRepository.clear()
        }
    }

    class Factory(
        private val historyRepository: AssistantHistoryRepository,
        private val provider: AssistantProvider = OfflineSpeedcubingAssistantProvider(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AssistantViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return AssistantViewModel(historyRepository, provider) as T
        }
    }
}
