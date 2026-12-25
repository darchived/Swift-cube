package com.example.training

import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import com.example.timer.model.CubeEvent
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService

/**
 * Pure-Kotlin exact 3×3 Cross solver & practice scramble engine.
 *
 * The 4 bottom-layer cross edges have `12 * 11 * 10 * 9 * 16 = 190,080` valid states,
 * embedded inside `24^4 = 331,776` slots. Precomputing a single BFS table from the solved
 * cross state once yields instant, mathematically 100% optimal HTM solutions (`<= 8` moves)
 * for ANY valid 3×3 scramble regardless of D-center color (Yellow or White via z2).
 */
object CrossSolverEngine {

    private val htmTokens = arrayOf(
        "U", "U2", "U'",
        "D", "D2", "D'",
        "R", "R2", "R'",
        "L", "L2", "L'",
        "F", "F2", "F'",
        "B", "B2", "B'",
    )

    // Inverse index in `htmTokens` for each move index 0..17
    private val inverseMoveIdx = IntArray(18) { m ->
        val face = m / 3
        val offset = m % 3
        val invOffset = when (offset) {
            0 -> 2
            2 -> 0
            else -> 1
        }
        face * 3 + invOffset
    }

    private val parsedHtmMoves: List<ParsedCubeMove> = htmTokens.map { token ->
        CubeState.parseSingleMove(token, 3)!!
    }

    private data class EdgeSlotDef(
        val f1: CubeFace,
        val r1: Int,
        val c1: Int,
        val f2: CubeFace,
        val r2: Int,
        val c2: Int,
    )

    // Slots 0..3 are the 4 target bottom Cross edges (DF, DR, DB, DL).
    private val edgeSlots = arrayOf(
        EdgeSlotDef(CubeFace.D, 0, 1, CubeFace.F, 2, 1), // 0: DF
        EdgeSlotDef(CubeFace.D, 1, 2, CubeFace.R, 2, 1), // 1: DR
        EdgeSlotDef(CubeFace.D, 2, 1, CubeFace.B, 2, 1), // 2: DB
        EdgeSlotDef(CubeFace.D, 1, 0, CubeFace.L, 2, 1), // 3: DL
        EdgeSlotDef(CubeFace.U, 2, 1, CubeFace.F, 0, 1), // 4: UF
        EdgeSlotDef(CubeFace.U, 1, 2, CubeFace.R, 0, 1), // 5: UR
        EdgeSlotDef(CubeFace.U, 0, 1, CubeFace.B, 0, 1), // 6: UB
        EdgeSlotDef(CubeFace.U, 1, 0, CubeFace.L, 0, 1), // 7: UL
        EdgeSlotDef(CubeFace.F, 1, 2, CubeFace.R, 1, 0), // 8: FR
        EdgeSlotDef(CubeFace.F, 1, 0, CubeFace.L, 1, 2), // 9: FL
        EdgeSlotDef(CubeFace.B, 1, 0, CubeFace.R, 1, 2), // 10: BR
        EdgeSlotDef(CubeFace.B, 1, 2, CubeFace.L, 1, 0), // 11: BL
    )

    private const val TABLE_SIZE = 24 * 24 * 24 * 24 // 331,776

    private val edgeTransition: IntArray by lazy { buildEdgeTransitionTable() }
    private val bfsParentMove: ByteArray by lazy { buildFullCrossBfsTable() }

