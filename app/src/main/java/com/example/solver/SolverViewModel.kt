package com.example.solver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.cube.ParsedCubeMove
import com.example.timer.model.CubeEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed class SolverStatus {
    data object Idle : SolverStatus()
    data object Solving : SolverStatus()
    data object AlreadySolved : SolverStatus()
    data class SolvedVerified(val solverName: String, val durationMs: Long) : SolverStatus()
    data class Invalid(val summary: String) : SolverStatus()
    data class Unsupported(val reason: String) : SolverStatus()
    data class Error(val reason: String) : SolverStatus()
}

data class SolverUiState(
    val isLoaded: Boolean = false,
    val selectedTab: SolverTab = SolverTab.INPUT,
    val cubeSize: Int = 3,
    // Editable input state (manual entry / camera / imported from playground)
    val inputState: CubeState = CubeState.solved(3),
    val selectedFace: CubeFace = CubeFace.F,
    val selectedPaintColor: CubeColor = CubeColor.WHITE,
    val paintUndoStack: List<CubeState> = emptyList(),
    val validation: DetailedValidationResult = CubeValidator.validate(CubeState.solved(3)),
    val show2DNet: Boolean = false,
    val cameraState: CameraState = CameraState(),
    // Camera scanning state
    val scanFaceOrderIndex: Int = 0,
    val scannedFaces: Set<CubeFace> = emptySet(),
    val pendingScanSamples: List<ClassifiedSticker> = emptyList(),
    val scanLightingHint: String = "Center the face inside the grid.",
    // Solver output & verified playback
    val status: SolverStatus = SolverStatus.Idle,
    val originalSolvedState: CubeState? = null,
    val playbackState: CubeState = CubeState.solved(3),
    val solutionMoves: List<ParsedCubeMove> = emptyList(),
    val solutionNotation: String = "",
    val solverName: String = "",
    val solutionVerified: Boolean = false,
    val currentStepIndex: Int = 0, // 0 = original scrambled state, moves.size = solved
    val isPlaying: Boolean = false,
    val playbackSpeedMs: Int = 550,
    val explanationMode: SolverExplanationMode = SolverExplanationMode.BEGINNER,
    val activeAnimation: ActiveTurnAnimation? = null,
    // History & dialogs
    val savedSolutions: List<SavedSolution> = emptyList(),
    val bannerMessage: String? = null,
) {
    val activeScanFace: CubeFace
        get() = scanOrder.getOrElse(scanFaceOrderIndex) { CubeFace.F }

    val nextMoveToApply: ParsedCubeMove?
        get() = if (currentStepIndex in solutionMoves.indices) solutionMoves[currentStepIndex] else null

    val lastAppliedMove: ParsedCubeMove?
        get() = if (currentStepIndex > 0 && currentStepIndex <= solutionMoves.size) {
            solutionMoves[currentStepIndex - 1]
        } else null

    val remainingMoves: Int
        get() = (solutionMoves.size - currentStepIndex).coerceAtLeast(0)

    val currentExplanation: MoveExplanation?
        get() {
            val move = nextMoveToApply ?: lastAppliedMove ?: return null
            val refState = if (nextMoveToApply != null) playbackState else {
                // Before the last applied move
                val orig = originalSolvedState ?: return null
                val copy = orig.copy()
                for (i in 0 until (currentStepIndex - 1)) copy.applyParsedMove(solutionMoves[i])
                copy
            }
            return MoveExplanation.explain(move, refState)
        }

    val highlightedFace: CubeFace?
        get() = when {
            selectedTab == SolverTab.SOLUTION && nextMoveToApply != null ->
                MoveExplanation.explain(nextMoveToApply!!, playbackState).affectedFace
            else -> null
        }

    companion object {
        val scanOrder: List<CubeFace> = listOf(
            CubeFace.F,
            CubeFace.R,
            CubeFace.B,
            CubeFace.L,
            CubeFace.U,
            CubeFace.D,
        )
    }
}

