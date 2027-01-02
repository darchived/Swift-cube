package com.example.timer.cube

import com.example.timer.model.CubeEvent
import org.json.JSONArray
import org.json.JSONObject

enum class CubeFace(val index: Int, val notationChar: Char, val label: String) {
    U(0, 'U', "Up (White)"),
    R(1, 'R', "Right (Red)"),
    F(2, 'F', "Front (Green)"),
    D(3, 'D', "Down (Yellow)"),
    L(4, 'L', "Left (Orange)"),
    B(5, 'B', "Back (Blue)"),
    ;

    companion object {
        fun fromChar(ch: Char): CubeFace? = entries.firstOrNull { it.notationChar == ch }
    }
}

enum class CubeColor(val argb: Long, val code: Char, val label: String) {
    WHITE(0xFFFFFFFFL, 'W', "White"),
    RED(0xFFC62828L, 'R', "Red"),
    GREEN(0xFF2E7D32L, 'G', "Green"),
    YELLOW(0xFFFFF000L, 'Y', "Yellow"),
    ORANGE(0xFFEF6C00L, 'O', "Orange"),
    BLUE(0xFF1565C0L, 'B', "Blue"),
    ;

    companion object {
        fun fromCode(ch: Char): CubeColor? = entries.firstOrNull { it.code == ch }
    }
}

data class ParsedCubeMove(
    val raw: String,
    val axis: Char,
    val startLayer: Int,
    val layerCount: Int,
    val turns: Int, // 1 = CW 90°, 2 = 180°, 3 = CCW 90°
    val isSlice: Boolean = false,
    val isRotation: Boolean = false,
) {
    val canonicalToken: String
        get() {
            val base = when {
                isRotation -> when (axis) {
                    'R' -> "x"
                    'U' -> "y"
                    'F' -> "z"
                    else -> raw
                }
                isSlice -> when (axis) {
                    'L' -> "M"
                    'D' -> "E"
                    'F' -> "S"
                    else -> raw
                }
                layerCount == 1 && startLayer == 0 -> axis.toString()
                layerCount == 2 && startLayer == 0 -> "${axis}w"
                startLayer == 0 && layerCount > 2 -> "${layerCount}${axis}w"
                else -> raw
            }
            val suffix = when (turns) {
                2 -> "2"
                3 -> "'"
                else -> ""
            }
            return "$base$suffix"
        }

    fun inverse(): ParsedCubeMove {
        val invTurns = when (turns) {
            1 -> 3
            3 -> 1
            else -> 2
        }
        val invSuffix = when (invTurns) {
            2 -> "2"
            3 -> "'"
            else -> ""
        }
        val base = raw.trimEnd('\'', '2')
        return copy(raw = "$base$invSuffix", turns = invTurns)
    }

    /**
     * Signed rotation angle in degrees around the canonical world right-handed axis
     * (+X = R, +Y = U, +Z = F). Positive angle follows the right-hand rule pointing
     * toward the positive axis tip.
     */
    fun animationAngleDegrees(): Float {
        val baseDeg = when (turns) {
            1 -> 90f
            2 -> if (raw.contains("'")) -180f else 180f
            3 -> -90f
            else -> 90f
        }
        // In right-handed coords looking at a face from +axis tip, CW is negative angle.
        // For opposite faces (L, D, B), CW looking from outside is positive around +axis.
        val sign = when (axis) {
            'R', 'U', 'F' -> -1f
            'L', 'D', 'B' -> 1f
            else -> -1f
        }
        return baseDeg * sign
    }

    /** World axis unit vector ('X', 'Y', or 'Z') for 3D slice animation. */
    val worldAxisChar: Char
        get() = when (axis) {
            'R', 'L' -> 'X'
            'U', 'D' -> 'Y'
            'F', 'B' -> 'Z'
            else -> 'Y'
        }

    /**
     * Returns whether a cubie coordinate index (0..size-1 along +X/+Y/+Z)
     * belongs to the turning layer(s) for this move.
     */
    fun affectsCubieCoord(coordX: Int, coordY: Int, coordZ: Int, size: Int): Boolean {
        val coordFromPositive = when (axis) {
            'R' -> size - 1 - coordX
            'L' -> coordX
            'U' -> size - 1 - coordY
            'D' -> coordY
            'F' -> size - 1 - coordZ
            'B' -> coordZ
            else -> return false
        }
        return coordFromPositive in startLayer until (startLayer + layerCount)
    }

    fun explain(): String {
        val turnDesc = when (turns) {
            1 -> "90° clockwise"
            2 -> "180° half turn"
            3 -> "90° counter-clockwise"
            else -> "turn"
        }
        return when {
            isRotation -> {
                val label = when (axis) {
                    'R' -> "whole cube x (follow R)"
                    'U' -> "whole cube y (follow U)"
                    'F' -> "whole cube z (follow F)"
                    else -> raw
                }
                "$raw — $label, $turnDesc"
            }
            isSlice -> {
                val label = when (axis) {
                    'L' -> "middle slice M (follow L)"
                    'D' -> "equatorial slice E (follow D)"
                    'F' -> "standing slice S (follow F)"
                    else -> raw
                }
                "$raw — $label, $turnDesc"
            }
            layerCount > 1 -> "$raw — $layerCount outer layers from $axis face, $turnDesc"
            else -> "$raw — $axis face, $turnDesc"
        }
    }
}

