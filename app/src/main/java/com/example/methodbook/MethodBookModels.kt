package com.example.methodbook

import com.example.timer.cube.CubeState
import org.json.JSONArray
import org.json.JSONObject

enum class MethodSubTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
) {
    BEGINNER_CORE("beginner_core", "Beginner", "Daisy, Cross, Layer-by-Layer & Last Layer", "Core"),
    ADVANCED_BEGINNER("advanced_beginner", "Advanced Beginner", "Rotation efficiency, triggers & keyhole transitions", "Bridge"),
    NORMAL_CFOP("normal_cfop", "Normal CFOP", "Cross, F2L, 2-Look / 1-Look OLL & PLL", "Standard"),
    ADVANCED_CFOP("advanced_cfop", "Advanced CFOP", "10 specialized speedsolving mastery modules", "Pro"),
    BEGINNER_ROUX("beginner_roux", "Beginner Roux", "FB, SB, 2-Look CMLL & intuitive LSE", "Foundation"),
    ADVANCED_ROUX("advanced_roux", "Advanced Roux", "Block lookahead, full CMLL concepts & EOLR", "Mastery"),
    BEGINNER_ZZ("beginner_zz", "Beginner ZZ", "Good/Bad EO, EOLine, <R,U,L> ZZF2L & OCLL/PLL", "Foundation"),
    ADVANCED_ZZ("advanced_zz", "Advanced ZZ", "EOCross, block lookahead & LL flow", "Mastery"),
    PETRUS("petrus", "Petrus", "2×2×2 expansion, mid-solve EO & blockbuilding", "Classic"),
    ORTEGA_2X2("ortega_2x2", "Ortega (2×2)", "Any face, OLL, then PBL", "2×2"),
}

enum class CfopNormalStage(val label: String) {
    CROSS("Cross"),
    F2L("F2L"),
    OLL("OLL"),
    PLL("PLL"),
}

enum class LastLayerCourseDepth(val label: String) {
    TWO_LOOK("2-Look (Recommended Default)"),
    ONE_LOOK("1-Look (Full Set)"),
}