class SolverViewModel(
    private val repository: SolverPreferencesRepository,
    private val animateTurns: Boolean = true,
    private val solveDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SolverUiState())
    val uiState: StateFlow<SolverUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null
    private var animationJob: Job? = null
    private var solveJob: Job? = null
    private var nextAnimId = 1L

    init {
        viewModelScope.launch {
            val saved = repository.savedSolutions.first()
            val mode = repository.explanationMode.first()
            val speed = repository.playbackSpeedMs.first()
            _uiState.update {
                it.copy(
                    isLoaded = true,
                    savedSolutions = saved,
                    explanationMode = mode,
                    playbackSpeedMs = speed,
                )
            }
        }
    }

    fun selectTab(tab: SolverTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectCubeSize(size: Int) {
        val clamped = size.coerceIn(2, 3)
        if (clamped == _uiState.value.cubeSize) return
        cancelJobs()
        val fresh = CubeState.solved(clamped)
        _uiState.update {
            it.copy(
                cubeSize = clamped,
                inputState = fresh,
                playbackState = fresh,
                originalSolvedState = null,
                paintUndoStack = emptyList(),
                scannedFaces = emptySet(),
                scanFaceOrderIndex = 0,
                pendingScanSamples = emptyList(),
                validation = CubeValidator.validate(fresh),
                status = SolverStatus.Idle,
                solutionMoves = emptyList(),
                solutionNotation = "",
                solutionVerified = false,
                currentStepIndex = 0,
                activeAnimation = null,
                bannerMessage = "Switched solver to ${clamped}×${clamped}.",
            )
        }
    }

    fun selectFace(face: CubeFace) {
        _uiState.update { it.copy(selectedFace = face) }
    }

    fun selectPaintColor(color: CubeColor) {
        _uiState.update { it.copy(selectedPaintColor = color) }
    }

    fun toggle2DNet() {
        _uiState.update { it.copy(show2DNet = !it.show2DNet) }
    }

    fun updateCamera(camera: CameraState) {
        _uiState.update {
            it.copy(
                cameraState = camera.copy(
                    pitchDeg = camera.pitchDeg.coerceIn(-85f, 85f),
                    zoom = camera.zoom.coerceIn(0.65f, 1.65f),
                ),
            )
        }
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

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    // ---- Manual Input ----

    fun paintSticker(face: CubeFace, row: Int, col: Int) {
        val state = _uiState.value
        val next = state.inputState.withSticker(face, row, col, state.selectedPaintColor)
        if (next == state.inputState) return
        val undoStack = (state.paintUndoStack + state.inputState).takeLast(30)
        applyInputState(next, undoStack = undoStack)
    }

    fun undoPaint() {
        val stack = _uiState.value.paintUndoStack
        if (stack.isEmpty()) return
        val previous = stack.last()
        applyInputState(previous, undoStack = stack.dropLast(1))
    }

    fun resetInputToSolved() {
        cancelJobs()
        val solved = CubeState.solved(_uiState.value.cubeSize)
        applyInputState(
            solved,
            undoStack = emptyList(),
            banner = "Reset ${_uiState.value.cubeSize}×${_uiState.value.cubeSize} input to solved state.",
        )
        _uiState.update { it.copy(scannedFaces = emptySet(), scanFaceOrderIndex = 0) }
    }

    fun loadFromPlayground(cubeState: CubeState) {
        cancelJobs()
        if (cubeState.size !in 2..3) {
            _uiState.update {
                it.copy(
                    status = SolverStatus.Unsupported(
                        "Your Playground cube is ${cubeState.size}×${cubeState.size}. Phase 4 Solver currently supports 2×2 and 3×3 cubes.",
                    ),
                    bannerMessage = "Solver supports 2×2 and 3×3 cubes only right now.",
                )
            }
            return
        }
        val copy = cubeState.copy()
        _uiState.update {
            it.copy(
                cubeSize = copy.size,
                inputState = copy,
                playbackState = copy,
                originalSolvedState = null,
                paintUndoStack = emptyList(),
                validation = CubeValidator.validate(copy),
                status = SolverStatus.Idle,
                solutionMoves = emptyList(),
                solutionNotation = "",
                solutionVerified = false,
                currentStepIndex = 0,
                selectedTab = SolverTab.INPUT,
                activeAnimation = null,
                bannerMessage = "Imported ${copy.size}×${copy.size} cube state from 3D Playground.",
            )
        }
    }

    fun loadFromScramble(event: CubeEvent?, notation: String) {
        if (notation.isBlank()) {
            _uiState.update { it.copy(bannerMessage = "No active Timer scramble available.") }
            return
        }
        val size = event?.let { CubeState.cubeSizeForEvent(it) } ?: _uiState.value.cubeSize
        if (size !in 2..3) {
            _uiState.update { it.copy(bannerMessage = "Active Timer event (${event?.shortLabel}) is not 2×2 or 3×3.") }
            return
        }
        val parsed = CubeState.parseMoveSequence(notation, size)
        if (parsed is MoveParseResult.Invalid) {
            _uiState.update { it.copy(bannerMessage = "Could not parse scramble: ${parsed.summary}") }
            return
        }
        val state = CubeState.solved(size).applyScramble(notation)
        cancelJobs()
        _uiState.update {
            it.copy(
                cubeSize = size,
                inputState = state,
                playbackState = state,
                originalSolvedState = null,
                paintUndoStack = emptyList(),
                validation = CubeValidator.validate(state),
                status = SolverStatus.Idle,
                solutionMoves = emptyList(),
                solutionNotation = "",
                solutionVerified = false,
                currentStepIndex = 0,
                selectedTab = SolverTab.INPUT,
                activeAnimation = null,
                bannerMessage = "Loaded ${size}×${size} Timer scramble (${parsed.let { p -> (p as MoveParseResult.Valid).moves.size }} moves).",
            )
        }
    }

    // ---- Camera Scanning ----

    fun updateLiveScanSamples(samples: List<ClassifiedSticker>) {
        val expected = _uiState.value.cubeSize * _uiState.value.cubeSize
        if (samples.size != expected) return
        _uiState.update {
            it.copy(
                pendingScanSamples = samples,
                scanLightingHint = StickerColorClassifier.lightingHint(samples),
            )
        }
    }

    fun cyclePendingScanSticker(index: Int) {
        val current = _uiState.value.pendingScanSamples
        if (index !in current.indices) return
        val order = CubeColor.entries
        val nextColor = order[(order.indexOf(current[index].color) + 1) % order.size]
        val updated = current.toMutableList().apply {
            this[index] = this[index].copy(color = nextColor, confidence = 1f, isUncertain = false)
        }
        _uiState.update { it.copy(pendingScanSamples = updated) }
    }

    fun confirmScannedFace() {
        val state = _uiState.value
        val expected = state.cubeSize * state.cubeSize
        if (state.pendingScanSamples.size != expected) {
            _uiState.update { it.copy(bannerMessage = "Align face inside the grid first.") }
            return
        }
        val face = state.activeScanFace
        val colors = state.pendingScanSamples.map { it.color }
        val updatedInput = state.inputState.withFaceStickers(face, colors)
        val scanned = state.scannedFaces + face
        val nextOrderIdx = (state.scanFaceOrderIndex + 1).coerceAtMost(SolverUiState.scanOrder.lastIndex)
        val allDone = scanned.size == 6
        val validation = CubeValidator.validate(updatedInput)
        _uiState.update {
            it.copy(
                inputState = updatedInput,
                playbackState = updatedInput,
                scannedFaces = scanned,
                scanFaceOrderIndex = nextOrderIdx,
                validation = validation,
                status = if (allDone && !validation.isValidForSolver) {
                    SolverStatus.Invalid(validation.summary)
                } else {
                    SolverStatus.Idle
                },
                selectedTab = if (allDone) SolverTab.INPUT else SolverTab.SCAN,
                bannerMessage = if (allDone) {
                    if (validation.isValidForSolver) "All 6 faces scanned & validated! Ready to solve."
                    else "All 6 faces scanned. Fix validation error: ${validation.summary}"
                } else {
                    "Captured ${face.notationChar} face (${scanned.size}/6). Next: ${SolverUiState.scanOrder[nextOrderIdx].notationChar}."
                },
            )
        }
    }

    fun selectScanFaceIndex(idx: Int) {
        val clamped = idx.coerceIn(0, SolverUiState.scanOrder.lastIndex)
        _uiState.update { it.copy(scanFaceOrderIndex = clamped, pendingScanSamples = emptyList()) }
    }

    fun resetScanProgress() {
        _uiState.update {
            it.copy(
                scannedFaces = emptySet(),
                scanFaceOrderIndex = 0,
                pendingScanSamples = emptyList(),
                scanLightingHint = "Center the face inside the grid.",
            )
        }
    }

    // ---- Solver & Mandatory Verification ----

    fun solveCurrentCube() {
        val snapshot = _uiState.value.inputState.copy()
        val validation = CubeValidator.validate(snapshot)
        cancelJobs()

        if (snapshot.size !in 2..3) {
            _uiState.update {
                it.copy(
                    validation = validation,
                    status = SolverStatus.Unsupported(
                        "Solving ${snapshot.size}×${snapshot.size} cubes is not supported in Phase 4.",
                    ),
                    solutionMoves = emptyList(),
                    solutionNotation = "",
                    solutionVerified = false,
                )
            }
            return
        }

        if (!validation.isValidForSolver) {
            _uiState.update {
                it.copy(
                    validation = validation,
                    status = SolverStatus.Invalid(validation.summary),
                    solutionMoves = emptyList(),
                    solutionNotation = "",
                    solutionVerified = false,
                    bannerMessage = "Cannot solve invalid cube: ${validation.summary}",
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                status = SolverStatus.Solving,
                validation = validation,
                solutionMoves = emptyList(),
                solutionNotation = "",
                solutionVerified = false,
                currentStepIndex = 0,
                activeAnimation = null,
            )
        }

        solveJob = viewModelScope.launch {
            val result = SwiftCubeSolverEngine.solve(snapshot, solveDispatcher)
            when (result) {
                is SolveResult.AlreadySolved -> _uiState.update {
                    it.copy(
                        status = SolverStatus.AlreadySolved,
                        originalSolvedState = result.originalState,
                        playbackState = result.originalState,
                        solutionMoves = emptyList(),
                        solutionNotation = "",
                        solverName = result.solverName,
                        solutionVerified = true,
                        currentStepIndex = 0,
                        selectedTab = SolverTab.SOLUTION,
                        bannerMessage = "Cube is already solved!",
                    )
                }
                is SolveResult.Solved -> _uiState.update {
                    it.copy(
                        status = SolverStatus.SolvedVerified(result.solverName, result.solveDurationMs),
                        originalSolvedState = result.originalState,
                        playbackState = result.originalState,
                        solutionMoves = result.moves,
                        solutionNotation = result.notation,
                        solverName = result.solverName,
                        solutionVerified = result.verified,
                        currentStepIndex = 0,
                        selectedTab = SolverTab.SOLUTION,
                        bannerMessage = "Solved in ${result.moves.size} moves (verified ✓).",
                    )
                }
                is SolveResult.InvalidState -> _uiState.update {
                    it.copy(
                        validation = result.validation,
                        status = SolverStatus.Invalid(result.validation.summary),
                        solutionVerified = false,
                        bannerMessage = "Invalid state: ${result.validation.summary}",
                    )
                }
                is SolveResult.UnsupportedSize -> _uiState.update {
                    it.copy(
                        status = SolverStatus.Unsupported(result.reason),
                        solutionVerified = false,
                    )
                }
                is SolveResult.Failed -> _uiState.update {
                    it.copy(
                        status = SolverStatus.Error(result.reason),
                        solutionVerified = false,
                        bannerMessage = result.reason,
                    )
                }
            }
        }
    }

    // ---- Step-by-Step Playback ----

    fun togglePlayback() {
        val state = _uiState.value
        if (state.isPlaying) {
            stopPlayback()
            return
        }
        val moves = state.solutionMoves
        val orig = state.originalSolvedState ?: return
        if (moves.isEmpty() || !state.solutionVerified) return

        cancelPlaybackAndAnimation()
        var startIdx = state.currentStepIndex
        if (startIdx >= moves.size) {
            startIdx = 0
            _uiState.update { it.copy(currentStepIndex = 0, playbackState = orig.copy()) }
        }
        _uiState.update { it.copy(isPlaying = true) }

        playbackJob = viewModelScope.launch {
            var idx = startIdx
            while (idx < moves.size && _uiState.value.isPlaying) {
                val move = moves[idx]
                val before = stateAtStep(orig, moves, idx)
                val after = before.applyParsedMoveImmutable(move)
                idx += 1
                _uiState.update { it.copy(currentStepIndex = idx) }
                val stepMs = _uiState.value.playbackSpeedMs.toLong()
                playAnimatedFrameAwait(before, move, after, minOf(stepMs - 60L, 380L).coerceAtLeast(80L))
                if (idx < moves.size) {
                    delay((stepMs * 0.4f).toLong().coerceAtLeast(60L))
                }
            }
            _uiState.update { it.copy(isPlaying = false) }
        }
    }

    fun stepNext() {
        val state = _uiState.value
        val orig = state.originalSolvedState ?: return
        if (state.currentStepIndex >= state.solutionMoves.size) return
        stopPlayback()
        val before = stateAtStep(orig, state.solutionMoves, state.currentStepIndex)
        val move = state.solutionMoves[state.currentStepIndex]
        val after = before.applyParsedMoveImmutable(move)
        _uiState.update { it.copy(currentStepIndex = state.currentStepIndex + 1) }
        runTurnAnimation(before, move, after)
    }

    fun stepPrev() {
        val state = _uiState.value
        val orig = state.originalSolvedState ?: return
        if (state.currentStepIndex <= 0) return
        stopPlayback()
        val before = stateAtStep(orig, state.solutionMoves, state.currentStepIndex)
        val moveToUndo = state.solutionMoves[state.currentStepIndex - 1]
        val after = stateAtStep(orig, state.solutionMoves, state.currentStepIndex - 1)
        _uiState.update { it.copy(currentStepIndex = state.currentStepIndex - 1) }
        runTurnAnimation(before, moveToUndo.inverse(), after)
    }

    fun restartPlayback() {
        val orig = _uiState.value.originalSolvedState ?: return
        cancelPlaybackAndAnimation()
        _uiState.update {
            it.copy(
                currentStepIndex = 0,
                playbackState = orig.copy(),
                activeAnimation = null,
            )
        }
    }

    fun jumpToStep(stepIndex: Int) {
        val state = _uiState.value
        val orig = state.originalSolvedState ?: return
        val clamped = stepIndex.coerceIn(0, state.solutionMoves.size)
        cancelPlaybackAndAnimation()
        _uiState.update {
            it.copy(
                currentStepIndex = clamped,
                playbackState = stateAtStep(orig, state.solutionMoves, clamped),
                activeAnimation = null,
            )
        }
    }

    fun setPlaybackSpeedMs(speedMs: Int) {
        val clamped = speedMs.coerceIn(180, 1400)
        _uiState.update { it.copy(playbackSpeedMs = clamped) }
        viewModelScope.launch { repository.savePlaybackSpeedMs(clamped) }
    }

    fun setExplanationMode(mode: SolverExplanationMode) {
        _uiState.update { it.copy(explanationMode = mode) }
        viewModelScope.launch { repository.saveExplanationMode(mode) }
    }

    // ---- Saved Solution History ----

    fun saveCurrentSolution(name: String) {
        val state = _uiState.value
        val orig = state.originalSolvedState
        if (orig == null || !state.solutionVerified) {
            _uiState.update { it.copy(bannerMessage = "Solve and verify a cube before saving.") }
            return
        }
        val trimmed = name.trim().take(48)
        if (trimmed.isBlank()) return
        val now = System.currentTimeMillis()
        val entry = SavedSolution(
            id = "sol_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            cubeSize = orig.size,
            originalStateJson = orig.serialize(),
            solutionNotation = state.solutionNotation,
            moveCount = state.solutionMoves.size,
            solverName = state.solverName,
            verified = true,
            createdAtMs = now,
            updatedAtMs = now,
        )
        val updated = listOf(entry) + state.savedSolutions
        _uiState.update { it.copy(savedSolutions = updated, bannerMessage = "Saved solution '$trimmed'.") }
        viewModelScope.launch { repository.saveSolutions(updated) }
    }

    fun renameSolution(id: String, newName: String) {
        val trimmed = newName.trim().take(48)
        if (trimmed.isBlank()) return
        val updated = _uiState.value.savedSolutions.map {
            if (it.id == id) it.copy(name = trimmed, updatedAtMs = System.currentTimeMillis()) else it
        }
        _uiState.update { it.copy(savedSolutions = updated, bannerMessage = "Renamed solution.") }
        viewModelScope.launch { repository.saveSolutions(updated) }
    }

    fun deleteSolution(id: String) {
        val updated = _uiState.value.savedSolutions.filterNot { it.id == id }
        _uiState.update { it.copy(savedSolutions = updated, bannerMessage = "Deleted saved solution.") }
        viewModelScope.launch { repository.saveSolutions(updated) }
    }

    fun reopenSolution(entry: SavedSolution, autoPlay: Boolean = false) {
        val orig = CubeState.deserialize(entry.originalStateJson) ?: run {
            _uiState.update { it.copy(bannerMessage = "Could not restore saved cube state.") }
            return
        }
        val parse = CubeState.parseMoveSequence(entry.solutionNotation, orig.size)
        if (parse is MoveParseResult.Invalid) {
            _uiState.update { it.copy(bannerMessage = "Saved solution notation is invalid.") }
            return
        }
        val moves = (parse as MoveParseResult.Valid).moves
        if (!SwiftCubeSolverEngine.verifySolution(orig, moves)) {
            _uiState.update { it.copy(bannerMessage = "Saved solution failed verification check.") }
            return
        }
        cancelJobs()
        _uiState.update {
            it.copy(
                cubeSize = orig.size,
                inputState = orig,
                originalSolvedState = orig,
                playbackState = orig,
                validation = CubeValidator.validate(orig),
                solutionMoves = moves,
                solutionNotation = entry.solutionNotation,
                solverName = entry.solverName,
                solutionVerified = true,
                status = if (moves.isEmpty()) SolverStatus.AlreadySolved else SolverStatus.SolvedVerified(entry.solverName, 0L),
                currentStepIndex = 0,
                selectedTab = SolverTab.SOLUTION,
                activeAnimation = null,
                bannerMessage = "Opened '${entry.name}' (${moves.size} moves · verified ✓).",
            )
        }
        if (autoPlay && moves.isNotEmpty()) {
            togglePlayback()
        }
    }

    // ---- Internal helpers ----

    private fun applyInputState(
        next: CubeState,
        undoStack: List<CubeState>,
        banner: String? = null,
    ) {
        val validation = CubeValidator.validate(next)
        _uiState.update {
            it.copy(
                inputState = next,
                playbackState = next,
                paintUndoStack = undoStack,
                validation = validation,
                status = SolverStatus.Idle,
                solutionMoves = emptyList(),
                solutionNotation = "",
                solutionVerified = false,
                currentStepIndex = 0,
                bannerMessage = banner,
            )
        }
    }

    private fun stateAtStep(orig: CubeState, moves: List<ParsedCubeMove>, step: Int): CubeState {
        val working = orig.copy()
        for (i in 0 until step.coerceIn(0, moves.size)) {
            working.applyParsedMove(moves[i])
        }
        return working
    }

    private fun runTurnAnimation(before: CubeState, move: ParsedCubeMove, target: CubeState) {
        animationJob?.cancel()
        if (!animateTurns) {
            _uiState.update { it.copy(playbackState = target, activeAnimation = null) }
            return
        }
        val animId = nextAnimId++
        animationJob = viewModelScope.launch {
            playAnimatedFrameAwait(before, move, target, 240L, animId)
        }
    }

    private suspend fun playAnimatedFrameAwait(
        before: CubeState,
        move: ParsedCubeMove,
        target: CubeState,
        durationMs: Long,
        animId: Long = nextAnimId++,
    ) {
        if (!animateTurns || durationMs <= 40L) {
            _uiState.update { it.copy(playbackState = target, activeAnimation = null) }
            return
        }
        val steps = (durationMs / 16L).toInt().coerceIn(4, 20)
        val frameDelay = (durationMs / steps).coerceAtLeast(10L)
        for (s in 1 until steps) {
            val linear = s.toFloat() / steps.toFloat()
            val inv = 1f - linear
            val eased = 1f - inv * inv * inv
            _uiState.update {
                it.copy(
                    activeAnimation = ActiveTurnAnimation(
                        id = animId,
                        baseState = before,
                        move = move,
                        progress = eased,
                    ),
                )
            }
            delay(frameDelay)
        }
        _uiState.update { it.copy(playbackState = target, activeAnimation = null) }
    }

    private fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlaying = false) }
    }

    private fun cancelPlaybackAndAnimation() {
        stopPlayback()
        animationJob?.cancel()
        animationJob = null
    }

    private fun cancelJobs() {
        cancelPlaybackAndAnimation()
        solveJob?.cancel()
        solveJob = null
    }

    override fun onCleared() {
        cancelJobs()
        super.onCleared()
    }

    class Factory(
        private val repository: SolverPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SolverViewModel(repository = repository) as T
        }
    }
}
