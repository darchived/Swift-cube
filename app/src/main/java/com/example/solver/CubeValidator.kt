package com.example.solver

import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import cs.min2phase.Search

/**
 * Comprehensive mathematical validator for Rubik's Cube states.
 * Checks sticker counts, color counts, centers, physical piece combinations,
 * corner twist sum (mod 3), edge flip sum (mod 2), permutation parity, and
 * cross-checks 3×3 configurations with cs.min2phase.Search.verify.
 */
object CubeValidator {

    internal data class StickerRef(val face: CubeFace, val row: Int, val col: Int)

    // Standard solved opposite pairs (U-D, R-L, F-B)
    private val oppositeColors = mapOf(
        CubeColor.WHITE to CubeColor.YELLOW,
        CubeColor.YELLOW to CubeColor.WHITE,
        CubeColor.RED to CubeColor.ORANGE,
        CubeColor.ORANGE to CubeColor.RED,
        CubeColor.GREEN to CubeColor.BLUE,
        CubeColor.BLUE to CubeColor.GREEN,
    )

    // 3x3 corners ordered [U/D sticker, clockwise-1, clockwise-2]
    private val corners3 = listOf(
        "URF" to listOf(StickerRef(CubeFace.U, 2, 2), StickerRef(CubeFace.R, 0, 0), StickerRef(CubeFace.F, 0, 2)),
        "UFL" to listOf(StickerRef(CubeFace.U, 2, 0), StickerRef(CubeFace.F, 0, 0), StickerRef(CubeFace.L, 0, 2)),
        "ULB" to listOf(StickerRef(CubeFace.U, 0, 0), StickerRef(CubeFace.L, 0, 0), StickerRef(CubeFace.B, 0, 2)),
        "UBR" to listOf(StickerRef(CubeFace.U, 0, 2), StickerRef(CubeFace.B, 0, 0), StickerRef(CubeFace.R, 0, 2)),
        "DFR" to listOf(StickerRef(CubeFace.D, 0, 2), StickerRef(CubeFace.F, 2, 2), StickerRef(CubeFace.R, 2, 0)),
        "DLF" to listOf(StickerRef(CubeFace.D, 0, 0), StickerRef(CubeFace.L, 2, 2), StickerRef(CubeFace.F, 2, 0)),
        "DBL" to listOf(StickerRef(CubeFace.D, 2, 0), StickerRef(CubeFace.B, 2, 2), StickerRef(CubeFace.L, 2, 0)),
        "DRB" to listOf(StickerRef(CubeFace.D, 2, 2), StickerRef(CubeFace.R, 2, 2), StickerRef(CubeFace.B, 2, 0)),
    )

    // 3x3 edges ordered [primary U/D/F/B sticker, secondary sticker]
    private val edges3 = listOf(
        "UR" to listOf(StickerRef(CubeFace.U, 1, 2), StickerRef(CubeFace.R, 0, 1)),
        "UF" to listOf(StickerRef(CubeFace.U, 2, 1), StickerRef(CubeFace.F, 0, 1)),
        "UL" to listOf(StickerRef(CubeFace.U, 1, 0), StickerRef(CubeFace.L, 0, 1)),
        "UB" to listOf(StickerRef(CubeFace.U, 0, 1), StickerRef(CubeFace.B, 0, 1)),
        "DR" to listOf(StickerRef(CubeFace.D, 1, 2), StickerRef(CubeFace.R, 2, 1)),
        "DF" to listOf(StickerRef(CubeFace.D, 0, 1), StickerRef(CubeFace.F, 2, 1)),
        "DL" to listOf(StickerRef(CubeFace.D, 1, 0), StickerRef(CubeFace.L, 2, 1)),
        "DB" to listOf(StickerRef(CubeFace.D, 2, 1), StickerRef(CubeFace.B, 2, 1)),
        "FR" to listOf(StickerRef(CubeFace.F, 1, 2), StickerRef(CubeFace.R, 1, 0)),
        "FL" to listOf(StickerRef(CubeFace.F, 1, 0), StickerRef(CubeFace.L, 1, 2)),
        "BL" to listOf(StickerRef(CubeFace.B, 1, 2), StickerRef(CubeFace.L, 1, 0)),
        "BR" to listOf(StickerRef(CubeFace.B, 1, 0), StickerRef(CubeFace.R, 1, 2)),
    )

