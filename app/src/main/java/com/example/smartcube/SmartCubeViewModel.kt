package com.example.smartcube

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SmartCubeUiState(
    val connectionState: SmartCubeConnectionState = SmartCubeConnectionState.Disconnected,
    val discoveredCubes: List<DiscoveredSmartCube> = emptyList(),
    val cubeState: CubeState = CubeState.solved(3),
    val cameraState: CameraState = CameraState(),
    val activeTurnAnimation: ActiveTurnAnimation? = null,
    val scrambleText: String = "",
    val scrambleLoading: Boolean = false,
    val scrambleMatched: Boolean = false,
    val moveHistory: List<String> = emptyList(),
    val lastMove: String? = null,
    val solvePhase: SmartCubeSolvePhase = SmartCubeSolvePhase.READY,
    val elapsedMs: Long = 0L,
    val savedLastSolve: Boolean = false,
    val statusNote: String? = null,
    val hasBlePermissions: Boolean = false,
    val bleSupported: Boolean = true,
    val bluetoothEnabled: Boolean = true,
    val continueWithoutCube: Boolean = false,
    val noCubeTimerRunning: Boolean = false,
    val noCubeElapsedMs: Long = 0L,
) {
    /**
     * Strict CubePulse rule: NEVER reveal the virtual 3D AR cube unless a real BLE
     * smart cube GATT connection is active.
     */
    val isVirtualCubeVisible: Boolean get() = connectionState.isConnected

    val tps: Float
        get() = if (elapsedMs <= 0L || moveHistory.isEmpty()) {
            0f
        } else {
            moveHistory.size / (elapsedMs / 1000f)
        }
}