data class MoveParseError(
    val tokenIndex: Int,
    val token: String,
    val reason: String,
)

sealed class MoveParseResult {
    data class Valid(val moves: List<ParsedCubeMove>) : MoveParseResult()
    data class Invalid(val errors: List<MoveParseError>) : MoveParseResult() {
        val summary: String
            get() = errors.joinToString("\n") { err ->
                "Token ${err.tokenIndex + 1} ('${err.token}'): ${err.reason}"
            }
    }
}

data class CubeValidationResult(
    val isValid: Boolean,
    val issues: List<String>,
)

/**
 * Mathematically accurate NxN cube state model supporting standard WCA outer turns,
 * wide turns (Uw, 3Uw, lowercase), slice turns (M, E, S), and whole-cube rotations (x, y, z)
 * on 2x2 through 7x7 cubes.
 *
 * Face coordinate convention (looking straight at each face from outside):
 * - row 0 is top edge, row (n-1) is bottom edge
 * - col 0 is left edge, col (n-1) is right edge
 * - U: top=B, bottom=F, left=L, right=R
 * - D: top=F, bottom=B, left=L, right=R
 * - F: top=U, bottom=D, left=L, right=R
 * - B: top=U, bottom=D, left=R, right=L
 * - R: top=U, bottom=D, left=F, right=B
 * - L: top=U, bottom=D, left=B, right=F
 */
