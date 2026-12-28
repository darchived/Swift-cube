package com.example.cameratimer

import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.data.SolveRepository
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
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
    SCRAMBLE_CHECK,
    INSPECTION,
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
    val statusNote: String = "AR Timer tracks the 3×3 front face optically; confirm/correct moves stay available.",
    val scrambleVerified: Boolean = false,
    val scrambleMatchCount: Int = 0,
    val scrambleCheckStatus: String = "Apply the scramble physically, then verify or confirm below.",
    val inspectionDurationSec: Int = 15,
    val inspectionRemainingMs: Long = 15_000L,
    val inspectionEightSecondAlertFired: Boolean = false,
    val inspectionVoiceAlertEnabled: Boolean = true,
    val inspectionPenalty: SolvePenalty = SolvePenalty.NONE,
    val voiceAlertSequence: Long = 0L,
    val voiceAlertText: String? = null,
    val arFlowActive: Boolean = false,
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
    val lastSavedRecordId: String? = null,
    val savedRecords: List<CameraSolveRecord> = emptyList(),
    val showDiagnosticsSheet: Boolean = false,
    val showManualMoveSheet: Boolean = false,
    val showPrivacyNotice: Boolean = false,
    val frameProfile: CameraFrameProfile = CameraFrameProfile(),
    val lastHandSnapshot: HandMotionSnapshot = HandMotionSnapshot(),
    val statusBanner: String? = null,
    val mediaPipeAssetPresent: Boolean = false,
    val opticalCalibrationActive: Boolean = false,
    val activeSolvePenalty: SolvePenalty = SolvePenalty.NONE,
    val cubeScanStatus: CubeScanStatus = CubeScanStatus.WAITING_FOR_CUBE,
    val observedFrontColors: List<CubeColor> = emptyList(),
    val showMismatchWarning: Boolean = false,
    val mismatchWarningReason: String? = null,
    val turningStyle: SolvingStyle = SolvingStyle.BALANCED,
    val autoConnectEnabled: Boolean = true,
    val targetScrambleState: CubeState? = null,
    val sixFaceScan: SixFaceScanState = SixFaceScanState(),
    val cubeStateSourceLabel: String = "Solved live cube (not scanned)",
    val poseConfidence: Float = 0f,
    val cubeLocked: Boolean = false,
    val poseTrackingHint: String = "Searching for cube",
    val detectedBounds: DetectedCubeRegion? = null,
    val liveDetectedColors: List<CubeColor> = emptyList(),
    val liveFrameAspect: Float = 16f / 9f,
    val physicalTrack: PhysicalTrackSnapshot? = null,
) {
    val faceTurnCount: Int get() = recognizedMoves.count { !it.isRotation }
    val rotationCount: Int get() = recognizedMoves.count { it.isRotation }
    val inspectionSecondsDisplay: Int
        get() = ((inspectionRemainingMs + 999L) / 1_000L).toInt()
}

/**
 * MVVM ViewModel coordinating live CameraX frame analysis, invisible hand-motion tracking,
 * AR scramble verification, 15s WCA inspection with 8s voice guidance, auto-start/auto-stop,
 * deterministic [CubeState] synchronization, monotonic solve timing, uncertainty recovery,
 * and post-solve CFOP reporting.
 *
 * Strictly preserves:
 * - Zero fabricated statistics or moves
 * - Zero raw video persistence
 * - Zero overlays on the camera preview (diagnostics stay strictly inside an opt-in sheet)
 * - Honest scope disclosure: single front-face 3x3 optical tracking with deterministic propagation
 */
