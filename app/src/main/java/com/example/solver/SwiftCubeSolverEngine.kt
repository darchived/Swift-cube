package com.example.solver

import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import cs.min2phase.Search
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Unified SWIFT CUBE solver orchestrator with mandatory mathematical validation
 * and mandatory post-solve execution verification.
 *
 * Engines & Licenses:
 * - 2×2: Pure Kotlin meet-in-the-middle BFS (≤ 11 HTM moves, DBL fixed).
 * - 3×3: cs.min2phase.Search (Kociemba Two-Phase Algorithm by Chen Shuang, GPL-3.0,
 *        bundled via official WCA TNoodle scrambler-min2phase 0.19.2).
 * - 4×4–7×7: Honestly reported as unsupported in Phase 4.
 */
object SwiftCubeSolverEngine {

    const val SOLVER_2X2_NAME = "SWIFT 2×2 Optimal BFS (≤ 11 HTM)"
    const val SOLVER_3X3_NAME = "Kociemba Two-Phase (min2phase · GPL-3.0)"

    suspend fun solve(
        originalState: CubeState,
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
    ): SolveResult = withContext(dispatcher) {
        solveBlocking(originalState)
    }

    fun solveBlocking(originalState: CubeState): SolveResult {
        val snapshot = originalState.copy()
        val validation = CubeValidator.validate(snapshot)

        if (snapshot.size !in 2..3) {
            return SolveResult.UnsupportedSize(
                size = snapshot.size,
                reason = "Solving ${snapshot.size}×${snapshot.size} cubes is not yet supported in Phase 4. Only 2×2 and 3×3 have verified solvers right now.",
            )
        }

        if (!validation.isValidForSolver) {
            return SolveResult.InvalidState(validation)
        }

        if (snapshot.isSolved()) {
            return SolveResult.AlreadySolved(
                originalState = snapshot,
                solverName = if (snapshot.size == 2) SOLVER_2X2_NAME else SOLVER_3X3_NAME,
            )
        }

        val startMs = System.currentTimeMillis()
        val solverName: String
        val rawNotation: String

        when (snapshot.size) {
            2 -> {
                solverName = SOLVER_2X2_NAME
                val moves = TwoByTwoSolverEngine.solveClean(snapshot)
                    ?: return SolveResult.Failed("2×2 solver could not find a valid solution within depth 11.")
                rawNotation = moves.joinToString(" ")
            }
            3 -> {
                solverName = SOLVER_3X3_NAME
                val facelets = CubeValidator.toMin2PhaseFacelets(snapshot)
                    ?: return SolveResult.Failed("Could not encode 3×3 facelets for the solver.")
                val search = Search()
                val raw = search.solution(facelets, 21, 100_000, 1_000, 0)
                    ?.trim()
                    .orEmpty()
                if (raw.isEmpty() || raw.startsWith("Error")) {
                    return SolveResult.Failed("3×3 solver returned an error: ${raw.ifEmpty { "empty output" }}")
                }
                rawNotation = raw
            }
            else -> return SolveResult.UnsupportedSize(snapshot.size, "Unsupported cube size.")
        }

        val parsed = CubeState.parseMoveSequence(rawNotation, snapshot.size)
        if (parsed is MoveParseResult.Invalid) {
            return SolveResult.Failed("Generated solution contained invalid move notation: ${parsed.summary}")
        }
        val moves = (parsed as MoveParseResult.Valid).moves

        // MANDATORY VERIFICATION: execute every move on a fresh copy of originalState
        // and confirm every single face ends up solved.
        val verified = verifySolution(snapshot, moves)
        if (!verified) {
            return SolveResult.Failed(
                "Solution failed verification: executing '$rawNotation' did not solve the cube. Result rejected.",
            )
        }

        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        return SolveResult.Solved(
            originalState = snapshot,
            moves = moves,
            notation = moves.joinToString(" ") { it.canonicalToken },
            solverName = solverName,
            solveDurationMs = elapsed,
            verified = true,
        )
    }

    /**
     * Mandatory independent verifier: preserves [originalState], runs every move on a copy,
     * and returns true strictly iff the final cube state is solved.
     */
    fun verifySolution(originalState: CubeState, moves: List<com.example.timer.cube.ParsedCubeMove>): Boolean {
        val working = originalState.copy()
        for (move in moves) {
            working.applyParsedMove(move)
        }
        return working.isSolved()
    }
}