enum class LearningMethodId(
    val id: String,
    val orderIndex: Int,
    val title: String,
    val subtitle: String,
    val difficultyLabel: String,
    val supportLevelLabel: String,
    val prerequisites: String,
    val overview: String,
    val subTracks: List<MethodSubTrack>,
    val limitationNote: String? = null,
) {
    BEGINNER_LBL(
        id = "beginner_lbl",
        orderIndex = 1,
        title = "Beginner",
        subtitle = "Step-by-step Layer-by-Layer foundation & Advanced Beginner speed bridge",
        difficultyLabel = "1 · Beginner",
        supportLevelLabel = "Beginner + Advanced Beginner",
        prerequisites = "No prior cubing experience required.",
        overview = "Start from Daisy and White Cross intuition, solve first-layer corners and second-layer edges safely, master the complete last layer, then bridge into faster rotations and 2-look last layer.",
        subTracks = listOf(MethodSubTrack.BEGINNER_CORE, MethodSubTrack.ADVANCED_BEGINNER),
    ),
    CFOP(
        id = "cfop",
        orderIndex = 2,
        title = "CFOP",
        subtitle = "Normal CFOP (Cross, F2L, 2/1-Look OLL & PLL) + 10 Advanced CFOP modules",
        difficultyLabel = "2 · Speedsolving",
        supportLevelLabel = "Normal CFOP + 10 Advanced Modules",
        prerequisites = "Comfortable solving 3×3 with Layer-by-Layer and reading standard WCA notation.",
        overview = "Combines first-layer corners and middle-layer edges into intuitive F2L pairing, followed by 2-Look or full 1-Look OLL (57) and PLL (21), plus 10 dedicated Advanced CFOP optimization modules.",
        subTracks = listOf(MethodSubTrack.NORMAL_CFOP, MethodSubTrack.ADVANCED_CFOP),
    ),
    ROUX(
        id = "roux",
        orderIndex = 3,
        title = "Roux",
        subtitle = "Blockbuilding (FB + SB), CMLL corners & <M, U> Last Six Edges",
        difficultyLabel = "3 · Blockbuilding",
        supportLevelLabel = "Beginner Roux + Advanced Roux",
        prerequisites = "Basic 3×3 spatial intuition; no CFOP cross framing needed.",
        overview = "Builds two independent 1×2×3 blocks on Left and Right without fixing a cross, solves upper corners while ignoring M-slice edges (CMLL), and finishes with <M, U> edge orientation and permutation (LSE).",
        subTracks = listOf(MethodSubTrack.BEGINNER_ROUX, MethodSubTrack.ADVANCED_ROUX),
        limitationNote = "Beginner Roux uses 2-Look CMLL (OCLL + corner swap). Advanced Roux introduces 1-Look CMLL case recognition, influence, and EOLR concepts without padding fake full-CMLL claims.",
    ),
    ZZ(
        id = "zz",
        orderIndex = 4,
        title = "ZZ",
        subtitle = "Edge Orientation (EOLine / EOCross), rotationless <R, U, L> F2L & LL",
        difficultyLabel = "4 · EO-First",
        supportLevelLabel = "Beginner ZZ + Advanced ZZ",
        prerequisites = "Familiarity with edge tracking and intuitive F2L pairing.",
        overview = "Orients all 12 edges first (Good vs. Bad edges) and places DF/DB (EOLine) or full cross (EOCross), unlocking completely rotationless <R, U, L> F2L and guaranteed top cross in the Last Layer.",
        subTracks = listOf(MethodSubTrack.BEGINNER_ZZ, MethodSubTrack.ADVANCED_ZZ),
        limitationNote = "Teaches authentic EO rules, EOLine, ZZF2L, and OCLL+PLL flow. Does not invent fictional ZZ-specific last-layer alg sets.",
    ),
    OTHER_METHODS(
        id = "other_methods",
        orderIndex = 5,
        title = "Other Methods",
        subtitle = "Petrus (2×2×2 expansion + mid-solve EO) & Ortega (2×2 PBL)",
        difficultyLabel = "5 · Specialized",
        supportLevelLabel = "Petrus + Ortega (2×2)",
        prerequisites = "Basic cube turns and notation familiarity.",
        overview = "Explore classic alternative blockbuilding with Petrus on 3×3 and high-efficiency 2×2 speedsolving with Ortega.",
        subTracks = listOf(MethodSubTrack.PETRUS, MethodSubTrack.ORTEGA_2X2),
    ),
}

enum class MethodBookTab(val label: String) {
    METHODS("Methods"),
    ALGORITHMS("Algorithms"),
    CHALLENGES("Challenges & Stats"),
}

enum class LessonStage(val index: Int, val code: String, val title: String) {
    STAGE_A_WATCH(0, "Stage A", "Watch & Understand"),
    STAGE_B_GUIDED(1, "Stage B", "Guided Practice"),
    STAGE_C_CHALLENGE(2, "Stage C", "Independent Challenge"),
    STAGE_D_CHECK(3, "Stage D", "Understanding Check"),
}

enum class MasteryStatus(val label: String, val description: String) {
    NOT_STARTED("Not Started", "Open Stage A to explore the concept on an interactive 3D cube."),
    LEARNING("Learning", "Studying demonstrations. Complete Guided Practice and Challenge to build skill."),
    PRACTICING("Practicing", "Practicing execution. Solve varied Independent Challenges without copying."),
    NEEDS_REVIEW("Needs Review", "Review recommended based on recent errors, hints, or understanding check results."),
    DEMONSTRATING_UNDERSTANDING(
        "Demonstrating Understanding",
        "Solved independently. Repeat on a second variant and pass the Understanding Check for Mastery.",
    ),
    MASTERED(
        "Mastered",
        "Verified via Guided Execution, >= 2 varied Independent Challenges, and Understanding Check.",
    ),
}

