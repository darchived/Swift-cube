package com.example.methodbook

import com.example.playground.CubeFocusKind
import com.example.timer.cube.CubeState

/**
 * Structured sub-stages inside Stage A so every Method Book lesson follows the full
 * 6-stage educational progression while keeping existing DataStore [LessonStage] keys
 * 100% backward-compatible (never resets saved user progress).
 *
 * Full student path:
 * 1. Understand  (TeachingSubStage.UNDERSTAND)
 * 2. Observe     (TeachingSubStage.OBSERVE)
 * 3. Demonstrate (TeachingSubStage.DEMONSTRATE)
 * 4. Guided      (LessonStage.STAGE_B_GUIDED)
 * 5. Challenge   (LessonStage.STAGE_C_CHALLENGE)
 * 6. Check       (LessonStage.STAGE_D_CHECK)
 */
enum class TeachingSubStage(val number: Int, val label: String) {
    UNDERSTAND(1, "Understand"),
    OBSERVE(2, "Observe"),
    DEMONSTRATE(3, "Demonstrate"),
}

data class ConceptSpotterCheck(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class LessonUnderstandCard(
    val whatItIs: String,
    val whyItMatters: String,
    val goal: String,
    val keyPieces: String,
    val howToSpotThem: String,
    val completedLook: String,
    val spotterCheck: ConceptSpotterCheck,
)

data class LessonObserveReport(
    val startingNotation: String,
    val isStartingStateValid: Boolean,
    val startAlreadySolved: Boolean,
    val pedagogicalNote: String,
    val checksAtStart: List<Pair<String, Boolean>>,
    val statusLineAtStart: String,
    val targetDescription: String,
    val piecesToWatch: String,
)

object LessonTeachingGuide {

    /**
     * Maps a lesson's primary objective to the exact piece-identity focus mask used by
     * the **Other cube pieces: Normal / Black** selector in the real 3D renderer.
     */
    fun focusKindFor(lesson: LessonSpec): CubeFocusKind = focusKindForObjective(lesson.demoGoalObjective, lesson.id)

    fun focusKindForObjective(objective: ChallengeObjective, lessonId: String = ""): CubeFocusKind = when (objective) {
        ChallengeObjective.DAISY_SOLVED -> CubeFocusKind.DAISY_EDGES
        ChallengeObjective.BOTTOM_CROSS_SOLVED -> CubeFocusKind.BOTTOM_CROSS
        ChallengeObjective.FIRST_LAYER_SOLVED -> CubeFocusKind.FIRST_LAYER
        ChallengeObjective.F2L_SOLVED -> CubeFocusKind.F2L_SLOTS
        ChallengeObjective.TOP_CROSS_ORIENTED -> CubeFocusKind.TOP_CROSS_EO
        ChallengeObjective.OLL_FULL_FACE_SOLVED -> CubeFocusKind.OLL_TOP_STICKERS
        ChallengeObjective.YELLOW_CROSS_ALIGNED_SIDES,
        ChallengeObjective.YELLOW_CORNERS_POSITIONED,
        ChallengeObjective.SOLVED_UP_TO_AUF,
        ChallengeObjective.SOLVED_FULL,
        -> if (lessonId.contains("2x2") || lessonId.contains("ortega")) CubeFocusKind.NONE else CubeFocusKind.PLL_LAST_LAYER
        ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED -> CubeFocusKind.ROUX_FIRST_BLOCK
        ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED -> CubeFocusKind.ROUX_BOTH_BLOCKS
        ChallengeObjective.ROUX_CMLL_SOLVED -> CubeFocusKind.ROUX_CMLL
        ChallengeObjective.ZZ_EOLINE_SOLVED -> CubeFocusKind.ZZ_EOLINE
        ChallengeObjective.PETRUS_2X2X2_DBL_SOLVED -> CubeFocusKind.PETRUS_2X2X2
        ChallengeObjective.EO_ALL_GOOD_OR_F2L -> CubeFocusKind.F2L_SLOTS
        ChallengeObjective.ORTEGA_FIRST_FACE_2X2 -> CubeFocusKind.ORTEGA_FIRST_FACE
        ChallengeObjective.TOP_CORNERS_ORIENTED_2X2 -> CubeFocusKind.TOP_ORIENTED_2X2
    }

    /** Generates clear, beginner-friendly Stage 1 breakdown strictly from the verified lesson spec. */
    fun buildUnderstandCard(lesson: LessonSpec): LessonUnderstandCard {
        val whyItMatters = when (lesson.demoGoalObjective) {
            ChallengeObjective.DAISY_SOLVED ->
                "Putting the 4 White edges around the Yellow center first lets you ignore side centers while gathering the edges, removing beginner guesswork."
            ChallengeObjective.BOTTOM_CROSS_SOLVED ->
                "Every future corner, second-layer edge, and last-layer step relies on the 4 bottom edges matching both White on D and their fixed side centers."
            ChallengeObjective.FIRST_LAYER_SOLVED ->
                "Completing the bottom face and matching all 4 side bottom rows locks in Layer 1 so you can build upward cleanly."
            ChallengeObjective.F2L_SOLVED ->
                "Pairing corners with their matching middle-layer edges solves the first two layers together, cutting wasted moves and building lookahead."
            ChallengeObjective.TOP_CROSS_ORIENTED ->
                "Orienting the 4 top edges into a cross sets up the last layer without breaking your solved F2L."
            ChallengeObjective.OLL_FULL_FACE_SOLVED ->
                "Making the entire top face one solid color simplifies the final step to pure permutation (PLL)."
            ChallengeObjective.YELLOW_CROSS_ALIGNED_SIDES ->
                "Aligning the top cross edges with their side centers prepares the cube for placing the final corners."
            ChallengeObjective.YELLOW_CORNERS_POSITIONED ->
                "Putting every corner into its home slot ensures that twisting the corners finishes the cube cleanly."
            ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED ->
                "Building a 1×2×3 block on the left frees the M-slice and right side for high-TPS ergonomic turning."
            ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED ->
                "With both side blocks solved, you never have to touch the bottom layer again—only corners (CMLL) and M/U edges (LSE)."
            ChallengeObjective.ZZ_EOLINE_SOLVED ->
                "Orienting all edges up front means every remaining F2L slot solves rotationless using only R, U, and L turns."
            ChallengeObjective.PETRUS_2X2X2_DBL_SOLVED ->
                "Expanding from a solved corner block avoids breaking already-placed pieces and naturally prepares mid-solve edge orientation."
            ChallengeObjective.ORTEGA_FIRST_FACE_2X2 ->
                "On 2×2 Ortega, solving any uniform face quickly (even without matching sides) unlocks fast 2-step OLL + PBL finishes."
            else ->
                "This step completes a verified structural milestone of the ${lesson.methodId.title} method while preserving earlier solved sections."
        }

        val completedLook = when (lesson.demoGoalObjective) {
            ChallengeObjective.DAISY_SOLVED -> "Yellow center on top (U) surrounded by 4 White edge petals (corners ignored)."
            ChallengeObjective.BOTTOM_CROSS_SOLVED -> "4 White stickers forming a '+' on bottom (D) AND each side sticker matches its F, R, B, or L center."
            ChallengeObjective.FIRST_LAYER_SOLVED -> "Solid bottom face plus matching bottom rows across all 4 side faces."
            ChallengeObjective.F2L_SOLVED -> "Solid bottom face and matching bottom TWO rows on F, R, B, and L."
            ChallengeObjective.TOP_CROSS_ORIENTED -> "F2L remains completely intact and all 4 top edge stickers match the U center."
            ChallengeObjective.OLL_FULL_FACE_SOLVED -> "F2L remains intact and all 9 stickers on the U face share the same color."
            ChallengeObjective.YELLOW_CROSS_ALIGNED_SIDES -> "Top cross edges all match their F, R, B, and L side centers while F2L stays intact."
            ChallengeObjective.YELLOW_CORNERS_POSITIONED -> "Each top corner sits between its 3 matching center colors (even if still twisted)."
            ChallengeObjective.SOLVED_UP_TO_AUF -> "All 6 faces solid after at most one final U, U', or U2 alignment turn."
            ChallengeObjective.SOLVED_FULL -> "All 6 faces display one uniform color each."
            ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED -> "Full 1×2×3 block solved on the Left (DL/BL/FL + L center + 2 bottom corners)."
            ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED -> "Both Left and Right 1×2×3 blocks solved; only U layer and M slice remain."
            ChallengeObjective.ROUX_CMLL_SOLVED -> "Both blocks intact and all 4 U-layer corners correctly positioned and oriented."
            ChallengeObjective.ZZ_EOLINE_SOLVED -> "DF and DB bottom edges solved AND all remaining edges oriented ('good')."
            ChallengeObjective.PETRUS_2X2X2_DBL_SOLVED -> "Solid 2×2×2 corner block locked in the Back-Down-Left corner."
            ChallengeObjective.ORTEGA_FIRST_FACE_2X2 -> "All 4 stickers on the D face share the same color (side bar swaps allowed)."
            ChallengeObjective.TOP_CORNERS_ORIENTED_2X2 -> "Bottom face intact and all 4 stickers on the U face match each other."
            else -> "Target pieces match their home slots without disturbing solved layers."
        }

        val howToSpot = if (focusKindFor(lesson) != CubeFocusKind.NONE && focusKindFor(lesson) != CubeFocusKind.PLL_LAST_LAYER) {
            "Tap 'Black' in the Focus toolbar to hide unrelated stickers and spotlight only the pieces that define this step."
        } else {
            "Orbit the 3D cube to read side bands, headlights, and matching bars around the top layer."
        }

        return LessonUnderstandCard(
            whatItIs = lesson.subtitle,
            whyItMatters = whyItMatters,
            goal = lesson.conceptSummary,
            keyPieces = lesson.highlightedPiecesNote,
            howToSpotThem = howToSpot,
            completedLook = completedLook,
            spotterCheck = buildSpotterCheck(lesson),
        )
    }

    private fun buildSpotterCheck(lesson: LessonSpec): ConceptSpotterCheck = when (lesson.demoGoalObjective) {
        ChallengeObjective.DAISY_SOLVED -> ConceptSpotterCheck(
            prompt = "Which pieces count toward completing the Daisy on top?",
            options = listOf(
                "Only the 4 White edge petals around the Yellow center",
                "All 4 White corners and 4 White edges matched to side centers",
                "Any 4 corners showing White on Top",
            ),
            correctIndex = 0,
            explanation = "During the Daisy, corners do not matter at all — focus purely on the 4 White edge stickers surrounding the Yellow center.",
        )
        ChallengeObjective.BOTTOM_CROSS_SOLVED -> ConceptSpotterCheck(
            prompt = "When is a White Cross edge truly solved on the Bottom (D) layer?",
            options = listOf(
                "White touches D AND its side color matches that face's center (or the other 3 edges' relative order)",
                "White touches D even if Green sits on the Red center",
                "Only when all 4 bottom corners are already inserted",
            ),
            correctIndex = 0,
            explanation = "Center pieces stay fixed on a 3×3 cube, so cross edges must match F/R/B/L centers cleanly.",
        )
        ChallengeObjective.FIRST_LAYER_SOLVED -> ConceptSpotterCheck(
            prompt = "Where should you stage a White corner in the top layer before inserting it?",
            options = listOf(
                "Directly above the bottom corner slot between its two matching side centers",
                "Directly opposite its matching centers across the cube",
                "It can be inserted from any slot regardless of side colors",
            ),
            correctIndex = 0,
            explanation = "Staging the corner above its home slot ensures triggers drop all 3 colors into alignment immediately.",
        )
        ChallengeObjective.F2L_SOLVED -> ConceptSpotterCheck(
            prompt = "In intuitive F2L, if your corner and matching edge sit in U with White facing the side and DIFFERENT colors on top, what happens next?",
            options = listOf(
                "Align over the target slot and insert directly in one 3–4 move trigger (like U R U' R')",
                "Hide the corner in an empty slot and flip the edge with F2",
                "Break the White cross permanently first",
            ),
            correctIndex = 0,
            explanation = "Different top colors with White on the side is already a ready-to-pair case — no splitting step needed!",
        )
        ChallengeObjective.TOP_CROSS_ORIENTED -> ConceptSpotterCheck(
            prompt = "During Step 1 of Top Orientation, which stickers do you inspect?",
            options = listOf(
                "Only the 4 top cross edge stickers (Dot, L at 9 & 12, or horizontal Line)",
                "All 9 top stickers plus side corner headlights",
                "Only the middle-layer F2L edges",
            ),
            correctIndex = 0,
            explanation = "Ignore corner twist during EO — forming the 4-edge cross cuts the remaining corner cases down to just 7.",
        )
        ChallengeObjective.OLL_FULL_FACE_SOLVED -> ConceptSpotterCheck(
            prompt = "What defines a completed OLL / Top Face Orientation step?",
            options = listOf(
                "All 9 top stickers match the U center color while F2L stays completely intact",
                "All 4 sides around the top layer already form solid bars",
                "Only the top edges are Yellow",
            ),
            correctIndex = 0,
            explanation = "OLL orients the top face to a single solid color cleanly before PLL permutes the sides.",
        )
        ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED, ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED -> ConceptSpotterCheck(
            prompt = "Which layers remain completely free after building the Left 1×2×3 First Block in Roux?",
            options = listOf(
                "R, r, U, and M — letting you build the Right 1×2×3 block without touching Left",
                "Only D and B moves",
                "Only U2 and F2 moves",
            ),
            correctIndex = 0,
            explanation = "Because First Block uses only the Left column, R, r, U, and the M-slice never disturb it.",
        )
        ChallengeObjective.ROUX_CMLL_SOLVED -> ConceptSpotterCheck(
            prompt = "Which pieces MUST stay solved after Roux CMLL?",
            options = listOf(
                "Both Left & Right 1×2×3 blocks plus all 4 U-layer corners (M/U edges may scramble)",
                "All 6 faces completely solved",
                "Only the White cross",
            ),
            correctIndex = 0,
            explanation = "CMLL ignores the 6 last edges (M + U edges), giving you shorter, faster corner algorithms!",
        )
        ChallengeObjective.ZZ_EOLINE_SOLVED, ChallengeObjective.EO_ALL_GOOD_OR_F2L -> ConceptSpotterCheck(
            prompt = "Which turns change edge orientation (flip Good <-> Bad edges) on a 3×3 cube?",
            options = listOf(
                "ONLY quarter turns of Front and Back (F, F', B, B')",
                "R and U turns",
                "F2 and B2 half turns",
            ),
            correctIndex = 0,
            explanation = "Once all 12 edges are oriented GOOD via F/B quarter turns, `<R, U, L, D>` moves keep EO 100% preserved.",
        )
        ChallengeObjective.PETRUS_2X2X2_DBL_SOLVED -> ConceptSpotterCheck(
            prompt = "What pieces make up the Petrus 2×2×2 DBL block?",
            options = listOf(
                "DBL corner, D/B/L centers, and the 3 edges between them (DB, DL, BL)",
                "All 4 bottom cross edges and 2 top corners",
                "Only the U face corners",
            ),
            correctIndex = 0,
            explanation = "Building a solid 2×2×2 corner block frees R, U, and F for smooth expansion and mid-solve EO.",
        )
        ChallengeObjective.ORTEGA_FIRST_FACE_2X2 -> ConceptSpotterCheck(
            prompt = "In 2×2 Ortega Step 1, do the side colors of your bottom face need to match each other?",
            options = listOf(
                "No — build any solid 4-sticker bottom face first; PBL fixes both layers' side bars later",
                "Yes — all 4 bottom corners must match sides before OLL",
                "Yes — only diagonal corners may differ",
            ),
            correctIndex = 0,
            explanation = "Skipping bottom side matching saves 2–4 moves on average and sets up fast 1-step PBL finishes.",
        )
        ChallengeObjective.TOP_CORNERS_ORIENTED_2X2 -> ConceptSpotterCheck(
            prompt = "What must stay preserved while orienting the top face on 2×2?",
            options = listOf(
                "Your already-built Bottom (D) face color and its side bar arrangement",
                "Only one corner on Top",
                "Nothing — D can break",
            ),
            correctIndex = 0,
            explanation = "2×2 OLL algorithms preserve the solid D face so you flow immediately into PBL.",
        )
        else -> ConceptSpotterCheck(
            prompt = "What is the key checkpoint before finishing this step?",
            options = listOf(
                "Preserve earlier solved sections while aligning the target pieces by reading side bars & headlights",
                "Scramble the bottom cross to swap two top edges",
                "Only inspect one face of the cube",
            ),
            correctIndex = 0,
            explanation = "Reading 2 adjacent sides (Front + Right) lets you recognize and solve without unnecessary cube rotations.",
        )
    }

    /** Generates real Stage 2 observation data directly from the live cube engine (never faked). */
    fun buildObserveReport(lesson: LessonSpec): LessonObserveReport {
        val startState = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
        val valid = startState.validate().isValid
        val eval = CubeGoalEvaluator.evaluate(startState, lesson.demoGoalObjective)
        val note = when {
            eval.isSatisfied -> "This state starts close to the goal to illustrate the exact alignment/finish pattern."
            lesson.id == "beg_daisy_cross" -> "Yellow is on Top (U) and all 4 White edges sit in the middle layer. Test a face turn below to see how one 90° lift creates a Daisy petal."
            else -> "Live ${lesson.cubeSize}×${lesson.cubeSize} cube loaded in Stage 2. Test exploratory turns below or toggle Goal Preview to compare starting vs finished pieces."
        }
        return LessonObserveReport(
            startingNotation = lesson.demoSetupNotation.ifBlank { "(identity)" },
            isStartingStateValid = valid,
            startAlreadySolved = eval.isSatisfied,
            pedagogicalNote = note,
            checksAtStart = eval.subChecks,
            statusLineAtStart = eval.statusLine,
            targetDescription = buildUnderstandCard(lesson).completedLook,
            piecesToWatch = lesson.highlightedPiecesNote,
        )
    }

    /**
     * Replaces generic placeholder Hint 1 / Hint 2 strings with specific, zero-spoiler
     * conceptual guidance derived from the variant's verified objective, while keeping
     * Hint 3 intact for learners who request the final step-by-step cue.
     */
    fun effectiveProgressiveHints(variant: ChallengeVariant): List<String> {
        val raw = variant.progressiveHints
        val specific1 = when (variant.objective) {
            ChallengeObjective.DAISY_SOLVED -> "Ignore corners — locate the 4 edge pieces that have a White sticker and lift each to U around the Yellow center."
            ChallengeObjective.BOTTOM_CROSS_SOLVED -> "Check all 4 White edges against their side centers (Green, Red, Blue, Orange) before seating them on D."
            ChallengeObjective.FIRST_LAYER_SOLVED -> "Put each target White corner in U directly between its two matching side centers, then repeat R U R' U' (or L' U' L U)."
            ChallengeObjective.F2L_SOLVED -> "Pair the target corner and matching middle edge safely in U using an open slot before inserting them together."
            ChallengeObjective.TOP_CROSS_ORIENTED -> "Ignore corners for now: Dot -> any angle, L-shape -> top-left (9 & 12), Line -> horizontal across U."
            ChallengeObjective.OLL_FULL_FACE_SOLVED -> "Count oriented top corners and align the shape pattern before running your OCLL or 1-look OLL trigger."
            ChallengeObjective.YELLOW_CROSS_ALIGNED_SIDES -> "Match as many top cross edges to side centers as possible; put solved edges at Back & Right before cycling."
            ChallengeObjective.YELLOW_CORNERS_POSITIONED -> "Find a corner already sitting between its 3 matching centers and hold it at UFR while cycling the other 3."
            ChallengeObjective.SOLVED_UP_TO_AUF -> "Scan side faces for headlights or a solid 3-sticker bar before executing your permutation trigger."
            ChallengeObjective.SOLVED_FULL -> "Verify lower layers stay aligned and complete any corner twist cycle cleanly without rotating the whole cube."
            ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED -> "Track the L center, DL edge, and both Left bottom corners — R, U, and M are completely free."
            ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED -> "Use only R, r, U, and M so your solved Left 1×2×3 block stays completely untouched."
            ChallengeObjective.ROUX_CMLL_SOLVED -> "Ignore top/M-slice edges and focus strictly on orienting and permuting the 4 U-layer corners."
            ChallengeObjective.ZZ_EOLINE_SOLVED -> "Remember: only quarter turns of F and B flip edge orientation — gather bad edges onto F or B first."
            ChallengeObjective.PETRUS_2X2X2_DBL_SOLVED -> "Join the Back-Left-Down corner with its 3 matching edges without worrying about the rest of the cube."
            ChallengeObjective.EO_ALL_GOOD_OR_F2L -> "Check which edges remain misoriented and fix them in even pairs using a single F or B quarter-turn trigger."
            ChallengeObjective.ORTEGA_FIRST_FACE_2X2 -> "Make all 4 stickers on the D face match the same color (side bar colors do not need to match yet)."
            ChallengeObjective.TOP_CORNERS_ORIENTED_2X2 -> "Keep the D face intact and use a 2×2 OLL trigger (Sune, Anti-Sune, H, Pi, U, T, or L) to orient U."
        }
        val specific2 = when (variant.objective) {
            ChallengeObjective.DAISY_SOLVED -> "Try 180° face flips (F2/R2/B2/L2) for bottom white edges; keep Yellow facing up."
            ChallengeObjective.BOTTOM_CROSS_SOLVED -> "Rotate U/D to match relative center order before finalizing with one D alignment turn."
            ChallengeObjective.FIRST_LAYER_SOLVED -> "If White faces Front on UFR, use Inverse Sexy (U R U' R') to insert in 4 moves instead of 5 repeats."
            ChallengeObjective.F2L_SOLVED -> "Same color on top? Hide the corner briefly in an open slot to split and pair. Opposite colors? Direct pair & insert."
            ChallengeObjective.TOP_CROSS_ORIENTED -> "Use F R U R' U' F' for a horizontal Line or F U R U' R' F' / f R U R' U' f' for an L-shape."
            ChallengeObjective.OLL_FULL_FACE_SOLVED -> "Watch the FR F2L pair lift, sweep across U, and return intact to keep lower layers safe."
            ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED -> "Pull DR edge via M/M' or pair on U, then drop back with r' to keep centers synced."
            ChallengeObjective.SOLVED_UP_TO_AUF -> "Remember to hold headlights on Left for T/Aa Perm or a solved 3-bar in Back for Ua/Ub Perm."
            else -> "Try switching 'Other cube pieces' to Black in the 3D toolbar to isolate the exact target pieces."
        }
        return raw.mapIndexed { idx, hint ->
            when {
                idx == 0 && hint.startsWith("Inspect target piece positions") -> specific1
                idx == 1 && hint.startsWith("Set up the pieces cleanly") -> specific2
                idx == 2 && hint.startsWith("Reference sequence:") -> {
                    val seq = hint.removePrefix("Reference sequence:").trim()
                    val firstTwo = seq.split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString(" ")
                    if (firstTwo.isNotEmpty()) {
                        "Opening cue: start with $firstTwo, then keep watching the highlighted target pieces."
                    } else {
                        specific2
                    }
                }
                else -> hint
            }
        }
    }
}
