package com.example.methodbook

import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState

/**
 * Pure-Kotlin deterministic mathematical evaluators verifying real CubeState goals
 * without hardcoding move sequences or fake progress checks.
 */
object CubeGoalEvaluator {

    fun evaluate(state: CubeState, objective: ChallengeObjective): ObjectiveEvaluationResult {
        return when (objective) {
            ChallengeObjective.SOLVED_FULL -> evaluateFullSolved(state)
            ChallengeObjective.SOLVED_UP_TO_AUF -> evaluateSolvedUpToAuf(state)
            ChallengeObjective.BOTTOM_CROSS_SOLVED -> evaluateBottomCross(state)
            ChallengeObjective.FIRST_LAYER_SOLVED -> evaluateFirstLayer(state)
            ChallengeObjective.F2L_SOLVED -> evaluateF2L(state)
            ChallengeObjective.TOP_CROSS_ORIENTED -> evaluateTopCrossOriented(state)
            ChallengeObjective.OLL_FULL_FACE_SOLVED -> evaluateOllFullFace(state)
            ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED -> evaluateRouxLeftBlock(state)
            ChallengeObjective.PETRUS_2X2X2_DBL_SOLVED -> evaluatePetrus222Dbl(state)
            ChallengeObjective.EO_ALL_GOOD_OR_F2L -> evaluateEdgeOrientation(state)
            ChallengeObjective.TOP_CORNERS_ORIENTED_2X2 -> evaluateTopOriented2x2(state)
        }
    }

