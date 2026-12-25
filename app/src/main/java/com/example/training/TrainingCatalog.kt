package com.example.training

import com.example.cubingdata.VerifiedCubingRegistry
import com.example.cubingdata.VerifiedOllCase
import com.example.cubingdata.VerifiedPllCase
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.MethodBookCatalog
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult

object TrainingCatalog {

    val f2lCases: List<F2lTrainingCase> = listOf(
        F2lTrainingCase(
            id = "f2l_fr_3move",
            name = "F2L 01 · 3-Move Right Slot Drop",
            slotLabel = "Front-Right",
            difficulty = "Starter",
            setupNotation = "z2 R U' R'",
            solutionNotation = "R U R'",
            recognitionCue = "Corner + edge are already paired in U or staged so opening R immediately connects and drops them on U.",
            whyItWorks = "Opening the empty Right slot picks up the staged corner-edge line cleanly and closes R' before touching the other 3 slots.",
            slotVariations = listOf("Mirrored Left: L' U' L", "Offset AUF: U before R U R'"),
            progressiveHints = listOf(
                "Look at the Front-Right column—it is the only unsolved F2L slot.",
                "Notice turning R lifts the empty slot to catch the top pair.",
                "Execute R U R' to connect and seat the Front-Right pair.",
            ),
            recognitionDistractors = listOf(
                "F2L 08 · Split Connected Bad Pair (FR)",
                "F2L 05 · White-Up Corner Over Edge (FR)",
                "F2L 02 · 3-Move Left Slot Drop",
            ),
            movePadTokens = listOf("R", "R'", "U", "U'", "U2", "L", "L'", "F", "F'"),
        ),
        F2lTrainingCase(
            id = "f2l_fl_3move",
            name = "F2L 02 · 3-Move Left Slot Drop",
            slotLabel = "Front-Left",
            difficulty = "Starter",
            setupNotation = "z2 L' U L",
            solutionNotation = "L' U' L",
            recognitionCue = "Front-Left slot is open while the corner+edge pair aligns symmetrically on the Left side.",
            whyItWorks = "Mirror of the basic Right insert: opening Left downward-outward with L' catches the pair on U' and seats it via L.",
            slotVariations = listOf("Mirrored Right: R U R'", "AUF entry with U/U2"),
            progressiveHints = listOf(
                "Identify which F2L slot is empty—it sits on Front-Left.",
                "Rotate L' to open the Left column without touching Back-Left.",
                "Execute L' U' L.",
            ),
            recognitionDistractors = listOf(
                "F2L 01 · 3-Move Right Slot Drop",
                "F2L 06 · Front-Slot Hedge Insert",
                "F2L 07 · Split Connected Bad Pair (FL)",
            ),
            movePadTokens = listOf("L", "L'", "U", "U'", "U2", "R", "R'", "F", "F'"),
        ),
        F2lTrainingCase(
            id = "f2l_fr_insert",
            name = "F2L 03 · Standard FR Trigger Pair",
            slotLabel = "Front-Right",
            difficulty = "Starter",
            setupNotation = "z2 R U R' U'",
            solutionNotation = "U R U' R'",
            recognitionCue = "Separated corner and edge on U with White facing Front/Right; opposite top colors prepare an instant join.",
            whyItWorks = "U stages the pair over the back/top entry, R lifts the edge and corner into a 1×1×2 block, and U' R' seats both.",
            slotVariations = listOf("Mirrored Left: U' L' U L", "Reverse setup from Back-Right"),
            progressiveHints = listOf(
                "Only the Front-Right slot needs fixing—protect the other 3 solved pairs.",
                "Turn U first so opening R joins the corner and edge together.",
                "Execute U R U' R'.",
            ),
            recognitionDistractors = listOf(
                "F2L 05 · White-Up Corner Over Edge (FR)",
                "F2L 04 · Standard FL Trigger Pair",
                "F2L 08 · Split Connected Bad Pair (FR)",
            ),
            movePadTokens = listOf("U", "U'", "U2", "R", "R'", "L", "L'", "F", "F'"),
        ),
        F2lTrainingCase(
            id = "f2l_fl_insert",
            name = "F2L 04 · Standard FL Trigger Pair",
            slotLabel = "Front-Left",
            difficulty = "Starter",
            setupNotation = "z2 L' U' L U",
            solutionNotation = "U' L' U L",
            recognitionCue = "Separated corner and edge on U above Front-Left with matching/opposite top face clues.",
            whyItWorks = "Mirrored Left-hand sexy trigger inverse: U' aligns the entry, L' U pairs them, and L drops the 1×1×2 block cleanly.",
            slotVariations = listOf("Mirrored Right: U R U' R'"),
            progressiveHints = listOf(
                "Focus on the Front-Left corner and edge sitting on Top.",
                "Start with U' before opening Left with L'.",
                "Execute U' L' U L.",
            ),
            recognitionDistractors = listOf(
                "F2L 03 · Standard FR Trigger Pair",
                "F2L 02 · 3-Move Left Slot Drop",
                "F2L 07 · Split Connected Bad Pair (FL)",
            ),
            movePadTokens = listOf("U", "U'", "U2", "L", "L'", "R", "R'", "F", "F'"),
        ),
        F2lTrainingCase(
            id = "f2l_fr_corner_up",
            name = "F2L 05 · White-Up Corner Over Edge (FR)",
            slotLabel = "Front-Right",
            difficulty = "Intermediate",
            setupNotation = "z2 R U' R' U R U R' U2",
            solutionNotation = "U2 R U' R' U' R U R'",
            recognitionCue = "Cross color (White) faces straight UP on the F2L corner while its partner edge sits in U.",
            whyItWorks = "Because White points straight up, you must first tilt the corner onto a side face while orbiting the edge behind it, then insert.",
            slotVariations = listOf("Direct orientation via R U2 R'", "Mirrored Left-slot White-Up"),
            progressiveHints = listOf(
                "Notice the White sticker on the corner faces straight Up—it cannot pair until tilted sideways.",
                "Align U2 first so turning R drops and rotates the corner while preserving the edge.",
                "Execute U2 R U' R' U' R U R'.",
            ),
            recognitionDistractors = listOf(
                "F2L 01 · 3-Move Right Slot Drop",
                "F2L 06 · Front-Slot Hedge Insert",
                "F2L 08 · Split Connected Bad Pair (FR)",
            ),
            movePadTokens = listOf("U", "U'", "U2", "R", "R'", "F", "F'", "L", "L'"),
        ),
        F2lTrainingCase(
            id = "f2l_fr_hedge",
            name = "F2L 06 · Front-Slot Hedge Insert",
            slotLabel = "Front-Right",
            difficulty = "Intermediate",
            setupNotation = "z2 F' U F",
            solutionNotation = "F' U' F",
            recognitionCue = "Joined/paired FR pieces sit rotated on the Front plane—inserting via F' avoids an entire y cube rotation.",
            whyItWorks = "Turning F' opens the same Front-Right corner slot from the Front face, preserving all Back/Left F2L pairs without regripping.",
            slotVariations = listOf("Alternative with rotation: y' R' U' R", "Mirrored Left: F U F'"),
            progressiveHints = listOf(
                "All 3 other F2L pairs are solved; only Front-Right needs inserting.",
                "Instead of rotating the cube, notice how F' opens the Front-Right column.",
                "Execute F' U' F.",
            ),
            recognitionDistractors = listOf(
                "F2L 01 · 3-Move Right Slot Drop",
                "F2L 03 · Standard FR Trigger Pair",
                "F2L 07 · Split Connected Bad Pair (FL)",
            ),
            movePadTokens = listOf("F", "F'", "U", "U'", "U2", "R", "R'", "L", "L'"),
        ),
        F2lTrainingCase(
            id = "f2l_fl_split",
            name = "F2L 07 · Split Connected Bad Pair (FL)",
            slotLabel = "Front-Left",
            difficulty = "Intermediate",
            setupNotation = "z2 L' U L U' L' U2 L",
            solutionNotation = "L' U2 L U L' U' L",
            recognitionCue = "Corner and edge touch in the top layer with mismatched side colors above Front-Left.",
            whyItWorks = "Hide the corner in the Left slice (L'), swing the partner edge away across U2, restore L cleanly separated, and insert.",
            slotVariations = listOf("Mirrored Right: R U2 R' U' R U R'"),
            progressiveHints = listOf(
                "Do not insert yet—the touching corner and edge are mismatched.",
                "Hide the corner on Left (L'), spin U2, and lift L back up to separate them.",
                "Execute L' U2 L U L' U' L.",
            ),
            recognitionDistractors = listOf(
                "F2L 04 · Standard FL Trigger Pair",
                "F2L 02 · 3-Move Left Slot Drop",
                "F2L 08 · Split Connected Bad Pair (FR)",
            ),
            movePadTokens = listOf("L", "L'", "U", "U'", "U2", "R", "R'", "F", "F'"),
        ),
        F2lTrainingCase(
            id = "f2l_fr_split",
            name = "F2L 08 · Split Connected Bad Pair (FR)",
            slotLabel = "Front-Right",
            difficulty = "Intermediate",
            setupNotation = "z2 R U' R' U R U2 R'",
            solutionNotation = "R U2 R' U' R U R'",
            recognitionCue = "Corner and edge touch in U with mismatched side stickers on the Right side.",
            whyItWorks = "Tucks corner briefly down with R while U2 moves the edge across U, cleanly separating both into an effortless insert.",
            slotVariations = listOf("Mirrored Left: L' U2 L U L' U' L"),
            progressiveHints = listOf(
                "The corner and edge are stuck together wrongly in Top-Right.",
                "Hide the corner with R, sweep the edge 180° via U2, then return R'.",
                "Execute R U2 R' U' R U R'.",
            ),
            recognitionDistractors = listOf(
                "F2L 05 · White-Up Corner Over Edge (FR)",
                "F2L 03 · Standard FR Trigger Pair",
                "F2L 07 · Split Connected Bad Pair (FL)",
            ),
            movePadTokens = listOf("R", "R'", "U", "U'", "U2", "L", "L'", "F", "F'"),
        ),
    )

