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
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
import com.example.timer.model.TimerStats
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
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
    val inspectionEnabled: Boolean = true,
    val inspectionDurationSec: Int = 15,
    val noCubeInspectionActive: Boolean = false,
    val noCubeInspectionRemainingSec: Int = 15,
    val noCubeInspectionPenalty: SolvePenalty = SolvePenalty.NONE,
    val noCubeInspectionWarningLevel: Int = 0,
    val noCubeLastPenalty: SolvePenalty = SolvePenalty.NONE,
    val connectedInspectionRemainingSec: Int = 15,
    val connectedInspectionPenalty: SolvePenalty = SolvePenalty.NONE,
    val connectedInspectionWarningLevel: Int = 0,
    val lastSolvePenalty: SolvePenalty = SolvePenalty.NONE,
    val solves: List<SolveRecord> = emptyList(),
    val stats: TimerStats = TimerStats(),
    val lastSavedSolveId: Long? = null,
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
    private var solveObserverJob: Job? = null
    private var activeSessionId: Long? = null
    private var solveStartMs: Long = 0L
    private var animCounter: Long = 0L
    private var targetScrambledState: CubeState? = null

    init {
        refreshDeviceStatus()
        observeThreeByThreeSolves()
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

    private fun observeThreeByThreeSolves() {
        viewModelScope.launch {
            solveRepository.sessionsForEvent(CubeEvent.THREE.id).collectLatest { sessions ->
                val session = sessions.firstOrNull { it.isDefault }
                    ?: sessions.firstOrNull()
                    ?: solveRepository.ensureDefaultSessionForEvent(CubeEvent.THREE.id)
                if (session.id != activeSessionId || solveObserverJob?.isActive != true) {
                    activeSessionId = session.id
                    solveObserverJob?.cancel()
                    solveObserverJob = viewModelScope.launch {
                        solveRepository.solvesForSession(session.id).collectLatest { list ->
                            val stats = StatisticsCalculator.calculate(list)
                            _uiState.update { it.copy(solves = list, stats = stats) }
                        }
                    }
                }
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
        stopConnectedInspectionLoop()
        _uiState.update {
            it.copy(
                continueWithoutCube = true,
                lastSavedSolveId = null,
                statusNote = null,
            )
        }
        if (_uiState.value.scrambleText.isBlank()) {
            generateNewScramble()
        }
    }

    fun exitNoCubeMode() {
        stopNoCubeTimerLoop()
        stopNoCubeInspectionLoop()
        _uiState.update {
            it.copy(
                continueWithoutCube = false,
                noCubeTimerRunning = false,
                noCubeInspectionActive = false,
                lastSavedSolveId = null,
            )
        }
    }

    fun syncInspectionConfig(enabled: Boolean, durationSec: Int) {
        val safeSec = durationSec.coerceIn(5, 60)
        _uiState.update { state ->
            val cancelNoCubeInsp = !enabled && state.noCubeInspectionActive
            val cancelConnInsp = !enabled && state.solvePhase == SmartCubeSolvePhase.INSPECTION
            if (cancelNoCubeInsp) stopNoCubeInspectionLoop()
            if (cancelConnInsp) stopConnectedInspectionLoop()
            state.copy(
                inspectionEnabled = enabled,
                inspectionDurationSec = safeSec,
                noCubeInspectionActive = if (cancelNoCubeInsp) false else state.noCubeInspectionActive,
                noCubeInspectionRemainingSec = if (!state.noCubeInspectionActive) safeSec else state.noCubeInspectionRemainingSec,
                solvePhase = if (cancelConnInsp) SmartCubeSolvePhase.READY else state.solvePhase,
                connectedInspectionRemainingSec = if (state.solvePhase != SmartCubeSolvePhase.INSPECTION) safeSec else state.connectedInspectionRemainingSec,
            )
        }
    }

    fun setInspectionEnabled(enabled: Boolean) {
        syncInspectionConfig(enabled, _uiState.value.inspectionDurationSec)
    }

    fun toggleNoCubeTimer() {
        onNoCubeTimerTap()
    }

    fun onNoCubeTimerTap() {
        val current = _uiState.value
        val now = monotonicClockMs()
        when {
            current.noCubeTimerRunning -> {
                stopNoCubeTimerLoop()
                val finalMs = (now - noCubeStartMs).coerceAtLeast(1L)
                val accruedPenalty = current.noCubeLastPenalty
                val usedScramble = current.scrambleText
                _uiState.update {
                    it.copy(
                        noCubeTimerRunning = false,
                        noCubeElapsedMs = finalMs,
                    )
                }
                saveNoCubeSolveAndAdvance(
                    rawTimeMs = finalMs,
                    penalty = accruedPenalty,
                    scramble = usedScramble,
                )
            }
            current.noCubeInspectionActive -> {
                stopNoCubeInspectionLoop()
                val (_, _, accruedPenalty) = computeInspectionState(
                    elapsedMs = (now - noCubeInspectionStartMs).coerceAtLeast(0L),
                    durationSec = current.inspectionDurationSec,
                )
                noCubeStartMs = now
                _uiState.update {
                    it.copy(
                        noCubeInspectionActive = false,
                        noCubeTimerRunning = true,
                        noCubeElapsedMs = 0L,
                        noCubeLastPenalty = accruedPenalty,
                        lastSavedSolveId = null,
                    )
                }
                startNoCubeTimerLoop()
            }
            current.inspectionEnabled -> {
                noCubeInspectionStartMs = now
                _uiState.update {
                    it.copy(
                        noCubeInspectionActive = true,
                        noCubeInspectionRemainingSec = current.inspectionDurationSec,
                        noCubeInspectionPenalty = SolvePenalty.NONE,
                        noCubeInspectionWarningLevel = 0,
                        noCubeLastPenalty = SolvePenalty.NONE,
                        noCubeElapsedMs = 0L,
                        lastSavedSolveId = null,
                    )
                }
                startNoCubeInspectionLoop()
            }
            else -> {
                noCubeStartMs = now
                _uiState.update {
                    it.copy(
                        noCubeTimerRunning = true,
                        noCubeElapsedMs = 0L,
                        noCubeLastPenalty = SolvePenalty.NONE,
                        lastSavedSolveId = null,
                    )
                }
                startNoCubeTimerLoop()
            }
        }
    }

    fun cancelNoCubeInspection() {
        stopNoCubeInspectionLoop()
        _uiState.update {
            it.copy(
                noCubeInspectionActive = false,
                noCubeInspectionRemainingSec = it.inspectionDurationSec,
                noCubeInspectionPenalty = SolvePenalty.NONE,
                noCubeInspectionWarningLevel = 0,
                noCubeLastPenalty = SolvePenalty.NONE,
            )
        }
    }

    fun resetNoCubeTimer() {
        stopNoCubeTimerLoop()
        stopNoCubeInspectionLoop()
        _uiState.update {
            it.copy(
                noCubeTimerRunning = false,
                noCubeElapsedMs = 0L,
                noCubeInspectionActive = false,
                noCubeInspectionRemainingSec = it.inspectionDurationSec,
                noCubeInspectionPenalty = SolvePenalty.NONE,
                noCubeInspectionWarningLevel = 0,
                noCubeLastPenalty = SolvePenalty.NONE,
                lastSavedSolveId = null,
            )
        }
    }

    private fun saveNoCubeSolveAndAdvance(
        rawTimeMs: Long,
        penalty: SolvePenalty,
        scramble: String,
    ) {
        viewModelScope.launch {
            runCatching {
                val sessionId = activeSessionId
                    ?: solveRepository.ensureDefaultSessionForEvent(CubeEvent.THREE.id).id.also { activeSessionId = it }
                solveRepository.saveSolve(
                    eventId = CubeEvent.THREE.id,
                    sessionId = sessionId,
                    rawTimeMs = rawTimeMs,
                    penalty = penalty,
                    scramble = scramble,
                    note = "Smart Cube AR (No Cube)",
                )
            }.onSuccess { savedId ->
                _uiState.update { it.copy(lastSavedSolveId = savedId) }
                generateNewScramble()
            }
        }
    }

    fun toggleLastSolvePenalty(penalty: SolvePenalty) {
        val current = _uiState.value
        val target = current.lastSavedSolveId?.let { id ->
            current.solves.firstOrNull { it.id == id }
        }
        if (target == null) {
            if (current.noCubeElapsedMs > 0L) {
                val next = if (current.noCubeLastPenalty == penalty) SolvePenalty.NONE else penalty
                _uiState.update { it.copy(noCubeLastPenalty = next) }
            }
            return
        }
        val next = if (target.penalty == penalty) SolvePenalty.NONE else penalty
        viewModelScope.launch {
            solveRepository.updateSolvePenalty(target.id, next)
            _uiState.update {
                it.copy(
                    noCubeLastPenalty = if (it.continueWithoutCube) next else it.noCubeLastPenalty,
                    lastSolvePenalty = if (!it.continueWithoutCube) next else it.lastSolvePenalty,
                )
            }
        }
    }

    fun deleteLastSolve() {
        val current = _uiState.value
        val target = current.lastSavedSolveId?.let { id ->
            current.solves.firstOrNull { it.id == id }
        }
        if (target == null) {
            resetNoCubeTimer()
            return
        }
        if (target.isLocked) {
            _uiState.update { it.copy(statusNote = "Solve is locked. Unlock it first before deleting.") }
            return
        }
        viewModelScope.launch {
            val deleted = solveRepository.deleteSolve(target.id)
            if (deleted) {
                statusNoteDismissJob?.cancel()
                _uiState.update {
                    it.copy(
                        lastSavedSolveId = null,
                        noCubeElapsedMs = 0L,
                        noCubeLastPenalty = SolvePenalty.NONE,
                        elapsedMs = if (it.solvePhase == SmartCubeSolvePhase.SOLVED) 0L else it.elapsedMs,
                        lastSolvePenalty = SolvePenalty.NONE,
                        statusNote = "Solve deleted.",
                    )
                }
                statusNoteDismissJob = viewModelScope.launch {
                    delay(500L)
                    _uiState.update { st ->
                        if (st.statusNote == "Solve deleted.") st.copy(statusNote = null) else st
                    }
                }
            } else {
                _uiState.update { it.copy(statusNote = "Solve is locked. Unlock it first before deleting.") }
            }
        }
    }

    fun toggleSolveLock(solveId: Long) {
        val target = _uiState.value.solves.firstOrNull { it.id == solveId } ?: return
        val nextLocked = !target.isLocked
        viewModelScope.launch {
            solveRepository.updateSolveLocked(solveId, nextLocked)
            _uiState.update {
                it.copy(
                    statusNote = if (nextLocked) {
                        "Best solve locked against accidental delete."
                    } else {
                        "Solve unlocked."
                    },
                )
            }
        }
    }

    fun startConnectedInspection() {
        val current = _uiState.value
        if (!current.connectionState.isConnected || current.solvePhase == SmartCubeSolvePhase.RUNNING) return
        val now = monotonicClockMs()
        connectedInspectionStartMs = now
        _uiState.update {
            it.copy(
                solvePhase = SmartCubeSolvePhase.INSPECTION,
                elapsedMs = 0L,
                moveHistory = emptyList(),
                lastMove = null,
                savedLastSolve = false,
                lastSavedSolveId = null,
                lastSolvePenalty = SolvePenalty.NONE,
                connectedInspectionRemainingSec = current.inspectionDurationSec,
                connectedInspectionPenalty = SolvePenalty.NONE,
                connectedInspectionWarningLevel = 0,
                statusNote = "Inspecting (${current.inspectionDurationSec}s) — turn any face to start.",
            )
        }
        startConnectedInspectionLoop()
    }

    fun cancelConnectedInspection() {
        stopConnectedInspectionLoop()
        _uiState.update {
            it.copy(
                solvePhase = SmartCubeSolvePhase.READY,
                connectedInspectionRemainingSec = it.inspectionDurationSec,
                connectedInspectionPenalty = SolvePenalty.NONE,
                connectedInspectionWarningLevel = 0,
                lastSolvePenalty = SolvePenalty.NONE,
                statusNote = null,
            )
        }
    }

    private var noCubeTimerJob: Job? = null
    private var noCubeStartMs: Long = 0L
    private var noCubeInspectionJob: Job? = null
    private var noCubeInspectionStartMs: Long = 0L
    private var connectedInspectionJob: Job? = null
    private var connectedInspectionStartMs: Long = 0L
    private var statusNoteDismissJob: Job? = null

    private fun computeInspectionState(elapsedMs: Long, durationSec: Int): Triple<Int, Int, SolvePenalty> {
        val durationMs = durationSec.coerceIn(5, 60) * 1_000L
        val remainingSec = kotlin.math.ceil((durationMs - elapsedMs) / 1_000.0).toInt()
        val penalty = when {
            elapsedMs >= durationMs + 2_000L -> SolvePenalty.DNF
            elapsedMs >= durationMs -> SolvePenalty.PLUS_TWO
            else -> SolvePenalty.NONE
        }
        val warningLevel = when {
            elapsedMs >= durationMs + 2_000L -> 4
            elapsedMs >= durationMs -> 3
            elapsedMs >= (durationSec - 3).coerceAtLeast(1) * 1_000L -> 2
            elapsedMs >= (durationSec - 7).coerceAtLeast(1) * 1_000L -> 1
            else -> 0
        }
        return Triple(remainingSec, warningLevel, penalty)
    }

    internal fun tickInspectionsForTest() {
        val now = monotonicClockMs()
        _uiState.update { st ->
            var updated = st
            if (st.noCubeInspectionActive) {
                val (rem, warn, pen) = computeInspectionState(
                    elapsedMs = (now - noCubeInspectionStartMs).coerceAtLeast(0L),
                    durationSec = st.inspectionDurationSec,
                )
                updated = updated.copy(
                    noCubeInspectionRemainingSec = rem,
                    noCubeInspectionWarningLevel = warn,
                    noCubeInspectionPenalty = pen,
                )
            }
            if (st.solvePhase == SmartCubeSolvePhase.INSPECTION) {
                val (rem, warn, pen) = computeInspectionState(
                    elapsedMs = (now - connectedInspectionStartMs).coerceAtLeast(0L),
                    durationSec = st.inspectionDurationSec,
                )
                updated = updated.copy(
                    connectedInspectionRemainingSec = rem,
                    connectedInspectionWarningLevel = warn,
                    connectedInspectionPenalty = pen,
                )
            }
            updated
        }
    }

    private fun startNoCubeInspectionLoop() {
        noCubeInspectionJob?.cancel()
        noCubeInspectionJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val now = monotonicClockMs()
                _uiState.update { st ->
                    if (!st.noCubeInspectionActive) {
                        st
                    } else {
                        val (rem, warn, pen) = computeInspectionState(
                            elapsedMs = (now - noCubeInspectionStartMs).coerceAtLeast(0L),
                            durationSec = st.inspectionDurationSec,
                        )
                        st.copy(
                            noCubeInspectionRemainingSec = rem,
                            noCubeInspectionWarningLevel = warn,
                            noCubeInspectionPenalty = pen,
                        )
                    }
                }
            }
        }
    }

    private fun stopNoCubeInspectionLoop() {
        noCubeInspectionJob?.cancel()
        noCubeInspectionJob = null
    }

    private fun startConnectedInspectionLoop() {
        connectedInspectionJob?.cancel()
        connectedInspectionJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val now = monotonicClockMs()
                _uiState.update { st ->
                    if (st.solvePhase != SmartCubeSolvePhase.INSPECTION) {
                        st
                    } else {
                        val (rem, warn, pen) = computeInspectionState(
                            elapsedMs = (now - connectedInspectionStartMs).coerceAtLeast(0L),
                            durationSec = st.inspectionDurationSec,
                        )
                        st.copy(
                            connectedInspectionRemainingSec = rem,
                            connectedInspectionWarningLevel = warn,
                            connectedInspectionPenalty = pen,
                        )
                    }
                }
            }
        }
    }

    private fun stopConnectedInspectionLoop() {
        connectedInspectionJob?.cancel()
        connectedInspectionJob = null
    }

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
        stopConnectedInspectionLoop()
        bleManager.disconnect()
        _uiState.update {
            it.copy(
                statusNote = "Disconnected from smart cube.",
                solvePhase = SmartCubeSolvePhase.READY,
                elapsedMs = 0L,
                moveHistory = emptyList(),
                lastMove = null,
                activeTurnAnimation = null,
                lastSavedSolveId = null,
                lastSolvePenalty = SolvePenalty.NONE,
                connectedInspectionPenalty = SolvePenalty.NONE,
                connectedInspectionWarningLevel = 0,
            )
        }
    }

    fun onCameraChanged(cameraState: CameraState) {
        _uiState.update { it.copy(cameraState = cameraState) }
    }

    fun resetToSolved() {
        stopTimerLoop()
        stopConnectedInspectionLoop()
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
                lastSavedSolveId = null,
                lastSolvePenalty = SolvePenalty.NONE,
                connectedInspectionPenalty = SolvePenalty.NONE,
                connectedInspectionWarningLevel = 0,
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
                    stopConnectedInspectionLoop()
                    _uiState.update {
                        it.copy(
                            scrambleText = res.notation,
                            scrambleLoading = false,
                            scrambleMatched = false,
                            solvePhase = SmartCubeSolvePhase.READY,
                            elapsedMs = 0L,
                            moveHistory = emptyList(),
                            savedLastSolve = false,
                            lastSolvePenalty = SolvePenalty.NONE,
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
        persistConnectedSolve(
            rawTimeMs = current.elapsedMs,
            penalty = current.lastSolvePenalty,
            scramble = current.scrambleText,
            moveCount = current.moveHistory.size,
            deviceName = (current.connectionState as? SmartCubeConnectionState.Connected)?.device?.name ?: "Smart Cube",
        )
    }

    private fun persistConnectedSolve(
        rawTimeMs: Long,
        penalty: SolvePenalty,
        scramble: String,
        moveCount: Int,
        deviceName: String,
    ) {
        if (rawTimeMs <= 0L) return
        viewModelScope.launch {
            runCatching {
                val sessionId = activeSessionId
                    ?: solveRepository.ensureDefaultSessionForEvent(CubeEvent.THREE.id).id.also { activeSessionId = it }
                solveRepository.saveSolve(
                    eventId = CubeEvent.THREE.id,
                    sessionId = sessionId,
                    rawTimeMs = rawTimeMs,
                    penalty = penalty,
                    scramble = scramble,
                    note = "Smart Cube AR · $deviceName ($moveCount moves)",
                )
            }.onSuccess { savedId ->
                _uiState.update {
                    it.copy(
                        savedLastSolve = true,
                        lastSavedSolveId = savedId,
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
        statusNoteDismissJob?.cancel()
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
        var nextSavedId = state.lastSavedSolveId
        var nextNote = state.statusNote
        var nextPenalty = state.lastSolvePenalty

        if (state.solvePhase == SmartCubeSolvePhase.INSPECTION) {
            stopConnectedInspectionLoop()
            val (_, _, accruedPenalty) = computeInspectionState(
                elapsedMs = (now - connectedInspectionStartMs).coerceAtLeast(0L),
                durationSec = state.inspectionDurationSec,
            )
            solveStartMs = now
            nextPhase = SmartCubeSolvePhase.RUNNING
            nextElapsed = 0L
            nextHistory = listOf(event.moveNotation)
            nextSaved = false
            nextSavedId = null
            nextPenalty = accruedPenalty
            nextNote = null
            startTimerLoop()
        } else if (state.solvePhase == SmartCubeSolvePhase.READY) {
            val target = targetScrambledState
            if (!nextMatched && target != null && afterState == target) {
                nextMatched = true
                nextHistory = emptyList()
                nextNote = if (state.inspectionEnabled) {
                    "Scramble matched — tap Inspect or turn any face to start."
                } else {
                    "Scramble matched — turn any face to start."
                }
            } else {
                solveStartMs = now
                nextPhase = SmartCubeSolvePhase.RUNNING
                nextElapsed = 0L
                nextSaved = false
                nextSavedId = null
                nextPenalty = SolvePenalty.NONE
                startTimerLoop()
            }
        } else if (state.solvePhase == SmartCubeSolvePhase.SOLVED) {
            // New turn after solved starts a fresh attempt automatically.
            solveStartMs = now
            nextPhase = SmartCubeSolvePhase.RUNNING
            nextElapsed = 0L
            nextHistory = listOf(event.moveNotation)
            nextSaved = false
            nextSavedId = null
            nextMatched = false
            nextPenalty = SolvePenalty.NONE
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
                lastSavedSolveId = nextSavedId,
                statusNote = nextNote,
                lastSolvePenalty = nextPenalty,
            )
        }

        if (nextPhase == SmartCubeSolvePhase.SOLVED && !nextSaved) {
            val deviceName = (state.connectionState as? SmartCubeConnectionState.Connected)?.device?.name ?: "Smart Cube"
            persistConnectedSolve(
                rawTimeMs = nextElapsed,
                penalty = nextPenalty,
                scramble = state.scrambleText,
                moveCount = nextHistory.size,
                deviceName = deviceName,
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
        statusNoteDismissJob?.cancel()
        stopTimerLoop()
        stopConnectedInspectionLoop()
        stopNoCubeTimerLoop()
        stopNoCubeInspectionLoop()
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
