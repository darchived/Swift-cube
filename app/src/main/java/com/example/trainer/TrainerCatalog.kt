package com.example.trainer

import com.example.cubingdata.VerifiedCubingRegistry
import com.example.cubingdata.VerifiedOllCase
import com.example.cubingdata.VerifiedPllCase

/**
 * Single structured catalog for SWIFT CUBE Trainer v1.0.8-testing.
 * Pulls verified algorithms directly from [VerifiedCubingRegistry] with zero duplicate cases
 * and exact move counts computed by [TrainerCubeEngine.parseMoves].
 */
object TrainerCatalog {

    private fun mc(alg: String): Int = TrainerCubeEngine.parseMoves(alg).size

    // ==================== ALGORITHMS COLLECTIONS ====================

    private fun buildPllCollection(): TrainerCollectionSpec {
        val byCode: Map<String, VerifiedPllCase> = VerifiedCubingRegistry.pllCases.associateBy { it.code }
        fun mapPll(codes: List<String>, groupTitle: String): List<TrainerAlgorithmCase> =
            codes.mapNotNull { code ->
                val p = byCode[code] ?: return@mapNotNull null
                TrainerAlgorithmCase(
                    id = p.id,
                    collectionId = TrainerCollectionId.PLL,
                    groupTitle = groupTitle,
                    name = "${p.code} Perm · ${p.name}",
                    shortCode = p.code,
                    alg = p.alg,
                    moveCount = mc(p.alg),
                    difficulty = p.difficulty,
                    description = p.twoLookRole ?: "Permutes the last layer cleanly while keeping yellow oriented on top.",
                    introduction = "Recognize ${p.code} Perm on the top side stickers before turning. ${p.ergonomicNote}",
                    recognitionCue = p.recognitionCue,
                    verificationGoal = TrainerVerificationGoal.SOLVED_UP_TO_AUF,
                    cubeSize = 3,
                )
            }

        // Exact 21 standard PLL cases: 4 + 12 + 4 + 1 = 21 (zero duplicates).
        val edgeCodes = listOf("H", "Z", "Ua", "Ub")
        val adjacentCodes = listOf("Aa", "Ab", "F", "Ga", "Gb", "Gc", "Gd", "Ja", "Jb", "Ra", "Rb", "T")
        val diagonalCodes = listOf("Na", "Nb", "V", "Y")
        val cornerCodes = listOf("E")

        return TrainerCollectionSpec(
            id = TrainerCollectionId.PLL,
            title = "PLL",
            shortDescription = "Last-layer permutation",
            fullDescription = "Complete standard set of exactly 21 Permutation of the Last Layer cases, organized into Edge, Adjacent, Diagonal, and Corner groups.",
            isCompleteStandardSet = true,
            groups = listOf(
                TrainerCaseGroup(
                    title = "Edge cases",
                    description = "All 4 corners are solved; only top edges cycle.",
                    cases = mapPll(edgeCodes, "Edge cases"),
                ),
                TrainerCaseGroup(
                    title = "Adjacent cases",
                    description = "Two adjacent corners swap (includes T, J, F, A, R, and G perms).",
                    cases = mapPll(adjacentCodes, "Adjacent cases"),
                ),
                TrainerCaseGroup(
                    title = "Diagonal cases",
                    description = "Opposite corners swap diagonally across the top layer.",
                    cases = mapPll(diagonalCodes, "Diagonal cases"),
                ),
                TrainerCaseGroup(
                    title = "Corner cases",
                    description = "All 4 edges are solved while two pairs of corners swap (E Perm).",
                    cases = mapPll(cornerCodes, "Corner cases"),
                ),
            ),
        )
    }

    private fun buildOllCollection(): TrainerCollectionSpec {
        val grouped = VerifiedCubingRegistry.ollCases.groupBy { it.shapeGroup }
        val groups = grouped.map { (groupName, list) ->
            TrainerCaseGroup(
                title = groupName,
                description = "Orient all yellow stickers onto U while keeping Cross and F2L solved (PLL remains unsolved).",
                cases = list.map { o ->
                    TrainerAlgorithmCase(
                        id = o.id,
                        collectionId = TrainerCollectionId.OLL,
                        groupTitle = groupName,
                        name = o.name,
                        shortCode = "OLL ${o.number}",
                        alg = o.alg,
                        moveCount = mc(o.alg),
                        difficulty = o.difficulty,
                        description = o.twoLookRole ?: "Orients the top yellow face while preserving Cross and F2L. Leads directly into PLL.",
                        introduction = "Keep Cross and F2L intact on the bottom two layers. Look at the yellow pattern on U and side stickers. ${o.ergonomicNote}",
                        recognitionCue = o.recognitionCue,
                        verificationGoal = TrainerVerificationGoal.OLL_ORIENTED,
                        cubeSize = 3,
                        highlightTopOnly = true,
                    )
                },
            )
        }
        return TrainerCollectionSpec(
            id = TrainerCollectionId.OLL,
            title = "OLL",
            shortDescription = "Last-layer orientation",
            fullDescription = "Complete standard set of all 57 Orientation of the Last Layer cases. Every algorithm orients yellow on U without solving PLL.",
            isCompleteStandardSet = true,
            groups = groups,
        )
    }

