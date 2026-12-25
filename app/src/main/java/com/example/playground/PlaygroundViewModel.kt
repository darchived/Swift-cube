package com.example.playground

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.cube.ParsedCubeMove
import com.example.timer.model.CubeEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class PlaygroundTab(val label: String) {
    MOVES("Moves"),
    SCRAMBLE("Scramble"),
    ALGORITHMS("Algorithms"),
    HISTORY("History"),
}

data class PlaygroundUiState(
    val isLoaded: Boolean = false,
    val selectedTab: PlaygroundTab = PlaygroundTab.MOVES,
    val cubeSize: Int = 3,
    val cubeState: CubeState = CubeState.solved(3),
    val baseState: CubeState = CubeState.solved(3),
    val historyMoves: List<ParsedCubeMove> = emptyList(),
    val historyCursor: Int = 0,
    val isSolved: Boolean = true,
    val isStateValid: Boolean = true,
    val validationIssue: String? = null,
    val cameraState: CameraState = CameraState(),
    val interactionMode: CubeInteractionMode = CubeInteractionMode.ORBIT,
    val show2DNet: Boolean = false,
    val activeAnimation: ActiveTurnAnimation? = null,
    // Appearance & Presets
    val appearance: CubeAppearanceConfig = CubeAppearanceConfig(),
    val activePresetId: String = BuiltInCubePresets.swiftStandard.id,
    val customPresets: List<CubeAppearancePreset> = emptyList(),
    val exportedPresetJson: String? = null,
    // Scramble playback
    val loadedScrambleText: String = "",
    val loadedScrambleEventLabel: String = "",
    val loadedScrambleCubeSize: Int = 3,
    val scrambleMoves: List<ParsedCubeMove> = emptyList(),
    val scrambleStepIndex: Int = 0,
    val isPlayingScramble: Boolean = false,
    val playbackSpeedMs: Int = 380,
    val scrambleNotice: String? = null,
    // Algorithm workspace
    val algorithmInput: String = "",
    val algorithmParseResult: MoveParseResult = MoveParseResult.Valid(emptyList()),
    val algorithmMoves: List<ParsedCubeMove> = emptyList(),
    val algorithmStepIndex: Int = 0,
    val isPlayingAlgorithm: Boolean = false,
    val savedAlgorithms: List<SavedAlgorithm> = emptyList(),
    val selectedAlgorithmId: String? = null,
    // Banners / dialogs
    val bannerMessage: String? = null,
    val exportedStateJson: String? = null,
) {
    val canUndo: Boolean get() = historyCursor > 0
    val canRedo: Boolean get() = historyCursor < historyMoves.size
    val lastAppliedMove: ParsedCubeMove?
        get() = if (historyCursor > 0 && historyCursor <= historyMoves.size) {
            historyMoves[historyCursor - 1]
        } else null
    val allPresets: List<CubeAppearancePreset>
        get() = BuiltInCubePresets.all + customPresets
    val currentScrambleMove: ParsedCubeMove?
        get() = if (scrambleStepIndex in scrambleMoves.indices) scrambleMoves[scrambleStepIndex] else null
    val currentAlgorithmMove: ParsedCubeMove?
        get() = if (algorithmStepIndex in algorithmMoves.indices) algorithmMoves[algorithmStepIndex] else null
}

