package com.example.cameratimer

import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import kotlin.math.abs

/**
 * Outcome emitted by [PhysicalCubeMoveRecognizer.processObservation].
 */
sealed class RecognitionOutput {
    data class StateChanged(
        val state: RecognitionState,
        val eventType: TrackingEventType? = null,
        val note: String? = null,
    ) : RecognitionOutput()

    data class MoveConfirmed(
        val moveToken: String,
        val isRotation: Boolean,
        val confidence: Float,
        val newCubeState: CubeState,
        val timestampMs: Long,
    ) : RecognitionOutput()

    data class NeedsCorrection(
        val prompt: UncertainEventPrompt,
        val lastVerifiedState: CubeState,
    ) : RecognitionOutput()
}

data class ScoredMoveCandidate(
    val moveToken: String,
    val isRotation: Boolean,
    val matchingStickers: Int, // 0..9 on observed front face
    val confidence: Float,
    val resultingState: CubeState,
)

/**
 * Deterministic, multi-frame physical Rubik's Cube move recognizer.
 *
 * Combines:
 * - Temporally smoothed 3x3 front-face sticker observations
 * - Invisible hand-motion & occlusion evidence
 * - Deterministic simulation against the verified SWIFT CUBE [CubeState]
 *
 * Key safety invariants:
 * - Never emits a move from a single noisy frame.
 * - Distinguishes face turns, whole-cube rotations, holding, repositioning, hand motion only,
 *   temporary occlusion, camera shake, lighting changes, and cube-out-of-frame events.
 * - Never silently commits an uncertain or ambiguous transition — emits [RecognitionOutput.NeedsCorrection]
 *   while preserving the last verified [CubeState].
 */