    private fun buildTwoLookOllCollection(): TrainerCollectionSpec {
        fun ollCase(
            id: String,
            name: String,
            shortCode: String,
            groupTitle: String,
            alg: String,
            cue: String,
            note: String,
            difficulty: String = "Easy",
        ): TrainerAlgorithmCase = TrainerAlgorithmCase(
            id = id,
            collectionId = TrainerCollectionId.TWO_LOOK_OLL,
            groupTitle = groupTitle,
            name = name,
            shortCode = shortCode,
            alg = alg,
            moveCount = mc(alg),
            difficulty = difficulty,
            description = "Part of the 10-case 2-Look OLL sequence. Orients yellow on U while keeping Cross & F2L intact.",
            introduction = note,
            recognitionCue = cue,
            verificationGoal = TrainerVerificationGoal.OLL_ORIENTED,
            cubeSize = 3,
            highlightTopOnly = true,
        )

        val step1 = listOf(
            ollCase(
                id = "2look_oll_dot",
                name = "Dot",
                shortCode = "EO 1",
                groupTitle = "Step 1 — Make the Cross",
                alg = "F R U R' U' F' f R U R' U' f'",
                cue = "Only the yellow center is oriented; no top edges point up.",
                note = "Combines the Line algorithm and L-Shape algorithm to build the yellow cross from a Dot.",
            ),
            ollCase(
                id = "2look_oll_lshape",
                name = "L Shape",
                shortCode = "EO 2",
                groupTitle = "Step 1 — Make the Cross",
                alg = "f R U R' U' f'",
                cue = "Yellow center plus two adjacent edges forming a 9-to-12 L shape.",
                note = "Hold the L in the Front-Right? No — hold it at Back/Left (or match the starting diagram) and run wide f Sexy f'.",
            ),
            ollCase(
                id = "2look_oll_line",
                name = "Line",
                shortCode = "EO 3",
                groupTitle = "Step 1 — Make the Cross",
                alg = "F R U R' U' F'",
                cue = "Yellow center plus two opposite edges forming a horizontal bar.",
                note = "Hold the bar horizontally from Left to Right and execute F (R U R' U') F'.",
            ),
        )

        val step2ByNumber: Map<Int, VerifiedOllCase> = VerifiedCubingRegistry.ollCases.associateBy { it.number }
        val step2Specs = listOf(
            27 to ("Sune" to "OCLL"),
            26 to ("Anti-Sune" to "OCLL"),
            21 to ("H" to "OCLL"),
            22 to ("Pi" to "OCLL"),
            24 to ("T (Chameleon)" to "OCLL"),
            25 to ("Kite (Bowtie)" to "OCLL"),
            23 to ("Headlights" to "OCLL"),
        )
        val step2 = step2Specs.mapNotNull { (num, meta) ->
            val o = step2ByNumber[num] ?: return@mapNotNull null
            ollCase(
                id = "2look_${o.id}",
                name = meta.first,
                shortCode = "OLL $num",
                groupTitle = "Step 2 — Cross Cases",
                alg = o.alg,
                cue = o.recognitionCue,
                note = "Once the yellow cross is formed, orient all remaining corners with ${meta.first}. ${o.ergonomicNote}",
                difficulty = o.difficulty,
            )
        }

        return TrainerCollectionSpec(
            id = TrainerCollectionId.TWO_LOOK_OLL,
            title = "2-Look OLL",
            shortDescription = "Two-step orientation",
            fullDescription = "Learn all 10 reduced 2-Look OLL cases in two clear steps: build the yellow cross (3 cases), then orient the corners (7 cases).",
            isCompleteStandardSet = true,
            groups = listOf(
                TrainerCaseGroup(
                    title = "Step 1 — Make the Cross",
                    description = "Orient the 4 top edges into a yellow cross.",
                    cases = step1,
                ),
                TrainerCaseGroup(
                    title = "Step 2 — Cross Cases",
                    description = "Orient all 4 top corners without breaking the cross or F2L.",
                    cases = step2,
                ),
            ),
        )
    }

