package com.example.training.trainer

import com.example.methodbook.ChallengeObjective
import com.example.playground.CubeFocusKind
import com.example.playground.UnrelatedPiecesMode
import com.example.timer.cube.CubeFace
import org.json.JSONArray
import org.json.JSONObject

enum class TrainerArea(val label: String, val testTag: String) {
    ALGORITHMS("Algorithms", "trainer_area_algorithms"),
    METHODS("Methods", "trainer_area_methods"),
    NOTATIONS("Notations", "trainer_area_notations"),
}

enum class TrainerAlgCollectionId(
    val title: String,
    val countBadge: String,
    val subtitle: String,
) {
    CROSS("Cross", "10", "White-on-bottom efficiency & flipped-edge fixes"),
    F2L("F2L", "41", "All 41 standard First Two Layers pair inserts"),
    TWO_LOOK_OLL("2-Look OLL", "10", "3 EO + 7 OCLL starter last-layer orientation"),
    OLL("OLL", "57", "Full 1-look Orientation of Last Layer"),
    TWO_LOOK_PLL("2-Look PLL", "6", "6 essential T, Y, Ua, Ub, H, Z permutations"),
    PLL("PLL", "21", "Full 1-look Permutation of Last Layer"),
    CMLL("CMLL", "42", "Full 42 Roux last-layer corner algorithms"),
}

enum class TrainerMethodTrackId(
    val title: String,
    val shortName: String,
    val tagline: String,
) {
    BEGINNER_BM("Beginner Method (BM)", "Beginner (BM)", "Layer-by-layer from zero prior knowledge"),
    ADV_BEGINNER("Advanced Beginner Method", "Adv. Beginner", "Direct cross, Sexy/Sledge triggers & 2-Look intro"),
    CFOP("CFOP", "CFOP", "Cross, Intuitive F2L, 2-Look OLL & 2-Look PLL"),
    ADV_CFOP("Advanced CFOP", "Adv. CFOP", "Rotationless back-slot F2L, lookahead & 1-Look LL"),
    ROUX("Roux", "Roux", "First Block, Second Block <R, r, U, M>, CMLL & LSE"),
}

enum class TrainerNotationGroupId(
    val title: String,
    val subtitle: String,
) {
    BASIC_FACES("Basic Faces", "U · D · L · R · F · B (clockwise 90°)"),
    MODIFIERS("Modifiers", "' (counter-clockwise) · 2 (half-turn 180°)"),
    WIDE_MOVES("Wide Turns", "r · u · f · l · d · b (outer + inner slice)"),
    SLICE_MOVES("Slice Moves", "M · E · S (center layers)"),
    ROTATIONS("Cube Rotations", "x · y · z (re-orient whole cube)"),
}

enum class TrainerLessonStage(
    val index: Int,
    val shortLabel: String,
    val title: String,
) {
    STAGE_1_GOAL(0, "1 · Goal", "What You're Solving"),
    STAGE_2_CUES(1, "2 · Spot", "Visual Recognition Cues"),
    STAGE_3_STEPPER(2, "3 · Step", "Animated Move-by-Move Breakdown"),
    STAGE_4_PRACTICE(3, "4 · Try", "Interactive Hands-On Practice"),
    STAGE_5_QUIZ(4, "5 · Check", "Knowledge Check (Unlocks Completion)"),
    STAGE_6_SUMMARY(5, "6 · Done", "Lesson Summary"),
}

