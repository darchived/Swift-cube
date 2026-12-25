package com.example.solver

import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import org.json.JSONArray
import org.json.JSONObject

enum class SolverExplanationMode(val storageKey: String, val label: String) {
    BEGINNER("beginner", "Beginner"),
    CONCISE("concise", "Concise"),
    ;

    companion object {
        fun fromKey(key: String?): SolverExplanationMode =
            entries.firstOrNull { it.storageKey == key } ?: BEGINNER
    }
}

enum class SolverTab(val label: String) {
    INPUT("Input"),
    SCAN("Scan"),
    SOLUTION("Solve"),
    HISTORY("Saved"),
}

enum class ValidationIssueCategory(val label: String) {
    STICKER_COUNT("Sticker Count"),
    COLOR_COUNT("Color Count"),
    CENTERS("Centers"),
    PIECES("Piece Combination"),
    ORIENTATION("Orientation"),
    PARITY("Permutation Parity"),
    UNSUPPORTED("Unsupported Size"),
}

data class CubeValidationIssue(
    val category: ValidationIssueCategory,
    val message: String,
    val fixHint: String,
)

data class DetailedValidationResult(
    val isValidForSolver: Boolean,
    val isPhysicallyValid: Boolean,
    val isSolved: Boolean,
    val cubeSize: Int,
    val colorCounts: Map<CubeColor, Int>,
    val issues: List<CubeValidationIssue>,
    val warnings: List<String> = emptyList(),
) {
    val summary: String
        get() = when {
            isSolved -> "Valid ${cubeSize}×${cubeSize} cube — already solved."
            isValidForSolver -> "Valid ${cubeSize}×${cubeSize} cube — ready to solve."
            issues.isNotEmpty() -> issues.first().message
            else -> "Unable to validate cube state."
        }
}

sealed class SolveResult {
    data class AlreadySolved(
        val originalState: CubeState,
        val solverName: String,
    ) : SolveResult()

    data class Solved(
        val originalState: CubeState,
        val moves: List<ParsedCubeMove>,
        val notation: String,
        val solverName: String,
        val solveDurationMs: Long,
        val verified: Boolean,
    ) : SolveResult()

    data class InvalidState(
        val validation: DetailedValidationResult,
    ) : SolveResult()

    data class UnsupportedSize(
        val size: Int,
        val reason: String,
    ) : SolveResult()

    data class Failed(
        val reason: String,
    ) : SolveResult()
}

data class MoveExplanation(
    val move: ParsedCubeMove,
    val affectedFace: CubeFace?,
    val headline: String,
    val beginnerText: String,
    val conciseText: String,
) {
    fun textFor(mode: SolverExplanationMode): String =
        if (mode == SolverExplanationMode.BEGINNER) beginnerText else conciseText

    companion object {
        fun explain(move: ParsedCubeMove, stateBefore: CubeState): MoveExplanation {
            val face = when {
                move.isRotation || move.isSlice -> null
                else -> CubeFace.fromChar(move.axis)
            }
            val colorName = if (face != null) {
                val n = stateBefore.size
                if (n % 2 == 1) {
                    stateBefore.getSticker(face, n / 2, n / 2).label
                } else {
                    when (face) {
                        CubeFace.U -> "Top"
                        CubeFace.D -> "Bottom"
                        CubeFace.F -> "Front"
                        CubeFace.B -> "Back"
                        CubeFace.R -> "Right"
                        CubeFace.L -> "Left"
                    }
                }
            } else ""

            val faceFriendly = when (face) {
                CubeFace.U -> "Top (Up / $colorName)"
                CubeFace.D -> "Bottom (Down / $colorName)"
                CubeFace.F -> "Front ($colorName)"
                CubeFace.B -> "Back ($colorName)"
                CubeFace.R -> "Right ($colorName)"
                CubeFace.L -> "Left ($colorName)"
                null -> move.raw
            }

            val dirFriendly = when (move.turns) {
                1 -> "90° clockwise (quarter turn looking straight at that face)"
                2 -> "180° (half turn — direction does not matter)"
                3 -> "90° counter-clockwise (quarter turn opposite a clock)"
                else -> "turn"
            }

            val conciseDir = when (move.turns) {
                1 -> "CW 90°"
                2 -> "180°"
                3 -> "CCW 90°"
                else -> "turn"
            }

            val beginnerTip = when (move.axis to move.turns) {
                'R' to 1 -> "Tip: push the right side upward with your right hand."
                'R' to 3 -> "Tip: pull the right side downward toward you."
                'L' to 1 -> "Tip: pull the left side downward toward you."
                'L' to 3 -> "Tip: push the left side upward away from you."
                'U' to 1 -> "Tip: flick the top layer left using your right index finger."
                'U' to 3 -> "Tip: flick the top layer right using your left index finger."
                'F' to 1 -> "Tip: rotate the front face right (like turning a doorknob clockwise)."
                'F' to 3 -> "Tip: rotate the front face left (push up on the right-front edge)."
                'D' to 1 -> "Tip: push the bottom layer right using your left ring finger."
                'D' to 3 -> "Tip: push the bottom layer left using your right ring finger."
                'B' to 1 -> "Tip: turn the back face clockwise as if facing the back of the cube."
                'B' to 3 -> "Tip: turn the back face counter-clockwise as if facing the back."
                else -> "Tip: hold the cube steady with your top and front colors facing U and F."
            }

            return MoveExplanation(
                move = move,
                affectedFace = face,
                headline = "${move.canonicalToken} · ${face?.let { "${it.notationChar} face" } ?: "Layer"}",
                beginnerText = if (face != null) {
                    "Turn the $faceFriendly face $dirFriendly.\n$beginnerTip"
                } else {
                    move.explain()
                },
                conciseText = if (face != null) {
                    "${move.canonicalToken}: ${face.notationChar} ($colorName) $conciseDir"
                } else {
                    "${move.canonicalToken}: $conciseDir"
                },
            )
        }
    }
}

data class SavedSolution(
    val id: String,
    val name: String,
    val cubeSize: Int,
    val originalStateJson: String,
    val solutionNotation: String,
    val moveCount: Int,
    val solverName: String,
    val verified: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("cubeSize", cubeSize)
        put("originalStateJson", originalStateJson)
        put("solutionNotation", solutionNotation)
        put("moveCount", moveCount)
        put("solverName", solverName)
        put("verified", verified)
        put("createdAtMs", createdAtMs)
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromJson(obj: JSONObject): SavedSolution? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return null
            val stateJson = obj.optString("originalStateJson").takeIf { it.isNotBlank() } ?: return null
            val size = obj.optInt("cubeSize", 3).coerceIn(2, 7)
            val notation = obj.optString("solutionNotation")
            val moveCount = obj.optInt("moveCount", 0).coerceAtLeast(0)
            val verified = obj.optBoolean("verified", false)
            if (!verified) return null // Never persist unverified solutions as solved records.
            return SavedSolution(
                id = id,
                name = name,
                cubeSize = size,
                originalStateJson = stateJson,
                solutionNotation = notation,
                moveCount = moveCount,
                solverName = obj.optString("solverName", "SWIFT Solver"),
                verified = verified,
                createdAtMs = obj.optLong("createdAtMs", 0L),
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
            )
        }

        fun listToJsonString(list: List<SavedSolution>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): List<SavedSolution> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { fromJson(it)?.let(::add) }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