    private fun buildTwoLookPllCollection(): TrainerCollectionSpec {
        val byCode = VerifiedCubingRegistry.pllCases.associateBy { it.code }
        fun pick(codes: List<String>, groupTitle: String): List<TrainerAlgorithmCase> =
            codes.mapNotNull { code ->
                val p = byCode[code] ?: return@mapNotNull null
                TrainerAlgorithmCase(
                    id = "2look_${p.id}",
                    collectionId = TrainerCollectionId.TWO_LOOK_PLL,
                    groupTitle = groupTitle,
                    name = "${p.code} Perm · ${p.name}",
                    shortCode = p.code,
                    alg = p.alg,
                    moveCount = mc(p.alg),
                    difficulty = p.difficulty,
                    description = p.twoLookRole ?: "Reduced 2-Look PLL step.",
                    introduction = "Part of the 6-case 2-Look PLL sequence. ${p.ergonomicNote}",
                    recognitionCue = p.recognitionCue,
                    verificationGoal = TrainerVerificationGoal.SOLVED_UP_TO_AUF,
                    cubeSize = 3,
                )
            }

        return TrainerCollectionSpec(
            id = TrainerCollectionId.TWO_LOOK_PLL,
            title = "2-Look PLL",
            shortDescription = "Two-step permutation",
            fullDescription = "Solve every PLL in just 2 looks with 6 essential algorithms: permute corners first (T, Y), then edges (Ua, Ub, H, Z).",
            isCompleteStandardSet = true,
            groups = listOf(
                TrainerCaseGroup(
                    title = "Step 1 — Corner Permutation",
                    description = "Solve adjacent corner swaps (T) or diagonal corner swaps (Y).",
                    cases = pick(listOf("T", "Y"), "Step 1 — Corner Permutation"),
                ),
                TrainerCaseGroup(
                    title = "Step 2 — Edge Permutation",
                    description = "Cycle or swap the final 4 top-layer edges.",
                    cases = pick(listOf("Ua", "Ub", "H", "Z"), "Step 2 — Edge Permutation"),
                ),
            ),
        )
    }

    private fun buildF2lCollection(): TrainerCollectionSpec {
        val cases = VerifiedCubingRegistry.f2lCases.map { f ->
            TrainerAlgorithmCase(
                id = f.id,
                collectionId = TrainerCollectionId.F2L,
                groupTitle = f.category,
                name = f.name,
                shortCode = f.category.take(4).uppercase(),
                alg = f.alg,
                moveCount = mc(f.alg),
                difficulty = f.difficulty,
                description = f.explanation,
                introduction = "First Two Layers pairs a white corner with its matching middle-layer edge and inserts both together into the slot.",
                recognitionCue = f.recognitionCue,
                verificationGoal = TrainerVerificationGoal.F2L_SOLVED,
                cubeSize = 3,
                explicitSetupMoves = f.setupNotation,
            )
        }
        val groups = cases.groupBy { it.groupTitle }.map { (title, list) ->
            TrainerCaseGroup(title = title, description = "Verified intuitive & algorithmic F2L inserts.", cases = list)
        }
        return TrainerCollectionSpec(
            id = TrainerCollectionId.F2L,
            title = "F2L",
            shortDescription = "Core first-two-layers set",
            fullDescription = "Verified core subset of intuitive and algorithmic F2L pair constructions (labeled honestly as a core learning set rather than all 41 cases).",
            isCompleteStandardSet = false,
            groups = groups,
        )
    }

    private fun buildCrossCollection(): TrainerCollectionSpec {
        val crossCases = listOf(
            TrainerAlgorithmCase(
                id = "cross_direct_f2",
                collectionId = TrainerCollectionId.CROSS,
                groupTitle = "Direct Inserts",
                name = "Single Top-Aligned Edge",
                shortCode = "C1",
                alg = "F2",
                moveCount = mc("F2"),
                difficulty = "Easy",
                description = "A white edge on U already matches the front center; drop it straight down with F2.",
                introduction = "Before rotating or disturbing solved edges, always check for white edges sitting on top above their matching center.",
                recognitionCue = "White sticker on U, front color matches F center.",
                verificationGoal = TrainerVerificationGoal.CROSS_SOLVED,
                explicitSetupMoves = "F2",
            ),
            TrainerAlgorithmCase(
                id = "cross_offset_r",
                collectionId = TrainerCollectionId.CROSS,
                groupTitle = "Direct Inserts",
                name = "Flipped Front Edge Insert",
                shortCode = "C2",
                alg = "U' R' F R",
                moveCount = mc("U' R' F R"),
                difficulty = "Easy",
                description = "Insert a white edge whose white sticker faces sideways instead of up.",
                introduction = "Use a quick 4-move side insert to preserve adjacent solved cross edges.",
                recognitionCue = "White sticker on F face at UF position.",
                verificationGoal = TrainerVerificationGoal.CROSS_SOLVED,
                explicitSetupMoves = "R' F' R U",
            ),
            TrainerAlgorithmCase(
                id = "cross_offset_d",
                collectionId = TrainerCollectionId.CROSS,
                groupTitle = "Alignment",
                name = "Relative Cross Alignment",
                shortCode = "C3",
                alg = "R' F R D'",
                moveCount = mc("R' F R D'"),
                difficulty = "Intermediate",
                description = "Place edges relative to each other and finish with a single D turn.",
                introduction = "Plan the final D offset in inspection to save moves.",
                recognitionCue = "Multiple white edges solved relative to each other but rotated by D.",
                verificationGoal = TrainerVerificationGoal.CROSS_SOLVED,
                explicitSetupMoves = "D R' F' R",
            ),
        )
        return TrainerCollectionSpec(
            id = TrainerCollectionId.CROSS,
            title = "Cross",
            shortDescription = "White cross techniques",
            fullDescription = "Core cross edge-insertion and alignment techniques demonstrating direct drops, flips, and D-layer offsets.",
            isCompleteStandardSet = false,
            groups = listOf(
                TrainerCaseGroup("Direct Inserts", "Drop aligned and flipped edges into the bottom cross.", crossCases.take(2)),
                TrainerCaseGroup("Alignment", "Align relative cross edges with D turns.", crossCases.drop(2)),
            ),
        )
    }

