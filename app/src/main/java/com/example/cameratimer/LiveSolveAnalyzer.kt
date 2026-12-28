package com.example.cameratimer

import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.timer.cube.CubeState
import com.example.training.CrossSolverEngine
import kotlin.math.max

/**
 * Pure-Kotlin live & post-solve CFOP analyzer backed strictly by verified [CubeState]
 * evaluations via [CubeGoalEvaluator].
 *
 * Guarantees:
 * - Never labels a CFOP stage (Cross, F2L, OLL, PLL) based on elapsed time or guesswork.
 * - Never marks a solve verified unless the final [CubeState.isSolved] is true.
 * - Never invents TPS, efficiency ratings, or training suggestions without actual data.
 */
class LiveSolveAnalyzer(
    private val pauseThresholdMs: Long = 750L,
) {
    /**
     * Determines the highest verified CFOP stage strictly from the mathematical cube state.
     * Note: checks orientation-normalized variants only if the user rotated the whole cube
     * via x/y/z during tracking? We keep CubeGoalEvaluator directly authoritative on the
     * canonical D/U centers so bottom cross/F2L/OLL remain exact; if solved, always SOLVED.
     */
    fun detectVerifiedStage(state: CubeState): CfopStage {
        if (state.size < 3) return if (state.isSolved()) CfopStage.SOLVED else CfopStage.UNSTARTED
        if (state.isSolved()) return CfopStage.SOLVED
        if (CubeGoalEvaluator.evaluate(state, ChallengeObjective.OLL_FULL_FACE_SOLVED).isSatisfied) {
            return CfopStage.PLL // OLL finished -> currently in PLL stage
        }
        if (CubeGoalEvaluator.evaluate(state, ChallengeObjective.F2L_SOLVED).isSatisfied) {
            return CfopStage.OLL // F2L finished -> currently in OLL stage
        }
        if (CubeGoalEvaluator.evaluate(state, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied) {
            return CfopStage.F2L // Cross finished -> currently in F2L stage
        }
        return CfopStage.CROSS
    }

    /**
     * Computes live instantaneous TPS over a recent rolling window (default 2 seconds).
     */
    fun rollingTps(events: List<RecognizedMoveEvent>, nowMs: Long, windowMs: Long = 2_000L): Float {
        val recentFaceTurns = events.count { !it.isRotation && nowMs - it.timestampMs in 0..windowMs }
        val spanSec = (minOf(nowMs, windowMs).coerceAtLeast(250L)) / 1_000f
        return recentFaceTurns / spanSec
    }

    /**
     * Classifies real turning pace strictly from observed face turns, peak rolling TPS, and pause ratio.
     * Supports High-TPS burst solvers, Aggressive sprinters, smooth Lookahead solvers, and Chill solvers.
     */
    fun classifySolvingStyle(
        faceTurnCount: Int,
        avgTps: Float,
        peakRollingTps: Float,
        totalPauseMs: Long,
        elapsedMs: Long,
    ): SolvingStyle {
        if (faceTurnCount < 3 || elapsedMs <= 0L) return SolvingStyle.BALANCED
        val pauseRatio = (totalPauseMs.toFloat() / elapsedMs.toFloat()).coerceIn(0f, 1f)
        return when {
            peakRollingTps >= 7.5f || (avgTps >= 5.5f && pauseRatio >= 0.25f) -> SolvingStyle.AGGRESSIVE
            avgTps >= 4.8f || peakRollingTps >= 6.0f -> SolvingStyle.HIGH_TPS_BURST
            faceTurnCount >= 6 && avgTps >= 2.8f && pauseRatio <= 0.22f -> SolvingStyle.LOOKAHEAD_SMOOTH
            faceTurnCount >= 4 && avgTps < 2.8f -> SolvingStyle.CHILL_RELAXED
            else -> SolvingStyle.BALANCED
        }
    }

    /**
     * Builds an honest post-solve report strictly from verified move timeline & final CubeState.
     */
    fun buildReport(
        scramble: String,
        startingStateValid: Boolean,
        finalState: CubeState,
        finalTimeMs: Long,
        events: List<RecognizedMoveEvent>,
        correctionCount: Int,
        skippedUncertainCount: Int,
        trackingInterruptions: Int,
    ): CameraSolveReport {
        val safeTimeMs = finalTimeMs.coerceAtLeast(0L)
        val faceTurns = events.filter { !it.isRotation }
        val rotations = events.filter { it.isRotation }

        val avgTps = if (safeTimeMs > 0L) faceTurns.size / (safeTimeMs / 1_000f) else 0f
        var peakTps = avgTps
        for (ev in faceTurns) {
            val winTps = rollingTps(faceTurns, ev.timestampMs, windowMs = 2_000L)
            if (winTps > peakTps) peakTps = winTps
        }

        val meanConf = if (events.isNotEmpty()) {
            events.map { it.confidence }.average().toFloat()
        } else {
            0f
        }

        // Detect pauses between consecutive moves (plus pre-first-move hesitation if >= threshold).
        val pauses = ArrayList<PauseEvent>()
        var prevTs = 0L
        events.forEachIndexed { idx, ev ->
            val gap = (ev.timestampMs - prevTs).coerceAtLeast(0L)
            if (gap >= pauseThresholdMs) {
                pauses.add(
                    PauseEvent(
                        afterMoveIndex = idx - 1,
                        moveToken = ev.moveToken,
                        durationMs = gap,
                        stage = ev.stageAfterMove,
                    ),
                )
            }
            prevTs = ev.timestampMs
        }
        val totalPauseMs = pauses.sumOf { it.durationMs }
        val longestPauseMs = pauses.maxOfOrNull { it.durationMs } ?: 0L

        // Build stage splits ONLY from states verified by CubeGoalEvaluator.
        val stageSplits = buildVerifiedStageSplits(events, safeTimeMs, finalState.isSolved())

        // Cross reference optimal HTM move count if scramble is valid 3x3 notation.
        val optimalCrossLen = if (scramble.isNotBlank() && finalState.size == 3) {
            runCatching {
                val start = CubeState.solved(3).applyScramble(scramble)
                CrossSolverEngine.findOptimalCross(start).size
            }.getOrNull()
        } else {
            null
        }

        val isVerifiedSolved = startingStateValid && finalState.isSolved()

        val efficiencyNote = when {
            !isVerifiedSolved -> "Final cube state is not verified solved — efficiency rating withheld."
            faceTurns.isEmpty() -> "No face turns recorded."
            optimalCrossLen != null -> {
                val crossSplit = stageSplits.firstOrNull { it.stage == CfopStage.CROSS && it.verifiedByCubeState }
                if (crossSplit != null) {
                    val delta = crossSplit.faceTurnCount - optimalCrossLen
                    when {
                        delta <= 0 -> "Cross matched optimal length ($optimalCrossLen moves). Total: ${faceTurns.size} face turns."
                        delta <= 2 -> "Cross was $delta move(s) above optimal ($optimalCrossLen). Total: ${faceTurns.size} face turns."
                        else -> "Cross used ${crossSplit.faceTurnCount} moves vs. $optimalCrossLen optimal. Total: ${faceTurns.size} face turns."
                    }
                } else {
                    "Solved in ${faceTurns.size} face turns (${rotations.size} rotation(s))."
                }
            }
            else -> "Solved in ${faceTurns.size} face turns (${rotations.size} rotation(s))."
        }

        val suggestions = buildTrainingSuggestions(
            isVerifiedSolved = isVerifiedSolved,
            stageSplits = stageSplits,
            pauses = pauses,
            finalTimeMs = safeTimeMs,
            faceTurnCount = faceTurns.size,
            rotationCount = rotations.size,
            optimalCrossLen = optimalCrossLen,
            correctionCount = correctionCount,
        )

        val turningStyle = classifySolvingStyle(
            faceTurnCount = faceTurns.size,
            avgTps = avgTps,
            peakRollingTps = peakTps,
            totalPauseMs = totalPauseMs,
            elapsedMs = safeTimeMs,
        )

        return CameraSolveReport(
            isVerifiedSolved = isVerifiedSolved,
            startingStateValid = startingStateValid,
            finalTimeMs = safeTimeMs,
            totalRecognizedEvents = events.size,
            faceTurnCount = faceTurns.size,
            rotationCount = rotations.size,
            averageTps = avgTps,
            peakRollingTps = peakTps,
            meanRecognitionConfidence = meanConf,
            correctionCount = correctionCount,
            skippedUncertainCount = skippedUncertainCount,
            trackingInterruptions = trackingInterruptions,
            totalPauseMs = totalPauseMs,
            longestPauseMs = longestPauseMs,
            stageSplits = stageSplits,
            pauses = pauses,
            moveTimeline = events,
            efficiencyNote = efficiencyNote,
            trainingSuggestions = suggestions,
            scramble = scramble,
            optimalReferenceMoves = optimalCrossLen,
            turningStyle = turningStyle,
        )
    }

    private fun buildVerifiedStageSplits(
        events: List<RecognizedMoveEvent>,
        finalTimeMs: Long,
        endedSolved: Boolean,
    ): List<StageSplit> {
        if (events.isEmpty()) return emptyList()

        // Find the first move index at which each completed milestone is observed in CubeState.
        // stageAfterMove reflects the *active next stage* after that move completed the prior one.
        val crossDoneIdx = events.indexOfFirst {
            it.stageAfterMove == CfopStage.F2L ||
                it.stageAfterMove == CfopStage.OLL ||
                it.stageAfterMove == CfopStage.PLL ||
                it.stageAfterMove == CfopStage.SOLVED
        }
        val f2lDoneIdx = events.indexOfFirst {
            it.stageAfterMove == CfopStage.OLL ||
                it.stageAfterMove == CfopStage.PLL ||
                it.stageAfterMove == CfopStage.SOLVED
        }
        val ollDoneIdx = events.indexOfFirst {
            it.stageAfterMove == CfopStage.PLL ||
                it.stageAfterMove == CfopStage.SOLVED
        }
        val solvedIdx = if (endedSolved) events.indexOfLast { it.stageAfterMove == CfopStage.SOLVED } else -1

        val splits = ArrayList<StageSplit>()
        var cursorIdx = 0
        var cursorStartMs = 0L

        fun emit(stage: CfopStage, endIdxInclusive: Int, verified: Boolean) {
            if (endIdxInclusive < cursorIdx || endIdxInclusive !in events.indices) return
            val slice = events.subList(cursorIdx, endIdxInclusive + 1)
            val endMs = if (endIdxInclusive == events.lastIndex) max(finalTimeMs, events[endIdxInclusive].timestampMs) else events[endIdxInclusive].timestampMs
            val durMs = (endMs - cursorStartMs).coerceAtLeast(1L)
            val faceTurns = slice.count { !it.isRotation }
            splits.add(
                StageSplit(
                    stage = stage,
                    startMs = cursorStartMs,
                    endMs = endMs,
                    moveCount = slice.size,
                    faceTurnCount = faceTurns,
                    tps = faceTurns / (durMs / 1_000f),
                    verifiedByCubeState = verified,
                ),
            )
            cursorIdx = endIdxInclusive + 1
            cursorStartMs = endMs
        }

        if (crossDoneIdx >= 0) emit(CfopStage.CROSS, crossDoneIdx, verified = true)
        if (f2lDoneIdx >= cursorIdx && f2lDoneIdx >= 0) emit(CfopStage.F2L, f2lDoneIdx, verified = true)
        if (ollDoneIdx >= cursorIdx && ollDoneIdx >= 0) emit(CfopStage.OLL, ollDoneIdx, verified = true)
        if (solvedIdx >= cursorIdx && solvedIdx >= 0) emit(CfopStage.PLL, solvedIdx, verified = true)

        return splits
    }

    private fun buildTrainingSuggestions(
        isVerifiedSolved: Boolean,
        stageSplits: List<StageSplit>,
        pauses: List<PauseEvent>,
        finalTimeMs: Long,
        faceTurnCount: Int,
        rotationCount: Int,
        optimalCrossLen: Int?,
        correctionCount: Int,
    ): List<String> {
        val tips = ArrayList<String>()
        if (!isVerifiedSolved) {
            tips.add("Complete or correct any missed turns so the virtual cube ends solved before saving efficiency conclusions.")
            return tips
        }

        val crossSplit = stageSplits.firstOrNull { it.stage == CfopStage.CROSS && it.verifiedByCubeState }
        if (crossSplit != null && optimalCrossLen != null && crossSplit.faceTurnCount - optimalCrossLen >= 3) {
            tips.add("Cross took ${crossSplit.faceTurnCount} moves vs. $optimalCrossLen optimal — practice planning the full cross in the Cross Trainer.")
        }

        val totalPauseMs = pauses.sumOf { it.durationMs }
        if (finalTimeMs > 0L && totalPauseMs.toFloat() / finalTimeMs > 0.25f) {
            tips.add("Pauses accounted for ${((totalPauseMs * 100L) / finalTimeMs)}% of the solve — try slow lookahead solves without stopping.")
        }

        val f2lPause = pauses.filter { it.stage == CfopStage.F2L }.maxByOrNull { it.durationMs }
        if (f2lPause != null && f2lPause.durationMs >= 1_200L) {
            tips.add("Longest F2L pause was ${String.format("%.2f", f2lPause.durationMs / 1_000f)}s — drill F2L recognition without rotation.")
        }

        if (rotationCount >= 5) {
            tips.add("$rotationCount whole-cube rotations detected — practice solving back/left F2L pairs without rotating.")
        }

        if (faceTurnCount >= 65) {
            tips.add("$faceTurnCount total face turns — review Method Book F2L and 2-Look/Full Last Layer to reduce move count.")
        }

        if (correctionCount >= 3) {
            tips.add("$correctionCount manual corrections needed — improve lighting, keep the front face steadier, or slow fast bursts.")
        }

        if (tips.isEmpty()) {
            tips.add("Clean verified solve with low pause ratio. Continue tracking Cross + F2L efficiency in Training Lab.")
        }
        return tips
    }
}