class SmartCubeViewModel(
    private val bleManager: SmartCubeBleManager,
    private val solveRepository: SolveRepository,
    private val scrambleService: ScrambleService,
    private val monotonicClockMs: () -> Long = { android.os.SystemClock.elapsedRealtime() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(SmartCubeUiState())
    val uiState: StateFlow<SmartCubeUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var solveStartMs: Long = 0L
    private var animCounter: Long = 0L
    private var targetScrambledState: CubeState? = null

    init {
        refreshDeviceStatus()
        viewModelScope.launch {
            bleManager.connectionState.collect { conn ->
                _uiState.update { state ->
                    if (!conn.isConnected && state.connectionState.isConnected) {
                        stopTimerLoop()
                        state.copy(
                            connectionState = conn,
                            solvePhase = SmartCubeSolvePhase.READY,
                            elapsedMs = 0L,
                            moveHistory = emptyList(),
                            lastMove = null,
                            activeTurnAnimation = null,
                        )
                    } else {
                        state.copy(connectionState = conn)
                    }
                }
            }
        }
        viewModelScope.launch {
            bleManager.discoveredCubes.collect { devices ->
                _uiState.update { it.copy(discoveredCubes = devices) }
            }
        }
        viewModelScope.launch {
            bleManager.orientation.collect { q ->
                if (q != null) {
                    val (yaw, pitch) = SmartCubeProtocolParsers.quaternionToYawPitch(q)
                    _uiState.update { state ->
                        if (state.isVirtualCubeVisible) {
                            state.copy(cameraState = state.cameraState.copy(yawDeg = yaw, pitchDeg = pitch))
                        } else {
                            state
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            bleManager.moves.collect { moveEvent ->
                handleIncomingBleMove(moveEvent)
            }
        }
    }

    fun refreshDeviceStatus() {
        _uiState.update {
            it.copy(
                bleSupported = bleManager.isBleSupported(),
                bluetoothEnabled = bleManager.isBluetoothEnabled(),
                hasBlePermissions = bleManager.hasBlePermissions(),
            )
        }
    }

    fun requiredPermissions(): Array<String> = bleManager.requiredPermissions()

    fun startScan() {
        refreshDeviceStatus()
        _uiState.update { it.copy(statusNote = null) }
        bleManager.startScan()
    }

    fun stopScan() {
        bleManager.stopScan()
    }

    fun connect(device: DiscoveredSmartCube) {
        _uiState.update {
            it.copy(
                statusNote = "Connecting to ${device.name}...",
                savedLastSolve = false,
            )
        }
        bleManager.connect(device)
    }

    fun enterNoCubeMode() {
        bleManager.stopScan()
        _uiState.update {
            it.copy(
                continueWithoutCube = true,
                statusNote = null,
            )
        }
        if (_uiState.value.scrambleText.isBlank()) {
            generateNewScramble()
        }
    }

    fun exitNoCubeMode() {
        stopNoCubeTimerLoop()
        _uiState.update {
            it.copy(
                continueWithoutCube = false,
                noCubeTimerRunning = false,
            )
        }
    }

    fun toggleNoCubeTimer() {
        val current = _uiState.value
        if (current.noCubeTimerRunning) {
            stopNoCubeTimerLoop()
            val finalMs = (monotonicClockMs() - noCubeStartMs).coerceAtLeast(1L)
            _uiState.update {
                it.copy(
                    noCubeTimerRunning = false,
                    noCubeElapsedMs = finalMs,
                )
            }
        } else {
            noCubeStartMs = monotonicClockMs()
            _uiState.update {
                it.copy(
                    noCubeTimerRunning = true,
                    noCubeElapsedMs = 0L,
                )
            }
            startNoCubeTimerLoop()
        }
    }

    fun resetNoCubeTimer() {
        stopNoCubeTimerLoop()
        _uiState.update {
            it.copy(
                noCubeTimerRunning = false,
                noCubeElapsedMs = 0L,
            )
        }
    }

    private var noCubeTimerJob: Job? = null
    private var noCubeStartMs: Long = 0L

    private fun startNoCubeTimerLoop() {
        noCubeTimerJob?.cancel()
        noCubeTimerJob = viewModelScope.launch {
            while (true) {
                delay(33L)
                val now = monotonicClockMs()
                _uiState.update { st ->
                    if (st.noCubeTimerRunning) {
                        st.copy(noCubeElapsedMs = (now - noCubeStartMs).coerceAtLeast(0L))
                    } else {
                        st
                    }
                }
            }
        }
    }

    private fun stopNoCubeTimerLoop() {
        noCubeTimerJob?.cancel()
        noCubeTimerJob = null
    }

    fun disconnect() {
        stopTimerLoop()
        bleManager.disconnect()
        _uiState.update {
            it.copy(
                statusNote = "Disconnected from smart cube.",
                solvePhase = SmartCubeSolvePhase.READY,
                elapsedMs = 0L,
                moveHistory = emptyList(),
                lastMove = null,
                activeTurnAnimation = null,
            )
        }
    }

    fun onCameraChanged(cameraState: CameraState) {
        _uiState.update { it.copy(cameraState = cameraState) }
    }

    fun resetToSolved() {
        stopTimerLoop()
        _uiState.update {
            it.copy(
                cubeState = CubeState.solved(3),
                activeTurnAnimation = null,
                moveHistory = emptyList(),
                lastMove = null,
                solvePhase = SmartCubeSolvePhase.READY,
                elapsedMs = 0L,
                scrambleMatched = false,
                savedLastSolve = false,
                statusNote = "Synced virtual cube to solved state.",
            )
        }
    }

    fun generateNewScramble() {
        viewModelScope.launch {
            _uiState.update { it.copy(scrambleLoading = true, statusNote = null) }
            when (val res = scrambleService.generate(CubeEvent.THREE)) {
                is ScrambleResult.Success -> {
                    targetScrambledState = CubeState.solved(3).applyScramble(res.notation)
                    stopTimerLoop()
                    _uiState.update {
                        it.copy(
                            scrambleText = res.notation,
                            scrambleLoading = false,
                            scrambleMatched = false,
                            solvePhase = SmartCubeSolvePhase.READY,
                            elapsedMs = 0L,
                            moveHistory = emptyList(),
                            savedLastSolve = false,
                        )
                    }
                }
                is ScrambleResult.Unavailable -> {
                    _uiState.update {
                        it.copy(
                            scrambleLoading = false,
                            statusNote = res.reason,
                        )
                    }
                }
            }
        }
    }

    fun seedScrambleIfBlank(scramble: String) {
        if (scramble.isNotBlank() && _uiState.value.scrambleText.isBlank()) {
            targetScrambledState = CubeState.solved(3).applyScramble(scramble)
            _uiState.update { it.copy(scrambleText = scramble) }
        } else if (_uiState.value.scrambleText.isBlank()) {
            generateNewScramble()
        }
    }

    fun saveLastSolve() {
        val current = _uiState.value
        if (current.solvePhase != SmartCubeSolvePhase.SOLVED || current.elapsedMs <= 0L || current.savedLastSolve) {
            return
        }
        viewModelScope.launch {
            runCatching {
                val session = solveRepository.ensureDefaultSessionForEvent(CubeEvent.THREE.id)
                val deviceName = (current.connectionState as? SmartCubeConnectionState.Connected)?.device?.name
                    ?: "Smart Cube"
                solveRepository.saveSolve(
                    eventId = CubeEvent.THREE.id,
                    sessionId = session.id,
                    rawTimeMs = current.elapsedMs,
                    penalty = SolvePenalty.NONE,
                    scramble = current.scrambleText,
                    note = "Smart Cube AR · $deviceName (${current.moveHistory.size} moves)",
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        savedLastSolve = true,
                        statusNote = "Saved smart cube solve to ${CubeEvent.THREE.shortLabel} history.",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusNote = err.message ?: "Unable to save solve.")
                }
            }
        }
    }

    fun clearStatusNote() {
        _uiState.update { it.copy(statusNote = null) }
    }

    internal fun handleIncomingBleMove(event: SmartCubeMoveEvent) {
        val state = _uiState.value
        if (!state.connectionState.isConnected) return
        val parsed = CubeState.parseSingleMove(event.moveNotation, 3) ?: return

        val beforeState = state.cubeState
        val afterState = beforeState.copy().apply { applyMove(event.moveNotation) }
        val now = monotonicClockMs()

        var nextPhase = state.solvePhase
        var nextElapsed = state.elapsedMs
        var nextHistory = state.moveHistory + event.moveNotation
        var nextMatched = state.scrambleMatched
        var nextSaved = state.savedLastSolve
        var nextNote = state.statusNote

        if (state.solvePhase == SmartCubeSolvePhase.READY) {
            val target = targetScrambledState
            if (!nextMatched && target != null && afterState == target) {
                nextMatched = true
                nextHistory = emptyList()
                nextNote = "Scramble matched — turn any face to start."
            } else {
                solveStartMs = now
                nextPhase = SmartCubeSolvePhase.RUNNING
                nextElapsed = 0L
                nextSaved = false
                startTimerLoop()
            }
        } else if (state.solvePhase == SmartCubeSolvePhase.SOLVED) {
            // New turn after solved starts a fresh attempt automatically.
            solveStartMs = now
            nextPhase = SmartCubeSolvePhase.RUNNING
            nextElapsed = 0L
            nextHistory = listOf(event.moveNotation)
            nextSaved = false
            nextMatched = false
            startTimerLoop()
        } else if (state.solvePhase == SmartCubeSolvePhase.RUNNING) {
            nextElapsed = (now - solveStartMs).coerceAtLeast(1L)
            if (afterState.isSolved()) {
                stopTimerLoop()
                nextPhase = SmartCubeSolvePhase.SOLVED
                nextNote = "Solved in ${nextHistory.size} moves!"
            }
        }

        val anim = ActiveTurnAnimation(
            id = ++animCounter,
            baseState = beforeState,
            move = parsed,
            progress = 0f,
            durationMs = 110L,
        )

        _uiState.update {
            it.copy(
                cubeState = afterState,
                activeTurnAnimation = anim,
                moveHistory = nextHistory,
                lastMove = event.moveNotation,
                solvePhase = nextPhase,
                elapsedMs = nextElapsed,
                scrambleMatched = nextMatched,
                savedLastSolve = nextSaved,
                statusNote = nextNote,
            )
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(33L)
                val now = monotonicClockMs()
                _uiState.update { st ->
                    if (st.solvePhase == SmartCubeSolvePhase.RUNNING) {
                        st.copy(elapsedMs = (now - solveStartMs).coerceAtLeast(0L))
                    } else {
                        st
                    }
                }
            }
        }
    }

    private fun stopTimerLoop() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        stopTimerLoop()
        stopNoCubeTimerLoop()
        bleManager.stopScan()
        super.onCleared()
    }

    class Factory(
        private val bleManager: SmartCubeBleManager,
        private val solveRepository: SolveRepository,
        private val scrambleService: ScrambleService,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SmartCubeViewModel(
                bleManager = bleManager,
                solveRepository = solveRepository,
                scrambleService = scrambleService,
            ) as T
        }
    }
}
