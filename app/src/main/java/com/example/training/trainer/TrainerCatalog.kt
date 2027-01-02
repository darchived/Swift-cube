package com.example.training.trainer

import com.example.cubingdata.VerifiedCubingRegistry
import com.example.cubingdata.VerifiedCubeMath
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.ObjectiveEvaluationResult
import com.example.playground.CubeFocusKind
import com.example.playground.UnrelatedPiecesMode
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult

object TrainerCatalog {

    /**
     * Builds the Trainer's canonical Yellow-on-Top cube state
     * (U=Yellow, D=White, F=Green, B=Blue, R=Red, L=Orange)
     * by stripping an optional leading `z2` token from shared catalog setups.
     */
    fun initialCubeState(setupNotation: String): CubeState {
        val trimmed = setupNotation.trim()
        val withoutZ2 = when {
            trimmed == "z2" -> ""
            trimmed.startsWith("z2 ") -> trimmed.removePrefix("z2 ").trim()
            else -> trimmed
        }
        val base = VerifiedCubeMath.yellowTopSolvedBase()
        return if (withoutZ2.isEmpty()) base else base.applyScramble(withoutZ2)
    }

    fun lessonPostState(lesson: TrainerLessonSpec): CubeState =
        initialCubeState(lesson.setupNotation).applyScramble(lesson.solutionNotation)

    private fun extractMovePad(alg: String): List<String> {
        val parsed = CubeState.parseMoveSequence(alg, 3)
        val tokens = if (parsed is MoveParseResult.Valid) {
            parsed.moves.map { it.canonicalToken }.distinct()
        } else {
            emptyList()
        }
        val base = listOf("U", "U'", "U2", "R", "R'", "F", "F'")
        return (tokens + base).distinct().take(12)
    }

    private fun crossLessons(): List<TrainerLessonSpec> = VerifiedCubingRegistry.crossCases.map { c ->
        TrainerLessonSpec(
            id = "alg_cross_${c.id}",
            area = TrainerArea.ALGORITHMS,
            collectionId = TrainerAlgCollectionId.CROSS,
            title = c.name,
            codeBadge = "#${c.number}",
            groupLabel = c.group,
            difficulty = c.difficulty,
            setupNotation = c.setupNotation,
            solutionNotation = c.alg,
            goalSummary = "Place all 4 White cross edges cleanly onto the Bottom (D) face matching Front, Right, Back, and Left centers.",
            whyItMatters = "Solving White-on-Bottom directly removes the slow `x2` cube flip after Daisy and sets up seamless F2L lookahead.",
            recognitionCue = c.recognitionCue,
            ergonomicNote = c.ergonomicNote,
            objective = ChallengeObjective.BOTTOM_CROSS_SOLVED,
            movePadTokens = extractMovePad(c.alg),
            highlightedFace = CubeFace.D,
            focusKind = CubeFocusKind.BOTTOM_CROSS,
            unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
            quiz = TrainerQuizQuestion(
                prompt = "For ${c.name}, which center alignment rule completes the Bottom Cross?",
                options = listOf(
                    "Each White edge's side color must align with its matching F/R/B/L center.",
                    "Yellow sticker must sit on the bottom layer.",
                    "Only two opposite White edges need to touch the center.",
                    "Any F2L corners must be solved before starting the cross.",
                ),
                correctIndex = 0,
                explanation = "A true speedcubing cross pairs every White edge with both the White center and its adjacent side center (solved relative first, then aligned with D).",
            ),
        )
    }

    private fun f2lLessons(): List<TrainerLessonSpec> = VerifiedCubingRegistry.fullF2lCases.mapIndexed { idx, f ->
        val num = idx + 1
        TrainerLessonSpec(
            id = "alg_f2l_${f.id}",
            area = TrainerArea.ALGORITHMS,
            collectionId = TrainerAlgCollectionId.F2L,
            title = f.name,
            codeBadge = "#$num",
            groupLabel = f.category,
            difficulty = f.difficulty,
            setupNotation = f.setupNotation,
            solutionNotation = f.alg,
            goalSummary = "Pair the Front-Right corner and matching edge, then insert both together into the bottom two layers.",
            whyItMatters = "Solving corner + edge together (F2L) eliminates two separate beginner steps and drops 3×3 solve counts by ~20 moves.",
            recognitionCue = f.recognitionCue,
            ergonomicNote = f.explanation,
            objective = ChallengeObjective.F2L_SOLVED,
            movePadTokens = extractMovePad(f.alg),
            focusKind = CubeFocusKind.F2L_SLOTS,
            unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
            quiz = TrainerQuizQuestion(
                prompt = "What is the key visual signal for ${f.name}?",
                options = listOf(
                    f.recognitionCue,
                    "All 9 Yellow stickers already oriented on top.",
                    "Left and Right 1×2×3 Roux blocks solved with M-slice open.",
                    "Headlights on Left with solved Back bar.",
                ),
                correctIndex = 0,
                explanation = f.explanation,
            ),
        )
    }

    private fun ollLessons(onlyTwoLook: Boolean): List<TrainerLessonSpec> {
        val source = if (onlyTwoLook) VerifiedCubingRegistry.twoLookOllCases else VerifiedCubingRegistry.ollCases
        val col = if (onlyTwoLook) TrainerAlgCollectionId.TWO_LOOK_OLL else TrainerAlgCollectionId.OLL
        val distractorsPool = listOf(
            "All corners already oriented; focus only on swapping top edges.",
            "Dot / no top edges oriented; flip Front & Right together.",
            "Solid 3-bar on Left side face with opposite F/R blocks.",
        )
        val orderedSource = if (onlyTwoLook) {
            source.sortedBy { o ->
                when (o.number) {
                    2 -> 0  // Dot
                    44 -> 1 // L Shape
                    45 -> 2 // Line
                    else -> 10 + o.number
                }
            }
        } else {
            source
        }
        return orderedSource.map { o ->
            val displayGroup = if (onlyTwoLook) {
                when (o.number) {
                    2, 44, 45 -> "Step 1 — Make the Cross"
                    else -> "Step 2 — Cross Cases"
                }
            } else {
                o.shapeGroup
            }
            TrainerLessonSpec(
                id = if (onlyTwoLook) "alg_2oll_${o.id}" else "alg_oll_${o.id}",
                area = TrainerArea.ALGORITHMS,
                collectionId = col,
                title = "OLL ${o.number} · ${o.name}",
                codeBadge = "OLL ${o.number}",
                groupLabel = displayGroup,
                difficulty = o.difficulty,
                setupNotation = o.setupNotation,
                solutionNotation = o.alg,
                goalSummary = "Turn all 9 Top (U) face stickers Yellow in a single algorithm while keeping F2L completely solved. OLL leaves the side pieces for PLL next.",
                whyItMatters = if (onlyTwoLook) {
                    "With just 10 cases (3 Cross EO + 7 Corner OCLL), 2-Look OLL solves every possible Yellow-top pattern before PLL."
                } else {
                    "Full 57 OLL saves an entire algorithm look every solve (${o.probabilityLabel} natural WCA odds)."
                },
                recognitionCue = o.recognitionCue,
                ergonomicNote = o.ergonomicNote,
                objective = ChallengeObjective.OLL_FULL_FACE_SOLVED,
                movePadTokens = extractMovePad(o.alg),
                lastLayerDiagramMode = LastLayerDiagramMode.OLL_MASK,
                focusKind = CubeFocusKind.OLL_TOP_STICKERS,
                isTwoLook = o.isTwoLook,
                quiz = TrainerQuizQuestion(
                    prompt = "How do you recognize OLL ${o.number} (${o.name}) on the Top layer?",
                    options = listOf(
                        o.recognitionCue,
                        distractorsPool[o.number % distractorsPool.size],
                        "Bottom White cross is broken and needs D2 alignment.",
                        "All 4 last-layer corners already match their side centers.",
                    ),
                    correctIndex = 0,
                    explanation = "${o.name} sits in the ${displayGroup} group (${o.probabilityLabel}). ${o.ergonomicNote}",
                ),
            )
        }
    }

    private fun htmlPllGroupFor(code: String): String = when (code) {
        "H", "Z", "Ua", "Ub" -> "Edge cases"
        "Ga", "Gb", "Gc", "Gd" -> "G Perms"
        "Na", "Nb", "V", "Y" -> "Diagonal"
        else -> "Adjacent" // Aa, Ab, E, F, Ja, Jb, Ra, Rb, T
    }

    private fun htmlPllGroupOrder(group: String): Int = when (group) {
        "Edge cases" -> 0
        "Adjacent" -> 1
        "G Perms" -> 2
        "Diagonal" -> 3
        else -> 4
    }