class PlaygroundViewModel(
    private val repository: PlaygroundPreferencesRepository,
    private val animateTurns: Boolean = true,
) : ViewModel() {

    private val history = MoveHistoryController(3)
    private val _uiState = MutableStateFlow(PlaygroundUiState())
    val uiState: StateFlow<PlaygroundUiState> = _uiState.asStateFlow()

    private var animationJob: Job? = null
    private var playbackJob: Job? = null
    private var nextAnimId = 1L

    init {
        viewModelScope.launch {
            val savedSize = repository.selectedCubeSize.first().coerceIn(2, 7)
            val savedSpeed = repository.playbackSpeedMs.first().coerceIn(120, 1200)
            val savedAppearance = repository.activeAppearance.first()
            val savedPresetId = repository.activePresetId.first()
            val savedPresets = repository.customPresets.first()
            val savedAlgos = repository.savedAlgorithms.first()

            val snap = history.resetToSolved(savedSize)
            _uiState.update {
                it.copy(
                    isLoaded = true,
                    cubeSize = snap.cubeSize,
                    cubeState = snap.currentState,
                    baseState = snap.baseState,
                    historyMoves = snap.moves,
                    historyCursor = snap.cursor,
                    isSolved = snap.isSolved,
                    isStateValid = snap.currentState.validate().isValid,
                    validationIssue = snap.currentState.validate().issues.firstOrNull(),
                    playbackSpeedMs = savedSpeed,
                    appearance = savedAppearance,
                    activePresetId = savedPresetId,
                    customPresets = savedPresets,
                    savedAlgorithms = savedAlgos,
                    cameraState = CameraState(
                        yawDeg = savedAppearance.defaultYawDeg,
                        pitchDeg = savedAppearance.defaultPitchDeg,
                        zoom = savedAppearance.defaultZoom,
                    ),
                )
            }
        }
    }

    fun selectTab(tab: PlaygroundTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setInteractionMode(mode: CubeInteractionMode) {
        _uiState.update { it.copy(interactionMode = mode) }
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

    fun zoomBy(delta: Float) {
        val current = _uiState.value.cameraState
        updateCamera(current.copy(zoom = current.zoom + delta))
    }

    fun resetCamera() {
        val app = _uiState.value.appearance
        _uiState.update {
            it.copy(
                cameraState = CameraState(
                    yawDeg = app.defaultYawDeg,
                    pitchDeg = app.defaultPitchDeg,
                    zoom = app.defaultZoom,
                ),
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    // ---- Cube size & core move engine ----

    fun selectCubeSize(size: Int) {
        val clamped = size.coerceIn(2, 7)
        if (clamped == _uiState.value.cubeSize) return
        cancelPlaybackAndAnimation()
        val snap = history.resetToSolved(clamped)
        _uiState.update { state ->
            val updatedParse = CubeState.parseMoveSequence(state.algorithmInput, clamped)
            state.copy(
                cubeSize = clamped,
                scrambleStepIndex = 0,
                loadedScrambleText = if (state.loadedScrambleCubeSize == clamped) state.loadedScrambleText else "",
                scrambleMoves = if (state.loadedScrambleCubeSize == clamped) state.scrambleMoves else emptyList(),
                algorithmParseResult = updatedParse,
                algorithmMoves = if (updatedParse is MoveParseResult.Valid) updatedParse.moves else emptyList(),
                algorithmStepIndex = 0,
                bannerMessage = "Switched to ${clamped}×${clamped} cube.",
            ).withSnapshot(snap)
        }
        viewModelScope.launch { repository.saveSelectedCubeSize(clamped) }
    }

    fun performMoveToken(token: String) {
        val parsed = CubeState.parseSingleMove(token, _uiState.value.cubeSize) ?: return
        performMove(parsed)
    }

    fun performMove(move: ParsedCubeMove) {
        stopPlayback()
        val before = history.snapshot().currentState
        val snap = history.applyMove(move)
        runTurnAnimation(before, move, snap)
    }

    fun undo() {
        stopPlayback()
        val before = history.snapshot().currentState
        val (undone, snap) = history.undo()
        if (undone == null) return
        runTurnAnimation(before, undone.inverse(), snap)
    }

    fun redo() {
        stopPlayback()
        val before = history.snapshot().currentState
        val (redone, snap) = history.redo()
        if (redone == null) return
        runTurnAnimation(before, redone, snap)
    }

    fun jumpToHistory(cursor: Int) {
        cancelPlaybackAndAnimation()
        val snap = history.jumpTo(cursor)
        _uiState.update { it.withSnapshot(snap).copy(activeAnimation = null) }
    }

    fun replayHistoryFromStart() {
        val moves = _uiState.value.historyMoves.take(_uiState.value.historyCursor)
        if (moves.isEmpty()) return
        cancelPlaybackAndAnimation()
        val base = history.snapshot().baseState
        val snap = history.loadBaseState(base, resetMoves = true)
        _uiState.update { it.withSnapshot(snap).copy(activeAnimation = null, bannerMessage = "Replaying ${moves.size} moves...") }
        playbackJob = viewModelScope.launch {
            val stepDelay = _uiState.value.playbackSpeedMs.toLong().coerceAtLeast(120L)
            for (move in moves) {
                val before = history.snapshot().currentState
                val nextSnap = history.applyMove(move)
                playAnimatedFrameAwait(before, move, nextSnap, minOf(stepDelay, _uiState.value.appearance.animationSpeedMs.toLong()))
                delay((stepDelay - 60L).coerceAtLeast(40L))
            }
            _uiState.update { it.copy(bannerMessage = "History replay finished.") }
        }
    }

    fun resetCubeToSolved() {
        cancelPlaybackAndAnimation()
        val snap = history.resetToSolved(_uiState.value.cubeSize)
        _uiState.update {
            it.withSnapshot(snap).copy(
                activeAnimation = null,
                scrambleStepIndex = 0,
                algorithmStepIndex = 0,
                bannerMessage = "Cube reset to solved state.",
            )
        }
    }

    fun exportCubeStateJson() {
        val json = history.snapshot().currentState.serialize()
        _uiState.update { it.copy(exportedStateJson = json) }
    }

    fun clearExportedStateJson() {
        _uiState.update { it.copy(exportedStateJson = null) }
    }

    fun restoreCubeStateFromJson(raw: String): Boolean {
        val restored = CubeState.deserialize(raw) ?: run {
            _uiState.update { it.copy(bannerMessage = "Invalid cube state JSON. State unchanged.") }
            return false
        }
        cancelPlaybackAndAnimation()
        val snap = history.loadBaseState(restored, resetMoves = true)
        _uiState.update {
            it.withSnapshot(snap).copy(
                cubeSize = restored.size,
                activeAnimation = null,
                bannerMessage = "Restored ${restored.size}×${restored.size} cube state.",
            )
        }
        viewModelScope.launch { repository.saveSelectedCubeSize(restored.size) }
        return true
    }

    // ---- Scramble Playback (real Phase 2 scrambles) ----

    fun loadTimerScramble(event: CubeEvent, notation: String) {
        cancelPlaybackAndAnimation()
        val size = CubeState.cubeSizeForEvent(event)
        if (size == null) {
            _uiState.update {
                it.copy(
                    scrambleNotice = CubeState.unsupportedReason(event),
                    loadedScrambleText = "",
                    scrambleMoves = emptyList(),
                    scrambleStepIndex = 0,
                    isPlayingScramble = false,
                )
            }
            return
        }
        if (notation.isBlank()) {
            _uiState.update {
                it.copy(
                    scrambleNotice = "No active ${event.shortLabel} scramble available in the Timer yet.",
                    bannerMessage = "Open Timer first to generate a scramble.",
                )
            }
            return
        }
        when (val parsed = CubeState.parseMoveSequence(notation, size)) {
            is MoveParseResult.Valid -> {
                val snap = history.resetToSolved(size)
                _uiState.update {
                    it.withSnapshot(snap).copy(
                        cubeSize = size,
                        loadedScrambleText = notation.trim(),
                        loadedScrambleEventLabel = event.displayName,
                        loadedScrambleCubeSize = size,
                        scrambleMoves = parsed.moves,
                        scrambleStepIndex = 0,
                        isPlayingScramble = false,
                        scrambleNotice = null,
                        activeAnimation = null,
                        selectedTab = PlaygroundTab.SCRAMBLE,
                        bannerMessage = "Loaded ${event.shortLabel} scramble (${parsed.moves.size} moves).",
                    )
                }
                viewModelScope.launch { repository.saveSelectedCubeSize(size) }
            }
            is MoveParseResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        scrambleNotice = "Could not parse scramble: ${parsed.summary}",
                        scrambleMoves = emptyList(),
                        scrambleStepIndex = 0,
                        isPlayingScramble = false,
                    )
                }
            }
        }
    }

    fun applyLoadedScrambleAll() {
        val moves = _uiState.value.scrambleMoves
        if (moves.isEmpty()) return
        cancelPlaybackAndAnimation()
        history.resetToSolved(_uiState.value.loadedScrambleCubeSize)
        val snap = history.applyMoves(moves)
        _uiState.update {
            it.withSnapshot(snap).copy(
                scrambleStepIndex = moves.size,
                isPlayingScramble = false,
                activeAnimation = null,
                bannerMessage = "Applied full scramble (${moves.size} moves).",
            )
        }
    }

    fun restartScramblePlayback() {
        val size = _uiState.value.loadedScrambleCubeSize.takeIf { _uiState.value.scrambleMoves.isNotEmpty() }
            ?: _uiState.value.cubeSize
        cancelPlaybackAndAnimation()
        val snap = history.resetToSolved(size)
        _uiState.update {
            it.withSnapshot(snap).copy(
                scrambleStepIndex = 0,
                isPlayingScramble = false,
                activeAnimation = null,
            )
        }
    }

    fun stepScrambleNext() {
        val state = _uiState.value
        if (state.scrambleStepIndex >= state.scrambleMoves.size) return
        stopPlayback()
        val move = state.scrambleMoves[state.scrambleStepIndex]
        val before = history.snapshot().currentState
        val snap = history.applyMove(move)
        _uiState.update { it.copy(scrambleStepIndex = state.scrambleStepIndex + 1) }
        runTurnAnimation(before, move, snap)
    }

    fun stepScramblePrev() {
        val state = _uiState.value
        if (state.scrambleStepIndex <= 0) return
        stopPlayback()
        val move = state.scrambleMoves[state.scrambleStepIndex - 1]
        val targetIndex = state.scrambleStepIndex - 1
        // Rebuild cleanly from solved + moves.take(targetIndex) to stay exact even after manual edits.
        val before = history.snapshot().currentState
        val snap = history.resetToSolved(state.loadedScrambleCubeSize)
            .let { history.applyMoves(state.scrambleMoves.take(targetIndex)) }
        _uiState.update { it.copy(scrambleStepIndex = targetIndex) }
        runTurnAnimation(before, move.inverse(), snap)
    }

    fun toggleScramblePlayback() {
        val state = _uiState.value
        if (state.isPlayingScramble) {
            stopPlayback()
            return
        }
        if (state.scrambleMoves.isEmpty()) return
        cancelPlaybackAndAnimation()

        // If already at end, restart cleanly from solved first.
        var startIdx = state.scrambleStepIndex
        if (startIdx >= state.scrambleMoves.size) {
            val resetSnap = history.resetToSolved(state.loadedScrambleCubeSize)
            startIdx = 0
            _uiState.update { it.withSnapshot(resetSnap).copy(scrambleStepIndex = 0) }
        } else if (startIdx == 0 && !history.snapshot().isSolved) {
            val resetSnap = history.resetToSolved(state.loadedScrambleCubeSize)
            _uiState.update { it.withSnapshot(resetSnap) }
        } else {
            // Ensure current cube state strictly matches scramble progress before resuming.
            val aligned = history.resetToSolved(state.loadedScrambleCubeSize)
                .let { history.applyMoves(state.scrambleMoves.take(startIdx)) }
            _uiState.update { it.withSnapshot(aligned) }
        }

        _uiState.update { it.copy(isPlayingScramble = true, isPlayingAlgorithm = false) }
        playbackJob = viewModelScope.launch {
            var idx = startIdx
            val moves = _uiState.value.scrambleMoves
            while (idx < moves.size && _uiState.value.isPlayingScramble) {
                val move = moves[idx]
                val before = history.snapshot().currentState
                val snap = history.applyMove(move)
                idx += 1
                val stepMs = _uiState.value.playbackSpeedMs.toLong()
                val animMs = minOf(stepMs - 30L, _uiState.value.appearance.animationSpeedMs.toLong()).coerceAtLeast(80L)
                val anim = if (animateTurns && _uiState.value.appearance.animationSpeedMs > 60) {
                    ActiveTurnAnimation(id = nextAnimId++, baseState = before, move = move, durationMs = animMs)
                } else null
                _uiState.update { it.withSnapshot(snap).copy(scrambleStepIndex = idx, activeAnimation = anim) }
                if (idx < moves.size) {
                    delay(stepMs.coerceAtLeast(90L))
                }
            }
            _uiState.update { it.copy(isPlayingScramble = false) }
        }
    }

    fun setPlaybackSpeedMs(speedMs: Int) {
        val clamped = speedMs.coerceIn(120, 1200)
        _uiState.update { it.copy(playbackSpeedMs = clamped) }
        viewModelScope.launch { repository.savePlaybackSpeedMs(clamped) }
    }

    // ---- Algorithm Workspace ----

    fun updateAlgorithmInput(text: String) {
        val size = _uiState.value.cubeSize
        val parseResult = CubeState.parseMoveSequence(text, size)
        val moves = if (parseResult is MoveParseResult.Valid) parseResult.moves else emptyList()
        _uiState.update {
            it.copy(
                algorithmInput = text,
                algorithmParseResult = parseResult,
                algorithmMoves = moves,
                algorithmStepIndex = 0,
            )
        }
    }

    fun executeAlgorithmAll() {
        val state = _uiState.value
        val parse = CubeState.parseMoveSequence(state.algorithmInput, state.cubeSize)
        if (parse is MoveParseResult.Invalid) {
            _uiState.update { it.copy(algorithmParseResult = parse, bannerMessage = "Fix notation errors before running.") }
            return
        }
        val moves = (parse as MoveParseResult.Valid).moves
        if (moves.isEmpty()) return
        cancelPlaybackAndAnimation()
        val snap = history.applyMoves(moves)
        _uiState.update {
            it.withSnapshot(snap).copy(
                algorithmMoves = moves,
                algorithmStepIndex = moves.size,
                activeAnimation = null,
                bannerMessage = "Executed ${moves.size} algorithm moves.",
            )
        }
    }

    fun reverseAlgorithmInput() {
        val inverted = CubeState.invertNotation(_uiState.value.algorithmInput, _uiState.value.cubeSize)
        if (inverted == null) {
            _uiState.update { it.copy(bannerMessage = "Fix invalid notation before reversing.") }
            return
        }
        updateAlgorithmInput(inverted)
    }

    fun toggleAlgorithmPlayback() {
        val state = _uiState.value
        if (state.isPlayingAlgorithm) {
            stopPlayback()
            return
        }
        val parse = CubeState.parseMoveSequence(state.algorithmInput, state.cubeSize)
        if (parse is MoveParseResult.Invalid) {
            _uiState.update { it.copy(algorithmParseResult = parse) }
            return
        }
        val moves = (parse as MoveParseResult.Valid).moves
        if (moves.isEmpty()) return
        cancelPlaybackAndAnimation()

        val startIdx = if (state.algorithmStepIndex >= moves.size) 0 else state.algorithmStepIndex
        _uiState.update {
            it.copy(
                algorithmMoves = moves,
                algorithmStepIndex = startIdx,
                isPlayingAlgorithm = true,
                isPlayingScramble = false,
            )
        }
        playbackJob = viewModelScope.launch {
            var idx = startIdx
            while (idx < moves.size && _uiState.value.isPlayingAlgorithm) {
                val move = moves[idx]
                val before = history.snapshot().currentState
                val snap = history.applyMove(move)
                idx += 1
                val stepMs = _uiState.value.playbackSpeedMs.toLong()
                val animMs = minOf(stepMs - 30L, _uiState.value.appearance.animationSpeedMs.toLong()).coerceAtLeast(80L)
                val anim = if (animateTurns && _uiState.value.appearance.animationSpeedMs > 60) {
                    ActiveTurnAnimation(id = nextAnimId++, baseState = before, move = move, durationMs = animMs)
                } else null
                _uiState.update { it.withSnapshot(snap).copy(algorithmStepIndex = idx, activeAnimation = anim) }
                if (idx < moves.size) delay(stepMs.coerceAtLeast(90L))
            }
            _uiState.update { it.copy(isPlayingAlgorithm = false) }
        }
    }

    fun stepAlgorithmNext() {
        val state = _uiState.value
        val moves = state.algorithmMoves
        if (state.algorithmStepIndex >= moves.size) return
        stopPlayback()
        val move = moves[state.algorithmStepIndex]
        val before = history.snapshot().currentState
        val snap = history.applyMove(move)
        _uiState.update { it.copy(algorithmStepIndex = state.algorithmStepIndex + 1) }
        runTurnAnimation(before, move, snap)
    }

    fun stepAlgorithmPrev() {
        val state = _uiState.value
        if (state.algorithmStepIndex <= 0) return
        stopPlayback()
        val move = state.algorithmMoves[state.algorithmStepIndex - 1]
        val (_, snap) = history.undo()
        _uiState.update { it.copy(algorithmStepIndex = state.algorithmStepIndex - 1) }
        runTurnAnimation(state.cubeState, move.inverse(), snap)
    }

    fun saveAlgorithm(name: String, notes: String = "") {
        val state = _uiState.value
        val trimmedName = name.trim()
        val trimmedNotation = state.algorithmInput.trim()
        if (trimmedName.isBlank() || trimmedNotation.isBlank()) {
            _uiState.update { it.copy(bannerMessage = "Enter a name and valid notation to save.") }
            return
        }
        val parse = CubeState.parseMoveSequence(trimmedNotation, state.cubeSize)
        if (parse is MoveParseResult.Invalid) {
            _uiState.update { it.copy(algorithmParseResult = parse, bannerMessage = "Cannot save invalid notation.") }
            return
        }
        val now = System.currentTimeMillis()
        val newAlgo = SavedAlgorithm(
            id = "algo_${UUID.randomUUID().toString().take(8)}",
            name = trimmedName.take(40),
            notation = trimmedNotation,
            cubeSize = state.cubeSize,
            isFavorite = false,
            notes = notes.trim().take(200),
            createdAtMs = now,
            updatedAtMs = now,
        )
        val updated = listOf(newAlgo) + state.savedAlgorithms
        _uiState.update {
            it.copy(
                savedAlgorithms = updated,
                selectedAlgorithmId = newAlgo.id,
                bannerMessage = "Saved '${newAlgo.name}'.",
            )
        }
        viewModelScope.launch { repository.saveAlgorithms(updated) }
    }

    fun renameAlgorithm(id: String, newName: String) {
        val trimmed = newName.trim().take(40)
        if (trimmed.isBlank()) return
        val updated = _uiState.value.savedAlgorithms.map {
            if (it.id == id) it.copy(name = trimmed, updatedAtMs = System.currentTimeMillis()) else it
        }
        _uiState.update { it.copy(savedAlgorithms = updated, bannerMessage = "Renamed algorithm.") }
        viewModelScope.launch { repository.saveAlgorithms(updated) }
    }

    fun toggleFavoriteAlgorithm(id: String) {
        val updated = _uiState.value.savedAlgorithms.map {
            if (it.id == id) it.copy(isFavorite = !it.isFavorite, updatedAtMs = System.currentTimeMillis()) else it
        }
        _uiState.update { it.copy(savedAlgorithms = updated) }
        viewModelScope.launch { repository.saveAlgorithms(updated) }
    }

    fun deleteAlgorithm(id: String) {
        val updated = _uiState.value.savedAlgorithms.filterNot { it.id == id }
        _uiState.update {
            it.copy(
                savedAlgorithms = updated,
                selectedAlgorithmId = if (it.selectedAlgorithmId == id) null else it.selectedAlgorithmId,
                bannerMessage = "Deleted saved algorithm.",
            )
        }
        viewModelScope.launch { repository.saveAlgorithms(updated) }
    }

    fun loadSavedAlgorithm(algo: SavedAlgorithm, resetToSolved: Boolean = false) {
        cancelPlaybackAndAnimation()
        if (algo.cubeSize != _uiState.value.cubeSize) {
            val snap = history.resetToSolved(algo.cubeSize)
            _uiState.update { it.withSnapshot(snap).copy(cubeSize = algo.cubeSize) }
            viewModelScope.launch { repository.saveSelectedCubeSize(algo.cubeSize) }
        } else if (resetToSolved) {
            val snap = history.resetToSolved(algo.cubeSize)
            _uiState.update { it.withSnapshot(snap) }
        }
        val parse = CubeState.parseMoveSequence(algo.notation, algo.cubeSize)
        val moves = if (parse is MoveParseResult.Valid) parse.moves else emptyList()
        _uiState.update {
            it.copy(
                algorithmInput = algo.notation,
                algorithmParseResult = parse,
                algorithmMoves = moves,
                algorithmStepIndex = 0,
                selectedAlgorithmId = algo.id,
                selectedTab = PlaygroundTab.ALGORITHMS,
                bannerMessage = "Loaded '${algo.name}'.",
            )
        }
    }

    fun replaySavedAlgorithm(algo: SavedAlgorithm) {
        loadSavedAlgorithm(algo, resetToSolved = true)
        toggleAlgorithmPlayback()
    }

    // ---- Cube Appearance Personalization & Presets ----

    fun updateAppearance(transform: (CubeAppearanceConfig) -> CubeAppearanceConfig) {
        val next = transform(_uiState.value.appearance)
        _uiState.update { it.copy(appearance = next) }
        viewModelScope.launch {
            repository.saveActiveAppearance(next, _uiState.value.activePresetId)
        }
    }

    fun captureCurrentCameraAsDefault() {
        val cam = _uiState.value.cameraState
        updateAppearance {
            it.copy(
                defaultYawDeg = cam.yawDeg,
                defaultPitchDeg = cam.pitchDeg,
                defaultZoom = cam.zoom,
            )
        }
        _uiState.update { it.copy(bannerMessage = "Saved current camera angle as default.") }
    }

    fun applyAppearancePreset(preset: CubeAppearancePreset) {
        _uiState.update {
            it.copy(
                appearance = preset.config,
                activePresetId = preset.id,
                cameraState = CameraState(
                    yawDeg = preset.config.defaultYawDeg,
                    pitchDeg = preset.config.defaultPitchDeg,
                    zoom = preset.config.defaultZoom,
                ),
                bannerMessage = "Applied '${preset.name}'.",
            )
        }
        viewModelScope.launch {
            repository.saveActiveAppearance(preset.config, preset.id)
        }
    }

    fun resetAppearanceToDefault() {
        applyAppearancePreset(BuiltInCubePresets.swiftStandard)
    }

    fun saveCustomAppearancePreset(name: String) {
        val trimmed = name.trim().take(40)
        if (trimmed.isBlank()) return
        val preset = CubeAppearancePreset(
            id = "cube_custom_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            isBuiltIn = false,
            config = _uiState.value.appearance,
        )
        val updated = _uiState.value.customPresets + preset
        _uiState.update {
            it.copy(
                customPresets = updated,
                activePresetId = preset.id,
                bannerMessage = "Saved cube preset '$trimmed'.",
            )
        }
        viewModelScope.launch {
            repository.saveCustomPresets(updated)
            repository.saveActiveAppearance(preset.config, preset.id)
        }
    }

    fun renameCustomPreset(id: String, newName: String) {
        val trimmed = newName.trim().take(40)
        if (trimmed.isBlank()) return
        val updated = _uiState.value.customPresets.map {
            if (it.id == id) it.copy(name = trimmed) else it
        }
        _uiState.update { it.copy(customPresets = updated, bannerMessage = "Renamed preset.") }
        viewModelScope.launch { repository.saveCustomPresets(updated) }
    }

    fun duplicatePreset(preset: CubeAppearancePreset) {
        val copy = preset.copy(
            id = "cube_custom_${UUID.randomUUID().toString().take(8)}",
            name = "${preset.name} Copy".take(40),
            isBuiltIn = false,
        )
        val updated = _uiState.value.customPresets + copy
        _uiState.update { it.copy(customPresets = updated, bannerMessage = "Duplicated '${preset.name}'.") }
        viewModelScope.launch { repository.saveCustomPresets(updated) }
    }

    fun deleteCustomPreset(id: String) {
        val updated = _uiState.value.customPresets.filterNot { it.id == id }
        val resetActive = _uiState.value.activePresetId == id
        _uiState.update {
            it.copy(
                customPresets = updated,
                activePresetId = if (resetActive) BuiltInCubePresets.swiftStandard.id else it.activePresetId,
                bannerMessage = "Deleted cube preset.",
            )
        }
        viewModelScope.launch {
            repository.saveCustomPresets(updated)
            if (resetActive) {
                repository.saveActiveAppearance(_uiState.value.appearance, BuiltInCubePresets.swiftStandard.id)
            }
        }
    }

    fun exportPresetJson(preset: CubeAppearancePreset) {
        _uiState.update { it.copy(exportedPresetJson = preset.toJson().toString(2)) }
    }

    fun exportCurrentAppearanceJson() {
        val active = CubeAppearancePreset(
            id = _uiState.value.activePresetId,
            name = _uiState.value.allPresets.firstOrNull { it.id == _uiState.value.activePresetId }?.name ?: "My Cube",
            isBuiltIn = false,
            config = _uiState.value.appearance,
        )
        exportPresetJson(active)
    }

    fun clearExportedPresetJson() {
        _uiState.update { it.copy(exportedPresetJson = null) }
    }

    fun importPresetJson(raw: String): Boolean {
        val imported = CubeAppearancePreset.importFromJson(
            raw = raw,
            newId = "cube_custom_${UUID.randomUUID().toString().take(8)}",
        ) ?: run {
            _uiState.update { it.copy(bannerMessage = "Invalid cube preset JSON format.") }
            return false
        }
        val updated = _uiState.value.customPresets + imported
        _uiState.update {
            it.copy(
                customPresets = updated,
                appearance = imported.config,
                activePresetId = imported.id,
                bannerMessage = "Imported '${imported.name}'.",
            )
        }
        viewModelScope.launch {
            repository.saveCustomPresets(updated)
            repository.saveActiveAppearance(imported.config, imported.id)
        }
        return true
    }

    fun setBackgroundImageFromUri(uri: Uri) {
        val previous = _uiState.value.appearance.backgroundImagePath
        viewModelScope.launch {
            val savedPath = repository.copyBackgroundImage(uri)
            if (savedPath != null) {
                if (previous != savedPath) repository.deleteBackgroundImage(previous)
                updateAppearance {
                    it.copy(
                        backgroundMode = CubeBackgroundMode.IMAGE,
                        backgroundImagePath = savedPath,
                    )
                }
                _uiState.update { it.copy(bannerMessage = "Cube background image updated.") }
            } else {
                _uiState.update { it.copy(bannerMessage = "Could not load selected image.") }
            }
        }
    }

    fun clearBackgroundImage() {
        val previous = _uiState.value.appearance.backgroundImagePath
        viewModelScope.launch {
            repository.deleteBackgroundImage(previous)
            updateAppearance {
                it.copy(
                    backgroundMode = CubeBackgroundMode.THEME,
                    backgroundImagePath = null,
                )
            }
        }
    }

    // ---- Internal animation helpers ----

    private fun runTurnAnimation(before: CubeState, move: ParsedCubeMove, targetSnap: MoveHistorySnapshot) {
        animationJob?.cancel()
        val durationMs = _uiState.value.appearance.animationSpeedMs.toLong()
        val anim = if (animateTurns && durationMs > 60L) {
            ActiveTurnAnimation(
                id = nextAnimId++,
                baseState = before,
                move = move,
                progress = 0f,
                durationMs = durationMs,
            )
        } else {
            null
        }
        _uiState.update { it.withSnapshot(targetSnap).copy(activeAnimation = anim) }
    }

    private suspend fun playAnimatedFrameAwait(
        before: CubeState,
        move: ParsedCubeMove,
        targetSnap: MoveHistorySnapshot,
        durationMs: Long,
        animId: Long = nextAnimId++,
    ) {
        val anim = if (animateTurns && durationMs > 40L) {
            ActiveTurnAnimation(
                id = animId,
                baseState = before,
                move = move,
                progress = 0f,
                durationMs = durationMs,
            )
        } else {
            null
        }
        _uiState.update { it.withSnapshot(targetSnap).copy(activeAnimation = anim) }
        if (anim != null) delay(durationMs)
    }

    private fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlayingScramble = false, isPlayingAlgorithm = false) }
    }

    private fun cancelPlaybackAndAnimation() {
        stopPlayback()
        animationJob?.cancel()
        animationJob = null
    }

    override fun onCleared() {
        cancelPlaybackAndAnimation()
        super.onCleared()
    }

    private fun PlaygroundUiState.withSnapshot(snap: MoveHistorySnapshot): PlaygroundUiState {
        val validation = snap.currentState.validate()
        return copy(
            cubeSize = snap.cubeSize,
            cubeState = snap.currentState,
            baseState = snap.baseState,
            historyMoves = snap.moves,
            historyCursor = snap.cursor,
            isSolved = snap.isSolved,
            isStateValid = validation.isValid,
            validationIssue = validation.issues.firstOrNull(),
        )
    }

    class Factory(
        private val repository: PlaygroundPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlaygroundViewModel(repository = repository) as T
        }
    }
}
