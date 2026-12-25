package com.example.methodbook

import com.example.cubingdata.VerifiedCubingRegistry
import com.example.timer.cube.CubeState
import java.time.LocalDate

/**
 * Unified Phase 5 Method Book catalog backed directly by VerifiedCubingRegistry and
 * modular curriculum builders (Beginner, CFOP, Roux, ZZ, Petrus & Ortega).
 */
object MethodBookCatalog {

    val orderedMethods: List<LearningMethodId> =
        LearningMethodId.entries.sortedBy { it.orderIndex }

    val lessons: List<LessonSpec> by lazy {
        BeginnerCurriculum.buildLessons() +
            CfopCurriculum.buildNormalLessons() +
            CfopCurriculum.buildAdvancedModules() +
            RouxZzOtherCurriculum.buildRouxLessons() +
            RouxZzOtherCurriculum.buildZzLessons() +
            RouxZzOtherCurriculum.buildOtherMethodsLessons()
    }

    val algorithms: List<AlgorithmEntry>
        get() = VerifiedCubingRegistry.methodBookAlgorithms

    val mixedChallenges: List<MixedChallengeSpec> = listOf(
        MixedChallengeSpec(
            id = "mix_rec_sune_vs_oll",
            title = "Identify the Last-Layer Stage",
            methodId = LearningMethodId.CFOP,
            categoryLabel = "Case Recognition",
            cubeSize = 3,
            prompt = "Inspect all sides of this 3×3 cube in 3D. What stage is this cube ready for?",
            setupNotation = "z2 R U2 R' U' R U' R'",
            isRecognitionQuiz = true,
            quizOptions = listOf(
                "Cross is incomplete on the bottom layer.",
                "F2L is completely intact, Top Cross is done, and 3 Top corners need Sune orientation (2-Look OCLL).",
                "Top face is already uniform — only PLL permutation remains.",
            ),
            correctOptionIndex = 1,
            quizExplanation = "Rotating around the 3D cube confirms F2L bottom 2 rows are solved and 4 Top cross edges match the top center, leaving Sune corner orientation!",
        ),
        MixedChallengeSpec(
            id = "mix_rec_tperm_angle",
            title = "Choose the Starting AUF for T-Perm",
            methodId = LearningMethodId.CFOP,
            categoryLabel = "Recognition & Setup",
            cubeSize = 3,
            prompt = "Inspect the 3D cube's top sides. Before executing T-Perm (which keeps Left headlights fixed), what U setup puts headlights on Left?",
            setupNotation = "z2 F R U' R' U R U R2 F' R U R U' R' U",
            isRecognitionQuiz = true,
            quizOptions = listOf(
                "Turn U' once to swing the headlights onto the Left face.",
                "Turn F2 twice.",
                "Flip the cube upside down with x2.",
            ),
            correctOptionIndex = 0,
            quizExplanation = "Headlights sit on Front after the U setup; turning U' 90° CCW swings them onto Left ready for T-Perm.",
        ),
        MixedChallengeSpec(
            id = "mix_rec_mistake_spot",
            title = "Spot the Broken ZZ Assumption",
            methodId = LearningMethodId.ZZ,
            categoryLabel = "Concept Diagnosis",
            cubeSize = 3,
            prompt = "Inspect this 3×3 after applying F. Why can't a ZZ solver finish F2L cleanly with automatic top cross using only <R, U, L> now?",
            setupNotation = "F",
            isRecognitionQuiz = true,
            quizOptions = listOf(
                "Turning F 90° toggled Edge Orientation and created 4 un-oriented (bad) edges on Front.",
                "Turning F swapped all 6 centers permanently.",
                "A 3×3 cube cannot rotate F after L.",
            ),
            correctOptionIndex = 0,
            quizExplanation = "In ZZ, any 90° turn on F or B flips edge orientation for 4 edges, breaking the EO invariant.",
        ),
        MixedChallengeSpec(
            id = "mix_apply_cross_independent",
            title = "Independent Cross Scramble Solve",
            methodId = LearningMethodId.BEGINNER_LBL,
            categoryLabel = "3D Application",
            cubeSize = 3,
            prompt = "Solve the bottom Cross cleanly so all 4 cross edges match both the bottom center and their 4 side centers.",
            setupNotation = "z2 R2 F2 U L2 D'",
            isRecognitionQuiz = false,
            objective = ChallengeObjective.BOTTOM_CROSS_SOLVED,
            progressiveHints = listOf(
                "Count how many bottom cross edges sit in the U layer versus misplaced in D.",
                "Use U to place top white cross edges above matching centers before rotating them 180° down, then align D.",
                "Reference: D L2 U' F2 R2",
            ),
            internalVerificationSequence = "D L2 U' F2 R2",
        ),
        MixedChallengeSpec(
            id = "mix_apply_f2l_independent",
            title = "Independent 2-Step F2L Finish",
            methodId = LearningMethodId.CFOP,
            categoryLabel = "3D Application",
            cubeSize = 3,
            prompt = "Finish solving the First Two Layers (F2L) cleanly from this two-piece top setup.",
            setupNotation = "z2 R U R' U'",
            isRecognitionQuiz = false,
            objective = ChallengeObjective.F2L_SOLVED,
            progressiveHints = listOf(
                "Only the Front-Right slot is missing — leave the other 3 solved F2L slots unbroken.",
                "Rotate U to stage the corner+edge so opening R joins them cleanly.",
                "Reference: U R U' R'",
            ),
            internalVerificationSequence = "U R U' R'",
        ),
        MixedChallengeSpec(
            id = "mix_apply_ortega_pbl",
            title = "2×2 Dual-Bar PBL Challenge",
            methodId = LearningMethodId.OTHER_METHODS,
            categoryLabel = "2×2 Application",
            cubeSize = 2,
            prompt = "Both 2×2 layers are solid faces, but sides need PBL. Align the bars and solve the 2×2 cube!",
            setupNotation = "z2 R2 U R2 U2 B2 U R2 U'",
            isRecognitionQuiz = false,
            objective = ChallengeObjective.SOLVED_UP_TO_AUF,
            progressiveHints = listOf(
                "Spot the single matching side bar on Top and the matching side bar on Bottom.",
                "Turn U so both bars stack cleanly on Front, then swap the back pairs with R2 and B2 half-turns.",
                "Reference: U R2 U' B2 U2 R2 U' R2",
            ),
            internalVerificationSequence = "U R2 U' B2 U2 R2 U' R2",
        ),
    )

