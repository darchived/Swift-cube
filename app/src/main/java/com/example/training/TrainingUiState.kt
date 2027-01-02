package com.example.training

import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.playground.CubeInteractionMode
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import com.example.training.trainer.TrainerWorkspaceUiState

enum class LastLayerFilter(val label: String) {
    ALL("All (78)"),
    OLL("OLL (57)"),
    PLL("PLL (21)"),
    TWO_LOOK("2-Look Core"),
    FAVORITES("Favorites"),
    HIDDEN("Hidden"),
}

enum class InspectionDrillMode(val label: String) {
    CROSS_PLAN("Cross Planning"),
    LL_SPRINT("LL Recognition"),
}

enum class CrossPhase {
    INSPECT_PLAN,
    EXECUTING,
    COMPLETED,
}

data class CrossTrainerState(
    val difficulty: TrainingDifficulty = TrainingDifficulty.EASY,
    val displayScramble: String = "",
    val isTnoodle: Boolean = false,
    val initialCubeState: CubeState = CubeState.solved(3),
    val currentCubeState: CubeState = CubeState.solved(3),
    val optimalMoves: List<ParsedCubeMove> = emptyList(),
    val userMoves: List<ParsedCubeMove> = emptyList(),
    val phase: CrossPhase = CrossPhase.INSPECT_PLAN,
    val elapsedMs: Long = 0L,
    val hintsRevealed: Int = 0,
    val activeAnimation: ActiveTurnAnimation? = null,
) {
    val solvedEdgesCount: Int
        get() = CrossSolverEngine.countCrossEdgesSolved(currentCubeState)

    val efficiencyDelta: Int?
        get() = if (phase == CrossPhase.COMPLETED && optimalMoves.isNotEmpty()) {
            userMoves.size - optimalMoves.size
        } else null
}

data class F2lTrainerState(
    val selectedCase: F2lTrainingCase = TrainingCatalog.f2lCases.first(),
    val mode: DrillInteractionMode = DrillInteractionMode.LEARN_DEMO,
    val demoCubeState: CubeState = TrainingCatalog.initialState(3, TrainingCatalog.f2lCases.first().setupNotation),
    val demoMoves: List<ParsedCubeMove> = emptyList(),
    val demoStepIndex: Int = 0,
    val isDemoPlaying: Boolean = false,
    val practiceCubeState: CubeState = TrainingCatalog.initialState(3, TrainingCatalog.f2lCases.first().setupNotation),
    val practiceMoves: List<ParsedCubeMove> = emptyList(),
    val hintsRevealed: Int = 0,
    val elapsedMs: Long = 0L,
    val isSolved: Boolean = false,
    val recognitionOptions: List<String> = emptyList(),
    val selectedRecognitionIndex: Int? = null,
    val recognitionSubmitted: Boolean = false,
    val recognitionCorrect: Boolean = false,
    val activeAnimation: ActiveTurnAnimation? = null,
)

data class LastLayerTrainerState(
    val filter: LastLayerFilter = LastLayerFilter.ALL,
    val groupFilter: String? = null,
    val statusFilter: CaseLearningStatus? = null,
    val practiceMode: TrainingPracticeMode = TrainingPracticeMode.BALANCED,
    val selectedCase: LastLayerTrainingCase = TrainingCatalog.lastLayerCases.first(),
    val mode: DrillInteractionMode = DrillInteractionMode.LEARN_DEMO,
    val demoCubeState: CubeState = TrainingCatalog.initialState(3, TrainingCatalog.lastLayerCases.first().setupNotation),
    val demoMoves: List<ParsedCubeMove> = emptyList(),
    val demoStepIndex: Int = 0,
    val isDemoPlaying: Boolean = false,
    val practiceCubeState: CubeState = TrainingCatalog.initialState(3, TrainingCatalog.lastLayerCases.first().setupNotation),
    val practiceMoves: List<ParsedCubeMove> = emptyList(),
    val hintsRevealed: Int = 0,
    val elapsedMs: Long = 0L,
    val recognitionElapsedMs: Long? = null,
    val executionElapsedMs: Long? = null,
    val lastTotalMs: Long? = null,
    val isSolved: Boolean = false,
    val recognitionOptions: List<String> = emptyList(),
    val selectedRecognitionIndex: Int? = null,
    val recognitionSubmitted: Boolean = false,
    val recognitionCorrect: Boolean = false,
    val activeAnimation: ActiveTurnAnimation? = null,
)

data class ExecutionTrainerState(
    val availableDrills: List<ExecutionDrillSpec> = TrainingCatalog.builtInExecutionDrills(),
    val selectedDrill: ExecutionDrillSpec = TrainingCatalog.builtInExecutionDrills().first(),
    val targetMoves: List<ParsedCubeMove> = emptyList(),
    val demoCubeState: CubeState = CubeState.solved(3),
    val demoStepIndex: Int = 0,
    val isDemoPlaying: Boolean = false,
    val isRoundActive: Boolean = false,
    val roundCubeState: CubeState = CubeState.solved(3),
    val roundMoves: List<ParsedCubeMove> = emptyList(),
    val roundElapsedMs: Long = 0L,
    val rounds: List<ExecutionRoundResult> = emptyList(),
    val lastRoundFeedback: String? = null,
    val activeAnimation: ActiveTurnAnimation? = null,
)

data class InspectionTrainerState(
    val mode: InspectionDrillMode = InspectionDrillMode.CROSS_PLAN,
    val difficulty: TrainingDifficulty = TrainingDifficulty.EASY,
    val limitSeconds: Int = 15,
    val isInspecting: Boolean = false,
    val isExecuting: Boolean = false,
    val isCompleted: Boolean = false,
    val timedOut: Boolean = false,
    val remainingInspectionMs: Long = 15_000L,
    val executionElapsedMs: Long = 0L,
    val scrambleText: String = "",
    val targetCase: LastLayerTrainingCase? = null,
    val llOptions: List<String> = emptyList(),
    val selectedLlOption: Int? = null,
    val cubeState: CubeState = CubeState.solved(3),
    val optimalMoves: List<ParsedCubeMove> = emptyList(),
    val userMoves: List<ParsedCubeMove> = emptyList(),
    val plannedFirstMoveGuess: String? = null,
    val resultSummary: String? = null,
    val activeAnimation: ActiveTurnAnimation? = null,
)

data class TrainingUiState(
    val isLoaded: Boolean = false,
    val activeTab: TrainingTab = TrainingTab.TRAINER,
    val trainer: TrainerWorkspaceUiState = TrainerWorkspaceUiState(),
    val progress: TrainingProgressState = TrainingProgressState(),
    val analytics: TrainingAnalyticsSnapshot = TrainingAnalyticsSnapshot(),
    val cross: CrossTrainerState = CrossTrainerState(),
    val f2l: F2lTrainerState = F2lTrainerState(),
    val lastLayer: LastLayerTrainerState = LastLayerTrainerState(),
    val execution: ExecutionTrainerState = ExecutionTrainerState(),
    val inspection: InspectionTrainerState = InspectionTrainerState(),
    val interactionMode: CubeInteractionMode = CubeInteractionMode.ORBIT,
    val show2DNet: Boolean = false,
    val showFaceLabels: Boolean = true,
    val showNotationGuide: Boolean = false,
    val cameraState: CameraState = CameraState(),
    val bannerMessage: String? = null,
)
