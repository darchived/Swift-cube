package com.example.trainer

/**
 * Standard Trainer sticker colors matching the exact required orientation:
 * U = Yellow, D = White, F = Green, B = Blue, R = Red, L = Orange.
 */
enum class TrainerStickerColor(val code: Char, val argb: Long, val label: String) {
    YELLOW('Y', 0xFFFFD600L, "Yellow"),
    WHITE('W', 0xFFF5F5F5L, "White"),
    GREEN('G', 0xFF239B5AL, "Green"),
    BLUE('B', 0xFF2677C8L, "Blue"),
    RED('R', 0xFFDB454BL, "Red"),
    ORANGE('O', 0xFFF28A32L, "Orange"),
    GRAY('X', 0xFF555566L, "Unfocused"),
}

enum class TrainerFace(val index: Int, val symbol: Char, val defaultColor: TrainerStickerColor) {
    U(0, 'U', TrainerStickerColor.YELLOW),
    R(1, 'R', TrainerStickerColor.RED),
    F(2, 'F', TrainerStickerColor.GREEN),
    D(3, 'D', TrainerStickerColor.WHITE),
    L(4, 'L', TrainerStickerColor.ORANGE),
    B(5, 'B', TrainerStickerColor.BLUE),
}

/**
 * Genuine N×N (2×2 or 3×3) Rubik's Cube mathematical state engine.
 *
 * Face indexing (row-major, looking straight at each face from outside):
 * - U: back-to-front rows (row 0 touches B, row n-1 touches F), col 0 touches L, col n-1 touches R
 * - D: front-to-back rows (row 0 touches F, row n-1 touches B), col 0 touches L, col n-1 touches R
 * - F: top-to-bottom rows (row 0 touches U, row n-1 touches D), col 0 touches L, col n-1 touches R
 * - B: top-to-bottom rows (row 0 touches U, row n-1 touches D), col 0 touches R, col n-1 touches L
 * - R: top-to-bottom rows (row 0 touches U, row n-1 touches D), col 0 touches F, col n-1 touches B
 * - L: top-to-bottom rows (row 0 touches U, row n-1 touches D), col 0 touches B, col n-1 touches F
 *
 * Uses exact 3D integer-lattice coordinate rotation so every face turn, prime move, double turn,
 * wide move (`r/l/u/d/f/b` or `Rw/...`), slice move (`M/E/S`), and whole-cube rotation (`x/y/z`)
 * permutes individual stickers accurately with zero visual faking.
 */
