package com.example.methodbook

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.UnrelatedPiecesMode
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.cube.ParsedCubeMove
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

enum class BeforeAfterMode(val label: String) {
    PLAYBACK("Playback"),
    BEFORE("Before"),
    AFTER("After"),
}

@Immutable
data class MethodBookUiState(
    val isLoaded: Boolean = false,
    val selectedTab: MethodBookTab = MethodBookTab.METHODS,
    val selectedMethod: LearningMethodId = LearningMethodId.BEGINNER_LBL,
    val selectedSubTrack: MethodSubTrack = MethodSubTrack.BEGINNER_CORE,
    val selectedCfopStage: CfopNormalStage? = null,
    val ollCourseDepth: LastLayerCourseDepth = LastLayerCourseDepth.TWO_LOOK,
    val pllCourseDepth: LastLayerCourseDepth = LastLayerCourseDepth.TWO_LOOK,
    val showNotationGuide: Boolean = false,
    val showFaceLabels: Boolean = true,
    val progress: MethodBookProgressState = MethodBookProgressState(),
    val todayDateKey: String = LocalDate.now().toString(),
    val dailyChallenge: MixedChallengeSpec = MethodBookCatalog.dailyChallengeForDate(),
    // Viewport / camera state shared cleanly
    val cameraState: CameraState = CameraState(),
    val show2DNet: Boolean = false,
    val interactionMode: CubeInteractionMode = CubeInteractionMode.ORBIT,
    val activeAnimation: ActiveTurnAnimation? = null,
    val highlightedFace: CubeFace? = null,
    // Active lesson workspace (null when browsing library)
    val activeLesson: LessonSpec? = null,
    val activeStage: LessonStage = LessonStage.STAGE_A_WATCH,
    val teachingSubStage: TeachingSubStage = TeachingSubStage.UNDERSTAND,
    val unrelatedPiecesMode: UnrelatedPiecesMode = UnrelatedPiecesMode.NORMAL,
    // Stage A — Watch & Understand (sub-stages 1 Understand, 2 Observe, 3 Demonstrate)
    val understandSpotterSelected: Int? = null,
    val understandSpotterSubmitted: Boolean = false,
    val observeSandboxState: CubeState? = null,
    val observeSandboxMoves: List<String> = emptyList(),
    val observeEvaluation: ObjectiveEvaluationResult? = null,
    val demoMoves: List<ParsedCubeMove> = emptyList(),
    val demoStepIndex: Int = 0,
    val demoPlaying: Boolean = false,
    val demoSpeedMs: Int = 550,
    val beforeAfterMode: BeforeAfterMode = BeforeAfterMode.PLAYBACK,
    val demoCubeState: CubeState = CubeState.solved(3),
    // Stage B — Guided Practice
    val guidedCubeState: CubeState = CubeState.solved(3),
    val guidedMoveIndex: Int = 0,
    val guidedMistakeCount: Int = 0,
    val guidedHintVisible: Boolean = false,
    val guidedFeedback: String? = null,
    val guidedLastWasError: Boolean = false,
    val guidedWrongMovePendingUndo: ParsedCubeMove? = null,
    val guidedCompletedThisRun: Boolean = false,
    // Stage C — Independent Challenge (NO solution revealed!)
    val challengeVariantIndex: Int = 0,
    val challengeCubeState: CubeState = CubeState.solved(3),
    val challengeUndoStack: List<CubeState> = emptyList(),
    val challengeMoveCount: Int = 0,
    val challengeHintTier: Int = 0,
    val challengeEvaluation: ObjectiveEvaluationResult? = null,
    val challengeCompletedThisRun: Boolean = false,
    // Stage D — Understanding Check
    val quizSelections: Map<String, Int> = emptyMap(),
    val quizSubmitted: Boolean = false,
    val quizScore: Int = 0,
    val quizTotal: Int = 0,
    // Algorithm Library filters & active algorithm drill modal
    val algorithmSearch: String = "",
    val algorithmMethodFilter: LearningMethodId? = null,
    val algorithmSubTrackFilter: MethodSubTrack? = null,
    val algorithmStageFilter: String? = null,
    val algorithmTwoLookOnly: Boolean = false,
    val algorithmFavoritesOnly: Boolean = false,
    val activeAlgorithm: AlgorithmEntry? = null,
    val activeAlgorithmPracticeMode: Boolean = false,
    val algMoves: List<ParsedCubeMove> = emptyList(),
    val algStepIndex: Int = 0,
    val algPlaying: Boolean = false,
    val algCubeState: CubeState = CubeState.solved(3),
    val algPracticeIndex: Int = 0,
    val algPracticeFeedback: String? = null,
    val algPracticeLastWasError: Boolean = false,
    val algPracticeCompleted: Boolean = false,
    // Mixed / Daily Challenge drill workspace
    val activeMixedChallenge: MixedChallengeSpec? = null,
    val activeMixedIsDaily: Boolean = false,
    val mixedQuizSelectedIndex: Int? = null,
    val mixedQuizSubmitted: Boolean = false,
    val mixedCubeState: CubeState = CubeState.solved(3),
    val mixedUndoStack: List<CubeState> = emptyList(),
    val mixedMoveCount: Int = 0,
    val mixedHintTier: Int = 0,
    val mixedEvaluation: ObjectiveEvaluationResult? = null,
    val mixedCompleted: Boolean = false,
    val bannerMessage: String? = null,
) {
    val activeChallengeVariant: ChallengeVariant?
        get() = activeLesson?.challengeVariants?.getOrNull(
            challengeVariantIndex.coerceIn(0, (activeLesson.challengeVariants.size - 1).coerceAtLeast(0)),
        )

    val activeLessonRecord: LessonProgressRecord?
        get() = activeLesson?.let { progress.lessonProgress[it.id] }

    val activeDemoStep: DemoMoveStep?
        get() {
            val lesson = activeLesson ?: return null
            if (lesson.demoSteps.isEmpty()) return null
            val idx = demoStepIndex.coerceIn(0, lesson.demoSteps.lastIndex)
            return lesson.demoSteps[idx]
        }

    val currentLessonCubeState: CubeState
        get() {
            val lesson = activeLesson ?: return demoCubeState
            return when (activeStage) {
                LessonStage.STAGE_A_WATCH -> when (beforeAfterMode) {
                    BeforeAfterMode.BEFORE -> {
                        if (teachingSubStage == TeachingSubStage.OBSERVE && observeSandboxState != null) {
                            observeSandboxState
                        } else {
                            MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
                        }
                    }
                    BeforeAfterMode.AFTER -> {
                        val base = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
                        demoMoves.fold(base) { acc, m -> acc.applyParsedMoveImmutable(m) }
                    }
                    BeforeAfterMode.PLAYBACK -> demoCubeState
                }
                LessonStage.STAGE_B_GUIDED -> guidedCubeState
                LessonStage.STAGE_C_CHALLENGE -> challengeCubeState
                LessonStage.STAGE_D_CHECK -> challengeCubeState
            }
        }
}