class CubeState private constructor(
    val size: Int,
    private val stickers: Array<Array<CubeColor>>,
) {
    fun getSticker(face: CubeFace, row: Int, col: Int): CubeColor =
        stickers[face.index][row * size + col]

    fun isSolved(): Boolean = CubeFace.entries.all { face ->
        val ref = stickers[face.index][0]
        stickers[face.index].all { it == ref }
    }

    fun copy(): CubeState = CubeState(
        size = size,
        stickers = Array(6) { f -> stickers[f].copyOf() },
    )

    fun withSticker(face: CubeFace, row: Int, col: Int, color: CubeColor): CubeState {
        val next = copy()
        if (row in 0 until size && col in 0 until size) {
            next.stickers[face.index][row * size + col] = color
        }
        return next
    }

    fun withFaceStickers(face: CubeFace, faceColors: List<CubeColor>): CubeState {
        if (faceColors.size != size * size) return this
        val next = copy()
        for (i in 0 until size * size) {
            next.stickers[face.index][i] = faceColors[i]
        }
        return next
    }

    fun getFaceStickers(face: CubeFace): List<CubeColor> = stickers[face.index].toList()

    fun toFaceletStringURFDLB(): String = buildString(6 * size * size) {
        CubeFace.entries.forEach { face ->
            stickers[face.index].forEach { append(it.code) }
        }
    }

    fun applyScramble(notation: String): CubeState {
        val next = copy()
        when (val parsed = parseMoveSequence(notation, size)) {
            is MoveParseResult.Valid -> parsed.moves.forEach { next.applyParsedMove(it) }
            is MoveParseResult.Invalid -> {
                expandMoveTokensOrFallback(notation).forEach { token -> next.applyMove(token) }
            }
        }
        return next
    }

    fun applyParsedMoveImmutable(move: ParsedCubeMove): CubeState {
        val next = copy()
        next.applyParsedMove(move)
        return next
    }

    fun applyMove(token: String) {
        val parsed = parseMove(token, size) ?: return
        applyParsedMove(parsed)
    }

    fun applyParsedMove(parsed: ParsedCubeMove) {
        val turns = parsed.turns
        repeat(turns) {
            when (parsed.axis) {
                'U' -> {
                    if (parsed.startLayer == 0) rotateFaceCW(CubeFace.U)
                    if (parsed.startLayer + parsed.layerCount == size) rotateFaceCCW(CubeFace.D)
                    for (layer in parsed.startLayer until parsed.startLayer + parsed.layerCount) {
                        cycleRowU(layer)
                    }
                }
                'D' -> {
                    if (parsed.startLayer == 0) rotateFaceCW(CubeFace.D)
                    if (parsed.startLayer + parsed.layerCount == size) rotateFaceCCW(CubeFace.U)
                    for (layer in parsed.startLayer until parsed.startLayer + parsed.layerCount) {
                        repeat(3) { cycleRowU(size - 1 - layer) }
                    }
                }
                'R' -> {
                    if (parsed.startLayer == 0) rotateFaceCW(CubeFace.R)
                    if (parsed.startLayer + parsed.layerCount == size) rotateFaceCCW(CubeFace.L)
                    for (layer in parsed.startLayer until parsed.startLayer + parsed.layerCount) {
                        cycleColR(layer)
                    }
                }
                'L' -> {
                    if (parsed.startLayer == 0) rotateFaceCW(CubeFace.L)
                    if (parsed.startLayer + parsed.layerCount == size) rotateFaceCCW(CubeFace.R)
                    for (layer in parsed.startLayer until parsed.startLayer + parsed.layerCount) {
                        repeat(3) { cycleColR(size - 1 - layer) }
                    }
                }
                'F' -> {
                    if (parsed.startLayer == 0) rotateFaceCW(CubeFace.F)
                    if (parsed.startLayer + parsed.layerCount == size) rotateFaceCCW(CubeFace.B)
                    for (layer in parsed.startLayer until parsed.startLayer + parsed.layerCount) {
                        cycleSliceF(layer)
                    }
                }
                'B' -> {
                    if (parsed.startLayer == 0) rotateFaceCW(CubeFace.B)
                    if (parsed.startLayer + parsed.layerCount == size) rotateFaceCCW(CubeFace.F)
                    for (layer in parsed.startLayer until parsed.startLayer + parsed.layerCount) {
                        repeat(3) { cycleSliceF(size - 1 - layer) }
                    }
                }
            }
        }
    }

    fun stickerColorCounts(): Map<CubeColor, Int> {
        val counts = CubeColor.entries.associateWith { 0 }.toMutableMap()
        for (f in 0 until 6) {
            for (c in stickers[f]) {
                counts[c] = (counts[c] ?: 0) + 1
            }
        }
        return counts
    }

    fun validate(): CubeValidationResult {
        val issues = mutableListOf<String>()
        if (size !in 2..7) {
            issues.add("Cube size $size is outside supported range 2×2–7×7.")
        }
        val expectedPerColor = size * size
        CubeFace.entries.forEach { face ->
            if (stickers[face.index].size != expectedPerColor) {
                issues.add("Face ${face.notationChar} has ${stickers[face.index].size} stickers instead of $expectedPerColor.")
            }
        }
        val counts = stickerColorCounts()
        CubeColor.entries.forEach { color ->
            val count = counts[color] ?: 0
            if (count != expectedPerColor) {
                issues.add("Color ${color.label} appears $count times instead of $expectedPerColor.")
            }
        }
        if (size % 2 == 1) {
            val mid = size / 2
            val centers = CubeFace.entries.map { getSticker(it, mid, mid) }
            if (centers.distinct().size != 6) {
                issues.add("Center facelets on an odd-order cube must contain 6 distinct colors.")
            }
        }
        return CubeValidationResult(isValid = issues.isEmpty(), issues = issues)
    }

    fun serialize(): String {
        val obj = JSONObject()
        obj.put("format", SERIALIZATION_FORMAT)
        obj.put("size", size)
        val facesObj = JSONObject()
        CubeFace.entries.forEach { face ->
            val codeStr = buildString(size * size) {
                stickers[face.index].forEach { append(it.code) }
            }
            facesObj.put(face.notationChar.toString(), codeStr)
        }
        obj.put("faces", facesObj)
        return obj.toString()
    }

    fun compactSummary(): String = buildString {
        append("${size}×${size} ")
        append(if (isSolved()) "solved" else "unsolved")
        val validation = validate()
        if (!validation.isValid) {
            append(" (invalid: ${validation.issues.first()})")
        }
    }

    private fun rotateFaceCW(face: CubeFace) {
        val old = stickers[face.index].copyOf()
        val dst = stickers[face.index]
        for (r in 0 until size) {
            for (c in 0 until size) {
                dst[c * size + (size - 1 - r)] = old[r * size + c]
            }
        }
    }

    private fun rotateFaceCCW(face: CubeFace) {
        repeat(3) { rotateFaceCW(face) }
    }

    /**
     * U-direction CW turn on row `layer` from top (0 = U face row, n-1 = D face row):
     * Looking down at U, stickers move F -> L -> B -> R -> F.
     */
    private fun cycleRowU(layer: Int) {
        val f = stickers[CubeFace.F.index]
        val l = stickers[CubeFace.L.index]
        val b = stickers[CubeFace.B.index]
        val r = stickers[CubeFace.R.index]
        val rowOffset = layer * size
        for (c in 0 until size) {
            val tmp = f[rowOffset + c]
            f[rowOffset + c] = r[rowOffset + c]
            r[rowOffset + c] = b[rowOffset + c]
            b[rowOffset + c] = l[rowOffset + c]
            l[rowOffset + c] = tmp
        }
    }

    /**
     * R-direction CW turn on column `layer` from right (0 = R face col, n-1 = L face col):
     * Looking at R from right side, stickers move F -> U -> B (inverted) -> D -> F.
     */
    private fun cycleColR(layer: Int) {
        val u = stickers[CubeFace.U.index]
        val f = stickers[CubeFace.F.index]
        val d = stickers[CubeFace.D.index]
        val b = stickers[CubeFace.B.index]
        val col = size - 1 - layer
        val bCol = layer
        for (i in 0 until size) {
            val tmp = u[i * size + col]
            u[i * size + col] = f[i * size + col]
            f[i * size + col] = d[i * size + col]
            d[i * size + col] = b[(size - 1 - i) * size + bCol]
            b[(size - 1 - i) * size + bCol] = tmp
        }
    }

    /**
     * F-direction CW turn on slice `layer` from front (0 = F face slice, n-1 = B face slice):
     * Looking at F from front, stickers move U(bottom) -> R(left) -> D(top) -> L(right) -> U(bottom).
     */
    private fun cycleSliceF(layer: Int) {
        val u = stickers[CubeFace.U.index]
        val r = stickers[CubeFace.R.index]
        val d = stickers[CubeFace.D.index]
        val l = stickers[CubeFace.L.index]
        val uRow = size - 1 - layer
        val dRow = layer
        val rCol = layer
        val lCol = size - 1 - layer
        for (i in 0 until size) {
            val tmp = u[uRow * size + i]
            u[uRow * size + i] = l[(size - 1 - i) * size + lCol]
            l[(size - 1 - i) * size + lCol] = d[dRow * size + (size - 1 - i)]
            d[dRow * size + (size - 1 - i)] = r[i * size + rCol]
            r[i * size + rCol] = tmp
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CubeState || other.size != size) return false
        for (f in 0 until 6) {
            if (!stickers[f].contentEquals(other.stickers[f])) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var result = size
        for (f in 0 until 6) {
            result = 31 * result + stickers[f].contentHashCode()
        }
        return result
    }

    companion object {
        const val SERIALIZATION_FORMAT = "swift_cube_state_v1"
        private val MOVE_REGEX = Regex("^(\\d*)([UDLRFBudlrfbMESxyz])(w)?(2'|'2|'|2)?$")

        fun solved(size: Int): CubeState {
            val n = size.coerceIn(2, 7)
            val defaults = arrayOf(
                CubeColor.WHITE,
                CubeColor.RED,
                CubeColor.GREEN,
                CubeColor.YELLOW,
                CubeColor.ORANGE,
                CubeColor.BLUE,
            )
            return solvedWithFaceColors(n, defaults)
        }

        fun solvedWithFaceColors(size: Int, faceColors: Array<CubeColor>): CubeState {
            val n = size.coerceIn(2, 7)
            require(faceColors.size == 6) { "Expected 6 face colors, got ${faceColors.size}" }
            return CubeState(
                size = n,
                stickers = Array(6) { f -> Array(n * n) { faceColors[f] } },
            )
        }

        /**
         * Canonical Yellow-on-Top Trainer orientation:
         * U=Yellow, R=Red, F=Green, D=White, L=Orange, B=Blue.
         */
        fun solvedYellowTop(size: Int = 3): CubeState {
            val n = size.coerceIn(2, 7)
            val yellowTopColors = arrayOf(
                CubeColor.YELLOW, // U
                CubeColor.RED,    // R
                CubeColor.GREEN,  // F
                CubeColor.WHITE,  // D
                CubeColor.ORANGE, // L
                CubeColor.BLUE,   // B
            )
            return solvedWithFaceColors(n, yellowTopColors)
        }

        fun deserialize(raw: String): CubeState? = runCatching {
            val obj = JSONObject(raw)
            if (obj.optString("format") != SERIALIZATION_FORMAT) return null
            val size = obj.optInt("size", -1)
            if (size !in 2..7) return null
            val facesObj = obj.optJSONObject("faces") ?: return null
            val expectedLen = size * size
            val stickerArrays = Array(6) { f ->
                val face = CubeFace.entries[f]
                val str = facesObj.optString(face.notationChar.toString(), "")
                if (str.length != expectedLen) return null
                Array(expectedLen) { idx ->
                    CubeColor.fromCode(str[idx]) ?: return null
                }
            }
            val state = CubeState(size = size, stickers = stickerArrays)
            if (!state.validate().isValid) null else state
        }.getOrNull()

        fun cubeSizeForEvent(event: CubeEvent): Int? = when (event) {
            CubeEvent.TWO -> 2
            CubeEvent.THREE, CubeEvent.THREE_OH, CubeEvent.THREE_BLD -> 3
            CubeEvent.FOUR -> 4
            CubeEvent.FIVE -> 5
            CubeEvent.SIX -> 6
            CubeEvent.SEVEN -> 7
            CubeEvent.MEGAMINX,
            CubeEvent.PYRAMINX,
            CubeEvent.SKEWB,
            CubeEvent.SQUARE_1,
            CubeEvent.CLOCK,
            -> null
        }

        fun supportsCubeVisualization(event: CubeEvent): Boolean = cubeSizeForEvent(event) != null

        fun unsupportedReason(event: CubeEvent): String =
            "2D/3D cube-state preview is not yet available for ${event.displayName}. Only authentic notation is shown rather than an inaccurate diagram."

        fun fromScramble(event: CubeEvent, notation: String): CubeState? {
            val size = cubeSizeForEvent(event) ?: return null
            return solved(size).applyScramble(notation)
        }

        fun parseMoveSequence(notation: String, size: Int): MoveParseResult {
            val trimmed = notation.trim()
            if (trimmed.isEmpty()) return MoveParseResult.Valid(emptyList())
            val expanded = expandParenthesizedGroups(trimmed)
                ?: return MoveParseResult.Invalid(
                    listOf(MoveParseError(0, trimmed, "Unbalanced or invalid parentheses / repeat count in notation.")),
                )
            val valid = mutableListOf<ParsedCubeMove>()
            val errors = mutableListOf<MoveParseError>()
            expanded.forEachIndexed { idx, token ->
                val error = validateMoveToken(token, size)
                if (error != null) {
                    errors.add(MoveParseError(idx, token, error))
                } else {
                    val parsed = parseMove(token, size)
                    if (parsed != null) valid.add(parsed)
                    else errors.add(MoveParseError(idx, token, "Unsupported move for ${size}×${size} cube."))
                }
            }
            return if (errors.isEmpty()) {
                MoveParseResult.Valid(valid)
            } else {
                MoveParseResult.Invalid(errors)
            }
        }

        private fun expandParenthesizedGroups(input: String): List<String>? {
            val out = mutableListOf<String>()
            var i = 0
            val len = input.length
            while (i < len) {
                while (i < len && input[i].isWhitespace()) i++
                if (i >= len) break
                if (input[i] == ')') return null
                if (input[i] == '(') {
                    var depth = 1
                    val startInner = i + 1
                    var j = startInner
                    while (j < len && depth > 0) {
                        if (input[j] == '(') depth++
                        else if (input[j] == ')') depth--
                        j++
                    }
                    if (depth != 0) return null
                    val innerStr = input.substring(startInner, j - 1).trim()
                    if (innerStr.isEmpty()) return null
                    val innerExpanded = expandParenthesizedGroups(innerStr) ?: return null
                    var k = j
                    val digits = StringBuilder()
                    while (k < len && input[k].isDigit()) {
                        digits.append(input[k])
                        k++
                    }
                    val repeat = if (digits.isEmpty()) 1 else {
                        val parsedCount = digits.toString().toIntOrNull() ?: return null
                        if (parsedCount < 1 || parsedCount > 32) return null
                        parsedCount
                    }
                    // Reject stray non-whitespace immediately glued after )k unless start of next group/move? Require delimiter or end
                    if (k < len && !input[k].isWhitespace() && input[k] != '(' && input[k] != ')') {
                        return null
                    }
                    repeat(repeat) { out.addAll(innerExpanded) }
                    i = k
                } else {
                    val startTok = i
                    while (i < len && !input[i].isWhitespace() && input[i] != '(' && input[i] != ')') {
                        i++
                    }
                    out.add(input.substring(startTok, i))
                }
            }
            return out
        }

        private fun expandMoveTokensOrFallback(notation: String): List<String> =
            expandParenthesizedGroups(notation.trim())
                ?: notation.trim().split(Regex("\\s+")).filter { it.isNotBlank() }

        fun invertNotation(notation: String, size: Int): String? {
            return when (val parsed = parseMoveSequence(notation, size)) {
                is MoveParseResult.Valid -> parsed.moves.asReversed().joinToString(" ") { it.inverse().raw }
                is MoveParseResult.Invalid -> null
            }
        }

        fun parseSingleMove(raw: String, size: Int): ParsedCubeMove? = parseMove(raw, size)

        private fun validateMoveToken(raw: String, size: Int): String? {
            val match = MOVE_REGEX.matchEntire(raw.trim())
                ?: return "Unrecognized cube notation. Use U, D, R, L, F, B, wide (Rw/3Uw), slice (M/E/S), rotation (x/y/z), optional '/2/2', or repeated groups like (R U R' U')2."
            val prefixStr = match.groupValues[1]
            val faceChar = match.groupValues[2][0]
            val hasWideSuffix = match.groupValues[3] == "w"

            if (faceChar in setOf('M', 'E', 'S')) {
                if (prefixStr.isNotEmpty()) return "Slice move '$faceChar' cannot use a numeric layer prefix."
                if (hasWideSuffix) return "Slice move '$faceChar' cannot use 'w'."
                if (size < 3) return "Slice move '$faceChar' requires a 3×3 or larger cube."
                return null
            }
            if (faceChar in setOf('x', 'y', 'z')) {
                if (prefixStr.isNotEmpty()) return "Rotation '$faceChar' cannot use a numeric layer prefix."
                if (hasWideSuffix) return "Rotation '$faceChar' cannot use 'w'."
                return null
            }
            if (prefixStr.isNotEmpty()) {
                val n = prefixStr.toIntOrNull()
                    ?: return "Invalid layer prefix '$prefixStr'."
                if (n < 1) return "Layer prefix must be at least 1."
                if (n > size) return "Layer prefix '$n' exceeds ${size}×${size} cube size."
                if (!hasWideSuffix && faceChar.isUpperCase() && n > 1) {
                    return "Multi-layer turn '$raw' requires 'w' (e.g. ${n}${faceChar}w)."
                }
            }
            return null
        }

        private fun parseMove(raw: String, size: Int): ParsedCubeMove? {
            val token = raw.trim()
            val match = MOVE_REGEX.matchEntire(token) ?: return null
            val prefixStr = match.groupValues[1]
            val faceChar = match.groupValues[2][0]
            val hasWideSuffix = match.groupValues[3] == "w"
            val suffix = match.groupValues[4]

            val turns = when (suffix) {
                "'" -> 3
                "2", "2'", "'2" -> 2
                else -> 1
            }

            // Whole-cube rotations
            when (faceChar) {
                'x' -> return if (prefixStr.isEmpty() && !hasWideSuffix) {
                    ParsedCubeMove(token, 'R', 0, size, turns, isRotation = true)
                } else null
                'y' -> return if (prefixStr.isEmpty() && !hasWideSuffix) {
                    ParsedCubeMove(token, 'U', 0, size, turns, isRotation = true)
                } else null
                'z' -> return if (prefixStr.isEmpty() && !hasWideSuffix) {
                    ParsedCubeMove(token, 'F', 0, size, turns, isRotation = true)
                } else null
            }

            // Slice moves (M follows L, E follows D, S follows F)
            when (faceChar) {
                'M' -> return if (size >= 3 && prefixStr.isEmpty() && !hasWideSuffix) {
                    ParsedCubeMove(token, 'L', 1, size - 2, turns, isSlice = true)
                } else null
                'E' -> return if (size >= 3 && prefixStr.isEmpty() && !hasWideSuffix) {
                    ParsedCubeMove(token, 'D', 1, size - 2, turns, isSlice = true)
                } else null
                'S' -> return if (size >= 3 && prefixStr.isEmpty() && !hasWideSuffix) {
                    ParsedCubeMove(token, 'F', 1, size - 2, turns, isSlice = true)
                } else null
            }

            val isLower = faceChar.isLowerCase()
            val axis = faceChar.uppercaseChar()
            val isWide = hasWideSuffix || isLower
            val layers = when {
                prefixStr.isNotEmpty() -> {
                    val n = prefixStr.toIntOrNull() ?: return null
                    if (n !in 1..size) return null
                    n
                }
                isWide -> 2.coerceAtMost(size)
                else -> 1
            }
            return ParsedCubeMove(token, axis = axis, startLayer = 0, layerCount = layers, turns = turns)
        }
    }
}
