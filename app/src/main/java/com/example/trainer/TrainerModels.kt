package com.example.trainer

/**
 * Top-level independent learning areas inside SWIFT CUBE Trainer v1.0.8-testing.
 * Each area owns its own navigation stack and progress tracking.
 */
enum class TrainerArea(val label: String) {
    HOME("Trainer"),
    ALGORITHMS("Algorithms"),
    METHODS("Methods"),
    NOTATIONS("Notations"),
}

enum class TrainerCollectionId(val key: String) {
    PLL("pll"),
    OLL("oll"),
    TWO_LOOK_OLL("two_look_oll"),
    TWO_LOOK_PLL("two_look_pll"),
    F2L("f2l"),
    CROSS("cross"),
    TRIGGERS("triggers"),
    ROUX_CMLL("roux_cmll"),
    ORTEGA_2X2("ortega_2x2"),
}

enum class TrainerMethodId(val key: String, val title: String, val shortTitle: String, val subtitle: String, val levelLabel: String) {
    BM(
        key = "bm",
        title = "Beginner Method (BM)",
        shortTitle = "Beginner",
        subtitle = "Daisy, white cross, first layer, middle layer, and beginner last layer.",
        levelLabel = "Beginner",
    ),
    ADV_BM(
        key = "adv_bm",
        title = "Advanced Beginner Method",
        shortTitle = "Adv. BM",
        subtitle = "Direct cross, faster layer inserts, and reduced last-layer triggers.",
        levelLabel = "Upper Beginner",
    ),
    CFOP(
        key = "cfop",
        title = "CFOP",
        shortTitle = "CFOP",
        subtitle = "Cross, F2L, 2-Look OLL, and 2-Look PLL for consistent speedsolving.",
        levelLabel = "Intermediate",
    ),
    ADV_CFOP(
        key = "adv_cfop",
        title = "Advanced CFOP",
        shortTitle = "Adv. CFOP",
        subtitle = "Efficient cross planning, lookahead F2L, full 57 OLL, and full 21 PLL.",
        levelLabel = "Advanced",
    ),
    ROUX(
        key = "roux",
        title = "Roux",
        shortTitle = "Roux",
        subtitle = "Block-building path: First Block, Second Block, CMLL, and LSE.",
        levelLabel = "Intermediate / Advanced",
    ),
}

enum class TrainerNotationCategory(val title: String, val subtitle: String) {
    FACE_TURNS("Face Turns", "90° clockwise turns of the six outer faces when looking directly at that face."),
    MODIFIERS("Turn Modifiers", "Suffixes attached to any face, wide, slice, or rotation symbol."),
    WIDE_MOVES("Wide Moves", "Turns two adjacent layers simultaneously in the same direction."),
    SLICE_MOVES("Slice Moves", "Turns only the middle layer between two opposite outer faces."),
    ROTATIONS("Cube Rotations", "Reorients the entire cube in your hands without turning any layer."),
}

enum class TrainerVerificationGoal {
    SOLVED_STATE,
    SOLVED_UP_TO_AUF,
    OLL_ORIENTED,
    CROSS_SOLVED,
    F2L_SOLVED,
    DEMO_ONLY,
}

enum class TrainerLessonStep(val index: Int, val label: String) {
    INTRO(1, "Introduction"),
    DESCRIPTION(2, "Subject & description"),
    EXAMPLE(3, "Example"),
}

enum class TrainerViewMode {
    VIEW_2D,
    VIEW_3D,
}

data class TrainerAlgorithmCase(
    val id: String,
    val collectionId: TrainerCollectionId,
    val groupTitle: String,
    val name: String,
    val shortCode: String,
    val alg: String,
    val moveCount: Int,
    val difficulty: String,
    val description: String,
    val introduction: String,
    val recognitionCue: String,
    val verificationGoal: TrainerVerificationGoal = TrainerVerificationGoal.SOLVED_UP_TO_AUF,
    val cubeSize: Int = 3,
    val explicitSetupMoves: String? = null,
    val highlightTopOnly: Boolean = false,
)

data class TrainerCaseGroup(
    val title: String,
    val description: String,
    val cases: List<TrainerAlgorithmCase>,
)

data class TrainerCollectionSpec(
    val id: TrainerCollectionId,
    val title: String,
    val shortDescription: String,
    val fullDescription: String,
    val isCompleteStandardSet: Boolean,
    val cubeSize: Int = 3,
    val groups: List<TrainerCaseGroup>,
) {
    val allCases: List<TrainerAlgorithmCase>
        get() = groups.flatMap { it.cases }

    val caseCount: Int
        get() = allCases.size

    val countLabel: String
        get() = if (isCompleteStandardSet) {
            "$caseCount cases"
        } else {
            "$caseCount core cases"
        }
}

data class TrainerMethodStage(
    val id: String,
    val methodId: TrainerMethodId,
    val order: Int,
    val title: String,
    val summary: String,
    val whatYouLearn: String,
    val whyItMatters: String,
    val howToPerform: String,
    val exampleAlg: String,
    val setupMoves: String,
    val cubeSize: Int = 3,
    val linkedCollectionId: TrainerCollectionId? = null,
)

data class TrainerMethodSpec(
    val id: TrainerMethodId,
    val introduction: String,
    val description: String,
    val stages: List<TrainerMethodStage>,
)

data class TrainerNotationEntry(
    val symbol: String,
    val name: String,
    val category: TrainerNotationCategory,
    val summary: String,
    val movementDescription: String,
    val demoMoves: String,
    val exampleUsage: String,
    val associatedAlgorithmIds: List<String> = emptyList(),
)

/**
 * Strictly independent progress state for the three Trainer areas.
 * Completing one method (e.g. BM) NEVER marks another method (e.g. ADV_BM) complete.
 */
data class TrainerProgressState(
    val completedAlgorithmIds: Set<String> = emptySet(),
    val completedMethodStages: Map<TrainerMethodId, Set<String>> = emptyMap(),
    val completedNotationSymbols: Set<String> = emptySet(),
) {
    fun isAlgorithmCompleted(id: String): Boolean = id in completedAlgorithmIds

    fun isMethodStageCompleted(methodId: TrainerMethodId, stageId: String): Boolean =
        stageId in (completedMethodStages[methodId] ?: emptySet())

    fun completedStageCount(methodId: TrainerMethodId, totalStages: List<TrainerMethodStage>): Int {
        val done = completedMethodStages[methodId] ?: return 0
        return totalStages.count { it.id in done }
    }

    fun isMethodCompleted(methodId: TrainerMethodId, totalStages: List<TrainerMethodStage>): Boolean =
        totalStages.isNotEmpty() && completedStageCount(methodId, totalStages) == totalStages.size

    fun isNotationCompleted(symbol: String): Boolean = symbol in completedNotationSymbols

    fun markAlgorithmCompleted(id: String): TrainerProgressState =
        copy(completedAlgorithmIds = completedAlgorithmIds + id)

    fun markMethodStageCompleted(methodId: TrainerMethodId, stageId: String): TrainerProgressState {
        val existing = completedMethodStages[methodId] ?: emptySet()
        return copy(
            completedMethodStages = completedMethodStages + (methodId to (existing + stageId)),
        )
    }

    fun markNotationCompleted(symbol: String): TrainerProgressState =
        copy(completedNotationSymbols = completedNotationSymbols + symbol)
}
