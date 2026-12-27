package com.example.playground

import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState

/**
 * Visibility toggle for unrelated cube pieces in educational 3D/2D views.
 * - [NORMAL]: Displays every sticker in its normal color.
 * - [BLACK]: Renders unrelated stickers in matte charcoal/black so target pieces stand out clearly.
 */
enum class UnrelatedPiecesMode(val label: String) {
    NORMAL("Normal"),
    BLACK("Black"),
}

/**
 * Defines which physical pieces remain colored when [UnrelatedPiecesMode.BLACK] is selected.
 * Masking operates by **piece identity** on the live [CubeState] (for example, hiding corners
 * while leaving all 4 White edges + centers visible in Daisy/Cross lessons).
 */
enum class CubeFocusKind {
    NONE,
    DAISY_EDGES,
    BOTTOM_CROSS,
    FIRST_LAYER,
    F2L_SLOTS,
    TOP_CROSS_EO,
    OLL_TOP_STICKERS,
    PLL_LAST_LAYER,
    ROUX_FIRST_BLOCK,
    ROUX_BOTH_BLOCKS,
    ROUX_CMLL,
    ZZ_EOLINE,
    PETRUS_2X2X2,
    ORTEGA_FIRST_FACE,
    TOP_ORIENTED_2X2,
}

object CubeFocusMask {

    /** Matte dark charcoal tint used for unrelated stickers in [UnrelatedPiecesMode.BLACK] mode. */
    val MASKED_BLACK_COLOR_ARGB: Long = 0xFF1E1E20L

