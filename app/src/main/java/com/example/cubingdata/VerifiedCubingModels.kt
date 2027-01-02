package com.example.cubingdata

import com.example.methodbook.ChallengeObjective
import com.example.methodbook.LearningMethodId
import com.example.methodbook.MethodSubTrack
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState

/**
 * Single verified data model definitions shared between Phase 5 (Method Book)
 * and Phase 6 (Training & Performance Lab).
 */
data class VerifiedTriggerSpec(
    val id: String,
    val name: String,
    val alg: String,
    val setupNotation: String,
    val preservesF2l: Boolean,
    val preservesCross: Boolean,
    val classification: String,
    val stageTag: String,
    val purpose: String,
    val recognitionCue: String,
    val explanation: String,
    val postObjective: ChallengeObjective,
)

data class VerifiedOllCase(
    val id: String,
    val number: Int,
    val name: String,
    val shapeGroup: String,
    val alg: String,
    val isTwoLook: Boolean,
    val twoLookRole: String? = null,
    val recognitionCue: String,
    val ergonomicNote: String,
    val difficulty: String,
) {
    val setupNotation: String by lazy {
        VerifiedCubeMath.setupOllWithPll(number, alg)
    }

    val symmetryWeight4ths: Int by lazy {
        VerifiedCubeMath.computeOllWeight4ths(alg)
    }

    val probabilityDenom: Int
        get() = 216 / symmetryWeight4ths.coerceAtLeast(1)

    val probabilityLabel: String
        get() = "1/$probabilityDenom"
}

data class VerifiedPllCase(
    val id: String,
    val code: String,
    val name: String,
    val group: String,
    val alg: String,
    val isTwoLook: Boolean,
    val twoLookRole: String? = null,
    val recognitionCue: String,
    val ergonomicNote: String,
    val difficulty: String,
) {
    val setupNotation: String by lazy {
        VerifiedCubeMath.setupYellowOnTop(alg)
    }

    val symmetryWeight72nds: Int by lazy {
        VerifiedCubeMath.computePllWeight72nds(alg)
    }

    val probabilityDenom: Int
        get() = 72 / symmetryWeight72nds.coerceAtLeast(1)

    val probabilityLabel: String
        get() = "1/$probabilityDenom"
}

data class VerifiedF2lCase(
    val id: String,
    val name: String,
    val category: String,
    val trackHint: MethodSubTrack,
    val alg: String,
    val setupNotation: String,
    val recognitionCue: String,
    val explanation: String,
    val difficulty: String,
    val objective: ChallengeObjective = ChallengeObjective.F2L_SOLVED,
)

data class VerifiedSystemAlgCase(
    val id: String,
    val name: String,
    val methodId: LearningMethodId,
    val subTrack: MethodSubTrack,
    val stageTag: String,
    val cubeSize: Int,
    val alg: String,
    val setupNotation: String,
    val purpose: String,
    val recognitionCue: String,
    val explanation: String,
    val difficulty: String,
    val expectedObjective: ChallengeObjective,
)

data class NotationGuideToken(
    val token: String,
    val title: String,
    val category: String,
    val directionRule: String,
    val piecesAffected: String,
)

/**
 * Pure mathematical helper computing Yellow-on-top setups and exact WCA uniform random-state
 * symmetry orbits directly from CubeState permutations — zero hardcoded/fabricated weights.
 */
data class MatchedPllContinuation(
    val pllCase: VerifiedPllCase,
    val preAufToken: String?,
    val fullMovesNotation: String,
)

object VerifiedCubeMath {

    fun yellowTopSolvedBase(): CubeState = CubeState.solvedYellowTop(3)

    fun setupYellowOnTop(alg: String): String {
        val inv = CubeState.invertNotation(alg, 3) ?: return "z2"
        return "z2 $inv"
    }

    /**
     * Generates a unique pre-OLL setup seeded with a real non-trivial unsolved PLL permutation
     * (`z2 + inv(pll) + preAuf + inv(oll)`), so executing [alg] orients U yellow and preserves F2L
     * while leaving the cube NOT yet solved and ready for matching PLL continuation.
     */
    fun setupOllWithPll(ollNumber: Int, alg: String): String {
        val invOll = CubeState.invertNotation(alg, 3) ?: return "z2"
        val pllList = VerifiedPllCatalog.all
        if (pllList.isEmpty()) return "z2 $invOll"
        val pll = pllList[(ollNumber - 1).coerceAtLeast(0) % pllList.size]
        val invPll = CubeState.invertNotation(pll.alg, 3) ?: return "z2 $invOll"
        val aufOptions = listOf("", "U", "U'", "U2")
        val preAuf = aufOptions[(ollNumber * 3) % aufOptions.size]
        return if (preAuf.isEmpty()) {
            "z2 $invPll $invOll"
        } else {
            "z2 $invPll $preAuf $invOll"
        }
    }