    private fun buildTriggersCollection(): TrainerCollectionSpec {
        val list = VerifiedCubingRegistry.triggers.map { t ->
            TrainerAlgorithmCase(
                id = t.id,
                collectionId = TrainerCollectionId.TRIGGERS,
                groupTitle = t.classification,
                name = t.name,
                shortCode = "TRG",
                alg = t.alg,
                moveCount = mc(t.alg),
                difficulty = if (t.preservesF2l) "Core" else "Intermediate",
                description = t.purpose,
                introduction = "${t.explanation}",
                recognitionCue = t.recognitionCue,
                verificationGoal = TrainerVerificationGoal.DEMO_ONLY,
                explicitSetupMoves = t.setupNotation,
            )
        }
        val groups = list.groupBy { it.groupTitle }.map { (title, items) ->
            TrainerCaseGroup(title = title, description = "High-frequency fingertrick sub-sequences.", cases = items)
        }
        return TrainerCollectionSpec(
            id = TrainerCollectionId.TRIGGERS,
            title = "Triggers",
            shortDescription = "17 fingertrick building blocks",
            fullDescription = "Essential building blocks like Sexy Move, Sledgehammer, Hedgeslammer, and Sunes used across OLL, PLL, and F2L.",
            isCompleteStandardSet = true,
            groups = groups,
        )
    }

    private fun buildRouxCollection(): TrainerCollectionSpec {
        val list = VerifiedCubingRegistry.rouxCases.map { r ->
            TrainerAlgorithmCase(
                id = r.id,
                collectionId = TrainerCollectionId.ROUX_CMLL,
                groupTitle = r.stageTag,
                name = r.name,
                shortCode = "ROUX",
                alg = r.alg,
                moveCount = mc(r.alg),
                difficulty = r.difficulty,
                description = r.purpose,
                introduction = r.explanation,
                recognitionCue = r.recognitionCue,
                verificationGoal = TrainerVerificationGoal.DEMO_ONLY,
                explicitSetupMoves = r.setupNotation,
            )
        }
        val groups = list.groupBy { it.groupTitle }.map { (title, items) ->
            TrainerCaseGroup(title = title, description = "Verified Roux subset algorithms.", cases = items)
        }
        return TrainerCollectionSpec(
            id = TrainerCollectionId.ROUX_CMLL,
            title = "Roux (CMLL & LSE)",
            shortDescription = "Core Roux algorithms",
            fullDescription = "Verified core Roux subset covering key CMLL and Last Six Edges (LSE) cases.",
            isCompleteStandardSet = false,
            groups = groups,
        )
    }

    private fun buildOrtegaCollection(): TrainerCollectionSpec {
        val list = VerifiedCubingRegistry.ortega2x2Cases.map { o ->
            TrainerAlgorithmCase(
                id = o.id,
                collectionId = TrainerCollectionId.ORTEGA_2X2,
                groupTitle = o.stageTag,
                name = o.name,
                shortCode = "2×2",
                alg = o.alg,
                moveCount = mc(o.alg),
                difficulty = o.difficulty,
                description = o.purpose,
                introduction = o.explanation,
                recognitionCue = o.recognitionCue,
                verificationGoal = TrainerVerificationGoal.DEMO_ONLY,
                cubeSize = 2,
                explicitSetupMoves = o.setupNotation,
            )
        }
        val groups = list.groupBy { it.groupTitle }.map { (title, items) ->
            TrainerCaseGroup(title = title, description = "Verified 2×2 Ortega subset algorithms.", cases = items)
        }
        return TrainerCollectionSpec(
            id = TrainerCollectionId.ORTEGA_2X2,
            title = "Ortega (2×2)",
            shortDescription = "Core 2×2 PBL/OLL set",
            fullDescription = "Verified core subset for solving 2×2 cubes using the Ortega method.",
            isCompleteStandardSet = false,
            cubeSize = 2,
            groups = groups,
        )
    }

