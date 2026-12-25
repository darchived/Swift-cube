package com.example.timer.cube

import com.example.timer.model.CubeEvent

enum class CubeFace(val index: Int) {
    U(0), // White
    R(1), // Red
    F(2), // Green
    D(3), // Yellow
    L(4), // Orange
    B(5), // Blue
}

enum class CubeColor(val argb: Long) {
    WHITE(0xFFFFFFFFL),
    RED(0xFFC62828L),
    GREEN(0xFF2E7D32L),
    YELLOW(0xFFF9A825L),
    ORANGE(0xFFEF6C00L),
    BLUE(0xFF1565C0L),
}

/**
 * Mathematically accurate NxN cube state model supporting standard WCA outer turns,
 * wide turns (Uw, 3Uw, lowercase), and slice turns (M, E, S) on 2x2 through 7x7 cubes.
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

    fun applyScramble(notation: String): CubeState {
        val next = copy()
        notation.trim().split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .forEach { token -> next.applyMove(token) }
        return next
    }

    fun applyMove(token: String) {
        val parsed = parseMove(token, size) ?: return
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

    private data class ParsedMove(
        val axis: Char,
        val startLayer: Int,
        val layerCount: Int,
        val turns: Int, // 1 = CW, 2 = 180, 3 = CCW
    )

    companion object {
        private val MOVE_REGEX = Regex("^(\\d*)([UDLRFBudlrfbMES])(w)?(['2]?)$")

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
            return CubeState(
                size = n,
                stickers = Array(6) { f -> Array(n * n) { defaults[f] } },
            )
        }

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

        private fun parseMove(raw: String, size: Int): ParsedMove? {
            val match = MOVE_REGEX.matchEntire(raw.trim()) ?: return null
            val prefixStr = match.groupValues[1]
            val faceChar = match.groupValues[2][0]
            val hasWideSuffix = match.groupValues[3] == "w"
            val suffix = match.groupValues[4]

            val turns = when (suffix) {
                "'" -> 3
                "2" -> 2
                else -> 1
            }

            // Slice moves (M follows L, E follows D, S follows F)
            when (faceChar) {
                'M' -> return if (size >= 3) ParsedMove('L', 1, size - 2, turns) else null
                'E' -> return if (size >= 3) ParsedMove('D', 1, size - 2, turns) else null
                'S' -> return if (size >= 3) ParsedMove('F', 1, size - 2, turns) else null
            }

            val isLower = faceChar.isLowerCase()
            val axis = faceChar.uppercaseChar()
            val isWide = hasWideSuffix || isLower
            val layers = when {
                prefixStr.isNotEmpty() -> prefixStr.toIntOrNull()?.coerceIn(1, size) ?: return null
                isWide -> 2.coerceAtMost(size)
                else -> 1
            }
            return ParsedMove(axis = axis, startLayer = 0, layerCount = layers, turns = turns)
        }
    }
}