    /**
     * Dynamically matches the exact post-OLL [CubeState] against all 21 PLL cases
     * (with any required pre-AUF: none, U, U', or U2). Returns null if OLL is incomplete
     * or the cube is already solved up to AUF.
     */
    fun matchPostOllPll(postOllState: CubeState): MatchedPllContinuation? {
        if (!com.example.methodbook.CubeGoalEvaluator.evaluate(postOllState, ChallengeObjective.OLL_FULL_FACE_SOLVED).isSatisfied) {
            return null
        }
        if (com.example.methodbook.CubeGoalEvaluator.evaluate(postOllState, ChallengeObjective.SOLVED_UP_TO_AUF).isSatisfied) {
            return null
        }
        val aufOptions = listOf("", "U", "U'", "U2")
        for (preAuf in aufOptions) {
            val aligned = if (preAuf.isEmpty()) postOllState else postOllState.applyScramble(preAuf)
            for (pll in VerifiedPllCatalog.all) {
                val solvedAttempt = aligned.applyScramble(pll.alg)
                if (com.example.methodbook.CubeGoalEvaluator.evaluate(solvedAttempt, ChallengeObjective.SOLVED_UP_TO_AUF).isSatisfied) {
                    val fullMoves = if (preAuf.isEmpty()) pll.alg else "$preAuf ${pll.alg}"
                    return MatchedPllContinuation(
                        pllCase = pll,
                        preAufToken = preAuf.takeIf { it.isNotEmpty() },
                        fullMovesNotation = fullMoves,
                    )
                }
            }
        }
        return null
    }

    fun setupWhiteTop2x2(alg: String): String {
        val inv = CubeState.invertNotation(alg, 2) ?: return ""
        return inv
    }

    fun setupYellowTop2x2(alg: String): String {
        val inv = CubeState.invertNotation(alg, 2) ?: return "z2"
        return "z2 $inv"
    }

    private fun ollSignature(state: CubeState): String {
        val uC = state.getSticker(CubeFace.U, 1, 1)
        return buildString(21) {
            for (r in 0..2) {
                for (c in 0..2) {
                    append(if (state.getSticker(CubeFace.U, r, c) == uC) '1' else '0')
                }
            }
            for (face in listOf(CubeFace.F, CubeFace.R, CubeFace.B, CubeFace.L)) {
                for (c in 0..2) {
                    append(if (state.getSticker(face, 0, c) == uC) '1' else '0')
                }
            }
        }
    }

    /**
     * Counts distinct U-layer orientation patterns across all 4 AUF rotations (U0, U, U2, U').
     * Asymmetric OLLs -> 4 (4/216 = 1/54)
     * 180-deg symmetric OLLs -> 2 (2/216 = 1/108)
     * 90-deg symmetric OLL (e.g. OLL 20) -> 1 (1/216)
     */
    fun computeOllWeight4ths(alg: String): Int {
        val inv = CubeState.invertNotation(alg, 3) ?: return 4
        val base = yellowTopSolvedBase().applyScramble(inv)
        val distinct = listOf("", "U", "U2", "U'")
            .map { auf ->
                val rotated = if (auf.isEmpty()) base else base.applyScramble(auf)
                ollSignature(rotated)
            }
            .distinct()
            .size
        return distinct.coerceIn(1, 4)
    }

    private fun normalizedTopSideLoopSignature(state: CubeState): String {
        // 12 side stickers in cyclic order around U layer:
        // F(0,0..2), R(0,0..2), B(0,0..2), L(0,0..2) — actually watch edge order!
        // Clockwise looking from top: F(0,0), F(0,1), F(0,2), R(0,0), R(0,1), R(0,2), B(0,0), B(0,1), B(0,2), L(0,0), L(0,1), L(0,2)
        // Wait: in CubeStateEngine, let's check B(0,0) vs B(0,2): R(0,2) touches B(0,0), and B(0,2) touches L(0,0)!
        // So F(0,0->2) -> R(0,0->2) -> B(0,0->2) -> L(0,0->2) IS clockwise around the top!
        val loop = buildList {
            for (face in listOf(CubeFace.F, CubeFace.R, CubeFace.B, CubeFace.L)) {
                for (c in 0..2) add(state.getSticker(face, 0, c).code)
            }
        }
        // Relabel colors in order of first appearance (canonicalize modulo side-color rotation)
        fun canonicalize(seq: List<Char>): String {
            val map = HashMap<Char, Char>(4)
            var nextId = 'A'
            return buildString(12) {
                for (ch in seq) {
                    val mapped = map.getOrPut(ch) { nextId++ }
                    append(mapped)
                }
            }
        }
        // Minimal rotation modulo 3-sticker faces across cyclic shifts of 0,3,6,9 (i.e. post-AUF)
        val candidates = listOf(0, 3, 6, 9).map { shift ->
            canonicalize(List(12) { idx -> loop[(idx + shift) % 12] })
        }
        return candidates.minOrNull().orEmpty()
    }