data class TrainerCubeState(
    val size: Int,
    private val stickers: CharArray,
) {
    init {
        require(size == 2 || size == 3) { "TrainerCubeState supports 2x2 and 3x3 (got $size)" }
        require(stickers.size == 6 * size * size) { "Expected ${6 * size * size} stickers, got ${stickers.size}" }
    }

    fun sticker(face: TrainerFace, row: Int, col: Int): TrainerStickerColor {
        val code = stickers[face.index * size * size + row * size + col]
        return TrainerStickerColor.entries.first { it.code == code }
    }

    fun faceStickers(face: TrainerFace): List<TrainerStickerColor> {
        val start = face.index * size * size
        return List(size * size) { idx ->
            val code = stickers[start + idx]
            TrainerStickerColor.entries.first { it.code == code }
        }
    }

    fun copyStickers(): CharArray = stickers.copyOf()

    fun isSolved(): Boolean {
        for (face in TrainerFace.entries) {
            val start = face.index * size * size
            val ref = stickers[start]
            for (i in 1 until size * size) {
                if (stickers[start + i] != ref) return false
            }
        }
        return true
    }

    fun isSolvedUpToAuf(): Boolean {
        if (isSolved()) return true
        val uMoves = listOf("U", "U2", "U'")
        return uMoves.any { applyMove(it).isSolved() }
    }

    fun isTopOriented(): Boolean {
        val uStart = TrainerFace.U.index * size * size
        val ref = stickers[uStart]
        for (i in 1 until size * size) {
            if (stickers[uStart + i] != ref) return false
        }
        return true
    }

    fun isBottomCrossSolved(): Boolean {
        if (size != 3) return false
        val dCenter = sticker(TrainerFace.D, 1, 1)
        val crossD = listOf(0 to 1, 1 to 0, 1 to 2, 2 to 1)
        if (crossD.any { (r, c) -> sticker(TrainerFace.D, r, c) != dCenter }) return false
        return sticker(TrainerFace.F, 2, 1) == sticker(TrainerFace.F, 1, 1) &&
            sticker(TrainerFace.R, 2, 1) == sticker(TrainerFace.R, 1, 1) &&
            sticker(TrainerFace.B, 2, 1) == sticker(TrainerFace.B, 1, 1) &&
            sticker(TrainerFace.L, 2, 1) == sticker(TrainerFace.L, 1, 1)
    }

    fun isF2lSolved(): Boolean {
        if (size != 3) return false
        val dColor = sticker(TrainerFace.D, 1, 1)
        for (r in 0 until 3) for (c in 0 until 3) {
            if (sticker(TrainerFace.D, r, c) != dColor) return false
        }
        val sideFaces = listOf(TrainerFace.F, TrainerFace.R, TrainerFace.B, TrainerFace.L)
        for (face in sideFaces) {
            val center = sticker(face, 1, 1)
            for (r in 1 until 3) for (c in 0 until 3) {
                if (sticker(face, r, c) != center) return false
            }
        }
        return true
    }

    fun isPllSolved(): Boolean = isF2lSolved() && isTopOriented() && isSolvedUpToAuf()

    fun applyMove(token: String): TrainerCubeState {
        val parsed = TrainerCubeEngine.parseSingleMove(token) ?: return this
        val next = stickers.copyOf()
        val coords = TrainerCubeEngine.stickerCoords(size)
        val n = size
        val maxC = n - 1

        // Repeat 90-degree positive rotation around axis according to move turns.
        val (axis, layerCheck, cw90Turns) = parsed
        val steps = ((cw90Turns % 4) + 4) % 4
        if (steps == 0) return this

        val cur = stickers.copyOf()
        val buf = CharArray(cur.size)

        repeat(steps) {
            cur.copyInto(buf)
            for (i in cur.indices) {
                val c = coords[i]
                if (!layerCheck(c.x, c.y, c.z, n)) continue
                // Rotate sticker position & normal 90° CCW around +axis (right-hand rule).
                val (nx, ny, nz) = TrainerCubeEngine.rotatePoint(c.x, c.y, c.z, maxC, axis)
                val (nnx, nny, nnz) = TrainerCubeEngine.rotateVec(c.nx, c.ny, c.nz, axis)
                val dstIdx = TrainerCubeEngine.coordLookup(size, nx, ny, nz, nnx, nny, nnz)
                buf[dstIdx] = cur[i]
            }
            buf.copyInto(cur)
        }
        cur.copyInto(next)
        return TrainerCubeState(size, next)
    }

    fun applyMoves(sequence: String): TrainerCubeState {
        var state = this
        for (tok in TrainerCubeEngine.parseMoves(sequence)) {
            state = state.applyMove(tok)
        }
        return state
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TrainerCubeState) return false
        return size == other.size && stickers.contentEquals(other.stickers)
    }

    override fun hashCode(): Int = 31 * size + stickers.contentHashCode()

    companion object {
        fun solved(size: Int = 3): TrainerCubeState {
            val arr = CharArray(6 * size * size)
            for (face in TrainerFace.entries) {
                val start = face.index * size * size
                for (i in 0 until size * size) {
                    arr[start + i] = face.defaultColor.code
                }
            }
            return TrainerCubeState(size, arr)
        }
    }
}

/**
 * Pure playback state machine for 3D Trainer demonstrations.
 * Supports exact Forward, Reverse, and Replay without visual faking.
 */
data class TrainerPlaybackState(
    val startState: TrainerCubeState,
    val moves: List<String>,
    val stepIndex: Int = 0,
) {
    val currentState: TrainerCubeState
        get() {
            var s = startState
            for (i in 0 until stepIndex.coerceIn(0, moves.size)) {
                s = s.applyMove(moves[i])
            }
            return s
        }

    val currentMoveLabel: String
        get() = if (stepIndex == 0) "Ready to play" else moves[stepIndex - 1]

    val nextMoveLabel: String?
        get() = moves.getOrNull(stepIndex)

    val canForward: Boolean get() = stepIndex < moves.size
    val canReverse: Boolean get() = stepIndex > 0

    fun forward(): TrainerPlaybackState =
        if (canForward) copy(stepIndex = stepIndex + 1) else this

    fun reverse(): TrainerPlaybackState =
        if (canReverse) copy(stepIndex = stepIndex - 1) else this

    fun replay(): TrainerPlaybackState = copy(stepIndex = 0)
}

object TrainerCubeEngine {

    internal data class StickerCoord(
        val x: Int,
        val y: Int,
        val z: Int,
        val nx: Int,
        val ny: Int,
        val nz: Int,
    )

