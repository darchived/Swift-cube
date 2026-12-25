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
            ChallengeObjective.DAISY_SOLVED -> evaluateDaisy(state)
            ChallengeObjective.BOTTOM_CROSS_SOLVED -> evaluateBottomCross(state)
            ChallengeObjective.FIRST_LAYER_SOLVED -> evaluateFirstLayer(state)
            ChallengeObjective.F2L_SOLVED -> evaluateF2L(state)
            ChallengeObjective.TOP_CROSS_ORIENTED -> evaluateTopCrossOriented(state)
            ChallengeObjective.YELLOW_CROSS_ALIGNED_SIDES -> evaluateYellowCrossAligned(state)
            ChallengeObjective.YELLOW_CORNERS_POSITIONED -> evaluateYellowCornersPositioned(state)
            ChallengeObjective.OLL_FULL_FACE_SOLVED -> evaluateOllFullFace(state)
            ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED -> evaluateRouxLeftBlock(state)
            ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED -> evaluateRouxBothBlocks(state)
            ChallengeObjective.ROUX_CMLL_SOLVED -> evaluateRouxCmll(state)
            ChallengeObjective.ZZ_EOLINE_SOLVED -> evaluateZzEoLine(state)
            ChallengeObjective.PETRUS_2X2X2_DBL_SOLVED -> evaluatePetrus222Dbl(state)
            ChallengeObjective.EO_ALL_GOOD_OR_F2L -> evaluateEdgeOrientation(state)
            ChallengeObjective.ORTEGA_FIRST_FACE_2X2 -> evaluateOrtegaFirstFace2x2(state)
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

    private fun evaluateDaisy(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val n = state.size
        val mid = n / 2
        val uC = state.getSticker(CubeFace.U, mid, mid)
        val dC = state.getSticker(CubeFace.D, mid, mid)
        val distinctOpposites = uC != dC
        val petals = listOf(
            state.getSticker(CubeFace.U, 0, mid) == dC,
            state.getSticker(CubeFace.U, mid, 0) == dC,
            state.getSticker(CubeFace.U, mid, n - 1) == dC,
            state.getSticker(CubeFace.U, n - 1, mid) == dC,
        )
        val count = petals.count { it }
        val ok = distinctOpposites && count == 4
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) {
                "Daisy complete ($count/4 ${dC.label.lowercase()} petals around ${uC.label} center)."
            } else {
                "${dC.label} petals around ${uC.label} center: $count / 4"
            },
            subChecks = listOf(
                "UF edge on top matches D color" to petals[3],
                "UR edge on top matches D color" to petals[2],
                "UB edge on top matches D color" to petals[0],
                "UL edge on top matches D color" to petals[1],
            ),
        )
    }

    private fun evaluateYellowCrossAligned(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val (firstOk, secondOk) = isF2LComplete(state)
        val f2lOk = firstOk && secondOk
        val uC = state.getSticker(CubeFace.U, 1, 1)
        val fC = state.getSticker(CubeFace.F, 1, 1)
        val rC = state.getSticker(CubeFace.R, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)
        val lC = state.getSticker(CubeFace.L, 1, 1)
        val topOriented = state.getSticker(CubeFace.U, 0, 1) == uC &&
            state.getSticker(CubeFace.U, 1, 0) == uC &&
            state.getSticker(CubeFace.U, 1, 2) == uC &&
            state.getSticker(CubeFace.U, 2, 1) == uC
        val alignedCount = listOf(
            state.getSticker(CubeFace.F, 0, 1) == fC,
            state.getSticker(CubeFace.R, 0, 1) == rC,
            state.getSticker(CubeFace.B, 0, 1) == bC,
            state.getSticker(CubeFace.L, 0, 1) == lC,
        ).count { it }
        val ok = f2lOk && topOriented && alignedCount == 4
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) {
                "Top cross oriented and matched to all 4 side centers!"
            } else {
                "Top cross oriented: ${if (topOriented) "Yes" else "No"} · Aligned sides: $alignedCount/4 · F2L intact: ${if (f2lOk) "Yes" else "No"}"
            },
            subChecks = listOf(
                "F2L preserved" to f2lOk,
                "Top cross oriented" to topOriented,
                "All 4 side cross colors match centers ($alignedCount/4)" to (alignedCount == 4),
            ),
        )
    }

    private fun evaluateYellowCornersPositioned(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val crossAligned = evaluateYellowCrossAligned(state)
        val uC = state.getSticker(CubeFace.U, 1, 1)
        val fC = state.getSticker(CubeFace.F, 1, 1)
        val rC = state.getSticker(CubeFace.R, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)
        val lC = state.getSticker(CubeFace.L, 1, 1)

        fun cornerInSlot(s1: CubeColor, s2: CubeColor, s3: CubeColor, target: Set<CubeColor>): Boolean =
            setOf(s1, s2, s3) == target

        val ufrOk = cornerInSlot(
            state.getSticker(CubeFace.U, 2, 2),
            state.getSticker(CubeFace.F, 0, 2),
            state.getSticker(CubeFace.R, 0, 0),
            setOf(uC, fC, rC),
        )
        val uflOk = cornerInSlot(
            state.getSticker(CubeFace.U, 2, 0),
            state.getSticker(CubeFace.F, 0, 0),
            state.getSticker(CubeFace.L, 0, 2),
            setOf(uC, fC, lC),
        )
        val ubrOk = cornerInSlot(
            state.getSticker(CubeFace.U, 0, 2),
            state.getSticker(CubeFace.R, 0, 2),
            state.getSticker(CubeFace.B, 0, 0),
            setOf(uC, rC, bC),
        )
        val ublOk = cornerInSlot(
            state.getSticker(CubeFace.U, 0, 0),
            state.getSticker(CubeFace.L, 0, 0),
            state.getSticker(CubeFace.B, 0, 2),
            setOf(uC, lC, bC),
        )
        val positionedCount = listOf(ufrOk, uflOk, ubrOk, ublOk).count { it }
        val ok = crossAligned.isSatisfied && positionedCount == 4
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) {
                "All 4 last-layer corners are in their correct home slots!"
            } else {
                "Corners in home slots: $positionedCount / 4 · Cross aligned: ${if (crossAligned.isSatisfied) "Yes" else "No"}"
            },
            subChecks = listOf(
                "Cross oriented & side-aligned with F2L intact" to crossAligned.isSatisfied,
                "All 4 U corners in correct home slots ($positionedCount/4)" to (positionedCount == 4),
            ),
        )
    }

    private fun isRouxLeftBlockSolved(state: CubeState): Boolean {
        val lC = state.getSticker(CubeFace.L, 1, 1)
        val dC = state.getSticker(CubeFace.D, 1, 1)
        val fC = state.getSticker(CubeFace.F, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)
        val lBlockOk = (1..2).all { r -> (0..2).all { c -> state.getSticker(CubeFace.L, r, c) == lC } }
        val dColOk = (0..2).all { r -> state.getSticker(CubeFace.D, r, 0) == dC }
        val fSideOk = state.getSticker(CubeFace.F, 1, 0) == fC && state.getSticker(CubeFace.F, 2, 0) == fC
        val bSideOk = state.getSticker(CubeFace.B, 1, 2) == bC && state.getSticker(CubeFace.B, 2, 2) == bC
        return lBlockOk && dColOk && fSideOk && bSideOk
    }

    private fun isRouxRightBlockSolved(state: CubeState): Boolean {
        val rC = state.getSticker(CubeFace.R, 1, 1)
        val dC = state.getSticker(CubeFace.D, 1, 1)
        val fC = state.getSticker(CubeFace.F, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)
        val rBlockOk = (1..2).all { r -> (0..2).all { c -> state.getSticker(CubeFace.R, r, c) == rC } }
        val dColOk = (0..2).all { r -> state.getSticker(CubeFace.D, r, 2) == dC }
        val fSideOk = state.getSticker(CubeFace.F, 1, 2) == fC && state.getSticker(CubeFace.F, 2, 2) == fC
        val bSideOk = state.getSticker(CubeFace.B, 1, 0) == bC && state.getSticker(CubeFace.B, 2, 0) == bC
        return rBlockOk && dColOk && fSideOk && bSideOk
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

    private fun evaluateRouxBothBlocks(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val leftOk = isRouxLeftBlockSolved(state)
        val rightOk = isRouxRightBlockSolved(state)
        val ok = leftOk && rightOk
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) "Both Roux 1×2×3 blocks solved (M-slice & U free)." else "Build Left 1×2×3 (${if (leftOk) "Done" else "Pending"}) & Right 1×2×3 (${if (rightOk) "Done" else "Pending"}).",
            subChecks = listOf(
                "First Block (Left 1×2×3)" to leftOk,
                "Second Block (Right 1×2×3)" to rightOk,
            ),
        )
    }

    private fun evaluateRouxCmll(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val blocksOk = isRouxLeftBlockSolved(state) && isRouxRightBlockSolved(state)
        val aufMatch = listOf("", "U", "U'", "U2").any { auf ->
            val t = if (auf.isEmpty()) state else state.applyScramble(auf)
            val uC = t.getSticker(CubeFace.U, 1, 1)
            val fC = t.getSticker(CubeFace.F, 1, 1)
            val rC = t.getSticker(CubeFace.R, 1, 1)
            val bC = t.getSticker(CubeFace.B, 1, 1)
            val lC = t.getSticker(CubeFace.L, 1, 1)
            val topCornersOk = listOf(0 to 0, 0 to 2, 2 to 0, 2 to 2).all { (r, c) ->
                t.getSticker(CubeFace.U, r, c) == uC
            }
            val sideCornersOk =
                t.getSticker(CubeFace.F, 0, 0) == fC && t.getSticker(CubeFace.F, 0, 2) == fC &&
                    t.getSticker(CubeFace.R, 0, 0) == rC && t.getSticker(CubeFace.R, 0, 2) == rC &&
                    t.getSticker(CubeFace.B, 0, 0) == bC && t.getSticker(CubeFace.B, 0, 2) == bC &&
                    t.getSticker(CubeFace.L, 0, 0) == lC && t.getSticker(CubeFace.L, 0, 2) == lC
            topCornersOk && sideCornersOk
        }
        val ok = blocksOk && aufMatch
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) {
                "CMLL complete (both 1×2×3 blocks + all U corners solved; M edges free for LSE)."
            } else {
                "Blocks intact: ${if (blocksOk) "Yes" else "No"} · U corners solved (AUF allowed): ${if (aufMatch) "Yes" else "No"}"
            },
            subChecks = listOf(
                "Left & Right 1×2×3 blocks preserved" to blocksOk,
                "All 4 U corners oriented & permuted (M edges free)" to aufMatch,
            ),
        )
    }

    private fun evaluateZzEoLine(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val eo = evaluateEdgeOrientation(state)
        val dC = state.getSticker(CubeFace.D, 1, 1)
        val fC = state.getSticker(CubeFace.F, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)
        val dfOk = state.getSticker(CubeFace.D, 0, 1) == dC && state.getSticker(CubeFace.F, 2, 1) == fC
        val dbOk = state.getSticker(CubeFace.D, 2, 1) == dC && state.getSticker(CubeFace.B, 2, 1) == bC
        val ok = eo.isSatisfied && dfOk && dbOk
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) {
                "EOLine complete! All 12 edges oriented + DF/DB line placed."
            } else {
                "EO: ${countOrientedEdges(state)}/12 · DF: ${if (dfOk) "Yes" else "No"} · DB: ${if (dbOk) "Yes" else "No"}"
            },
            subChecks = listOf(
                "All 12 edges oriented (good)" to eo.isSatisfied,
                "DF line edge placed" to dfOk,
                "DB line edge placed" to dbOk,
            ),
        )
    }

    private fun evaluateOrtegaFirstFace2x2(state: CubeState): ObjectiveEvaluationResult {
        if (state.size != 2) return evaluateFullSolved(state)
        val ref = state.getSticker(CubeFace.D, 0, 0)
        val dSolid = (0 until 2).all { r -> (0 until 2).all { c -> state.getSticker(CubeFace.D, r, c) == ref } }
        return ObjectiveEvaluationResult(
            isSatisfied = dSolid,
            statusLine = if (dSolid) {
                "First face (${ref.label}) built on bottom (side bars solved in PBL)."
            } else {
                "Build any single solid color face on Bottom (D) without worrying about side bars."
            },
            subChecks = listOf("Bottom (D) face uniform solid color" to dSolid),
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
     * Checks ZZ / Petrus edge orientation assuming standard WCA cube axis
     * (U/D = White/Yellow, F/B = Green/Blue). Returns satisfied when all 12 edges are GOOD.
     */
    private fun evaluateEdgeOrientation(state: CubeState): ObjectiveEvaluationResult {
        if (state.size < 3) return evaluateFullSolved(state)
        val goodCount = countOrientedEdges(state)
        val uC = state.getSticker(CubeFace.U, 1, 1)
        val dC = state.getSticker(CubeFace.D, 1, 1)
        val fC = state.getSticker(CubeFace.F, 1, 1)
        val bC = state.getSticker(CubeFace.B, 1, 1)
        val centersOk = (uC == CubeColor.WHITE || uC == CubeColor.YELLOW) &&
            (dC == CubeColor.WHITE || dC == CubeColor.YELLOW) &&
            uC != dC &&
            (fC == CubeColor.GREEN || fC == CubeColor.BLUE) &&
            (bC == CubeColor.GREEN || bC == CubeColor.BLUE) &&
            fC != bC
        val ok = centersOk && goodCount == 12
        return ObjectiveEvaluationResult(
            isSatisfied = ok,
            statusLine = if (ok) {
                "All 12 edges oriented! Ready for rotationless <R, U, L> turns."
            } else {
                "Oriented (good) edges: $goodCount / 12${if (!centersOk) " (keep White/Yellow U-D, Green/Blue F-B)" else ""}"
            },
            subChecks = listOf(
                "Standard EO orientation (U/D White-Yellow, F/B Green-Blue)" to centersOk,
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