data class TrainerQuizQuestion(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class TrainerLessonSpec(
    val id: String,
    val area: TrainerArea,
    val title: String,
    val codeBadge: String,
    val groupLabel: String,
    val difficulty: String,
    val setupNotation: String,
    val solutionNotation: String,
    val goalSummary: String,
    val whyItMatters: String,
    val recognitionCue: String,
    val ergonomicNote: String,
    val objective: ChallengeObjective,
    val movePadTokens: List<String>,
    val lastLayerDiagramMode: LastLayerDiagramMode? = null,
    val highlightedFace: CubeFace? = null,
    val focusKind: CubeFocusKind = CubeFocusKind.NONE,
    val unrelatedPiecesMode: UnrelatedPiecesMode = UnrelatedPiecesMode.NORMAL,
    val quiz: TrainerQuizQuestion,
    val collectionId: TrainerAlgCollectionId? = null,
    val methodTrackId: TrainerMethodTrackId? = null,
    val notationGroupId: TrainerNotationGroupId? = null,
    val isTwoLook: Boolean = false,
)

data class TrainerOnboardingStep(
    val index: Int,
    val title: String,
    val headline: String,
    val body: String,
    val tip: String,
    val setupNotation: String,
    val demoMovesNotation: String,
    val visualMode: TrainerCubeVisualMode = TrainerCubeVisualMode.VIEW_3D,
    val diagramMode: LastLayerDiagramMode? = null,
)

/**
 * Independent persisted progress for the SWIFT CUBE Trainer across:
 * 1) Onboarding tour completion
 * 2) Algorithms (completed + quiz passed + favorites)
 * 3) Methods (completed + quiz passed)
 * 4) Notations (completed + quiz passed)
 */
data class TrainerProgressState(
    val onboardingCompleted: Boolean = false,
    val onboardingStepIndex: Int = 0,
    val completedAlgCaseIds: Set<String> = emptySet(),
    val passedAlgQuizIds: Set<String> = emptySet(),
    val favoriteAlgCaseIds: Set<String> = emptySet(),
    val completedMethodLessonIds: Set<String> = emptySet(),
    val passedMethodQuizIds: Set<String> = emptySet(),
    val completedNotationLessonIds: Set<String> = emptySet(),
    val passedNotationQuizIds: Set<String> = emptySet(),
) {
    fun isLessonCompleted(spec: TrainerLessonSpec): Boolean = when (spec.area) {
        TrainerArea.ALGORITHMS -> spec.id in completedAlgCaseIds
        TrainerArea.METHODS -> spec.id in completedMethodLessonIds
        TrainerArea.NOTATIONS -> spec.id in completedNotationLessonIds
    }

    fun isQuizPassed(spec: TrainerLessonSpec): Boolean = when (spec.area) {
        TrainerArea.ALGORITHMS -> spec.id in passedAlgQuizIds
        TrainerArea.METHODS -> spec.id in passedMethodQuizIds
        TrainerArea.NOTATIONS -> spec.id in passedNotationQuizIds
    }

    fun toJsonString(): String = JSONObject().apply {
        put("format", FORMAT_VERSION)
        put("onboardingCompleted", onboardingCompleted)
        put("onboardingStepIndex", onboardingStepIndex)
        put("completedAlgCaseIds", JSONArray(completedAlgCaseIds.toList()))
        put("passedAlgQuizIds", JSONArray(passedAlgQuizIds.toList()))
        put("favoriteAlgCaseIds", JSONArray(favoriteAlgCaseIds.toList()))
        put("completedMethodLessonIds", JSONArray(completedMethodLessonIds.toList()))
        put("passedMethodQuizIds", JSONArray(passedMethodQuizIds.toList()))
        put("completedNotationLessonIds", JSONArray(completedNotationLessonIds.toList()))
        put("passedNotationQuizIds", JSONArray(passedNotationQuizIds.toList()))
    }.toString()

    companion object {
        const val FORMAT_VERSION = "swift_cube_trainer_v2"

        private fun readStringSet(obj: JSONObject, key: String): Set<String> {
            val arr = obj.optJSONArray(key) ?: return emptySet()
            return buildSet {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }

        fun fromJsonString(raw: String?): TrainerProgressState {
            if (raw.isNullOrBlank()) return TrainerProgressState()
            return runCatching {
                val obj = JSONObject(raw)
                TrainerProgressState(
                    onboardingCompleted = obj.optBoolean("onboardingCompleted", false),
                    onboardingStepIndex = obj.optInt("onboardingStepIndex", 0).coerceIn(0, 7),
                    completedAlgCaseIds = readStringSet(obj, "completedAlgCaseIds"),
                    passedAlgQuizIds = readStringSet(obj, "passedAlgQuizIds"),
                    favoriteAlgCaseIds = readStringSet(obj, "favoriteAlgCaseIds"),
                    completedMethodLessonIds = readStringSet(obj, "completedMethodLessonIds"),
                    passedMethodQuizIds = readStringSet(obj, "passedMethodQuizIds"),
                    completedNotationLessonIds = readStringSet(obj, "completedNotationLessonIds"),
                    passedNotationQuizIds = readStringSet(obj, "passedNotationQuizIds"),
                )
            }.getOrDefault(TrainerProgressState())
        }
    }
}

data class TrainerPllContinuationUiState(
    val match: com.example.cubingdata.MatchedPllContinuation,
    val startState: com.example.timer.cube.CubeState,
    val stepperCubeState: com.example.timer.cube.CubeState,
    val stepperMoves: List<com.example.timer.cube.ParsedCubeMove>,
    val stepperIndex: Int = 0,
    val isStepperPlaying: Boolean = false,
    val practiceCubeState: com.example.timer.cube.CubeState,
    val practiceMoves: List<com.example.timer.cube.ParsedCubeMove> = emptyList(),
    val practiceSolved: Boolean = false,
    val isPracticeMode: Boolean = false,
)

data class TrainerWorkspaceUiState(
    val area: TrainerArea = TrainerArea.ALGORITHMS,
    val visualMode: TrainerCubeVisualMode = TrainerCubeVisualMode.VIEW_3D,
    val selectedAlgCollection: TrainerAlgCollectionId = TrainerAlgCollectionId.CROSS,
    val isCollectionDetailOpen: Boolean = false,
    val isMethodDetailOpen: Boolean = false,
    val isHomeOverviewVisible: Boolean = false,
    val selectedAlgGroupFilter: String? = null,
    val algSearchQuery: String = "",
    val selectedMethodTrack: TrainerMethodTrackId = TrainerMethodTrackId.BEGINNER_BM,
    val selectedNotationGroup: TrainerNotationGroupId = TrainerNotationGroupId.BASIC_FACES,
    val activeLesson: TrainerLessonSpec? = null,
    val activeTrackLessons: List<TrainerLessonSpec> = emptyList(),
    val stage: TrainerLessonStage = TrainerLessonStage.STAGE_1_GOAL,
    // Stepper state
    val stepperCubeState: com.example.timer.cube.CubeState = com.example.cubingdata.VerifiedCubeMath.yellowTopSolvedBase(),
    val stepperMoves: List<com.example.timer.cube.ParsedCubeMove> = emptyList(),
    val stepperIndex: Int = 0,
    val isStepperPlaying: Boolean = false,
    val stepperMatchedPll: com.example.cubingdata.MatchedPllContinuation? = null,
    // Practice state
    val practiceCubeState: com.example.timer.cube.CubeState = com.example.cubingdata.VerifiedCubeMath.yellowTopSolvedBase(),
    val practiceMoves: List<com.example.timer.cube.ParsedCubeMove> = emptyList(),
    val practiceSolved: Boolean = false,
    val practiceMatchedPll: com.example.cubingdata.MatchedPllContinuation? = null,
    // Interactive OLL -> PLL Continuation
    val pllContinuation: TrainerPllContinuationUiState? = null,
    // Quiz gating state
    val quizSelectedOption: Int? = null,
    val quizSubmitted: Boolean = false,
    val quizPassed: Boolean = false,
    // Onboarding Tour state
    val isTourOpen: Boolean = false,
    val tourStepIndex: Int = 0,
    val tourCubeState: com.example.timer.cube.CubeState = com.example.cubingdata.VerifiedCubeMath.yellowTopSolvedBase(),
    val tourDemoMoves: List<com.example.timer.cube.ParsedCubeMove> = emptyList(),
    val tourDemoStepIndex: Int = 0,
    val tourIsAnimating: Boolean = false,
    val activeAnimation: com.example.playground.ActiveTurnAnimation? = null,
    val progress: TrainerProgressState = TrainerProgressState(),
)
