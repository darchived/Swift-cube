package com.example.training.trainer

import com.example.cubingdata.MatchedPllContinuation
import com.example.cubingdata.VerifiedCubeMath
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.playground.ActiveTurnAnimation
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.cube.ParsedCubeMove
import com.example.training.TrainingPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Modular state & animation controller for the rebuilt SWIFT CUBE Trainer workspace
 * (8-step animated onboarding tour, 3 independent areas, 2D/3D stepper with animated Reverse,
 * hands-on cube practice, and Knowledge Check mastery gating).
 */
internal class TrainerWorkspaceController(
    private val scope: CoroutineScope,
    private val trainingRepository: TrainingPreferencesRepository,
    private val buildTurnAnim: (CubeState, ParsedCubeMove, Boolean) -> ActiveTurnAnimation?,
    private val readState: () -> TrainerWorkspaceUiState,
    private val updateState: ((TrainerWorkspaceUiState) -> TrainerWorkspaceUiState) -> Unit,
) {
    private var stepperPlayJob: Job? = null
    private var tourAnimJob: Job? = null
    private var hasInitializedTour = false

    fun startObservingProgress() {
        scope.launch {
            trainingRepository.trainerProgressState.collectLatest { progress ->
                updateState { cur ->
                    val shouldAutoOpenTour = if (!hasInitializedTour) {
                        hasInitializedTour = true
                        !progress.onboardingCompleted
                    } else {
                        cur.isTourOpen
                    }
                    val idx = cur.tourStepIndex
                    val step = TrainerCatalog.onboardingSteps.getOrNull(idx)
                    val seedStep = step != null && shouldAutoOpenTour && (!hasInitializedTour || cur.tourDemoMoves.isEmpty())
                    cur.copy(
                        progress = progress,
                        isTourOpen = shouldAutoOpenTour,
                        tourCubeState = if (seedStep) {
                            TrainerCatalog.initialCubeState(step.setupNotation)
                        } else cur.tourCubeState,
                        tourDemoMoves = if (seedStep) {
                            parseMoves(step.demoMovesNotation)
                        } else cur.tourDemoMoves,
                    )
                }
                if (readState().isTourOpen && readState().tourDemoStepIndex == 0 && readState().tourDemoMoves.isNotEmpty()) {
                    launchTourStepDemo()
                }
            }
        }
    }

    fun stopJobs() {
        stepperPlayJob?.cancel()
        tourAnimJob?.cancel()
        updateState { cur ->
            cur.copy(
                isStepperPlaying = false,
                tourIsAnimating = false,
                pllContinuation = cur.pllContinuation?.copy(isStepperPlaying = false),
            )
        }
    }

    fun selectArea(area: TrainerArea) {
        stopJobs()
        updateState {
            it.copy(
                area = area,
                activeLesson = null,
                pllContinuation = null,
                isHomeOverviewVisible = false,
                isCollectionDetailOpen = false,
                isMethodDetailOpen = false,
            )
        }
    }

    fun showHomeOverview() {
        stopJobs()
        updateState {
            it.copy(
                activeLesson = null,
                pllContinuation = null,
                isHomeOverviewVisible = true,
                isCollectionDetailOpen = false,
                isMethodDetailOpen = false,
            )
        }
    }

    fun selectAlgCollection(collection: TrainerAlgCollectionId) {
        updateState {
            it.copy(
                selectedAlgCollection = collection,
                isCollectionDetailOpen = true,
                isHomeOverviewVisible = false,
                selectedAlgGroupFilter = null,
            )
        }
    }

    fun backToAlgCollections() {
        updateState {
            it.copy(
                isCollectionDetailOpen = false,
                selectedAlgGroupFilter = null,
                algSearchQuery = "",
            )
        }
    }

    fun selectAlgGroupFilter(group: String?) {
        updateState { it.copy(selectedAlgGroupFilter = group) }
    }

    fun setAlgSearchQuery(query: String) {
        updateState { it.copy(algSearchQuery = query) }
    }

    fun selectMethodTrack(track: TrainerMethodTrackId) {
        updateState {
            it.copy(
                selectedMethodTrack = track,
                isMethodDetailOpen = true,
                isHomeOverviewVisible = false,
            )
        }
    }

    fun backToMethodsList() {
        updateState { it.copy(isMethodDetailOpen = false) }
    }

    fun selectNotationGroup(group: TrainerNotationGroupId) {
        updateState { it.copy(selectedNotationGroup = group, isHomeOverviewVisible = false) }
    }

    fun openLesson(lesson: TrainerLessonSpec, trackLessons: List<TrainerLessonSpec>) {
        stopJobs()
        val initial = TrainerCatalog.initialCubeState(lesson.setupNotation)
        val moves = parseMoves(lesson.solutionNotation)
        val alreadyPassed = readState().progress.isQuizPassed(lesson)
        updateState { cur ->
            cur.copy(
                activeLesson = lesson,
                activeTrackLessons = trackLessons,
                stage = TrainerLessonStage.STAGE_1_GOAL,
                stepperCubeState = initial,
                stepperMoves = moves,
                stepperIndex = 0,
                isStepperPlaying = false,
                stepperMatchedPll = null,
                practiceCubeState = initial,
                practiceMoves = emptyList(),
                practiceSolved = TrainerCatalog.evaluateLessonGoal(initial, lesson).isSatisfied,
                practiceMatchedPll = null,
                pllContinuation = null,
                quizSelectedOption = null,
                quizSubmitted = false,
                quizPassed = alreadyPassed,
                activeAnimation = null,
            )
        }
    }

    fun closeLesson() {
        stopJobs()
        updateState {
            it.copy(
                activeLesson = null,
                pllContinuation = null,
                stepperMatchedPll = null,
                practiceMatchedPll = null,
                activeAnimation = null,
            )
        }
    }

    fun selectStage(stage: TrainerLessonStage) {
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        if (stage == TrainerLessonStage.STAGE_6_SUMMARY && !cur.quizPassed && !cur.progress.isLessonCompleted(lesson)) {
            return
        }
        stepperPlayJob?.cancel()
        updateState {
            it.copy(
                stage = stage,
                isStepperPlaying = false,
                pllContinuation = it.pllContinuation?.copy(isStepperPlaying = false),
                activeAnimation = null,
            )
        }
    }

    fun selectVisualMode(mode: TrainerCubeVisualMode) {
        if (mode == TrainerCubeVisualMode.VIEW_2D) {
            stepperPlayJob?.cancel()
        }
        updateState {
            it.copy(
                visualMode = mode,
                isStepperPlaying = if (mode == TrainerCubeVisualMode.VIEW_2D) false else it.isStepperPlaying,
                pllContinuation = if (mode == TrainerCubeVisualMode.VIEW_2D) {
                    it.pllContinuation?.copy(isStepperPlaying = false)
                } else {
                    it.pllContinuation
                },
            )
        }
    }

    // ==================== 3D ANIMATED STEPPER ====================

    private fun detectPllIfOllLesson(state: CubeState, lesson: TrainerLessonSpec?): MatchedPllContinuation? {
        if (lesson == null) return null
        val isOll = lesson.objective == ChallengeObjective.OLL_FULL_FACE_SOLVED ||
            lesson.collectionId == TrainerAlgCollectionId.OLL ||
            lesson.collectionId == TrainerAlgCollectionId.TWO_LOOK_OLL
        if (!isOll) return null
        return VerifiedCubeMath.matchPostOllPll(state)
    }

    fun stepperReplay() {
        stepperPlayJob?.cancel()
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        val initial = TrainerCatalog.initialCubeState(lesson.setupNotation)
        updateState {
            it.copy(
                stepperCubeState = initial,
                stepperIndex = 0,
                isStepperPlaying = false,
                stepperMatchedPll = null,
                pllContinuation = null,
                activeAnimation = null,
            )
        }
    }

    fun stepperForward() {
        val cur = readState()
        if (cur.stepperIndex >= cur.stepperMoves.size) return
        val move = cur.stepperMoves[cur.stepperIndex]
        val base = cur.stepperCubeState
        val next = base.applyParsedMoveImmutable(move)
        val nextIdx = cur.stepperIndex + 1
        val matchedPll = if (nextIdx >= cur.stepperMoves.size) detectPllIfOllLesson(next, cur.activeLesson) else null
        updateState {
            it.copy(
                stepperCubeState = next,
                stepperIndex = nextIdx,
                stepperMatchedPll = matchedPll,
                activeAnimation = buildTurnAnim(base, move, false),
            )
        }
    }

    fun stepperReverse() {
        stepperPlayJob?.cancel()
        val cur = readState()
        if (cur.stepperIndex <= 0) return
        val prevMove = cur.stepperMoves[cur.stepperIndex - 1]
        val invMove = prevMove.inverse()
        val base = cur.stepperCubeState
        val targetState = base.applyParsedMoveImmutable(invMove)
        updateState {
            it.copy(
                stepperCubeState = targetState,
                stepperIndex = cur.stepperIndex - 1,
                isStepperPlaying = false,
                stepperMatchedPll = null,
                activeAnimation = buildTurnAnim(base, invMove, false),
            )
        }
    }

    fun stepperPlayPause() {
        val cur = readState()
        if (cur.visualMode == TrainerCubeVisualMode.VIEW_2D) return
        if (cur.isStepperPlaying) {
            stepperPlayJob?.cancel()
            updateState { it.copy(isStepperPlaying = false) }
            return
        }
        if (cur.stepperIndex >= cur.stepperMoves.size) {
            stepperReplay()
        }
        updateState { it.copy(isStepperPlaying = true) }
        stepperPlayJob = scope.launch {
            while (true) {
                val state = readState()
                if (!state.isStepperPlaying || state.stepperIndex >= state.stepperMoves.size) {
                    updateState { it.copy(isStepperPlaying = false) }
                    break
                }
                stepperForward()
                delay(460L)
            }
        }
    }

    fun stepperJumpTo(targetIndex: Int) {
        stepperPlayJob?.cancel()
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        val clamped = targetIndex.coerceIn(0, cur.stepperMoves.size)
        var state = TrainerCatalog.initialCubeState(lesson.setupNotation)
        for (i in 0 until clamped) {
            state = state.applyParsedMoveImmutable(cur.stepperMoves[i])
        }
        val matchedPll = if (clamped >= cur.stepperMoves.size) detectPllIfOllLesson(state, lesson) else null
        updateState {
            it.copy(
                stepperCubeState = state,
                stepperIndex = clamped,
                isStepperPlaying = false,
                stepperMatchedPll = matchedPll,
                activeAnimation = null,
            )
        }
    }

    // ==================== HANDS-ON PRACTICE ====================

    fun practiceMove(token: String) {
        val parsed = CubeState.parseSingleMove(token, 3) ?: return
        practiceParsedMove(parsed)
    }

    fun practiceParsedMove(move: ParsedCubeMove) {
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        val base = cur.practiceCubeState
        val next = base.applyParsedMoveImmutable(move)
        val solved = TrainerCatalog.evaluateLessonGoal(next, lesson).isSatisfied
        val matchedPll = if (solved) detectPllIfOllLesson(next, lesson) else null
        updateState {
            it.copy(
                practiceCubeState = next,
                practiceMoves = cur.practiceMoves + move,
                practiceSolved = solved,
                practiceMatchedPll = matchedPll,
                activeAnimation = buildTurnAnim(base, move, true),
            )
        }
    }

    fun practiceUndo() {
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        if (cur.practiceMoves.isEmpty()) return
        val last = cur.practiceMoves.last()
        val inv = last.inverse()
        val base = cur.practiceCubeState
        val next = base.applyParsedMoveImmutable(inv)
        val solved = TrainerCatalog.evaluateLessonGoal(next, lesson).isSatisfied
        val matchedPll = if (solved) detectPllIfOllLesson(next, lesson) else null
        updateState {
            it.copy(
                practiceCubeState = next,
                practiceMoves = cur.practiceMoves.dropLast(1),
                practiceSolved = solved,
                practiceMatchedPll = matchedPll,
                activeAnimation = buildTurnAnim(base, inv, true),
            )
        }
    }

    fun practiceReset() {
        val lesson = readState().activeLesson ?: return
        val initial = TrainerCatalog.initialCubeState(lesson.setupNotation)
        updateState {
            it.copy(
                practiceCubeState = initial,
                practiceMoves = emptyList(),
                practiceSolved = false,
                practiceMatchedPll = null,
                pllContinuation = null,
                activeAnimation = null,
            )
        }
    }

    // ==================== OLL -> PLL CONTINUATION ====================

    fun startPllContinuation(fromPractice: Boolean) {
        stepperPlayJob?.cancel()
        val cur = readState()
        val startState = if (fromPractice) cur.practiceCubeState else cur.stepperCubeState
        val match = VerifiedCubeMath.matchPostOllPll(startState)
            ?: (if (fromPractice) cur.practiceMatchedPll else cur.stepperMatchedPll)
            ?: return
        val moves = parseMoves(match.fullMovesNotation)
        updateState {
            it.copy(
                isStepperPlaying = false,
                pllContinuation = TrainerPllContinuationUiState(
                    match = match,
                    startState = startState,
                    stepperCubeState = startState,
                    stepperMoves = moves,
                    stepperIndex = 0,
                    isStepperPlaying = false,
                    practiceCubeState = startState,
                    practiceMoves = emptyList(),
                    practiceSolved = false,
                    isPracticeMode = fromPractice,
                ),
                activeAnimation = null,
            )
        }
    }

    fun exitPllContinuation() {
        stepperPlayJob?.cancel()
        updateState { it.copy(pllContinuation = null, activeAnimation = null) }
    }

    fun setPllContinuationPracticeMode(practiceMode: Boolean) {
        stepperPlayJob?.cancel()
        updateState { cur ->
            val cont = cur.pllContinuation ?: return@updateState cur
            cur.copy(
                pllContinuation = cont.copy(isPracticeMode = practiceMode, isStepperPlaying = false),
                activeAnimation = null,
            )
        }
    }

    fun pllContReplay() {
        stepperPlayJob?.cancel()
        updateState { cur ->
            val cont = cur.pllContinuation ?: return@updateState cur
            cur.copy(
                pllContinuation = cont.copy(
                    stepperCubeState = cont.startState,
                    stepperIndex = 0,
                    isStepperPlaying = false,
                ),
                activeAnimation = null,
            )
        }
    }

    fun pllContForward() {
        val cur = readState()
        val cont = cur.pllContinuation ?: return
        if (cont.stepperIndex >= cont.stepperMoves.size) return
        val move = cont.stepperMoves[cont.stepperIndex]
        val base = cont.stepperCubeState
        val next = base.applyParsedMoveImmutable(move)
        updateState {
            it.copy(
                pllContinuation = cont.copy(
                    stepperCubeState = next,
                    stepperIndex = cont.stepperIndex + 1,
                ),
                activeAnimation = buildTurnAnim(base, move, false),
            )
        }
    }

    fun pllContReverse() {
        stepperPlayJob?.cancel()
        val cur = readState()
        val cont = cur.pllContinuation ?: return
        if (cont.stepperIndex <= 0) return
        val prevMove = cont.stepperMoves[cont.stepperIndex - 1]
        val invMove = prevMove.inverse()
        val base = cont.stepperCubeState
        val next = base.applyParsedMoveImmutable(invMove)
        updateState {
            it.copy(
                pllContinuation = cont.copy(
                    stepperCubeState = next,
                    stepperIndex = cont.stepperIndex - 1,
                    isStepperPlaying = false,
                ),
                activeAnimation = buildTurnAnim(base, invMove, false),
            )
        }
    }

    fun pllContPlayPause() {
        val cur = readState()
        val cont = cur.pllContinuation ?: return
        if (cur.visualMode == TrainerCubeVisualMode.VIEW_2D) return
        if (cont.isStepperPlaying) {
            stepperPlayJob?.cancel()
            updateState { s -> s.copy(pllContinuation = s.pllContinuation?.copy(isStepperPlaying = false)) }
            return
        }
        if (cont.stepperIndex >= cont.stepperMoves.size) {
            pllContReplay()
        }
        updateState { s -> s.copy(pllContinuation = s.pllContinuation?.copy(isStepperPlaying = true)) }
        stepperPlayJob = scope.launch {
            while (true) {
                val s = readState()
                val c = s.pllContinuation
                if (c == null || !c.isStepperPlaying || c.stepperIndex >= c.stepperMoves.size) {
                    updateState { st -> st.copy(pllContinuation = st.pllContinuation?.copy(isStepperPlaying = false)) }
                    break
                }
                pllContForward()
                delay(460L)
            }
        }
    }

    fun pllContJumpTo(targetIndex: Int) {
        stepperPlayJob?.cancel()
        val cur = readState()
        val cont = cur.pllContinuation ?: return
        val clamped = targetIndex.coerceIn(0, cont.stepperMoves.size)
        var state = cont.startState
        for (i in 0 until clamped) {
            state = state.applyParsedMoveImmutable(cont.stepperMoves[i])
        }
        updateState {
            it.copy(
                pllContinuation = cont.copy(
                    stepperCubeState = state,
                    stepperIndex = clamped,
                    isStepperPlaying = false,
                ),
                activeAnimation = null,
            )
        }
    }

    fun pllContMove(token: String) {
        val parsed = CubeState.parseSingleMove(token, 3) ?: return
        pllContParsedMove(parsed)
    }

    fun pllContParsedMove(move: ParsedCubeMove) {
        val cur = readState()
        val cont = cur.pllContinuation ?: return
        val base = cont.practiceCubeState
        val next = base.applyParsedMoveImmutable(move)
        val solved = CubeGoalEvaluator.evaluate(next, ChallengeObjective.SOLVED_UP_TO_AUF).isSatisfied
        updateState {
            it.copy(
                pllContinuation = cont.copy(
                    practiceCubeState = next,
                    practiceMoves = cont.practiceMoves + move,
                    practiceSolved = solved,
                    isPracticeMode = true,
                ),
                activeAnimation = buildTurnAnim(base, move, true),
            )
        }
    }

    fun pllContUndo() {
        val cur = readState()
        val cont = cur.pllContinuation ?: return
        if (cont.practiceMoves.isEmpty()) return
        val inv = cont.practiceMoves.last().inverse()
        val base = cont.practiceCubeState
        val next = base.applyParsedMoveImmutable(inv)
        val solved = CubeGoalEvaluator.evaluate(next, ChallengeObjective.SOLVED_UP_TO_AUF).isSatisfied
        updateState {
            it.copy(
                pllContinuation = cont.copy(
                    practiceCubeState = next,
                    practiceMoves = cont.practiceMoves.dropLast(1),
                    practiceSolved = solved,
                ),
                activeAnimation = buildTurnAnim(base, inv, true),
            )
        }
    }

    fun pllContReset() {
        updateState { cur ->
            val cont = cur.pllContinuation ?: return@updateState cur
            cur.copy(
                pllContinuation = cont.copy(
                    practiceCubeState = cont.startState,
                    practiceMoves = emptyList(),
                    practiceSolved = false,
                ),
                activeAnimation = null,
            )
        }
    }

    // ==================== KNOWLEDGE CHECK GATING & TRACK PROGRESSION ====================

    fun submitQuizOption(optionIndex: Int) {
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        val passed = optionIndex == lesson.quiz.correctIndex
        if (passed) {
            val nextProgress = markLessonCompleted(cur.progress, lesson)
            updateState {
                it.copy(
                    quizSelectedOption = optionIndex,
                    quizSubmitted = true,
                    quizPassed = true,
                    progress = nextProgress,
                )
            }
            scope.launch { trainingRepository.saveTrainerProgressState(nextProgress) }
        } else {
            updateState {
                it.copy(
                    quizSelectedOption = optionIndex,
                    quizSubmitted = true,
                    quizPassed = false,
                )
            }
        }
    }

    fun retryQuiz() {
        updateState {
            it.copy(
                quizSelectedOption = null,
                quizSubmitted = false,
            )
        }
    }

    fun previousLessonInTrack() {
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        val idx = cur.activeTrackLessons.indexOfFirst { it.id == lesson.id }
        if (idx > 0) {
            openLesson(cur.activeTrackLessons[idx - 1], cur.activeTrackLessons)
        }
    }

    fun nextLessonInTrack() {
        val cur = readState()
        val lesson = cur.activeLesson ?: return
        val idx = cur.activeTrackLessons.indexOfFirst { it.id == lesson.id }
        if (idx in 0 until cur.activeTrackLessons.lastIndex) {
            openLesson(cur.activeTrackLessons[idx + 1], cur.activeTrackLessons)
        } else {
            closeLesson()
        }
    }

    fun toggleFavoriteCase(caseId: String) {
        val cur = readState().progress
        val nextFavs = cur.favoriteAlgCaseIds.toMutableSet()
        if (!nextFavs.add(caseId)) nextFavs.remove(caseId)
        val next = cur.copy(favoriteAlgCaseIds = nextFavs)
        updateState { it.copy(progress = next) }
        scope.launch { trainingRepository.saveTrainerProgressState(next) }
    }

    // ==================== 8-STEP ANIMATED ONBOARDING TOUR ====================

    fun openOrReplayTour() {
        stopJobs()
        loadTourStep(0, openTour = true)
    }

    fun tourBack() {
        val idx = readState().tourStepIndex
        if (idx > 0) loadTourStep(idx - 1, openTour = true)
    }

    fun tourNextOrFinish() {
        val cur = readState()
        val lastIdx = TrainerCatalog.onboardingSteps.lastIndex
        if (cur.tourStepIndex >= lastIdx) {
            completeTour()
        } else {
            loadTourStep(cur.tourStepIndex + 1, openTour = true)
        }
    }

    fun tourSkip() {
        completeTour()
    }

    fun replayTourStepDemo() {
        val idx = readState().tourStepIndex
        loadTourStep(idx, openTour = true)
    }

    private fun completeTour() {
        tourAnimJob?.cancel()
        val nextProgress = readState().progress.copy(onboardingCompleted = true, onboardingStepIndex = 0)
        updateState {
            it.copy(
                isTourOpen = false,
                tourIsAnimating = false,
                activeAnimation = null,
                progress = nextProgress,
            )
        }
        scope.launch { trainingRepository.saveTrainerProgressState(nextProgress) }
    }

    private fun loadTourStep(index: Int, openTour: Boolean) {
        tourAnimJob?.cancel()
        val step = TrainerCatalog.onboardingSteps.getOrNull(index) ?: return
        val initial = TrainerCatalog.initialCubeState(step.setupNotation)
        val moves = parseMoves(step.demoMovesNotation)
        updateState {
            it.copy(
                isTourOpen = openTour,
                tourStepIndex = index,
                tourCubeState = initial,
                tourDemoMoves = moves,
                tourDemoStepIndex = 0,
                tourIsAnimating = moves.isNotEmpty(),
                activeAnimation = null,
            )
        }
        if (moves.isNotEmpty()) launchTourStepDemo()
    }

    private fun launchTourStepDemo() {
        tourAnimJob?.cancel()
        tourAnimJob = scope.launch {
            delay(260L)
            while (true) {
                val cur = readState()
                if (!cur.isTourOpen || !cur.tourIsAnimating) break
                val idx = cur.tourDemoStepIndex
                if (idx >= cur.tourDemoMoves.size) {
                    updateState { it.copy(tourIsAnimating = false) }
                    break
                }
                val move = cur.tourDemoMoves[idx]
                val base = cur.tourCubeState
                val next = base.applyParsedMoveImmutable(move)
                updateState {
                    it.copy(
                        tourCubeState = next,
                        tourDemoStepIndex = idx + 1,
                        activeAnimation = buildTurnAnim(base, move, false),
                    )
                }
                delay(420L)
            }
        }
    }

    private fun markLessonCompleted(
        progress: TrainerProgressState,
        lesson: TrainerLessonSpec,
    ): TrainerProgressState = when (lesson.area) {
        TrainerArea.ALGORITHMS -> progress.copy(
            completedAlgCaseIds = progress.completedAlgCaseIds + lesson.id,
            passedAlgQuizIds = progress.passedAlgQuizIds + lesson.id,
        )
        TrainerArea.METHODS -> progress.copy(
            completedMethodLessonIds = progress.completedMethodLessonIds + lesson.id,
            passedMethodQuizIds = progress.passedMethodQuizIds + lesson.id,
        )
        TrainerArea.NOTATIONS -> progress.copy(
            completedNotationLessonIds = progress.completedNotationLessonIds + lesson.id,
            passedNotationQuizIds = progress.passedNotationQuizIds + lesson.id,
        )
    }

    private fun parseMoves(notation: String): List<ParsedCubeMove> {
        val parsed = CubeState.parseMoveSequence(notation, 3)
        return if (parsed is MoveParseResult.Valid) parsed.moves else emptyList()
    }
}