    val collections: List<TrainerCollectionSpec> by lazy {
        listOf(
            buildPllCollection(),
            buildOllCollection(),
            buildTwoLookOllCollection(),
            buildTwoLookPllCollection(),
            buildF2lCollection(),
            buildCrossCollection(),
            buildTriggersCollection(),
            buildRouxCollection(),
            buildOrtegaCollection(),
        )
    }

    fun findCollection(id: TrainerCollectionId): TrainerCollectionSpec =
        collections.first { it.id == id }

    fun findAlgorithmById(id: String): TrainerAlgorithmCase? =
        collections.asSequence().flatMap { it.allCases.asSequence() }.firstOrNull { it.id == id }

    // ==================== 5 INDEPENDENT METHODS ====================

    val methods: List<TrainerMethodSpec> by lazy {
        listOf(
            TrainerMethodSpec(
                id = TrainerMethodId.BM,
                introduction = "The most approachable layer-by-layer path to solve any 3×3 cube from start to finish.",
                description = "Learn step by step with minimal memorization: Daisy, White Cross, First Layer, Middle Layer, and Last Layer.",
                stages = listOf(
                    TrainerMethodStage("bm_1_daisy", TrainerMethodId.BM, 1, "Daisy", "Bring four white edges around the yellow center.", "Spot white edges and move them beside the yellow U center.", "Removes color-matching stress so you learn how edges travel.", "Turn outer faces to lift white edges to U around yellow without knocking down solved petals.", "R U R'", "R U' R'"),
                    TrainerMethodStage("bm_2_cross", TrainerMethodId.BM, 2, "White Cross", "Match each white edge's side color and drop it down.", "Align the side sticker with its center, then turn that face 180°.", "Forms the foundation for the entire first two layers.", "Turn U until the front sticker matches the center, then apply F2.", "F2", "F2", linkedCollectionId = TrainerCollectionId.CROSS),
                    TrainerMethodStage("bm_3_fl_corners", TrainerMethodId.BM, 3, "First Layer Corners", "Insert white corners between matching centers.", "Use Sexy Move (R U R' U') to orient and seat corners.", "Completes the bottom white face and all first-layer side colors.", "Place the corner above its slot and repeat R U R' U' until white faces D.", "R U R' U'", "U R U' R'"),
                    TrainerMethodStage("bm_4_middle", TrainerMethodId.BM, 4, "Middle Layer Edges", "Insert non-yellow edges into the middle band.", "Move away from target, insert with trigger, then re-insert the corner.", "Solves the first two layers cleanly.", "Align edge with front center, turn U away, do right/left insert.", "U R U' R' U' F' U F", "F' U' F U R U R' U'"),
                    TrainerMethodStage("bm_5_ll", TrainerMethodId.BM, 5, "Last Layer", "Form yellow cross, align edges, position and orient corners.", "Apply F (R U R' U') F' for cross, then Sune and corner twist.", "Finishes the solved 3×3 cube cleanly.", "Work step by step: Cross -> Edges -> Corner position -> Final twist.", "F R U R' U' F'", "F U R U' R' F'", linkedCollectionId = TrainerCollectionId.TWO_LOOK_OLL),
                ),
            ),
            TrainerMethodSpec(
                id = TrainerMethodId.ADV_BM,
                introduction = "Bridge the gap from Beginner Method to CFOP without jumping straight into 78 algorithms.",
                description = "Eliminates the Daisy, improves efficiency with intuitive inserts, and prepares you for 2-Look last layer.",
                stages = listOf(
                    TrainerMethodStage("adv_bm_1_cross", TrainerMethodId.ADV_BM, 1, "Direct Cross", "Solve the white cross directly on bottom without the Daisy.", "Insert white edges relative to each other using F2, R', and D.", "Cuts 6–10 wasted moves right at the start of every solve.", "Keep yellow on top and insert directly into D.", "U' R' F R", "R' F' R U", linkedCollectionId = TrainerCollectionId.CROSS),
                    TrainerMethodStage("adv_bm_2_first_layer", TrainerMethodId.ADV_BM, 2, "Efficient First Layer", "Insert corners in 3 moves instead of repeating Sexy Move.", "Use R U R', U' R' U R, or R U2 R' U' R U R'.", "Reduces rotation count and builds F2L instincts.", "Match the top color and drop the corner directly into the slot.", "R U R'", "R U' R'"),
                    TrainerMethodStage("adv_bm_3_middle_triggers", TrainerMethodId.ADV_BM, 3, "Faster Middle Layer", "Use mirrored left/right triggers with zero wasted turns.", "Execute both right-hand and left-hand inserts cleanly.", "Smooths your transition to paired F2L.", "Recognize edge direction immediately and trigger.", "U R U' R' U' F' U F", "F' U' F U R U R' U'", linkedCollectionId = TrainerCollectionId.TRIGGERS),
                    TrainerMethodStage("adv_bm_4_2look_prep", TrainerMethodId.ADV_BM, 4, "2-Look Last Layer Intro", "Learn Sune, T-Perm, and U-Perms for a faster finish.", "Replace slow beginner corner/edge repeats with real algs.", "Easily drops solve times under 45 seconds.", "Build yellow cross, run Sune/Anti-Sune, finish with T/U perm.", "R U R' U R U2 R'", "R U2 R' U' R U' R'", linkedCollectionId = TrainerCollectionId.TWO_LOOK_PLL),
                ),
            ),
            TrainerMethodSpec(
                id = TrainerMethodId.CFOP,
                introduction = "The world's most widely used speedcubing method: Cross, F2L, 2-Look OLL, and 2-Look PLL.",
                description = "Structured for consistent progression from ~60 seconds down to sub-20 seconds.",
                stages = listOf(
                    TrainerMethodStage("cfop_1_cross", TrainerMethodId.CFOP, 1, "Cross", "Solve all 4 white edges on D in 8 moves or fewer.", "Plan the cross during 15-second inspection.", "A fast cross leads smoothly into your first F2L pair.", "Hold white on bottom and track all 4 cross pieces.", "U' R' F R D'", "D R' F' R U", linkedCollectionId = TrainerCollectionId.CROSS),
                    TrainerMethodStage("cfop_2_f2l", TrainerMethodId.CFOP, 2, "F2L (Intuitive)", "Pair each white corner with its middle edge and insert together.", "Solve 4 slots cleanly instead of 8 separate pieces.", "Biggest time saver on the entire 3×3 cube.", "Separate stuck pieces, hide one if needed, pair, and insert.", "U R U' R'", "R U R' U'", linkedCollectionId = TrainerCollectionId.F2L),
                    TrainerMethodStage("cfop_3_oll", TrainerMethodId.CFOP, 3, "2-Look OLL", "Orient all 9 yellow stickers in at most 2 algorithms.", "Step 1 makes the yellow cross (3 cases). Step 2 orients corners (7 cases).", "Only 10 total algorithms instead of 57.", "Recognize the cross pattern first, then corner orientation.", "R U R' U R U2 R'", "R U2 R' U' R U' R'", linkedCollectionId = TrainerCollectionId.TWO_LOOK_OLL),
                    TrainerMethodStage("cfop_4_pll", TrainerMethodId.CFOP, 4, "2-Look PLL", "Permute the last layer in at most 2 algorithms.", "Swap corners first (T or Y), then cycle edges (Ua, Ub, H, Z).", "Only 6 total algorithms to finish every solve.", "Spot headlights for corners, then recognize the edge cycle.", "R U R' U' R' F R2 U' R' U' R U R' F'", "F R U' R' U R U R2 F' R U R U' R'", linkedCollectionId = TrainerCollectionId.TWO_LOOK_PLL),
                ),
            ),
            TrainerMethodSpec(
                id = TrainerMethodId.ADV_CFOP,
                introduction = "Full competitive CFOP designed for sub-15 and sub-10 speedcubers.",
                description = "Upgrades every stage: planned crosses, rotationless F2L, full 57 OLL, and full 21 PLL.",
                stages = listOf(
                    TrainerMethodStage("adv_cfop_1_cross", TrainerMethodId.ADV_CFOP, 1, "Advanced Cross", "Plan the full cross plus track your first F2L corner.", "Solve cross without pauses and minimize cube rotations.", "Saves 1–2 full seconds of cross-to-F2L transition.", "Trace edge destinations mentally during inspection.", "R' F R D'", "D R' F' R", linkedCollectionId = TrainerCollectionId.CROSS),
                    TrainerMethodStage("adv_cfop_2_f2l", TrainerMethodId.ADV_CFOP, 2, "Advanced F2L", "Back-slot inserts, keyhole, and rotationless lookahead.", "Keep your eyes on the next pair while executing the current one.", "Eliminates pauses between all four F2L slots.", "Insert into back slots first to keep front slots open for lookahead.", "U' F' U F", "F' U' F U", linkedCollectionId = TrainerCollectionId.F2L),
                    TrainerMethodStage("adv_cfop_3_oll", TrainerMethodId.ADV_CFOP, 3, "Full OLL (57)", "Orient the entire last layer in a single look.", "Eliminates the extra cross step from 2-Look OLL.", "Saves ~1–1.5 seconds every solve.", "Learn by shape family (Dots, Squares, Lines, L-shapes, C-shapes).", "F R U R' U' F'", "F U R U' R' F'", linkedCollectionId = TrainerCollectionId.OLL),
                    TrainerMethodStage("adv_cfop_4_pll", TrainerMethodId.ADV_CFOP, 4, "Full PLL (21)", "Permute the entire last layer in a single algorithm.", "Recognize all 21 cases from two sides when possible.", "Completes your last layer in one fluid burst.", "Group practice by Edge, Adjacent, Diagonal, and Corner families.", "M2 U M2 U2 M2 U M2", "M2 U M2 U2 M2 U M2", linkedCollectionId = TrainerCollectionId.PLL),
                ),
            ),
            TrainerMethodSpec(
                id = TrainerMethodId.ROUX,
                introduction = "An intuitive, low-movecount block-building method famous for efficient <M, U> endings.",
                description = "Builds two 1×2×3 blocks on Left and Right, solves corners with CMLL, and finishes with Last Six Edges.",
                stages = listOf(
                    TrainerMethodStage("roux_1_fb", TrainerMethodId.ROUX, 1, "First Block", "Build a 1×2×3 block on the Left face.", "Combine one edge and two pairs freely with no cross restriction.", "Highly efficient — often solved in 6–9 moves.", "Plan as much of the Left block as possible in inspection.", "L' U' L", "L' U L"),
                    TrainerMethodStage("roux_2_sb", TrainerMethodId.ROUX, 2, "Second Block", "Build the opposite 1×2×3 block on the Right face.", "Use <R, r, U, M> moves without breaking the First Block.", "Sets up the entire last layer using the open M-slice.", "Insert DR edge, then build both front and back R pairs.", "R U R'", "R U' R'"),
                    TrainerMethodStage("roux_3_cmll", TrainerMethodId.ROUX, 3, "CMLL", "Orient and permute the 4 top corners ignoring the M-slice.", "Because M and U are open, corner algs can be super short.", "Leaves only 6 edges to solve.", "Recognize corner orientation and swap pattern.", "R U R' U R U2 R'", "R U2 R' U' R U' R'", linkedCollectionId = TrainerCollectionId.ROUX_CMLL),
                    TrainerMethodStage("roux_4_lse", TrainerMethodId.ROUX, 4, "LSE (Last Six Edges)", "Orient all 6 edges, solve UL/UR, then finish the M-slice.", "Solved almost entirely with ultra-fast M and U flicks.", "Lowest movecount finish in 3×3 speedcubing.", "Use M' U M triggers to orient bad edges, then solve UL/UR.", "M' U M", "M' U' M", linkedCollectionId = TrainerCollectionId.ROUX_CMLL),
                ),
            ),
        )
    }