    // 2x2 corners ordered [U/D sticker, clockwise-1, clockwise-2]
    internal val corners2 = listOf(
        listOf(StickerRef(CubeFace.U, 1, 1), StickerRef(CubeFace.R, 0, 0), StickerRef(CubeFace.F, 0, 1)), // 0: URF
        listOf(StickerRef(CubeFace.U, 1, 0), StickerRef(CubeFace.F, 0, 0), StickerRef(CubeFace.L, 0, 1)), // 1: UFL
        listOf(StickerRef(CubeFace.U, 0, 0), StickerRef(CubeFace.L, 0, 0), StickerRef(CubeFace.B, 0, 1)), // 2: ULB
        listOf(StickerRef(CubeFace.U, 0, 1), StickerRef(CubeFace.B, 0, 0), StickerRef(CubeFace.R, 0, 1)), // 3: UBR
        listOf(StickerRef(CubeFace.D, 0, 1), StickerRef(CubeFace.F, 1, 1), StickerRef(CubeFace.R, 1, 0)), // 4: DFR
        listOf(StickerRef(CubeFace.D, 0, 0), StickerRef(CubeFace.L, 1, 1), StickerRef(CubeFace.F, 1, 0)), // 5: DLF
        listOf(StickerRef(CubeFace.D, 1, 1), StickerRef(CubeFace.R, 1, 1), StickerRef(CubeFace.B, 1, 0)), // 6: DRB
        listOf(StickerRef(CubeFace.D, 1, 0), StickerRef(CubeFace.B, 1, 1), StickerRef(CubeFace.L, 1, 0)), // 7: DBL (fixed ref)
    )

    // Standard home color triplets matching corners2/corners3 in solved order (U=W,R=R,F=G,D=Y,L=O,B=B)
    private val cornerFaceOrder = listOf(
        Triple(CubeFace.U, CubeFace.R, CubeFace.F), // URF
        Triple(CubeFace.U, CubeFace.F, CubeFace.L), // UFL
        Triple(CubeFace.U, CubeFace.L, CubeFace.B), // ULB
        Triple(CubeFace.U, CubeFace.B, CubeFace.R), // UBR
        Triple(CubeFace.D, CubeFace.F, CubeFace.R), // DFR
        Triple(CubeFace.D, CubeFace.L, CubeFace.F), // DLF
        Triple(CubeFace.D, CubeFace.B, CubeFace.L), // DBL
        Triple(CubeFace.D, CubeFace.R, CubeFace.B), // DRB
    )

    private val edgeFaceOrder = listOf(
        Pair(CubeFace.U, CubeFace.R), Pair(CubeFace.U, CubeFace.F),
        Pair(CubeFace.U, CubeFace.L), Pair(CubeFace.U, CubeFace.B),
        Pair(CubeFace.D, CubeFace.R), Pair(CubeFace.D, CubeFace.F),
        Pair(CubeFace.D, CubeFace.L), Pair(CubeFace.D, CubeFace.B),
        Pair(CubeFace.F, CubeFace.R), Pair(CubeFace.F, CubeFace.L),
        Pair(CubeFace.B, CubeFace.L), Pair(CubeFace.B, CubeFace.R),
    )

