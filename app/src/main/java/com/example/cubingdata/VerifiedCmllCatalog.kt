package com.example.cubingdata

import com.example.methodbook.ChallengeObjective

data class VerifiedCmllCase(
    val id: String,
    val number: Int,
    val code: String,
    val name: String,
    val group: String, // O, H, Pi, U, T, S, As, L
    val alg: String,
    val isTwoLookCore: Boolean,
    val recognitionCue: String,
    val ergonomicNote: String,
    val difficulty: String,
) {
    val setupNotation: String by lazy {
        VerifiedCubeMath.setupYellowOnTop(alg)
    }

    val objective: ChallengeObjective = ChallengeObjective.ROUX_CMLL_SOLVED
}

/**
 * Complete 42-case standard Roux CMLL registry:
 * - O (2)
 * - H (4)
 * - Pi (6)
 * - U (6)
 * - T (6)
 * - S (Sune, 6)
 * - As (Anti-Sune, 6)
 * - L (Bowtie, 6)
 * Total = 42 distinct corner states on top layer while preserving Left & Right 1×2×3 Roux blocks.
 */
object VerifiedCmllCatalog {

    private fun cmll(
        num: Int,
        code: String,
        name: String,
        group: String,
        alg: String,
        cue: String,
        note: String,
        difficulty: String = "Intermediate",
        twoLook: Boolean = false,
    ) = VerifiedCmllCase(
        id = "cmll_${num.toString().padStart(2, '0')}",
        number = num,
        code = code,
        name = name,
        group = group,
        alg = alg,
        isTwoLookCore = twoLook,
        recognitionCue = cue,
        ergonomicNote = note,
        difficulty = difficulty,
    )