class CameraTimerViewModel(
    private val cameraSolveRepository: CameraSolveRepository,
    private val solveRepository: SolveRepository,
    private val frameAnalyzer: CubeFrameAnalyzer = CubeFrameAnalyzer(),
    private val recognizer: PhysicalCubeMoveRecognizer = PhysicalCubeMoveRecognizer(),
    private val analyzer: LiveSolveAnalyzer = LiveSolveAnalyzer(),
    private val scrambleService: ScrambleService = ScrambleService(),
    private val poseTracker: CubePoseTracker = CubePoseTracker(),
    private val monotonicClockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val onVoiceCue: ((String) -> Unit)? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraTimerUiState())
    val uiState: StateFlow<CameraTimerUiState> = _uiState.asStateFlow()

    private val stateHistory = ArrayDeque<CubeState>()
    private var tickerJob: Job? = null
    private var solveStartMs: Long = 0L
    private var inspectionStartMs: Long = 0L
    private var pausedAccumMs: Long = 0L
    private var pauseStartedMs: Long = 0L
    private var lastFrameAnalyzedMs: Long = 0L
    private var scrambleStableMatchFrames: Int = 0
    private var mismatchStableFrames: Int = 0
    private var pendingInspectionEnabled: Boolean = true
    private var pendingVoiceAlertEnabled: Boolean = true
    private var nextEventId: Long = 1L
    private var nextAnimId: Long = 1L
    private var framesAnalyzed: Long = 0L
    private var framesSkipped: Long = 0L
    private var avgFrameMs: Float = 0f
    private var saveInFlight: Boolean = false
    private var lastAdaptiveStyle: SolvingStyle = SolvingStyle.BALANCED
    private var scanStableColors: List<CubeColor>? = null
    private var scanStableFrames: Int = 0
    private var scanCooldownUntilMs: Long = 0L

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
        val expectedScrambleState = if (trimmed.isNotEmpty()) {
            CubeState.solved(3).applyScramble(trimmed)
        } else {
            null
        }
        val current = _uiState.value
        // CRITICAL: Never overwrite the LIVE tracked 3D AR cube with the target scramble preview!
        // Only store the scramble target separately; the 3D cube stays solved or reflects the real 6-face scan.
        val liveCube = if (current.sixFaceScan.completedAndValid) current.cubeState else CubeState.solved(3)
        val valid = liveCube.validate().isValid
        _uiState.value = current.copy(
            scrambleText = trimmed,
            targetScrambleState = expectedScrambleState,
            startingStateValid = valid,
            cubeState = liveCube,
            scrambleVerified = false,
            scrambleMatchCount = 0,
            scrambleCheckStatus = if (trimmed.isNotEmpty()) {
                "Scramble ready. Scan all 6 faces to sync your real cube, or start from solved."
            } else {
                "Live cube ready (solved). Scan 6 faces anytime if your cube is scrambled."
            },
            currentStage = if (valid) analyzer.detectVerifiedStage(liveCube) else CfopStage.UNSTARTED,
            statusNote = if (trimmed.isNotEmpty()) {
                "Scramble loaded. Live 3D cube shows your real cube (solved until scanned)."
            } else {
                "Live 3D cube ready (solved)."
            },
        )
    }

    fun generateFreshScramble() {
        val phase = _uiState.value.phase
        if (phase == CameraSolveModePhase.RUNNING || phase == CameraSolveModePhase.INSPECTION) return
        val previous = _uiState.value.scrambleText
        viewModelScope.launch {
            var nextNotation = ""
            repeat(3) {
                when (val res = scrambleService.generate(CubeEvent.THREE)) {
                    is ScrambleResult.Success -> {
                        if (res.notation.isNotBlank()) {
                            nextNotation = res.notation
                            if (nextNotation != previous) return@repeat
                        }
                    }
                    is ScrambleResult.Unavailable -> Unit
                }
            }
            if (nextNotation.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    statusBanner = "Could not generate a new WCA scramble right now.",
                )
                return@launch
            }
            val expectedScrambleState = CubeState.solved(3).applyScramble(nextNotation)
            val current = _uiState.value
            val liveCube = if (current.sixFaceScan.completedAndValid) current.cubeState else CubeState.solved(3)
            val valid = liveCube.validate().isValid
            _uiState.value = current.copy(
                phase = CameraSolveModePhase.SETUP,
                scrambleText = nextNotation,
                targetScrambleState = expectedScrambleState,
                startingStateValid = valid,
                cubeState = liveCube,
                scrambleVerified = false,
                scrambleMatchCount = 0,
                scrambleCheckStatus = "Fresh WCA scramble generated. Scan 6 faces to track your real cube.",
                currentStage = if (valid) analyzer.detectVerifiedStage(liveCube) else CfopStage.UNSTARTED,
                elapsedMs = 0L,
                recognizedMoves = emptyList(),
                report = null,
                savedToHistory = false,
                statusNote = "Fresh WCA 3×3 scramble ready.",
            )
        }
    }

    fun resetToSolvedStart() {
        if (_uiState.value.phase == CameraSolveModePhase.RUNNING) return
        tickerJob?.cancel()
        val solved = CubeState.solved(3)
        _uiState.value = _uiState.value.copy(
            phase = CameraSolveModePhase.SETUP,
            startingStateValid = true,
            cubeState = solved,
            sixFaceScan = SixFaceScanState(),
            cubeStateSourceLabel = "Solved live cube",
            scrambleVerified = false,
            scrambleMatchCount = 0,
            currentStage = CfopStage.SOLVED,
            statusNote = "Live 3D cube reset to solved.",
        )
    }

    /**
     * Launches the guided 6-face optical cube scanner (F -> R -> B -> L -> U -> D).
     * Updates the live 3D AR cube face-by-face so it matches the user's real physical cube.
     */
    fun startSixFaceScan() {
        if (_uiState.value.phase == CameraSolveModePhase.RUNNING) return
        tickerJob?.cancel()
        scanStableColors = null
        scanStableFrames = 0
        scanCooldownUntilMs = 0L
        frameAnalyzer.reset()
        val firstStep = ScanFaceStep.entries.first()
        _uiState.value = _uiState.value.copy(
            phase = CameraSolveModePhase.SCRAMBLE_CHECK,
            sixFaceScan = SixFaceScanState(
                active = true,
                currentStepIndex = 0,
                capturedFaces = emptyMap(),
                liveFaceColors = emptyList(),
                stabilityProgress = 0f,
                validationIssues = emptyList(),
                completedAndValid = false,
                statusMessage = "1/6 ${firstStep.title} — ${firstStep.instruction}",
            ),
            showMismatchWarning = false,
            mismatchWarningReason = null,
            recognitionState = RecognitionState.CALIBRATING,
            statusNote = "Scan all 6 faces: hold each face centered until it locks automatically.",
        )
    }

    fun cancelSixFaceScan() {
        scanStableColors = null
        scanStableFrames = 0
        val current = _uiState.value
        _uiState.value = current.copy(
            phase = CameraSolveModePhase.SETUP,
            sixFaceScan = current.sixFaceScan.copy(active = false, liveFaceColors = emptyList(), stabilityProgress = 0f),
            recognitionState = RecognitionState.IDLE,
            statusNote = "Scan cancelled.",
        )
    }

    fun redoScanFace(stepIndex: Int) {
        val step = ScanFaceStep.entries.getOrNull(stepIndex) ?: return
        scanStableColors = null
        scanStableFrames = 0
        scanCooldownUntilMs = monotonicClockMs() + 500L
        val current = _uiState.value
        val updatedCaptured = current.sixFaceScan.capturedFaces.toMutableMap().apply { remove(step.face) }
        _uiState.value = current.copy(
            phase = CameraSolveModePhase.SCRAMBLE_CHECK,
            sixFaceScan = current.sixFaceScan.copy(
                active = true,
                currentStepIndex = stepIndex,
                capturedFaces = updatedCaptured,
                validationIssues = emptyList(),
                completedAndValid = false,
                stabilityProgress = 0f,
                statusMessage = "${stepIndex + 1}/6 ${step.title} — ${step.instruction}",
            ),
        )
    }

    fun captureCurrentScanFaceManual() {
        val current = _uiState.value
        val scan = current.sixFaceScan
        if (!scan.active) return
        val colors = scan.liveFaceColors
        if (colors.size == 9) {
            commitScannedFace(colors)
        }
    }

    fun cycleLiveScanCellColor(cellIndex: Int) {
        val current = _uiState.value
        val scan = current.sixFaceScan
        if (!scan.active || cellIndex !in 0..8) return
        val palette = listOf(
            CubeColor.WHITE,
            CubeColor.YELLOW,
            CubeColor.GREEN,
            CubeColor.BLUE,
            CubeColor.RED,
            CubeColor.ORANGE,
        )
        val existing = if (scan.liveFaceColors.size == 9) {
            scan.liveFaceColors.toMutableList()
        } else {
            MutableList(9) { CubeColor.WHITE }
        }
        val nextIdx = (palette.indexOf(existing[cellIndex]) + 1) % palette.size
        existing[cellIndex] = palette[nextIdx]
        scanStableColors = existing.toList()
        scanStableFrames = 0
        _uiState.value = current.copy(
            sixFaceScan = scan.copy(
                liveFaceColors = existing,
                stabilityProgress = 0f,
                statusMessage = "Sticker ${cellIndex + 1} updated — tap Capture when all 9 match.",
            ),
        )
    }

    private fun commitScannedFace(colors: List<CubeColor>) {
        val current = _uiState.value
        val scan = current.sixFaceScan
        val step = scan.currentStep ?: return
        val updatedCaptured = scan.capturedFaces.toMutableMap()
        updatedCaptured[step.face] = colors.toList()
        val updatedCube = current.cubeState.withFaceStickers(step.face, colors)

        scanStableColors = null
        scanStableFrames = 0
        scanCooldownUntilMs = monotonicClockMs() + 900L

        val nextIndex = ScanFaceStep.entries.indexOfFirst { it.face !in updatedCaptured }
        if (nextIndex == -1) {
            val validation = updatedCube.validate()
            if (validation.isValid) {
                _uiState.value = current.copy(
                    phase = CameraSolveModePhase.SETUP,
                    cubeState = updatedCube,
                    startingStateValid = true,
                    scrambleVerified = true,
                    cubeStateSourceLabel = "Scanned 6/6 live cube",
                    currentStage = analyzer.detectVerifiedStage(updatedCube),
                    recognitionState = RecognitionState.TRACKING,
                    sixFaceScan = scan.copy(
                        active = false,
                        currentStepIndex = 5,
                        capturedFaces = updatedCaptured,
                        liveFaceColors = colors,
                        stabilityProgress = 1f,
                        validationIssues = emptyList(),
                        completedAndValid = true,
                        statusMessage = "All 6 faces scanned & validated!",
                    ),
                    statusBanner = "6/6 faces scanned & matched your real cube! Ready to track.",
                    statusNote = "Live 3D cube synced to your physical cube (6/6 faces).",
                )
            } else {
                _uiState.value = current.copy(
                    cubeState = updatedCube,
                    startingStateValid = false,
                    cubeStateSourceLabel = "Scanned 6/6 (needs lighting redo)",
                    sixFaceScan = scan.copy(
                        active = true,
                        currentStepIndex = 5,
                        capturedFaces = updatedCaptured,
                        liveFaceColors = colors,
                        stabilityProgress = 1f,
                        validationIssues = validation.issues,
                        completedAndValid = false,
                        statusMessage = "Check lighting & tap any face below to re-scan.",
                    ),
                )
            }
        } else {
            val nextStep = ScanFaceStep.entries[nextIndex]
            _uiState.value = current.copy(
                cubeState = updatedCube,
                sixFaceScan = scan.copy(
                    active = true,
                    currentStepIndex = nextIndex,
                    capturedFaces = updatedCaptured,
                    liveFaceColors = emptyList(),
                    stabilityProgress = 0f,
                    validationIssues = emptyList(),
                    statusMessage = "Locked ${step.title}! Now ${nextIndex + 1}/6 ${nextStep.title} — ${nextStep.instruction}",
                ),
            )
        }
    }

    private fun handleSixFaceScanObservation(
        current: CameraTimerUiState,
        observation: ObservedFaceSnapshot,
        handMotion: HandMotionSnapshot,
    ) {
        val scan = current.sixFaceScan
        val step = scan.currentStep ?: return
        if (monotonicClockMs() < scanCooldownUntilMs) return

        val observedColors = observation.colors
        val rawRgb = observation.stickers.map { it.sampledRgb }
        val lightingHint = com.example.solver.StickerColorClassifier.lightingHint(observation.stickers)

        if (!observation.cubePresent || handMotion.isOccluded || handMotion.globalCameraShake >= 0.40f) {
            scanStableColors = null
            scanStableFrames = 0
            // Still surface live sampled colors if we have 9 cells so Capture stays usable in tricky lighting
            val fallbackMsg = when {
                handMotion.globalCameraShake >= 0.40f -> "${scan.currentStepIndex + 1}/6 ${step.title} — Hold phone steady."
                handMotion.isOccluded -> "${scan.currentStepIndex + 1}/6 ${step.title} — Move hand clear of center grid."
                else -> "${scan.currentStepIndex + 1}/6 ${step.title} — Center face inside the 3×3 grid."
            }
            _uiState.value = current.copy(
                sixFaceScan = scan.copy(
                    liveFaceColors = if (observedColors.size == 9) observedColors else scan.liveFaceColors,
                    liveRawRgb = if (rawRgb.size == 9) rawRgb else scan.liveRawRgb,
                    liveMeanConfidence = observation.meanConfidence,
                    liveLightingHint = lightingHint,
                    stabilityProgress = 0f,
                    statusMessage = fallbackMsg,
                ),
            )
            return
        }

        if (observedColors.size != 9) return

        val centerColor = observedColors[4]
        val centerMatchesStep = centerColor == step.expectedCenterColor
        val contrastOk = observation.hasGridContrast

        if (!centerMatchesStep || !contrastOk) {
            scanStableColors = null
            scanStableFrames = 0
            val msg = when {
                !contrastOk -> "${scan.currentStepIndex + 1}/6 ${step.title} — Hold your cube inside the grid (flat background ignored)."
                else -> "${scan.currentStepIndex + 1}/6 ${step.title} — Seeing ${centerColor.label.uppercase()} center. Show ${step.expectedCenterColor.label.uppercase()}."
            }
            _uiState.value = current.copy(
                sixFaceScan = scan.copy(
                    liveFaceColors = observedColors,
                    liveRawRgb = rawRgb,
                    liveMeanConfidence = observation.meanConfidence,
                    liveLightingHint = lightingHint,
                    stabilityProgress = 0f,
                    statusMessage = msg,
                ),
            )
            return
        }

        // Tolerate 1-cell lighting flicker between frames while auto-locking at moderate confidence
        val prev = scanStableColors
        val matchingCells = if (prev != null && prev.size == 9) {
            prev.indices.count { i -> prev[i] == observedColors[i] }
        } else {
            0
        }
        val confidentEnough = observation.meanConfidence >= 0.56f
        if (confidentEnough && matchingCells >= 8) {
            scanStableFrames++
        } else if (confidentEnough) {
            scanStableColors = observedColors
            scanStableFrames = 1
        } else {
            scanStableColors = observedColors
            scanStableFrames = 0
        }

        val requiredFrames = 3
        val progress = (scanStableFrames.toFloat() / requiredFrames.toFloat()).coerceIn(0f, 1f)
        if (scanStableFrames >= requiredFrames) {
            commitScannedFace(observedColors)
        } else {
            val statusMsg = if (confidentEnough) {
                "${scan.currentStepIndex + 1}/6 ${step.title} — Hold steady (${(progress * 100).toInt()}%)"
            } else {
                "${scan.currentStepIndex + 1}/6 ${step.title} — $lightingHint"
            }
            _uiState.value = current.copy(
                sixFaceScan = scan.copy(
                    liveFaceColors = observedColors,
                    liveRawRgb = rawRgb,
                    liveMeanConfidence = observation.meanConfidence,
                    liveLightingHint = lightingHint,
                    stabilityProgress = progress,
                    statusMessage = statusMsg,
                ),
            )
        }
    }

    /**
     * Enters the full AR workflow: optional scramble verification -> 15s WCA inspection (with 8s voice alert)
     * -> automatic solve start on first confirmed turn -> automatic stop on solved -> Stats/PB persistence.
     */
    fun beginArSession(
        scrambleVerificationRequired: Boolean = true,
        inspectionEnabled: Boolean = true,
        voiceAlertEnabled: Boolean = true,
        inspectionDurationSec: Int = 15,
    ) {
        val current = _uiState.value
        val validDuration = inspectionDurationSec.coerceIn(5, 60)
        scrambleStableMatchFrames = 0
        pendingInspectionEnabled = inspectionEnabled
        pendingVoiceAlertEnabled = voiceAlertEnabled
        if (scrambleVerificationRequired && current.scrambleText.isNotBlank() && !current.scrambleVerified) {
            frameAnalyzer.reset()
            recognizer.startTracking(current.cubeState)
            _uiState.value = current.copy(
                phase = CameraSolveModePhase.SCRAMBLE_CHECK,
                arFlowActive = true,
                inspectionDurationSec = validDuration,
                inspectionVoiceAlertEnabled = voiceAlertEnabled,
                inspectionRemainingMs = validDuration * 1_000L,
                inspectionEightSecondAlertFired = false,
                inspectionPenalty = SolvePenalty.NONE,
                scrambleMatchCount = 0,
                scrambleCheckStatus = "Show Yellow on Top & White on Bottom — hold Front face in view.",
                cubeScanStatus = CubeScanStatus.WAITING_FOR_CUBE,
                observedFrontColors = emptyList(),
                showMismatchWarning = false,
                mismatchWarningReason = null,
                recognitionState = RecognitionState.CALIBRATING,
                statusNote = "Hold cube with Yellow on Top, White on Bottom. Auto-reads colors as soon as steady.",
            )
            return
        }
        if (inspectionEnabled) {
            startArInspection(
                voiceAlertEnabled = voiceAlertEnabled,
                durationSec = validDuration,
            )
        } else {
            _uiState.value = current.copy(arFlowActive = true)
            startCameraSolve()
        }
    }

    fun confirmScrambleAndStartInspection(
        inspectionEnabled: Boolean = true,
        voiceAlertEnabled: Boolean = _uiState.value.inspectionVoiceAlertEnabled,
    ) {
        val current = _uiState.value
        val activeStartState = if (current.sixFaceScan.completedAndValid) {
            current.cubeState
        } else {
            current.targetScrambleState ?: current.cubeState
        }
        _uiState.value = current.copy(
            cubeState = activeStartState,
            startingStateValid = activeStartState.validate().isValid,
            scrambleVerified = true,
            arFlowActive = true,
            scrambleCheckStatus = if (current.sixFaceScan.completedAndValid) {
                "Using scanned 6/6 live cube."
            } else {
                "Scramble confirmed."
            },
        )
        if (inspectionEnabled) {
            startArInspection(
                voiceAlertEnabled = voiceAlertEnabled,
                durationSec = current.inspectionDurationSec,
            )
        } else {
            startCameraSolve()
        }
    }

    fun startArInspection(
        voiceAlertEnabled: Boolean = _uiState.value.inspectionVoiceAlertEnabled,
        durationSec: Int = _uiState.value.inspectionDurationSec,
    ) {
        val current = _uiState.value
        val clampedDuration = durationSec.coerceIn(5, 60)
        val baseState = current.cubeState
        stateHistory.clear()
        stateHistory.addLast(baseState)
        frameAnalyzer.reset()
        recognizer.startTracking(baseState)
        inspectionStartMs = monotonicClockMs()
        pausedAccumMs = 0L
        pauseStartedMs = 0L
        lastFrameAnalyzedMs = 0L
        framesAnalyzed = 0L
        framesSkipped = 0L
        avgFrameMs = 0f

        _uiState.value = current.copy(
            phase = CameraSolveModePhase.INSPECTION,
            arFlowActive = true,
            inspectionDurationSec = clampedDuration,
            inspectionRemainingMs = clampedDuration * 1_000L,
            inspectionEightSecondAlertFired = false,
            inspectionVoiceAlertEnabled = voiceAlertEnabled,
            inspectionPenalty = SolvePenalty.NONE,
            recognitionState = RecognitionState.CALIBRATING,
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
            statusNote = "Inspection (${clampedDuration}s): Timer starts automatically on your first confirmed turn.",
        )
        startTicker()
    }

    /**
     * Evaluates inspection countdown & emits the 8-second warning cue at `remaining <= 8_000L`.
     * Exposed internally for deterministic testing with fake monotonic clocks.
     */
    fun tickInspection() {
        val current = _uiState.value
        if (current.phase != CameraSolveModePhase.INSPECTION) return
        val totalMs = current.inspectionDurationSec * 1_000L
        val elapsedInspection = (monotonicClockMs() - inspectionStartMs).coerceAtLeast(0L)
        val remaining = totalMs - elapsedInspection

        var updated = current.copy(inspectionRemainingMs = remaining)
        if (remaining <= 8_000L && remaining > 0L && !current.inspectionEightSecondAlertFired) {
            val nextSeq = current.voiceAlertSequence + 1L
            updated = updated.copy(
                inspectionEightSecondAlertFired = true,
                voiceAlertSequence = if (current.inspectionVoiceAlertEnabled) nextSeq else current.voiceAlertSequence,
                voiceAlertText = if (current.inspectionVoiceAlertEnabled) "8 seconds left" else current.voiceAlertText,
            )
            if (current.inspectionVoiceAlertEnabled) {
                onVoiceCue?.invoke("8 seconds left")
            }
        }
        val penalty = when {
            remaining < -2_000L -> SolvePenalty.DNF
            remaining <= 0L -> SolvePenalty.PLUS_TWO
            else -> SolvePenalty.NONE
        }
        val note = when (penalty) {
            SolvePenalty.PLUS_TWO -> "Inspection +2s overtime — make your first move now!"
            SolvePenalty.DNF -> "Inspection exceeded by >2s (DNF) — start move or cancel."
            SolvePenalty.NONE -> current.statusNote
        }
        _uiState.value = updated.copy(
            inspectionPenalty = penalty,
            statusNote = note,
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
            activeSolvePenalty = current.inspectionPenalty,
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
        if (current.phase != CameraSolveModePhase.RUNNING &&
            current.phase != CameraSolveModePhase.PAUSED &&
            current.phase != CameraSolveModePhase.INSPECTION
        ) {
            return
        }
        tickerJob?.cancel()
        val finalMs = if (current.phase == CameraSolveModePhase.INSPECTION) 0L else currentElapsedMs()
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
        val note = when {
            current.inspectionPenalty == SolvePenalty.DNF -> "Inspection exceeded (DNF)."
            current.inspectionPenalty == SolvePenalty.PLUS_TWO && report.isVerifiedSolved ->
                "Solve verified with +2 inspection penalty."
            report.isVerifiedSolved -> "Solve verified — virtual cube matches solved state."
            else -> "Solve stopped — final virtual cube is not yet solved."
        }
        _uiState.value = current.copy(
            phase = CameraSolveModePhase.REPORT,
            elapsedMs = finalMs,
            uncertainPrompt = null,
            report = report,
            trackingInterruptions = recognizer.trackingInterruptions,
            recognitionState = if (report.isVerifiedSolved) RecognitionState.SOLVED_VERIFIED else RecognitionState.IDLE,
            statusNote = note,
        )
        if ((current.arFlowActive || report.isVerifiedSolved) && report.isVerifiedSolved && finalMs > 0L) {
            saveReportToHistory()
        }
    }

    fun returnToSetup(generateNextScramble: Boolean = false) {
        tickerJob?.cancel()
        saveInFlight = false
        lastAdaptiveStyle = SolvingStyle.BALANCED
        recognizer.reset()
        frameAnalyzer.reset()
        poseTracker.reset()
        stateHistory.clear()
        scrambleStableMatchFrames = 0
        mismatchStableFrames = 0
        scanStableColors = null
        scanStableFrames = 0
        val liveCube = CubeState.solved(3)
        _uiState.value = _uiState.value.copy(
            phase = CameraSolveModePhase.SETUP,
            arFlowActive = false,
            cubeState = liveCube,
            cubeStateSourceLabel = "Solved live cube",
            sixFaceScan = SixFaceScanState(),
            activeAnimation = null,
            scrambleVerified = false,
            scrambleMatchCount = 0,
            cubeScanStatus = CubeScanStatus.WAITING_FOR_CUBE,
            observedFrontColors = emptyList(),
            showMismatchWarning = false,
            mismatchWarningReason = null,
            turningStyle = SolvingStyle.BALANCED,
            inspectionPenalty = SolvePenalty.NONE,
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
            lastSavedRecordId = null,
            currentStage = analyzer.detectVerifiedStage(liveCube),
            poseConfidence = 0f,
            cubeLocked = false,
            poseTrackingHint = "Searching for cube",
            detectedBounds = null,
            liveDetectedColors = emptyList(),
            physicalTrack = null,
            statusNote = "Ready for next AR camera solve.",
        )
        if (generateNextScramble) {
            generateFreshScramble()
        }
    }

    /**
     * Entry point for CameraX [ImageAnalysis] frames on a background executor.
     * Runs at up to ~30 Hz (33ms floor) for zero-delay tracking & automatic SETUP cube detection.
     */
    fun onCameraFrame(
        image: ImageProxy,
        mirrorHorizontal: Boolean = false,
    ) {
        val nowMs = monotonicClockMs()
        val phase = _uiState.value.phase
        val activeAnalysis = phase == CameraSolveModePhase.SETUP ||
            phase == CameraSolveModePhase.RUNNING ||
            phase == CameraSolveModePhase.INSPECTION ||
            phase == CameraSolveModePhase.SCRAMBLE_CHECK
        val frameIntervalMs = if (phase == CameraSolveModePhase.RUNNING || phase == CameraSolveModePhase.INSPECTION) {
            33L // ~30 Hz zero-delay live tracking
        } else {
            66L // ~15 Hz automatic presence/color scan in SETUP & SCRAMBLE_CHECK
        }
        if (!activeAnalysis || nowMs - lastFrameAnalyzedMs < frameIntervalMs) {
            framesSkipped++
            image.close()
            return
        }
        lastFrameAnalyzedMs = nowMs
        val elapsedSolveMs = if (phase == CameraSolveModePhase.RUNNING) currentElapsedMs() else 0L
        val useFixedReticle = _uiState.value.sixFaceScan.active
        val bundle = try {
            frameAnalyzer.analyzeImageProxy(
                image = image,
                timestampMs = elapsedSolveMs,
                mirrorHorizontal = mirrorHorizontal,
                useFixedCenterRoi = useFixedReticle,
            )
        } finally {
            image.close()
        }

        framesAnalyzed++
        avgFrameMs = if (framesAnalyzed == 1L) bundle.processingTimeMs else avgFrameMs * 0.85f + bundle.processingTimeMs * 0.15f

        if (bundle.faceSnapshot.cubePresent &&
            (phase == CameraSolveModePhase.SETUP || phase == CameraSolveModePhase.SCRAMBLE_CHECK || phase == CameraSolveModePhase.INSPECTION)
        ) {
            frameAnalyzer.autoTuneWhiteBalance(bundle.faceSnapshot)
        }
        val profile = _uiState.value.frameProfile.copy(
            framesAnalyzed = framesAnalyzed,
            framesSkipped = framesSkipped,
            lastFrameMs = bundle.processingTimeMs,
            avgFrameMs = avgFrameMs,
        )
        _uiState.value = _uiState.value.copy(
            frameProfile = profile,
            lastHandSnapshot = bundle.handMotion,
            opticalCalibrationActive = frameAnalyzer.isCustomCalibrated,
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
        val before = _uiState.value
        val shouldFollowPose = before.phase != CameraSolveModePhase.REPORT &&
            before.phase != CameraSolveModePhase.PAUSED &&
            !before.sixFaceScan.active
        val current = if (shouldFollowPose) {
            val poseUpdate = poseTracker.update(
                observation = observation,
                handMotion = handMotion,
                nowMs = if (observation.timestampMs > 0L) observation.timestampMs else monotonicClockMs(),
                snapToVisibleFace = before.phase == CameraSolveModePhase.SETUP || before.phase == CameraSolveModePhase.INSPECTION,
            )
            val readableColors = if (
                observation.cubePresent &&
                observation.colors.size == 9 &&
                (observation.physicalTrack?.colorsReadable ?: (observation.meanConfidence >= 0.52f))
            ) {
                observation.colors
            } else {
                emptyList()
            }
            before.copy(
                cameraState = poseUpdate.cameraState,
                poseConfidence = poseUpdate.poseConfidence,
                cubeLocked = poseUpdate.cubeLocked,
                poseTrackingHint = poseUpdate.trackingStatusHint,
                detectedBounds = observation.detectedBounds,
                liveDetectedColors = readableColors,
                liveFrameAspect = observation.frameAspect,
                physicalTrack = observation.physicalTrack,
            ).also { _uiState.value = it }
        } else {
            if (before.liveFrameAspect != observation.frameAspect) {
                before.copy(liveFrameAspect = observation.frameAspect).also { _uiState.value = it }
            } else {
                before
            }
        }
        when (current.phase) {
            CameraSolveModePhase.SETUP -> {
                if (current.autoConnectEnabled) {
                    handleSetupAutoScanObservation(current, observation, handMotion)
                }
            }
            CameraSolveModePhase.SCRAMBLE_CHECK -> {
                if (current.sixFaceScan.active) {
                    handleSixFaceScanObservation(current, observation, handMotion)
                } else {
                    handleScrambleCheckObservation(current, observation, handMotion)
                }
            }
            CameraSolveModePhase.INSPECTION -> {
                handleInspectionObservation(current, observation, handMotion)
            }
            CameraSolveModePhase.RUNNING -> {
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
            else -> Unit
        }
    }

    private fun handleSetupAutoScanObservation(
        current: CameraTimerUiState,
        observation: ObservedFaceSnapshot,
        handMotion: HandMotionSnapshot,
    ) {
        if (!observation.cubePresent || handMotion.isOccluded || handMotion.globalCameraShake >= 0.35f) {
            scrambleStableMatchFrames = 0
            mismatchStableFrames = 0
            _uiState.value = current.copy(
                cubeScanStatus = CubeScanStatus.WAITING_FOR_CUBE,
                observedFrontColors = emptyList(),
                scrambleMatchCount = 0,
            )
            return
        }
        val observedColors = observation.colors
        val allSameFace = observedColors.size == 9 && observedColors.all { it == observedColors[0] }
        val expectedFront = (current.targetScrambleState ?: current.cubeState).getFaceStickers(CubeFace.F)
        val matches = expectedFront.indices.count { i ->
            i < observedColors.size && observedColors[i] == expectedFront[i]
        }

        if (current.scrambleText.isNotBlank() && matches == 9 && observation.meanConfidence >= 0.72f) {
            mismatchStableFrames = 0
            scrambleStableMatchFrames++
            if (scrambleStableMatchFrames >= 3) {
                scrambleStableMatchFrames = 0
                _uiState.value = current.copy(
                    scrambleVerified = true,
                    scrambleMatchCount = 9,
                    cubeScanStatus = CubeScanStatus.SCRAMBLE_MATCHED,
                    observedFrontColors = observedColors,
                    showMismatchWarning = false,
                    mismatchWarningReason = null,
                    scrambleCheckStatus = "Auto-connected (9/9) — starting inspection!",
                )
                confirmScrambleAndStartInspection(
                    inspectionEnabled = pendingInspectionEnabled,
                    voiceAlertEnabled = pendingVoiceAlertEnabled,
                )
            } else {
                _uiState.value = current.copy(
                    scrambleMatchCount = 9,
                    cubeScanStatus = CubeScanStatus.SCRAMBLE_MATCHED,
                    observedFrontColors = observedColors,
                    showMismatchWarning = false,
                    mismatchWarningReason = null,
                )
            }
        } else if (allSameFace && current.scrambleText.isNotBlank() && observation.meanConfidence >= 0.72f) {
            scrambleStableMatchFrames = 0
            mismatchStableFrames++
            _uiState.value = current.copy(
                cubeScanStatus = CubeScanStatus.SOLVED_DETECTED,
                observedFrontColors = observedColors,
                scrambleMatchCount = matches,
                showMismatchWarning = mismatchStableFrames >= 4,
                mismatchWarningReason = if (mismatchStableFrames >= 4) {
                    "Solved cube detected while a scramble is loaded. Apply the scramble (Yellow Top · White Bottom) or start from solved."
                } else {
                    null
                },
            )
        } else if (current.scrambleText.isNotBlank() && observation.meanConfidence >= 0.72f && matches < 6) {
            scrambleStableMatchFrames = 0
            mismatchStableFrames++
            _uiState.value = current.copy(
                cubeScanStatus = CubeScanStatus.MISMATCH_DETECTED,
                observedFrontColors = observedColors,
                scrambleMatchCount = matches,
                showMismatchWarning = mismatchStableFrames >= 6,
                mismatchWarningReason = if (mismatchStableFrames >= 6) {
                    "Front face matches only $matches/9 stickers. Hold Yellow on Top & White on Bottom, verify scramble, or re-scan."
                } else {
                    null
                },
            )
        } else {
            scrambleStableMatchFrames = 0
            _uiState.value = current.copy(
                observedFrontColors = observedColors,
                scrambleMatchCount = matches,
                cubeScanStatus = if (allSameFace) CubeScanStatus.SOLVED_DETECTED else CubeScanStatus.WAITING_FOR_CUBE,
            )
        }
    }

    private fun handleScrambleCheckObservation(
        current: CameraTimerUiState,
        observation: ObservedFaceSnapshot,
        handMotion: HandMotionSnapshot,
    ) {
        if (!observation.cubePresent || handMotion.isOccluded || handMotion.globalCameraShake >= 0.35f) {
            scrambleStableMatchFrames = 0
            mismatchStableFrames = 0
            _uiState.value = current.copy(
                scrambleVerified = false,
                scrambleMatchCount = 0,
                cubeScanStatus = CubeScanStatus.WAITING_FOR_CUBE,
                observedFrontColors = emptyList(),
                scrambleCheckStatus = "Show Yellow Top · White Bottom with Front face centered.",
            )
            return
        }
        val expectedFront = (current.targetScrambleState ?: current.cubeState).getFaceStickers(CubeFace.F)
        val observedColors = observation.colors
        val allSameFace = observedColors.size == 9 && observedColors.all { it == observedColors[0] }
        val matches = expectedFront.indices.count { i ->
            i < observedColors.size && observedColors[i] == expectedFront[i]
        }
        if (matches == 9 && observation.meanConfidence >= 0.72f && !handMotion.isHoldingOnly) {
            mismatchStableFrames = 0
            scrambleStableMatchFrames++
            if (scrambleStableMatchFrames >= 2) {
                _uiState.value = current.copy(
                    scrambleVerified = true,
                    scrambleMatchCount = 9,
                    cubeScanStatus = CubeScanStatus.SCRAMBLE_MATCHED,
                    observedFrontColors = observedColors,
                    showMismatchWarning = false,
                    mismatchWarningReason = null,
                    recognitionState = RecognitionState.TRACKING,
                    scrambleCheckStatus = "Front face matched (9/9) — starting automatically!",
                )
                confirmScrambleAndStartInspection(
                    inspectionEnabled = pendingInspectionEnabled,
                    voiceAlertEnabled = pendingVoiceAlertEnabled,
                )
            } else {
                _uiState.value = current.copy(
                    scrambleMatchCount = 9,
                    cubeScanStatus = CubeScanStatus.SCRAMBLE_MATCHED,
                    observedFrontColors = observedColors,
                    scrambleCheckStatus = "Front face matched (9/9) — locking on…",
                )
            }
        } else {
            scrambleStableMatchFrames = 0
            mismatchStableFrames++
            val solvedMismatch = allSameFace && current.scrambleText.isNotBlank() && observation.meanConfidence >= 0.72f
            val generalMismatch = !solvedMismatch && matches < 6 && observation.meanConfidence >= 0.72f && mismatchStableFrames >= 5
            _uiState.value = current.copy(
                scrambleVerified = false,
                scrambleMatchCount = matches,
                observedFrontColors = observedColors,
                cubeScanStatus = when {
                    solvedMismatch -> CubeScanStatus.SOLVED_DETECTED
                    generalMismatch -> CubeScanStatus.MISMATCH_DETECTED
                    else -> CubeScanStatus.WAITING_FOR_CUBE
                },
                showMismatchWarning = solvedMismatch || generalMismatch,
                mismatchWarningReason = when {
                    solvedMismatch -> "Cube appears solved! Apply the scramble first (Yellow Top · White Bottom), or switch to Solved Start."
                    generalMismatch -> "Front face matches $matches/9. Check Yellow Top / White Bottom orientation or re-apply scramble."
                    else -> null
                },
                scrambleCheckStatus = when {
                    solvedMismatch -> "Solved cube detected — apply scramble or start solved."
                    else -> "Front face matches $matches/9 stickers against scramble diagram."
                },
            )
        }
    }

    fun dismissMismatchWarning() {
        mismatchStableFrames = 0
        _uiState.value = _uiState.value.copy(
            showMismatchWarning = false,
            mismatchWarningReason = null,
        )
    }

    fun resolveMismatchStartSolved() {
        mismatchStableFrames = 0
        resetToSolvedStart()
    }

    fun setAutoConnectEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoConnectEnabled = enabled)
    }

    private fun handleInspectionObservation(
        current: CameraTimerUiState,
        observation: ObservedFaceSnapshot,
        handMotion: HandMotionSnapshot,
    ) {
        // Strict false-positive suppression during inspection: never auto-start on holding,
        // hand motion alone, camera shake, occlusion, or sudden lighting changes.
        val output = recognizer.processObservation(observation, handMotion, current.cubeState) ?: return
        when (output) {
            is RecognitionOutput.StateChanged -> {
                _uiState.value = current.copy(
                    recognitionState = output.state,
                    lastTrackingEvent = output.eventType,
                    statusNote = output.note ?: "Inspecting — move detected must be a real turn to start timer.",
                )
            }
            is RecognitionOutput.MoveConfirmed -> {
                // First real physical turn starts the solve automatically!
                solveStartMs = monotonicClockMs()
                pausedAccumMs = 0L
                pauseStartedMs = 0L
                stateHistory.clear()
                stateHistory.addLast(current.cubeState)
                _uiState.value = current.copy(
                    phase = CameraSolveModePhase.RUNNING,
                    elapsedMs = 0L,
                    recognitionState = if (output.isRotation) RecognitionState.WHOLE_CUBE_ROTATION else RecognitionState.TURN_CONFIRMED,
                    statusNote = "First turn detected (${output.moveToken}) — timer started!",
                )
                applyAcceptedMove(
                    moveToken = output.moveToken,
                    newState = output.newCubeState,
                    confidence = output.confidence,
                    isRotation = output.isRotation,
                    timestampMs = 0L,
                    wasCorrected = false,
                    originalPredicted = null,
                    stateLabel = if (output.isRotation) RecognitionState.WHOLE_CUBE_ROTATION else RecognitionState.TURN_CONFIRMED,
                )
            }
            is RecognitionOutput.NeedsCorrection -> Unit // Do not interrupt inspection countdown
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
        val totalPauses = updatedMoves.sumOf { if (it.pauseBeforeMs >= 750L) it.pauseBeforeMs else 0L }
        val detectedStyle = analyzer.classifySolvingStyle(
            faceTurnCount = faceTurns,
            avgTps = avgTps,
            peakRollingTps = maxOf(liveTps, avgTps),
            totalPauseMs = totalPauses,
            elapsedMs = timestampMs,
        )
        if (detectedStyle != lastAdaptiveStyle) {
            lastAdaptiveStyle = detectedStyle
            when (detectedStyle) {
                SolvingStyle.AGGRESSIVE, SolvingStyle.HIGH_TPS_BURST ->
                    recognizer.applyAdaptiveProfile(minIntervalMs = 65L, requiredStableFrames = 1)
                SolvingStyle.LOOKAHEAD_SMOOTH ->
                    recognizer.applyAdaptiveProfile(minIntervalMs = 95L, requiredStableFrames = 2)
                SolvingStyle.CHILL_RELAXED, SolvingStyle.BALANCED ->
                    recognizer.applyAdaptiveProfile(minIntervalMs = 120L, requiredStableFrames = 2)
            }
        }

        _uiState.value = current.copy(
            cubeState = newState,
            activeAnimation = anim,
            recognizedMoves = updatedMoves,
            currentStage = stageAfter,
            liveTps = liveTps,
            avgTps = avgTps,
            turningStyle = detectedStyle,
            recognitionState = if (newState.isSolved()) RecognitionState.SOLVED_VERIFIED else stateLabel,
            statusNote = if (newState.isSolved()) {
                "Solved detected & verified — preparing report."
            } else {
                "Applied $moveToken · ${detectedStyle.shortBadge} (${String.format("%.1f", liveTps)} TPS)"
            },
        )

        if (newState.isSolved() && updatedMoves.isNotEmpty()) {
            stopAndReview()
        }
    }

    // ---- Saving & UI Controls ----

    fun saveReportToHistory(sessionId: Long? = null) {
        val current = _uiState.value
        val report = current.report ?: return
        if (current.savedToHistory || saveInFlight) return
        saveInFlight = true

        val effectivePenalty = when {
            current.activeSolvePenalty == SolvePenalty.DNF ||
                current.inspectionPenalty == SolvePenalty.DNF ||
                !report.isVerifiedSolved -> SolvePenalty.DNF
            current.activeSolvePenalty == SolvePenalty.PLUS_TWO ||
                current.inspectionPenalty == SolvePenalty.PLUS_TWO -> SolvePenalty.PLUS_TWO
            else -> SolvePenalty.NONE
        }

        viewModelScope.launch {
            try {
                val targetSessionId = sessionId
                    ?: solveRepository.ensureDefaultSessionForEvent(CubeEvent.THREE.id).id
                val statusTag = if (report.isVerifiedSolved) "Verified" else "Unverified"
                val summaryNote = "[AR Camera · $statusTag] ${report.faceTurnCount} moves · ${String.format("%.2f", report.averageTps)} TPS"
                val roomId = if (report.finalTimeMs > 0L) {
                    solveRepository.saveSolve(
                        eventId = CubeEvent.THREE.id,
                        sessionId = targetSessionId,
                        rawTimeMs = report.finalTimeMs,
                        penalty = effectivePenalty,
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
                    lastSavedRecordId = record.id,
                    statusBanner = if (report.isVerifiedSolved) {
                        "Verified AR solve saved to Timer history & PB stats (no video stored)."
                    } else {
                        "Unverified solve logged as DNF in Timer history with report metadata."
                    },
                )
            } finally {
                saveInFlight = false
            }
        }
    }

    fun deleteLastSavedSolve() {
        val targetId = _uiState.value.lastSavedRecordId
            ?: _uiState.value.savedRecords.firstOrNull()?.id
            ?: return
        deleteSavedRecord(targetId)
        _uiState.value = _uiState.value.copy(
            savedToHistory = false,
            lastSavedRecordId = null,
        )
    }

    fun deleteSavedRecord(id: String) {
        val target = _uiState.value.savedRecords.firstOrNull { it.id == id }
        viewModelScope.launch {
            cameraSolveRepository.deleteRecord(id)
            target?.roomSolveId?.let { roomId ->
                runCatching { solveRepository.deleteSolve(roomId) }
            }
            _uiState.value = _uiState.value.copy(
                savedToHistory = if (_uiState.value.lastSavedRecordId == id) false else _uiState.value.savedToHistory,
                lastSavedRecordId = if (_uiState.value.lastSavedRecordId == id) null else _uiState.value.lastSavedRecordId,
                statusBanner = "Deleted saved AR solve from history & statistics.",
            )
        }
    }

    fun updateCameraState(cameraState: CameraState) {
        poseTracker.notifyManualOrbit(cameraState, monotonicClockMs())
        _uiState.value = _uiState.value.copy(cameraState = cameraState)
    }

    fun setDiagnosticsSheetVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showDiagnosticsSheet = visible)
    }

    fun setManualMoveSheetVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showManualMoveSheet = visible)
    }

    fun setActiveSolvePenalty(penalty: SolvePenalty) {
        val current = _uiState.value
        _uiState.value = current.copy(
            activeSolvePenalty = penalty,
            inspectionPenalty = if (current.phase == CameraSolveModePhase.INSPECTION) penalty else current.inspectionPenalty,
        )
    }

    fun resetOpticalCalibration() {
        frameAnalyzer.resetCalibration()
        _uiState.value = _uiState.value.copy(
            opticalCalibrationActive = false,
            statusBanner = "Lighting & white-balance baseline reset.",
        )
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
                when (_uiState.value.phase) {
                    CameraSolveModePhase.INSPECTION -> {
                        tickInspection()
                        delay(50L)
                    }
                    CameraSolveModePhase.RUNNING -> {
                        val elapsed = currentElapsedMs()
                        val moves = _uiState.value.recognizedMoves
                        val faceTurns = moves.count { !it.isRotation }
                        _uiState.value = _uiState.value.copy(
                            elapsedMs = elapsed,
                            liveTps = analyzer.rollingTps(moves, elapsed),
                            avgTps = if (elapsed > 0L) faceTurns / (elapsed / 1_000f) else 0f,
                        )
                        delay(32L)
                    }
                    else -> {
                        delay(80L)
                    }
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
        private val scrambleService: ScrambleService = ScrambleService(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CameraTimerViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return CameraTimerViewModel(
                cameraSolveRepository = cameraSolveRepository,
                solveRepository = solveRepository,
                scrambleService = scrambleService,
            ) as T
        }
    }
}