    val lastLayerCases: List<LastLayerTrainingCase> by lazy {
        val ollAll = VerifiedCubingRegistry.ollCases
        val pllAll = VerifiedCubingRegistry.pllCases

        val ollItems = ollAll.mapIndexed { idx, spec ->
            toOllTrainingCase(spec, idx, ollAll)
        }
        val pllItems = pllAll.mapIndexed { idx, spec ->
            toPllTrainingCase(spec, idx, pllAll)
        }
        ollItems + pllItems
    }

    private fun toOllTrainingCase(
        spec: VerifiedOllCase,
        index: Int,
        allOll: List<VerifiedOllCase>,
    ): LastLayerTrainingCase {
        val sameGroup = allOll.filter { it.id != spec.id && it.shapeGroup == spec.shapeGroup }
        val pool = (sameGroup + allOll.filter { it.id != spec.id }).distinctBy { it.id }
        val distractors = List(3) { offset ->
            val pick = pool[(index * 3 + offset * 7) % pool.size]
            "OLL ${pick.number} · ${pick.name}"
        }
        val pad = buildMovePadForNotation(
            notation = spec.alg,
            defaults = listOf("R", "R'", "R2", "U", "U'", "U2", "F", "F'"),
        )
        return LastLayerTrainingCase(
            id = spec.id,
            type = LastLayerCaseType.OLL,
            code = "OLL ${spec.number}",
            name = spec.name,
            groupLabel = spec.shapeGroup,
            isTwoLook = spec.isTwoLook,
            probabilityWeight = spec.symmetryWeight4ths,
            probabilityLabel = spec.probabilityLabel,
            difficulty = spec.difficulty,
            setupNotation = spec.setupNotation,
            solutionNotation = spec.alg,
            recognitionCue = spec.recognitionCue,
            ergonomicNote = spec.ergonomicNote,
            distractors = distractors,
            progressiveHints = listOf(
                "Shape group: ${spec.shapeGroup}. ${spec.recognitionCue}",
                "Ergonomic flow: ${spec.ergonomicNote}",
                "Apply ${spec.alg}",
            ),
            objective = ChallengeObjective.OLL_FULL_FACE_SOLVED,
            movePadTokens = pad,
        )
    }