enum class ChallengeObjective {
    SOLVED_FULL,
    SOLVED_UP_TO_AUF,
    DAISY_SOLVED,
    BOTTOM_CROSS_SOLVED,
    FIRST_LAYER_SOLVED,
    F2L_SOLVED,
    TOP_CROSS_ORIENTED,
    YELLOW_CROSS_ALIGNED_SIDES,
    YELLOW_CORNERS_POSITIONED,
    OLL_FULL_FACE_SOLVED,
    ROUX_LEFT_1X2X3_SOLVED,
    ROUX_BOTH_1X2X3_SOLVED,
    ROUX_CMLL_SOLVED,
    ZZ_EOLINE_SOLVED,
    PETRUS_2X2X2_DBL_SOLVED,
    EO_ALL_GOOD_OR_F2L,
    ORTEGA_FIRST_FACE_2X2,
    TOP_CORNERS_ORIENTED_2X2,
}

data class DemoMoveStep(
    val moveToken: String,
    val purposeNote: String,
    val piecesChangedNote: String,
    val observePrompt: String,
)

data class ChallengeVariant(
    val variantId: String,
    val title: String,
    val prompt: String,
    val setupNotation: String,
    val objective: ChallengeObjective,
    val progressiveHints: List<String>,
    // Used ONLY inside unit tests to prove the variant is genuinely solvable; never shown in Stage C UI.
    val internalVerificationSequence: String,
)

data class UnderstandingQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val correctOptionIndex: Int,
    val explanation: String,
)

data class LessonSpec(
    val id: String,
    val methodId: LearningMethodId,
    val subTrack: MethodSubTrack,
    val cfopStage: CfopNormalStage? = null,
    val moduleNumber: Int? = null,
    val sectionTitle: String,
    val title: String,
    val subtitle: String,
    val cubeSize: Int,
    val difficultyLabel: String,
    val estimatedMinutes: Int,
    val prerequisiteSummary: String = "",
    val conceptSummary: String,
    val highlightedPiecesNote: String,
    val demoSetupNotation: String,
    val demoAlgorithm: String,
    val demoGoalObjective: ChallengeObjective,
    val demoSteps: List<DemoMoveStep>,
    val guidedMovePadTokens: List<String>,
    val challengeVariants: List<ChallengeVariant>,
    val understandingQuestions: List<UnderstandingQuestion>,
    val supplementaryVideoUrl: String? = null,
    val supplementaryVideoTitle: String? = null,
)

data class AlgorithmEntry(
    val id: String,
    val name: String,
    val methodId: LearningMethodId,
    val subTrack: MethodSubTrack? = null,
    val stageTag: String,
    val shapeGroup: String = "",
    val isTwoLook: Boolean = false,
    val probabilityLabel: String? = null,
    val cubeSize: Int,
    val notation: String,
    val setupNotation: String,
    val purpose: String,
    val explanation: String,
    val difficulty: String,
    val recognitionCue: String,
    val expectedPostObjective: ChallengeObjective,
)

data class MixedChallengeSpec(
    val id: String,
    val title: String,
    val methodId: LearningMethodId,
    val categoryLabel: String,
    val cubeSize: Int,
    val prompt: String,
    val setupNotation: String,
    val isRecognitionQuiz: Boolean,
    val quizOptions: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val quizExplanation: String = "",
    val objective: ChallengeObjective? = null,
    val progressiveHints: List<String> = emptyList(),
    val internalVerificationSequence: String = "",
)

data class AchievementSpec(
    val id: String,
    val title: String,
    val description: String,
    val criterionLabel: String,
)