class MethodBookViewModel(
    private val repository: MethodBookPreferencesRepository,
    private val animateTurns: Boolean = true,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MethodBookUiState(
            todayDateKey = todayProvider().toString(),
            dailyChallenge = MethodBookCatalog.dailyChallengeForDate(todayProvider()),
        ),
    )
    val uiState: StateFlow<MethodBookUiState> = _uiState.asStateFlow()

    private var playJob: Job? = null
    private var algPlayJob: Job? = null
    private var animJob: Job? = null
    private var nextAnimId = 1L

    init {
        viewModelScope.launch {
            val loaded = repository.progressState.first()
            val migrated = MethodBookCatalog.migrateLegacyProgressState(loaded)
            val syncedAchievements = MethodBookCatalog.computeUnlockedAchievements(migrated)
            val repaired = if (syncedAchievements != migrated.unlockedAchievementIds) {
                migrated.copy(unlockedAchievementIds = syncedAchievements)
            } else {
                migrated
            }
            if (repaired != loaded) {
                repository.saveProgressState(repaired)
            }
            val date = todayProvider()
            _uiState.update {
                it.copy(
                    isLoaded = true,
                    progress = repaired,
                    todayDateKey = date.toString(),
                    dailyChallenge = MethodBookCatalog.dailyChallengeForDate(date),
                )
            }
        }
    }

    fun selectTab(tab: MethodBookTab) {
        stopAllPlayback()
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectMethod(methodId: LearningMethodId) {
        _uiState.update { cur ->
            val nextSub = if (cur.selectedSubTrack in methodId.subTracks) {
                cur.selectedSubTrack
            } else {
                methodId.subTracks.first()
            }
            cur.copy(
                selectedMethod = methodId,
                selectedSubTrack = nextSub,
                selectedCfopStage = if (methodId == LearningMethodId.CFOP) cur.selectedCfopStage else null,
            )
        }
    }

    fun selectSubTrack(subTrack: MethodSubTrack) {
        val parentMethod = MethodBookCatalog.orderedMethods.firstOrNull { subTrack in it.subTracks }
        _uiState.update { cur ->
            cur.copy(
                selectedMethod = parentMethod ?: cur.selectedMethod,
                selectedSubTrack = subTrack,
                selectedCfopStage = if (subTrack == MethodSubTrack.NORMAL_CFOP) cur.selectedCfopStage else null,
            )
        }
    }

    fun selectCfopStage(stage: CfopNormalStage?) {
        _uiState.update { it.copy(selectedCfopStage = stage) }
    }

    fun setOllCourseDepth(depth: LastLayerCourseDepth) {
        _uiState.update { it.copy(ollCourseDepth = depth) }
    }

    fun setPllCourseDepth(depth: LastLayerCourseDepth) {
        _uiState.update { it.copy(pllCourseDepth = depth) }
    }

    fun setNotationGuideVisible(visible: Boolean) {
        _uiState.update { it.copy(showNotationGuide = visible) }
    }

    fun toggleFaceLabels() {
        _uiState.update { it.copy(showFaceLabels = !it.showFaceLabels) }
    }

    fun setUnrelatedPiecesMode(mode: UnrelatedPiecesMode) {
        _uiState.update { it.copy(unrelatedPiecesMode = mode) }
    }

    fun toggleUnrelatedPiecesMode() {
        _uiState.update { cur ->
            val next = if (cur.unrelatedPiecesMode == UnrelatedPiecesMode.NORMAL) {
                UnrelatedPiecesMode.BLACK
            } else {
                UnrelatedPiecesMode.NORMAL
            }
            cur.copy(unrelatedPiecesMode = next)
        }
    }

    fun openFilteredAlgorithms(
        methodId: LearningMethodId?,
        stageTag: String?,
        twoLookOnly: Boolean = false,
    ) {
        stopAllPlayback()
        _uiState.update {
            it.copy(
                selectedTab = MethodBookTab.ALGORITHMS,
                algorithmMethodFilter = methodId,
                algorithmSubTrackFilter = null,
                algorithmStageFilter = stageTag,
                algorithmTwoLookOnly = twoLookOnly,
                algorithmFavoritesOnly = false,
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun toggle2DNet() {
        _uiState.update { it.copy(show2DNet = !it.show2DNet) }
    }

    fun setInteractionMode(mode: CubeInteractionMode) {
        _uiState.update { it.copy(interactionMode = mode) }
    }

    fun updateCamera(cameraState: CameraState) {
        _uiState.update { it.copy(cameraState = cameraState) }
    }

    fun resetCamera(appearance: CubeAppearanceConfig = CubeAppearanceConfig()) {
        _uiState.update {
            it.copy(
                cameraState = CameraState(
                    yawDeg = appearance.defaultYawDeg,
                    pitchDeg = appearance.defaultPitchDeg,
                    zoom = appearance.defaultZoom,
                ),
            )
        }
    }

    // ==================== LESSON OPENING & STAGE NAVIGATION ====================

    fun openLesson(lessonId: String, preferredStage: LessonStage? = null) {
        val lesson = MethodBookCatalog.findLesson(lessonId) ?: return
        stopAllPlayback()

        val existingRecord = _uiState.value.progress.lessonProgress[lesson.id]
        val startStage = preferredStage ?: existingRecord?.lastStage ?: LessonStage.STAGE_A_WATCH
        val moves = parseMoves(lesson.demoAlgorithm, lesson.cubeSize)
        val demoStart = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)

        val variantIdx = existingRecord?.let { rec ->
            val unsolvedIdx = lesson.challengeVariants.indexOfFirst { it.variantId !in rec.solvedVariantIds }
            if (unsolvedIdx >= 0) unsolvedIdx else 0
        } ?: 0
        val variant = lesson.challengeVariants.getOrNull(variantIdx)
        val challengeStart = if (variant != null) {
            MethodBookCatalog.initialState(lesson.cubeSize, variant.setupNotation)
        } else {
            CubeState.solved(lesson.cubeSize)
        }

        _uiState.update { state ->
            state.copy(
                selectedMethod = lesson.methodId,
                selectedSubTrack = lesson.subTrack,
                activeLesson = lesson,
                activeStage = startStage,
                teachingSubStage = TeachingSubStage.UNDERSTAND,
                understandSpotterSelected = null,
                understandSpotterSubmitted = false,
                observeSandboxState = demoStart,
                observeSandboxMoves = emptyList(),
                observeEvaluation = CubeGoalEvaluator.evaluate(demoStart, lesson.demoGoalObjective),
                demoMoves = moves,
                demoStepIndex = 0,
                demoPlaying = false,
                beforeAfterMode = BeforeAfterMode.PLAYBACK,
                demoCubeState = demoStart,
                guidedCubeState = demoStart,
                guidedMoveIndex = 0,
                guidedMistakeCount = 0,
                guidedHintVisible = false,
                guidedFeedback = "Perform move 1 of ${moves.size}: tap ${moves.firstOrNull()?.raw.orEmpty()} or turn the 3D cube face.",
                guidedLastWasError = false,
                guidedWrongMovePendingUndo = null,
                guidedCompletedThisRun = false,
                challengeVariantIndex = variantIdx,
                challengeCubeState = challengeStart,
                challengeUndoStack = emptyList(),
                challengeMoveCount = 0,
                challengeHintTier = 0,
                challengeEvaluation = variant?.let { CubeGoalEvaluator.evaluate(challengeStart, it.objective) },
                challengeCompletedThisRun = false,
                quizSelections = emptyMap(),
                quizSubmitted = false,
                quizScore = 0,
                quizTotal = lesson.understandingQuestions.size,
                highlightedFace = if (startStage == LessonStage.STAGE_A_WATCH) faceForMove(moves.firstOrNull()) else null,
            )
        }

        recordStageVisit(lesson.id, startStage)
    }

    fun closeLesson() {
        stopAllPlayback()
        _uiState.update {
            it.copy(
                activeLesson = null,
                highlightedFace = null,
                activeAnimation = null,
            )
        }
    }

    fun selectLessonStage(stage: LessonStage) {
        val lesson = _uiState.value.activeLesson ?: return
        stopAllPlayback()
        _uiState.update { state ->
            state.copy(
                activeStage = stage,
                beforeAfterMode = BeforeAfterMode.PLAYBACK,
                highlightedFace = if (stage == LessonStage.STAGE_A_WATCH && state.demoStepIndex < state.demoMoves.size) {
                    faceForMove(state.demoMoves[state.demoStepIndex])
                } else {
                    null
                },
            )
        }
        recordStageVisit(lesson.id, stage)
    }

    fun selectTeachingSubStage(subStage: TeachingSubStage) {
        val lesson = _uiState.value.activeLesson ?: return
        stopAllPlayback()
        _uiState.update { state ->
            state.copy(
                activeStage = LessonStage.STAGE_A_WATCH,
                teachingSubStage = subStage,
                beforeAfterMode = when (subStage) {
                    TeachingSubStage.OBSERVE -> BeforeAfterMode.BEFORE
                    TeachingSubStage.UNDERSTAND -> BeforeAfterMode.BEFORE
                    TeachingSubStage.DEMONSTRATE -> BeforeAfterMode.PLAYBACK
                },
                highlightedFace = if (subStage == TeachingSubStage.DEMONSTRATE && state.demoStepIndex < state.demoMoves.size) {
                    faceForMove(state.demoMoves[state.demoStepIndex])
                } else {
                    null
                },
            )
        }
        recordStageVisit(lesson.id, LessonStage.STAGE_A_WATCH)
    }

    fun toggleSavedLesson(lessonId: String) {
        updateProgress { prev ->
            val nextSaved = if (lessonId in prev.savedLessonIds) {
                prev.savedLessonIds - lessonId
            } else {
                prev.savedLessonIds + lessonId
            }
            prev.copy(savedLessonIds = nextSaved)
        }
    }

    fun flagLessonForReview(lessonId: String) {
        updateLessonRecord(lessonId) { rec ->
            rec.copy(needsReviewFlag = true, lastUpdatedMs = System.currentTimeMillis())
        }
        _uiState.update { it.copy(bannerMessage = "Flagged for targeted review.") }
    }

    private fun recordStageVisit(lessonId: String, stage: LessonStage) {
        updateLessonRecord(lessonId) { rec ->
            rec.copy(
                lastStage = stage,
                watchCompleted = rec.watchCompleted || stage == LessonStage.STAGE_A_WATCH,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
    }

    // ==================== STAGE A — WATCH & UNDERSTAND ====================

    fun setBeforeAfterMode(mode: BeforeAfterMode) {
        stopDemoPlayback()
        _uiState.update { it.copy(beforeAfterMode = mode) }
    }

    fun selectUnderstandSpotterOption(index: Int) {
        _uiState.update {
            it.copy(
                understandSpotterSelected = index,
                understandSpotterSubmitted = false,
            )
        }
    }

    fun submitUnderstandSpotter() {
        val state = _uiState.value
        if (state.understandSpotterSelected == null) return
        _uiState.update { it.copy(understandSpotterSubmitted = true) }
    }

    fun performObserveSandboxMove(token: String) {
        val lesson = _uiState.value.activeLesson ?: return
        val move = CubeState.parseSingleMove(token, lesson.cubeSize) ?: return
        performObserveSandboxParsedMove(move)
    }

    fun performObserveSandboxParsedMove(move: ParsedCubeMove) {
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        val base = state.observeSandboxState ?: MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
        val nextCube = base.applyParsedMoveImmutable(move)
        val eval = CubeGoalEvaluator.evaluate(nextCube, lesson.demoGoalObjective)
        val anim = if (animateTurns) {
            ActiveTurnAnimation(id = nextAnimId++, baseState = base, move = move, durationMs = 190L)
        } else null
        _uiState.update {
            it.copy(
                beforeAfterMode = BeforeAfterMode.BEFORE,
                observeSandboxState = nextCube,
                observeSandboxMoves = (it.observeSandboxMoves + move.raw).takeLast(24),
                observeEvaluation = eval,
                activeAnimation = anim,
            )
        }
    }

    fun resetObserveSandbox() {
        val lesson = _uiState.value.activeLesson ?: return
        val start = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
        _uiState.update {
            it.copy(
                beforeAfterMode = BeforeAfterMode.BEFORE,
                observeSandboxState = start,
                observeSandboxMoves = emptyList(),
                observeEvaluation = CubeGoalEvaluator.evaluate(start, lesson.demoGoalObjective),
            )
        }
    }

    fun setDemoSpeedMs(speedMs: Int) {
        _uiState.update { it.copy(demoSpeedMs = speedMs.coerceIn(220, 1200)) }
    }

    fun toggleDemoPlay() {
        if (_uiState.value.demoPlaying) {
            stopDemoPlayback()
            return
        }
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        if (state.demoStepIndex >= state.demoMoves.size) {
            replayDemoFromStart(startPlaying = true)
            return
        }
        _uiState.update { it.copy(demoPlaying = true, beforeAfterMode = BeforeAfterMode.PLAYBACK) }
        playJob?.cancel()
        playJob = viewModelScope.launch {
            while (_uiState.value.demoPlaying) {
                val cur = _uiState.value
                if (cur.demoStepIndex >= cur.demoMoves.size) {
                    markWatchCompleted(lesson.id)
                    _uiState.update { it.copy(demoPlaying = false, highlightedFace = null) }
                    break
                }
                stepDemoNextInternal(animate = animateTurns)
                delay(_uiState.value.demoSpeedMs.toLong())
            }
        }
    }

    fun stepDemoNext() {
        stopDemoPlayback()
        _uiState.update { it.copy(beforeAfterMode = BeforeAfterMode.PLAYBACK) }
        viewModelScope.launch {
            stepDemoNextInternal(animate = animateTurns)
        }
    }

    private fun stepDemoNextInternal(animate: Boolean) {
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        if (state.demoStepIndex >= state.demoMoves.size) {
            markWatchCompleted(lesson.id)
            return
        }
        val move = state.demoMoves[state.demoStepIndex]
        val base = state.demoCubeState
        val nextIdx = state.demoStepIndex + 1
        val nextState = base.applyParsedMoveImmutable(move)
        val nextMove = state.demoMoves.getOrNull(nextIdx)
        val anim = if (animate) {
            ActiveTurnAnimation(
                id = nextAnimId++,
                baseState = base,
                move = move,
                durationMs = (state.demoSpeedMs * 0.72f).toLong().coerceIn(140L, 600L),
            )
        } else null
        _uiState.update {
            it.copy(
                demoCubeState = nextState,
                demoStepIndex = nextIdx,
                highlightedFace = faceForMove(nextMove),
                activeAnimation = anim,
            )
        }
        if (nextIdx >= state.demoMoves.size) {
            markWatchCompleted(lesson.id)
        }
    }

    fun stepDemoPrev() {
        stopDemoPlayback()
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        if (state.demoStepIndex <= 0) return
        val targetStep = state.demoStepIndex - 1
        jumpDemoToStep(targetStep)
    }

    fun jumpDemoToStep(targetStep: Int) {
        stopDemoPlayback()
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        val clamped = targetStep.coerceIn(0, state.demoMoves.size)
        var rebuilt = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
        for (i in 0 until clamped) {
            rebuilt = rebuilt.applyParsedMoveImmutable(state.demoMoves[i])
        }
        _uiState.update {
            it.copy(
                beforeAfterMode = BeforeAfterMode.PLAYBACK,
                demoStepIndex = clamped,
                demoCubeState = rebuilt,
                highlightedFace = faceForMove(state.demoMoves.getOrNull(clamped)),
            )
        }
        if (clamped >= state.demoMoves.size) {
            markWatchCompleted(lesson.id)
        }
    }

    fun replayDemoFromStart(startPlaying: Boolean = false) {
        stopDemoPlayback()
        val lesson = _uiState.value.activeLesson ?: return
        val startState = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
        _uiState.update { state ->
            state.copy(
                beforeAfterMode = BeforeAfterMode.PLAYBACK,
                demoStepIndex = 0,
                demoCubeState = startState,
                highlightedFace = faceForMove(state.demoMoves.firstOrNull()),
            )
        }
        if (startPlaying) toggleDemoPlay()
    }

    private fun markWatchCompleted(lessonId: String) {
        updateLessonRecord(lessonId) { rec ->
            if (rec.watchCompleted) rec else rec.copy(watchCompleted = true, lastUpdatedMs = System.currentTimeMillis())
        }
    }

    // ==================== STAGE B — GUIDED PRACTICE ====================

    fun resetGuidedPractice() {
        val lesson = _uiState.value.activeLesson ?: return
        val startState = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
        val firstToken = _uiState.value.demoMoves.firstOrNull()?.raw.orEmpty()
        _uiState.update {
            it.copy(
                guidedCubeState = startState,
                guidedMoveIndex = 0,
                guidedMistakeCount = 0,
                guidedHintVisible = false,
                guidedFeedback = "Reset to start. Perform move 1: $firstToken.",
                guidedLastWasError = false,
                guidedWrongMovePendingUndo = null,
                guidedCompletedThisRun = false,
            )
        }
    }

    fun toggleGuidedHint() {
        _uiState.update { it.copy(guidedHintVisible = !it.guidedHintVisible) }
    }

    fun undoGuidedMistake() {
        val state = _uiState.value
        val wrong = state.guidedWrongMovePendingUndo ?: return
        val inv = wrong.inverse()
        val restored = state.guidedCubeState.applyParsedMoveImmutable(inv)
        val expected = state.demoMoves.getOrNull(state.guidedMoveIndex)?.raw.orEmpty()
        _uiState.update {
            it.copy(
                guidedCubeState = restored,
                guidedWrongMovePendingUndo = null,
                guidedLastWasError = false,
                guidedFeedback = "Mistake undone. Next expected move: $expected.",
            )
        }
    }

    fun performGuidedMove(token: String) {
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        val move = CubeState.parseSingleMove(token, lesson.cubeSize) ?: return
        performGuidedParsedMove(move)
    }

    fun performGuidedParsedMove(move: ParsedCubeMove) {
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        if (state.guidedCompletedThisRun) return

        // If learner left an uncorrected mistake on the cube, check whether they manually reversed it!
        val pendingWrong = state.guidedWrongMovePendingUndo
        if (pendingWrong != null) {
            if (move.canonicalToken == pendingWrong.inverse().canonicalToken) {
                undoGuidedMistake()
                return
            }
            _uiState.update {
                it.copy(
                    guidedLastWasError = true,
                    guidedFeedback = "First undo '${pendingWrong.raw}' (tap Undo Mistake or turn ${pendingWrong.inverse().raw}) before continuing.",
                )
            }
            return
        }

        val expected = state.demoMoves.getOrNull(state.guidedMoveIndex) ?: return
        val matches = move.canonicalToken == expected.canonicalToken ||
            (move.axis == expected.axis && move.startLayer == expected.startLayer && move.layerCount == expected.layerCount && move.turns == expected.turns)

        val nextCube = state.guidedCubeState.applyParsedMoveImmutable(move)
        val anim = if (animateTurns) {
            ActiveTurnAnimation(id = nextAnimId++, baseState = state.guidedCubeState, move = move, durationMs = 200L)
        } else null
        if (matches) {
            val nextIdx = state.guidedMoveIndex + 1
            val finished = nextIdx >= state.demoMoves.size
            val stepReason = lesson.demoSteps.getOrNull(state.guidedMoveIndex)?.purposeNote.orEmpty()
            val feedback = if (finished) {
                "Guided Practice complete with ${state.guidedMistakeCount} mistake(s)! Now prove your independence in Stage C on a fresh cube state."
            } else {
                val upcoming = state.demoMoves[nextIdx].raw
                "Correct (${move.raw}): $stepReason Next move: $upcoming."
            }

            _uiState.update {
                it.copy(
                    guidedCubeState = nextCube,
                    guidedMoveIndex = nextIdx,
                    guidedHintVisible = false,
                    guidedLastWasError = false,
                    guidedWrongMovePendingUndo = null,
                    guidedCompletedThisRun = finished,
                    guidedFeedback = feedback,
                    activeAnimation = anim,
                )
            }

            if (finished) {
                val bestErr = minOf(
                    _uiState.value.progress.lessonProgress[lesson.id]?.guidedBestMistakes ?: Int.MAX_VALUE,
                    state.guidedMistakeCount,
                )
                updateLessonRecord(
                    lessonId = lesson.id,
                    historyTitle = "Guided Practice · ${lesson.title}",
                    historyDetail = "Completed all ${state.demoMoves.size} moves (${state.guidedMistakeCount} mistake(s)).",
                ) { rec ->
                    rec.copy(
                        guidedCompleted = true,
                        guidedBestMistakes = bestErr,
                        lastStage = LessonStage.STAGE_C_CHALLENGE,
                        lastUpdatedMs = System.currentTimeMillis(),
                    )
                }
            }
        } else {
            val newMistakes = state.guidedMistakeCount + 1
            val stepPurpose = lesson.demoSteps.getOrNull(state.guidedMoveIndex)?.purposeNote ?: "align this step cleanly"
            val mistakeMsg = "You turned '${move.raw}' instead of '${expected.raw}'. This move diverges from the goal ($stepPurpose). Tap Undo Mistake or turn ${move.inverse().raw}."
            _uiState.update {
                it.copy(
                    guidedCubeState = nextCube,
                    guidedMistakeCount = newMistakes,
                    guidedLastWasError = true,
                    guidedWrongMovePendingUndo = move,
                    guidedFeedback = mistakeMsg,
                )
            }
        }
    }

    // ==================== STAGE C — INDEPENDENT CHALLENGE ====================

    fun selectChallengeVariant(index: Int) {
        val lesson = _uiState.value.activeLesson ?: return
        if (lesson.challengeVariants.isEmpty()) return
        val safeIdx = index.coerceIn(0, lesson.challengeVariants.lastIndex)
        val variant = lesson.challengeVariants[safeIdx]
        val startState = MethodBookCatalog.initialState(lesson.cubeSize, variant.setupNotation)
        _uiState.update {
            it.copy(
                challengeVariantIndex = safeIdx,
                challengeCubeState = startState,
                challengeUndoStack = emptyList(),
                challengeMoveCount = 0,
                challengeHintTier = 0,
                challengeEvaluation = CubeGoalEvaluator.evaluate(startState, variant.objective),
                challengeCompletedThisRun = false,
            )
        }
    }

    fun resetChallengeVariant() {
        selectChallengeVariant(_uiState.value.challengeVariantIndex)
    }

    fun requestChallengeHint() {
        val state = _uiState.value
        val variant = state.activeChallengeVariant ?: return
        val lesson = state.activeLesson ?: return
        if (state.challengeHintTier >= variant.progressiveHints.size) return
        val nextTier = state.challengeHintTier + 1
        _uiState.update { it.copy(challengeHintTier = nextTier) }
        updateLessonRecord(lesson.id) { rec ->
            rec.copy(
                hintsUsedTotal = rec.hintsUsedTotal + 1,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
    }

    fun performChallengeMove(token: String) {
        val lesson = _uiState.value.activeLesson ?: return
        val move = CubeState.parseSingleMove(token, lesson.cubeSize) ?: return
        performChallengeParsedMove(move)
    }

    fun performChallengeParsedMove(move: ParsedCubeMove) {
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        val variant = state.activeChallengeVariant ?: return
        if (state.challengeCompletedThisRun) return

        val nextCube = state.challengeCubeState.applyParsedMoveImmutable(move)
        val nextCount = state.challengeMoveCount + 1
        val eval = CubeGoalEvaluator.evaluate(nextCube, variant.objective)
        val anim = if (animateTurns) {
            ActiveTurnAnimation(id = nextAnimId++, baseState = state.challengeCubeState, move = move, durationMs = 190L)
        } else null

        _uiState.update {
            it.copy(
                challengeUndoStack = (it.challengeUndoStack + state.challengeCubeState).takeLast(60),
                challengeCubeState = nextCube,
                challengeMoveCount = nextCount,
                challengeEvaluation = eval,
                challengeCompletedThisRun = eval.isSatisfied,
                activeAnimation = anim,
            )
        }

        if (eval.isSatisfied) {
            val cleanRun = state.challengeHintTier == 0
            updateLessonRecord(
                lessonId = lesson.id,
                historyTitle = "Independent Challenge · ${variant.title}",
                historyDetail = "Solved in $nextCount move(s)${if (cleanRun) " with 0 hints" else " (${state.challengeHintTier} hint(s))"}.",
            ) { rec ->
                val prevBest = rec.bestChallengeMoves
                val newBest = if (prevBest == null || nextCount < prevBest) nextCount else prevBest
                rec.copy(
                    independentCompletions = rec.independentCompletions + 1,
                    cleanChallengeCompletions = rec.cleanChallengeCompletions + if (cleanRun) 1 else 0,
                    solvedVariantIds = rec.solvedVariantIds + variant.variantId,
                    bestChallengeMoves = newBest,
                    lastStage = LessonStage.STAGE_D_CHECK,
                    lastUpdatedMs = System.currentTimeMillis(),
                )
            }
        }
    }

    fun undoChallengeMove() {
        val state = _uiState.value
        val variant = state.activeChallengeVariant ?: return
        val prev = state.challengeUndoStack.lastOrNull() ?: return
        _uiState.update {
            it.copy(
                challengeCubeState = prev,
                challengeUndoStack = it.challengeUndoStack.dropLast(1),
                challengeMoveCount = (it.challengeMoveCount - 1).coerceAtLeast(0),
                challengeEvaluation = CubeGoalEvaluator.evaluate(prev, variant.objective),
                challengeCompletedThisRun = false,
            )
        }
    }

    // ==================== STAGE D — UNDERSTANDING CHECK ====================

    fun selectQuizAnswer(questionId: String, optionIndex: Int) {
        _uiState.update { state ->
            state.copy(
                quizSelections = state.quizSelections + (questionId to optionIndex),
                quizSubmitted = false,
            )
        }
    }

    fun submitUnderstandingCheck() {
        val state = _uiState.value
        val lesson = state.activeLesson ?: return
        val questions = lesson.understandingQuestions
        if (questions.isEmpty()) return

        val score = questions.count { q -> state.quizSelections[q.id] == q.correctOptionIndex }
        val total = questions.size
        val passed = score == total

        _uiState.update {
            it.copy(
                quizSubmitted = true,
                quizScore = score,
                quizTotal = total,
            )
        }

        updateLessonRecord(
            lessonId = lesson.id,
            historyTitle = "Understanding Check · ${lesson.title}",
            historyDetail = if (passed) {
                "Passed ($score/$total concepts verified)."
            } else {
                "Scored $score/$total — flagged for conceptual review."
            },
        ) { rec ->
            rec.copy(
                understandingPassed = passed || (rec.understandingPassed && passed),
                lastQuizScore = score,
                lastQuizTotal = total,
                needsReviewFlag = !passed,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
    }

    // ==================== ALGORITHM LIBRARY ====================

    fun updateAlgorithmSearch(query: String) {
        _uiState.update { it.copy(algorithmSearch = query) }
    }

    fun setAlgorithmMethodFilter(methodId: LearningMethodId?) {
        _uiState.update { it.copy(algorithmMethodFilter = methodId, algorithmSubTrackFilter = null) }
    }

    fun setAlgorithmSubTrackFilter(subTrack: MethodSubTrack?) {
        _uiState.update { it.copy(algorithmSubTrackFilter = subTrack) }
    }

    fun setAlgorithmStageFilter(stageTag: String?) {
        _uiState.update { it.copy(algorithmStageFilter = stageTag) }
    }

    fun toggleAlgorithmTwoLookOnly() {
        _uiState.update { it.copy(algorithmTwoLookOnly = !it.algorithmTwoLookOnly) }
    }

    fun toggleAlgorithmFavoritesFilter() {
        _uiState.update { it.copy(algorithmFavoritesOnly = !it.algorithmFavoritesOnly) }
    }

    fun toggleFavoriteAlgorithm(algorithmId: String) {
        updateProgress { prev ->
            val next = if (algorithmId in prev.favoriteAlgorithmIds) {
                prev.favoriteAlgorithmIds - algorithmId
            } else {
                prev.favoriteAlgorithmIds + algorithmId
            }
            prev.copy(favoriteAlgorithmIds = next)
        }
    }

    fun toggleSavedAlgorithm(algorithmId: String) {
        updateProgress { prev ->
            val next = if (algorithmId in prev.savedAlgorithmIds) {
                prev.savedAlgorithmIds - algorithmId
            } else {
                prev.savedAlgorithmIds + algorithmId
            }
            prev.copy(savedAlgorithmIds = next)
        }
    }

    fun openAlgorithmDetail(algorithmId: String, startInPractice: Boolean = false) {
        val alg = MethodBookCatalog.findAlgorithm(algorithmId) ?: return
        stopAlgPlayback()
        val parsed = parseMoves(alg.notation, alg.cubeSize)
        val start = MethodBookCatalog.initialState(alg.cubeSize, alg.setupNotation)
        _uiState.update {
            it.copy(
                activeAlgorithm = alg,
                activeAlgorithmPracticeMode = startInPractice,
                algMoves = parsed,
                algStepIndex = 0,
                algPlaying = false,
                algCubeState = start,
                algPracticeIndex = 0,
                algPracticeFeedback = if (startInPractice) "Perform move 1: ${parsed.firstOrNull()?.raw.orEmpty()}" else null,
                algPracticeLastWasError = false,
                algPracticeCompleted = false,
                highlightedFace = if (!startInPractice) faceForMove(parsed.firstOrNull()) else null,
            )
        }
    }

    fun closeAlgorithmDetail() {
        stopAlgPlayback()
        _uiState.update {
            it.copy(
                activeAlgorithm = null,
                algPlaying = false,
                highlightedFace = null,
            )
        }
    }

    fun setAlgorithmPracticeMode(practice: Boolean) {
        val alg = _uiState.value.activeAlgorithm ?: return
        stopAlgPlayback()
        val start = MethodBookCatalog.initialState(alg.cubeSize, alg.setupNotation)
        val parsed = _uiState.value.algMoves
        _uiState.update {
            it.copy(
                activeAlgorithmPracticeMode = practice,
                algStepIndex = 0,
                algCubeState = start,
                algPracticeIndex = 0,
                algPracticeFeedback = if (practice) "Perform move 1: ${parsed.firstOrNull()?.raw.orEmpty()}" else null,
                algPracticeLastWasError = false,
                algPracticeCompleted = false,
                highlightedFace = if (!practice) faceForMove(parsed.firstOrNull()) else null,
            )
        }
    }

    fun toggleAlgorithmPlay() {
        if (_uiState.value.algPlaying) {
            stopAlgPlayback()
            return
        }
        val state = _uiState.value
        val alg = state.activeAlgorithm ?: return
        if (state.algStepIndex >= state.algMoves.size) {
            val start = MethodBookCatalog.initialState(alg.cubeSize, alg.setupNotation)
            _uiState.update { it.copy(algStepIndex = 0, algCubeState = start) }
        }
        _uiState.update { it.copy(algPlaying = true) }
        algPlayJob?.cancel()
        algPlayJob = viewModelScope.launch {
            while (_uiState.value.algPlaying) {
                val cur = _uiState.value
                if (cur.algStepIndex >= cur.algMoves.size) {
                    _uiState.update { it.copy(algPlaying = false, highlightedFace = null) }
                    break
                }
                val move = cur.algMoves[cur.algStepIndex]
                val nextIdx = cur.algStepIndex + 1
                val anim = if (animateTurns) {
                    ActiveTurnAnimation(id = nextAnimId++, baseState = cur.algCubeState, move = move, durationMs = 340L)
                } else null
                _uiState.update {
                    it.copy(
                        algCubeState = cur.algCubeState.applyParsedMoveImmutable(move),
                        algStepIndex = nextIdx,
                        highlightedFace = faceForMove(cur.algMoves.getOrNull(nextIdx)),
                        activeAnimation = anim,
                    )
                }
                delay(450L)
            }
        }
    }

    fun stepAlgorithmNext() {
        stopAlgPlayback()
        val cur = _uiState.value
        if (cur.algStepIndex >= cur.algMoves.size) return
        val move = cur.algMoves[cur.algStepIndex]
        val nextIdx = cur.algStepIndex + 1
        _uiState.update {
            it.copy(
                algCubeState = cur.algCubeState.applyParsedMoveImmutable(move),
                algStepIndex = nextIdx,
                highlightedFace = faceForMove(cur.algMoves.getOrNull(nextIdx)),
            )
        }
    }

    fun restartAlgorithmDemo() {
        stopAlgPlayback()
        val alg = _uiState.value.activeAlgorithm ?: return
        val start = MethodBookCatalog.initialState(alg.cubeSize, alg.setupNotation)
        _uiState.update { state ->
            state.copy(
                algStepIndex = 0,
                algCubeState = start,
                highlightedFace = faceForMove(state.algMoves.firstOrNull()),
            )
        }
    }

    fun performAlgorithmPracticeMove(token: String) {
        val state = _uiState.value
        val alg = state.activeAlgorithm ?: return
        if (state.algPracticeCompleted) return
        val move = CubeState.parseSingleMove(token, alg.cubeSize) ?: return
        val expected = state.algMoves.getOrNull(state.algPracticeIndex) ?: return

        if (move.canonicalToken == expected.canonicalToken) {
            val nextCube = state.algCubeState.applyParsedMoveImmutable(move)
            val nextIdx = state.algPracticeIndex + 1
            val done = nextIdx >= state.algMoves.size
            _uiState.update {
                it.copy(
                    algCubeState = nextCube,
                    algPracticeIndex = nextIdx,
                    algPracticeLastWasError = false,
                    algPracticeCompleted = done,
                    algPracticeFeedback = if (done) {
                        "Verified ${alg.name} cleanly!"
                    } else {
                        "Nice! Next: ${state.algMoves[nextIdx].raw}"
                    },
                )
            }
            if (done) {
                updateProgress(
                    historyTitle = "Practiced Algorithm · ${alg.name}",
                    historyDetail = "${alg.notation} (${alg.methodId.title})",
                ) { prev ->
                    prev.copy(practicedAlgorithmIds = prev.practicedAlgorithmIds + alg.id)
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    algPracticeLastWasError = true,
                    algPracticeFeedback = "Expected '${expected.raw}', not '${move.raw}'. Try '${expected.raw}' to stay on case.",
                )
            }
        }
    }

    // ==================== MIXED PRACTICE & DAILY CHALLENGES ====================

    fun openMixedChallenge(challengeId: String, isDaily: Boolean = false) {
        val spec = MethodBookCatalog.mixedChallenges.firstOrNull { it.id == challengeId } ?: return
        stopAllPlayback()
        val start = MethodBookCatalog.initialState(spec.cubeSize, spec.setupNotation)
        _uiState.update {
            it.copy(
                activeMixedChallenge = spec,
                activeMixedIsDaily = isDaily,
                mixedQuizSelectedIndex = null,
                mixedQuizSubmitted = false,
                mixedCubeState = start,
                mixedUndoStack = emptyList(),
                mixedMoveCount = 0,
                mixedHintTier = 0,
                mixedEvaluation = spec.objective?.let { obj -> CubeGoalEvaluator.evaluate(start, obj) },
                mixedCompleted = false,
            )
        }
    }

    fun closeMixedChallenge() {
        _uiState.update { it.copy(activeMixedChallenge = null) }
    }

    fun selectMixedQuizOption(idx: Int) {
        _uiState.update { it.copy(mixedQuizSelectedIndex = idx, mixedQuizSubmitted = false) }
    }

    fun submitMixedQuiz() {
        val state = _uiState.value
        val spec = state.activeMixedChallenge ?: return
        val chosen = state.mixedQuizSelectedIndex ?: return
        val correct = chosen == spec.correctOptionIndex
        _uiState.update {
            it.copy(
                mixedQuizSubmitted = true,
                mixedCompleted = correct,
            )
        }
        if (correct) {
            markMixedChallengeCompleted(spec, state.activeMixedIsDaily, "Recognized ${spec.title}")
        }
    }

    fun requestMixedHint() {
        val state = _uiState.value
        val spec = state.activeMixedChallenge ?: return
        if (state.mixedHintTier >= spec.progressiveHints.size) return
        _uiState.update { it.copy(mixedHintTier = it.mixedHintTier + 1) }
    }

    fun performMixedChallengeMove(token: String) {
        val state = _uiState.value
        val spec = state.activeMixedChallenge ?: return
        val obj = spec.objective ?: return
        if (state.mixedCompleted) return
        val move = CubeState.parseSingleMove(token, spec.cubeSize) ?: return
        val nextCube = state.mixedCubeState.applyParsedMoveImmutable(move)
        val eval = CubeGoalEvaluator.evaluate(nextCube, obj)
        val nextMoves = state.mixedMoveCount + 1
        _uiState.update {
            it.copy(
                mixedUndoStack = (it.mixedUndoStack + state.mixedCubeState).takeLast(60),
                mixedCubeState = nextCube,
                mixedMoveCount = nextMoves,
                mixedEvaluation = eval,
                mixedCompleted = eval.isSatisfied,
            )
        }
        if (eval.isSatisfied) {
            markMixedChallengeCompleted(
                spec = spec,
                isDaily = state.activeMixedIsDaily,
                detail = "Solved ${spec.title} independently in $nextMoves move(s).",
            )
        }
    }

    fun undoMixedChallengeMove() {
        val state = _uiState.value
        val spec = state.activeMixedChallenge ?: return
        val obj = spec.objective ?: return
        val prev = state.mixedUndoStack.lastOrNull() ?: return
        _uiState.update {
            it.copy(
                mixedCubeState = prev,
                mixedUndoStack = it.mixedUndoStack.dropLast(1),
                mixedMoveCount = (it.mixedMoveCount - 1).coerceAtLeast(0),
                mixedEvaluation = CubeGoalEvaluator.evaluate(prev, obj),
                mixedCompleted = false,
            )
        }
    }

    fun resetMixedChallenge() {
        val state = _uiState.value
        val spec = state.activeMixedChallenge ?: return
        openMixedChallenge(spec.id, isDaily = state.activeMixedIsDaily)
    }

    private fun markMixedChallengeCompleted(
        spec: MixedChallengeSpec,
        isDaily: Boolean,
        detail: String,
    ) {
        val dateKey = _uiState.value.todayDateKey
        updateProgress(
            historyTitle = if (isDaily) "Daily Challenge · ${spec.title}" else "Challenge · ${spec.title}",
            historyDetail = detail,
        ) { prev ->
            prev.copy(
                completedChallengeIds = prev.completedChallengeIds + spec.id,
                dailyChallengeCompletedDates = if (isDaily) {
                    prev.dailyChallengeCompletedDates + dateKey
                } else {
                    prev.dailyChallengeCompletedDates
                },
            )
        }
    }

    // ==================== PERSISTENCE & ANIMATION HELPERS ====================

    private fun updateLessonRecord(
        lessonId: String,
        historyTitle: String? = null,
        historyDetail: String? = null,
        transform: (LessonProgressRecord) -> LessonProgressRecord,
    ) {
        updateProgress(historyTitle, historyDetail) { prev ->
            val current = prev.lessonProgress[lessonId] ?: LessonProgressRecord(lessonId = lessonId)
            val updated = transform(current)
            prev.copy(lessonProgress = prev.lessonProgress + (lessonId to updated))
        }
    }

    private fun updateProgress(
        historyTitle: String? = null,
        historyDetail: String? = null,
        transform: (MethodBookProgressState) -> MethodBookProgressState,
    ) {
        var nextStateSnapshot: MethodBookProgressState? = null
        _uiState.update { cur ->
            val transformed = transform(cur.progress)
            val updatedHistory = if (historyTitle != null) {
                (
                    listOf(
                        LearningHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            timestampMs = System.currentTimeMillis(),
                            title = historyTitle,
                            detail = historyDetail.orEmpty(),
                        ),
                    ) + transformed.history
                    ).take(60)
            } else {
                transformed.history
            }
            val withHistory = transformed.copy(history = updatedHistory)
            val achievements = MethodBookCatalog.computeUnlockedAchievements(withHistory)
            val finalProgress = withHistory.copy(unlockedAchievementIds = achievements)
            nextStateSnapshot = finalProgress
            cur.copy(progress = finalProgress)
        }
        val toSave = nextStateSnapshot ?: return
        viewModelScope.launch {
            repository.saveProgressState(toSave)
        }
    }

    private fun runTurnAnimation(base: CubeState, move: ParsedCubeMove, totalMs: Int) {
        if (!animateTurns || totalMs <= 40) return
        val anim = ActiveTurnAnimation(
            id = nextAnimId++,
            baseState = base,
            move = move,
            durationMs = totalMs.toLong(),
        )
        _uiState.update { it.copy(activeAnimation = anim) }
    }

    private fun stopDemoPlayback() {
        playJob?.cancel()
        playJob = null
        _uiState.update { it.copy(demoPlaying = false) }
    }

    private fun stopAlgPlayback() {
        algPlayJob?.cancel()
        algPlayJob = null
        _uiState.update { it.copy(algPlaying = false) }
    }

    private fun stopAllPlayback() {
        stopDemoPlayback()
        stopAlgPlayback()
        animJob?.cancel()
        _uiState.update { it.copy(activeAnimation = null) }
    }

    private fun parseMoves(notation: String, cubeSize: Int): List<ParsedCubeMove> =
        when (val res = CubeState.parseMoveSequence(notation, cubeSize)) {
            is MoveParseResult.Valid -> res.moves
            is MoveParseResult.Invalid -> emptyList()
        }

    private fun faceForMove(move: ParsedCubeMove?): CubeFace? = when (move?.axis) {
        'U' -> CubeFace.U
        'R' -> CubeFace.R
        'F' -> CubeFace.F
        'D' -> CubeFace.D
        'L' -> CubeFace.L
        'B' -> CubeFace.B
        else -> null
    }

    class Factory(
        private val repository: MethodBookPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MethodBookViewModel(repository = repository) as T
        }
    }
}