    val achievements: List<AchievementSpec> = listOf(
        AchievementSpec(
            id = "ach_first_independent",
            title = "First Independent Solve",
            description = "Solved a Stage C challenge on your own without relying on the demonstration.",
            criterionLabel = "Complete 1+ Independent Challenge",
        ),
        AchievementSpec(
            id = "ach_understanding_proven",
            title = "Why Behind the Moves",
            description = "Passed an Understanding Check cleanly after solving independently.",
            criterionLabel = "Pass 1+ Understanding Check (100%)",
        ),
        AchievementSpec(
            id = "ach_first_mastered",
            title = "Verified Mastery",
            description = "Earned true Mastery via Guided Practice, >= 2 varied Independent Challenges, and Understanding Check.",
            criterionLabel = "Master 1+ Lesson",
        ),
        AchievementSpec(
            id = "ach_no_hint_solver",
            title = "Zero-Hint Reasoner",
            description = "Completed at least 3 Independent Challenges without requesting any hints.",
            criterionLabel = "3+ clean (0-hint) challenges",
        ),
        AchievementSpec(
            id = "ach_cross_architect",
            title = "Cross Architect",
            description = "Demonstrated mastery over Cross foundations.",
            criterionLabel = "Master Beginner Cross or CFOP Cross",
        ),
        AchievementSpec(
            id = "ach_algorithm_curator",
            title = "Algorithm Explorer",
            description = "Practiced at least 3 verified algorithms and saved favorites in the Library.",
            criterionLabel = "3+ favorites & 3+ practiced algorithms",
        ),
        AchievementSpec(
            id = "ach_daily_thinker",
            title = "Daily Challenger",
            description = "Completed an optional Daily Challenge cleanly.",
            criterionLabel = "Complete 1+ Daily Challenge",
        ),
        AchievementSpec(
            id = "ach_multi_method",
            title = "Multi-Method Cubing",
            description = "Demonstrated understanding or mastery across at least 2 distinct solving methods.",
            criterionLabel = "2+ methods with independent solves",
        ),
    )

    fun lessonsForMethod(methodId: LearningMethodId): List<LessonSpec> =
        lessons.filter { it.methodId == methodId }

    fun lessonsForSubTrack(
        subTrack: MethodSubTrack,
        cfopStageFilter: CfopNormalStage? = null,
    ): List<LessonSpec> = lessons.filter { lesson ->
        lesson.subTrack == subTrack &&
            (cfopStageFilter == null || lesson.cfopStage == null || lesson.cfopStage == cfopStageFilter)
    }

    fun findLesson(lessonId: String?): LessonSpec? =
        lessons.firstOrNull { it.id == lessonId }

    fun findAlgorithm(algorithmId: String?): AlgorithmEntry? =
        algorithms.firstOrNull { it.id == algorithmId }

    fun dailyChallengeForDate(date: LocalDate = LocalDate.now()): MixedChallengeSpec {
        val index = Math.floorMod(date.toEpochDay().toInt(), mixedChallenges.size)
        return mixedChallenges[index]
    }

