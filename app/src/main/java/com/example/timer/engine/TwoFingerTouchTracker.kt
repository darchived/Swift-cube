package com.example.timer.engine

import com.example.timer.model.TouchActivationMode

/**
 * Pure, testable state machine for single-finger and two-finger timer touch activation.
 *
 * Emits discrete [TouchActivationEvent] values when pointer state transitions:
 * - [TouchActivationMode.ONE_FINGER]: first finger down emits [TouchActivationEvent.PRESS_DOWN];
 *   lifting all fingers emits [TouchActivationEvent.PRESS_UP] (cancelled if consumed/interrupted).
 * - [TouchActivationMode.TWO_FINGER]: first finger down alone is ignored (does NOT arm timer).
 *   When 2+ fingers are pressed simultaneously, emits [TouchActivationEvent.PRESS_DOWN].
 *   If any finger lifts early while holding before release, emits [TouchActivationEvent.PRESS_UP]
 *   with `cancelled = true` (Wait: releasing both triggers the start when hold was satisfied;
 *   Wait: when a cuber releases both hands, Android delivers pointer-up events sequentially a few ms apart.
 *   To prevent accidental early release from cancelling a valid two-finger start, callers pass
 *   `releaseWindowActive` or distinguish `ONE_FINGER_LEFT_AFTER_HOLD` vs `EARLY_ABORT`:
 *   - While `isHoldSatisfied == false` and fewer than 2 fingers remain -> `PRESS_UP(cancelled = true)`
 *     (wait: actually releasing while `READY` before hold satisfied already cancels in `TimerEngine`,
 *     and releasing while `INSPECTION` or `IDLE` must NOT start on 1 finger if only 1 finger ever touched).
 *   - When `isTimerRunningOrHolding` (`active == true`) and ALL fingers lift -> `PRESS_UP(cancelled = wasConsumed)`.
 *   - If ANY pointer event is consumed -> marks `wasConsumed = true`; lifting all emits `PRESS_UP(cancelled = true)`.
 *   - If the gesture ends having only ever seen 1 finger in TWO_FINGER mode -> NO events emitted at all (accidental single tap ignored).
 */
enum class TouchActivationEvent {
    NONE,
    PRESS_DOWN,
    PRESS_UP,
    PRESS_UP_CANCELLED,
}

class TwoFingerTouchTracker(
    val mode: TouchActivationMode,
) {
    private var engaged: Boolean = false
    private var cancelled: Boolean = false
    private var sawEarlyDropWhileTwoFinger: Boolean = false

    val isEngaged: Boolean get() = engaged

    /**
     * Call whenever a new gesture starts (at first pointer down) to reset internal state.
     */
    fun reset() {
        engaged = false
        cancelled = false
        sawEarlyDropWhileTwoFinger = false
    }

    /**
     * Processes a snapshot of active pointers in the current gesture.
     *
     * @param pressedCount Number of currently pressed pointers.
     * @param anyConsumed True if any pointer change in the event was consumed by another handler.
     * @param canEarlyCancelOnSingleLift True when releasing just one finger (e.g. before hold is satisfied
     *   in READY state, or while not actively running) should cancel rather than wait for both fingers.
     *   Pass `false` when the timer is already armed/satisfied so slightly staggered 2-hand releases start cleanly.
     */
    fun onPointerState(
        pressedCount: Int,
        anyConsumed: Boolean,
        canEarlyCancelOnSingleLift: Boolean = false,
    ): TouchActivationEvent {
        if (anyConsumed && engaged) {
            cancelled = true
        }

        if (mode == TouchActivationMode.ONE_FINGER) {
            return when {
                !engaged && pressedCount >= 1 -> {
                    if (anyConsumed) {
                        TouchActivationEvent.NONE
                    } else {
                        engaged = true
                        TouchActivationEvent.PRESS_DOWN
                    }
                }
                engaged && pressedCount == 0 -> {
                    val event = if (cancelled) {
                        TouchActivationEvent.PRESS_UP_CANCELLED
                    } else {
                        TouchActivationEvent.PRESS_UP
                    }
                    reset()
                    event
                }
                else -> TouchActivationEvent.NONE
            }
        }

        // TWO_FINGER mode
        return when {
            !engaged && pressedCount >= 2 -> {
                if (anyConsumed) {
                    cancelled = true
                    TouchActivationEvent.NONE
                } else {
                    engaged = true
                    sawEarlyDropWhileTwoFinger = false
                    TouchActivationEvent.PRESS_DOWN
                }
            }
            engaged && pressedCount == 1 && canEarlyCancelOnSingleLift -> {
                // One finger lifted before hold completed: cancel cleanly immediately.
                sawEarlyDropWhileTwoFinger = true
                cancelled = true
                val event = TouchActivationEvent.PRESS_UP_CANCELLED
                engaged = false
                event
            }
            engaged && pressedCount == 0 -> {
                val event = if (cancelled || sawEarlyDropWhileTwoFinger) {
                    TouchActivationEvent.PRESS_UP_CANCELLED
                } else {
                    TouchActivationEvent.PRESS_UP
                }
                reset()
                event
            }
            pressedCount == 0 -> {
                // Accidental single tap or interrupted pre-activation gesture: ignore completely.
                reset()
                TouchActivationEvent.NONE
            }
            else -> TouchActivationEvent.NONE
        }
    }
}