    private fun toPllTrainingCase(
        spec: VerifiedPllCase,
        index: Int,
        allPll: List<VerifiedPllCase>,
    ): LastLayerTrainingCase {
        val sameGroup = allPll.filter { it.id != spec.id && it.group == spec.group }
        val pool = (sameGroup + allPll.filter { it.id != spec.id }).distinctBy { it.id }
        val distractors = List(3) { offset ->
            val pick = pool[(index * 2 + offset * 5) % pool.size]
            "${pick.code} · ${pick.name}"
        }
        val pad = buildMovePadForNotation(
            notation = spec.alg,
            defaults = listOf("R", "R'", "R2", "U", "U'", "U2", "F", "F'"),
        )
        return LastLayerTrainingCase(
            id = spec.id,
            type = LastLayerCaseType.PLL,
            code = spec.code,
            name = spec.name,
            groupLabel = spec.group,
            isTwoLook = spec.isTwoLook,
            probabilityWeight = spec.symmetryWeight72nds,
            probabilityLabel = spec.probabilityLabel,
            difficulty = spec.difficulty,
            setupNotation = spec.setupNotation,
            solutionNotation = spec.alg,
            recognitionCue = spec.recognitionCue,
            ergonomicNote = spec.ergonomicNote,
            distractors = distractors,
            progressiveHints = listOf(
                "Category: ${spec.group}. ${spec.recognitionCue}",
                "Fingertrick tip: ${spec.ergonomicNote}",
                "Apply ${spec.alg}",
            ),
            objective = ChallengeObjective.SOLVED_UP_TO_AUF,
            movePadTokens = pad,
        )
    }

