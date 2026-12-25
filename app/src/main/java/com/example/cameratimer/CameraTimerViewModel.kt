package com.example.cameratimer

import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.timer.cube.CubeState
import com.example.timer.data.SolveRepository
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID

enum class CameraSolveModePhase {
    SETUP,
    RUNNING,
    PAUSED,
    REPORT,
}

data class CameraTimerUiState(
    val phase: CameraSolveModePhase = CameraSolveModePhase.SETUP,
    val scrambleText: String = "",
    val startingStateValid: Boolean = true,
    val cubeState: CubeState = CubeState.solved(3),
    val activeAnimation: ActiveTurnAnimation? = null,
    val cameraState: CameraState = CameraState(yawDeg = -34f, pitchDeg = 26f, zoom = 1.0f),
    val recognitionState: RecognitionState = RecognitionState.IDLE,
    val lastTrackingEvent: TrackingEventType? = null,
    val statusNote: String = "Experimental offline camera mode · Align your physical 3×3 cube in view.",
    val elapsedMs: Long = 0L,
    val liveTps: Float = 0f,
    val avgTps: Float = 0f,
    val currentStage: CfopStage = CfopStage.UNSTARTED,
    val recognizedMoves: List<RecognizedMoveEvent> = emptyList(),
    val uncertainPrompt: UncertainEventPrompt? = null,
    val correctionCount: Int = 0,
    val skippedUncertainCount: Int = 0,
    val trackingInterruptions: Int = 0,
    val report: CameraSolveReport? = null,
    val savedToHistory: Boolean = false,
    val savedRecords: List<CameraSolveRecord> = emptyList(),
    val showDiagnosticsSheet: Boolean = false,
    val showManualMoveSheet: Boolean = false,
    val showPrivacyNotice: Boolean = false,
    val frameProfile: CameraFrameProfile = CameraFrameProfile(),
    val lastHandSnapshot: HandMotionSnapshot = HandMotionSnapshot(),
    val statusBanner: String? = null,
    val mediaPipeAssetPresent: Boolean = false,
) {
    val faceTurnCount: Int get() = recognizedMoves.count { !it.isRotation }
    val rotationCount: Int get() = recognizedMoves.count { it.isRotation }
}

/**
 * MVVM ViewModel coordinating live CameraX frame analysis, invisible hand-motion tracking,
 * deterministic [CubeState] synchronization, monotonic solve timing, uncertainty recovery,
 * and post-solve CFOP reporting.
 *
 * Strictly preserves:
 * - Zero fabricated statistics or moves
 * - Zero raw video persistence
 * - Zero overlays on the camera preview (diagnostics stay strictly inside an opt-in sheet)
 */