    internal data class LatticeMove(
        val axis: Char, // 'X' (+R), 'Y' (+U), 'Z' (+F)
        val layerMatches: (x: Int, y: Int, z: Int, n: Int) -> Boolean,
        val ccwStepsAroundPosAxis: Int, // number of 90° right-hand CCW steps around +axis
    )

    private val coordCache = HashMap<Int, Array<StickerCoord>>()
    private val lookupCache = HashMap<Int, Map<String, Int>>()

    internal fun stickerCoords(size: Int): Array<StickerCoord> =
        coordCache.getOrPut(size) {
            val maxC = size - 1
            val list = ArrayList<StickerCoord>(6 * size * size)
            for (face in TrainerFace.entries) {
                for (r in 0 until size) {
                    for (c in 0 until size) {
                        val sc = when (face) {
                            TrainerFace.U -> StickerCoord(c, maxC, r, 0, 1, 0)
                            TrainerFace.R -> StickerCoord(maxC, maxC - r, maxC - c, 1, 0, 0)
                            TrainerFace.F -> StickerCoord(c, maxC - r, maxC, 0, 0, 1)
                            TrainerFace.D -> StickerCoord(c, 0, maxC - r, 0, -1, 0)
                            TrainerFace.L -> StickerCoord(0, maxC - r, c, -1, 0, 0)
                            TrainerFace.B -> StickerCoord(maxC - c, maxC - r, 0, 0, 0, -1)
                        }
                        list.add(sc)
                    }
                }
            }
            list.toTypedArray()
        }

    internal fun coordLookup(size: Int, x: Int, y: Int, z: Int, nx: Int, ny: Int, nz: Int): Int {
        val map = lookupCache.getOrPut(size) {
            val coords = stickerCoords(size)
            val m = HashMap<String, Int>(coords.size * 2)
            coords.forEachIndexed { idx, sc ->
                m["${sc.x},${sc.y},${sc.z},${sc.nx},${sc.ny},${sc.nz}"] = idx
            }
            m
        }
        return map.getValue("$x,$y,$z,$nx,$ny,$nz")
    }

    // 90° right-hand CCW rotation around +X, +Y, +Z on integer grid 0..maxC
    internal fun rotatePoint(x: Int, y: Int, z: Int, maxC: Int, axis: Char): Triple<Int, Int, Int> = when (axis) {
        'X' -> Triple(x, maxC - z, y)     // (y, z) -> (-z, y)
        'Y' -> Triple(z, y, maxC - x)     // (z, x) -> (z, -x) -> right-hand +Y: (x,z)->(z,-x)
        'Z' -> Triple(maxC - y, x, z)     // (x, y) -> (-y, x)
        else -> Triple(x, y, z)
    }

    internal fun rotateVec(x: Int, y: Int, z: Int, axis: Char): Triple<Int, Int, Int> = when (axis) {
        'X' -> Triple(x, -z, y)
        'Y' -> Triple(z, y, -x)
        'Z' -> Triple(-y, x, z)
        else -> Triple(x, y, z)
    }