    fun validate(state: CubeState): DetailedValidationResult {
        val n = state.size
        val issues = mutableListOf<CubeValidationIssue>()
        val warnings = mutableListOf<String>()
        val expectedPerColor = n * n
        val colorCounts = state.stickerColorCounts()

        // 1. Sticker count / size range
        if (n !in 2..7) {
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.STICKER_COUNT,
                    "Cube size $n×$n is outside the supported 2×2–7×7 range.",
                    "Select a cube size between 2×2 and 7×7.",
                ),
            )
            return DetailedValidationResult(false, false, false, n, colorCounts, issues, warnings)
        }

        // 2. Color counts
        val wrongColors = CubeColor.entries.filter { (colorCounts[it] ?: 0) != expectedPerColor }
        if (wrongColors.isNotEmpty()) {
            val detail = wrongColors.joinToString(", ") {
                "${it.label} (${colorCounts[it] ?: 0}/$expectedPerColor)"
            }
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.COLOR_COUNT,
                    "Incorrect color counts: $detail.",
                    "Each of the 6 colors must appear exactly $expectedPerColor times.",
                ),
            )
        }

        // 3. Odd-cube centers
        if (n % 2 == 1) {
            val mid = n / 2
            val centers = CubeFace.entries.associateWith { state.getSticker(it, mid, mid) }
            if (centers.values.distinct().size != 6) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.CENTERS,
                        "Center stickers must show 6 different colors (one per face).",
                        "Check the middle sticker on U, R, F, D, L, and B so no color repeats.",
                    ),
                )
            } else {
                // Check standard opposite-center pairing as a helpful warning (non-blocking for valid cubes)
                val uColor = centers[CubeFace.U]
                val dColor = centers[CubeFace.D]
                val rColor = centers[CubeFace.R]
                val lColor = centers[CubeFace.L]
                val fColor = centers[CubeFace.F]
                val bColor = centers[CubeFace.B]
                val standardPairs = oppositeColors[uColor] == dColor &&
                    oppositeColors[rColor] == lColor &&
                    oppositeColors[fColor] == bColor
                if (!standardPairs) {
                    issues.add(
                        CubeValidationIssue(
                            ValidationIssueCategory.CENTERS,
                            "Opposite center colors do not form a standard Rubik's Cube layout.",
                            "Ensure White↔Yellow, Red↔Orange, and Green↔Blue sit on opposite faces.",
                        ),
                    )
                }
            }
        }

        // Bail early if basic sticker/color/center counts are wrong.
        if (issues.isNotEmpty()) {
            return DetailedValidationResult(
                isValidForSolver = false,
                isPhysicallyValid = false,
                isSolved = false,
                cubeSize = n,
                colorCounts = colorCounts,
                issues = issues,
                warnings = warnings,
            )
        }

        // 4. Size-specific mathematical solvability checks
        when (n) {
            2 -> validate2x2Pieces(state, issues)
            3 -> validate3x3Pieces(state, issues)
            else -> {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.UNSUPPORTED,
                        "Solving ${n}×${n} cubes is not yet supported in Phase 4.",
                        "Use 2×2 or 3×3 in the Solver, or explore ${n}×${n} turns in the 3D Playground.",
                    ),
                )
                return DetailedValidationResult(
                    isValidForSolver = false,
                    isPhysicallyValid = true,
                    isSolved = state.isSolved(),
                    cubeSize = n,
                    colorCounts = colorCounts,
                    issues = issues,
                    warnings = warnings,
                )
            }
        }

        val physicallyValid = issues.none { it.category != ValidationIssueCategory.UNSUPPORTED }
        return DetailedValidationResult(
            isValidForSolver = physicallyValid,
            isPhysicallyValid = physicallyValid,
            isSolved = physicallyValid && state.isSolved(),
            cubeSize = n,
            colorCounts = colorCounts,
            issues = issues,
            warnings = warnings,
        )
    }

    /**
     * Converts a 3×3 CubeState into the 54-char URFDLB facelet string expected by
     * cs.min2phase.Search by mapping each sticker color to the face whose center has that color.
     */
    fun toMin2PhaseFacelets(state: CubeState): String? {
        if (state.size != 3) return null
        val colorToFace = CubeFace.entries.associate { face ->
            state.getSticker(face, 1, 1) to face.notationChar
        }
        if (colorToFace.size != 6) return null
        return buildString(54) {
            CubeFace.entries.forEach { face ->
                for (r in 0 until 3) {
                    for (c in 0 until 3) {
                        val ch = colorToFace[state.getSticker(face, r, c)] ?: return null
                        append(ch)
                    }
                }
            }
        }
    }

    private fun validate3x3Pieces(state: CubeState, issues: MutableList<CubeValidationIssue>) {
        // Map each center color to its canonical face so arbitrary whole-cube orientations work.
        val colorToFace = CubeFace.entries.associate { face ->
            state.getSticker(face, 1, 1) to face
        }
        val expectedCorners = cornerFaceOrder.map { setOf(it.first, it.second, it.third) }
        val expectedEdges = edgeFaceOrder.map { setOf(it.first, it.second) }

        val cornerPerm = IntArray(8) { -1 }
        val cornerOrient = IntArray(8)
        val seenCorners = mutableSetOf<Int>()

        for ((idx, entry) in corners3.withIndex()) {
            val (label, refs) = entry
            val faces = refs.map { ref -> colorToFace[state.getSticker(ref.face, ref.row, ref.col)] }
            if (faces.any { it == null }) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "Corner $label contains an unrecognized color.",
                        "Verify all 3 stickers on corner $label.",
                    ),
                )
                return
            }
            val faceSet = faces.filterNotNull().toSet()
            val homeIdx = expectedCorners.indexOf(faceSet)
            if (homeIdx < 0) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "Corner $label has an impossible color combination (${faces.joinToString("-") { it!!.notationChar.toString() }}).",
                        "A corner cannot carry two opposite face colors or repeat a color. Check corner $label.",
                    ),
                )
                return
            }
            if (!seenCorners.add(homeIdx)) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "Duplicate corner piece detected at $label.",
                        "Each corner piece can appear only once. Recheck stickers around corner $label.",
                    ),
                )
                return
            }
            cornerPerm[idx] = homeIdx
            val homeRef = cornerFaceOrder[homeIdx].first // U or D face
            val orient = faces.indexOf(homeRef)
            if (orient < 0) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.ORIENTATION,
                        "Corner $label orientation could not be determined.",
                        "Recheck the 3 stickers on corner $label.",
                    ),
                )
                return
            }
            cornerOrient[idx] = orient
        }

        val edgePerm = IntArray(12) { -1 }
        val edgeOrient = IntArray(12)
        val seenEdges = mutableSetOf<Int>()

        for ((idx, entry) in edges3.withIndex()) {
            val (label, refs) = entry
            val faces = refs.map { ref -> colorToFace[state.getSticker(ref.face, ref.row, ref.col)] }
            if (faces.any { it == null }) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "Edge $label contains an unrecognized color.",
                        "Verify both stickers on edge $label.",
                    ),
                )
                return
            }
            val faceSet = faces.filterNotNull().toSet()
            val homeIdx = expectedEdges.indexOf(faceSet)
            if (homeIdx < 0) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "Edge $label has an impossible color combination (${faces.joinToString("-") { it!!.notationChar.toString() }}).",
                        "An edge cannot have two identical or opposite colors. Check edge $label.",
                    ),
                )
                return
            }
            if (!seenEdges.add(homeIdx)) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "Duplicate edge piece detected at $label.",
                        "Each edge piece can appear only once. Recheck stickers on edge $label.",
                    ),
                )
                return
            }
            edgePerm[idx] = homeIdx
            val homePrimary = edgeFaceOrder[homeIdx].first
            edgeOrient[idx] = if (faces[0] == homePrimary) 0 else 1
        }

        val twistSum = cornerOrient.sum()
        if (twistSum % 3 != 0) {
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.ORIENTATION,
                    "Corner twist error (orientation sum = $twistSum, must be divisible by 3).",
                    "A single corner appears twisted. Physically rotate or correct one corner's sticker colors.",
                ),
            )
        }

        val flipSum = edgeOrient.sum()
        if (flipSum % 2 != 0) {
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.ORIENTATION,
                    "Edge flip error (flipped edge count = $flipSum, must be even).",
                    "An odd number of edges are flipped. Recheck an edge piece's two sticker colors.",
                ),
            )
        }

        val cParity = permutationParity(cornerPerm)
        val eParity = permutationParity(edgePerm)
        if (cParity != eParity) {
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.PARITY,
                    "Permutation parity mismatch between corners and edges.",
                    "Two pieces appear swapped (impossible without taking the cube apart). Recheck sticker positions.",
                ),
            )
        }

        // Cross-check with min2phase if our checks passed.
        if (issues.isEmpty()) {
            val facelets = toMin2PhaseFacelets(state)
            if (facelets != null) {
                val code = runCatching { Search().verify(facelets) }.getOrDefault(-99)
                if (code != 0) {
                    issues.add(
                        CubeValidationIssue(
                            ValidationIssueCategory.PARITY,
                            min2PhaseErrorMessage(code),
                            "Double-check sticker positions across all 6 faces before solving.",
                        ),
                    )
                }
            }
        }
    }

    private fun validate2x2Pieces(state: CubeState, issues: MutableList<CubeValidationIssue>) {
        // Infer the cube's solved reference frame from the fixed DBL corner (index 7: D, B, L).
        val dbl = corners2[7].map { state.getSticker(it.face, it.row, it.col) }
        val dColor = dbl[0]
        val bColor = dbl[1]
        val lColor = dbl[2]
        val uColor = oppositeColors[dColor]
        val fColor = oppositeColors[bColor]
        val rColor = oppositeColors[lColor]

        if (uColor == null || fColor == null || rColor == null ||
            setOf(dColor, bColor, lColor).size != 3 ||
            oppositeColors[dColor] == bColor ||
            oppositeColors[dColor] == lColor ||
            oppositeColors[bColor] == lColor
        ) {
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.PIECES,
                    "The back-down-left corner (DBL) has an impossible color combination.",
                    "A 2×2 corner cannot have duplicate or opposite colors (White↔Yellow, Red↔Orange, Green↔Blue).",
                ),
            )
            return
        }

        // Check chirality (handedness) matches a standard cube.
        // Using solved color triplets as reference, verify DBL matches one of the 8 solved corner frames.
        val dblColors = listOf(dColor, bColor, lColor)
        if (!isValidCornerHandedness(dblColors)) {
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.ORIENTATION,
                    "The 2×2 color scheme has mirrored/reversed handedness relative to a standard cube.",
                    "Recheck the DBL corner stickers (White on U, Green on F, Red on R).",
                ),
            )
            return
        }

        val expectedCornerSets = listOf(
            setOf(uColor, rColor, fColor), // 0: URF
            setOf(uColor, fColor, lColor), // 1: UFL
            setOf(uColor, lColor, bColor), // 2: ULB
            setOf(uColor, bColor, rColor), // 3: UBR
            setOf(dColor, fColor, rColor), // 4: DFR
            setOf(dColor, lColor, fColor), // 5: DLF
            setOf(dColor, rColor, bColor), // 6: DRB
            setOf(dColor, bColor, lColor), // 7: DBL
        )
        val expectedOrientPrimary = listOf(uColor, uColor, uColor, uColor, dColor, dColor, dColor, dColor)
        val expectedCyclicOrder = listOf(
            listOf(uColor, rColor, fColor),
            listOf(uColor, fColor, lColor),
            listOf(uColor, lColor, bColor),
            listOf(uColor, bColor, rColor),
            listOf(dColor, fColor, rColor),
            listOf(dColor, lColor, fColor),
            listOf(dColor, rColor, bColor),
            listOf(dColor, bColor, lColor),
        )

        val seen = mutableSetOf<Int>()
        var twistSum = 0

        for (i in 0 until 8) {
            val colors = corners2[i].map { state.getSticker(it.face, it.row, it.col) }
            val homeIdx = expectedCornerSets.indexOf(colors.toSet())
            if (homeIdx < 0) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "2×2 corner #${i + 1} has an impossible color combination (${colors.joinToString("-") { it.code.toString() }}).",
                        "Make sure no corner has duplicate or opposite colors.",
                    ),
                )
                return
            }
            if (!seen.add(homeIdx)) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.PIECES,
                        "Duplicate 2×2 corner piece detected at corner #${i + 1}.",
                        "Each of the 8 corner pieces must appear exactly once.",
                    ),
                )
                return
            }
            // Check exact clockwise cyclic order (rejects mirrored single corner).
            val targetOrder = expectedCyclicOrder[homeIdx]
            val orient = colors.indexOf(expectedOrientPrimary[homeIdx])
            val rotated = listOf(colors[orient], colors[(orient + 1) % 3], colors[(orient + 2) % 3])
            if (rotated != targetOrder) {
                issues.add(
                    CubeValidationIssue(
                        ValidationIssueCategory.ORIENTATION,
                        "2×2 corner #${i + 1} has swapped stickers (mirrored piece).",
                        "Two stickers on that corner appear swapped relative to a physical cube.",
                    ),
                )
                return
            }
            twistSum += orient
        }

        if (twistSum % 3 != 0) {
            issues.add(
                CubeValidationIssue(
                    ValidationIssueCategory.ORIENTATION,
                    "2×2 corner twist error (orientation sum = $twistSum, must be divisible by 3).",
                    "A single corner appears twisted. Rotate one corner's color arrangement to balance the twist.",
                ),
            )
        }
    }

    /** Checks whether a [D, B, L] color triplet matches one of the 24 valid rotations of a standard cube. */
    private fun isValidCornerHandedness(dbl: List<CubeColor>): Boolean {
        val standardDblRotations = CubeState.solved(2).let { solved ->
            val all = mutableSetOf<List<CubeColor>>()
            // Generate all 24 rotations via x, y turns
            var c0 = solved
            repeat(4) {
                var c1 = c0
                repeat(4) {
                    var c2 = c1
                    repeat(4) {
                        all.add(corners2[7].map { c2.getSticker(it.face, it.row, it.col) })
                        c2 = c2.applyScramble("z")
                    }
                    c1 = c1.applyScramble("y")
                }
                c0 = c0.applyScramble("x")
            }
            all
        }
        return dbl in standardDblRotations
    }

    private fun permutationParity(perm: IntArray): Int {
        var inversions = 0
        for (i in perm.indices) {
            for (j in i + 1 until perm.size) {
                if (perm[i] > perm[j]) inversions++
            }
        }
        return inversions % 2
    }

    private fun min2PhaseErrorMessage(code: Int): String = when (code) {
        -1 -> "Invalid sticker count: expected 9 stickers per color."
        -2 -> "Invalid edge pieces: not all 12 edges are present once."
        -3 -> "Edge flip error: an odd number of edges are flipped."
        -4 -> "Invalid corner pieces: not all 8 corners are present once."
        -5 -> "Corner twist error: total corner twist must be divisible by 3."
        -6 -> "Permutation parity error: corners and edges cannot swap independently."
        else -> "Impossible 3×3 cube state (solver verification code $code)."
    }
}
