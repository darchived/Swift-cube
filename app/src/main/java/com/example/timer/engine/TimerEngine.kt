package com.example.timer.engine

import com.example.timer.model.SolvePenalty
import com.example.timer.model.StartMode
import com.example.timer.model.TimerPhase
import com.example.timer.model.TimerSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CompletedSolveEvent(
    val rawTimeMs: Long,
    val rawTimeNanos: Long,
    val penalty: SolvePenalty,
    val scramble: String,
    val eventId: String,
)

/**
 * Pure Kotlin speedcubing timer state machine driven by a monotonic nanosecond clock.
 *
 * Valid transitions:
 * - IDLE -> READY (press down when inspection off) OR INSPECTION (release after idle when inspection on)
 * - INSPECTION -> READY (press down) -> RUNNING (release once hold delay satisfied)
 * - READY -> RUNNING (release if hold satisfied) OR back to IDLE/INSPECTION (release early)
 * - RUNNING -> STOPPED (any press/key down after min debounce guard)
 * - STOPPED -> SAVING -> IDLE (after solve persistence)
 *
 * Guards prevent double-starts, accidental double-stops, and elapsed-time drift on redraws.
 */
class TimerEngine(
    private val timeSource: TimeSource = AndroidMonotonicTimeSource(),
) {
    private val _snapshot = MutableStateFlow(TimerSnapshot())
    val snapshot: StateFlow<TimerSnapshot> = _snapshot.asStateFlow()

    var inspectionEnabled: Boolean = true
    var inspectionDurationSec: Int = 15
    var holdDelayMs: Long = 300L
    var startMode: StartMode = StartMode.HOLD_TO_START

    private var runStartNanos: Long = 0L
    private var inspectionStartNanos: Long = 0L
    private var holdStartNanos: Long = 0L
    private var lastStopNanos: Long = Long.MIN_VALUE
    private var isPointerDown: Boolean = false
    private var returnToInspectionOnEarlyRelease: Boolean = false
    private var pendingInspectionPenalty: SolvePenalty = SolvePenalty.NONE

    private val minRunBeforeStopMs: Long = 100L
    private val postStopLockoutMs: Long = 250L

    fun syncContext(eventId: String, scramble: String) {
        val current = _snapshot.value
        if (current.phase == TimerPhase.RUNNING || current.phase == TimerPhase.READY) return
        _snapshot.value = current.copy(
            activeEventId = eventId,
            activeScramble = scramble,
        )
    }

    /**
     * Called on touch ACTION_DOWN or spacebar key-down (non-repeating).
     * Returns a CompletedSolveEvent if this press stopped an active solve.
     */
    fun onPressDown(): CompletedSolveEvent? {
        if (isPointerDown) return null
        val now = timeSource.elapsedNanos()
        val current = _snapshot.value

        when (current.phase) {
            TimerPhase.RUNNING -> {
                val elapsedNanos = maxOf(0L, now - runStartNanos)
                val elapsedMs = elapsedNanos / 1_000_000L
                if (elapsedMs < minRunBeforeStopMs) {
                    return null
                }
                isPointerDown = true
                lastStopNanos = now
                val penalty = pendingInspectionPenalty
                _snapshot.value = current.copy(
                    phase = TimerPhase.STOPPED,
                    elapsedMs = elapsedMs,
                    elapsedNanos = elapsedNanos,
                    holdProgress = 0f,
                    isHoldSatisfied = false,
                    lastCompletedRawMs = elapsedMs,
                    lastCompletedPenalty = penalty,
                )
                return CompletedSolveEvent(
                    rawTimeMs = elapsedMs,
                    rawTimeNanos = elapsedNanos,
                    penalty = penalty,
                    scramble = current.activeScramble,
                    eventId = current.activeEventId,
                )
            }

            TimerPhase.STOPPED, TimerPhase.SAVING -> {
                val sinceStopMs = if (lastStopNanos == Long.MIN_VALUE) {
                    postStopLockoutMs
                } else {
                    (now - lastStopNanos) / 1_000_000L
                }
                if (sinceStopMs < postStopLockoutMs) return null
                isPointerDown = true
                pendingInspectionPenalty = SolvePenalty.NONE
                returnToInspectionOnEarlyRelease = false
                holdStartNanos = now
                val requiredHold = if (startMode == StartMode.TAP_TO_START) 0L else holdDelayMs
                _snapshot.value = current.copy(
                    phase = TimerPhase.READY,
                    holdProgress = if (requiredHold == 0L) 1f else 0f,
                    isHoldSatisfied = requiredHold == 0L,
                    elapsedMs = 0L,
                    elapsedNanos = 0L,
                    inspectionPenalty = SolvePenalty.NONE,
                    inspectionWarningLevel = 0,
                )
                return null
            }

            TimerPhase.IDLE -> {
                isPointerDown = true
                if (inspectionEnabled) {
                    // First tap/release starts inspection; long hold isn't needed to begin inspection.
                    returnToInspectionOnEarlyRelease = false
                    _snapshot.value = current.copy(
                        phase = TimerPhase.INSPECTION,
                        inspectionRemainingSec = inspectionDurationSec,
                        inspectionElapsedMs = 0L,
                        inspectionPenalty = SolvePenalty.NONE,
                        inspectionWarningLevel = 0,
                        holdProgress = 0f,
                        isHoldSatisfied = false,
                    )
                    inspectionStartNanos = now
                    pendingInspectionPenalty = SolvePenalty.NONE
                } else {
                    holdStartNanos = now
                    returnToInspectionOnEarlyRelease = false
                    pendingInspectionPenalty = SolvePenalty.NONE
                    val requiredHold = if (startMode == StartMode.TAP_TO_START) 0L else holdDelayMs
                    _snapshot.value = current.copy(
                        phase = TimerPhase.READY,
                        elapsedMs = 0L,
                        elapsedNanos = 0L,
                        holdProgress = if (requiredHold == 0L) 1f else 0f,
                        isHoldSatisfied = requiredHold == 0L,
                        inspectionPenalty = SolvePenalty.NONE,
                        inspectionWarningLevel = 0,
                    )
                }
                return null
            }

            TimerPhase.INSPECTION -> {
                isPointerDown = true
                holdStartNanos = now
                returnToInspectionOnEarlyRelease = true
                val requiredHold = if (startMode == StartMode.TAP_TO_START) 0L else holdDelayMs
                _snapshot.value = current.copy(
                    phase = TimerPhase.READY,
                    holdProgress = if (requiredHold == 0L) 1f else 0f,
                    isHoldSatisfied = requiredHold == 0L,
                )
                return null
            }

            TimerPhase.READY -> return null
        }
    }

    /**
     * Called on touch ACTION_UP / ACTION_CANCEL or spacebar key-up.
     */
    fun onPressUp(cancelled: Boolean = false) {
        if (!isPointerDown) return
        isPointerDown = false
        val now = timeSource.elapsedNanos()
        val current = _snapshot.value

        if (current.phase == TimerPhase.STOPPED) {
            // Normal release after stopping the timer.
            return
        }

        if (current.phase == TimerPhase.READY) {
            if (cancelled) {
                revertFromReady()
                return
            }
            val heldMs = (now - holdStartNanos) / 1_000_000L
            val requiredHold = if (startMode == StartMode.TAP_TO_START) 0L else holdDelayMs
            if (heldMs >= requiredHold) {
                if (inspectionEnabled && returnToInspectionOnEarlyRelease) {
                    updateInspectionPenalty(now)
                } else if (!inspectionEnabled) {
                    pendingInspectionPenalty = SolvePenalty.NONE
                }
                runStartNanos = now
                _snapshot.value = _snapshot.value.copy(
                    phase = TimerPhase.RUNNING,
                    elapsedMs = 0L,
                    elapsedNanos = 0L,
                    holdProgress = 0f,
                    isHoldSatisfied = false,
                    inspectionWarningLevel = 0,
                    inspectionPenalty = pendingInspectionPenalty,
                )
            } else {
                revertFromReady()
            }
        }
    }

    private fun revertFromReady() {
        val current = _snapshot.value
        if (returnToInspectionOnEarlyRelease && inspectionEnabled) {
            _snapshot.value = current.copy(
                phase = TimerPhase.INSPECTION,
                holdProgress = 0f,
                isHoldSatisfied = false,
            )
        } else {
            _snapshot.value = current.copy(
                phase = TimerPhase.IDLE,
                holdProgress = 0f,
                isHoldSatisfied = false,
            )
        }
    }

    /**
     * Called at frame cadence while active (or manually by tests) to refresh live UI values
     * straight from the monotonic clock. Never accumulates elapsed time incrementally.
     */
    fun tick() {
        val now = timeSource.elapsedNanos()
        val current = _snapshot.value

        when (current.phase) {
            TimerPhase.RUNNING -> {
                val elapsedNanos = maxOf(0L, now - runStartNanos)
                _snapshot.value = current.copy(
                    elapsedMs = elapsedNanos / 1_000_000L,
                    elapsedNanos = elapsedNanos,
                )
            }

            TimerPhase.READY -> {
                val requiredHold = if (startMode == StartMode.TAP_TO_START) 0L else holdDelayMs
                val heldMs = maxOf(0L, (now - holdStartNanos) / 1_000_000L)
                val progress = if (requiredHold == 0L) 1f else (heldMs.toFloat() / requiredHold.toFloat()).coerceIn(0f, 1f)
                val satisfied = heldMs >= requiredHold
                if (returnToInspectionOnEarlyRelease && inspectionEnabled) {
                    updateInspectionPenalty(now)
                }
                _snapshot.value = _snapshot.value.copy(
                    holdProgress = progress,
                    isHoldSatisfied = satisfied,
                )
            }

            TimerPhase.INSPECTION -> {
                if (inspectionEnabled) {
                    updateInspectionPenalty(now)
                }
            }

            TimerPhase.IDLE, TimerPhase.STOPPED, TimerPhase.SAVING -> Unit
        }
    }

    private fun updateInspectionPenalty(nowNanos: Long) {
        val elapsedMs = maxOf(0L, (nowNanos - inspectionStartNanos) / 1_000_000L)
        val durationMs = inspectionDurationSec * 1_000L
        val remainingSec = kotlin.math.ceil((durationMs - elapsedMs) / 1_000.0).toInt()
        val penalty = when {
            elapsedMs >= durationMs + 2_000L -> SolvePenalty.DNF
            elapsedMs >= durationMs -> SolvePenalty.PLUS_TWO
            else -> SolvePenalty.NONE
        }
        val warningLevel = when {
            elapsedMs >= durationMs + 2_000L -> 4
            elapsedMs >= durationMs -> 3
            elapsedMs >= (inspectionDurationSec - 3).coerceAtLeast(1) * 1_000L -> 2
            elapsedMs >= (inspectionDurationSec - 7).coerceAtLeast(1) * 1_000L -> 1
            else -> 0
        }
        pendingInspectionPenalty = penalty
        _snapshot.value = _snapshot.value.copy(
            inspectionRemainingSec = remainingSec,
            inspectionElapsedMs = elapsedMs,
            inspectionPenalty = penalty,
            inspectionWarningLevel = warningLevel,
        )
    }

    fun markSaving() {
        val current = _snapshot.value
        if (current.phase == TimerPhase.STOPPED) {
            _snapshot.value = current.copy(phase = TimerPhase.SAVING)
        }
    }

    fun finishSaving(nextScramble: String? = null) {
        val current = _snapshot.value
        if (current.phase == TimerPhase.SAVING || current.phase == TimerPhase.STOPPED) {
            _snapshot.value = current.copy(
                phase = TimerPhase.IDLE,
                activeScramble = nextScramble ?: current.activeScramble,
                inspectionPenalty = SolvePenalty.NONE,
                inspectionWarningLevel = 0,
                holdProgress = 0f,
                isHoldSatisfied = false,
            )
            pendingInspectionPenalty = SolvePenalty.NONE
        }
    }

    fun cancelToIdle() {
        isPointerDown = false
        returnToInspectionOnEarlyRelease = false
        pendingInspectionPenalty = SolvePenalty.NONE
        _snapshot.value = _snapshot.value.copy(
            phase = TimerPhase.IDLE,
            elapsedMs = 0L,
            elapsedNanos = 0L,
            holdProgress = 0f,
            isHoldSatisfied = false,
            inspectionPenalty = SolvePenalty.NONE,
            inspectionWarningLevel = 0,
        )
    }

    fun resetToIdle() {
        isPointerDown = false
        returnToInspectionOnEarlyRelease = false
        pendingInspectionPenalty = SolvePenalty.NONE
        _snapshot.value = _snapshot.value.copy(
            phase = TimerPhase.IDLE,
            elapsedMs = 0L,
            elapsedNanos = 0L,
            holdProgress = 0f,
            isHoldSatisfied = false,
            inspectionPenalty = SolvePenalty.NONE,
            inspectionWarningLevel = 0,
            lastCompletedRawMs = null,
            lastCompletedPenalty = SolvePenalty.NONE,
        )
    }

    fun updateLastCompletedPenalty(penalty: SolvePenalty) {
        val current = _snapshot.value
        _snapshot.value = current.copy(lastCompletedPenalty = penalty)
    }

    /**
     * Triggered by an external BLE hardware timer (e.g., GAN Smart Timer / StackmatLink)
     * when the physical pads report RUNNING.
     */
    fun startRemoteRun() {
        val current = _snapshot.value
        if (current.phase == TimerPhase.RUNNING) return
        val now = timeSource.elapsedNanos()
        isPointerDown = false
        runStartNanos = now
        _snapshot.value = current.copy(
            phase = TimerPhase.RUNNING,
            elapsedMs = 0L,
            elapsedNanos = 0L,
            holdProgress = 0f,
            isHoldSatisfied = false,
            inspectionWarningLevel = 0,
            inspectionPenalty = pendingInspectionPenalty,
        )
    }

    /**
     * Triggered by an external BLE hardware timer when the physical pads report STOPPED.
     * Prefers the hardware-reported [reportedTimeMs] when valid, falling back to monotonic elapsed time.
     */
    fun stopRemoteRun(reportedTimeMs: Long?): CompletedSolveEvent? {
        val now = timeSource.elapsedNanos()
        val current = _snapshot.value
        val fallbackMs = if (current.phase == TimerPhase.RUNNING) maxOf(0L, (now - runStartNanos) / 1_000_000L) else 0L
        val finalMs = reportedTimeMs?.takeIf { it > 0L } ?: fallbackMs
        if (finalMs <= 0L) return null
        val penalty = pendingInspectionPenalty
        isPointerDown = false
        lastStopNanos = now
        _snapshot.value = current.copy(
            phase = TimerPhase.STOPPED,
            elapsedMs = finalMs,
            elapsedNanos = finalMs * 1_000_000L,
            holdProgress = 0f,
            isHoldSatisfied = false,
            lastCompletedRawMs = finalMs,
            lastCompletedPenalty = penalty,
        )
        return CompletedSolveEvent(
            rawTimeMs = finalMs,
            rawTimeNanos = finalMs * 1_000_000L,
            penalty = penalty,
            scramble = current.activeScramble,
            eventId = current.activeEventId,
        )
    }

    /**
     * Explicit lifecycle safety: if a user leaves the app while holding READY, revert safely;
     * if RUNNING, keep runStartNanos intact so returning resumes true monotonic elapsed time!
     */
    fun onLifecyclePause() {
        if (_snapshot.value.phase == TimerPhase.READY) {
            isPointerDown = false
            revertFromReady()
        } else if (_snapshot.value.phase == TimerPhase.RUNNING) {
            // Ensure pointer release while paused cannot get stuck down.
            isPointerDown = false
        }
    }
}
