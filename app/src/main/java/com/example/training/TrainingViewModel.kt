package com.example.training

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.PreferencesRepository
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.playground.CubeInteractionMode
import com.example.playground.PlaygroundPreferencesRepository
import com.example.playground.SavedAlgorithm
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.cube.ParsedCubeMove
import com.example.timer.data.SolveRepository
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolveRecord
import com.example.timer.scramble.ScrambleService
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import com.example.training.trainer.TrainerAlgCollectionId
import com.example.training.trainer.TrainerArea
import com.example.training.trainer.TrainerCubeVisualMode
import com.example.training.trainer.TrainerLessonSpec
import com.example.training.trainer.TrainerLessonStage
import com.example.training.trainer.TrainerMethodTrackId
import com.example.training.trainer.TrainerNotationGroupId
import com.example.training.trainer.TrainerWorkspaceController
import kotlinx.coroutines.launch

class TrainingViewModel(
    private val trainingRepository: TrainingPreferencesRepository,
    private val solveRepository: SolveRepository,
    private val methodBookRepository: MethodBookPreferencesRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playgroundRepository: PlaygroundPreferencesRepository,
    private val scrambleService: ScrambleService,
    private val animateTurns: Boolean = true,
    private val monotonicNanos: () -> Long = { SystemClock.elapsedRealtimeNanos() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrainingUiState())
    val uiState: StateFlow<TrainingUiState> = _uiState.asStateFlow()

    private var animationIdCounter = 1L
    private var crossPresetCounter = 0
    private var inspectionPresetCounter = 0

    private var crossStartNanos: Long? = null
    private var f2lStartNanos: Long? = null
    private var llRecStartNanos: Long? = null
    private var llExecStartNanos: Long? = null
    private var llNextRollCounter: Int = 0
    private var execStartNanos: Long? = null
    private var inspectionExecStartNanos: Long? = null
    private var migratedTrainingOnStart: Boolean = false

    private var latestTimerSolves: List<SolveRecord> = emptyList()
    private var latestMethodBook: MethodBookProgressState = MethodBookProgressState()
    private var latestPreferredMethod: String = "CFOP"

    private var f2lDemoJob: Job? = null
    private var llDemoJob: Job? = null
    private var execDemoJob: Job? = null
    private var inspectionTimerJob: Job? = null
    private var liveStopwatchJob: Job? = null

    private val trainerController = TrainerWorkspaceController(
        scope = viewModelScope,
        trainingRepository = trainingRepository,
        buildTurnAnim = ::buildTurnAnim,
        readState = { _uiState.value.trainer },
        updateState = { transform -> _uiState.update { cur -> cur.copy(trainer = transform(cur.trainer)) } },
    )

    init {
        trainerController.startObservingProgress()
        viewModelScope.launch {
            combine(
                trainingRepository.progressState,
                solveRepository.solvesForEvent(CubeEvent.THREE.id),
                methodBookRepository.progressState,
                preferencesRepository.preferences,
                playgroundRepository.savedAlgorithms,
            ) { training, solves, methodBook, prefs, savedAlgs ->
                LoadedInputs(training, solves, methodBook, prefs.preferredMethod, savedAlgs)
            }.collect { input ->
                val effectiveTraining = TrainingCatalog.migrateLegacyProgressState(input.training)
                if (!migratedTrainingOnStart && effectiveTraining != input.training) {
                    migratedTrainingOnStart = true
                    trainingRepository.saveProgressState(effectiveTraining)
                } else {
                    migratedTrainingOnStart = true
                }
                latestTimerSolves = input.solves
                latestMethodBook = input.methodBook
                latestPreferredMethod = input.preferredMethod
                val analytics = TrainingStatsAndPlanEngine.compute(
                    training = effectiveTraining,
                    timerSolvesNewestFirst = input.solves,
                    methodBook = input.methodBook,
                    preferredMethod = input.preferredMethod,
                )
                val mergedDrills = buildExecutionDrills(input.savedAlgs)
                _uiState.update { cur ->
                    val activeDrill = mergedDrills.firstOrNull { it.id == cur.execution.selectedDrill.id }
                        ?: mergedDrills.first()
                    cur.copy(
                        isLoaded = true,
                        progress = effectiveTraining,
                        analytics = analytics,
                        execution = cur.execution.copy(
                            availableDrills = mergedDrills,
                            selectedDrill = activeDrill,
                        ),
                    )
                }
            }
        }

        // Seed initial workspaces cleanly so every tab is immediately ready
        viewModelScope.launch {
            generateNewCrossCase(TrainingDifficulty.EASY)
            selectF2lCase(TrainingCatalog.f2lCases.first().id)
            selectLastLayerCase(TrainingCatalog.lastLayerCases.first().id)
            selectExecutionDrill(TrainingCatalog.builtInExecutionDrills().first().id)
            startNewInspectionDrill(startCountdown = false)
        }
    }

    private data class LoadedInputs(
        val training: TrainingProgressState,
        val solves: List<SolveRecord>,
        val methodBook: MethodBookProgressState,
        val preferredMethod: String,
        val savedAlgs: List<SavedAlgorithm>,
    )

    private fun buildExecutionDrills(savedAlgs: List<SavedAlgorithm>): List<ExecutionDrillSpec> {
        val custom = savedAlgs.mapNotNull { saved ->
            val parsed = CubeState.parseMoveSequence(saved.notation, saved.cubeSize)
            if (parsed is MoveParseResult.Valid && parsed.moves.isNotEmpty()) {
                val inv = CubeState.invertNotation(saved.notation, saved.cubeSize).orEmpty()
                ExecutionDrillSpec(
                    id = "exec_saved_${saved.id}",
                    title = saved.name,
                    sourceLabel = "Playground Saved (${saved.cubeSize}×${saved.cubeSize})",
                    cubeSize = saved.cubeSize,
                    setupNotation = inv,
                    targetAlgorithm = saved.notation,
                    ergonomicNote = "Saved from your 3D Playground algorithm workspace.",
                    expectedObjective = ChallengeObjective.SOLVED_UP_TO_AUF,
                )
            } else null
        }
        return custom + TrainingCatalog.builtInExecutionDrills()
    }

    private fun animDurationMs(fast: Boolean = false): Long = when {
        !animateTurns -> 0L
        fast -> 150L
        else -> 210L
    }

    private fun buildTurnAnim(base: CubeState, move: ParsedCubeMove, fast: Boolean = false): ActiveTurnAnimation? {
        val dur = animDurationMs(fast)
        return if (dur <= 0L) null else ActiveTurnAnimation(
            id = animationIdCounter++,
            baseState = base,
            move = move,
            progress = 0f,
            durationMs = dur,
        )
    }

    fun selectTab(tab: TrainingTab) {
        stopAllDemoJobs()
        _uiState.update { it.copy(activeTab = tab, bannerMessage = null) }
    }

    fun setInteractionMode(mode: CubeInteractionMode) {
        _uiState.update { it.copy(interactionMode = mode) }
    }

    fun toggle2DNet() {
        _uiState.update { it.copy(show2DNet = !it.show2DNet) }
    }

    fun toggleFaceLabels() {
        _uiState.update { it.copy(showFaceLabels = !it.showFaceLabels) }
    }

    fun setNotationGuideVisible(visible: Boolean) {
        _uiState.update { it.copy(showNotationGuide = visible) }
    }

    fun updateCamera(camera: CameraState) {
        _uiState.update { it.copy(cameraState = camera) }
    }

    fun resetCamera() {
        _uiState.update { it.copy(cameraState = CameraState()) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    // ==================== SWIFT CUBE TRAINER (V2 WORKSPACE) ====================

    fun selectTrainerArea(area: TrainerArea) = trainerController.selectArea(area)
    fun showTrainerHomeOverview() = trainerController.showHomeOverview()
    fun selectTrainerAlgCollection(collection: TrainerAlgCollectionId) = trainerController.selectAlgCollection(collection)
    fun backToTrainerAlgCollections() = trainerController.backToAlgCollections()
    fun selectTrainerAlgGroupFilter(group: String?) = trainerController.selectAlgGroupFilter(group)
    fun setTrainerAlgSearchQuery(query: String) = trainerController.setAlgSearchQuery(query)
    fun selectTrainerMethodTrack(track: TrainerMethodTrackId) = trainerController.selectMethodTrack(track)
    fun backToTrainerMethodsList() = trainerController.backToMethodsList()
    fun selectTrainerNotationGroup(group: TrainerNotationGroupId) = trainerController.selectNotationGroup(group)
    fun openTrainerLesson(lesson: TrainerLessonSpec, trackLessons: List<TrainerLessonSpec>) = trainerController.openLesson(lesson, trackLessons)
    fun trainerCloseLesson() = trainerController.closeLesson()
    fun selectTrainerStage(stage: TrainerLessonStage) = trainerController.selectStage(stage)
    fun selectTrainerVisualMode(mode: TrainerCubeVisualMode) = trainerController.selectVisualMode(mode)
    fun trainerStepperReplay() = trainerController.stepperReplay()
    fun trainerStepperReverse() = trainerController.stepperReverse()
    fun trainerStepperPlayPause() = trainerController.stepperPlayPause()
    fun trainerStepperForward() = trainerController.stepperForward()
    fun trainerStepperJumpTo(stepIndex: Int) = trainerController.stepperJumpTo(stepIndex)
    fun trainerPracticeMove(token: String) = trainerController.practiceMove(token)
    fun trainerPracticeParsedMove(move: ParsedCubeMove) = trainerController.practiceParsedMove(move)
    fun trainerPracticeUndo() = trainerController.practiceUndo()
    fun trainerPracticeReset() = trainerController.practiceReset()
    fun trainerStartPllContinuation(fromPractice: Boolean) = trainerController.startPllContinuation(fromPractice)
    fun trainerExitPllContinuation() = trainerController.exitPllContinuation()
    fun trainerSetPllContPracticeMode(practiceMode: Boolean) = trainerController.setPllContinuationPracticeMode(practiceMode)
    fun trainerPllContReplay() = trainerController.pllContReplay()
    fun trainerPllContReverse() = trainerController.pllContReverse()
    fun trainerPllContPlayPause() = trainerController.pllContPlayPause()
    fun trainerPllContForward() = trainerController.pllContForward()
    fun trainerPllContJumpTo(stepIndex: Int) = trainerController.pllContJumpTo(stepIndex)
    fun trainerPllContMove(token: String) = trainerController.pllContMove(token)
    fun trainerPllContParsedMove(move: ParsedCubeMove) = trainerController.pllContParsedMove(move)
    fun trainerPllContUndo() = trainerController.pllContUndo()
    fun trainerPllContReset() = trainerController.pllContReset()
    fun submitTrainerQuizOption(optionIndex: Int) = trainerController.submitQuizOption(optionIndex)
    fun retryTrainerQuiz() = trainerController.retryQuiz()
    fun trainerPreviousLessonInTrack() = trainerController.previousLessonInTrack()
    fun trainerNextLessonInTrack() = trainerController.nextLessonInTrack()
    fun toggleTrainerFavorite(caseId: String) = trainerController.toggleFavoriteCase(caseId)
    fun trainerOpenOrReplayTour() = trainerController.openOrReplayTour()
    fun trainerTourBack() = trainerController.tourBack()
    fun trainerTourNextOrFinish() = trainerController.tourNextOrFinish()
    fun trainerTourSkip() = trainerController.tourSkip()
    fun trainerTourReplayDemo() = trainerController.replayTourStepDemo()

    // ==================== GOALS & RECOMMENDATIONS ====================

    fun updateGoals(
        dailyTarget: Int,
        weeklyTarget: Int,
        crossMoveTarget: Int,
        inspectionLimitSec: Int,
    ) {
        val clean = TrainingGoalConfig(
            dailySessionTarget = dailyTarget.coerceIn(1, 50),
            weeklySessionTarget = weeklyTarget.coerceIn(3, 250),
            crossMoveTarget = crossMoveTarget.coerceIn(4, 14),
            inspectionSecondsLimit = inspectionLimitSec.coerceIn(5, 30),
        )
        persistProgress { it.copy(goals = clean) }
        _uiState.update { it.copy(bannerMessage = "Training goals saved.") }
    }

    fun openRecommendation(rec: TrainingRecommendation) {
        rec.targetTab?.let { selectTab(it) }
        rec.targetCaseId?.let { cid ->
            if (TrainingCatalog.findF2lCase(cid) != null) {
                selectF2lCase(cid)
                selectF2lMode(DrillInteractionMode.PRACTICE)
            } else if (TrainingCatalog.findLastLayerCase(cid) != null) {
                selectLastLayerCase(cid)
                selectLastLayerMode(DrillInteractionMode.RECOGNIZE)
            }
        }
    }

    fun toggleFavoriteCase(caseId: String) {
        persistProgress { cur ->
            val next = cur.favoriteCaseIds.toMutableSet()
            if (!next.add(caseId)) next.remove(caseId)
            cur.copy(favoriteCaseIds = next)
        }
    }

    // ==================== PART 2: CROSS TRAINER ====================

    fun selectCrossDifficulty(difficulty: TrainingDifficulty) {
        viewModelScope.launch { generateNewCrossCase(difficulty) }
    }

    fun generateNewCrossCase(difficulty: TrainingDifficulty = _uiState.value.cross.difficulty) {
        viewModelScope.launch {
            crossStartNanos = null
            val idx = crossPresetCounter++
            val generated = CrossSolverEngine.generatePracticeCase(
                difficulty = difficulty,
                scrambleService = scrambleService,
                presetIndex = idx,
            )
            _uiState.update {
                it.copy(
                    cross = CrossTrainerState(
                        difficulty = difficulty,
                        displayScramble = generated.displayScramble,
                        isTnoodle = generated.isTnoodle,
                        initialCubeState = generated.initialState,
                        currentCubeState = generated.initialState,
                        optimalMoves = generated.optimalMoves,
                        userMoves = emptyList(),
                        phase = CrossPhase.INSPECT_PLAN,
                        elapsedMs = 0L,
                        hintsRevealed = 0,
                        activeAnimation = null,
                    ),
                )
            }
        }
    }

    fun retryCrossCase() {
        crossStartNanos = null
        _uiState.update { cur ->
            cur.copy(
                cross = cur.cross.copy(
                    currentCubeState = cur.cross.initialCubeState,
                    userMoves = emptyList(),
                    phase = CrossPhase.INSPECT_PLAN,
                    elapsedMs = 0L,
                    hintsRevealed = 0,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun startCrossExecution() {
        if (_uiState.value.cross.phase == CrossPhase.INSPECT_PLAN) {
            crossStartNanos = monotonicNanos()
            _uiState.update { it.copy(cross = it.cross.copy(phase = CrossPhase.EXECUTING)) }
        }
    }

    fun applyCrossMove(token: String) {
        val parsed = CubeState.parseSingleMove(token, 3) ?: return
        applyCrossParsedMove(parsed)
    }

    fun applyCrossParsedMove(move: ParsedCubeMove) {
        val curCross = _uiState.value.cross
        if (curCross.phase == CrossPhase.COMPLETED) return
        if (crossStartNanos == null) {
            crossStartNanos = monotonicNanos()
        }
        val base = curCross.currentCubeState
        val nextCube = base.applyParsedMoveImmutable(move)
        val nextMoves = curCross.userMoves + move
        val solved = CubeGoalEvaluator.evaluate(nextCube, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied
        val elapsedMs = crossStartNanos?.let { ((monotonicNanos() - it) / 1_000_000L).coerceAtLeast(1L) } ?: 0L

        _uiState.update {
            it.copy(
                cross = curCross.copy(
                    currentCubeState = nextCube,
                    userMoves = nextMoves,
                    phase = if (solved) CrossPhase.COMPLETED else CrossPhase.EXECUTING,
                    elapsedMs = elapsedMs,
                    activeAnimation = buildTurnAnim(base, move),
                ),
            )
        }

        if (solved) {
            crossStartNanos = null
            val optCount = curCross.optimalMoves.size.takeIf { it > 0 }
            val moveTarget = _uiState.value.progress.goals.crossMoveTarget
            val efficiencyScore = if (optCount != null && optCount > 0) {
                val excess = (nextMoves.size - optCount).coerceAtLeast(0)
                (100 - excess * 10).coerceIn(45, 100)
            } else {
                if (nextMoves.size <= moveTarget) 100 else (100 - (nextMoves.size - moveTarget) * 8).coerceIn(50, 95)
            }
            recordSession(
                category = TrainingCategory.CROSS,
                title = "Cross (${curCross.difficulty.label})",
                caseId = null,
                durationMs = elapsedMs,
                moveCount = nextMoves.size,
                optimalMoveCount = optCount,
                accuracyPct = efficiencyScore,
                passed = true,
                hintsUsed = curCross.hintsRevealed,
                detail = "${nextMoves.size} moves" + (optCount?.let { " · optimal $it HTM" } ?: ""),
                scramble = curCross.displayScramble,
            )
        }
    }

    fun undoCrossMove() {
        val curCross = _uiState.value.cross
        if (curCross.userMoves.isEmpty() || curCross.phase == CrossPhase.COMPLETED) return
        val remaining = curCross.userMoves.dropLast(1)
        var rebuilt = curCross.initialCubeState
        remaining.forEach { rebuilt = rebuilt.applyParsedMoveImmutable(it) }
        _uiState.update {
            it.copy(
                cross = curCross.copy(
                    currentCubeState = rebuilt,
                    userMoves = remaining,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun revealNextCrossHint() {
        _uiState.update { cur ->
            cur.copy(
                cross = cur.cross.copy(
                    hintsRevealed = (cur.cross.hintsRevealed + 1).coerceAtMost(3),
                ),
            )
        }
    }

    // ==================== PART 3: F2L TRAINER ====================

    fun selectF2lCase(caseId: String) {
        f2lDemoJob?.cancel()
        f2lStartNanos = null
        val spec = TrainingCatalog.findF2lCase(caseId) ?: return
        val initial = TrainingCatalog.initialState(3, spec.setupNotation)
        val parsedDemo = when (val res = CubeState.parseMoveSequence(spec.solutionNotation, 3)) {
            is MoveParseResult.Valid -> res.moves
            is MoveParseResult.Invalid -> emptyList()
        }
        val quizOptions = buildDeterministicOptions(spec.name, spec.recognitionDistractors, spec.id)
        _uiState.update {
            it.copy(
                f2l = F2lTrainerState(
                    selectedCase = spec,
                    mode = it.f2l.mode,
                    demoCubeState = initial,
                    demoMoves = parsedDemo,
                    demoStepIndex = 0,
                    isDemoPlaying = false,
                    practiceCubeState = initial,
                    practiceMoves = emptyList(),
                    hintsRevealed = 0,
                    elapsedMs = 0L,
                    isSolved = false,
                    recognitionOptions = quizOptions,
                    selectedRecognitionIndex = null,
                    recognitionSubmitted = false,
                    recognitionCorrect = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun selectF2lMode(mode: DrillInteractionMode) {
        f2lDemoJob?.cancel()
        f2lStartNanos = null
        val spec = _uiState.value.f2l.selectedCase
        val initial = TrainingCatalog.initialState(3, spec.setupNotation)
        val quizOptions = buildDeterministicOptions(spec.name, spec.recognitionDistractors, spec.id)
        _uiState.update {
            it.copy(
                f2l = it.f2l.copy(
                    mode = mode,
                    isDemoPlaying = false,
                    practiceCubeState = initial,
                    practiceMoves = emptyList(),
                    hintsRevealed = 0,
                    elapsedMs = 0L,
                    isSolved = false,
                    recognitionOptions = quizOptions,
                    selectedRecognitionIndex = null,
                    recognitionSubmitted = false,
                    recognitionCorrect = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun f2lPlayPauseDemo() {
        val state = _uiState.value.f2l
        if (state.isDemoPlaying) {
            f2lDemoJob?.cancel()
            _uiState.update { it.copy(f2l = it.f2l.copy(isDemoPlaying = false)) }
            return
        }
        if (state.demoStepIndex >= state.demoMoves.size) {
            f2lReplayDemo()
            return
        }
        _uiState.update { it.copy(f2l = it.f2l.copy(isDemoPlaying = true)) }
        f2lDemoJob = viewModelScope.launch {
            while (true) {
                val cur = _uiState.value.f2l
                if (!cur.isDemoPlaying || cur.demoStepIndex >= cur.demoMoves.size) {
                    _uiState.update { it.copy(f2l = it.f2l.copy(isDemoPlaying = false)) }
                    break
                }
                f2lStepForwardDemo()
                delay(520L)
            }
        }
    }

    fun f2lStepForwardDemo() {
        val cur = _uiState.value.f2l
        if (cur.demoStepIndex >= cur.demoMoves.size) return
        val move = cur.demoMoves[cur.demoStepIndex]
        val base = cur.demoCubeState
        val next = base.applyParsedMoveImmutable(move)
        _uiState.update {
            it.copy(
                f2l = cur.copy(
                    demoCubeState = next,
                    demoStepIndex = cur.demoStepIndex + 1,
                    activeAnimation = buildTurnAnim(base, move),
                ),
            )
        }
    }

    fun f2lStepBackDemo() {
        f2lDemoJob?.cancel()
        val cur = _uiState.value.f2l
        if (cur.demoStepIndex <= 0) return
        val targetStep = cur.demoStepIndex - 1
        var state = TrainingCatalog.initialState(3, cur.selectedCase.setupNotation)
        for (i in 0 until targetStep) {
            state = state.applyParsedMoveImmutable(cur.demoMoves[i])
        }
        _uiState.update {
            it.copy(
                f2l = cur.copy(
                    demoCubeState = state,
                    demoStepIndex = targetStep,
                    isDemoPlaying = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun f2lReplayDemo() {
        f2lDemoJob?.cancel()
        val spec = _uiState.value.f2l.selectedCase
        _uiState.update {
            it.copy(
                f2l = it.f2l.copy(
                    demoCubeState = TrainingCatalog.initialState(3, spec.setupNotation),
                    demoStepIndex = 0,
                    isDemoPlaying = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun submitF2lRecognitionAnswer(selectedIndex: Int) {
        val cur = _uiState.value.f2l
        if (cur.recognitionSubmitted) return
        val picked = cur.recognitionOptions.getOrNull(selectedIndex) ?: return
        val correct = picked == cur.selectedCase.name
        _uiState.update {
            it.copy(
                f2l = cur.copy(
                    selectedRecognitionIndex = selectedIndex,
                    recognitionSubmitted = true,
                    recognitionCorrect = correct,
                ),
            )
        }
        updateCaseStat(caseId = cur.selectedCase.id, isRecognition = true, success = correct)
        recordSession(
            category = TrainingCategory.F2L,
            title = "Recognize: ${cur.selectedCase.name}",
            caseId = cur.selectedCase.id,
            durationMs = 0L,
            accuracyPct = if (correct) 100 else 0,
            passed = correct,
            detail = if (correct) "Identified correctly" else "Picked: $picked",
        )
    }

    fun applyF2lMove(token: String) {
        val move = CubeState.parseSingleMove(token, 3) ?: return
        applyF2lParsedMove(move)
    }

    fun applyF2lParsedMove(move: ParsedCubeMove) {
        val cur = _uiState.value.f2l
        if (cur.isSolved) return
        if (f2lStartNanos == null) f2lStartNanos = monotonicNanos()
        val base = cur.practiceCubeState
        val next = base.applyParsedMoveImmutable(move)
        val moves = cur.practiceMoves + move
        val solved = CubeGoalEvaluator.evaluate(next, ChallengeObjective.F2L_SOLVED).isSatisfied
        val elapsedMs = f2lStartNanos?.let { ((monotonicNanos() - it) / 1_000_000L).coerceAtLeast(1L) } ?: 0L

        _uiState.update {
            it.copy(
                f2l = cur.copy(
                    practiceCubeState = next,
                    practiceMoves = moves,
                    elapsedMs = elapsedMs,
                    isSolved = solved,
                    activeAnimation = buildTurnAnim(base, move),
                ),
            )
        }

        if (solved) {
            f2lStartNanos = null
            val targetMoves = cur.demoMoves.size.coerceAtLeast(1)
            val penalty = (moves.size - targetMoves).coerceAtLeast(0) * 6 + cur.hintsRevealed * 10
            val acc = (100 - penalty).coerceIn(50, 100)
            updateCaseStat(
                caseId = cur.selectedCase.id,
                isRecognition = false,
                success = true,
                durationMs = elapsedMs,
                moves = moves.size,
            )
            recordSession(
                category = TrainingCategory.F2L,
                title = "${cur.mode.label}: ${cur.selectedCase.name}",
                caseId = cur.selectedCase.id,
                durationMs = elapsedMs,
                moveCount = moves.size,
                optimalMoveCount = targetMoves,
                accuracyPct = acc,
                passed = true,
                hintsUsed = cur.hintsRevealed,
                detail = "${moves.size} moves (reference $targetMoves)",
                scramble = cur.selectedCase.setupNotation,
            )
        }
    }

    fun undoF2lMove() {
        val cur = _uiState.value.f2l
        if (cur.practiceMoves.isEmpty() || cur.isSolved) return
        val rem = cur.practiceMoves.dropLast(1)
        var state = TrainingCatalog.initialState(3, cur.selectedCase.setupNotation)
        rem.forEach { state = state.applyParsedMoveImmutable(it) }
        _uiState.update {
            it.copy(f2l = cur.copy(practiceCubeState = state, practiceMoves = rem, activeAnimation = null))
        }
    }

    fun resetF2lAttempt() {
        f2lStartNanos = null
        val spec = _uiState.value.f2l.selectedCase
        _uiState.update {
            it.copy(
                f2l = it.f2l.copy(
                    practiceCubeState = TrainingCatalog.initialState(3, spec.setupNotation),
                    practiceMoves = emptyList(),
                    elapsedMs = 0L,
                    isSolved = false,
                    hintsRevealed = 0,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun revealNextF2lHint() {
        _uiState.update {
            val max = it.f2l.selectedCase.progressiveHints.size
            it.copy(f2l = it.f2l.copy(hintsRevealed = (it.f2l.hintsRevealed + 1).coerceAtMost(max)))
        }
    }

    // ==================== PART 4: OLL & PLL TRAINER ====================

    fun filteredLastLayerCases(state: TrainingUiState = _uiState.value): List<LastLayerTrainingCase> {
        val ll = state.lastLayer
        val stats = state.progress.caseStats
        val favs = state.progress.favoriteCaseIds
        return TrainingCatalog.lastLayerCases.filter { item ->
            val hidden = stats[item.id]?.isHidden == true
            val filterOk = when (ll.filter) {
                LastLayerFilter.ALL -> !hidden
                LastLayerFilter.OLL -> item.type == LastLayerCaseType.OLL && !hidden
                LastLayerFilter.PLL -> item.type == LastLayerCaseType.PLL && !hidden
                LastLayerFilter.TWO_LOOK -> item.isTwoLook && !hidden
                LastLayerFilter.FAVORITES -> item.id in favs && !hidden
                LastLayerFilter.HIDDEN -> hidden
            }
            val groupOk = ll.groupFilter == null || item.groupLabel == ll.groupFilter
            val statusOk = ll.statusFilter == null ||
                (stats[item.id]?.status ?: CaseLearningStatus.UNLEARNED) == ll.statusFilter
            filterOk && groupOk && statusOk
        }
    }

    fun setLastLayerFilter(filter: LastLayerFilter) {
        _uiState.update {
            it.copy(lastLayer = it.lastLayer.copy(filter = filter, groupFilter = null))
        }
        val visible = filteredLastLayerCases()
        if (visible.isNotEmpty() && visible.none { it.id == _uiState.value.lastLayer.selectedCase.id }) {
            selectLastLayerCase(visible.first().id)
        }
    }

    fun setLastLayerGroupFilter(group: String?) {
        val toggled = if (_uiState.value.lastLayer.groupFilter == group) null else group
        _uiState.update { it.copy(lastLayer = it.lastLayer.copy(groupFilter = toggled)) }
        val visible = filteredLastLayerCases()
        if (visible.isNotEmpty() && visible.none { it.id == _uiState.value.lastLayer.selectedCase.id }) {
            selectLastLayerCase(visible.first().id)
        }
    }

    fun setLastLayerStatusFilter(status: CaseLearningStatus?) {
        val toggled = if (_uiState.value.lastLayer.statusFilter == status) null else status
        _uiState.update { it.copy(lastLayer = it.lastLayer.copy(statusFilter = toggled)) }
        val visible = filteredLastLayerCases()
        if (visible.isNotEmpty() && visible.none { it.id == _uiState.value.lastLayer.selectedCase.id }) {
            selectLastLayerCase(visible.first().id)
        }
    }

    fun setLastLayerPracticeMode(mode: TrainingPracticeMode) {
        _uiState.update { it.copy(lastLayer = it.lastLayer.copy(practiceMode = mode)) }
    }

    fun setCaseLearningStatus(caseId: String, status: CaseLearningStatus) {
        val now = System.currentTimeMillis()
        persistProgress { cur ->
            val old = cur.caseStats[caseId] ?: CasePracticeStat(caseId = caseId)
            cur.copy(
                caseStats = cur.caseStats + (
                    caseId to old.copy(status = status, lastPracticedMs = now)
                ),
            )
        }
    }

    fun toggleCaseHidden(caseId: String) {
        persistProgress { cur ->
            val old = cur.caseStats[caseId] ?: CasePracticeStat(caseId = caseId)
            cur.copy(caseStats = cur.caseStats + (caseId to old.copy(isHidden = !old.isHidden)))
        }
    }

    fun nextLastLayerCase() {
        val state = _uiState.value
        val candidates = filteredLastLayerCases(state).ifEmpty {
            TrainingCatalog.lastLayerCases.filter { state.progress.caseStats[it.id]?.isHidden != true }
        }.ifEmpty { TrainingCatalog.lastLayerCases }
        val next = TrainingCatalog.selectNextLastLayerCase(
            candidates = candidates,
            currentId = state.lastLayer.selectedCase.id,
            mode = state.lastLayer.practiceMode,
            stats = state.progress.caseStats,
            randomRoll = llNextRollCounter++,
        ) ?: return
        selectLastLayerCase(next.id)
    }

    fun markLastLayerRecognized() {
        val cur = _uiState.value.lastLayer
        if (cur.isSolved || cur.recognitionElapsedMs != null) return
        val now = monotonicNanos()
        val recMs = llRecStartNanos?.let { ((now - it) / 1_000_000L).coerceAtLeast(1L) } ?: 1L
        if (llExecStartNanos == null) {
            llExecStartNanos = now
        }
        _uiState.update {
            it.copy(lastLayer = it.lastLayer.copy(recognitionElapsedMs = recMs))
        }
    }

    fun selectLastLayerCase(caseId: String) {
        llDemoJob?.cancel()
        llRecStartNanos = monotonicNanos()
        llExecStartNanos = null
        val spec = TrainingCatalog.findLastLayerCase(caseId) ?: return
        val initial = TrainingCatalog.initialState(3, spec.setupNotation)
        val parsedDemo = when (val res = CubeState.parseMoveSequence(spec.solutionNotation, 3)) {
            is MoveParseResult.Valid -> res.moves
            is MoveParseResult.Invalid -> emptyList()
        }
        val label = "${spec.code} · ${spec.name}"
        val options = buildDeterministicOptions(label, spec.distractors, spec.id)
        _uiState.update {
            it.copy(
                lastLayer = it.lastLayer.copy(
                    selectedCase = spec,
                    demoCubeState = initial,
                    demoMoves = parsedDemo,
                    demoStepIndex = 0,
                    isDemoPlaying = false,
                    practiceCubeState = initial,
                    practiceMoves = emptyList(),
                    hintsRevealed = 0,
                    elapsedMs = 0L,
                    recognitionElapsedMs = null,
                    executionElapsedMs = null,
                    lastTotalMs = null,
                    isSolved = false,
                    recognitionOptions = options,
                    selectedRecognitionIndex = null,
                    recognitionSubmitted = false,
                    recognitionCorrect = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun selectLastLayerMode(mode: DrillInteractionMode) {
        llDemoJob?.cancel()
        llRecStartNanos = monotonicNanos()
        llExecStartNanos = null
        val spec = _uiState.value.lastLayer.selectedCase
        val initial = TrainingCatalog.initialState(3, spec.setupNotation)
        val label = "${spec.code} · ${spec.name}"
        val options = buildDeterministicOptions(label, spec.distractors, spec.id)
        _uiState.update {
            it.copy(
                lastLayer = it.lastLayer.copy(
                    mode = mode,
                    isDemoPlaying = false,
                    practiceCubeState = initial,
                    practiceMoves = emptyList(),
                    hintsRevealed = 0,
                    elapsedMs = 0L,
                    recognitionElapsedMs = null,
                    executionElapsedMs = null,
                    lastTotalMs = null,
                    isSolved = false,
                    recognitionOptions = options,
                    selectedRecognitionIndex = null,
                    recognitionSubmitted = false,
                    recognitionCorrect = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun llPlayPauseDemo() {
        val state = _uiState.value.lastLayer
        if (state.isDemoPlaying) {
            llDemoJob?.cancel()
            _uiState.update { it.copy(lastLayer = it.lastLayer.copy(isDemoPlaying = false)) }
            return
        }
        if (state.demoStepIndex >= state.demoMoves.size) {
            llReplayDemo()
            return
        }
        _uiState.update { it.copy(lastLayer = it.lastLayer.copy(isDemoPlaying = true)) }
        llDemoJob = viewModelScope.launch {
            while (true) {
                val cur = _uiState.value.lastLayer
                if (!cur.isDemoPlaying || cur.demoStepIndex >= cur.demoMoves.size) {
                    _uiState.update { it.copy(lastLayer = it.lastLayer.copy(isDemoPlaying = false)) }
                    break
                }
                llStepForwardDemo()
                delay(480L)
            }
        }
    }

    fun llStepForwardDemo() {
        val cur = _uiState.value.lastLayer
        if (cur.demoStepIndex >= cur.demoMoves.size) return
        val move = cur.demoMoves[cur.demoStepIndex]
        val base = cur.demoCubeState
        val next = base.applyParsedMoveImmutable(move)
        _uiState.update {
            it.copy(
                lastLayer = cur.copy(
                    demoCubeState = next,
                    demoStepIndex = cur.demoStepIndex + 1,
                    activeAnimation = buildTurnAnim(base, move),
                ),
            )
        }
    }

    fun llStepBackDemo() {
        llDemoJob?.cancel()
        val cur = _uiState.value.lastLayer
        if (cur.demoStepIndex <= 0) return
        val target = cur.demoStepIndex - 1
        var state = TrainingCatalog.initialState(3, cur.selectedCase.setupNotation)
        for (i in 0 until target) state = state.applyParsedMoveImmutable(cur.demoMoves[i])
        _uiState.update {
            it.copy(
                lastLayer = cur.copy(
                    demoCubeState = state,
                    demoStepIndex = target,
                    isDemoPlaying = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun llReplayDemo() {
        llDemoJob?.cancel()
        val spec = _uiState.value.lastLayer.selectedCase
        _uiState.update {
            it.copy(
                lastLayer = it.lastLayer.copy(
                    demoCubeState = TrainingCatalog.initialState(3, spec.setupNotation),
                    demoStepIndex = 0,
                    isDemoPlaying = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun submitLastLayerRecognitionAnswer(index: Int) {
        val cur = _uiState.value.lastLayer
        if (cur.recognitionSubmitted) return
        val picked = cur.recognitionOptions.getOrNull(index) ?: return
        val expected = "${cur.selectedCase.code} · ${cur.selectedCase.name}"
        val correct = picked == expected
        val now = monotonicNanos()
        val recMs = llRecStartNanos?.let { ((now - it) / 1_000_000L).coerceAtLeast(1L) } ?: 1L
        _uiState.update {
            it.copy(
                lastLayer = cur.copy(
                    selectedRecognitionIndex = index,
                    recognitionSubmitted = true,
                    recognitionCorrect = correct,
                    recognitionElapsedMs = recMs,
                ),
            )
        }
        updateCaseStat(
            caseId = cur.selectedCase.id,
            isRecognition = true,
            success = correct,
            recognitionMs = recMs,
        )
        val cat = if (cur.selectedCase.type == LastLayerCaseType.OLL) TrainingCategory.OLL else TrainingCategory.PLL
        recordSession(
            category = cat,
            title = "Recognize: ${cur.selectedCase.code}",
            caseId = cur.selectedCase.id,
            durationMs = recMs,
            recognitionMs = recMs,
            accuracyPct = if (correct) 100 else 0,
            passed = correct,
            detail = if (correct) {
                "Spotted ${cur.selectedCase.code} in ${formatMs(recMs)}"
            } else {
                "Picked $picked (${formatMs(recMs)})"
            },
        )
    }

    fun applyLastLayerMove(token: String) {
        val move = CubeState.parseSingleMove(token, 3) ?: return
        applyLastLayerParsedMove(move)
    }

    fun applyLastLayerParsedMove(move: ParsedCubeMove) {
        val cur = _uiState.value.lastLayer
        if (cur.isSolved) return
        val now = monotonicNanos()
        var recordedRecMs = cur.recognitionElapsedMs
        if (llExecStartNanos == null) {
            if (recordedRecMs == null) {
                recordedRecMs = llRecStartNanos?.let { ((now - it) / 1_000_000L).coerceAtLeast(1L) }
            }
            llExecStartNanos = now
        }
        val base = cur.practiceCubeState
        val next = base.applyParsedMoveImmutable(move)
        val moves = cur.practiceMoves + move
        val solved = CubeGoalEvaluator.evaluate(next, cur.selectedCase.objective).isSatisfied
        val execMs = llExecStartNanos?.let { ((monotonicNanos() - it) / 1_000_000L).coerceAtLeast(1L) } ?: 0L
        val totalMs = (recordedRecMs ?: 0L) + execMs

        _uiState.update {
            it.copy(
                lastLayer = cur.copy(
                    practiceCubeState = next,
                    practiceMoves = moves,
                    elapsedMs = execMs,
                    recognitionElapsedMs = recordedRecMs,
                    executionElapsedMs = if (solved) execMs else cur.executionElapsedMs,
                    lastTotalMs = if (solved) totalMs else cur.lastTotalMs,
                    isSolved = solved,
                    activeAnimation = buildTurnAnim(base, move),
                ),
            )
        }

        if (solved) {
            llRecStartNanos = null
            llExecStartNanos = null
            val refCount = cur.demoMoves.size.coerceAtLeast(1)
            val acc = (100 - (moves.size - refCount).coerceAtLeast(0) * 5 - cur.hintsRevealed * 10).coerceIn(50, 100)
            updateCaseStat(
                caseId = cur.selectedCase.id,
                isRecognition = false,
                success = true,
                durationMs = execMs,
                moves = moves.size,
                recognitionMs = recordedRecMs,
                executionMs = execMs,
            )
            val cat = if (cur.selectedCase.type == LastLayerCaseType.OLL) TrainingCategory.OLL else TrainingCategory.PLL
            val recDetail = recordedRecMs?.let { "Rec ${formatMs(it)} · " }.orEmpty()
            recordSession(
                category = cat,
                title = "${cur.selectedCase.code} (${cur.mode.label})",
                caseId = cur.selectedCase.id,
                durationMs = totalMs,
                recognitionMs = recordedRecMs,
                executionMs = execMs,
                moveCount = moves.size,
                optimalMoveCount = refCount,
                accuracyPct = acc,
                passed = true,
                hintsUsed = cur.hintsRevealed,
                detail = "${recDetail}Exec ${formatMs(execMs)} · ${moves.size} moves · ${cur.selectedCase.name}",
                scramble = cur.selectedCase.setupNotation,
            )
        }
    }

    fun undoLastLayerMove() {
        val cur = _uiState.value.lastLayer
        if (cur.practiceMoves.isEmpty() || cur.isSolved) return
        val rem = cur.practiceMoves.dropLast(1)
        var state = TrainingCatalog.initialState(3, cur.selectedCase.setupNotation)
        rem.forEach { state = state.applyParsedMoveImmutable(it) }
        _uiState.update {
            it.copy(lastLayer = cur.copy(practiceCubeState = state, practiceMoves = rem, activeAnimation = null))
        }
    }

    fun resetLastLayerAttempt() {
        llRecStartNanos = monotonicNanos()
        llExecStartNanos = null
        val spec = _uiState.value.lastLayer.selectedCase
        _uiState.update {
            it.copy(
                lastLayer = it.lastLayer.copy(
                    practiceCubeState = TrainingCatalog.initialState(3, spec.setupNotation),
                    practiceMoves = emptyList(),
                    elapsedMs = 0L,
                    recognitionElapsedMs = null,
                    executionElapsedMs = null,
                    lastTotalMs = null,
                    isSolved = false,
                    hintsRevealed = 0,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun revealNextLastLayerHint() {
        _uiState.update {
            val max = it.lastLayer.selectedCase.progressiveHints.size
            it.copy(lastLayer = it.lastLayer.copy(hintsRevealed = (it.lastLayer.hintsRevealed + 1).coerceAtMost(max)))
        }
    }

    // ==================== PART 5: ALGORITHM EXECUTION TRAINER ====================

    fun selectExecutionDrill(drillId: String) {
        execDemoJob?.cancel()
        execStartNanos = null
        val normalizedId = when (drillId) {
            "exec_sune", "exec_oll_27_sune" -> "exec_oll_27"
            else -> drillId
        }
        val drill = _uiState.value.execution.availableDrills.firstOrNull { it.id == normalizedId } ?: return
        val parsed = when (val res = CubeState.parseMoveSequence(drill.targetAlgorithm, drill.cubeSize)) {
            is MoveParseResult.Valid -> res.moves
            is MoveParseResult.Invalid -> emptyList()
        }
        val initial = TrainingCatalog.initialState(drill.cubeSize, drill.setupNotation)
        _uiState.update {
            it.copy(
                execution = it.execution.copy(
                    selectedDrill = drill,
                    targetMoves = parsed,
                    demoCubeState = initial,
                    demoStepIndex = 0,
                    isDemoPlaying = false,
                    isRoundActive = false,
                    roundCubeState = initial,
                    roundMoves = emptyList(),
                    roundElapsedMs = 0L,
                    rounds = emptyList(),
                    lastRoundFeedback = null,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun execPlayPauseDemo() {
        val state = _uiState.value.execution
        if (state.isDemoPlaying) {
            execDemoJob?.cancel()
            _uiState.update { it.copy(execution = it.execution.copy(isDemoPlaying = false)) }
            return
        }
        if (state.demoStepIndex >= state.targetMoves.size) execReplayDemo()
        _uiState.update { it.copy(execution = it.execution.copy(isDemoPlaying = true)) }
        execDemoJob = viewModelScope.launch {
            while (true) {
                val cur = _uiState.value.execution
                if (!cur.isDemoPlaying || cur.demoStepIndex >= cur.targetMoves.size) {
                    _uiState.update { it.copy(execution = it.execution.copy(isDemoPlaying = false)) }
                    break
                }
                execStepForwardDemo()
                delay(420L)
            }
        }
    }

    fun execStepForwardDemo() {
        val cur = _uiState.value.execution
        if (cur.demoStepIndex >= cur.targetMoves.size) return
        val move = cur.targetMoves[cur.demoStepIndex]
        val base = cur.demoCubeState
        _uiState.update {
            it.copy(
                execution = cur.copy(
                    demoCubeState = base.applyParsedMoveImmutable(move),
                    demoStepIndex = cur.demoStepIndex + 1,
                    activeAnimation = buildTurnAnim(base, move, fast = true),
                ),
            )
        }
    }

    fun execReplayDemo() {
        execDemoJob?.cancel()
        val drill = _uiState.value.execution.selectedDrill
        _uiState.update {
            it.copy(
                execution = it.execution.copy(
                    demoCubeState = TrainingCatalog.initialState(drill.cubeSize, drill.setupNotation),
                    demoStepIndex = 0,
                    isDemoPlaying = false,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun startExecutionRound() {
        val drill = _uiState.value.execution.selectedDrill
        execStartNanos = monotonicNanos()
        _uiState.update {
            it.copy(
                execution = it.execution.copy(
                    isRoundActive = true,
                    roundCubeState = TrainingCatalog.initialState(drill.cubeSize, drill.setupNotation),
                    roundMoves = emptyList(),
                    roundElapsedMs = 0L,
                    lastRoundFeedback = null,
                    activeAnimation = null,
                ),
            )
        }
    }

    fun applyExecutionMove(token: String) {
        val drill = _uiState.value.execution.selectedDrill
        val move = CubeState.parseSingleMove(token, drill.cubeSize) ?: return
        applyExecutionParsedMove(move)
    }

    fun applyExecutionParsedMove(move: ParsedCubeMove) {
        val cur = _uiState.value.execution
        if (!cur.isRoundActive) {
            startExecutionRound()
        }
        val activeState = _uiState.value.execution
        val base = activeState.roundCubeState
        val next = base.applyParsedMoveImmutable(move)
        val moves = activeState.roundMoves + move
        val elapsedMs = execStartNanos?.let { ((monotonicNanos() - it) / 1_000_000L).coerceAtLeast(1L) } ?: 1L
        val goalOk = CubeGoalEvaluator.evaluate(next, activeState.selectedDrill.expectedObjective).isSatisfied
        val exactMatch = moves.map { it.canonicalToken } == activeState.targetMoves.map { it.canonicalToken }

        _uiState.update {
            it.copy(
                execution = activeState.copy(
                    roundCubeState = next,
                    roundMoves = moves,
                    roundElapsedMs = elapsedMs,
                    activeAnimation = buildTurnAnim(base, move, fast = true),
                ),
            )
        }

        if (exactMatch || (goalOk && moves.size >= activeState.targetMoves.size)) {
            completeExecutionRound(goalOk = goalOk, exactMatch = exactMatch, elapsedMs = elapsedMs, moves = moves)
        }
    }

    fun undoExecutionMove() {
        val cur = _uiState.value.execution
        if (!cur.isRoundActive || cur.roundMoves.isEmpty()) return
        val rem = cur.roundMoves.dropLast(1)
        var state = TrainingCatalog.initialState(cur.selectedDrill.cubeSize, cur.selectedDrill.setupNotation)
        rem.forEach { state = state.applyParsedMoveImmutable(it) }
        _uiState.update {
            it.copy(execution = cur.copy(roundCubeState = state, roundMoves = rem, activeAnimation = null))
        }
    }

    fun finishExecutionRoundManually() {
        val cur = _uiState.value.execution
        if (!cur.isRoundActive || cur.roundMoves.isEmpty()) return
        val elapsedMs = execStartNanos?.let { ((monotonicNanos() - it) / 1_000_000L).coerceAtLeast(1L) } ?: 1L
        val goalOk = CubeGoalEvaluator.evaluate(cur.roundCubeState, cur.selectedDrill.expectedObjective).isSatisfied
        val exactMatch = cur.roundMoves.map { it.canonicalToken } == cur.targetMoves.map { it.canonicalToken }
        completeExecutionRound(goalOk, exactMatch, elapsedMs, cur.roundMoves)
    }

    private fun completeExecutionRound(
        goalOk: Boolean,
        exactMatch: Boolean,
        elapsedMs: Long,
        moves: List<ParsedCubeMove>,
    ) {
        execStartNanos = null
        val cur = _uiState.value.execution
        val targetCount = cur.targetMoves.size.coerceAtLeast(1)
        val round = ExecutionRoundResult(
            roundNumber = cur.rounds.size + 1,
            durationMs = elapsedMs,
            moveCount = moves.size,
            targetMoveCount = targetCount,
            exactNotationMatch = exactMatch,
            goalReached = goalOk,
            enteredMoves = moves.map { it.raw },
        )
        val acc = when {
            exactMatch -> 100
            goalOk -> (100 - (moves.size - targetCount).coerceAtLeast(0) * 6).coerceIn(60, 95)
            else -> 35
        }
        val feedback = when {
            exactMatch -> "Round #${round.roundNumber}: Exact match in ${formatMs(elapsedMs)} (${round.moveCount} moves)."
            goalOk -> "Round #${round.roundNumber}: Goal solved via alternate path in ${formatMs(elapsedMs)} (${round.moveCount} vs $targetCount moves)."
            else -> "Round #${round.roundNumber}: Incomplete or mismatched move sequence (${moves.size}/$targetCount moves)."
        }

        _uiState.update {
            it.copy(
                execution = cur.copy(
                    isRoundActive = false,
                    rounds = cur.rounds + round,
                    lastRoundFeedback = feedback,
                ),
            )
        }
        recordSession(
            category = TrainingCategory.EXECUTION,
            title = "Execution: ${cur.selectedDrill.title}",
            caseId = cur.selectedDrill.id,
            durationMs = elapsedMs,
            moveCount = moves.size,
            optimalMoveCount = targetCount,
            accuracyPct = acc,
            passed = exactMatch || goalOk,
            detail = feedback,
            scramble = cur.selectedDrill.targetAlgorithm,
        )
    }

    fun clearExecutionRounds() {
        execStartNanos = null
        val drill = _uiState.value.execution.selectedDrill
        _uiState.update {
            it.copy(
                execution = it.execution.copy(
                    isRoundActive = false,
                    roundCubeState = TrainingCatalog.initialState(drill.cubeSize, drill.setupNotation),
                    roundMoves = emptyList(),
                    roundElapsedMs = 0L,
                    rounds = emptyList(),
                    lastRoundFeedback = null,
                ),
            )
        }
    }

    // ==================== PART 6: INSPECTION & PLANNING TRAINER ====================

    fun setInspectionMode(mode: InspectionDrillMode) {
        _uiState.update { it.copy(inspection = it.inspection.copy(mode = mode)) }
        startNewInspectionDrill(startCountdown = false)
    }

    fun setInspectionDifficulty(difficulty: TrainingDifficulty) {
        _uiState.update { it.copy(inspection = it.inspection.copy(difficulty = difficulty)) }
        startNewInspectionDrill(startCountdown = false)
    }

    fun setInspectionLimitSeconds(seconds: Int) {
        _uiState.update {
            it.copy(
                inspection = it.inspection.copy(
                    limitSeconds = seconds,
                    remainingInspectionMs = seconds * 1000L,
                ),
            )
        }
    }

    fun startNewInspectionDrill(startCountdown: Boolean = true) {
        inspectionTimerJob?.cancel()
        liveStopwatchJob?.cancel()
        inspectionExecStartNanos = null

        viewModelScope.launch {
            val curInsp = _uiState.value.inspection
            val limitMs = curInsp.limitSeconds * 1000L
            if (curInsp.mode == InspectionDrillMode.CROSS_PLAN) {
                val idx = inspectionPresetCounter++
                val generated = CrossSolverEngine.generatePracticeCase(
                    difficulty = curInsp.difficulty,
                    scrambleService = scrambleService,
                    presetIndex = idx,
                )
                _uiState.update {
                    it.copy(
                        inspection = curInsp.copy(
                            isInspecting = startCountdown,
                            isExecuting = false,
                            isCompleted = false,
                            timedOut = false,
                            remainingInspectionMs = limitMs,
                            executionElapsedMs = 0L,
                            scrambleText = generated.displayScramble,
                            targetCase = null,
                            llOptions = emptyList(),
                            selectedLlOption = null,
                            cubeState = generated.initialState,
                            optimalMoves = generated.optimalMoves,
                            userMoves = emptyList(),
                            plannedFirstMoveGuess = null,
                            resultSummary = null,
                            activeAnimation = null,
                        ),
                    )
                }
            } else {
                val cases = TrainingCatalog.lastLayerCases
                val chosen = cases[Math.floorMod(inspectionPresetCounter++, cases.size)]
                val options = buildDeterministicOptions("${chosen.code} · ${chosen.name}", chosen.distractors, chosen.id)
                _uiState.update {
                    it.copy(
                        inspection = curInsp.copy(
                            isInspecting = startCountdown,
                            isExecuting = false,
                            isCompleted = false,
                            timedOut = false,
                            remainingInspectionMs = limitMs,
                            executionElapsedMs = 0L,
                            scrambleText = chosen.setupNotation,
                            targetCase = chosen,
                            llOptions = options,
                            selectedLlOption = null,
                            cubeState = TrainingCatalog.initialState(3, chosen.setupNotation),
                            optimalMoves = emptyList(),
                            userMoves = emptyList(),
                            plannedFirstMoveGuess = null,
                            resultSummary = null,
                            activeAnimation = null,
                        ),
                    )
                }
            }
            if (startCountdown && curInsp.limitSeconds > 0) {
                beginInspectionCountdown()
            }
        }
    }

    fun startInspectionCountdown() {
        val cur = _uiState.value.inspection
        if (cur.isCompleted || cur.isExecuting) return
        _uiState.update {
            it.copy(
                inspection = cur.copy(
                    isInspecting = true,
                    remainingInspectionMs = cur.limitSeconds * 1000L,
                    timedOut = false,
                ),
            )
        }
        if (cur.limitSeconds > 0) {
            beginInspectionCountdown()
        }
    }

    private fun beginInspectionCountdown() {
        inspectionTimerJob?.cancel()
        val limitMs = _uiState.value.inspection.limitSeconds * 1000L
        if (limitMs <= 0L) return
        val startNanos = monotonicNanos()
        inspectionTimerJob = viewModelScope.launch {
            while (true) {
                val cur = _uiState.value.inspection
                if (!cur.isInspecting || cur.isExecuting || cur.isCompleted) break
                val elapsed = (monotonicNanos() - startNanos) / 1_000_000L
                val remaining = (limitMs - elapsed).coerceAtLeast(0L)
                _uiState.update { it.copy(inspection = it.inspection.copy(remainingInspectionMs = remaining)) }
                if (remaining == 0L) {
                    _uiState.update {
                        it.copy(
                            inspection = it.inspection.copy(
                                isInspecting = false,
                                isCompleted = true,
                                timedOut = true,
                                resultSummary = "Inspection expired (${cur.limitSeconds}s limit exceeded).",
                            ),
                        )
                    }
                    recordSession(
                        category = TrainingCategory.INSPECTION,
                        title = "Inspection Timeout (${cur.mode.label})",
                        durationMs = limitMs,
                        accuracyPct = 0,
                        passed = false,
                        detail = "Exceeded ${cur.limitSeconds}s inspection window",
                        scramble = cur.scrambleText,
                    )
                    break
                }
                delay(100L)
            }
        }
    }

    fun lockPlanAndStartCrossExecution(plannedFirstMove: String) {
        inspectionTimerJob?.cancel()
        val cur = _uiState.value.inspection
        if (cur.isCompleted) return
        inspectionExecStartNanos = monotonicNanos()
        _uiState.update {
            it.copy(
                inspection = cur.copy(
                    isInspecting = false,
                    isExecuting = true,
                    plannedFirstMoveGuess = plannedFirstMove,
                ),
            )
        }
    }

    fun applyInspectionMove(token: String) {
        val move = CubeState.parseSingleMove(token, 3) ?: return
        applyInspectionParsedMove(move)
    }

    fun applyInspectionParsedMove(move: ParsedCubeMove) {
        val cur = _uiState.value.inspection
        if (cur.mode != InspectionDrillMode.CROSS_PLAN || cur.isCompleted) return
        if (!cur.isExecuting) {
            lockPlanAndStartCrossExecution(cur.plannedFirstMoveGuess ?: move.raw)
        }
        val active = _uiState.value.inspection
        val base = active.cubeState
        val next = base.applyParsedMoveImmutable(move)
        val moves = active.userMoves + move
        val solved = CubeGoalEvaluator.evaluate(next, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied
        val elapsedMs = inspectionExecStartNanos?.let { ((monotonicNanos() - it) / 1_000_000L).coerceAtLeast(1L) } ?: 0L

        _uiState.update {
            it.copy(
                inspection = active.copy(
                    cubeState = next,
                    userMoves = moves,
                    executionElapsedMs = elapsedMs,
                    activeAnimation = buildTurnAnim(base, move),
                ),
            )
        }

        if (solved) {
            inspectionTimerJob?.cancel()
            inspectionExecStartNanos = null
            val optCount = active.optimalMoves.size.takeIf { it > 0 }
            val matchedPlan = active.plannedFirstMoveGuess != null &&
                moves.firstOrNull()?.raw == active.plannedFirstMoveGuess
            val summary = buildString {
                append("Cross solved in ${moves.size} moves (${formatMs(elapsedMs)})")
                if (optCount != null) append(" · optimal $optCount HTM")
                if (matchedPlan) append(" · Started with planned move!")
            }
            val acc = if (optCount != null && optCount > 0) {
                (100 - (moves.size - optCount).coerceAtLeast(0) * 10).coerceIn(50, 100)
            } else 90

            _uiState.update {
                it.copy(
                    inspection = _uiState.value.inspection.copy(
                        isExecuting = false,
                        isCompleted = true,
                        resultSummary = summary,
                    ),
                )
            }
            recordSession(
                category = TrainingCategory.INSPECTION,
                title = "Cross Plan & Execute",
                durationMs = elapsedMs,
                moveCount = moves.size,
                optimalMoveCount = optCount,
                accuracyPct = acc,
                passed = true,
                detail = summary,
                scramble = active.scrambleText,
            )
        }
    }

    fun submitInspectionRecognitionAnswer(index: Int) {
        inspectionTimerJob?.cancel()
        val cur = _uiState.value.inspection
        val target = cur.targetCase ?: return
        if (cur.isCompleted) return
        val picked = cur.llOptions.getOrNull(index) ?: return
        val expected = "${target.code} · ${target.name}"
        val correct = picked == expected
        val inspectUsedMs = ((cur.limitSeconds * 1000L) - cur.remainingInspectionMs).coerceAtLeast(100L)
        val summary = if (correct) {
            "Spotted $expected in ${formatMs(inspectUsedMs)}!"
        } else {
            "Selected \"$picked\". Actual case: $expected."
        }
        _uiState.update {
            it.copy(
                inspection = cur.copy(
                    isInspecting = false,
                    isCompleted = true,
                    selectedLlOption = index,
                    resultSummary = summary,
                ),
            )
        }
        recordSession(
            category = TrainingCategory.INSPECTION,
            title = "Inspection LL Sprint: ${target.code}",
            caseId = target.id,
            durationMs = inspectUsedMs,
            accuracyPct = if (correct) 100 else 0,
            passed = correct,
            detail = summary,
            scramble = cur.scrambleText,
        )
    }

    // ==================== PERSISTENCE HELPERS ====================

    private fun updateCaseStat(
        caseId: String,
        isRecognition: Boolean,
        success: Boolean,
        durationMs: Long? = null,
        moves: Int? = null,
        recognitionMs: Long? = null,
        executionMs: Long? = null,
    ) {
        val now = System.currentTimeMillis()
        persistProgress { cur ->
            val old = cur.caseStats[caseId] ?: CasePracticeStat(caseId = caseId)
            val promotedStatus = if (old.status == CaseLearningStatus.UNLEARNED) {
                CaseLearningStatus.LEARNING
            } else {
                old.status
            }
            val nextLastRec = recognitionMs?.takeIf { it > 0L } ?: old.lastRecMs
            val nextBestRec = if (recognitionMs != null && recognitionMs > 0L) {
                minOf(old.bestRecMs ?: Long.MAX_VALUE, recognitionMs)
            } else old.bestRecMs
            val nextTotalRec = old.totalRecMs + (recognitionMs?.takeIf { it > 0L } ?: 0L)
            val nextRecCount = old.recTimedCount + if (recognitionMs != null && recognitionMs > 0L) 1 else 0

            val nextLastExec = executionMs?.takeIf { it > 0L } ?: old.lastExecMs
            val nextBestExec = if (executionMs != null && executionMs > 0L) {
                minOf(old.bestExecMs ?: Long.MAX_VALUE, executionMs)
            } else old.bestExecMs
            val nextTotalExec = old.totalExecMs + (executionMs?.takeIf { it > 0L } ?: 0L)
            val nextExecCount = old.execTimedCount + if (executionMs != null && executionMs > 0L) 1 else 0

            val updated = if (isRecognition) {
                old.copy(
                    recognitionAttempts = old.recognitionAttempts + 1,
                    recognitionCorrect = old.recognitionCorrect + if (success) 1 else 0,
                    lastPracticedMs = now,
                    status = promotedStatus,
                    lastRecMs = nextLastRec,
                    bestRecMs = nextBestRec,
                    totalRecMs = nextTotalRec,
                    recTimedCount = nextRecCount,
                )
            } else {
                old.copy(
                    attempts = old.attempts + 1,
                    successes = old.successes + if (success) 1 else 0,
                    bestTimeMs = if (success && durationMs != null && durationMs > 0L) {
                        minOf(old.bestTimeMs ?: Long.MAX_VALUE, durationMs)
                    } else old.bestTimeMs,
                    bestMoves = if (success && moves != null && moves > 0) {
                        minOf(old.bestMoves ?: Int.MAX_VALUE, moves)
                    } else old.bestMoves,
                    lastPracticedMs = now,
                    status = promotedStatus,
                    lastRecMs = nextLastRec,
                    bestRecMs = nextBestRec,
                    totalRecMs = nextTotalRec,
                    recTimedCount = nextRecCount,
                    lastExecMs = nextLastExec,
                    bestExecMs = nextBestExec,
                    totalExecMs = nextTotalExec,
                    execTimedCount = nextExecCount,
                )
            }
            cur.copy(caseStats = cur.caseStats + (caseId to updated))
        }
    }

    private fun recordSession(
        category: TrainingCategory,
        title: String,
        caseId: String? = null,
        durationMs: Long,
        recognitionMs: Long? = null,
        executionMs: Long? = null,
        moveCount: Int = 0,
        optimalMoveCount: Int? = null,
        accuracyPct: Int? = null,
        passed: Boolean,
        hintsUsed: Int = 0,
        detail: String = "",
        scramble: String = "",
    ) {
        val now = System.currentTimeMillis()
        val entry = TrainingSessionRecord(
            id = UUID.randomUUID().toString().take(12),
            category = category,
            title = title,
            caseId = caseId,
            timestampMs = now,
            dateKey = LocalDate.now().toString(),
            durationMs = durationMs.coerceAtLeast(0L),
            recognitionMs = recognitionMs,
            executionMs = executionMs,
            moveCount = moveCount,
            optimalMoveCount = optimalMoveCount,
            accuracyPct = accuracyPct,
            passed = passed,
            hintsUsed = hintsUsed,
            detail = detail,
            scramble = scramble,
        )
        persistProgress { cur ->
            cur.copy(records = (listOf(entry) + cur.records).take(250))
        }
    }

    private fun persistProgress(transform: (TrainingProgressState) -> TrainingProgressState) {
        val next = transform(_uiState.value.progress)
        val recomputed = TrainingStatsAndPlanEngine.compute(
            training = next,
            timerSolvesNewestFirst = latestTimerSolves,
            methodBook = latestMethodBook,
            preferredMethod = latestPreferredMethod,
        )
        _uiState.update { cur ->
            cur.copy(
                progress = next,
                analytics = recomputed,
            )
        }
        viewModelScope.launch {
            trainingRepository.saveProgressState(next)
        }
    }

    private fun buildDeterministicOptions(
        correctLabel: String,
        distractors: List<String>,
        seedKey: String,
    ): List<String> {
        val unique = (listOf(correctLabel) + distractors).distinct().take(4)
        val shift = Math.floorMod(seedKey.hashCode(), unique.size.coerceAtLeast(1))
        return List(unique.size) { idx -> unique[(idx + shift) % unique.size] }
    }

    private fun stopAllDemoJobs() {
        f2lDemoJob?.cancel()
        llDemoJob?.cancel()
        execDemoJob?.cancel()
        inspectionTimerJob?.cancel()
        liveStopwatchJob?.cancel()
        trainerController.stopJobs()
    }

    override fun onCleared() {
        stopAllDemoJobs()
        super.onCleared()
    }

    companion object {
        fun formatMs(ms: Long): String {
            if (ms <= 0L) return "0.00s"
            val sec = ms / 1000.0
            return String.format(java.util.Locale.US, "%.2fs", sec)
        }
    }

    class Factory(
        private val trainingRepository: TrainingPreferencesRepository,
        private val solveRepository: SolveRepository,
        private val methodBookRepository: MethodBookPreferencesRepository,
        private val preferencesRepository: PreferencesRepository,
        private val playgroundRepository: PlaygroundPreferencesRepository,
        private val scrambleService: ScrambleService,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = TrainingViewModel(
            trainingRepository = trainingRepository,
            solveRepository = solveRepository,
            methodBookRepository = methodBookRepository,
            preferencesRepository = preferencesRepository,
            playgroundRepository = playgroundRepository,
            scrambleService = scrambleService,
        ) as T
    }
}