    /**
     * Computes a flat `6 * n * n` boolean mask indexed by `face.index * (n * n) + row * n + col`.
     * Returns `null` when [mode] is [UnrelatedPiecesMode.NORMAL] or [focus] is [CubeFocusKind.NONE].
     */
    fun computeVisibleMask(
        cubeState: CubeState,
        mode: UnrelatedPiecesMode,
        focus: CubeFocusKind,
    ): BooleanArray? {
        if (mode == UnrelatedPiecesMode.NORMAL || focus == CubeFocusKind.NONE) return null
        val n = cubeState.size
        val perFace = n * n
        val mask = BooleanArray(6 * perFace) { false }

        fun show(face: CubeFace, r: Int, c: Int) {
            if (r in 0 until n && c in 0 until n) {
                mask[face.index * perFace + r * n + c] = true
            }
        }

        fun showCenters() {
            if (n % 2 == 1) {
                val mid = n / 2
                CubeFace.entries.forEach { show(it, mid, mid) }
            }
        }

        fun showEdgeByColors(pred: (CubeColor, CubeColor) -> Boolean) {
            if (n < 3) return
            val mid = n / 2
            val edges = listOf(
                Triple(CubeFace.U to (n - 1 to mid), CubeFace.F to (0 to mid), Unit),
                Triple(CubeFace.U to (mid to n - 1), CubeFace.R to (0 to mid), Unit),
                Triple(CubeFace.U to (0 to mid), CubeFace.B to (0 to mid), Unit),
                Triple(CubeFace.U to (mid to 0), CubeFace.L to (0 to mid), Unit),
                Triple(CubeFace.D to (0 to mid), CubeFace.F to (n - 1 to mid), Unit),
                Triple(CubeFace.D to (mid to n - 1), CubeFace.R to (n - 1 to mid), Unit),
                Triple(CubeFace.D to (n - 1 to mid), CubeFace.B to (n - 1 to mid), Unit),
                Triple(CubeFace.D to (mid to 0), CubeFace.L to (n - 1 to mid), Unit),
                Triple(CubeFace.F to (mid to n - 1), CubeFace.R to (mid to 0), Unit),
                Triple(CubeFace.F to (mid to 0), CubeFace.L to (mid to n - 1), Unit),
                Triple(CubeFace.B to (mid to 0), CubeFace.R to (mid to n - 1), Unit),
                Triple(CubeFace.B to (mid to n - 1), CubeFace.L to (mid to 0), Unit),
            )
            for ((a, b, _) in edges) {
                val cA = cubeState.getSticker(a.first, a.second.first, a.second.second)
                val cB = cubeState.getSticker(b.first, b.second.first, b.second.second)
                if (pred(cA, cB)) {
                    show(a.first, a.second.first, a.second.second)
                    show(b.first, b.second.first, b.second.second)
                }
            }
        }

        fun showCornerByColors(pred: (CubeColor, CubeColor, CubeColor) -> Boolean) {
            val hi = n - 1
            val corners = listOf(
                listOf(Triple(CubeFace.U, hi, hi), Triple(CubeFace.F, 0, hi), Triple(CubeFace.R, 0, 0)),
                listOf(Triple(CubeFace.U, hi, 0), Triple(CubeFace.F, 0, 0), Triple(CubeFace.L, 0, hi)),
                listOf(Triple(CubeFace.U, 0, hi), Triple(CubeFace.R, 0, hi), Triple(CubeFace.B, 0, 0)),
                listOf(Triple(CubeFace.U, 0, 0), Triple(CubeFace.L, 0, 0), Triple(CubeFace.B, 0, hi)),
                listOf(Triple(CubeFace.D, 0, hi), Triple(CubeFace.F, hi, hi), Triple(CubeFace.R, hi, 0)),
                listOf(Triple(CubeFace.D, 0, 0), Triple(CubeFace.F, hi, 0), Triple(CubeFace.L, hi, hi)),
                listOf(Triple(CubeFace.D, hi, hi), Triple(CubeFace.R, hi, hi), Triple(CubeFace.B, hi, 0)),
                listOf(Triple(CubeFace.D, hi, 0), Triple(CubeFace.L, hi, 0), Triple(CubeFace.B, hi, hi)),
            )
            for (c in corners) {
                val col0 = cubeState.getSticker(c[0].first, c[0].second, c[0].third)
                val col1 = cubeState.getSticker(c[1].first, c[1].second, c[1].third)
                val col2 = cubeState.getSticker(c[2].first, c[2].second, c[2].third)
                if (pred(col0, col1, col2)) {
                    c.forEach { show(it.first, it.second, it.third) }
                }
            }
        }

        val mid = n / 2
        val dColor = if (n >= 3) cubeState.getSticker(CubeFace.D, mid, mid) else CubeColor.WHITE
        val uColor = if (n >= 3) cubeState.getSticker(CubeFace.U, mid, mid) else CubeColor.YELLOW
        val lColor = if (n >= 3) cubeState.getSticker(CubeFace.L, mid, mid) else CubeColor.ORANGE
        val rColor = if (n >= 3) cubeState.getSticker(CubeFace.R, mid, mid) else CubeColor.RED
        val fColor = if (n >= 3) cubeState.getSticker(CubeFace.F, mid, mid) else CubeColor.GREEN
        val bColor = if (n >= 3) cubeState.getSticker(CubeFace.B, mid, mid) else CubeColor.BLUE

        when (focus) {
            CubeFocusKind.NONE -> mask.fill(true)

            CubeFocusKind.DAISY_EDGES,
            CubeFocusKind.BOTTOM_CROSS,
            -> {
                showCenters()
                // Show all 4 edges that belong to the bottom (D) color (e.g. White).
                showEdgeByColors { a, b -> a == dColor || b == dColor }
            }

            CubeFocusKind.FIRST_LAYER -> {
                showCenters()
                showEdgeByColors { a, b -> a == dColor || b == dColor }
                showCornerByColors { a, b, c -> a == dColor || b == dColor || c == dColor }
            }

            CubeFocusKind.F2L_SLOTS -> {
                showCenters()
                // All bottom cross edges, all D corners, and all 4 middle-layer edges (non-U color).
                showEdgeByColors { a, b -> a != uColor && b != uColor || a == dColor || b == dColor }
                showCornerByColors { a, b, c -> a == dColor || b == dColor || c == dColor }
            }

            CubeFocusKind.TOP_CROSS_EO -> {
                showCenters()
                // Keep bottom two layers intact + show ONLY top-face (U) stickers on U edges so EO stands out.
                for (face in CubeFace.entries) {
                    for (r in 0 until n) {
                        for (c in 0 until n) {
                            val isBottomTwo = (face == CubeFace.D) || (face != CubeFace.U && r >= 1)
                            val isUStickerOnEdge = (face == CubeFace.U && (r == mid || c == mid))
                            if (isBottomTwo || isUStickerOnEdge) {
                                if (face != CubeFace.U || cubeState.getSticker(face, r, c) == uColor || (r == mid && c == mid)) {
                                    show(face, r, c)
                                }
                            }
                        }
                    }
                }
            }

            CubeFocusKind.OLL_TOP_STICKERS -> {
                // Standard OLL trainer mask: bottom 2 layers visible + ONLY U-colored stickers on the U layer!
                showCenters()
                for (face in CubeFace.entries) {
                    for (r in 0 until n) {
                        for (c in 0 until n) {
                            val isBottomTwo = (face == CubeFace.D) || (face != CubeFace.U && r >= 1)
                            val isUColorOnLastLayer = (face == CubeFace.U || r == 0) &&
                                cubeState.getSticker(face, r, c) == uColor
                            if (isBottomTwo || isUColorOnLastLayer) {
                                show(face, r, c)
                            }
                        }
                    }
                }
            }

            CubeFocusKind.PLL_LAST_LAYER -> {
                // PLL needs all 6 faces visible so side headlights/bars remain readable.
                mask.fill(true)
            }

            CubeFocusKind.ROUX_FIRST_BLOCK -> {
                showCenters()
                // Highlight all pieces containing L-center color (except U-color top layer pieces).
                showEdgeByColors { a, b -> (a == lColor || b == lColor) && a != uColor && b != uColor }
                showCornerByColors { a, b, c ->
                    (a == lColor || b == lColor || c == lColor) &&
                        (a == dColor || b == dColor || c == dColor)
                }
            }

            CubeFocusKind.ROUX_BOTH_BLOCKS -> {
                showCenters()
                showEdgeByColors { a, b ->
                    (a == lColor || b == lColor || a == rColor || b == rColor) && a != uColor && b != uColor
                }
                showCornerByColors { a, b, c ->
                    (a == lColor || b == lColor || c == lColor || a == rColor || b == rColor || c == rColor) &&
                        (a == dColor || b == dColor || c == dColor)
                }
            }

            CubeFocusKind.ROUX_CMLL -> {
                showCenters()
                // Bottom blocks + all 4 U-layer corners visible; M-slice edges blacked out so CMLL pops!
                showEdgeByColors { a, b ->
                    (a == lColor || b == lColor || a == rColor || b == rColor) && a != uColor && b != uColor
                }
                showCornerByColors { _, _, _ -> true }
            }

            CubeFocusKind.ZZ_EOLINE -> {
                showCenters()
                // Highlight DF and DB line edges + keep centers visible.
                showEdgeByColors { a, b ->
                    ((a == dColor && b == fColor) || (a == fColor && b == dColor)) ||
                        ((a == dColor && b == bColor) || (a == bColor && b == dColor))
                }
            }

            CubeFocusKind.PETRUS_2X2X2 -> {
                showCenters()
                // D, B, L 2x2x2 block pieces
                val blockColors = setOf(dColor, bColor, lColor)
                showCornerByColors { a, b, c -> a in blockColors && b in blockColors && c in blockColors }
                showEdgeByColors { a, b -> a in blockColors && b in blockColors }
            }

            CubeFocusKind.ORTEGA_FIRST_FACE -> {
                // Keep all stickers matching the dominant bottom-face color visible on 2x2 (color-neutral Ortega).
                val dCounts = mutableMapOf<CubeColor, Int>()
                for (r in 0 until n) {
                    for (c in 0 until n) {
                        val col = cubeState.getSticker(CubeFace.D, r, c)
                        dCounts[col] = (dCounts[col] ?: 0) + 1
                    }
                }
                val target = dCounts.maxByOrNull { it.value }?.key ?: CubeColor.WHITE
                for (face in CubeFace.entries) {
                    for (r in 0 until n) {
                        for (c in 0 until n) {
                            if (cubeState.getSticker(face, r, c) == target) show(face, r, c)
                        }
                    }
                }
            }

            CubeFocusKind.TOP_ORIENTED_2X2 -> {
                // Show white bottom + yellow top stickers on 2x2.
                for (face in CubeFace.entries) {
                    for (r in 0 until n) {
                        for (c in 0 until n) {
                            val col = cubeState.getSticker(face, r, c)
                            if (col == CubeColor.WHITE || col == CubeColor.YELLOW) show(face, r, c)
                        }
                    }
                }
            }
        }
        return mask
    }
}
