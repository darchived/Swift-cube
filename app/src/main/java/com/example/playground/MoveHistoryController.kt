package com.example.playground

import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove

/**
 * Single source of truth for the interactive cube's state and move history.
 *
 * The rendered cube state is strictly derived from [baseState] + [moves].take([cursor]),
 * guaranteeing that undo, redo, jump-to-index, reset, and replay can never desynchronize.
 */
data class MoveHistorySnapshot(
    val cubeSize: Int,
    val baseState: CubeState,
    val moves: List<ParsedCubeMove>,
    val cursor: Int,
    val currentState: CubeState,
) {
    val canUndo: Boolean get() = cursor > 0
    val canRedo: Boolean get() = cursor < moves.size
    val lastAppliedMove: ParsedCubeMove? get() = if (cursor > 0) moves[cursor - 1] else null
    val isSolved: Boolean get() = currentState.isSolved()
    val appliedNotation: String
        get() = moves.take(cursor).joinToString(" ") { it.raw }
}

class MoveHistoryController(initialSize: Int = 3) {
    private var baseState: CubeState = CubeState.solved(initialSize.coerceIn(2, 7))
    private val moves: MutableList<ParsedCubeMove> = mutableListOf()
    private var cursor: Int = 0
    private var currentState: CubeState = baseState.copy()

    fun snapshot(): MoveHistorySnapshot = MoveHistorySnapshot(
        cubeSize = baseState.size,
        baseState = baseState.copy(),
        moves = moves.toList(),
        cursor = cursor,
        currentState = currentState.copy(),
    )

    fun applyMove(move: ParsedCubeMove): MoveHistorySnapshot {
        // Truncate redo branch when diverging from a historical state.
        if (cursor < moves.size) {
            moves.subList(cursor, moves.size).clear()
        }
        moves.add(move)
        cursor = moves.size
        currentState = currentState.applyParsedMoveImmutable(move)
        return snapshot()
    }

    fun applyMoves(sequence: List<ParsedCubeMove>): MoveHistorySnapshot {
        if (sequence.isEmpty()) return snapshot()
        if (cursor < moves.size) {
            moves.subList(cursor, moves.size).clear()
        }
        var state = currentState
        sequence.forEach { move ->
            moves.add(move)
            state = state.applyParsedMoveImmutable(move)
        }
        cursor = moves.size
        currentState = state
        return snapshot()
    }

    fun undo(): Pair<ParsedCubeMove?, MoveHistorySnapshot> {
        if (cursor <= 0) return null to snapshot()
        val undone = moves[cursor - 1]
        cursor -= 1
        recomputeFromBase()
        return undone to snapshot()
    }

    fun redo(): Pair<ParsedCubeMove?, MoveHistorySnapshot> {
        if (cursor >= moves.size) return null to snapshot()
        val redone = moves[cursor]
        cursor += 1
        currentState = currentState.applyParsedMoveImmutable(redone)
        return redone to snapshot()
    }

    fun jumpTo(targetCursor: Int): MoveHistorySnapshot {
        val clamped = targetCursor.coerceIn(0, moves.size)
        if (clamped != cursor) {
            cursor = clamped
            recomputeFromBase()
        }
        return snapshot()
    }

    fun resetToSolved(size: Int = baseState.size): MoveHistorySnapshot {
        baseState = CubeState.solved(size.coerceIn(2, 7))
        moves.clear()
        cursor = 0
        currentState = baseState.copy()
        return snapshot()
    }

    fun loadBaseState(state: CubeState, resetMoves: Boolean = true): MoveHistorySnapshot {
        baseState = state.copy()
        if (resetMoves) {
            moves.clear()
            cursor = 0
            currentState = baseState.copy()
        } else {
            cursor = cursor.coerceIn(0, moves.size)
            recomputeFromBase()
        }
        return snapshot()
    }

    fun exportNotation(): String = moves.take(cursor).joinToString(" ") { it.raw }

    private fun recomputeFromBase() {
        var rebuilt = baseState.copy()
        for (i in 0 until cursor) {
            rebuilt.applyParsedMove(moves[i])
        }
        currentState = rebuilt
    }
}