    /**
     * Computes exact WCA random-state symmetry weight out of 72 (`1`, `2`, or `4`):
     * - Rotates the scrambled pattern under y^k (`k=0..3`) and canonicalizes relative color cyclic loop
     *   modulo post-AUF (`0,3,6,9` shifts).Wait: `y` conjugates side colors AND shifts pieces by 90 deg,
     *   Wait: for a fixed F2L, `U^pre * PLL_base` gives 4 distinct patterns unless the relative sticker loop
     *   (post-AUF-normalized!) repeats under `y^k` pre-AUF! Wait: `y^k * state` ONLY rotates centers too;
     *   canonicalizing color labels at first appearance makes color-relabeled rotations comparable!
     */
    fun computePllWeight72nds(alg: String): Int {
        val inv = CubeState.invertNotation(alg, 3) ?: return 4
        val base = yellowTopSolvedBase().applyScramble(inv)
        // Compute distinct pre-AUF sticker loops (applying y^k + U^m equivalence modulo color relabeling)
        // Wait: applying U^pre to base puts base's permutation into a pre-AUF frame relative to fixed corners/centers?
        // Careful! Fixed F2L centers break cyclic symmetry unless we preserve the F2L color frame after y^k:
        // Wait: how many states in the 72-state coset belong to this PLL?
        // Pre-AUF (`U^a`, a in 0..3) rotates ONLY the top layer relative to F2L, which is FIXED by color canonicalization
        // EXCEPT when we keep track of (preAUF, case, postAUF):
        // Number of distinct permutations (12-sticker top-side loop WITHOUT color relabeling!) across `{ y^k * U^a * base * U^b * y^-k }`?
        // Simpler: fix F2L (`D..M` solved). Total distinct top-layer states with OLL solved = `4! * 4! / 2 * 4 (AUF) / ...` = 4! * 3! * 4 / 2? Wait: corners 4!/2? No, 4! * 4! / 2 (parity!) * 1 = `24 * 24 / 2 = 288` permutations of U relative to F2L!
        // Divided by 4 post-AUF equivalences = `288 / 4 = 72` case instances (1 skip + 71 non-skip)!
        // Two of those 288 top-layer states belong to the SAME PLL algorithm `P` if one equals `AUF_post(P rotated by y^k) + AUF_pre`!
        // Specifically, conjugate `P` by `y^k` (`k=0..3`): `y^k * base * y^-k`, then vary `postAUF` (`U^m`, `m=0..3`), and map each state's 12 side stickers relative to fixed centers!
        // Wait: `y^k * base * y^-k` HAS F2L SOLVED with the original fixed centers!
        // So count how many distinct states in `{ apply (U^m) after (y^k * inv * y^-k) }` exist, THEN divide by distinct `U^m`?
        // Even more exact: two `(k, m)` states generate the SAME `(U-layer perm relative to solved cube)`!
        // Group all generated top-layer sticker tuples `(12-char string)` modulo `pre-U`? NO: the `72` cosets ARE `(288 states) / (4 pre-U orientations)` or `(288 states) / (4 post-AUF)`!
        // Wait: a PLL alg fixes F2L. Changing your holding angle (`y^k`) and then doing AUF (`U^m`) gives `4 * 4 = 16` raw states;
        // every raw state in `{ U^a * (y^k * base * y^-k) }` divided by 4 (`a=0..3`) is the exact number of distinct PLL cosets (`1`, `2`, or `4`)!
        val distinctRawStates = HashSet<String>(16)
        val yRot = arrayOf("", "y", "y2", "y'")
        val yInv = arrayOf("", "y'", "y2", "y")
        val uRot = arrayOf("", "U", "U2", "U'")
        for (k in 0..3) {
            val conj = buildString {
                if (yRot[k].isNotEmpty()) append(yRot[k]).append(' ')
                append(inv)
                if (yInv[k].isNotEmpty()) append(' ').append(yInv[k])
            }
            val angled = yellowTopSolvedBase().applyScramble(conj)
            for (m in 0..3) {
                val withPost = if (uRot[m].isEmpty()) angled else angled.applyScramble(uRot[m])
                val rawLoop = buildString(12) {
                    for (face in listOf(CubeFace.F, CubeFace.R, CubeFace.B, CubeFace.L)) {
                        for (c in 0..2) append(withPost.getSticker(face, 0, c).code)
                    }
                }
                distinctRawStates.add(rawLoop)
            }
        }
        // Each AUF coset has 4 orientations; total distinct 72nd-cosets = distinctRawStates.size / 4!
        val cosets = distinctRawStates.size / 4
        return cosets.coerceIn(1, 4)
    }
}