    private val legacyLessonIdMap: Map<String, String> = mapOf(
        "lbl_white_cross" to "beg_white_cross_align",
        "lbl_first_layer_corners" to "beg_first_layer_corners",
        "lbl_second_layer" to "beg_second_layer",
        "lbl_yellow_cross" to "beg_last_layer_complete",
        "lbl_last_layer_finish" to "beg_last_layer_complete",
        "cfop_cross" to "cfop_cross_basic",
        "cfop_f2l_intro" to "cfop_f2l_basic",
        "cfop_f2l_cases" to "cfop_f2l_fast",
        "cfop_oll" to "cfop_oll_2look_ocll",
        "cfop_pll" to "cfop_pll_2look_corners",
        "roux_first_block" to "roux_beg_first_block",
        "roux_corners_cmll" to "roux_beg_cmll_2look",
        "roux_lse" to "roux_beg_lse",
        "zz_eo_line" to "zz_beg_eo_line",
        "zz_f2l" to "zz_beg_f2l_ll",
        "petrus_222_block" to "petrus_222_eo",
        "petrus_eo_f2l" to "petrus_2gen_finish",
        "ortega_oll" to "ortega_first_face",
        "ortega_pbl" to "ortega_oll_pbl",
    )

    private val legacyAlgIdMap: Map<String, String> = mapOf(
        "alg_sexy_move" to "trig_sexy",
        "alg_sledgehammer" to "trig_sledgehammer",
        "alg_lbl_edge_right" to "lbl_second_layer_right",
        "alg_lbl_yellow_cross" to "lbl_yellow_cross_line",
        "alg_cfop_oll_sune" to "oll_27",
        "alg_cfop_oll_antisune" to "oll_26",
        "alg_cfop_oll_h" to "oll_21",
        "alg_cfop_pll_t" to "pll_t",
        "alg_cfop_pll_ua" to "pll_ua",
        "alg_cfop_pll_h" to "pll_h",
        "alg_roux_lse_eo" to "roux_lse_eo_four_flip",
        "alg_zz_rul_insert" to "zz_f2l_rotationless_rul",
        "alg_petrus_222" to "petrus_eo_trigger",
        "alg_ortega_pbl" to "ortega_pbl_adj_adj",
        "alg_ortega_diag" to "ortega_pbl_opp_opp",
    )

    /**
     * Safely migrates old saved Phase 5 IDs to repaired verified IDs without losing
     * genuine mastery records or crashing on removed IDs.
     */
    fun migrateLegacyProgressState(state: MethodBookProgressState): MethodBookProgressState {
        val validLessonIds = lessons.map { it.id }.toSet()
        val validAlgIds = algorithms.map { it.id }.toSet()
        val migratedLessons = buildMap {
            state.lessonProgress.forEach { (rawId, rec) ->
                val targetId = legacyLessonIdMap[rawId] ?: rawId
                if (targetId in validLessonIds) {
                    val normalized = rec.copy(lessonId = targetId)
                    put(targetId, normalized)
                }
            }
        }
        fun remapAlgs(ids: Set<String>): Set<String> = ids.mapNotNull { id ->
            val target = legacyAlgIdMap[id] ?: id
            target.takeIf { it in validAlgIds }
        }.toSet()
        val migratedSavedLessons = state.savedLessonIds.mapNotNull { id ->
            val target = legacyLessonIdMap[id] ?: id
            target.takeIf { it in validLessonIds }
        }.toSet()

        return state.copy(
            lessonProgress = migratedLessons,
            favoriteAlgorithmIds = remapAlgs(state.favoriteAlgorithmIds),
            savedAlgorithmIds = remapAlgs(state.savedAlgorithmIds),
            practicedAlgorithmIds = remapAlgs(state.practicedAlgorithmIds),
            savedLessonIds = migratedSavedLessons,
        )
    }

    /**
     * Recomputes earned achievements strictly from real demonstrated evidence.
     * Never grants rewards for simply opening or watching a lesson.
     */
    fun computeUnlockedAchievements(state: MethodBookProgressState): Set<String> {
        val records = state.lessonProgress.values
        val independentTotal = records.sumOf { it.independentCompletions }
        val cleanTotal = records.sumOf { it.cleanChallengeCompletions }
        val understandingPassedCount = records.count { it.understandingPassed }
        val masteredIds = records
            .filter { it.computeMasteryStatus() == MasteryStatus.MASTERED }
            .map { it.lessonId }
            .toSet()
        val methodsWithIndependent = records
            .filter { it.independentCompletions >= 1 }
            .mapNotNull { findLesson(it.lessonId)?.methodId }
            .distinct()
            .size

        return buildSet {
            if (independentTotal >= 1) add("ach_first_independent")
            if (understandingPassedCount >= 1) add("ach_understanding_proven")
            if (masteredIds.isNotEmpty()) add("ach_first_mastered")
            if (cleanTotal >= 3) add("ach_no_hint_solver")
            if (
                "beg_white_cross_align" in masteredIds ||
                "cfop_cross_basic" in masteredIds ||
                "cfop_cross_fast" in masteredIds
            ) {
                add("ach_cross_architect")
            }
            if (state.favoriteAlgorithmIds.size >= 3 && state.practicedAlgorithmIds.size >= 3) {
                add("ach_algorithm_curator")
            }
            if (state.dailyChallengeCompletedDates.isNotEmpty()) add("ach_daily_thinker")
            if (methodsWithIndependent >= 2) add("ach_multi_method")
        }
    }

    /** Computes starting CubeState safely from setup notation. */
    fun initialState(cubeSize: Int, setupNotation: String): CubeState =
        CubeState.solved(cubeSize).applyScramble(setupNotation)
}
