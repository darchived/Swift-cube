package com.example.cubingdata

import com.example.methodbook.ChallengeObjective

data class VerifiedCrossCase(
    val id: String,
    val number: Int,
    val name: String,
    val group: String,
    val alg: String,
    val recognitionCue: String,
    val ergonomicNote: String,
    val difficulty: String,
) {
    val setupNotation: String by lazy {
        VerifiedCubeMath.setupYellowOnTop(alg)
    }

    val objective: ChallengeObjective = ChallengeObjective.BOTTOM_CROSS_SOLVED
}

/**
 * Curated Cross drill cases from 1-move direct inserts to 6-move flipped-edge
 * and offset-D multi-edge setups, all verified for White-on-Bottom cross alignment.
 */
object VerifiedCrossCatalog {
    val all: List<VerifiedCrossCase> = listOf(
        VerifiedCrossCase(
            id = "cross_01_direct_f",
            number = 1,
            name = "Cross #1 · Direct Front Insert",
            group = "1–2 Move Basics",
            alg = "F2",
            recognitionCue = "White-Green edge sits on UF over Green center; one half-turn drops it home.",
            ergonomicNote = "Keep thumb on Front or flick with index double-flick (`F2`).",
            difficulty = "Beginner",
        ),
        VerifiedCrossCase(
            id = "cross_02_side_drop",
            number = 2,
            name = "Cross #2 · Right Layer Drop",
            group = "1–2 Move Basics",
            alg = "R' F",
            recognitionCue = "Front edge misaligned by 1 face while Right edge lines up over Front.",
            ergonomicNote = "Insert relative edges in one smooth wrist turn (`R' F`) rather than resetting D every time.",
            difficulty = "Beginner",
        ),
        VerifiedCrossCase(
            id = "cross_03_flipped_front",
            number = 3,
            name = "Cross #3 · Flipped Front Edge",
            group = "Flipped Edge Fixes",
            alg = "F' R' D'",
            recognitionCue = "White sticker on Front-Up edge faces Front instead of Up — `F2` would put it upside down!",
            ergonomicNote = "Turn `F'` to swing to Right side, `R'` to drop into Bottom ring, `D'` to align center.",
            difficulty = "Beginner",
        ),
        VerifiedCrossCase(
            id = "cross_04_relative_d",
            number = 4,
            name = "Cross #4 · Offset D Alignment",
            group = "Relative Cross",
            alg = "R F' D",
            recognitionCue = "Build Right and Front edges 90° out of phase, then finish with a single `D` sweep.",
            ergonomicNote = "Solving edges relative to each other saves 2–3 rotations compared to solving one edge at a time.",
            difficulty = "Easy",
        ),
        VerifiedCrossCase(
            id = "cross_05_adj_pair",
            number = 5,
            name = "Cross #5 · Two-Edge Flow (F & R)",
            group = "Multi-Edge Flow",
            alg = "U R2 F R'",
            recognitionCue = "Two top-layer edges block-feed directly into DR and DF in 4 moves.",
            ergonomicNote = "Keep `F` with right index push so `R'` follows immediately without regrip.",
            difficulty = "Easy",
        ),
        VerifiedCrossCase(
            id = "cross_06_double_opp",
            number = 6,
            name = "Cross #6 · Opposite Pair Drop",
            group = "Multi-Edge Flow",
            alg = "L' R F2 D2",
            recognitionCue = "Left & Right flipped edges drop together before finishing with `D2` alignment.",
            ergonomicNote = "Simultaneous `L' R` cuts cross execution time nearly in half.",
            difficulty = "Easy",
        ),
        VerifiedCrossCase(
            id = "cross_07_back_to_front",
            number = 7,
            name = "Cross #7 · Back Edge Hook",
            group = "Flipped Edge Fixes",
            alg = "B' R D' R2",
            recognitionCue = "Flipped Back edge sits behind Right; kick it onto R and drop together.",
            ergonomicNote = "Left ring finger handles `B'` cleanly without regripping the right hand.",
            difficulty = "Intermediate",
        ),
        VerifiedCrossCase(
            id = "cross_08_u_sweep",
            number = 8,
            name = "Cross #8 · U-Layer 3-Edge Setup",
            group = "Intermediate Cross",
            alg = "U' F R' U2 L2 D",
            recognitionCue = "Three edges on U staggered by one D turn — line up Left last before final `D`.",
            ergonomicNote = "Trace all 4 cross pieces during inspection before your first move.",
            difficulty = "Intermediate",
        ),
        VerifiedCrossCase(
            id = "cross_09_pinwheel",
            number = 9,
            name = "Cross #9 · Four-Edge Pinwheel",
            group = "Intermediate Cross",
            alg = "R' F L' D2 B",
            recognitionCue = "Middle-ring edges cycle around D with a mid-solve `D2` offset.",
            ergonomicNote = "Spot how `F` positions the L edge before `D2` brings centers back in phase.",
            difficulty = "Intermediate",
        ),
        VerifiedCrossCase(
            id = "cross_10_efficiency",
            number = 10,
            name = "Cross #10 · 6-Move Full Cross Flow",
            group = "Intermediate Cross",
            alg = "D' R F' L D R2",
            recognitionCue = "Full 4-edge inspection challenge with alternating R/F/L triggers.",
            ergonomicNote = "Practice tracking the first F2L pair right after `D` aligns the cross.",
            difficulty = "Advanced",
        ),
    )

    val byId: Map<String, VerifiedCrossCase> = all.associateBy { it.id }
}