    val all: List<VerifiedCmllCase> = listOf(
        // ==================== O GROUP (2) — Corners Oriented ====================
        cmll(1, "O1", "O · Adjacent Swap", "O",
            "R U R' U' R' F R2 U' R' U' R U R' F'",
            "All 4 U-corners yellow up; headlights on Left -> T-Perm / Jb swaps Right corners.",
            "Roux ignores M-slice edges, so standard T-Perm or J-Perm both solve O1 cleanly.", "Easy", twoLook = true),
        cmll(2, "O2", "O · Diagonal Swap", "O",
            "F R U' R' U' R U R' F' R U R' U' R' F R F'",
            "All 4 U-corners yellow up; zero headlights anywhere -> Y-Perm diagonal swap.",
            "Classic 2-Look CMLL corner diagonal finish.", "Easy", twoLook = true),

        // ==================== H GROUP (4) — Double Headlights ====================
        cmll(3, "H1", "H · Columns (Pure)", "H",
            "R U R' U R U' R' U R U2 R'",
            "0 corners yellow up; Front & Back headlights; F/B corner stickers match Left/Right pairs.",
            "Pure 2-gen `<R, U>` Double Sune preserves corner permutation.", "Easy"),
        cmll(4, "H2", "H · Rows", "H",
            "F R U R' U' R U R' U' R U R' U' F'",
            "0 corners yellow up; Front & Back headlights; corner stickers form matching Front & Back bars.",
            "Triple Sexy wrapped in `F ... F'`.", "Easy"),
        cmll(5, "H3", "H · Front Bar / Columns", "H",
            "R U R' U R U L' U R' U' L",
            "0 corners yellow up; Front row matches, Back corners opposite.",
            "Zero F moves — clean `<R, U, L>` commutator.", "Intermediate"),
        cmll(6, "H4", "H · Diagonal H", "H",
            "r U' r2 D' r U' r' D r2 U r'",
            "0 corners yellow up; diagonal opposite stickers on UFR/UBL.",
            "Classic Roux wide `r`/`D` commutator.", "Advanced"),

        // ==================== Pi GROUP (6) ====================
        cmll(7, "Pi1", "Pi · Right Bar", "Pi",
            "R U2 R2 U' R2 U' R2 U2 R",
            "Headlights on Left, outward F/B stickers on Right -> Bruno (`OLL 22`) preserves corners.",
            "Fastest 2-gen `<R, U>` Bruno sequence!", "Easy"),
        cmll(8, "Pi2", "Pi · Front Slash", "Pi",
            "F R' F' R U2 R U' R' U R U2 R'",
            "Left headlights + diagonal-matching Front-Right pair.",
            "Opens with quick Inverse Sledge into clean `<R, U>`.", "Intermediate"),
        cmll(9, "Pi3", "Pi · Back Slash", "Pi",
            "R' F R U F U' R U R' U' F'",
            "Left headlights + Back-Right matching corner stickers.",
            "Concise 11-move `<R, U, F>` flow.", "Intermediate"),
        cmll(10, "Pi4", "Pi · Checker / X", "Pi",
            "R U R' U' R' F R2 U R' U' R U R' U' F'",
            "All 4 corner pairs alternate opposite colors around U.",
            "Flows like a modified T-Perm without final block break.", "Intermediate"),
        cmll(11, "Pi5", "Pi · Left Column", "Pi",
            "R U' L' U R' U L U L' U L",
            "Left headlights form solid matching bar on Left; Right diagonal.",
            "Pure `<R, U, L>` trigger (Niklas + Sune).", "Intermediate"),
        cmll(12, "Pi6", "Pi · Columns", "Pi",
            "R' U' R' F R F' R U' R' U2 R",
            "Front and Back corner side pairs match across R/L.",
            "Zero regrips — Sledgehammer embedded inside `<R, U>`.", "Advanced"),

        // ==================== U GROUP (6) ====================
        cmll(13, "U1", "U · Forward Slash (Diag)", "U",
            "R2 D R' U2 R D' R' U2 R'",
            "2 Back yellow corners up, Front headlights -> pure 8-move `U1` commutator!",
            "One of the most famous 8-move CMLL / COLL algs.", "Easy"),
        cmll(14, "U2", "U · Back Slash", "U",
            "F R U R' U' F'",
            "Notice how `F R U R' U' F'` gives one specific U-corner twist + permutation!",
            "Wait: ultra-short 6-move `<R, U, F>` corner trigger! (Different from OLL because M-edges don't matter.)", "Easy"),
        cmll(15, "U3", "U · Left Bar", "U",
            "R2 D' R U2 R' D R U2 R",
            "Back yellow corners up, Front headlights -> Left bar + Back opposite.",
            "Clean mirror of U1 (`R2 D' ...`).", "Intermediate"),
        cmll(16, "U4", "U · Front Bar", "U",
            "F R U' R' U R U R' U R U' R' F'",
            "Front corner bar matches while Back corners swap!",
            "Zero-rotation `<R, U, F>` Headlights Front-Bar.", "Intermediate"),
        cmll(17, "U5", "U · Back Bar / Rows", "U",
            "R' U' R U' R' U2 R2 U R' U R U2 R'",
            "2-gen `<R, U>` Headlights Back-Bar (`Anti-Sune` + `Sune` cancellation).",
            "Pure 2-gen `<R, U>` — fast flicks with zero regrips.", "Intermediate"),
        cmll(18, "U6", "U · Checkers / X", "U",
            "r U' r' U r' D' r U' r' D r",
            "No matching 2-corner side bars on any U side.",
            "Wide `r` + `D` commutator specific to Roux!", "Advanced"),

        // ==================== T GROUP (6) ====================
        cmll(19, "T1", "T · Left Bar", "T",
            "R U R' U' R' F R F'",
            "Chameleon shape (2 Left yellow up, Front & Back outward on Right) -> Sexy + Sledge (`OLL 33`)!",
            "Wait: Sexy + Sledge is ONLY 8 moves when edges don't matter in Roux!", "Easy"),
        cmll(20, "T2", "T · Back Slash", "T",
            "L' U' L U L F' L' F",
            "Left-hand mirror of Sexy + Sledge swapping corners orthogonally.",
            "Left-handed mirror symmetry of T1.", "Intermediate"),
        cmll(21, "T3", "T · Rows", "T",
            "F R U R' U' R U' R' U' R U R' F'",
            "Chameleon with Front/Back corner rows matching (`F R U R' U' R U' R' U' R U R' F'`).",
            "Clean `<R, U, F>` COLL/CMLL T3 (exact inverse of U4) preserving Left & Right 1×2×3 blocks!", "Intermediate"),
        cmll(22, "T4", "T · Front Slash", "T",
            "R U' R2 D' r U2 r' D R2 U R'",
            "Chameleon Front-slash corner cycle (`R U' R2 D' r U2 r' D R2 U R'`).",
            "Classic speedcubing wide-r COLL/CMLL T4.", "Intermediate"),
        cmll(23, "T5", "T · Columns", "T",
            "R' U R2 D r' U2 r D' R2 U' R",
            "Chameleon with matching Left-Right side column bars (`R' U R2 D r' U2 r D' R2 U' R`).",
            "Iconic Roux/COLL T5 (`r' U2 r` pivot inside `<R, U, D>`).", "Intermediate"),
        cmll(24, "T6", "T · Right Bar / Diag", "T",
            "R2 D' R U R' D R2 U' R' U' R",
            "Chameleon with Right bar + Left diagonal corners.",
            "Smooth `D` ring-finger commutator.", "Advanced"),

        // ==================== S (SUNE) GROUP (6) ====================
        cmll(25, "S1", "Sune · Left Bar (Pure)", "S",
            "R U R' U R U2 R'",
            "1 Yellow corner up at Front-Left; Yellow facing Front-Right -> Classic Sune!",
            "Most fundamental 2-gen speedcubing trigger (`OLL 27`).", "Beginner", twoLook = true),
        cmll(26, "S2", "Sune · Forward Slash", "S",
            "L' U2 L U2 L F' L' F",
            "Sune twist combined with Front-Left slash permutation.",
            "Short 8-move `<L, U, F>` flow.", "Intermediate"),
        cmll(27, "S3", "Sune · Back Slash", "S",
            "R U R' U R U' R D R' U' R D' R2",
            "Sune twist with Back diagonal corner cycle (`<R, U, D>` commutator).",
            "Pure `<R, U, D>` 2-gen + ring-D CMLL (inverse of As3)!", "Intermediate"),
        cmll(28, "S4", "Sune · Right Bar", "S",
            "R U R' U R' F R F' R U2 R'",
            "Sune twist with Right pair bar matching.",
            "Sledge tucked seamlessly inside Sune.", "Intermediate"),
        cmll(29, "S5", "Sune · Columns", "S",
            "R U' L' U R' U' L",
            "7-move Niklas commutator! Solves Sune Columns in just 7 moves!",
            "Iconic shortest COLL/CMLL (`R U' L' U R' U' L`).", "Easy"),
        cmll(30, "S6", "Sune · X (Diag Swap)", "S",
            "F R' F' R U2 R U2 R'",
            "Sune twist paired with full diagonal corner cycle (`F R' F' R U2 R U2 R'`).",
            "Short 8-move `<R, U, F>` Sune CMLL.", "Intermediate"),

        // ==================== As (ANTI-SUNE) GROUP (6) ====================
        cmll(31, "As1", "Anti-Sune · Right Bar (Pure)", "As",
            "R U2 R' U' R U' R'",
            "1 Yellow corner up; exact inverse Sune corner twist (`OLL 26`).",
            "Fast `<R, U>` inverse Sune.", "Beginner"),
        cmll(32, "As2", "Anti-Sune · Forward Slash", "As",
            "R' U' R U' R' U2 R",
            "Back-right Anti-Sune producing opposite slash corner cycle.",
            "Pure `<R, U>` from Back-Right slot.", "Easy"),
        cmll(33, "As3", "Anti-Sune · Back Slash", "As",
            "R2 D R' U R D' R' U R' U' R U' R'",
            "Anti-Sune with Back-slash corner colors.",
            "Commutator keeps all bottom blocks crisp.", "Advanced"),
        cmll(34, "As4", "Anti-Sune · Left Bar", "As",
            "F' L F L' U2 L' U2 L",
            "Left-hand `<L, U, F>` 8-move Anti-Sune Left-Bar.",
            "Super ergonomic 8-move CMLL trigger!", "Intermediate"),
        cmll(35, "As5", "Anti-Sune · Columns", "As",
            "L' U R U' L U R'",
            "7-move Left-hand Niklas commutator solving Anti-Sune Columns!",
            "Exact mirror of S5 Niklas (`L' U R U' L U R'`).", "Easy"),
        cmll(36, "As6", "Anti-Sune · X (Diag Swap)", "As",
            "R U2 R' U' R U' R' F R U' R' U' R U R' F' R U R' U' R' F R F'",
            "Anti-Sune twist combined with diagonal corner swap.",
            "Diagonal swap Anti-Sune finish preserving Left & Right blocks.", "Advanced"),

        // ==================== L (BOWTIE) GROUP (6) ====================
        cmll(37, "L1", "L · Pure / Checkers", "L",
            "R U2 R' U' R U R' U' R U R' U' R U' R'",
            "Two diagonal corners yellow up; Side stickers clean Triple-Sexy variant.",
            "2-gen `<R, U>` COLL L1.", "Easy"),
        cmll(38, "L2", "L · Forward Slash", "L",
            "R' F R B' R' F' R B",
            "Famous 8-move commutator (`[R' F R, B']`) solving Bowtie Forward-Slash!",
            "Shortest bowtie CMLL — uses simple B'/B commutator.", "Intermediate"),
        cmll(39, "L3", "L · Back Slash", "L",
            "R B' R' F R B R' F'",
            "Exact inverse 8-move commutator (`[R B' R', F]`) solving Bowtie Back-Slash!",
            "Inverse commutator of L2 in 8 moves.", "Intermediate"),
        cmll(40, "L4", "L · Right Bar", "L",
            "F R U' R' U' R U R' F'",
            "9-move Half-Y-Perm trigger solving Bowtie Right-Bar directly!",
            "One of the easiest `<R, U, F>` CMLL cases (`F R U' R' U' R U R' F'`).", "Easy"),
        cmll(41, "L5", "L · Front Bar", "L",
            "R U2 R D R' U2 R D' R2",
            "Famous 9-move COLL/CMLL (`R U2 R D R' U2 R D' R2`) with Front matching corner stickers.",
            "Ultra-fast `<R, U, D>` commutator.", "Easy"),
        cmll(42, "L6", "L · Columns", "L",
            "r U2 R2 F R F' R U2 r'",
            "Bowtie with vertical side column matches (`r U2 R2 F R F' R U2 r'`).",
            "9-move wide `r` + Sledgehammer classic.", "Intermediate"),
    )

    val byId: Map<String, VerifiedCmllCase> = all.associateBy { it.id }

    val groups: List<String> = listOf("O", "H", "Pi", "U", "T", "S", "As", "L")
}