data class LessonProgressRecord(
    val lessonId: String,
    val lastStage: LessonStage = LessonStage.STAGE_A_WATCH,
    val watchCompleted: Boolean = false,
    val guidedCompleted: Boolean = false,
    val guidedBestMistakes: Int? = null,
    val independentCompletions: Int = 0,
    val cleanChallengeCompletions: Int = 0,
    val hintsUsedTotal: Int = 0,
    val solvedVariantIds: Set<String> = emptySet(),
    val bestChallengeMoves: Int? = null,
    val understandingPassed: Boolean = false,
    val lastQuizScore: Int = 0,
    val lastQuizTotal: Int = 0,
    val needsReviewFlag: Boolean = false,
    val lastUpdatedMs: Long = 0L,
) {
    val variedCompletionsCount: Int
        get() = solvedVariantIds.size

    fun computeMasteryStatus(): MasteryStatus {
        if (needsReviewFlag && !understandingPassed) return MasteryStatus.NEEDS_REVIEW
        if (
            guidedCompleted &&
            independentCompletions >= 2 &&
            solvedVariantIds.size >= 2 &&
            understandingPassed
        ) {
            return MasteryStatus.MASTERED
        }
        if (needsReviewFlag) return MasteryStatus.NEEDS_REVIEW
        if (independentCompletions >= 1 || understandingPassed) {
            return MasteryStatus.DEMONSTRATING_UNDERSTANDING
        }
        if (guidedCompleted) return MasteryStatus.PRACTICING
        if (watchCompleted) return MasteryStatus.LEARNING
        return MasteryStatus.NOT_STARTED
    }

    fun masteryEvidenceChecklist(): List<Pair<String, Boolean>> = listOf(
        "Guided Practice executed on 3D cube" to guidedCompleted,
        "Independent Challenge Variant #1 solved" to (solvedVariantIds.isNotEmpty() && independentCompletions >= 1),
        "Repeated reliably on Variant #2+" to (solvedVariantIds.size >= 2 && independentCompletions >= 2),
        "Understanding Check passed (100%)" to understandingPassed,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("lessonId", lessonId)
        put("lastStage", lastStage.name)
        put("watchCompleted", watchCompleted)
        put("guidedCompleted", guidedCompleted)
        if (guidedBestMistakes != null) put("guidedBestMistakes", guidedBestMistakes)
        put("independentCompletions", independentCompletions)
        put("cleanChallengeCompletions", cleanChallengeCompletions)
        put("hintsUsedTotal", hintsUsedTotal)
        put("solvedVariantIds", JSONArray(solvedVariantIds.toList()))
        if (bestChallengeMoves != null) put("bestChallengeMoves", bestChallengeMoves)
        put("understandingPassed", understandingPassed)
        put("lastQuizScore", lastQuizScore)
        put("lastQuizTotal", lastQuizTotal)
        put("needsReviewFlag", needsReviewFlag)
        put("lastUpdatedMs", lastUpdatedMs)
    }

    companion object {
        fun fromJson(obj: JSONObject): LessonProgressRecord? {
            val id = obj.optString("lessonId").takeIf { it.isNotBlank() } ?: return null
            val stage = runCatching { LessonStage.valueOf(obj.optString("lastStage")) }
                .getOrDefault(LessonStage.STAGE_A_WATCH)
            val variantsArr = obj.optJSONArray("solvedVariantIds")
            val variants = buildSet {
                if (variantsArr != null) {
                    for (i in 0 until variantsArr.length()) {
                        variantsArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            return LessonProgressRecord(
                lessonId = id,
                lastStage = stage,
                watchCompleted = obj.optBoolean("watchCompleted", false),
                guidedCompleted = obj.optBoolean("guidedCompleted", false),
                guidedBestMistakes = if (obj.has("guidedBestMistakes")) obj.optInt("guidedBestMistakes") else null,
                independentCompletions = obj.optInt("independentCompletions", 0),
                cleanChallengeCompletions = obj.optInt("cleanChallengeCompletions", 0),
                hintsUsedTotal = obj.optInt("hintsUsedTotal", 0),
                solvedVariantIds = variants,
                bestChallengeMoves = if (obj.has("bestChallengeMoves")) obj.optInt("bestChallengeMoves") else null,
                understandingPassed = obj.optBoolean("understandingPassed", false),
                lastQuizScore = obj.optInt("lastQuizScore", 0),
                lastQuizTotal = obj.optInt("lastQuizTotal", 0),
                needsReviewFlag = obj.optBoolean("needsReviewFlag", false),
                lastUpdatedMs = obj.optLong("lastUpdatedMs", 0L),
            )
        }
    }
}

data class LearningHistoryEntry(
    val id: String,
    val timestampMs: Long,
    val title: String,
    val detail: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("timestampMs", timestampMs)
        put("title", title)
        put("detail", detail)
    }

    companion object {
        fun fromJson(obj: JSONObject): LearningHistoryEntry? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
            return LearningHistoryEntry(
                id = id,
                timestampMs = obj.optLong("timestampMs", 0L),
                title = title,
                detail = obj.optString("detail"),
            )
        }
    }
}

data class MethodBookProgressState(
    val lessonProgress: Map<String, LessonProgressRecord> = emptyMap(),
    val favoriteAlgorithmIds: Set<String> = emptySet(),
    val savedAlgorithmIds: Set<String> = emptySet(),
    val practicedAlgorithmIds: Set<String> = emptySet(),
    val savedLessonIds: Set<String> = emptySet(),
    val completedChallengeIds: Set<String> = emptySet(),
    val dailyChallengeCompletedDates: Set<String> = emptySet(),
    val unlockedAchievementIds: Set<String> = emptySet(),
    val history: List<LearningHistoryEntry> = emptyList(),
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        val lessonsObj = JSONObject()
        lessonProgress.forEach { (id, rec) -> lessonsObj.put(id, rec.toJson()) }
        obj.put("lessonProgress", lessonsObj)
        obj.put("favoriteAlgorithmIds", JSONArray(favoriteAlgorithmIds.toList()))
        obj.put("savedAlgorithmIds", JSONArray(savedAlgorithmIds.toList()))
        obj.put("practicedAlgorithmIds", JSONArray(practicedAlgorithmIds.toList()))
        obj.put("savedLessonIds", JSONArray(savedLessonIds.toList()))
        obj.put("completedChallengeIds", JSONArray(completedChallengeIds.toList()))
        obj.put("dailyChallengeCompletedDates", JSONArray(dailyChallengeCompletedDates.toList()))
        obj.put("unlockedAchievementIds", JSONArray(unlockedAchievementIds.toList()))
        obj.put("history", JSONArray().apply { history.take(60).forEach { put(it.toJson()) } })
        return obj.toString()
    }

    companion object {
        private fun JSONObject.stringSet(key: String): Set<String> {
            val arr = optJSONArray(key) ?: return emptySet()
            return buildSet {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }

        fun fromJsonString(raw: String?): MethodBookProgressState {
            if (raw.isNullOrBlank()) return MethodBookProgressState()
            return runCatching {
                val obj = JSONObject(raw)
                val lessonsObj = obj.optJSONObject("lessonProgress")
                val lessons = buildMap {
                    if (lessonsObj != null) {
                        val keys = lessonsObj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            lessonsObj.optJSONObject(key)?.let { recJson ->
                                LessonProgressRecord.fromJson(recJson)?.let { put(key, it) }
                            }
                        }
                    }
                }
                val histArr = obj.optJSONArray("history")
                val history = buildList {
                    if (histArr != null) {
                        for (i in 0 until histArr.length()) {
                            histArr.optJSONObject(i)?.let { LearningHistoryEntry.fromJson(it)?.let(::add) }
                        }
                    }
                }
                MethodBookProgressState(
                    lessonProgress = lessons,
                    favoriteAlgorithmIds = obj.stringSet("favoriteAlgorithmIds"),
                    savedAlgorithmIds = obj.stringSet("savedAlgorithmIds"),
                    practicedAlgorithmIds = obj.stringSet("practicedAlgorithmIds"),
                    savedLessonIds = obj.stringSet("savedLessonIds"),
                    completedChallengeIds = obj.stringSet("completedChallengeIds"),
                    dailyChallengeCompletedDates = obj.stringSet("dailyChallengeCompletedDates"),
                    unlockedAchievementIds = obj.stringSet("unlockedAchievementIds"),
                    history = history,
                )
            }.getOrDefault(MethodBookProgressState())
        }
    }
}

data class ObjectiveEvaluationResult(
    val isSatisfied: Boolean,
    val statusLine: String,
    val subChecks: List<Pair<String, Boolean>>,
)
