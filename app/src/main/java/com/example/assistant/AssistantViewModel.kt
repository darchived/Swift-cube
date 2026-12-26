package com.example.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudAssistantUsage
import com.example.cloud.CloudSyncKeys
import com.example.cloud.SwiftCubeCloudRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

data class AssistantUiState(
    val messages: List<AssistantMessage> = emptyList(),
    val isResponding: Boolean = false,
    val streamingText: String = "",
    val providerModeLabel: String = "",
    val isCloudConnected: Boolean = false,
    val activeModelTag: String = "offline",
    val fallbackNotice: String? = null,
    val lastUserPrompt: String? = null,
    val dailyUsed: Long? = null,
    val dailyLimit: Long = CloudAssistantUsage.DEFAULT_DAILY_AI_LIMIT,
    val suggestedTopics: List<String> = emptyList(),
)

class AssistantViewModel(
    private val historyRepository: AssistantHistoryRepository,
    private val provider: AssistantProvider = OfflineSpeedcubingAssistantProvider(),
    private val cloudRepository: SwiftCubeCloudRepository? = null,
) : ViewModel() {

    private var activeUserId: String? = null
    private var cloudObserverJob: Job? = null
    private var offlineOnlyMode: Boolean = false
    private val offlineFallback = OfflineSpeedcubingAssistantProvider()

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            providerModeLabel = provider.modeLabel,
            isCloudConnected = provider.isCloudConnected,
            activeModelTag = if (provider.isCloudConnected) "gemini" else "offline",
            suggestedTopics = when (provider) {
                is FirebaseAiAssistantProvider -> provider.suggestedTopics
                is OfflineSpeedcubingAssistantProvider -> provider.suggestedTopics
                else -> emptyList()
            },
        ),
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = historyRepository.messages.first()
            if (_uiState.value.messages.isEmpty() && saved.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(messages = saved)
            }
        }
    }

    fun setOfflineOnlyMode(offlineOnly: Boolean) {
        if (offlineOnlyMode == offlineOnly) return
        offlineOnlyMode = offlineOnly
        _uiState.value = _uiState.value.copy(
            providerModeLabel = if (offlineOnly) {
                "Offline-Only Mode (set in Settings → Privacy)"
            } else {
                provider.modeLabel
            },
            activeModelTag = if (offlineOnly) "offline" else if (provider.isCloudConnected) "gemini" else "offline",
        )
    }

    /**
     * Attaches or detaches Firestore conversation sync when the authenticated user changes.
     */
    fun bindAuthenticatedUser(uid: String?) {
        if (activeUserId == uid) return
        activeUserId = uid
        cloudObserverJob?.cancel()
        cloudObserverJob = null

        val repo = cloudRepository ?: return
        if (uid.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(dailyUsed = null)
            return
        }

        cloudObserverJob = viewModelScope.launch {
            repo.getDailyAiUsage(CloudSyncKeys.utcDateKey()).onSuccess { usage ->
                _uiState.value = _uiState.value.copy(
                    dailyUsed = usage.requestCount,
                    dailyLimit = usage.maxDailyLimit,
                )
            }
            repo.observeAssistantMessages(120L)
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { remoteMessages ->
                    if (remoteMessages.isNotEmpty() && !_uiState.value.isResponding) {
                        _uiState.value = _uiState.value.copy(messages = remoteMessages)
                        historyRepository.saveMessages(remoteMessages)
                    }
                }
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
        _uiState.value = _uiState.value.copy(
            messages = afterUser,
            isResponding = true,
            streamingText = "",
            fallbackNotice = null,
            lastUserPrompt = trimmed,
        )

        viewModelScope.launch {
            val isAuthed = !activeUserId.isNullOrBlank()
            if (isAuthed && !offlineOnlyMode) {
                cloudRepository?.saveAssistantMessage(userMsg, modelTag = "user")
            }

            if (!offlineOnlyMode && provider is FirebaseAiAssistantProvider) {
                val outcome = provider.respondStreaming(
                    prompt = trimmed,
                    context = context,
                    history = _uiState.value.messages.dropLast(1),
                    isAuthenticated = isAuthed,
                    onPartialText = { partial ->
                        _uiState.value = _uiState.value.copy(streamingText = partial)
                    },
                )
                val botMsg = AssistantMessage(
                    id = UUID.randomUUID().toString(),
                    role = AssistantRole.ASSISTANT,
                    text = outcome.reply.text,
                    timestampMs = System.currentTimeMillis(),
                    actions = outcome.reply.actions,
                    isOfflineReply = outcome.reply.isOfflineReply,
                )
                val updated = afterUser + botMsg
                _uiState.value = _uiState.value.copy(
                    messages = updated,
                    isResponding = false,
                    streamingText = "",
                    activeModelTag = outcome.modelTag,
                    fallbackNotice = outcome.fallbackReason,
                    dailyUsed = outcome.dailyUsed ?: _uiState.value.dailyUsed,
                    dailyLimit = outcome.dailyLimit,
                )
                historyRepository.saveMessages(updated)
                if (isAuthed) {
                    cloudRepository?.saveAssistantMessage(botMsg, modelTag = outcome.modelTag)
                }
            } else {
                val reply = if (offlineOnlyMode) {
                    offlineFallback.respond(trimmed, context)
                } else {
                    provider.respond(trimmed, context)
                }
                val botMsg = AssistantMessage(
                    id = UUID.randomUUID().toString(),
                    role = AssistantRole.ASSISTANT,
                    text = reply.text,
                    timestampMs = System.currentTimeMillis(),
                    actions = reply.actions,
                    isOfflineReply = reply.isOfflineReply,
                )
                val updated = afterUser + botMsg
                _uiState.value = _uiState.value.copy(
                    messages = updated,
                    isResponding = false,
                    streamingText = "",
                    activeModelTag = if (reply.isOfflineReply) "offline" else "cloud",
                )
                historyRepository.saveMessages(updated)
            }
        }
    }

    fun retryOnline(context: AssistantContextSnapshot) {
        val lastPrompt = _uiState.value.lastUserPrompt ?: return
        sendMessage(lastPrompt, context)
    }

    fun clearConversation() {
        _uiState.value = _uiState.value.copy(
            messages = emptyList(),
            streamingText = "",
            fallbackNotice = null,
            lastUserPrompt = null,
        )
        viewModelScope.launch {
            historyRepository.clear()
            if (!activeUserId.isNullOrBlank()) {
                cloudRepository?.clearAssistantMessages()
            }
        }
    }

    class Factory(
        private val historyRepository: AssistantHistoryRepository,
        private val provider: AssistantProvider = OfflineSpeedcubingAssistantProvider(),
        private val cloudRepository: SwiftCubeCloudRepository? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(AssistantViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return AssistantViewModel(historyRepository, provider, cloudRepository) as T
        }
    }
}