    private fun buildMovePadForNotation(notation: String, defaults: List<String>): List<String> {
        val parsed = when (val res = CubeState.parseMoveSequence(notation, 3)) {
            is MoveParseResult.Valid -> res.moves.map { it.raw }
            is MoveParseResult.Invalid -> emptyList()
        }
        return (parsed + defaults).distinct().take(16)
    }

    /**
     * Chooses the next Last Layer case cleanly according to [mode], excluding hidden cases
     * unless [candidates] only contains hidden cases (e.g., when viewing Hidden tab).
     */
    fun selectNextLastLayerCase(
        candidates: List<LastLayerTrainingCase>,
        currentId: String,
        mode: TrainingPracticeMode,
        stats: Map<String, CasePracticeStat>,
        randomRoll: Int,
    ): LastLayerTrainingCase? {
        if (candidates.isEmpty()) return null
        val nonSelf = candidates.filter { it.id != currentId }.ifEmpty { candidates }
        return when (mode) {
            TrainingPracticeMode.BALANCED -> {
                val sorted = nonSelf.sortedWith(
                    compareBy<LastLayerTrainingCase>(
                        { stats[it.id]?.attempts ?: 0 },
                        { stats[it.id]?.lastPracticedMs ?: 0L },
                    ),
                )
                val minAttempts = stats[sorted.first().id]?.attempts ?: 0
                val bucket = sorted.filter { (stats[it.id]?.attempts ?: 0) == minAttempts }
                bucket[Math.floorMod(randomRoll, bucket.size)]
            }
            TrainingPracticeMode.REALISTIC -> {
                val totalWeight = nonSelf.sumOf { it.probabilityWeight.coerceAtLeast(1) }
                var pick = Math.floorMod(randomRoll, totalWeight)
                for (candidate in nonSelf) {
                    val w = candidate.probabilityWeight.coerceAtLeast(1)
                    if (pick < w) return candidate
                    pick -= w
                }
                nonSelf.first()
            }
            TrainingPracticeMode.SLOWEST -> {
                nonSelf.maxWithOrNull(
                    compareBy<LastLayerTrainingCase>(
                        { if (stats[it.id]?.status == CaseLearningStatus.NEEDS_REVIEW) 1 else 0 },
                        { stats[it.id]?.avgTotalMs ?: 12_000L },
                        { 100 - (stats[it.id]?.accuracyPct ?: 80) },
                    ),
                )
            }
        }
    }