    fun findMethod(id: TrainerMethodId): TrainerMethodSpec =
        methods.first { it.id == id }

    // ==================== INDEPENDENT NOTATIONS ====================

    val notations: List<TrainerNotationEntry> by lazy {
        listOf(
            // Face turns
            TrainerNotationEntry("U", "Up Face", TrainerNotationCategory.FACE_TURNS, "Turn the top layer 90° clockwise.", "Looking down from above U (yellow), rotate the top slice clockwise.", "U", "Used in almost every trigger and algorithm (e.g., Sune).", listOf("oll_27", "pll_ua")),
            TrainerNotationEntry("D", "Down Face", TrainerNotationCategory.FACE_TURNS, "Turn the bottom layer 90° clockwise.", "Looking up from beneath D (white), rotate the bottom slice clockwise.", "D", "Used for cross alignment and corner cycles like A-Perm.", listOf("pll_aa")),
            TrainerNotationEntry("L", "Left Face", TrainerNotationCategory.FACE_TURNS, "Turn the left layer 90° clockwise.", "Looking at L (orange) from the left side, rotate clockwise (front moves down).", "L", "Used in left-hand inserts and A/J perms.", listOf("pll_aa", "pll_ab")),
            TrainerNotationEntry("R", "Right Face", TrainerNotationCategory.FACE_TURNS, "Turn the right layer 90° clockwise.", "Looking at R (red) from the right side, rotate clockwise (front moves up).", "R", "Most common face turn in right-dominant speedcubing.", listOf("oll_27", "pll_t")),
            TrainerNotationEntry("F", "Front Face", TrainerNotationCategory.FACE_TURNS, "Turn the front layer 90° clockwise.", "Looking straight at F (green), rotate the front face clockwise.", "F", "Starts Sledgehammer, T-Perm, and 2-Look Line EO.", listOf("2look_oll_line", "pll_t")),
            TrainerNotationEntry("B", "Back Face", TrainerNotationCategory.FACE_TURNS, "Turn the back layer 90° clockwise.", "Looking directly at B (blue) from behind, rotate clockwise.", "B", "Rare in speedsolving algs but common in scrambles.", emptyList()),
            // Modifiers
            TrainerNotationEntry("'", "Prime (Counterclockwise)", TrainerNotationCategory.MODIFIERS, "Reverses any move 90° counterclockwise.", "Adding ' (prime) turns the face opposite to clockwise.", "R'", "Example: R' pulls the right front column back down.", listOf("oll_26")),
            TrainerNotationEntry("2", "Double Turn (180°)", TrainerNotationCategory.MODIFIERS, "Turns the layer a full half-turn (180°).", "Clockwise and counterclockwise reach the same final position.", "U2", "Example: M2 and U2 power H-Perm and Z-Perm.", listOf("pll_h", "pll_z")),
            // Wide moves
            TrainerNotationEntry("u", "Wide Up (Uw)", TrainerNotationCategory.WIDE_MOVES, "Turn U and E layers together clockwise.", "Grabs the top two layers and rotates like U.", "u", "Common in advanced PLL and OLL ergonomics.", emptyList()),
            TrainerNotationEntry("d", "Wide Down (Dw)", TrainerNotationCategory.WIDE_MOVES, "Turn D and E layers together clockwise.", "Rotates the bottom two layers like D.", "d", "Useful in F2L keyhole and ZBLL.", emptyList()),
            TrainerNotationEntry("l", "Wide Left (Lw)", TrainerNotationCategory.WIDE_MOVES, "Turn L and M layers together clockwise.", "Rotates the left two layers like L.", "l", "Used in mirror wide OLL cases.", listOf("oll_4")),
            TrainerNotationEntry("r", "Wide Right (Rw)", TrainerNotationCategory.WIDE_MOVES, "Turn R and M layers together clockwise.", "Rotates the right two layers like R.", "r", "Very common in OLL (e.g., r U R' U' r' F R F').", listOf("oll_2")),
            TrainerNotationEntry("f", "Wide Front (Fw)", TrainerNotationCategory.WIDE_MOVES, "Turn F and S layers together clockwise.", "Rotates the front two layers like F.", "f", "Used in 2-Look L-Shape EO (f R U R' U' f').", listOf("2look_oll_lshape")),
            TrainerNotationEntry("b", "Wide Back (Bw)", TrainerNotationCategory.WIDE_MOVES, "Turn B and S layers together clockwise.", "Rotates the back two layers like B.", "b", "Occasionally used in commutators and big cubes.", emptyList()),
            // Slice moves
            TrainerNotationEntry("M", "Middle Slice", TrainerNotationCategory.SLICE_MOVES, "Turn the middle slice in the same direction as L.", "Located between L and R; M moves front stickers downward (M' moves up).", "M", "Core move in Roux LSE, H-Perm, Z-Perm, and U-Perms.", listOf("pll_h", "pll_z", "pll_ua")),
            TrainerNotationEntry("E", "Equatorial Slice", TrainerNotationCategory.SLICE_MOVES, "Turn the horizontal middle slice like D.", "Located between U and D; follows the D-face clockwise direction.", "E", "Used in commutators and center swaps.", emptyList()),
            TrainerNotationEntry("S", "Standing Slice", TrainerNotationCategory.SLICE_MOVES, "Turn the middle slice between F and B like F.", "Follows the clockwise direction of the Front face.", "S", "Used in advanced S-slice PLLs and OLLs.", emptyList()),
            // Cube rotations
            TrainerNotationEntry("x", "x Rotation", TrainerNotationCategory.ROTATIONS, "Rotate the entire cube like an R turn.", "Brings F to U and D to F without turning any layer.", "x", "Used in A-Perm and J-Perm ergonomics.", listOf("pll_aa", "pll_ja")),
            TrainerNotationEntry("y", "y Rotation", TrainerNotationCategory.ROTATIONS, "Rotate the entire cube like a U turn.", "Spins the cube horizontally to face a new side.", "y", "Used between F2L slots to inspect back faces.", emptyList()),
            TrainerNotationEntry("z", "z Rotation", TrainerNotationCategory.ROTATIONS, "Rotate the entire cube like an F turn.", "Tilts the whole cube sideways around the front-back axis.", "z", "Used to reorient between colors.", emptyList()),
        )
    }

    fun findNotation(symbol: String): TrainerNotationEntry? =
        notations.firstOrNull { it.symbol == symbol }
}