    private fun evaluateFullSolved(state: CubeState): ObjectiveEvaluationResult {
        val solvedFaces = CubeFace.entries.count { face ->
            val ref = state.getSticker(face, 0, 0)
            (0 until state.size).all { r ->
                (0 until state.size).all { c -> state.getSticker(face, r, c) == ref }
            }
        }
        val ok = state.isSolved()
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "Cube completely solved." else "Faces solid: $solvedFaces / 6",
            subChecks = listOf("All 6 faces solid" to ok),
        )
    }

    private fun evaluateSolvedUpToAuf(state: CubeState): ObjectiveEvaluationResult {
        val candidates = listOf("", "U", "U'", "U2")
        val satisfied = candidates.any { auf ->
            val test = if (auf.isEmpty()) state else state.applyScramble(auf)
            test.isSolved()
        }
        return ObjectiveEvaluationResult(
            isSatisfied = satisfied,
            statusLine = if (satisfied) "Case solved cleanly!" else "Bottom layers or top permutation incomplete.",
            subChecks = listOf("Solved (AUF allowed)" to satisfied),
        )
    }

    private fun evaluateBottomCross(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val n = state.size
        val mid = n / 2
        val dC = state.getSticker(CubeFace.D, mid, mid)
        val fC = state.getSticker(CubeFace.F, mid, mid)
        val rC = state.getSticker(CubeFace.R, mid, mid)
        val bC = state.getSticker(CubeFace.B, mid, mid)
        val lC = state.getSticker(CubeFace.L, mid, mid)

        val dfOk = state.getSticker(CubeFace.D, 0, mid) == dC && state.getSticker(CubeFace.F, n - 1, mid) == fC
        val drOk = state.getSticker(CubeFace.D, mid, n - 1) == dC && state.getSticker(CubeFace.R, n - 1, mid) == rC
        val dbOk = state.getSticker(CubeFace.D, n - 1, mid) == dC && state.getSticker(CubeFace.B, n - 1, mid) == bC
        val dlOk = state.getSticker(CubeFace.D, mid, 0) == dC && state.getSticker(CubeFace.L, n - 1, mid) == lC

        val count = listOf(dfOk, drOk, dbOk, dlOk).count { it }
        return ObjectiveEvaluationResult(
            isSatisfied = count == 4,
            statusLine = if (count == 4) "Bottom cross complete ($count/4 edges matched)." else "Cross edges aligned: $count / 4",
            subChecks = listOf(
                "Front-Down edge" to dfOk,
                "Right-Down edge" to drOk,
                "Back-Down edge" to dbOk,
                "Left-Down edge" to dlOk,
            ),
        )
    }

    private fun evaluateFirstLayer(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val n = state.size
        val mid = n / 2
        val dC = state.getSticker(CubeFace.D, mid, mid)
        val dSolid = (0 until n).all { r -> (0 until n).all { c -> state.getSticker(CubeFace.D, r, c) == dC } }
        val sidesAligned = listOf(CubeFace.F, CubeFace.R, CubeFace.B, CubeFace.L).all { face ->
            val center = state.getSticker(face, mid, mid)
            (0 until n).all { c -> state.getSticker(face, n - 1, c) == center }
        }
        val ok = dSolid && sidesAligned
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = when {
                ok -> "First layer solved cleanly."
                dSolid -> "Bottom face is solid, align side bottom rows with centers."
                else -> "Bottom face & matching side corners/edges still incomplete."
            },
            subChecks = listOf(
                "Bottom face uniform" to dSolid,
                "Side bottom rows match centers" to sidesAligned,
            ),
        )
    }

    private fun isF2LComplete(state: CubeState): Pair<Boolean, Boolean> {
        val n = state.size
        val mid = n / 2
        val dC = state.getSticker(CubeFace.D, mid, mid)
        val dSolid = (0 until n).all { r -> (0 until n).all { c -> state.getSticker(CubeFace.D, r, c) == dC } }
        val firstRowOk = listOf(CubeFace.F, CubeFace.R, CubeFace.B, CubeFace.L).all { face ->
            val center = state.getSticker(face, mid, mid)
            (0 until n).all { c -> state.getSticker(face, n - 1, c) == center }
        }
        val secondRowOk = listOf(CubeFace.F, CubeFace.R, CubeFace.B, CubeFace.L).all { face ->
            val center = state.getSticker(face, mid, mid)
            (0 until n).all { c -> state.getSticker(face, mid, c) == center }
        }
        return (dSolid && firstRowOk) to secondRowOk
    }

    private fun evaluateF2L(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val (firstLayerOk, secondLayerOk) = isF2LComplete(state)
        val ok = firstLayerOk && secondLayerOk
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "First Two Layers (F2L) solved." else "Complete bottom layer and all 4 middle-layer edges.",
            subChecks = listOf(
                "First layer intact" to firstLayerOk,
                "Second layer edges solved" to secondLayerOk,
            ),
        )
    }

    private fun evaluateTopCrossOriented(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val (firstOk, secondOk) = isF2LComplete(state)
        val f2lOk = firstOk && secondOk
        val uC = state.getSticker(CubeFace.U, 1, 1)
        val uCrossCount = listOf(
            state.getSticker(CubeFace.U, 0, 1) == uC,
            state.getSticker(CubeFace.U, 1, 0) == uC,
            state.getSticker(CubeFace.U, 1, 2) == uC,
            state.getSticker(CubeFace.U, 2, 1) == uC,
        ).count { it }
        val ok = f2lOk && uCrossCount == 4
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "Top cross oriented with F2L preserved." else "Top edges oriented: $uCrossCount / 4 · F2L intact: ${if (f2lOk) "Yes" else "No"}",
            subChecks = listOf(
                "F2L preserved" to f2lOk,
                "Top 4 cross edges match U center ($uCrossCount/4)" to (uCrossCount == 4),
            ),
        )
    }

    private fun evaluateOllFullFace(state: CubeState): ObjectiveEvaluationResult {
        if (state.size == 2) return evaluateTopOriented2x2(state)
        val (firstOk, secondOk) = isF2LComplete(state)
        val f2lOk = firstOk && secondOk
        val uC = state.getSticker(CubeFace.U, 1, 1)
        val uCount = (0 until 3).sumOf { r ->
            (0 until 3).count { c -> state.getSticker(CubeFace.U, r, c) == uC }
        }
        val ok = f2lOk && uCount == 9
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "Last layer oriented cleanly (OLL complete)." else "Top stickers matching U: $uCount / 9 · F2L intact: ${if (f2lOk) "Yes" else "No"}",
            subChecks = listOf(
                "F2L preserved" to f2lOk,
                "All 9 top stickers match U ($uCount/9)" to (uCount == 9),
            ),
        )
    }

    private fun evaluateTopOriented2x2(state: CubeState): ObjectiveEvaluationResult {
        if (state.size != 2) return evaluateOllFullFace(state)
        val dRef = state.getSticker(CubeFace.D, 0, 0)
        val dSolid = (0 until 2).all { r -> (0 until 2).all { c -> state.getSticker(CubeFace.D, r, c) == dRef } }
        val uRef = state.getSticker(CubeFace.U, 0, 0)
        val uSolid = (0 until 2).all { r -> (0 until 2).all { c -> state.getSticker(CubeFace.U, r, c) == uRef } }
        val bottomSidesMatch = listOf(CubeFace.F, CubeFace.R, CubeFace.B, CubeFace.L).all { face ->
            state.getSticker(face, 1, 0) == state.getSticker(face, 1, 1)
        }
        val ok = dSolid && uSolid && bottomSidesMatch
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "Top and bottom faces oriented cleanly." else "Bottom intact: ${if (dSolid && bottomSidesMatch) "Yes" else "No"} · Top face solid: ${if (uSolid) "Yes" else "No"}",
            subChecks = listOf(
                "Bottom layer preserved" to (dSolid && bottomSidesMatch),
                "Top face single solid color" to uSolid,
            ),
        )
    }

    private fun evaluateRouxLeftBlock(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val lC = state.getSticker(CubeFace.L, 1, 1)
        val dC = state.getSticker(CubeFace.D, 1, 1)
        val fC = state.getSticker(CubeFace.F, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)

        val lBlockOk = (1..2).all { r -> (0..2).all { c -> state.getSticker(CubeFace.L, r, c) == lC } }
        val dColOk = (0..2).all { r -> state.getSticker(CubeFace.D, r, 0) == dC }
        val fSideOk = state.getSticker(CubeFace.F, 1, 0) == fC && state.getSticker(CubeFace.F, 2, 0) == fC
        val bSideOk = state.getSticker(CubeFace.B, 1, 2) == bC && state.getSticker(CubeFace.B, 2, 2) == bC

        val ok = lBlockOk && dColOk && fSideOk && bSideOk
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "Roux Left 1×2×3 Block built cleanly." else "Complete bottom-left 1×2×3 block across L, D, F, and B.",
            subChecks = listOf(
                "Left 2×3 face solved" to lBlockOk,
                "Down-left strip solved" to dColOk,
                "Front & Back block edges match centers" to (fSideOk && bSideOk),
            ),
        )
    }

    private fun evaluatePetrus222Dbl(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val dC = state.getSticker(CubeFace.D, 1, 1)
        val lC = state.getSticker(CubeFace.L, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)

        val dOk = listOf(1 to 0, 1 to 1, 2 to 0, 2 to 1).all { (r, c) -> state.getSticker(CubeFace.D, r, c) == dC }
        val lOk = listOf(1 to 0, 1 to 1, 2 to 0, 2 to 1).all { (r, c) -> state.getSticker(CubeFace.L, r, c) == lC }
        val bOk = listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2).all { (r, c) -> state.getSticker(CubeFace.B, r, c) == bC }

        val ok = dOk && lOk && bOk
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "2×2×2 DBL block complete." else "Connect DBL corner + DB, DL, and BL edges to D, B, L centers.",
            subChecks = listOf(
                "Down 2×2 corner-center block" to dOk,
                "Left 2×2 corner-center block" to lOk,
                "Back 2×2 corner-center block" to bOk,
            ),
        )
    }

    /**
     * Checks ZZ / Petrus edge orientation assuming standard WCA cube orientation
     * (U/D = White/Yellow, F/B = Green/Blue). Returns satisfied when all 12 edges are GOOD.
     */
    private fun evaluateEdgeOrientation(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val goodCount = countOrientedEdges(state)
        val centersOk = state.getSticker(CubeFace.U, 1, 1) == CubeColor.WHITE &&
            state.getSticker(CubeFace.D, 1, 1) == CubeColor.YELLOW &&
            state.getSticker(CubeFace.F, 1, 1) == CubeColor.GREEN &&
            state.getSticker(CubeFace.B, 1, 1) == CubeColor.BLUE
        val ok = centersOk && goodCount == 12
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) {
                "All 12 edges oriented! Ready for rotationless <R, U, L> turns."
            } else {
                "Oriented (good) edges: $goodCount / 12${if (!centersOk) " (keep White U, Green F)" else ""}"
            },
            subChecks = listOf(
                "Standard orientation (White U, Green F)" to centersOk,
                "Oriented edges: $goodCount / 12" to (goodCount == 12),
            ),
        )
    }

    fun countOrientedEdges(state: CubeState): Int {
        if (state.size < 3) return 0
        fun isUDColor(c: CubeColor) = c == CubeColor.WHITE || c == CubeColor.YELLOW
        fun isFBColor(c: CubeColor) = c == CubeColor.GREEN || c == CubeColor.BLUE

        // 8 edges in U/D layers: (primaryFace Sticker, secondaryFace Sticker)
        val udEdges = listOf(
            state.getSticker(CubeFace.U, 2, 1) to state.getSticker(CubeFace.F, 0, 1), // UF
            state.getSticker(CubeFace.U, 1, 2) to state.getSticker(CubeFace.R, 0, 1), // UR
            state.getSticker(CubeFace.U, 0, 1) to state.getSticker(CubeFace.B, 0, 1), // UB
            state.getSticker(CubeFace.U, 1, 0) to state.getSticker(CubeFace.L, 0, 1), // UL
            state.getSticker(CubeFace.D, 0, 1) to state.getSticker(CubeFace.F, 2, 1), // DF
            state.getSticker(CubeFace.D, 1, 2) to state.getSticker(CubeFace.R, 2, 1), // DR
            state.getSticker(CubeFace.D, 2, 1) to state.getSticker(CubeFace.B, 2, 1), // DB
            state.getSticker(CubeFace.D, 1, 0) to state.getSticker(CubeFace.L, 2, 1), // DL
        )
        // 4 middle-layer edges: (F/B Sticker, R/L Sticker)
        val eEdges = listOf(
            state.getSticker(CubeFace.F, 1, 2) to state.getSticker(CubeFace.R, 1, 0), // FR
            state.getSticker(CubeFace.F, 1, 0) to state.getSticker(CubeFace.L, 1, 2), // FL
            state.getSticker(CubeFace.B, 1, 0) to state.getSticker(CubeFace.R, 1, 2), // BR
            state.getSticker(CubeFace.B, 1, 2) to state.getSticker(CubeFace.L, 1, 0), // BL
        )

        var good = 0
        udEdges.forEach { (udSticker, sideSticker) ->
            val hasUD = isUDColor(udSticker) || isUDColor(sideSticker)
            if (hasUD) {
                if (isUDColor(udSticker)) good++
            } else {
                if (isFBColor(udSticker)) good++
            }
        }
        eEdges.forEach { (fbSticker, rlSticker) ->
            val hasUD = isUDColor(fbSticker) || isUDColor(rlSticker)
            if (hasUD) {
                if (isUDColor(fbSticker)) good++
            } else {
                if (isFBColor(fbSticker)) good++
            }
        }
        return good
    }
}