    private fun buildEdgeTransitionTable(): IntArray {
        val solved = CubeState.solved(3)
        val homePrimary = Array(12) { slot ->
            val def = edgeSlots[slot]
            solved.getSticker(def.f1, def.r1, def.c1)
        }
        val homeSecondary = Array(12) { slot ->
            val def = edgeSlots[slot]
            solved.getSticker(def.f2, def.r2, def.c2)
        }

        val table = IntArray(18 * 24)
        for (m in 0 until 18) {
            val moved = solved.applyParsedMoveImmutable(parsedHtmMoves[m])
            for (slot in 0 until 12) {
                val def = edgeSlots[slot]
                val c1 = moved.getSticker(def.f1, def.r1, def.c1)
                val c2 = moved.getSticker(def.f2, def.r2, def.c2)

                var origSlot = -1
                var flipped = 0
                for (cand in 0 until 12) {
                    if (c1 == homePrimary[cand] && c2 == homeSecondary[cand]) {
                        origSlot = cand
                        flipped = 0
                        break
                    } else if (c1 == homeSecondary[cand] && c2 == homePrimary[cand]) {
                        origSlot = cand
                        flipped = 1
                        break
                    }
                }
                // `m` maps edge (origSlot, 0) -> (slot, flipped) and (origSlot, 1) -> (slot, 1 - flipped)
                table[m * 24 + origSlot * 2] = slot * 2 + flipped
                table[m * 24 + origSlot * 2 + 1] = slot * 2 + (flipped xor 1)
            }
        }
        return table
    }

    private fun encodeState(e0: Int, e1: Int, e2: Int, e3: Int): Int =
        ((e0 * 24 + e1) * 24 + e2) * 24 + e3

    private fun buildFullCrossBfsTable(): ByteArray {
        val parentMove = ByteArray(TABLE_SIZE) { -1 }
        val solvedCode = encodeState(0, 2, 4, 6)
        parentMove[solvedCode] = -2 // Root sentinel

        val queue = IntArray(195_000)
        var head = 0
        var tail = 0
        queue[tail++] = solvedCode

        val trans = edgeTransition
        while (head < tail) {
            val cur = queue[head++]
            val e3 = cur % 24
            val t2 = cur / 24
            val e2 = t2 % 24
            val t1 = t2 / 24
            val e1 = t1 % 24
            val e0 = t1 / 24

            for (m in 0 until 18) {
                val base = m * 24
                val ne0 = trans[base + e0]
                val ne1 = trans[base + e1]
                val ne2 = trans[base + e2]
                val ne3 = trans[base + e3]
                val nextCode = ((ne0 * 24 + ne1) * 24 + ne2) * 24 + ne3
                if (parentMove[nextCode] == (-1).toByte()) {
                    // Applying inverse(m) moves `nextCode` one step closer to `solvedCode`.
                    parentMove[nextCode] = inverseMoveIdx[m].toByte()
                    queue[tail++] = nextCode
                }
            }
        }
        return parentMove
    }

    fun extractCrossStateIndex(state: CubeState): Int? {
        if (state.size != 3) return null
        val dC = state.getSticker(CubeFace.D, 1, 1)
        val targets = arrayOf(
            dC to state.getSticker(CubeFace.F, 1, 1),
            dC to state.getSticker(CubeFace.R, 1, 1),
            dC to state.getSticker(CubeFace.B, 1, 1),
            dC to state.getSticker(CubeFace.L, 1, 1),
        )
        // Ensure distinct target colors
        if (targets.map { it.second }.distinct().size != 4) return null
        if (targets.any { it.second == dC }) return null

        val found = IntArray(4) { -1 }
        for (slot in 0 until 12) {
            val def = edgeSlots[slot]
            val c1 = state.getSticker(def.f1, def.r1, def.c1)
            val c2 = state.getSticker(def.f2, def.r2, def.c2)
            for (k in 0 until 4) {
                val (td, ts) = targets[k]
                if (c1 == td && c2 == ts) {
                    found[k] = slot * 2
                } else if (c1 == ts && c2 == td) {
                    found[k] = slot * 2 + 1
                }
            }
        }
        if (found.any { it < 0 }) return null
        return encodeState(found[0], found[1], found[2], found[3])
    }