class CameraTimerViewModel(
    private val cameraSolveRepository: CameraSolveRepository,
    private val solveRepository: SolveRepository,
    private val frameAnalyzer: CubeFrameAnalyzer = CubeFrameAnalyzer(),
    private val recognizer: PhysicalCubeMoveRecognizer = PhysicalCubeMoveRecognizer(),
    private val analyzer: LiveSolveAnalyzer = LiveSolveAnalyzer(),
    private val monotonicClockMs: () -> Long = { System.nanoTime() / 1_000_000L },
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraTimerUiState())
    val uiState: StateFlow<CameraTimerUiState> = _uiState.asStateFlow()

    private val stateHistory = ArrayDeque<CubeState>()
    private var tickerJob: Job? = null
    private var solveStartMs: Long = 0L
    private var pausedAccumMs: Long = 0L
    private var pauseStartedMs: Long = 0L
    private var lastFrameAnalyzedMs: Long = 0L
    private var nextEventId: Long = 1L
    private var nextAnimId: Long = 1L
    private var framesAnalyzed: Long = 0L
    private var framesSkipped: Long = 0L
    private var avgFrameMs: Float = 0f

    init {
        viewModelScope.launch {
            cameraSolveRepository.records.collectLatest { recs ->
                _uiState.value = _uiState.value.copy(savedRecords = recs)
            }
        }
    }

    fun setMediaPipeAssetPresent(present: Boolean) {
        val current = _uiState.value
        val modeLabel = if (present) {
            "MediaPipe task asset detected (CPU fallback ready)"
        } else {
            "Native optical motion (offline CPU · hand_landmarker.task not bundled)"
        }
        _uiState.value = current.copy(
            mediaPipeAssetPresent = present,
            frameProfile = current.frameProfile.copy(
                handTrackerMode = modeLabel,
                mediaPipeAssetPresent = present,
            ),
        )
    }

    fun loadInitialScramble(scramble: String) {
        if (_uiState.value.phase != CameraSolveModePhase.SETUP) return
        val trimmed = scramble.trim()
        val startState = if (trimmed.isNotEmpty()) {
            CubeState.solved(3).applyScramble(trimmed)
        } else {
            CubeState.solved(3)
        }
        val valid = startState.validate().isValid
        _uiState.value = _uiState.value.copy(
            scrambleText = trimmed,
            startingStateValid = valid,
            cubeState = startState,
            currentStage = if (valid) analyzer.detectVerifiedStage(startState) else CfopStage.UNSTARTED,
            statusNote = if (trimmed.isNotEmpty()) {
                "Scramble synced. Apply the scramble physically, hold front face steady, and tap Start."
            } else {
                "No active 3×3 scramble. Start from solved or sync a scramble from Timer."
            },
        )
    }

    fun resetToSolvedStart() {
        if (_uiState.value.phase == CameraSolveModePhase.RUNNING) return
        val solved = CubeState.solved(3)
        _uiState.value = _uiState.value.copy(
            scrambleText = "",
            startingStateValid = true,
            cubeState = solved,
            currentStage = CfopStage.SOLVED,
            statusNote = "Starting from solved 3×3 state (ready for scramble or practice turns).",
        )
    }

    fun startCameraSolve() {
        val current = _uiState.value
        val baseState = current.cubeState
        stateHistory.clear()
        stateHistory.addLast(baseState)
        frameAnalyzer.reset()
        recognizer.startTracking(baseState)
        solveStartMs = monotonicClockMs()
        pausedAccumMs = 0L
        pauseStartedMs = 0L
        lastFrameAnalyzedMs = 0L
        framesAnalyzed = 0L
        framesSkipped = 0L
        avgFrameMs = 0f

        _uiState.value = current.copy(
            phase = CameraSolveModePhase.RUNNING,
            recognitionState = RecognitionState.TRACKING,
            lastTrackingEvent = null,
            elapsedMs = 0L,
            liveTps = 0f,
            avgTps = 0f,
            recognizedMoves = emptyList(),
            uncertainPrompt = null,
            correctionCount = 0,
            skippedUncertainCount = 0,
            trackingInterruptions = 0,
            report = null,
            savedToHistory = false,
            activeAnimation = null,
            currentStage = analyzer.detectVerifiedStage(baseState),
            statusNote = "Tracking active — solve your cube naturally in front of the camera.",
        )
        startTicker()
    }

    fun pauseSolve() {
        val current = _uiState.value
        if (current.phase != CameraSolveModePhase.RUNNING) return
        pauseStartedMs = monotonicClockMs()
        _uiState.value = current.copy(
            phase = CameraSolveModePhase.PAUSED,
            statusNote = "Paused — tap Resume when ready.",
        )
    }

    fun resumeSolve() {
        val current = _uiState.value
        if (current.phase != CameraSolveModePhase.PAUSED) return
        if (pauseStartedMs > 0L) {
            pausedAccumMs += (monotonicClockMs() - pauseStartedMs).coerceAtLeast(0L)
            pauseStartedMs = 0L
        }
        recognizer.syncVerifiedState(current.cubeState, clearInterruption = true)
        _uiState.value = current.copy(
            phase = CameraSolveModePhase.RUNNING,
            recognitionState = RecognitionState.TRACKING_RECOVERED,
            statusNote = "Tracking resumed from last verified state.",
        )
    }

    fun stopAndReview() {
        val current = _uiState.value
        if (current.phase != CameraSolveModePhase.RUNNING && current.phase != CameraSolveModePhase.PAUSED) return
        tickerJob?.cancel()
        val finalMs = currentElapsedMs()
        val report = analyzer.buildReport(
            scramble = current.scrambleText,
            startingStateValid = current.startingStateValid,
            finalState = current.cubeState,
            finalTimeMs = finalMs,
            events = current.recognizedMoves,
            correctionCount = current.correctionCount,
            skippedUncertainCount = current.skippedUncertainCount,
            trackingInterruptions = recognizer.trackingInterruptions,
        )
        _uiState.value = current.copy(
            phase = CameraSolveModePhase.REPORT,
            elapsedMs = finalMs,
            uncertainPrompt = null,
            report = report,
            trackingInterruptions = recognizer.trackingInterruptions,
            recognitionState = if (report.isVerifiedSolved) RecognitionState.SOLVED_VERIFIED else RecognitionState.IDLE,
            statusNote = if (report.isVerifiedSolved) {
                "Solve verified — virtual cube matches solved state."
            } else {
                "Solve stopped — final virtual cube is not yet solved."
            },
        )
    }

    fun returnToSetup() {
        tickerJob?.cancel()
        recognizer.reset()
        frameAnalyzer.reset()
        stateHistory.clear()
        val nextScramble = _uiState.value.scrambleText
        val startState = if (nextScramble.isNotBlank()) CubeState.solved(3).applyScramble(nextScramble) else CubeState.solved(3)
        _uiState.value = _uiState.value.copy(
            phase = CameraSolveModePhase.SETUP,
            cubeState = startState,
            activeAnimation = null,
            recognitionState = RecognitionState.IDLE,
            lastTrackingEvent = null,
            elapsedMs = 0L,
            liveTps = 0f,
            avgTps = 0f,
            recognizedMoves = emptyList(),
            uncertainPrompt = null,
            correctionCount = 0,
            skippedUncertainCount = 0,
            trackingInterruptions = 0,
            report = null,
            savedToHistory = false,
            currentStage = analyzer.detectVerifiedStage(startState),
            statusNote = "Ready for next camera solve.",
        )
    }

    /**
     * Entry point for CameraX [ImageAnalysis] frames on a background executor.
     * Throttled to ~12-15 Hz to protect 3D rendering smoothness, memory, and battery.
     */
    fun onCameraFrame(image: ImageProxy) {
        val nowMs = monotonicClockMs()
        if (_uiState.value.phase != CameraSolveModePhase.RUNNING || nowMs - lastFrameAnalyzedMs < 66L) {
            framesSkipped++
            image.close()
            return
        }
        lastFrameAnalyzedMs = nowMs
        val elapsedSolveMs = currentElapsedMs()
        val bundle = try {
            frameAnalyzer.analyzeImageProxy(image, elapsedSolveMs)
        } finally {
            image.close()
        }

        framesAnalyzed++
        avgFrameMs = if (framesAnalyzed == 1L) bundle.processingTimeMs else avgFrameMs * 0.85f + bundle.processingTimeMs * 0.15f

        val profile = _uiState.value.frameProfile.copy(
            framesAnalyzed = framesAnalyzed,
            framesSkipped = framesSkipped,
            lastFrameMs = bundle.processingTimeMs,
            avgFrameMs = avgFrameMs,
        )
        _uiState.value = _uiState.value.copy(
            frameProfile = profile,
            lastHandSnapshot = bundle.handMotion,
        )

        processAnalyzedObservation(bundle.faceSnapshot, bundle.handMotion)
    }

    /**
     * Testable pure entry point for deterministic unit tests and live CameraX pipeline.
     */
    fun processAnalyzedObservation(
        observation: ObservedFaceSnapshot,
        handMotion: HandMotionSnapshot,
    ) {
        val current = _uiState.value
        if (current.phase != CameraSolveModePhase.RUNNING) return

        val output = recognizer.processObservation(observation, handMotion, current.cubeState) ?: return
        when (output) {
            is RecognitionOutput.StateChanged -> {
                _uiState.value = current.copy(
                    recognitionState = output.state,
                    lastTrackingEvent = output.eventType,
                    trackingInterruptions = recognizer.trackingInterruptions,
                    statusNote = output.note ?: current.statusNote,
                )
            }
            is RecognitionOutput.MoveConfirmed -> {
                applyAcceptedMove(
                    moveToken = output.moveToken,
                    newState = output.newCubeState,
                    confidence = output.confidence,
                    isRotation = output.isRotation,
                    timestampMs = output.timestampMs,
                    wasCorrected = false,
                    originalPredicted = null,
                    stateLabel = if (output.isRotation) RecognitionState.WHOLE_CUBE_ROTATION else RecognitionState.TURN_CONFIRMED,
                )
            }
            is RecognitionOutput.NeedsCorrection -> {
                _uiState.value = current.copy(
                    recognitionState = RecognitionState.NEEDS_CORRECTION,
                    uncertainPrompt = output.prompt,
                    trackingInterruptions = recognizer.trackingInterruptions,
                    statusNote = "Uncertain event paused progression — confirm, correct, or skip.",
                )
            }
        }
    }

    // ---- Uncertainty Recovery & Manual Correction ----

    fun confirmSuggestedMove() {
        val prompt = _uiState.value.uncertainPrompt ?: return
        val move = prompt.suggestedMove ?: return
        resolveUncertainWithMove(move, originalPredicted = move)
    }

    fun correctUncertainMove(moveToken: String) {
        val prompt = _uiState.value.uncertainPrompt ?: return
        resolveUncertainWithMove(moveToken, originalPredicted = prompt.suggestedMove)
    }

    private fun resolveUncertainWithMove(moveToken: String, originalPredicted: String?) {
        val current = _uiState.value
        val parsed = CubeState.parseSingleMove(moveToken, 3) ?: return
        val nextState = current.cubeState.applyParsedMoveImmutable(parsed)
        val wasCorrection = originalPredicted != null && originalPredicted != moveToken
        recognizer.syncVerifiedState(nextState, clearInterruption = true)

        _uiState.value = current.copy(
            uncertainPrompt = null,
            correctionCount = current.correctionCount + if (wasCorrection || originalPredicted == null) 1 else 0,
        )
        applyAcceptedMove(
            moveToken = parsed.canonicalToken,
            newState = nextState,
            confidence = 1.0f, // user-verified
            isRotation = parsed.isRotation,
            timestampMs = currentElapsedMs(),
            wasCorrected = wasCorrection || originalPredicted == null,
            originalPredicted = originalPredicted,
            stateLabel = RecognitionState.TRACKING_RECOVERED,
        )
    }

    fun skipUncertainEvent() {
        val current = _uiState.value
        if (current.uncertainPrompt == null) return
        recognizer.syncVerifiedState(current.cubeState, clearInterruption = true)
        _uiState.value = current.copy(
            uncertainPrompt = null,
            skippedUncertainCount = current.skippedUncertainCount + 1,
            lastTrackingEvent = TrackingEventType.SKIPPED_UNCERTAIN,
            recognitionState = RecognitionState.TRACKING_RECOVERED,
            statusNote = "Skipped uncertain event — last verified cube state preserved.",
        )
    }

    fun applyManualMove(moveToken: String) {
        val current = _uiState.value
        if (current.phase != CameraSolveModePhase.RUNNING && current.phase != CameraSolveModePhase.PAUSED) return
        val parsed = CubeState.parseSingleMove(moveToken, 3) ?: return
        val nextState = current.cubeState.applyParsedMoveImmutable(parsed)
        recognizer.syncVerifiedState(nextState, clearInterruption = true)
        _uiState.value = current.copy(
            uncertainPrompt = null,
            correctionCount = current.correctionCount + 1,
            showManualMoveSheet = false,
            lastTrackingEvent = TrackingEventType.MANUAL_CORRECTION,
        )
        applyAcceptedMove(
            moveToken = parsed.canonicalToken,
            newState = nextState,
            confidence = 1.0f,
            isRotation = parsed.isRotation,
            timestampMs = currentElapsedMs(),
            wasCorrected = true,
            originalPredicted = null,
            stateLabel = RecognitionState.TRACKING_RECOVERED,
        )
    }

    fun undoLastMove() {
        val current = _uiState.value
        if (current.recognizedMoves.isEmpty() || stateHistory.size <= 1) return
        stateHistory.removeLast()
        val prevState = stateHistory.last()
        val trimmedMoves = current.recognizedMoves.dropLast(1)
        recognizer.syncVerifiedState(prevState, clearInterruption = true)
        val stage = analyzer.detectVerifiedStage(prevState)
        _uiState.value = current.copy(
            cubeState = prevState,
            activeAnimation = null,
            recognizedMoves = trimmedMoves,
            currentStage = stage,
            correctionCount = current.correctionCount + 1,
            lastTrackingEvent = TrackingEventType.MANUAL_CORRECTION,
            recognitionState = RecognitionState.TRACKING_RECOVERED,
            statusNote = "Undid last move — cube state restored.",
        )
    }

    private fun applyAcceptedMove(
        moveToken: String,
        newState: CubeState,
        confidence: Float,
        isRotation: Boolean,
        timestampMs: Long,
        wasCorrected: Boolean,
        originalPredicted: String?,
        stateLabel: RecognitionState,
    ) {
        val current = _uiState.value
        val prevTs = current.recognizedMoves.lastOrNull()?.timestampMs ?: 0L
        val pauseBefore = (timestampMs - prevTs).coerceAtLeast(0L)
        val stageAfter = analyzer.detectVerifiedStage(newState)
        val parsedMove = CubeState.parseSingleMove(moveToken, 3)

        val event = RecognizedMoveEvent(
            id = nextEventId++,
            moveToken = moveToken,
            timestampMs = timestampMs,
            pauseBeforeMs = pauseBefore,
            confidence = confidence,
            state = stateLabel,
            stageAfterMove = stageAfter,
            wasCorrected = wasCorrected,
            originalPredictedMove = originalPredicted,
            isRotation = isRotation,
        )
        val updatedMoves = current.recognizedMoves + event
        stateHistory.addLast(newState)

        val anim = if (parsedMove != null) {
            ActiveTurnAnimation(
                id = nextAnimId++,
                baseState = current.cubeState,
                move = parsedMove,
                progress = 0f,
                durationMs = 150L,
            )
        } else {
            null
        }

        val liveTps = analyzer.rollingTps(updatedMoves, timestampMs)
        val faceTurns = updatedMoves.count { !it.isRotation }
        val avgTps = if (timestampMs > 0L) faceTurns / (timestampMs / 1_000f) else 0f

        _uiState.value = current.copy(
            cubeState = newState,
            activeAnimation = anim,
            recognizedMoves = updatedMoves,
            currentStage = stageAfter,
            liveTps = liveTps,
            avgTps = avgTps,
            recognitionState = if (newState.isSolved()) RecognitionState.SOLVED_VERIFIED else stateLabel,
            statusNote = if (newState.isSolved()) {
                "Solved detected & verified — preparing report."
            } else {
                "Applied $moveToken · Stage: ${stageAfter.label}"
            },
        )

        if (newState.isSolved() && current.recognizedMoves.isNotEmpty()) {
            stopAndReview()
        }
    }

    // ---- Saving & UI Controls ----

    fun saveReportToHistory(sessionId: Long? = null) {
        val current = _uiState.value
        val report = current.report ?: return
        if (current.savedToHistory) return

        viewModelScope.launch {
            val targetSessionId = sessionId
                ?: solveRepository.ensureDefaultSessionForEvent(CubeEvent.THREE.id).id
            val statusTag = if (report.isVerifiedSolved) "Verified" else "Unverified"
            val summaryNote = "[Camera · $statusTag] ${report.faceTurnCount} moves · ${String.format("%.2f", report.averageTps)} TPS"
            val roomId = if (report.finalTimeMs > 0L) {
                solveRepository.saveSolve(
                    eventId = CubeEvent.THREE.id,
                    sessionId = targetSessionId,
                    rawTimeMs = report.finalTimeMs,
                    penalty = if (report.isVerifiedSolved) SolvePenalty.NONE else SolvePenalty.DNF,
                    scramble = report.scramble,
                    note = summaryNote,
                )
            } else {
                null
            }

            val record = CameraSolveRecord(
                id = "cam_${UUID.randomUUID().toString().take(12)}",
                roomSolveId = roomId,
                timestampMs = System.currentTimeMillis(),
                report = report,
            )
            cameraSolveRepository.saveRecord(record)

            _uiState.value = _uiState.value.copy(
                savedToHistory = true,
                statusBanner = if (report.isVerifiedSolved) {
                    "Verified camera solve saved to Timer history (no video stored)."
                } else {
                    "Unverified solve logged as DNF in Timer history with report metadata."
                },
            )
        }
    }

    fun deleteSavedRecord(id: String) {
        viewModelScope.launch { cameraSolveRepository.deleteRecord(id) }
    }

    fun updateCameraState(cameraState: CameraState) {
        _uiState.value = _uiState.value.copy(cameraState = cameraState)
    }

    fun setDiagnosticsSheetVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showDiagnosticsSheet = visible)
    }

    fun setManualMoveSheetVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showManualMoveSheet = visible)
    }

    fun setPrivacyNoticeVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showPrivacyNotice = visible)
    }

    fun dismissBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    private fun currentElapsedMs(): Long {
        if (solveStartMs <= 0L) return 0L
        val effectiveNow = if (pauseStartedMs > 0L) pauseStartedMs else monotonicClockMs()
        return (effectiveNow - solveStartMs - pausedAccumMs).coerceAtLeast(0L)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                if (_uiState.value.phase == CameraSolveModePhase.RUNNING) {
                    val elapsed = currentElapsedMs()
                    val moves = _uiState.value.recognizedMoves
                    val faceTurns = moves.count { !it.isRotation }
                    _uiState.value = _uiState.value.copy(
                        elapsedMs = elapsed,
                        liveTps = analyzer.rollingTps(moves, elapsed),
                        avgTps = if (elapsed > 0L) faceTurns / (elapsed / 1_000f) else 0f,
                    )
                    delay(32L)
                } else {
                    delay(80L)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }

    class Factory(
        private val cameraSolveRepository: CameraSolveRepository,
        private val solveRepository: SolveRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CameraTimerViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return CameraTimerViewModel(
                cameraSolveRepository = cameraSolveRepository,
                solveRepository = solveRepository,
            ) as T
        }
    }
}