    private fun pllLessons(onlyTwoLook: Boolean): List<TrainerLessonSpec> {
        val source = if (onlyTwoLook) VerifiedCubingRegistry.twoLookPllCases else VerifiedCubingRegistry.pllCases
        val col = if (onlyTwoLook) TrainerAlgCollectionId.TWO_LOOK_PLL else TrainerAlgCollectionId.PLL
        val orderedSource = if (onlyTwoLook) {
            source
        } else {
            source.sortedWith(compareBy({ htmlPllGroupOrder(htmlPllGroupFor(it.code)) }, { it.code }))
        }
        return orderedSource.map { p ->
            val groupLabel = if (onlyTwoLook) p.group else htmlPllGroupFor(p.code)
            TrainerLessonSpec(
                id = if (onlyTwoLook) "alg_2pll_${p.id}" else "alg_pll_${p.id}",
                area = TrainerArea.ALGORITHMS,
                collectionId = col,
                title = "${p.code} Perm · ${p.name}",
                codeBadge = p.code,
                groupLabel = groupLabel,
                difficulty = p.difficulty,
                setupNotation = p.setupNotation,
                solutionNotation = p.alg,
                goalSummary = "Permute the final layer pieces around the Yellow top face until all 4 sides align (up to AUF).",
                whyItMatters = if (onlyTwoLook) {
                    "6 core PLLs (T, Y corners + Ua, Ub, H, Z edges) let you finish any last layer in 2 fast looks."
                } else {
                    "Full 21 PLL completes the entire cube in one final look (${p.probabilityLabel} WCA odds)."
                },
                recognitionCue = p.recognitionCue,
                ergonomicNote = p.ergonomicNote,
                objective = ChallengeObjective.SOLVED_UP_TO_AUF,
                movePadTokens = extractMovePad(p.alg),
                lastLayerDiagramMode = LastLayerDiagramMode.PLL_ARROWS,
                isTwoLook = p.isTwoLook,
                quiz = TrainerQuizQuestion(
                    prompt = "Which side-sticker pattern identifies ${p.code} Perm (${p.name})?",
                    options = listOf(
                        p.recognitionCue,
                        "2 Yellow stickers on U with 0 oriented edges (Dot OLL).",
                        "Flipped middle-layer F2L edge inside Front-Right slot.",
                        "Unsolved First Block missing Left-Bottom edge.",
                    ),
                    correctIndex = 0,
                    explanation = "${p.name} ($groupLabel): ${p.ergonomicNote}",
                ),
            )
        }
    }

    private fun cmllLessons(): List<TrainerLessonSpec> = VerifiedCubingRegistry.cmllCases.map { c ->
        TrainerLessonSpec(
            id = "alg_cmll_${c.id}",
            area = TrainerArea.ALGORITHMS,
            collectionId = TrainerAlgCollectionId.CMLL,
            title = c.name,
            codeBadge = c.code,
            groupLabel = "${c.group} Group",
            difficulty = c.difficulty,
            setupNotation = c.setupNotation,
            solutionNotation = c.alg,
            goalSummary = "Orient and permute all 4 Top (U) corners simultaneously while keeping both Left & Right 1×2×3 Roux blocks intact.",
            whyItMatters = "CMLL ignores the M-slice edges completely, allowing shorter, faster algorithms than CFOP COLL before LSE.",
            recognitionCue = c.recognitionCue,
            ergonomicNote = c.ergonomicNote,
            objective = ChallengeObjective.ROUX_CMLL_SOLVED,
            movePadTokens = extractMovePad(c.alg),
            lastLayerDiagramMode = LastLayerDiagramMode.CMLL_ARROWS,
            isTwoLook = c.isTwoLookCore,
            quiz = TrainerQuizQuestion(
                prompt = "Why can ${c.code} (${c.name}) use shorter moves than CFOP PLL/COLL?",
                options = listOf(
                    "CMLL only preserves Left & Right 1×2×3 blocks and ignores M/U edge permutation until LSE.",
                    "CMLL ignores both D-layer corners and bottom edges.",
                    "Roux solves all 6 faces before running CMLL.",
                    "CMLL is strictly restricted to F2 and D2 turns.",
                ),
                correctIndex = 0,
                explanation = "${c.recognitionCue} ${c.ergonomicNote}",
            ),
        )
    }

    private val crossMap by lazy { crossLessons() }
    private val f2lMap by lazy { f2lLessons() }
    private val twoLookOllMap by lazy { ollLessons(onlyTwoLook = true) }
    private val ollMap by lazy { ollLessons(onlyTwoLook = false) }
    private val twoLookPllMap by lazy { pllLessons(onlyTwoLook = true) }
    private val pllMap by lazy { pllLessons(onlyTwoLook = false) }
    private val cmllMap by lazy { cmllLessons() }

    fun lessonsForCollection(collection: TrainerAlgCollectionId): List<TrainerLessonSpec> = when (collection) {
        TrainerAlgCollectionId.CROSS -> crossMap
        TrainerAlgCollectionId.F2L -> f2lMap
        TrainerAlgCollectionId.TWO_LOOK_OLL -> twoLookOllMap
        TrainerAlgCollectionId.OLL -> ollMap
        TrainerAlgCollectionId.TWO_LOOK_PLL -> twoLookPllMap
        TrainerAlgCollectionId.PLL -> pllMap
        TrainerAlgCollectionId.CMLL -> cmllMap
    }

    fun groupsForCollection(collection: TrainerAlgCollectionId): List<String> =
        lessonsForCollection(collection).map { it.groupLabel }.distinct()

    // ==================== 5 ORDERED METHODS CURRICULUM ====================

