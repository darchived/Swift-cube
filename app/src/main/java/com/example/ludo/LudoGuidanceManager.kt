package com.example.ludo

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID

data class LudoMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val tag: String = "ludo",
)

data class LudoGuidanceUiState(
    val activeMessage: LudoMessage? = null,
    val pendingCount: Int = 0,
    val isSpeaking: Boolean = false,
    val isMuted: Boolean = false,
    val isTtsReady: Boolean = false,
)

/**
 * Sequential voice-guidance controller for Ludo, the in-lesson coach.
 *
 * Contract:
 * - Displays AT MOST ONE message at a time.
 * - Reads the active message aloud with Android [TextToSpeech].
 * - Waits for speech completion ([onUtteranceCompleted] / [onUtteranceError]) before dismissing
 *   the current message and advancing to the next queued message.
 * - Deduplicates identical consecutive or already-queued messages.
 * - Cleanly supports mute, replay, skip, dismiss, cancel/clear, navigation away, and re-entry.
 * - Falls back gracefully when TTS is unavailable (e.g., headless devices / Robolectric) via
 *   an optional [fallbackScheduler] callback so unit tests can control progression deterministically.
 */
class LudoGuidanceController(
    private val speakAction: (message: LudoMessage, onDone: () -> Unit, onError: () -> Unit) -> Boolean,
    private val stopSpeechAction: () -> Unit = {},
    private val shutdownAction: () -> Unit = {},
    private val fallbackScheduler: ((delayMs: Long, action: () -> Unit) -> (() -> Unit))? = null,
) {
    private val queue = ArrayDeque<LudoMessage>()
    private var lastShownText: String? = null
    private var cancelFallback: (() -> Unit)? = null
    private var isDisposed: Boolean = false

    private val _state = MutableStateFlow(LudoGuidanceUiState())
    val state: StateFlow<LudoGuidanceUiState> = _state.asStateFlow()

    fun setTtsReady(ready: Boolean) {
        _state.update { it.copy(isTtsReady = ready) }
    }

    /**
     * Enqueues a message for sequential presentation and speech.
     * Identical text matching the currently displayed message or already queued is skipped.
     */
    @Synchronized
    fun enqueue(text: String, tag: String = "ludo") {
        if (isDisposed) return
        val normalized = text.trim()
        if (normalized.isEmpty()) return

        val current = _state.value.activeMessage
        if (current?.text == normalized) return
        if (queue.any { it.text == normalized }) return

        queue.addLast(LudoMessage(text = normalized, tag = tag))
        syncPendingCount()
        if (current == null) {
            showNextLocked()
        }
    }

    /**
     * Clears any queued messages and immediately displays/speaks [text], cancelling prior speech.
     */
    @Synchronized
    fun replaceAndSpeak(text: String, tag: String = "ludo") {
        if (isDisposed) return
        val normalized = text.trim()
        if (normalized.isEmpty()) return
        if (_state.value.activeMessage?.text == normalized && queue.isEmpty()) return
        cancelCurrentInternalLocked()
        queue.clear()
        queue.addLast(LudoMessage(text = normalized, tag = tag))
        showNextLocked()
    }

    /**
     * Signals that the active utterance finished speaking naturally.
     * Only advances if [utteranceId] matches the currently active message.
     */
    @Synchronized
    fun onUtteranceCompleted(utteranceId: String) {
        if (isDisposed) return
        val current = _state.value.activeMessage ?: return
        if (current.id != utteranceId) return
        cancelFallback?.invoke()
        cancelFallback = null
        showNextLocked()
    }

    @Synchronized
    fun onUtteranceError(utteranceId: String) {
        onUtteranceCompleted(utteranceId)
    }

    @Synchronized
    fun toggleMuted() {
        val nextMuted = !_state.value.isMuted
        _state.update { it.copy(isMuted = nextMuted) }
        if (nextMuted) {
            stopSpeechAction()
            _state.update { it.copy(isSpeaking = false) }
            // Keep message visible without blocking queue indefinitely when muted.
            val current = _state.value.activeMessage
            if (current != null) {
                scheduleFallbackLocked(current.id, computeReadingDelayMs(current.text))
            }
        } else {
            cancelFallback?.invoke()
            cancelFallback = null
            _state.value.activeMessage?.let { active ->
                startSpeakingLocked(active)
            }
        }
    }

    @Synchronized
    fun replayCurrent() {
        if (isDisposed) return
        val active = _state.value.activeMessage ?: return
        cancelFallback?.invoke()
        cancelFallback = null
        stopSpeechAction()
        startSpeakingLocked(active)
    }

    @Synchronized
    fun skipCurrent() {
        if (isDisposed) return
        cancelCurrentInternalLocked()
        showNextLocked()
    }

    @Synchronized
    fun dismissAndClear() {
        stopAndClear()
    }

    @Synchronized
    fun stopAndClear() {
        cancelCurrentInternalLocked()
        queue.clear()
        lastShownText = null
        _state.update {
            it.copy(
                activeMessage = null,
                pendingCount = 0,
                isSpeaking = false,
            )
        }
    }

    @Synchronized
    fun dispose() {
        if (isDisposed) return
        isDisposed = true
        stopAndClear()
        shutdownAction()
    }

    private fun cancelCurrentInternalLocked() {
        cancelFallback?.invoke()
        cancelFallback = null
        stopSpeechAction()
        _state.update { it.copy(isSpeaking = false) }
    }

    private fun showNextLocked() {
        val next = queue.pollFirst()
        if (next == null) {
            _state.update {
                it.copy(
                    activeMessage = null,
                    pendingCount = 0,
                    isSpeaking = false,
                )
            }
            return
        }
        lastShownText = next.text
        _state.update {
            it.copy(
                activeMessage = next,
                pendingCount = queue.size,
                isSpeaking = false,
            )
        }
        startSpeakingLocked(next)
    }

    private fun startSpeakingLocked(message: LudoMessage) {
        if (_state.value.isMuted) {
            _state.update { it.copy(isSpeaking = false) }
            scheduleFallbackLocked(message.id, computeReadingDelayMs(message.text))
            return
        }
        val started = runCatching {
            speakAction(
                message,
                { onUtteranceCompleted(message.id) },
                { onUtteranceError(message.id) },
            )
        }.getOrDefault(false)
        if (started) {
            _state.update { it.copy(isSpeaking = true) }
        } else {
            _state.update { it.copy(isSpeaking = false) }
            scheduleFallbackLocked(message.id, computeReadingDelayMs(message.text))
        }
    }

    private fun scheduleFallbackLocked(utteranceId: String, delayMs: Long) {
        cancelFallback?.invoke()
        cancelFallback = fallbackScheduler?.invoke(delayMs) {
            onUtteranceCompleted(utteranceId)
        }
    }

    private fun syncPendingCount() {
        _state.update { it.copy(pendingCount = queue.size) }
    }

    private fun computeReadingDelayMs(text: String): Long {
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }.coerceAtLeast(3)
        return (words * 280L).coerceIn(2200L, 6500L)
    }
}