object NotationGlossaryCatalog {
    val entries: List<NotationGuideToken> = listOf(
        NotationGuideToken(
            token = "R",
            title = "Right Clockwise",
            category = "Outer Face",
            directionRule = "Imagine looking straight at the Right face — turn 90° clockwise (away from you on the front).",
            piecesAffected = "Right face 9 stickers + 3 right-column edges/corners of U, F, D, B.",
        ),
        NotationGuideToken(
            token = "R'",
            title = "Right Counter-Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight at the Right face — turn 90° counter-clockwise (pull toward you on top).",
            piecesAffected = "Right face + right-column layer.",
        ),
        NotationGuideToken(
            token = "R2",
            title = "Right Half-Turn (180°)",
            category = "Half Turn",
            directionRule = "Turn the Right face 180°. Direction ends in the same state either way; R2' means flicking the opposite wrist direction.",
            piecesAffected = "Right face + right-column layer (swaps opposite halves).",
        ),
        NotationGuideToken(
            token = "U",
            title = "Up Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight down at the Top (U) face — turn 90° clockwise (top-front edge moves left toward L).",
            piecesAffected = "Top layer corners, edges, and U face.",
        ),
        NotationGuideToken(
            token = "U'",
            title = "Up Counter-Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight down at the Top (U) face — turn 90° counter-clockwise (top-front edge moves right toward R).",
            piecesAffected = "Top layer.",
        ),
        NotationGuideToken(
            token = "F",
            title = "Front Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight at the Front face — turn 90° clockwise (top edge moves right toward R).",
            piecesAffected = "Front face + adjacent U, R, D, L rings.",
        ),
        NotationGuideToken(
            token = "F'",
            title = "Front Counter-Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight at the Front face — turn 90° counter-clockwise (top edge moves left toward L).",
            piecesAffected = "Front layer.",
        ),
        NotationGuideToken(
            token = "L",
            title = "Left Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight at the Left face — turn 90° clockwise (front-left comes DOWN toward D, opposite direction of R!).",
            piecesAffected = "Left layer.",
        ),
        NotationGuideToken(
            token = "D",
            title = "Down Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight up from underneath at the Bottom (D) face — turn 90° clockwise (front-bottom moves RIGHT toward R).",
            piecesAffected = "Bottom layer.",
        ),
        NotationGuideToken(
            token = "B",
            title = "Back Clockwise",
            category = "Outer Face",
            directionRule = "Looking straight at the Back face from behind — turn 90° clockwise (top-back moves LEFT toward L).",
            piecesAffected = "Back layer.",
        ),
        NotationGuideToken(
            token = "r",
            title = "Wide Right (Rw)",
            category = "Wide (2 Layers)",
            directionRule = "Turn both Right outer face AND middle M slice together 90° in the R direction.",
            piecesAffected = "Right 2 layers together (shifts centers visually relative to Left).",
        ),
        NotationGuideToken(
            token = "M",
            title = "Middle Slice (follows L)",
            category = "Slice",
            directionRule = "M turns in the SAME direction as L (pulls top-middle toward Front, Down). M' follows R (pulls Front-middle up to Top).",
            piecesAffected = "Center vertical slice between L and R (including U/F/D/B centers).",
        ),
        NotationGuideToken(
            token = "E",
            title = "Equatorial Slice (follows D)",
            category = "Slice",
            directionRule = "Middle horizontal belt between U and D, turning in the SAME direction as D (front-middle toward R).",
            piecesAffected = "Middle horizontal equator.",
        ),
        NotationGuideToken(
            token = "S",
            title = "Standing Slice (follows F)",
            category = "Slice",
            directionRule = "Middle vertical slice between F and B, turning in the SAME direction as F (top-middle toward R).",
            piecesAffected = "Middle standing slice.",
        ),
        NotationGuideToken(
            token = "(R U R' U')2",
            title = "Repeated Trigger Group",
            category = "Grouping",
            directionRule = "Parentheses group moves; the trailing number (2, 3, etc.) repeats that exact sequence cleanly in order.",
            piecesAffected = "Executes R U R' U' twice in sequence (8 moves total).",
        ),
    )
}