class PhysicalCubeMoveRecognizer(
    private val confidenceThreshold: Float = 0.62f,
    private val minObservationConfidence: Float = 0.48f,
    private val ambiguityMargin: Float = 0.07f,
    private val stableFramesRequired: Int = 2,
    private val minMoveIntervalMs: Long = 120L,
) {
    private val smoother = TemporalStickerSmoother(windowSize = 4)

    var recognitionState: RecognitionState = RecognitionState.IDLE
        private set

    var trackingInterruptions: Int = 0
        private set

    private var lastVerifiedColors: List<CubeColor>? = null
    private var lastBrightness: Float? = null
    private var lastCentroidX: Float = 0.5f
    private var lastCentroidY: Float = 0.5f
    private var pendingCandidateColors: List<CubeColor>? = null
    private var pendingStableCount: Int = 0
    private var lastConfirmedMoveMs: Long = -10_000L
    private var nextPromptId: Long = 1L
    private var awaitingCorrection: Boolean = false
    private var wasOccludedOrLost: Boolean = false
    private var trackingActive: Boolean = false
    private var adaptiveStableFrames: Int = stableFramesRequired
    private var adaptiveMinMoveIntervalMs: Long = minMoveIntervalMs

    /**
     * Dynamically tightens or relaxes turn gating based on detected solver TPS style.
     * High-TPS / Aggressive users may reduce move spacing, but recognition always
     * requires at least two stable observations. A single frame is never enough
     * to commit a physical cube move, regardless of the selected speed profile.
     */
    fun applyAdaptiveProfile(minIntervalMs: Long, requiredStableFrames: Int) {
        adaptiveMinMoveIntervalMs = minIntervalMs.coerceIn(50L, 260L)
        adaptiveStableFrames = requiredStableFrames.coerceIn(2, 3)
    }

    fun startTracking(initialVerifiedState: CubeState, initialFaceColors: List<CubeColor>? = null) {
        smoother.clear()
        lastVerifiedColors = initialFaceColors ?: initialVerifiedState.getFaceStickers(CubeFace.F)
        lastBrightness = null
        pendingCandidateColors = null
        pendingStableCount = 0
        awaitingCorrection = false
        wasOccludedOrLost = false
        trackingActive = true
        trackingInterruptions = 0
        lastConfirmedMoveMs = -10_000L
        recognitionState = RecognitionState.TRACKING
    }

    fun reset() {
        smoother.clear()
        lastVerifiedColors = null
        lastBrightness = null
        pendingCandidateColors = null
        pendingStableCount = 0
        awaitingCorrection = false
        wasOccludedOrLost = false
        trackingActive = false
        trackingInterruptions = 0
        lastConfirmedMoveMs = -10_000L
        adaptiveStableFrames = stableFramesRequired
        adaptiveMinMoveIntervalMs = minMoveIntervalMs
        recognitionState = RecognitionState.IDLE
    }

    /** Resumes tracking from a newly verified state (after confirm, manual correction, or skip). */
    fun syncVerifiedState(verifiedState: CubeState, clearInterruption: Boolean = true) {
        lastVerifiedColors = verifiedState.getFaceStickers(CubeFace.F)
        pendingCandidateColors = null
        pendingStableCount = 0
        smoother.clear()
        if (clearInterruption) {
            awaitingCorrection = false
            recognitionState = if (verifiedState.isSolved()) {
                RecognitionState.SOLVED_VERIFIED
            } else {
                RecognitionState.TRACKING_RECOVERED
            }
        }
    }

    fun processObservation(
        rawObs: ObservedFaceSnapshot,
        handMotion: HandMotionSnapshot,
        currentCubeState: CubeState,
    ): RecognitionOutput? {
        if (!trackingActive || awaitingCorrection) return null

        val track = rawObs.physicalTrack
        val smoothed = smoother.pushAndSmooth(rawObs)

        // 1) Camera shake guard — suppress false turn triggers during sudden phone movement.
        if (handMotion.globalCameraShake >= 0.42f || track?.motionKind == PhysicalMotionKind.CAMERA_SHAKE) {
            markInterrupted(RecognitionState.TEMPORARILY_OCCLUDED)
            return RecognitionOutput.StateChanged(
                state = RecognitionState.TEMPORARILY_OCCLUDED,
                eventType = TrackingEventType.CAMERA_SHAKE,
                note = "Camera moved — holding last verified state.",
            )
        }

        // 2) Temporary hand occlusion guard (Layer A OR hand-motion heuristic).
        if (handMotion.isOccluded || track?.trackingState == PhysicalTrackingState.PREDICTED_OCCLUDED) {
            markInterrupted(RecognitionState.TEMPORARILY_OCCLUDED)
            return RecognitionOutput.StateChanged(
                state = RecognitionState.TEMPORARILY_OCCLUDED,
                eventType = TrackingEventType.OCCLUSION,
                note = "Hand covering cube — holding object #${track?.objectId ?: 0} & last verified state.",
            )
        }

        // 3) Cube out-of-frame / lost guard.
        if ((!smoothed.cubePresent && track?.isActiveLock != true) || smoothed.stickers.size != 9) {
            markInterrupted(RecognitionState.TEMPORARILY_OCCLUDED)
            return RecognitionOutput.StateChanged(
                state = RecognitionState.TEMPORARILY_OCCLUDED,
                eventType = TrackingEventType.CUBE_OUT_OF_FRAME,
                note = "Cube left camera view.",
            )
        }

        // 3b) Independent Layer A / Layer B separation:
        // When Layer A holds the physical cube lock cleanly but Layer B cannot read sticker colors,
        // keep tracking geometry without guessing or inventing any cube moves!
        if (track != null && track.isVisibleNow && !track.colorsReadable) {
            pendingCandidateColors = null
            pendingStableCount = 0
            if (wasOccludedOrLost) {
                wasOccludedOrLost = false
            }
            recognitionState = RecognitionState.TRACKING
            val event = when (track.motionKind) {
                PhysicalMotionKind.HAND_MOTION_NO_TURN -> TrackingEventType.HAND_MOTION_ONLY
                PhysicalMotionKind.TRANSLATION -> TrackingEventType.REPOSITIONING
                PhysicalMotionKind.WHOLE_CUBE_ROTATION -> TrackingEventType.WHOLE_CUBE_ROTATION
                else -> TrackingEventType.LIGHTING_CHANGE
            }
            return RecognitionOutput.StateChanged(
                state = RecognitionState.TRACKING,
                eventType = event,
                note = "Tracking cube geometry — colors unreadable, no moves guessed.",
            )
        }

        // 3c) Pure hand movement around a steady cube -> never interpret as a move.
        if (track?.motionKind == PhysicalMotionKind.HAND_MOTION_NO_TURN) {
            pendingCandidateColors = null
            pendingStableCount = 0
            recognitionState = RecognitionState.TRACKING
            return RecognitionOutput.StateChanged(
                state = RecognitionState.TRACKING,
                eventType = TrackingEventType.HAND_MOTION_ONLY,
                note = "Hand motion detected — cube steady.",
            )
        }

        // 4) Sudden lighting-change guard (prevents exposure shifts from looking like sticker changes).
        val prevBright = lastBrightness
        lastBrightness = smoothed.meanBrightness
        if (prevBright != null && abs(smoothed.meanBrightness - prevBright) > 0.24f) {
            pendingCandidateColors = null
            pendingStableCount = 0
            return RecognitionOutput.StateChanged(
                state = RecognitionState.TRACKING,
                eventType = TrackingEventType.LIGHTING_CHANGE,
                note = "Lighting shifted — re-checking colors.",
            )
        }

        // Recovery notification when emerging from occlusion / out-of-frame.
        if (wasOccludedOrLost || track?.trackingState == PhysicalTrackingState.REACQUIRED) {
            wasOccludedOrLost = false
            recognitionState = RecognitionState.TRACKING_RECOVERED
        }

        val observedColors = smoothed.colors
        val baselineColors = lastVerifiedColors ?: currentCubeState.getFaceStickers(CubeFace.F).also {
            lastVerifiedColors = it
        }

        val diffCount = countDiffs(baselineColors, observedColors)
        val centroidShift = abs(smoothed.centroidX - lastCentroidX) + abs(smoothed.centroidY - lastCentroidY)
        lastCentroidX = smoothed.centroidX
        lastCentroidY = smoothed.centroidY

        // 5) No face change — distinguish holding, repositioning, or hand motion without turning.
        if (diffCount == 0) {
            pendingCandidateColors = null
            pendingStableCount = 0
            val eventType = when {
                centroidShift > 0.08f -> TrackingEventType.REPOSITIONING
                handMotion.maxHandMotion >= 0.22f -> TrackingEventType.HAND_MOTION_ONLY
                handMotion.isHoldingOnly -> TrackingEventType.HOLDING
                else -> null
            }
            if (eventType != null) {
                recognitionState = RecognitionState.TRACKING
                return RecognitionOutput.StateChanged(RecognitionState.TRACKING, eventType)
            }
            return null
        }

        // 6) Debounce: ignore tiny 1-sticker glare blips unless repeated.
        if (diffCount == 1 && smoothed.uncertainCount >= 1) {
            return RecognitionOutput.StateChanged(
                state = RecognitionState.POSSIBLE_TURN,
                eventType = TrackingEventType.LIGHTING_CHANGE,
                note = "Single sticker fluctuated — waiting for stable frame.",
            )
        }

        // 7) Require multi-frame temporal stability before evaluating candidate moves.
        val pending = pendingCandidateColors
        if (pending != null && countDiffs(pending, observedColors) == 0) {
            pendingStableCount++
        } else {
            pendingCandidateColors = observedColors
            pendingStableCount = 1
            recognitionState = RecognitionState.POSSIBLE_TURN
            return RecognitionOutput.StateChanged(RecognitionState.POSSIBLE_TURN)
        }

        if (pendingStableCount < adaptiveStableFrames) {
            return null
        }

        // Respect minimum physically plausible turn spacing (adapted to detected TPS style).
        if (rawObs.timestampMs - lastConfirmedMoveMs < adaptiveMinMoveIntervalMs) {
            return null
        }

        // 8) Score every valid 3x3 face turn and whole-cube rotation against current verified CubeState.
        val ranked = rankCandidateMoves(currentCubeState, observedColors, smoothed.meanConfidence)
        val best = ranked.firstOrNull()
        val second = ranked.getOrNull(1)

        val exactEnough = best != null && (
            best.matchingStickers == 9 ||
                (
                    best.matchingStickers == 8 &&
                        smoothed.meanConfidence >= 0.84f &&
                        smoothed.uncertainCount <= 1 &&
                        (second == null || second.matchingStickers <= 7)
                    )
            )
        val marginOk = second == null ||
            (best != null && (best.matchingStickers > second.matchingStickers || best.confidence - second.confidence >= ambiguityMargin))

        if (best != null &&
            exactEnough &&
            best.confidence >= confidenceThreshold &&
            smoothed.meanConfidence >= minObservationConfidence &&
            marginOk
        ) {
            lastVerifiedColors = observedColors
            lastConfirmedMoveMs = rawObs.timestampMs
            pendingCandidateColors = null
            pendingStableCount = 0
            val nextState = if (best.isRotation) {
                RecognitionState.WHOLE_CUBE_ROTATION
            } else if (best.resultingState.isSolved()) {
                RecognitionState.SOLVED_VERIFIED
            } else {
                RecognitionState.TURN_CONFIRMED
            }
            recognitionState = nextState
            return RecognitionOutput.MoveConfirmed(
                moveToken = best.moveToken,
                isRotation = best.isRotation,
                confidence = best.confidence,
                newCubeState = best.resultingState,
                timestampMs = rawObs.timestampMs,
            )
        }

        // 9) Confidence insufficient or ambiguous multiple-move match -> NEVER guess silently.
        awaitingCorrection = true
        trackingInterruptions++
        recognitionState = RecognitionState.NEEDS_CORRECTION
        val alts = ranked.take(4).map { it.moveToken }.distinct()
        val reason = when {
            best == null || best.matchingStickers < 7 ->
                "Observed face change does not match a single valid turn from the last verified state."
            !marginOk ->
                "Multiple moves produce the same visible front face — please confirm which turn occurred."
            else ->
                "Low lighting or color confidence (${(smoothed.meanConfidence * 100).toInt()}%) — verify move before continuing."
        }
        return RecognitionOutput.NeedsCorrection(
            prompt = UncertainEventPrompt(
                id = nextPromptId++,
                suggestedMove = best?.takeIf { it.matchingStickers >= 8 }?.moveToken,
                alternatives = alts,
                reason = reason,
                confidence = best?.confidence ?: smoothed.meanConfidence,
                timestampMs = rawObs.timestampMs,
            ),
            lastVerifiedState = currentCubeState,
        )
    }

    private fun markInterrupted(state: RecognitionState) {
        if (!wasOccludedOrLost) {
            trackingInterruptions++
            wasOccludedOrLost = true
        }
        pendingCandidateColors = null
        pendingStableCount = 0
        recognitionState = state
    }

    companion object {
        val ALL_OUTER_MOVES: List<String> = listOf(
            "R", "R'", "R2",
            "L", "L'", "L2",
            "U", "U'", "U2",
            "D", "D'", "D2",
            "F", "F'", "F2",
            "B", "B'", "B2",
        )

        val ALL_ROTATIONS: List<String> = listOf(
            "x", "x'", "x2",
            "y", "y'", "y2",
            "z", "z'", "z2",
        )

        /**
         * Simulates every valid single outer turn and whole-cube rotation against [state]
         * and scores front-face agreement with [observedFrontColors].
         *
         * Note: Opposite face (B) changes are invisible from the fixed front face alone,
         * so a front-face match only succeeds when a visible slice/center actually changed.
         */
        fun rankCandidateMoves(
            state: CubeState,
            observedFrontColors: List<CubeColor>,
            obsConfidence: Float,
        ): List<ScoredMoveCandidate> {
            val currentFront = state.getFaceStickers(CubeFace.F)
            val candidates = ArrayList<ScoredMoveCandidate>()

            fun evaluateToken(token: String, isRotation: Boolean) {
                val simulated = state.applyScramble(token)
                val simFront = simulated.getFaceStickers(CubeFace.F)
                // Skip moves that produce zero visible change on the front face.
                if (countDiffs(currentFront, simFront) == 0) return

                val matches = 9 - countDiffs(simFront, observedFrontColors)
                if (matches < 6) return

                val matchScore = matches / 9f
                // Slight prior preference for quarter turns & face turns over half/rotations on ties.
                val priorBonus = when {
                    !isRotation && !token.endsWith("2") -> 0.04f
                    !isRotation -> 0.02f
                    !token.endsWith("2") -> 0.01f
                    else -> 0f
                }
                val combined = (matchScore * 0.62f + obsConfidence * 0.34f + priorBonus).coerceIn(0f, 0.99f)
                candidates.add(
                    ScoredMoveCandidate(
                        moveToken = token,
                        isRotation = isRotation,
                        matchingStickers = matches,
                        confidence = combined,
                        resultingState = simulated,
                    ),
                )
            }

            ALL_OUTER_MOVES.forEach { evaluateToken(it, isRotation = false) }
            ALL_ROTATIONS.forEach { evaluateToken(it, isRotation = true) }

            return candidates.sortedWith(
                compareByDescending<ScoredMoveCandidate> { it.matchingStickers }
                    .thenByDescending { it.confidence },
            )
        }

        internal fun countDiffs(a: List<CubeColor>, b: List<CubeColor>): Int {
            val len = minOf(a.size, b.size)
            var d = 0
            for (i in 0 until len) if (a[i] != b[i]) d++
            return d
        }
    }
}