    val methodLessonsByTrack: Map<TrainerMethodTrackId, List<TrainerLessonSpec>> by lazy {
        mapOf(
            TrainerMethodTrackId.BEGINNER_BM to listOf(
                TrainerLessonSpec(
                    id = "m_bm_1_cross",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.BEGINNER_BM,
                    title = "Step 1 · White Cross on Bottom",
                    codeBadge = "BM 1",
                    groupLabel = "Layer 1",
                    difficulty = "Beginner",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("F2 R' D'"),
                    solutionNotation = "F2 R' D'",
                    goalSummary = "Place the 4 White cross edges on Bottom (D) so each edge's side color also matches its center.",
                    whyItMatters = "Every beginner solve starts with an aligned White cross — it anchors the entire rest of the cube.",
                    recognitionCue = "Find a White edge in Top or middle ring, rotate Top over its matching center, and drop it straight down.",
                    ergonomicNote = "Turn `D'` at the end to lock all four side colors cleanly under their centers.",
                    objective = ChallengeObjective.BOTTOM_CROSS_SOLVED,
                    movePadTokens = listOf("F2", "F", "F'", "R", "R'", "D", "D'", "U", "U'"),
                    highlightedFace = CubeFace.D,
                    focusKind = CubeFocusKind.BOTTOM_CROSS,
                    unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
                    quiz = TrainerQuizQuestion(
                        prompt = "When is the White Cross truly complete in Beginner Method?",
                        options = listOf(
                            "When 4 White edges form a plus on D AND each touches its matching side center color.",
                            "When any 4 White stickers sit on the D face regardless of side colors.",
                            "Only after Yellow corners are solved first.",
                            "When White edges sit around the Yellow center (Daisy) without dropping.",
                        ),
                        correctIndex = 0,
                        explanation = "Side center alignment prevents swapping the first layer later.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_bm_2_corners",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.BEGINNER_BM,
                    title = "Step 2 · First Layer White Corners (Sexy Move)",
                    codeBadge = "BM 2",
                    groupLabel = "Layer 1",
                    difficulty = "Beginner",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U'"),
                    solutionNotation = "R U R' U'",
                    goalSummary = "Drop White corners into the bottom corners using the 4-move Sexy Move (`R U R' U'`).",
                    whyItMatters = "`R U R' U'` is the single most reusable 4-move trigger in cubing — repeating it twists any corner straight home.",
                    recognitionCue = "Hold the White corner at Top-Front-Right (`UFR`) above its matching bottom slot (`DFR`).",
                    ergonomicNote = "Right up (`R`), top left (`U`), right down (`R'`), top right (`U'`). Repeat 1–5 times until White drops down.",
                    objective = ChallengeObjective.SOLVED_FULL,
                    movePadTokens = listOf("R", "U", "R'", "U'", "F", "F'"),
                    quiz = TrainerQuizQuestion(
                        prompt = "Which 4 moves form the Beginner Corner Insert (Sexy Move)?",
                        options = listOf("R U R' U'", "R' F R2 U", "M' U M U2", "L D2 R' U"),
                        correctIndex = 0,
                        explanation = "`R U R' U'` moves corner pieces in and out cleanly without breaking the rest of the White Cross.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_bm_3_second_layer",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.BEGINNER_BM,
                    title = "Step 3 · Middle Layer Edges",
                    codeBadge = "BM 3",
                    groupLabel = "Layer 2",
                    difficulty = "Beginner",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("U R U' R' U' F' U F"),
                    solutionNotation = "U R U' R' U' F' U F",
                    goalSummary = "Move non-Yellow top edges down into Front-Right (`FR`) or Front-Left (`FL`) without breaking Layer 1.",
                    whyItMatters = "Completing the First Two Layers sets up the Yellow Last Layer cleanly.",
                    recognitionCue = "Match the edge's Front color to its center, peek at its Top color: turn AWAY from target side, Sexy Move, catch with F.",
                    ergonomicNote = "Going Right? Push away (`U`), do Right Sexy (`R U' R'`), turn away (`U'`), catch (`F' U F`).",
                    objective = ChallengeObjective.F2L_SOLVED,
                    movePadTokens = extractMovePad("U R U' R' U' F' U F"),
                    focusKind = CubeFocusKind.F2L_SLOTS,
                    unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
                    quiz = TrainerQuizQuestion(
                        prompt = "Before executing the Beginner 2nd-Layer Right insert, where should the `U` move turn the edge first?",
                        options = listOf(
                            "Away from the Right target slot (`U`) before opening the corner.",
                            "Straight into the Bottom D layer.",
                            "Toward the Right face using `U2` and `B2`.",
                            "Flip the cube upside down first.",
                        ),
                        correctIndex = 0,
                        explanation = "Turning away (`U`) clears space so opening the FR corner catches the edge seamlessly.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_bm_4_yellow_cross",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.BEGINNER_BM,
                    title = "Step 4 · Top Yellow Cross (`F R U R' U' F'`)",
                    codeBadge = "BM 4",
                    groupLabel = "Last Layer",
                    difficulty = "Beginner",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("F R U R' U' F'"),
                    solutionNotation = "F R U R' U' F'",
                    goalSummary = "Turn the horizontal Yellow line (or Dot / L-shape) into a complete top Yellow Cross.",
                    whyItMatters = "One 6-move algorithm solves every Yellow Cross state (Dot -> L -> Line -> Cross) without disturbing F2L.",
                    recognitionCue = "Hold a horizontal Yellow line left-to-right (9-to-3), or hold an L-shape at 9-and-12.",
                    ergonomicNote = "`F` clockwise -> Sexy Move (`R U R' U'`) -> `F'` counter-clockwise.",
                    objective = ChallengeObjective.TOP_CROSS_ORIENTED,
                    movePadTokens = extractMovePad("F R U R' U' F'"),
                    lastLayerDiagramMode = LastLayerDiagramMode.OLL_MASK,
                    quiz = TrainerQuizQuestion(
                        prompt = "If you see a horizontal Yellow line on top, how should you orient it before `F R U R' U' F'`?",
                        options = listOf(
                            "Horizontal (9 o'clock to 3 o'clock).",
                            "Vertical (12 o'clock to 6 o'clock).",
                            "Diagonal across Front-Left and Back-Right corners.",
                            "Facing toward the Bottom D face.",
                        ),
                        correctIndex = 0,
                        explanation = "Holding the bar horizontally makes `F (R U R' U') F'` orient the remaining two F/B edges cleanly.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_bm_5_align_cross",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.BEGINNER_BM,
                    title = "Step 5 · Match Yellow Cross Side Edges",
                    codeBadge = "BM 5",
                    groupLabel = "Last Layer",
                    difficulty = "Beginner",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U R U2 R' U"),
                    solutionNotation = "R U R' U R U2 R' U",
                    goalSummary = "Cycle top-cross side colors until all 4 cross edges match Front, Right, Back, and Left centers.",
                    whyItMatters = "Aligns the cross edges permanently before positioning the corners.",
                    recognitionCue = "Turn U until 2 cross edges match centers; hold matching ones at Back & Right, then run Sune + `U`.",
                    ergonomicNote = "Notice `R U R' U R U2 R'` (Sune) keeps the Back edge locked while cycling the other 3.",
                    objective = ChallengeObjective.YELLOW_CROSS_ALIGNED_SIDES,
                    movePadTokens = extractMovePad("R U R' U R U2 R' U"),
                    quiz = TrainerQuizQuestion(
                        prompt = "When 2 adjacent Yellow cross edges match their side centers, where do you hold them before running Sune?",
                        options = listOf(
                            "One at Back (`UB`) and one at Right (`UR`).",
                            "Both on the Bottom layer.",
                            "Front and Left with D2 offset.",
                            "You must restart the White Cross.",
                        ),
                        correctIndex = 0,
                        explanation = "Sune + `U` keeps the Back edge fixed and aligns Front, Left, and Right edges in one shot.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_bm_6_corners_finish",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.BEGINNER_BM,
                    title = "Step 6 · Position Corners (Niklas) & Finish",
                    codeBadge = "BM 6",
                    groupLabel = "Last Layer",
                    difficulty = "Beginner",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("U R U' L' U R' U' L"),
                    solutionNotation = "U R U' L' U R' U' L",
                    goalSummary = "Cycle 3 corners into their true corner slots with Niklas (`U R U' L' U R' U' L`) so the cube is ready to twist/solve.",
                    whyItMatters = "Puts every piece in its home corner slot without disturbing the aligned Yellow cross.",
                    recognitionCue = "Place 1 correctly slotted corner at Front-Right (`UFR`); run Niklas 1–2 times until all 4 corners sit in their home slots.",
                    ergonomicNote = "Right-left alternating wrist rhythm (`U R U' L' U R' U' L`).",
                    objective = ChallengeObjective.YELLOW_CORNERS_POSITIONED,
                    movePadTokens = extractMovePad("U R U' L' U R' U' L"),
                    lastLayerDiagramMode = LastLayerDiagramMode.PLL_ARROWS,
                    quiz = TrainerQuizQuestion(
                        prompt = "How can you tell a top corner is in the RIGHT position (even if twisted) before Niklas?",
                        options = listOf(
                            "Its 3 sticker colors match the 3 surrounding center colors (U + Front + Right).",
                            "Its Yellow sticker must point straight up.",
                            "It only needs to match the Yellow center.",
                            "It shares no colors with any center around it.",
                        ),
                        correctIndex = 0,
                        explanation = "Position only checks whether the corner piece's 3 colors belong at that intersection; twisting orientation comes last.",
                    ),
                ),
            ),

            TrainerMethodTrackId.ADV_BEGINNER to listOf(
                TrainerLessonSpec(
                    id = "m_ab_1_direct_cross",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_BEGINNER,
                    title = "1 · Skip Daisy: Direct Relative Cross",
                    codeBadge = "AB 1",
                    groupLabel = "Cross Upgrade",
                    difficulty = "Easy",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R F' D"),
                    solutionNotation = "R F' D",
                    goalSummary = "Insert White edges 90° out of phase relative to each other, then align all 4 with a single `D` sweep.",
                    whyItMatters = "Cuts 4–6 wasted moves per solve compared to solving one absolute center at a time.",
                    recognitionCue = "Green edge goes left of Orange center, then 1 `D` click snaps all 4 home together.",
                    ergonomicNote = "Inspect White edge relationships (`Green opposite Blue`, `Red clockwise from Green`) rather than hunting fixed centers.",
                    objective = ChallengeObjective.BOTTOM_CROSS_SOLVED,
                    movePadTokens = extractMovePad("R F' D"),
                    highlightedFace = CubeFace.D,
                    focusKind = CubeFocusKind.BOTTOM_CROSS,
                    unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
                    quiz = TrainerQuizQuestion(
                        prompt = "Why do speedcubers solve cross edges 'relative' to each other first?",
                        options = listOf(
                            "It cuts extra moves and lets one `D` turn align all 4 edges simultaneously.",
                            "It forces extra cube rotations `y2` after every edge.",
                            "Because centers move independently of corners.",
                            "So Yellow stays on Bottom throughout F2L.",
                        ),
                        correctIndex = 0,
                        explanation = "Maintaining clockwise color order around D lets a single D turn align the entire cross.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_ab_2_triggers",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_BEGINNER,
                    title = "2 · Fast Triggers: Sexy & Sledgehammer",
                    codeBadge = "AB 2",
                    groupLabel = "Muscle Memory",
                    difficulty = "Easy",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U'"),
                    solutionNotation = "R U R' U'",
                    goalSummary = "Execute `R U R' U'` (Sexy Move) and `R' F R F'` (Sledgehammer) as single smooth wrist bursts.",
                    whyItMatters = "Almost every OLL, PLL, and F2L shortcut is just 2–3 triggers chained together.",
                    recognitionCue = "Spot where corners cycle without turning your whole hands off the cube.",
                    ergonomicNote = "Keep your thumb anchored on Front center and flick `U` / `U'` strictly with index fingers.",
                    objective = ChallengeObjective.SOLVED_FULL,
                    movePadTokens = listOf("R", "U", "R'", "U'", "F", "F'"),
                    quiz = TrainerQuizQuestion(
                        prompt = "Which sequence is the Sledgehammer trigger used for flipping F2L/OLL edges?",
                        options = listOf("R' F R F'", "U2 D2 M2", "L R F B", "y x z2"),
                        correctIndex = 0,
                        explanation = "Sledgehammer (`R' F R F'`) toggles edge orientation cleanly while inserting or extracting pairs.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_ab_3_2oll",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_BEGINNER,
                    title = "3 · 2-Look OLL Bridge (EO + OCLL)",
                    codeBadge = "AB 3",
                    groupLabel = "Last Layer",
                    difficulty = "Easy",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R U2 R2 U' R2 U' R2 U2 R"),
                    solutionNotation = "R U2 R2 U' R2 U' R2 U2 R",
                    goalSummary = "First make the Yellow Cross (3 EO cases), then orient all corners in 1 look using 7 OCLL shapes (e.g., Bruno / Pi).",
                    whyItMatters = "Solves ALL 57 OLL patterns in 2 looks using only 10 algorithms instead of repeating Sune 3 times.",
                    recognitionCue = "Cross is already solved; spot Headlights on Left + outward stickers on Right -> Pi (`OLL 22`).",
                    ergonomicNote = "Learn the 7 cross-solved OCLL cases (`Sune, Anti-Sune, H, Pi, U, T, L`) right after Beginner Method.",
                    objective = ChallengeObjective.OLL_FULL_FACE_SOLVED,
                    movePadTokens = extractMovePad("R U2 R2 U' R2 U' R2 U2 R"),
                    lastLayerDiagramMode = LastLayerDiagramMode.OLL_MASK,
                    quiz = TrainerQuizQuestion(
                        prompt = "How many algorithms make up full 2-Look OLL?",
                        options = listOf("10 (3 Edge Orient + 7 Corner Orient)", "78", "57", "42"),
                        correctIndex = 0,
                        explanation = "3 EO algorithms form the Yellow Cross + 7 OCLL algorithms orient all corners in Look 2.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_ab_4_2pll",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_BEGINNER,
                    title = "4 · 2-Look PLL Finish (Headlights + EPLL)",
                    codeBadge = "AB 4",
                    groupLabel = "Last Layer",
                    difficulty = "Easy",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U' R' F R2 U' R' U' R U R' F'"),
                    solutionNotation = "R U R' U' R' F R2 U' R' U' R U R' F'",
                    goalSummary = "First solve all 4 corners (T-Perm if headlights exist, Y-Perm if diagonal), then finish 4 edges (Ua, Ub, H, or Z).",
                    whyItMatters = "Only 6 algorithms solve every possible PLL permutation quickly and reliably.",
                    recognitionCue = "Look for matching top-corner headlights (`C, _, C`): put headlights on Left for T-Perm.",
                    ergonomicNote = "Learning `T` and `Y` unlocks instant corner permutation before EPLL.",
                    objective = ChallengeObjective.SOLVED_UP_TO_AUF,
                    movePadTokens = extractMovePad("R U R' U' R' F R2 U' R' U' R U R' F'"),
                    lastLayerDiagramMode = LastLayerDiagramMode.PLL_ARROWS,
                    quiz = TrainerQuizQuestion(
                        prompt = "In 2-Look PLL Step 1, if ALL four corners already have headlights on every face, what do you do?",
                        options = listOf(
                            "Skip Step 1 and go straight to EPLL (Ua, Ub, H, or Z).",
                            "Run Y-Perm twice.",
                            "Run Sune to twist corners.",
                            "Scramble the cross with M2.",
                        ),
                        correctIndex = 0,
                        explanation = "4 matching corner pairs means corners are already permuted — only edges remain!",
                    ),
                ),
            ),

            TrainerMethodTrackId.CFOP to listOf(
                TrainerLessonSpec(
                    id = "m_cfop_1_cross",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.CFOP,
                    title = "C · Inspection-Planned Bottom Cross",
                    codeBadge = "CFOP 1",
                    groupLabel = "C · Cross",
                    difficulty = "Easy",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("U R2 F R'"),
                    solutionNotation = "U R2 F R'",
                    goalSummary = "Plan the entire 4-edge White Cross during WCA 15s inspection (<= 8 moves, White always on D).",
                    whyItMatters = "Sub-2 second Cross opens an uninterrupted transition straight into your first F2L pair.",
                    recognitionCue = "Track edges that block-feed cleanly (`U R2 F R'`) without resetting `D` between each edge.",
                    ergonomicNote = "Use thumb-on-Front home grip and flick `R2`/`U` seamlessly.",
                    objective = ChallengeObjective.BOTTOM_CROSS_SOLVED,
                    movePadTokens = extractMovePad("U R2 F R'"),
                    highlightedFace = CubeFace.D,
                    focusKind = CubeFocusKind.BOTTOM_CROSS,
                    unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
                    quiz = TrainerQuizQuestion(
                        prompt = "What is the standard CFOP move ceiling for any random 3×3 Cross?",
                        options = listOf("8 moves or fewer", "22 moves", "18–20 moves", "40 moves"),
                        correctIndex = 0,
                        explanation = "Mathematically, every 3×3 cross can be solved in <= 8 HTM (99.9% <= 7 moves).",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_cfop_2_f2l",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.CFOP,
                    title = "F · Intuitive F2L Pairing (Separate -> Pair -> Drop)",
                    codeBadge = "CFOP 2",
                    groupLabel = "F · F2L",
                    difficulty = "Intermediate",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("U' R U R' U2 R U' R'"),
                    solutionNotation = "U' R U R' U2 R U' R'",
                    goalSummary = "Understand the 3 intuitive laws of F2L: Hide corner cleanly -> swing edge opposite -> insert matched bar.",
                    whyItMatters = "Reduces middle + first layer from ~45 fragmented moves down to ~25 fluid `<R, U>` moves.",
                    recognitionCue = "Corner White sticker faces Front + corner & edge top stickers show SAME color -> hide corner (`U' R U R'`) + pair (`U2 R U' R'`).",
                    ergonomicNote = "Never look at a pair you are currently inserting; your hands already know `<R, U>`.",
                    objective = ChallengeObjective.F2L_SOLVED,
                    movePadTokens = extractMovePad("U' R U R' U2 R U' R'"),
                    focusKind = CubeFocusKind.F2L_SLOTS,
                    unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
                    quiz = TrainerQuizQuestion(
                        prompt = "When F2L corner & edge sit on U with the SAME top color (and White faces Front), what is your first action?",
                        options = listOf(
                            "Hide the corner cleanly into the slot while moving the edge to the opposite top position.",
                            "Insert the White corner alone first, then fix the edge later.",
                            "Run F R U R' U' F'.",
                            "Flip the cube upside down (`x2`).",
                        ),
                        correctIndex = 0,
                        explanation = "Hiding the corner frees the U layer so the edge swings cleanly next to it to form a paired block.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_cfop_3_oll",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.CFOP,
                    title = "O · Fast 2-Look OLL Execution",
                    codeBadge = "CFOP 3",
                    groupLabel = "O · OLL",
                    difficulty = "Intermediate",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("r U R' U' r' F R F'"),
                    solutionNotation = "r U R' U' r' F R F'",
                    goalSummary = "Recognize OCLL corner patterns (`T / Chameleon`, `L`, `U`, `Sune`) in under 0.4s without AUF rotation.",
                    whyItMatters = "Fluid OLL recognition removes the 1-second pause between F2L slot #4 and Last Layer.",
                    recognitionCue = "2 Yellow corners up on Left; Front & Back outward stickers on Right -> `r U R' U' r' F R F'` (Fat Chameleon).",
                    ergonomicNote = "Wide `r` keeps both hands home for zero regrips.",
                    objective = ChallengeObjective.OLL_FULL_FACE_SOLVED,
                    movePadTokens = extractMovePad("r U R' U' r' F R F'"),
                    lastLayerDiagramMode = LastLayerDiagramMode.OLL_MASK,
                    quiz = TrainerQuizQuestion(
                        prompt = "How should you adjust the Top layer (`U/U'/U2`) before executing OLL?",
                        options = listOf(
                            "Use `U` turns (`AUF`) to align the pattern rather than rotating the whole cube `y`.",
                            "Always rotate the whole cube with `y` instead of turning `U`.",
                            "Wait until PLL to align corners.",
                            "Use `D` turns beneath F2L.",
                        ),
                        correctIndex = 0,
                        explanation = "`U` flicks take < 0.15s and keep your grip ready, whereas `y` rotations break TPS flow.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_cfop_4_pll",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.CFOP,
                    title = "P · 2-Look PLL & `<M, U>` Finish",
                    codeBadge = "CFOP 4",
                    groupLabel = "P · PLL",
                    difficulty = "Intermediate",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("M2 U M U2 M' U M2"),
                    solutionNotation = "M2 U M U2 M' U M2",
                    goalSummary = "Spot solved edge bars (`Ua / Ub`) or opposite checkers (`H / Z`) and finish with rapid `<M, U>` ring flicks.",
                    whyItMatters = "Explosive PLL + instant post-AUF predicts your whole last-layer TPS ceiling.",
                    recognitionCue = "Corners solved, full solved bar at Back -> look whether Front edge needs to go Left or Right (`Ua` vs `Ub`).",
                    ergonomicNote = "Flick `M2` double-slice with Left ring + middle finger.",
                    objective = ChallengeObjective.SOLVED_UP_TO_AUF,
                    movePadTokens = extractMovePad("M2 U M U2 M' U M2"),
                    lastLayerDiagramMode = LastLayerDiagramMode.PLL_ARROWS,
                    quiz = TrainerQuizQuestion(
                        prompt = "In Ua Perm (`M2 U M U2 M' U M2`), where do you place the solid 3-sticker solved bar?",
                        options = listOf("At the Back (`B` face).", "On the Bottom (`D` face).", "On the Left edge (`DL`).", "Any random corner slot."),
                        correctIndex = 0,
                        explanation = "`M2 U M U2 M' U M2` fixes the Back (`UB`) bar while cycling Front, Left, and Right edges.",
                    ),
                ),
            ),

            TrainerMethodTrackId.ADV_CFOP to listOf(
                TrainerLessonSpec(
                    id = "m_acfop_1_backslot",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_CFOP,
                    title = "1 · Rotationless Back-Slot F2L",
                    codeBadge = "ADV 1",
                    groupLabel = "F2L Lookahead",
                    difficulty = "Intermediate",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("U' R' U R"),
                    solutionNotation = "U' R' U R",
                    goalSummary = "Fill Back-Right (`BR`) and Back-Left (`BL`) F2L slots FIRST so unsolved pieces remain visible in front of you.",
                    whyItMatters = "Eliminates blind back-cube searching and cuts out slow `y2` cube rotations.",
                    recognitionCue = "Open back slot + pair sitting in U -> drop behind with `<R, U>` without rotating.",
                    ergonomicNote = "Solved back slots turn the front face into an uncluttered showcase of your last 2 pairs.",
                    objective = ChallengeObjective.F2L_SOLVED,
                    movePadTokens = extractMovePad("U' R' U R"),
                    focusKind = CubeFocusKind.F2L_SLOTS,
                    unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
                    quiz = TrainerQuizQuestion(
                        prompt = "Why do sub-10 CFOP solvers prioritize Back F2L slots (`BL` / `BR`) early in the solve?",
                        options = listOf(
                            "So remaining unsolved slots sit in Front view, eliminating blind spots and `y` rotations.",
                            "Because Front slots cannot be solved with `<R, U>`.",
                            "Because OLL edges only orient over back corners.",
                            "To guarantee a Z-Perm last layer.",
                        ),
                        correctIndex = 0,
                        explanation = "Keeping unsolved slots in the front hemisphere maximizes lookahead visibility.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_acfop_2_eo_sledge",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_CFOP,
                    title = "2 · F2L Edge Orientation Control (Sledge)",
                    codeBadge = "ADV 2",
                    groupLabel = "EO Control",
                    difficulty = "Advanced",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R' F R F' R U' R'"),
                    solutionNotation = "R' F R F' R U' R'",
                    goalSummary = "Choose rotationless Sledgehammer inserts on your last F2L slot to force an oriented Yellow Cross (avoiding slow Dot OLLs).",
                    whyItMatters = "Skipping Dot OLLs guarantees fast OCLL/line OLL looks and cuts 1–2 seconds off Last Layer.",
                    recognitionCue = "Ready last-slot pair with bad top edges -> swap `R U' R'` for `R' F R F' R U' R'`.",
                    ergonomicNote = "Push `F` cleanly with right index, return thumb for `F'`.",
                    objective = ChallengeObjective.F2L_SOLVED,
                    movePadTokens = extractMovePad("R' F R F' R U' R'"),
                    quiz = TrainerQuizQuestion(
                        prompt = "What bonus does inserting the last F2L pair with Sledgehammer (`R' F R F'`) give you?",
                        options = listOf(
                            "It flips top edges to help avoid slow Dot OLLs.",
                            "It solves all 21 PLLs automatically.",
                            "It scrambles the solved White Cross.",
                            "It requires a mandatory `y2` cube rotation.",
                        ),
                        correctIndex = 0,
                        explanation = "F-layer conjugation flips two top edges cleanly while preserving solved pairs.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_acfop_3_1oll",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_CFOP,
                    title = "3 · Full 1-Look OLL Mastery",
                    codeBadge = "ADV 3",
                    groupLabel = "1-Look OLL",
                    difficulty = "Advanced",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U' R' F R F'"),
                    solutionNotation = "R U R' U' R' F R F'",
                    goalSummary = "Orient BOTH Yellow edges and corners in a single uninterrupted trigger (`OLL 33` shown).",
                    whyItMatters = "Saves an entire recognition + execution cycle on every single 3×3 solve.",
                    recognitionCue = "Key / T-shape with 2×2 Yellow block on Left and 2-bar on Right (`OLL 33`).",
                    ergonomicNote = "Notice `OLL 33` is literally `Sexy + Sledge` (`(R U R' U') (R' F R F')`)!",
                    objective = ChallengeObjective.OLL_FULL_FACE_SOLVED,
                    movePadTokens = extractMovePad("R U R' U' R' F R F'"),
                    lastLayerDiagramMode = LastLayerDiagramMode.OLL_MASK,
                    quiz = TrainerQuizQuestion(
                        prompt = "Full 1-Look OLL has how many total non-skip cases?",
                        options = listOf("57 cases", "21 cases", "42 cases", "10 cases"),
                        correctIndex = 0,
                        explanation = "57 OLL shapes cover all edge+corner orientation states once F2L is solved.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_acfop_4_gperm",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ADV_CFOP,
                    title = "4 · Full 1-Look PLL · 2-Side G-Perm Recognition",
                    codeBadge = "ADV 4",
                    groupLabel = "1-Look PLL",
                    difficulty = "Advanced",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R2 U R' U R' U' R U' R2 U' D R' U R D'"),
                    solutionNotation = "R2 U R' U R' U' R U' R2 U' D R' U R D'",
                    goalSummary = "Recognize all 4 G-Perms (2/9 of all PLLs!) instantly by locating Headlights + 2×1 Adjacent Block (`Ga` shown).",
                    whyItMatters = "G-Perms are the single largest speedup bottleneck moving from 2-Look to full 1-Look PLL.",
                    recognitionCue = "Hold Headlights on Left; locate where the single matching 2-block sits (`Front-Right` = `Ga`).",
                    ergonomicNote = "Use simultaneous `U' D` push-pull mid-algorithm to turn G-Perms sub-1 second.",
                    objective = ChallengeObjective.SOLVED_UP_TO_AUF,
                    movePadTokens = extractMovePad("R2 U R' U R' U' R U' R2 U' D R' U R D'"),
                    lastLayerDiagramMode = LastLayerDiagramMode.PLL_ARROWS,
                    quiz = TrainerQuizQuestion(
                        prompt = "What two visual features instantly distinguish a G-Perm from other 1-Look PLLs?",
                        options = listOf(
                            "Exactly ONE set of headlights AND ONE adjacent 2-block (never attached into a 3-bar).",
                            "Two 3-sticker solved bars on opposite faces.",
                            "Zero matching stickers on any side face.",
                            "All 4 edges solved with 0 headlights.",
                        ),
                        correctIndex = 0,
                        explanation = "Headlights + 1 separated 2-block uniquely pinpoints Ga, Gb, Gc, and Gd.",
                    ),
                ),
            ),

            TrainerMethodTrackId.ROUX to listOf(
                TrainerLessonSpec(
                    id = "m_roux_1_fb",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ROUX,
                    title = "Step 1 · First Block (1×2×3 on Left)",
                    codeBadge = "ROUX 1",
                    groupLabel = "FB · 1×2×3",
                    difficulty = "Beginner",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("L' U L"),
                    solutionNotation = "L' U L",
                    goalSummary = "Build a complete 1×2×3 block on the Left (`DL` center, `DL`/`FL`/`BL` edges, `DFL`/`DBL` corners) with zero restrictions on R/M/U!",
                    whyItMatters = "Unlike CFOP Cross, blockbuilding moves 5 pieces into 1 solid Left block in ~7–9 free moves.",
                    recognitionCue = "Start with 1×2×2 square (`DL + FL + DFL`), then drop the back-left `BL + DBL` pair cleanly.",
                    ergonomicNote = "You never need to hold White strictly aligned until First Block finishes — exploit M, r, and U freely!",
                    objective = ChallengeObjective.ROUX_LEFT_1X2X3_SOLVED,
                    movePadTokens = listOf("L", "L'", "U", "U'", "U2", "r", "r'", "M", "M'", "R", "R'"),
                    highlightedFace = CubeFace.L,
                    focusKind = CubeFocusKind.ROUX_FIRST_BLOCK,
                    unrelatedPiecesMode = UnrelatedPiecesMode.BLACK,
                    quiz = TrainerQuizQuestion(
                        prompt = "Which pieces make up Roux First Block (FB)?",
                        options = listOf(
                            "A 1×2×3 block on the Left (`L` center + `DL/FL/BL` edges + `DFL/DBL` corners).",
                            "All 4 bottom Cross edges around the D center.",
                            "The entire Yellow top face oriented completely.",
                            "Two 1×2×2 blocks on Back and Top faces.",
                        ),
                        correctIndex = 0,
                        explanation = "FB locks the Left 1×2×3 block so the Right, Wide-r, U, and M layers stay completely unlocked.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_roux_2_sb",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ROUX,
                    title = "Step 2 · Second Block (<R, r, U, M>)",
                    codeBadge = "ROUX 2",
                    groupLabel = "SB · 1×2×3",
                    difficulty = "Intermediate",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("r U R' U' M"),
                    solutionNotation = "r U R' U' M",
                    goalSummary = "Build the matching Right 1×2×3 block (`DR` + `DFR/DBR` + `FR/BR`) using ONLY `<R, r, U, M>` without ever rotating!",
                    whyItMatters = "Because the D-center & M-slice don't lock you in, you can use `M'` and `r` shortcuts impossible in CFOP F2L.",
                    recognitionCue = "Insert `DR` edge with wide `r` or `M`, pair front & back R-pairs cleanly with `<R, r, U>`.",
                    ergonomicNote = "Notice `F2L`-breaking `M` moves NEVER disturb your finished Left First Block!",
                    objective = ChallengeObjective.ROUX_BOTH_1X2X3_SOLVED,
                    movePadTokens = listOf("R", "R'", "R2", "r", "r'", "U", "U'", "U2", "M", "M'"),
                    highlightedFace = CubeFace.R,
                    quiz = TrainerQuizQuestion(
                        prompt = "Why can you freely use `M` and `r` moves while building Roux Second Block?",
                        options = listOf(
                            "They spin around the X-axis between the Left and Right blocks, leaving the Left 1×2×3 block unbroken.",
                            "Because Roux solves the cube completely before building Second Block.",
                            "Because `M` only moves Yellow top stickers.",
                            "Because you re-solve First Block after CMLL.",
                        ),
                        correctIndex = 0,
                        explanation = "M-slice and R/r turns are completely independent of the solved Left (`x = -1`) 1×2×3 layer.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_roux_3_cmll",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ROUX,
                    title = "Step 3 · CMLL Corner Solve (42 Cases)",
                    codeBadge = "ROUX 3",
                    groupLabel = "CMLL",
                    difficulty = "Intermediate",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U R U2 R'"),
                    solutionNotation = "R U R' U R U2 R'",
                    goalSummary = "Solve all 4 Top-layer corners (both orientation & permutation) in 1 look while ignoring M-slice edges!",
                    whyItMatters = "CMLL algorithms average ~9–10 moves — much shorter than OLL+PLL — because 6 edges wait freely for LSE.",
                    recognitionCue = "Read corner Yellow stickers (`O, H, Pi, U, T, S, As, L`) plus 2-corner side color relations.",
                    ergonomicNote = "Start with 2-Look CMLL (7 OCLLs like Sune + T/Y corner swap) before tackling all 42 full CMLLs.",
                    objective = ChallengeObjective.ROUX_CMLL_SOLVED,
                    movePadTokens = extractMovePad("R U R' U R U2 R'"),
                    lastLayerDiagramMode = LastLayerDiagramMode.CMLL_ARROWS,
                    quiz = TrainerQuizQuestion(
                        prompt = "After CMLL finishes, which pieces remain unsolved?",
                        options = listOf(
                            "Only the Last Six Edges (LSE) in the M-slice & U layer.",
                            "Both Left & Right 1×2×3 bottom corners.",
                            "All 8 corners across Top and Bottom.",
                            "Middle equatorial belt edges (`FL, FR, BL, BR`).",
                        ),
                        correctIndex = 0,
                        explanation = "CMLL leaves both 1×2×3 blocks and all 4 top corners solved; only the 6 M/U edges remain for Step 4 (LSE).",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_roux_4_lse_eo",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ROUX,
                    title = "Step 4a · LSE Edge Orientation (<M, U>)",
                    codeBadge = "LSE 4a",
                    groupLabel = "LSE · 4a/4b/4c",
                    difficulty = "Easy",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("M' U M"),
                    solutionNotation = "M' U M",
                    goalSummary = "Orient all 6 Last Six Edges (`UF, UR, UB, UL, DF, DB`) using strictly `<M, U>` so only Top/Bottom colors (`Yellow/White`) face Up and Down!",
                    whyItMatters = "Once all 6 edges are oriented, `<M2, U>` solves the entire rest of the cube purely ergonomically!",
                    recognitionCue = "Set 4 bad edges in Arrow (`3 on U + 1 on DF`) or Good/Bad sets and trigger `M' U* M`.",
                    ergonomicNote = "Keep centers on U/D as Yellow/White (`M2` flips centers together) while tracking U/D sticker colors.",
                    objective = ChallengeObjective.SOLVED_FULL,
                    movePadTokens = listOf("M", "M'", "M2", "U", "U'", "U2"),
                    quiz = TrainerQuizQuestion(
                        prompt = "Which move set is used for ALL of Roux Step 4 (LSE 4a, 4b, 4c)?",
                        options = listOf("<M, U> (middle slice + top layer)", "<F, B, L, D>", "Only wide f and b turns", "Repeated y rotations"),
                        correctIndex = 0,
                        explanation = "Roux LSE is famous for pure `<M, U>` 2-gen speed at 8–12+ TPS.",
                    ),
                ),
                TrainerLessonSpec(
                    id = "m_roux_5_lse_finish",
                    area = TrainerArea.METHODS,
                    methodTrackId = TrainerMethodTrackId.ROUX,
                    title = "Step 4b & 4c · UL/UR Edges & M2 Dots Finish",
                    codeBadge = "LSE 4b/c",
                    groupLabel = "LSE · 4a/4b/4c",
                    difficulty = "Easy",
                    setupNotation = VerifiedCubeMath.setupYellowOnTop("U2 M2 U2 M2"),
                    solutionNotation = "U2 M2 U2 M2",
                    goalSummary = "Drop `UL` & `UR` edges to complete top sides (4b), then finish the final 4 M-slice edges (`UF, UB, DF, DB`) with `<M2, U2>` (4c).",
                    whyItMatters = "Turns the final 6 edges into effortless pattern recognition (`U2 M2 U2 M2` dot case shown).",
                    recognitionCue = "After `UL/UR` lock onto Left & Right corners (`4b`), align `U` and finish the opposite M2 cycle (`4c`).",
                    ergonomicNote = "Track `UL/UR` edges ALREADY during Step 4a to flow directly from 4a -> 4b -> 4c with zero pause!",
                    objective = ChallengeObjective.SOLVED_FULL,
                    movePadTokens = listOf("M", "M'", "M2", "U", "U'", "U2"),
                    quiz = TrainerQuizQuestion(
                        prompt = "What is the goal of Roux LSE Step 4b right before the final M2 finish (4c)?",
                        options = listOf(
                            "Solve the Left (`UL`) and Right (`UR`) top edges onto their matching sides.",
                            "Solve the Back-Left 1×2×3 block.",
                            "Orient all 4 top corners.",
                            "Rotate the whole cube with `z2`.",
                        ),
                        correctIndex = 0,
                        explanation = "Solving `UL` & `UR` reduces all remaining pieces into a single clean 4-edge M-slice (`4c`).",
                    ),
                ),
            ),
        )
    }

    // ==================== NOTATIONS INTERACTIVE LESSONS ====================

    private fun notationLesson(
        id: String,
        group: TrainerNotationGroupId,
        token: String,
        title: String,
        cue: String,
        ergonomic: String,
        highlightedFace: CubeFace?,
        difficulty: String,
        quizPrompt: String,
        correctAnswer: String,
        distractors: List<String>,
    ): TrainerLessonSpec = TrainerLessonSpec(
        id = "not_$id",
        area = TrainerArea.NOTATIONS,
        notationGroupId = group,
        title = title,
        codeBadge = token,
        groupLabel = group.title,
        difficulty = difficulty,
        setupNotation = VerifiedCubeMath.setupYellowOnTop(token),
        solutionNotation = token,
        goalSummary = "Perform the turn `$token` accurately to restore the cube cleanly back to its solved home state.",
        whyItMatters = "Every 3×3 algorithm is written in WCA notation — reading letters, primes (`'`), halves (`2`), slices, and rotations fluently unlocks any tutorial.",
        recognitionCue = cue,
        ergonomicNote = ergonomic,
        objective = ChallengeObjective.SOLVED_FULL,
        movePadTokens = listOf(
            token,
            CubeState.parseSingleMove(token, 3)?.inverse()?.canonicalToken ?: "U'",
            "U", "U'", "R", "R'", "L", "F", "M", "M'", "r", "y",
        ).distinct().take(10),
        highlightedFace = highlightedFace,
        quiz = TrainerQuizQuestion(
            prompt = quizPrompt,
            options = listOf(correctAnswer) + distractors,
            correctIndex = 0,
            explanation = "$title ($token): $cue",
        ),
    )

    val notationLessonsByGroup: Map<TrainerNotationGroupId, List<TrainerLessonSpec>> by lazy {
        mapOf(
            TrainerNotationGroupId.BASIC_FACES to listOf(
                notationLesson("u", TrainerNotationGroupId.BASIC_FACES, "U", "U · Up Clockwise",
                    "Look straight down at the Top face: turn it 90° clockwise (Front-Top moves Left toward L).",
                    "Flick Top-Right corner forward-left with right index finger.", CubeFace.U, "Beginner",
                    "Which direction does `U` move the Top-Front (`UF`) edge?",
                    "Clockwise looking from Top — toward Left (`L`).",
                    listOf("Counter-clockwise — toward Right (`R`).", "Straight down into Bottom (`D`).", "Only moves centers.")),
                notationLesson("d", TrainerNotationGroupId.BASIC_FACES, "D", "D · Down Clockwise",
                    "Look up FROM UNDERNEATH at the Bottom face: turn 90° clockwise (Front-Bottom moves Right toward R).",
                    "Push Back-Left corner toward Right with your left ring finger.", CubeFace.D, "Beginner",
                    "Why does `D` move the Front-Bottom layer toward Right (`R`)?",
                    "Because you measure clockwise as if looking straight at the Bottom face from below.",
                    listOf("Because `D` always turns the exact opposite of Bottom clockwise.", "Because `D` spins the entire cube.", "It actually moves Front-Bottom toward Left.")),
                notationLesson("r", TrainerNotationGroupId.BASIC_FACES, "R", "R · Right Clockwise",
                    "Look straight at the Right face: turn 90° clockwise (Front-Right lifts UP toward Top).",
                    "Turn whole right wrist away from you cleanly.", CubeFace.R, "Beginner",
                    "Which way does `R` move the Front-Right column?",
                    "Upward from Front toward Top (`U`).",
                    listOf("Downward toward Bottom (`D`).", "Sideways across the Top layer.", "Wait — it turns the Left layer.")),
                notationLesson("l", TrainerNotationGroupId.BASIC_FACES, "L", "L · Left Clockwise",
                    "Look straight at the Left face: turn 90° clockwise (Front-Left pulls DOWN toward D — opposite of `R`!).",
                    "Careful! Beginners often confuse `L` with `R`. Always imagine looking straight into that face.", CubeFace.L, "Beginner",
                    "How do `L` and `R` compare visually from the Front?",
                    "`L` pulls Front-Left DOWN toward D, while `R` pushes Front-Right UP toward U.",
                    listOf("Both push Front upward toward U.", "`L` moves Top face left.", "Both pull Front downward toward D.")),
                notationLesson("f", TrainerNotationGroupId.BASIC_FACES, "F", "F · Front Clockwise",
                    "Look straight at the Front face: turn 90° clockwise (Top-Front swings Right toward R).",
                    "Flick Top-Front-Left with right index finger downward-right.", CubeFace.F, "Beginner",
                    "When you turn `F`, which way does the Top-Front (`UF`) edge swing?",
                    "Rightward toward the Right (`R`) face.",
                    listOf("Leftward toward Left (`L`).", "Back behind the cube.", "It stays in place.")),
                notationLesson("b", TrainerNotationGroupId.BASIC_FACES, "B", "B · Back Clockwise",
                    "Imagine peeking behind the Back face: clockwise swings Top-Back toward Left (`L`).",
                    "Hold `B` with left ring finger or index pull from behind.", CubeFace.B, "Beginner",
                    "From Front view, how does `B` turn compared to `F`?",
                    "Clockwise looking from behind — Top-Back swings Left (`L`), opposite `F`'s top motion.",
                    listOf("Exact same top-edge direction as `F`.", "Only rotates the entire cube around X.", "Turns the middle slice.")),
            ),
            TrainerNotationGroupId.MODIFIERS to listOf(
                notationLesson("prime_r", TrainerNotationGroupId.MODIFIERS, "R'", "Prime (`'`) · Counter-Clockwise 90°",
                    "Any letter with an apostrophe (`'`, spoken \"prime\") turns 90° COUNTER-clockwise facing that side (`R'` pulls Front-Right down toward you).",
                    "`R` goes away/up; `R'` pulls back toward you.", CubeFace.R, "Beginner",
                    "What does the apostrophe (`'`) mean on ANY move like `R'`, `U'`, or `F'`?",
                    "Turn that layer 90° counter-clockwise (inverse direction).",
                    listOf("Turn the layer twice (180°).", "Turn two layers together.", "Rotate the whole cube.")),
                notationLesson("half_u2", TrainerNotationGroupId.MODIFIERS, "U2", "Double (`2`) · Half-Turn 180°",
                    "A trailing `2` (like `U2` or `R2`) rotates that face a full 180°. Both clockwise and counter-clockwise `2` land in the exact same position!",
                    "Double-flick with index then middle finger for fast `U2`.", CubeFace.U, "Beginner",
                    "Why do `R2` and `R2'` result in the exact same cube state?",
                    "Rotating 180° clockwise or 180° counter-clockwise ends halfway around on the exact same side.",
                    listOf("Because `R2` only turns 45°.", "Because `2` rotates the cube twice on X.", "They actually end differently.")),
            ),
            TrainerNotationGroupId.WIDE_MOVES to listOf(
                notationLesson("wide_r", TrainerNotationGroupId.WIDE_MOVES, "r", "Wide `r` (`Rw`) · Right 2 Layers",
                    "Lowercase (`r`, or `Rw`) grabs BOTH the outer Right layer AND the adjacent middle M slice in the `R` direction.",
                    "Frequently used in OLL (`r U R' U' r' F R F'`) and Roux Second Block!", CubeFace.R, "Easy",
                    "Which layers move when you execute wide `r` (`Rw`)?",
                    "Right outer face AND the center middle slice together in the `R` direction.",
                    listOf("Only the outer Right face.", "Only the middle center slice.", "Left and Right outer faces together.")),
                notationLesson("wide_u", TrainerNotationGroupId.WIDE_MOVES, "u", "Wide `u` (`Uw`) · Top 2 Layers",
                    "Lowercase `u` (`Uw`) turns Top (`U`) plus the Equatorial (`E`) belt together clockwise.",
                    "Used for wide OLLs and fast F2L setup angles.", CubeFace.U, "Easy",
                    "Which pieces shift during `u` (`Uw`)?",
                    "Top layer + middle horizontal belt (notice Front/Right/Back/Left centers move left together!).",
                    listOf("Only the Top outer layer.", "Top + Bottom opposite layers.", "Vertical slice `M`.")),
                notationLesson("wide_f", TrainerNotationGroupId.WIDE_MOVES, "f", "Wide `f` (`Fw`) · Front 2 Layers",
                    "Lowercase `f` (`Fw`) rotates BOTH the Front face AND Standing (`S`) slice together 90° clockwise.",
                    "Used in Fat Sexy (`f R U R' U' f'`) to orient Yellow lines directly!", CubeFace.F, "Easy",
                    "In OLL 44 (`f R U R' U' f'`), what does `f` turn?",
                    "The Front outer face plus the middle Standing (`S`) slice together.",
                    listOf("Front outer face only.", "Left two layers.", "Only the centers on U and D.")),
                notationLesson("wide_l", TrainerNotationGroupId.WIDE_MOVES, "l", "Wide `l` (`Lw`) · Left 2 Layers",
                    "Lowercase `l` turns Left outer layer AND middle M slice together in the `L` direction (down in front).",
                    "Mirror of wide `r`.", CubeFace.L, "Easy",
                    "Which direction does `l` (`Lw`) move the front-middle vertical columns?",
                    "Downward toward Bottom (`D`), following `L` clockwise.",
                    listOf("Upward toward Top (`U`).", "Sideways along Top (`U`).", "Rotates the whole cube `y`.")),
                notationLesson("wide_d", TrainerNotationGroupId.WIDE_MOVES, "d", "Wide `d` (`Dw`) · Bottom 2 Layers",
                    "Lowercase `d` (`Dw`) turns Bottom (`D`) plus the Equatorial (`E`) belt together in the `D` direction (Front-Bottom & equator move Right).",
                    "Common in big cubes and avoiding `y` rotations during last-two-layer setups.", CubeFace.D, "Easy",
                    "Which layers move together when you turn wide `d` (`Dw`)?",
                    "Bottom outer face (`D`) plus the middle horizontal Equatorial (`E`) slice.",
                    listOf("Top outer layer only.", "Right two vertical layers.", "Only the centers on Front and Back.")),
                notationLesson("wide_b", TrainerNotationGroupId.WIDE_MOVES, "b", "Wide `b` (`Bw`) · Back 2 Layers",
                    "Lowercase `b` (`Bw`) rotates Back (`B`) plus the Standing (`S`) slice together in the `B` clockwise direction (Top-Back swings Left).",
                    "Less common on 3×3, essential for 4×4+ and blindfolded/FMC solving.", CubeFace.B, "Intermediate",
                    "Which direction does wide `b` (`Bw`) follow?",
                    "`B` clockwise (Top-Back moves Left toward `L`), taking the middle `S` slice with it.",
                    listOf("Same top direction as `F` clockwise.", "Only spins the cube around `y`.", "Bottom layer only.")),
            ),
            TrainerNotationGroupId.SLICE_MOVES to listOf(
                notationLesson("slice_m", TrainerNotationGroupId.SLICE_MOVES, "M", "M Slice · Middle (Follows `L`!)",
                    "`M` sits between `L` and `R` and ALWAYS turns in the SAME direction as `L` (Front-middle pulls DOWN). `M'` pushes Front-middle UP like `R`!",
                    "Most beginners get `M` vs `M'` backwards at first — remember **M follows L**!", null, "Easy",
                    "Which outer face direction does `M` (not `M'`) follow?",
                    "`L` (pulls Front-middle DOWN toward D).",
                    listOf("`R` (pushes Front-middle UP toward U).", "`U` (spins horizontally).", "`F` (turns Front clockwise).")),
                notationLesson("slice_e", TrainerNotationGroupId.SLICE_MOVES, "E", "E Slice · Equatorial (Follows `D`!)",
                    "`E` is the horizontal belt between `U` and `D`, turning in the SAME direction as `D` (Front-middle moves Right toward R).",
                    "Memory rule: **E follows D**.", null, "Intermediate",
                    "Which outer face direction does `E` follow?",
                    "`D` (Front-middle shifts Right toward R).",
                    listOf("`U` (Front-middle shifts Left toward L).", "`R` (Front-middle shifts Up).", "`F` (Front rotates clockwise).")),
                notationLesson("slice_s", TrainerNotationGroupId.SLICE_MOVES, "S", "S Slice · Standing (Follows `F`!)",
                    "`S` is the middle slice between `F` and `B`, turning in the SAME direction as `F` (Top-middle swings Right toward R).",
                    "Memory rule: **S follows F** (`M->L, E->D, S->F` = \"L-D-F\").", null, "Intermediate",
                    "Which outer face direction does `S` follow?",
                    "`F` (Top-middle swings clockwise toward Right).",
                    listOf("`B` (Top-middle swings Left).", "`L` (Front-middle pulls Down).", "`U` (Top spins clockwise).")),
            ),
            TrainerNotationGroupId.ROTATIONS to listOf(
                notationLesson("rot_x", TrainerNotationGroupId.ROTATIONS, "x", "x · Whole Cube Rotation (Follows `R`)",
                    "`x` tilts the ENTIRE cube around the Left-Right axis in the same direction as `R` (Front rotates UP onto Top; Yellow becomes Front if you were White-Bottom!).",
                    "No layers shift relative to each other — only which face is pointing toward you!", null, "Beginner",
                    "If White is Bottom & Green is Front, what face sits in Front after rotating `x`?",
                    "White (Bottom tilts upward onto Front, matching `R` direction).",
                    listOf("Orange (Right spins to Front).", "Blue (Back spins clockwise).", "Top Yellow moves to Front.")),
                notationLesson("rot_y", TrainerNotationGroupId.ROTATIONS, "y", "y · Whole Cube Rotation (Follows `U`)",
                    "`y` spins the ENTIRE cube around the Top-Bottom axis in the same direction as `U` (Right face swings to Front; White stays on Bottom!).",
                    "Used between F2L slots (`y` / `y'`) or when checking back faces.", null, "Beginner",
                    "Which face moves to Front when you do a `y` rotation (which follows `U`)?",
                    "Right (`R` face turns clockwise around Top to become Front).",
                    listOf("Left (`L` face turns to Front).", "Bottom (`D` flips to Top).", "Back stays in Back while Front splits.")),
                notationLesson("rot_z", TrainerNotationGroupId.ROTATIONS, "z", "z · Whole Cube Rotation (Follows `F`)",
                    "`z` rolls the ENTIRE cube around the Front-Back axis in the same direction as `F` (`z2` flips Top Yellow & Bottom White upside down!).",
                    "`z2` is the standard flip used between inspecting White cross / top last layer!", null, "Beginner",
                    "Which rotation matches `F`'s clockwise direction (`Top swings to Right`)?",
                    "`z` (and `z'` rolls Top leftward toward L).",
                    listOf("`y`", "`x`", "`M2`")),
            ),
        )
    }

    // ==================== 8-STEP ANIMATED ONBOARDING TOUR ====================

    val onboardingSteps: List<TrainerOnboardingStep> = listOf(
        TrainerOnboardingStep(
            index = 0,
            title = "Welcome to SWIFT CUBE Trainer",
            headline = "Learn by Seeing & Turning — Not Memorizing Blindly",
            body = "SWIFT CUBE Trainer replaces dry text walls with a live 3D & 2D cube that moves with you step by step. Swipe the 3D cube anytime to orbit all 6 faces!",
            tip = "Tip: You can pause, step forward, or reverse any move at your own pace.",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U'"),
            demoMovesNotation = "R U R' U'",
        ),
        TrainerOnboardingStep(
            index = 1,
            title = "Meet Your 3 Independent Workspaces",
            headline = "Algorithms · Methods · Notations",
            body = "Switch cleanly between Algorithms (Cross, 41 F2L, 10 & 57 OLL, 6 & 21 PLL, 42 CMLL), Methods (Beginner BM up to CFOP & Roux), and Notations (`U, R, M, r, x, y, z`). Progress saves separately for each!",
            tip = "Total beginner? Start in Methods -> Beginner Method (BM) or check Notations first.",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("F R U R' U' F'"),
            demoMovesNotation = "F R U R' U' F'",
        ),
        TrainerOnboardingStep(
            index = 2,
            title = "Watch the 3D Cube Come Alive",
            headline = "Live Animated Stepper + Reverse Undo",
            body = "Every algorithm and lesson includes Replay, Back (animates the exact inverse turn!), Play/Pause, Next, and tappable move chips so you always see how pieces pair and travel.",
            tip = "Watch the White-Green-Red corner travel around the top layer during this trigger!",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("U R U' R'"),
            demoMovesNotation = "U R U' R'",
        ),
        TrainerOnboardingStep(
            index = 3,
            title = "Instant 2D / 3D Switcher",
            headline = "Clean 2D Top Diagrams + Live Cycle Arrows",
            body = "Tap the 2D button whenever you want a fast flat recognition card: OLL masks non-Yellow sides, while PLL & CMLL draw crisp corner/edge permutation arrows straight from the cube state.",
            tip = "When 2D is active, 3D playback buttons automatically tuck away so your view stays clutter-free.",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U' R' F R2 U' R' U' R U R' F'"),
            demoMovesNotation = "R U R' U' R' F R2 U' R' U' R U R' F'",
            visualMode = TrainerCubeVisualMode.VIEW_2D,
            diagramMode = LastLayerDiagramMode.PLL_ARROWS,
        ),
        TrainerOnboardingStep(
            index = 4,
            title = "Beginner-First 6-Stage Learning Flow",
            headline = "1 · Goal -> 2 · Spot -> 3 · Step -> 4 · Try -> 5 · Check -> 6 · Done",
            body = "We never drop you straight into raw notation. Every lesson explains WHY it matters, HOW to spot it, lets you step & try moves on the cube, then checks understanding before marking it Done.",
            tip = "Opening a lesson never fakes completion — passing Stage 5 Knowledge Check unlocks mastery.",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("R U R' U R U2 R'"),
            demoMovesNotation = "R U R' U R U2 R'",
        ),
        TrainerOnboardingStep(
            index = 5,
            title = "5 Ordered Method Tracks — Including Full Roux",
            headline = "Beginner (BM) -> Adv. Beginner -> CFOP -> Adv. CFOP -> Roux",
            body = "Follow CFOP's Cross -> F2L -> OLL -> PLL pipeline, or train blockbuilding with Roux: First Block (`1×2×3`), Second Block (`<R, r, U, M>`), 42 CMLLs, and `<M, U>` Last Six Edges!",
            tip = "Watch an `<M, U>` Roux edge flip live on the center slice right now.",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("M' U M"),
            demoMovesNotation = "M' U M",
        ),
        TrainerOnboardingStep(
            index = 6,
            title = "Notation Decoder with Face & Slice Guides",
            headline = "Never Mix Up `L` vs `R`, Wide `r`, or `M` Again",
            body = "Interactive Notation lessons teach clockwise outer faces, `'` primes, `2` half-turns, wide two-layer turns (`r, u, f`), slices (`M->L, E->D, S->F`), and cube rotations (`x, y, z`).",
            tip = "Remember the golden slice rule: `M` follows `L`, `E` follows `D`, `S` follows `F`!",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("r U R' U' r' F R F'"),
            demoMovesNotation = "r U R' U' r' F R F'",
        ),
        TrainerOnboardingStep(
            index = 7,
            title = "Your Cube, Your Theme & Replay Anytime",
            headline = "Built Into SWIFT CUBE Personalization",
            body = "All 3D stickers, dark/light surfaces, glass effects, and custom/live wallpapers flow cleanly behind the Trainer. Tap Replay Tour in the top bar anytime you want a refresher!",
            tip = "Ready? Tap Finish Tour below to jump straight into SWIFT CUBE Trainer.",
            setupNotation = VerifiedCubeMath.setupYellowOnTop("M2 U M2 U2 M2 U M2"),
            demoMovesNotation = "M2 U M2 U2 M2 U M2",
        ),
    )

    fun allTrackedLessons(): List<TrainerLessonSpec> = buildList {
        TrainerAlgCollectionId.entries.forEach { addAll(lessonsForCollection(it)) }
        TrainerMethodTrackId.entries.forEach { addAll(methodLessonsByTrack[it].orEmpty()) }
        TrainerNotationGroupId.entries.forEach { addAll(notationLessonsByGroup[it].orEmpty()) }
    }

    fun evaluateLessonGoal(state: CubeState, lesson: TrainerLessonSpec): ObjectiveEvaluationResult {
        if (lesson.notationGroupId == TrainerNotationGroupId.ROTATIONS) {
            val ok = state.getSticker(CubeFace.U, 1, 1) == CubeColor.YELLOW &&
                state.getSticker(CubeFace.F, 1, 1) == CubeColor.GREEN &&
                state.isSolved()
            return ObjectiveEvaluationResult(
                isSatisfied = ok,
                statusLine = if (ok) {
                    "Yellow-on-Top / Green-on-Front orientation restored!"
                } else {
                    "Rotate the whole cube until Yellow faces Up and Green faces Front (${state.getSticker(CubeFace.U, 1, 1).label} is Up now)."
                },
                subChecks = listOf("Yellow center on U & Green center on F" to ok),
            )
        }
        return CubeGoalEvaluator.evaluate(state, lesson.objective)
    }
}