    /**
     * Expands parentheses with optional repetition count such as `F (R U R' U')3 F'`
     * and normalizes curly apostrophes (`′` -> `'`) into clean single move tokens.
     */
    fun parseMoves(rawSequence: String): List<String> {
        val cleaned = rawSequence
            .replace('′', '\'')
            .replace('’', '\'')
            .replace("[", "(")
            .replace("]", ")")
            .trim()
        if (cleaned.isEmpty()) return emptyList()

        val expanded = expandGroups(cleaned)
        return expanded
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && parseSingleMove(it) != null }
    }

    private fun expandGroups(input: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            if (input[i] == '(') {
                var depth = 1
                var j = i + 1
                while (j < input.length && depth > 0) {
                    if (input[j] == '(') depth++
                    else if (input[j] == ')') depth--
                    j++
                }
                val inner = if (depth == 0) input.substring(i + 1, j - 1) else input.substring(i + 1)
                var k = j
                val numSb = StringBuilder()
                while (k < input.length && input[k].isDigit()) {
                    numSb.append(input[k])
                    k++
                }
                val repeatCount = numSb.toString().toIntOrNull()?.coerceIn(1, 12) ?: 1
                val expandedInner = expandGroups(inner)
                repeat(repeatCount) {
                    sb.append(' ').append(expandedInner).append(' ')
                }
                i = k
            } else {
                sb.append(input[i])
                i++
            }
        }
        return sb.toString()
    }

    fun invertSequence(sequence: String): String =
        parseMoves(sequence).asReversed().joinToString(" ") { invertToken(it) }

    fun invertToken(raw: String): String {
        val tok = raw.replace('′', '\'').replace('’', '\'').trim()
        if (tok.isEmpty()) return tok
        return when {
            tok.endsWith("2'") -> tok.dropLast(1)
            tok.endsWith("2") -> tok
            tok.endsWith("'") -> tok.dropLast(1)
            else -> "$tok'"
        }
    }

    internal fun parseSingleMove(raw: String): LatticeMove? {
        val tok = raw.replace('′', '\'').replace('’', '\'').trim()
        if (tok.isEmpty()) return null

        val isDouble = tok.endsWith("2") || tok.endsWith("2'")
        val isPrime = tok.endsWith("'") && !tok.endsWith("2'")
        val baseRaw = when {
            tok.endsWith("2'") -> tok.dropLast(2)
            tok.endsWith("2") || tok.endsWith("'") -> tok.dropLast(1)
            else -> tok
        }
        // Standard face clockwise turns from outside:
        // R/U/F clockwise = 3 CCW steps around +X/+Y/+Z
        // L/D/B clockwise = 1 CCW step around +X/+Y/+Z
        val turnsFromCw = when {
            isDouble -> 2
            isPrime -> 3
            else -> 1
        }
        fun cwToSteps(axisPosFace: Boolean): Int {
            val singleCw = if (axisPosFace) 3 else 1
            return (singleCw * turnsFromCw) % 4
        }

        return when (baseRaw) {
            "R" -> LatticeMove('X', { x, _, _, n -> x == n - 1 }, cwToSteps(true))
            "Rw", "r" -> LatticeMove('X', { x, _, _, n -> x >= n - 2 }, cwToSteps(true))
            "L" -> LatticeMove('X', { x, _, _, _ -> x == 0 }, cwToSteps(false))
            "Lw", "l" -> LatticeMove('X', { x, _, _, _ -> x <= 1 }, cwToSteps(false))
            "M" -> LatticeMove('X', { x, _, _, n -> n == 3 && x == 1 }, cwToSteps(false)) // M follows L
            "x" -> LatticeMove('X', { _, _, _, _ -> true }, cwToSteps(true))

            "U" -> LatticeMove('Y', { _, y, _, n -> y == n - 1 }, cwToSteps(true))
            "Uw", "u" -> LatticeMove('Y', { _, y, _, n -> y >= n - 2 }, cwToSteps(true))
            "D" -> LatticeMove('Y', { _, y, _, _ -> y == 0 }, cwToSteps(false))
            "Dw", "d" -> LatticeMove('Y', { _, y, _, _ -> y <= 1 }, cwToSteps(false))
            "E" -> LatticeMove('Y', { _, y, _, n -> n == 3 && y == 1 }, cwToSteps(false)) // E follows D
            "y" -> LatticeMove('Y', { _, _, _, _ -> true }, cwToSteps(true))

            "F" -> LatticeMove('Z', { _, _, z, n -> z == n - 1 }, cwToSteps(true))
            "Fw", "f" -> LatticeMove('Z', { _, _, z, n -> z >= n - 2 }, cwToSteps(true))
            "B" -> LatticeMove('Z', { _, _, z, _ -> z == 0 }, cwToSteps(false))
            "Bw", "b" -> LatticeMove('Z', { _, _, z, _ -> z <= 1 }, cwToSteps(false))
            "S" -> LatticeMove('Z', { _, _, z, n -> n == 3 && z == 1 }, cwToSteps(true)) // S follows F
            "z" -> LatticeMove('Z', { _, _, _, _ -> true }, cwToSteps(true))

            else -> null
        }
    }

    /**
     * Generates the exact starting state for an algorithm case.
     * - For [TrainerVerificationGoal.OLL_ORIENTED], pre-applies a T-Perm (which preserves Cross,
     *   F2L, and all 9 yellow U stickers) before inverting the OLL algorithm, guaranteeing that
     *   after playing the OLL algorithm the top face is fully oriented while PLL remains unsolved.
     * - For all other cases, applies [TrainerAlgorithmCase.explicitSetupMoves] or the exact inverse.
     */
    fun buildStartingState(case: TrainerAlgorithmCase): TrainerCubeState {
        val solved = TrainerCubeState.solved(case.cubeSize)
        val setup = case.explicitSetupMoves ?: invertSequence(case.alg)
        val base = if (case.verificationGoal == TrainerVerificationGoal.OLL_ORIENTED && case.cubeSize == 3) {
            // Apply T-Perm so the cube finishes with U oriented (OLL done) and PLL still unsolved.
            solved.applyMoves("R U R' U' R' F R2 U' R' U' R U R' F'")
        } else {
            solved
        }
        return base.applyMoves(setup)
    }
}
