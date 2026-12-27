package com.example.cameratimer

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.ArrayDeque
import java.util.Locale

/**
 * Pure, testable sequential voice queue that enforces:
 * - At most one spoken instruction at a time (never overlapping).
 * - Deduplication of consecutive identical or already-queued cues.
 * - Immediate cancellation/replacement for outdated warnings (e.g. "8 seconds left").
 * - Respects mute/disabled state cleanly without queueing stale warnings.
 */
class AutoTrackVoiceQueue(
    private val speakAction: (utteranceId: String, text: String) -> Boolean,
    private val stopAction: () -> Unit = {},
    private val shutdownAction: () -> Unit = {},
) {
    private data class QueuedCue(val id: String, val text: String)

    private val queue = ArrayDeque<QueuedCue>()
    private var activeCue: QueuedCue? = null
    private var isEnabled: Boolean = true
    private var isDisposed: Boolean = false
    private var sequence: Long = 0L

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        if (isEnabled == enabled) return
        isEnabled = enabled
        if (!enabled) {
            clear()
        }
    }

    @Synchronized
    fun enqueue(text: String) {
        if (isDisposed || !isEnabled) return
        val normalized = text.trim()
        if (normalized.isEmpty()) return
        if (activeCue?.text == normalized || queue.any { it.text == normalized }) return
        queue.addLast(QueuedCue(id = nextId(), text = normalized))
        if (activeCue == null) {
            drainNextLocked()
        }
    }

    @Synchronized
    fun replaceAndSpeak(text: String) {
        if (isDisposed || !isEnabled) return
        val normalized = text.trim()
        if (normalized.isEmpty()) return
        if (activeCue?.text == normalized && queue.isEmpty()) return
        queue.clear()
        activeCue = null
        stopAction()
        queue.addLast(QueuedCue(id = nextId(), text = normalized))
        drainNextLocked()
    }

    @Synchronized
    fun onUtteranceDone(utteranceId: String) {
        if (isDisposed) return
        if (activeCue?.id != utteranceId) return
        activeCue = null
        drainNextLocked()
    }

    @Synchronized
    fun clear() {
        queue.clear()
        activeCue = null
        stopAction()
    }

    @Synchronized
    fun dispose() {
        if (isDisposed) return
        isDisposed = true
        queue.clear()
        activeCue = null
        stopAction()
        shutdownAction()
    }

    @Synchronized
    fun activeText(): String? = activeCue?.text

    @Synchronized
    fun pendingCount(): Int = queue.size

    private fun nextId(): String {
        sequence += 1L
        return "autotrack_cue_$sequence"
    }

    private fun drainNextLocked() {
        if (!isEnabled || isDisposed || activeCue != null) return
        val next = queue.pollFirst() ?: return
        activeCue = next
        val started = runCatching { speakAction(next.id, next.text) }.getOrDefault(false)
        if (!started) {
            activeCue = null
        }
    }
}

/**
 * Android [TextToSpeech]-backed sequential voice controller for Auto Track inspection
 * and state cues. Releases all TTS resources cleanly on [dispose].
 */
class AutoTrackVoiceController(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var ready: Boolean = false
    private var tts: TextToSpeech? = null
    private var pendingReadyCue: String? = null

    private val queue = AutoTrackVoiceQueue(
        speakAction = { id, text ->
            val engine = tts
            if (!ready || engine == null) {
                pendingReadyCue = text
                false
            } else {
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS
            }
        },
        stopAction = { runCatching { tts?.stop() } },
        shutdownAction = {
            runCatching { tts?.shutdown() }
            tts = null
            ready = false
            pendingReadyCue = null
        },
    )

    init {
        runCatching {
            val instance = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        tts?.language = Locale.US
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit
                            override fun onDone(utteranceId: String?) {
                                if (utteranceId != null) queue.onUtteranceDone(utteranceId)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                if (utteranceId != null) queue.onUtteranceDone(utteranceId)
                            }
                            override fun onError(utteranceId: String?, errorCode: Int) {
                                if (utteranceId != null) queue.onUtteranceDone(utteranceId)
                            }
                        })
                    }
                    ready = true
                    val waiting = pendingReadyCue
                    pendingReadyCue = null
                    if (!waiting.isNullOrBlank()) {
                        queue.replaceAndSpeak(waiting)
                    }
                }
            }
            tts = instance
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (!enabled) pendingReadyCue = null
        queue.setEnabled(enabled)
    }

    fun speakPriority(text: String) {
        queue.replaceAndSpeak(text)
    }

    fun enqueue(text: String) {
        queue.enqueue(text)
    }

    fun clear() {
        pendingReadyCue = null
        queue.clear()
    }

    fun dispose() {
        queue.dispose()
    }
}