/**
 * Android [TextToSpeech]-backed host for [LudoGuidanceController].
 * Safe to create in Compose and shut down inside `DisposableEffect`.
 */
class LudoGuidanceManager(context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsInitialized = false
    private val appContext = context.applicationContext

    val controller: LudoGuidanceController = LudoGuidanceController(
        speakAction = { message, _, _ ->
            val engine = tts
            if (engine != null && ttsInitialized) {
                val result = engine.speak(
                    message.text,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    message.id,
                )
                result == TextToSpeech.SUCCESS
            } else {
                false
            }
        },
        stopSpeechAction = {
            runCatching { tts?.stop() }
        },
        shutdownAction = {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
            ttsInitialized = false
        },
        fallbackScheduler = { delayMs, action ->
            val runnable = Runnable { action() }
            mainHandler.postDelayed(runnable, delayMs)
            val cancel: () -> Unit = { mainHandler.removeCallbacks(runnable) }
            cancel
        },
    )

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                mainHandler.post {
                    val ready = status == TextToSpeech.SUCCESS
                    if (ready) {
                        runCatching { tts?.language = Locale.US }
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit

                            override fun onDone(utteranceId: String?) {
                                if (utteranceId != null) {
                                    mainHandler.post {
                                        controller.onUtteranceCompleted(utteranceId)
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                if (utteranceId != null) {
                                    mainHandler.post {
                                        controller.onUtteranceError(utteranceId)
                                    }
                                }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                if (utteranceId != null) {
                                    mainHandler.post {
                                        controller.onUtteranceError(utteranceId)
                                    }
                                }
                            }
                        })
                    }
                    ttsInitialized = ready
                    controller.setTtsReady(ready)
                }
            }
        }.onFailure {
            ttsInitialized = false
            controller.setTtsReady(false)
        }
    }

    val state: StateFlow<LudoGuidanceUiState> = controller.state

    fun enqueue(text: String, tag: String = "ludo") = controller.enqueue(text, tag)
    fun replaceAndSpeak(text: String, tag: String = "ludo") = controller.replaceAndSpeak(text, tag)
    fun toggleMuted() = controller.toggleMuted()
    fun replayCurrent() = controller.replayCurrent()
    fun skipCurrent() = controller.skipCurrent()
    fun stopAndClear() = controller.stopAndClear()
    fun dispose() = controller.dispose()
}