    /**
     * Returns an exact optimal HTM sequence (<= 8 moves) solving the 4 bottom cross edges
     * relative to current stationary centers, verified against CubeGoalEvaluator.
     */
    fun findOptimalCross(state: CubeState): List<ParsedCubeMove> {
        if (state.size != 3) return emptyList()
        if (CubeGoalEvaluator.evaluate(state, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied) {
            return emptyList()
        }
        var code = extractCrossStateIndex(state) ?: return emptyList()
        val table = bfsParentMove
        val trans = edgeTransition
        if (table[code] == (-1).toByte()) return emptyList()

        val result = ArrayList<ParsedCubeMove>(8)
        var guard = 0
        while (guard < 12) {
            val moveByte = table[code].toInt()
            if (moveByte == -2 || moveByte < 0) break
            result.add(parsedHtmMoves[moveByte])

            val e3 = code % 24
            val t2 = code / 24
            val e2 = t2 % 24
            val t1 = t2 / 24
            val e1 = t1 % 24
            val e0 = t1 / 24
            val base = moveByte * 24
            code = encodeState(trans[base + e0], trans[base + e1], trans[base + e2], trans[base + e3])
            guard++
        }

        // Always verify returned solution on a fresh CubeState copy.
        var verify = state
        result.forEach { verify = verify.applyParsedMoveImmutable(it) }
        return if (CubeGoalEvaluator.evaluate(verify, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied) {
            result
        } else {
            emptyList()
        }
    }

    data class CrossScrambleCase(
        val displayScramble: String,
        val initialState: CubeState,
        val optimalMoves: List<ParsedCubeMove>,
        val difficulty: TrainingDifficulty,
        val isTnoodle: Boolean,
    )

    private val easyScrambleBank = listOf(
        "R2 D'",
        "F' R U' R'",
        "L2 U R2 D",
        "U F2 R' D2",
        "R U' F2 D'",
        "L' F D' R2",
    )

    private val mediumScrambleBank = listOf(
        "R' U F2 L D' B",
        "F R' U2 L' D B2",
        "U2 R F' D L2 B'",
        "L F2 U' R D2 B",
        "B' R2 U F' L' D2",
        "D' R U2 F L2 B'",
    )

    suspend fun generatePracticeCase(
        difficulty: TrainingDifficulty,
        scrambleService: ScrambleService,
        presetIndex: Int = 0,
    ): CrossScrambleCase {
        return when (difficulty) {
            TrainingDifficulty.EASY -> {
                val alg = easyScrambleBank[Math.floorMod(presetIndex, easyScrambleBank.size)]
                // Apply z2 so White sits on D (standard speedcubing Cross-on-Bottom practice).
                val state = CubeState.solved(3).applyScramble("z2 $alg")
                val optimal = findOptimalCross(state)
                CrossScrambleCase(
                    displayScramble = alg,
                    initialState = state,
                    optimalMoves = optimal,
                    difficulty = difficulty,
                    isTnoodle = false,
                )
            }
            TrainingDifficulty.MEDIUM -> {
                val alg = mediumScrambleBank[Math.floorMod(presetIndex, mediumScrambleBank.size)]
                val state = CubeState.solved(3).applyScramble("z2 $alg")
                val optimal = findOptimalCross(state)
                CrossScrambleCase(
                    displayScramble = alg,
                    initialState = state,
                    optimalMoves = optimal,
                    difficulty = difficulty,
                    isTnoodle = false,
                )
            }
            TrainingDifficulty.FULL_SCRAMBLE -> {
                val res = scrambleService.generate(CubeEvent.THREE)
                val notation = when (res) {
                    is ScrambleResult.Success -> res.notation
                    is ScrambleResult.Unavailable -> "R U2 F' L D2 B' R2 U F D'"
                }
                // Apply z2 first so White becomes the D face (Cross on Bottom).
                val state = CubeState.solved(3).applyScramble("z2 $notation")
                val optimal = findOptimalCross(state)
                CrossScrambleCase(
                    displayScramble = notation,
                    initialState = state,
                    optimalMoves = optimal,
                    difficulty = difficulty,
                    isTnoodle = res is ScrambleResult.Success,
                )
            }
        }
    }

    fun countCrossEdgesSolved(state: CubeState): Int {
        if (state.size < 3) return 0
        return CubeGoalEvaluator.evaluate(state, ChallengeObjective.BOTTOM_CROSS_SOLVED)
            .subChecks.count { it.second }
    }
}