    private val legacyCaseIdMap: Map<String, String> = mapOf(
        "oll_27_sune" to "oll_27",
        "oll_26_antisune" to "oll_26",
        "oll_21_h" to "oll_21",
        "oll_22_pi" to "oll_22",
        "oll_23_u" to "oll_23",
        "oll_24_t" to "oll_24",
        "oll_45_tbar" to "oll_45",
        "oll_44_pshape" to "oll_44",
        "exec_oll_27_sune" to "exec_oll_27",
        "exec_oll_26_antisune" to "exec_oll_26",
        "exec_oll_21_h" to "exec_oll_21",
        "exec_oll_22_pi" to "exec_oll_22",
        "exec_oll_23_u" to "exec_oll_23",
        "exec_oll_24_t" to "exec_oll_24",
        "exec_oll_45_tbar" to "exec_oll_45",
        "exec_oll_44_pshape" to "exec_oll_44",
    )

    /**
     * Safely migrates old saved Phase 6 training IDs while discarding orphaned IDs cleanly.
     * Room Timer solves remain completely untouched.
     */
    fun migrateLegacyProgressState(state: TrainingProgressState): TrainingProgressState {
        val validCaseIds = (f2lCases.map { it.id } + lastLayerCases.map { it.id }).toSet()
        val migratedStats = buildMap {
            state.caseStats.forEach { (rawId, stat) ->
                val target = legacyCaseIdMap[rawId] ?: rawId
                if (target in validCaseIds) {
                    val normalized = stat.copy(caseId = target)
                    put(target, normalized)
                }
            }
        }
        val migratedFavs = state.favoriteCaseIds.mapNotNull { id ->
            val target = legacyCaseIdMap[id] ?: id
            target.takeIf { it in validCaseIds }
        }.toSet()
        val migratedRecords = state.records.map { rec ->
            val mappedCase = rec.caseId?.let { legacyCaseIdMap[it] ?: it }
            if (mappedCase != rec.caseId) rec.copy(caseId = mappedCase) else rec
        }
        return state.copy(
            caseStats = migratedStats,
            favoriteCaseIds = migratedFavs,
            records = migratedRecords,
        )
    }

    fun builtInExecutionDrills(): List<ExecutionDrillSpec> {
        val priorityTwoLook = lastLayerCases.filter { it.isTwoLook }
        val remainingLl = lastLayerCases.filterNot { it.isTwoLook }
        val fromLastLayer = (priorityTwoLook + remainingLl).map { ll ->
            ExecutionDrillSpec(
                id = "exec_${ll.id}",
                title = "${ll.code} · ${ll.name}",
                sourceLabel = "Training ${ll.type.label}",
                cubeSize = 3,
                setupNotation = ll.setupNotation,
                targetAlgorithm = ll.solutionNotation,
                ergonomicNote = ll.ergonomicNote,
                expectedObjective = ll.objective,
            )
        }
        val llAlgNotations = fromLastLayer.map { it.targetAlgorithm }.toSet()
        val fromMethodBook = MethodBookCatalog.algorithms
            .filter { it.notation !in llAlgNotations }
            .map { alg ->
                ExecutionDrillSpec(
                    id = "exec_mb_${alg.id}",
                    title = alg.name,
                    sourceLabel = "Method Book · ${alg.stageTag}",
                    cubeSize = alg.cubeSize,
                    setupNotation = alg.setupNotation,
                    targetAlgorithm = alg.notation,
                    ergonomicNote = alg.explanation,
                    expectedObjective = alg.expectedPostObjective,
                )
            }
        return fromLastLayer + fromMethodBook
    }

    fun initialState(cubeSize: Int, setupNotation: String): CubeState =
        CubeState.solved(cubeSize).applyScramble(setupNotation)

    fun findF2lCase(id: String?): F2lTrainingCase? = f2lCases.firstOrNull { it.id == id }
    fun findLastLayerCase(id: String?): LastLayerTrainingCase? = lastLayerCases.firstOrNull { it.id == id }
}
