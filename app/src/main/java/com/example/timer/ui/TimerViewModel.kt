package com.example.timer.ui

import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.timer.data.BackupManager
import com.example.timer.data.ImportSummary
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerPreferencesRepository
import com.example.timer.engine.TimerEngine
import com.example.timer.model.BuiltInTimerPresets
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.model.TimerPhase
import com.example.timer.model.TimerPreset
import com.example.timer.model.TimerSnapshot
import com.example.timer.model.TimerStats
import com.example.timer.model.TimerStyleConfig
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

data class TimerUiState(
    val settings: TimerBehaviorSettings = TimerBehaviorSettings(),
    val customPresets: List<TimerPreset> = emptyList(),
    val activeEvent: CubeEvent = CubeEvent.THREE,
    val sessions: List<SessionEntity> = emptyList(),
    val activeSession: SessionEntity? = null,
    val solves: List<SolveRecord> = emptyList(),
    val stats: TimerStats = TimerStats(),
    val snapshot: TimerSnapshot = TimerSnapshot(),
    val scrambleHistory: List<String> = emptyList(),
    val scrambleIndex: Int = -1,
    val scrambleLoading: Boolean = false,
    val scrambleError: String? = null,
    val lastSavedSolveId: Long? = null,
    val statusBanner: String? = null,
    val exportedBackupJson: String? = null,
    val exportedCsvText: String? = null,
    val exportedPresetJson: String? = null,
    val importSummary: ImportSummary? = null,
) {
    val currentScramble: String
        get() = scrambleHistory.getOrNull(scrambleIndex).orEmpty()

    val canStepBackScramble: Boolean
        get() = scrambleIndex > 0

    val canStepForwardScramble: Boolean
        get() = scrambleIndex < scrambleHistory.lastIndex

    val allPresets: List<TimerPreset>
        get() = BuiltInTimerPresets.all + customPresets
}

class TimerViewModel(
    private val solveRepository: SolveRepository,
    private val timerPreferencesRepository: TimerPreferencesRepository,
    private val scrambleService: ScrambleService,
    private val backupManager: BackupManager,
    private val timerEngine: TimerEngine = TimerEngine(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var sessionObserverJob: Job? = null
    private var solveObserverJob: Job? = null
    private var lastAlertLevel: Int = 0
    private var toneGenerator: ToneGenerator? = null

    init {
        viewModelScope.launch {
            timerEngine.snapshot.collectLatest { snap ->
                _uiState.value = _uiState.value.copy(snapshot = snap)
                handleInspectionAudioAlert(snap.inspectionWarningLevel, snap.phase)
            }
        }
        viewModelScope.launch {
            timerPreferencesRepository.customPresets.collectLatest { custom ->
                _uiState.value = _uiState.value.copy(customPresets = custom)
            }
        }
        viewModelScope.launch {
            val initialSettings = runCatching {
                timerPreferencesRepository.settings.first()
            }.getOrDefault(TimerBehaviorSettings())
            applyEngineSettings(initialSettings)
            val event = CubeEvent.fromId(initialSettings.defaultEventId)
            val defaultSession = solveRepository.ensureDefaultSessionForEvent(event.id)
            _uiState.value = _uiState.value.copy(
                settings = initialSettings,
                activeEvent = event,
                activeSession = defaultSession,
            )
            observeSessionsAndSolves(event, defaultSession.id)
            generateNewScramble(event)

            runCatching {
                timerPreferencesRepository.settings.collectLatest { latest ->
                    applyEngineSettings(latest)
                    _uiState.value = _uiState.value.copy(settings = latest)
                }
            }
        }
        startTickerIfNeeded()
    }

    private fun applyEngineSettings(settings: TimerBehaviorSettings) {
        timerEngine.inspectionEnabled = settings.inspectionEnabled
        timerEngine.inspectionDurationSec = settings.inspectionDurationSec
        timerEngine.holdDelayMs = settings.holdDelayMs
        timerEngine.startMode = settings.startMode
    }

    private fun startTickerIfNeeded() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                val phase = timerEngine.snapshot.value.phase
                if (phase == TimerPhase.RUNNING || phase == TimerPhase.READY || phase == TimerPhase.INSPECTION) {
                    timerEngine.tick()
                    delay(16L)
                } else {
                    delay(48L)
                }
            }
        }
    }

    private fun handleInspectionAudioAlert(level: Int, phase: TimerPhase) {
        if (phase != TimerPhase.INSPECTION) {
            lastAlertLevel = 0
            return
        }
        if (level > lastAlertLevel && _uiState.value.settings.inspectionAudioAlerts) {
            playBeep(if (level >= 3) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 180)
        }
        lastAlertLevel = level
    }

    private fun playBeep(tone: Int, durationMs: Int) {
        runCatching {
            val gen = toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75).also {
                toneGenerator = it
            }
            gen.startTone(tone, durationMs)
        }
    }

    private fun observeSessionsAndSolves(event: CubeEvent, preferredSessionId: Long?) {
        sessionObserverJob?.cancel()
        sessionObserverJob = viewModelScope.launch {
            solveRepository.sessionsForEvent(event.id).collectLatest { list ->
                val active = list.firstOrNull { it.id == _uiState.value.activeSession?.id }
                    ?: list.firstOrNull { it.id == preferredSessionId }
                    ?: list.firstOrNull { it.isDefault }
                    ?: list.firstOrNull()
                _uiState.value = _uiState.value.copy(sessions = list, activeSession = active)
                if (active != null && active.id != solveObserverSessionId) {
                    observeSolves(active.id)
                }
            }
        }
    }

    private var solveObserverSessionId: Long = -1L

    private fun observeSolves(sessionId: Long) {
        solveObserverSessionId = sessionId
        solveObserverJob?.cancel()
        solveObserverJob = viewModelScope.launch {
            solveRepository.solvesForSession(sessionId).collectLatest { list ->
                val stats = StatisticsCalculator.calculate(list)
                _uiState.value = _uiState.value.copy(solves = list, stats = stats)
            }
        }
    }

    // ---- Timer input ----

    fun onTimerPressDown() {
        val currentPhase = timerEngine.snapshot.value.phase
        if (currentPhase != TimerPhase.RUNNING && _uiState.value.lastSavedSolveId != null) {
            _uiState.value = _uiState.value.copy(lastSavedSolveId = null)
        }
        val completed = timerEngine.onPressDown()
        if (completed != null) {
            if (_uiState.value.settings.soundEffectsEnabled) {
                playBeep(ToneGenerator.TONE_PROP_ACK, 120)
            }
            saveCompletedSolve(completed.rawTimeMs, completed.penalty, completed.scramble, completed.eventId)
        }
    }

    fun onTimerPressUp(cancelled: Boolean = false) {
        val wasReady = timerEngine.snapshot.value.phase == TimerPhase.READY
        timerEngine.onPressUp(cancelled = cancelled)
        if (wasReady && timerEngine.snapshot.value.phase == TimerPhase.RUNNING) {
            if (_uiState.value.settings.soundEffectsEnabled) {
                playBeep(ToneGenerator.TONE_PROP_BEEP, 90)
            }
        }
    }

    fun cancelActiveTimer() {
        timerEngine.cancelToIdle()
    }

    fun onLifecyclePause() {
        timerEngine.onLifecyclePause()
    }

    fun handleExternalSignal(signal: com.example.externaltimer.ExternalTimerSignal) {
        when (signal) {
            com.example.externaltimer.ExternalTimerSignal.PressDown -> onTimerPressDown()
            com.example.externaltimer.ExternalTimerSignal.PressUp -> onTimerPressUp()
            com.example.externaltimer.ExternalTimerSignal.ToggleInspect -> {
                if (timerEngine.snapshot.value.phase == TimerPhase.IDLE && _uiState.value.settings.inspectionEnabled) {
                    onTimerPressDown()
                    onTimerPressUp()
                } else if (timerEngine.snapshot.value.phase == TimerPhase.INSPECTION) {
                    cancelActiveTimer()
                }
            }
            com.example.externaltimer.ExternalTimerSignal.ResetOrCancel -> cancelActiveTimer()
            is com.example.externaltimer.ExternalTimerSignal.RemoteStart -> timerEngine.startRemoteRun()
            is com.example.externaltimer.ExternalTimerSignal.RemoteStop -> {
                val completed = timerEngine.stopRemoteRun(signal.reportedTimeMs)
                if (completed != null) {
                    if (_uiState.value.settings.soundEffectsEnabled) {
                        playBeep(ToneGenerator.TONE_PROP_ACK, 120)
                    }
                    saveCompletedSolve(completed.rawTimeMs, completed.penalty, completed.scramble, completed.eventId)
                }
            }
            is com.example.externaltimer.ExternalTimerSignal.RemoteDisconnected -> {
                // Never cancel or wipe an active solve on hardware disconnect — touchscreen remains active!
                showBanner(signal.message)
            }
        }
    }

    private fun saveCompletedSolve(
        rawTimeMs: Long,
        penalty: SolvePenalty,
        scramble: String,
        eventId: String,
    ) {
        viewModelScope.launch {
            timerEngine.markSaving()
            val session = _uiState.value.activeSession ?: solveRepository.ensureDefaultSessionForEvent(eventId)
            val id = solveRepository.saveSolve(
                eventId = eventId,
                sessionId = session.id,
                rawTimeMs = rawTimeMs,
                penalty = penalty,
                scramble = scramble,
            )
            _uiState.value = _uiState.value.copy(lastSavedSolveId = id)
            timerEngine.finishSaving()
            generateNewScramble(_uiState.value.activeEvent)
        }
    }

    // ---- Scramble management ----

    fun generateNewScramble(event: CubeEvent = _uiState.value.activeEvent) {
        if (_uiState.value.scrambleLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(scrambleLoading = true, scrambleError = null)
            when (val res = scrambleService.generate(event)) {
                is ScrambleResult.Success -> {
                    val existing = _uiState.value.scrambleHistory.take(50)
                    val updated = existing + res.notation
                    val newIdx = updated.lastIndex
                    _uiState.value = _uiState.value.copy(
                        scrambleHistory = updated,
                        scrambleIndex = newIdx,
                        scrambleLoading = false,
                        scrambleError = null,
                    )
                    timerEngine.syncContext(event.id, res.notation)
                }
                is ScrambleResult.Unavailable -> {
                    _uiState.value = _uiState.value.copy(
                        scrambleLoading = false,
                        scrambleError = res.reason,
                    )
                    timerEngine.syncContext(event.id, "")
                }
            }
        }
    }

    fun stepBackScramble() {
        val current = _uiState.value
        if (current.scrambleIndex > 0) {
            val idx = current.scrambleIndex - 1
            _uiState.value = current.copy(scrambleIndex = idx)
            timerEngine.syncContext(current.activeEvent.id, current.scrambleHistory[idx])
        }
    }

    fun stepForwardScramble() {
        val current = _uiState.value
        if (current.scrambleIndex < current.scrambleHistory.lastIndex) {
            val idx = current.scrambleIndex + 1
            _uiState.value = current.copy(scrambleIndex = idx)
            timerEngine.syncContext(current.activeEvent.id, current.scrambleHistory[idx])
        } else {
            generateNewScramble(current.activeEvent)
        }
    }

    fun selectScrambleAtIndex(index: Int) {
        val current = _uiState.value
        if (index in current.scrambleHistory.indices) {
            _uiState.value = current.copy(scrambleIndex = index)
            timerEngine.syncContext(current.activeEvent.id, current.scrambleHistory[index])
        }
    }

    fun undoLastSolve() {
        val last = _uiState.value.solves.firstOrNull() ?: return
        if (last.isLocked) {
            showBanner("This solve is locked. Unlock it first before removing.")
            return
        }
        viewModelScope.launch {
            val deleted = solveRepository.deleteSolve(last.id)
            if (deleted) {
                _uiState.value = _uiState.value.copy(lastSavedSolveId = null)
                timerEngine.resetToIdle()
                showBanner(
                    message = "Undid solve (${TimeFormatter.format(last.rawTimeMs, _uiState.value.settings.precision, last.penalty)}).",
                    autoDismissAfterMs = 500L,
                )
            } else {
                showBanner("This solve is locked and protected.")
            }
        }
    }

    // ---- Events & Sessions ----

    fun selectEvent(event: CubeEvent) {
        if (timerEngine.snapshot.value.phase == TimerPhase.RUNNING) return
        viewModelScope.launch {
            val session = solveRepository.ensureDefaultSessionForEvent(event.id)
            _uiState.value = _uiState.value.copy(
                activeEvent = event,
                activeSession = session,
                scrambleHistory = emptyList(),
                scrambleIndex = -1,
                lastSavedSolveId = null,
            )
            observeSessionsAndSolves(event, session.id)
            observeSolves(session.id)
            generateNewScramble(event)
            updateSettings { it.copy(defaultEventId = event.id, defaultSessionId = session.id) }
        }
    }

    fun selectSession(session: SessionEntity) {
        if (timerEngine.snapshot.value.phase == TimerPhase.RUNNING) return
        _uiState.value = _uiState.value.copy(activeSession = session, lastSavedSolveId = null)
        observeSolves(session.id)
        updateSettings { it.copy(defaultSessionId = session.id) }
    }

    fun createSession(name: String) {
        viewModelScope.launch {
            val created = solveRepository.createSession(name, _uiState.value.activeEvent.id)
            selectSession(created)
            showBanner("Created session '${created.name}'.")
        }
    }

    fun renameSession(sessionId: Long, name: String) {
        viewModelScope.launch {
            solveRepository.renameSession(sessionId, name)
            showBanner("Session renamed.")
        }
    }

    fun setDefaultSession(session: SessionEntity) {
        viewModelScope.launch {
            solveRepository.setDefaultSession(session.id, session.eventId)
            updateSettings { it.copy(defaultEventId = session.eventId, defaultSessionId = session.id) }
            showBanner("Set '${session.name}' as default.")
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            val deleted = solveRepository.deleteSession(sessionId)
            showBanner(
                message = if (deleted) "Session deleted." else "Cannot delete the last session for an event.",
                autoDismissAfterMs = if (deleted) 500L else null,
            )
        }
    }

    // ---- Solves CRUD ----

    fun setPenaltyForLastSolve(penalty: SolvePenalty) {
        val last = _uiState.value.solves.firstOrNull { it.id == _uiState.value.lastSavedSolveId }
            ?: _uiState.value.solves.firstOrNull()
            ?: return
        updateSolvePenalty(last.id, penalty)
        timerEngine.updateLastCompletedPenalty(penalty)
    }

    fun togglePenaltyForLastSolve(penalty: SolvePenalty) {
        val last = _uiState.value.solves.firstOrNull { it.id == _uiState.value.lastSavedSolveId }
            ?: _uiState.value.solves.firstOrNull()
            ?: return
        val next = if (last.penalty == penalty) SolvePenalty.NONE else penalty
        updateSolvePenalty(last.id, next)
        timerEngine.updateLastCompletedPenalty(next)
    }

    fun toggleSolveLock(solveId: Long) {
        val existing = _uiState.value.solves.firstOrNull { it.id == solveId } ?: return
        val nextLocked = !existing.isLocked
        viewModelScope.launch {
            solveRepository.updateSolveLocked(solveId, nextLocked)
            showBanner(if (nextLocked) "Solve locked against accidental delete." else "Solve unlocked.")
        }
    }

    fun updateSolvePenalty(solveId: Long, penalty: SolvePenalty) {
        viewModelScope.launch {
            solveRepository.updateSolvePenalty(solveId, penalty)
        }
    }

    fun updateSolveFull(
        solveId: Long,
        rawTimeMs: Long,
        penalty: SolvePenalty,
        scramble: String,
        note: String,
    ) {
        viewModelScope.launch {
            solveRepository.updateSolveFull(solveId, rawTimeMs, penalty, scramble, note)
            showBanner("Solve updated.")
        }
    }

    fun addManualSolve(
        rawTimeMs: Long,
        penalty: SolvePenalty,
        scramble: String,
        note: String,
    ) {
        viewModelScope.launch {
            val event = _uiState.value.activeEvent
            val session = _uiState.value.activeSession ?: solveRepository.ensureDefaultSessionForEvent(event.id)
            solveRepository.saveSolve(
                eventId = event.id,
                sessionId = session.id,
                rawTimeMs = rawTimeMs,
                penalty = penalty,
                scramble = scramble.ifBlank { _uiState.value.currentScramble },
                note = note,
            )
            showBanner("Manual solve saved.")
        }
    }

    fun deleteSolve(solveId: Long) {
        val target = _uiState.value.solves.firstOrNull { it.id == solveId }
        if (target?.isLocked == true) {
            showBanner("Locked solve cannot be deleted. Unlock it first.")
            return
        }
        viewModelScope.launch {
            val deleted = solveRepository.deleteSolve(solveId)
            if (deleted) {
                if (_uiState.value.lastSavedSolveId == solveId) {
                    _uiState.value = _uiState.value.copy(lastSavedSolveId = null)
                    timerEngine.resetToIdle()
                }
                showBanner("Solve deleted.", autoDismissAfterMs = 500L)
            } else {
                showBanner("Locked solve cannot be deleted. Unlock it first.")
            }
        }
    }

    fun deleteSelectedSolves(solveIds: Set<Long>) {
        if (solveIds.isEmpty()) return
        val solves = _uiState.value.solves
        val lockedSelected = solves.count { it.id in solveIds && it.isLocked }
        viewModelScope.launch {
            val deletedCount = solveRepository.deleteUnlockedSolves(solveIds)
            if (_uiState.value.lastSavedSolveId in solveIds) {
                val stillExists = solves.any { it.id == _uiState.value.lastSavedSolveId && it.isLocked }
                if (!stillExists) {
                    _uiState.value = _uiState.value.copy(lastSavedSolveId = null)
                    timerEngine.resetToIdle()
                }
            }
            val msg = when {
                deletedCount == 0 && lockedSelected > 0 -> "$lockedSelected selected solve(s) are locked and kept safe."
                lockedSelected > 0 -> "Deleted $deletedCount solve(s). $lockedSelected locked solve(s) kept safe."
                else -> "Deleted $deletedCount selected solve(s)."
            }
            showBanner(msg, autoDismissAfterMs = if (deletedCount > 0 && lockedSelected == 0) 500L else null)
        }
    }

    fun clearActiveSessionHistory() {
        val sessionId = _uiState.value.activeSession?.id ?: return
        val lockedCount = _uiState.value.solves.count { it.isLocked }
        viewModelScope.launch {
            val cleared = solveRepository.clearUnlockedSolvesForSession(sessionId)
            val prevLast = _uiState.value.lastSavedSolveId
            val lastLocked = prevLast != null && _uiState.value.solves.any { it.id == prevLast && it.isLocked }
            if (!lastLocked) {
                _uiState.value = _uiState.value.copy(lastSavedSolveId = null)
                timerEngine.resetToIdle()
            }
            val msg = when {
                cleared == 0 && lockedCount > 0 -> "Only locked solves remain ($lockedCount protected)."
                lockedCount > 0 -> "Cleared $cleared solve(s). $lockedCount locked solve(s) kept safe."
                else -> "Cleared $cleared solve(s) from history."
            }
            showBanner(msg, autoDismissAfterMs = if (cleared > 0 && lockedCount == 0) 500L else null)
        }
    }

    // ---- Settings & Customization ----

    fun updateSettings(transform: (TimerBehaviorSettings) -> TimerBehaviorSettings) {
        val next = transform(_uiState.value.settings)
        applyEngineSettings(next)
        _uiState.value = _uiState.value.copy(settings = next)
        viewModelScope.launch {
            timerPreferencesRepository.saveSettings(next)
        }
    }

    fun updateStyle(transform: (TimerStyleConfig) -> TimerStyleConfig) {
        updateSettings { current ->
            current.copy(style = transform(current.style))
        }
    }

    fun applyPreset(preset: TimerPreset) {
        updateSettings { current ->
            current.copy(
                activePresetId = preset.id,
                style = preset.style,
            )
        }
        showBanner("Applied preset '${preset.name}'.")
    }

    fun restoreDefaultPreset() {
        applyPreset(BuiltInTimerPresets.swiftMono)
    }

    fun saveNewPreset(name: String, style: TimerStyleConfig) {
        val trimmed = name.trim().ifEmpty { "Custom Preset" }
        val preset = TimerPreset(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            isBuiltIn = false,
            style = style,
        )
        val updated = _uiState.value.customPresets + preset
        viewModelScope.launch {
            timerPreferencesRepository.saveCustomPresets(updated)
            updateSettings { it.copy(activePresetId = preset.id, style = style) }
            showBanner("Saved preset '${preset.name}'.")
        }
    }

    fun renamePreset(presetId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val updated = _uiState.value.customPresets.map {
            if (it.id == presetId) it.copy(name = trimmed) else it
        }
        viewModelScope.launch {
            timerPreferencesRepository.saveCustomPresets(updated)
            showBanner("Preset renamed.")
        }
    }

    fun duplicatePreset(preset: TimerPreset) {
        saveNewPreset("${preset.name} Copy", preset.style)
    }

    fun deletePreset(presetId: String) {
        val updated = _uiState.value.customPresets.filterNot { it.id == presetId }
        viewModelScope.launch {
            timerPreferencesRepository.saveCustomPresets(updated)
            if (_uiState.value.settings.activePresetId == presetId) {
                restoreDefaultPreset()
            } else {
                showBanner("Preset deleted.", autoDismissAfterMs = 500L)
            }
        }
    }

    fun exportPresetJson(preset: TimerPreset) {
        _uiState.value = _uiState.value.copy(exportedPresetJson = preset.toJson().toString(2))
    }

    fun clearExportedPresetJson() {
        _uiState.value = _uiState.value.copy(exportedPresetJson = null)
    }

    fun importPresetJson(raw: String) {
        val imported = TimerPreset.importPresetFromJson(raw, "custom_${UUID.randomUUID().toString().take(8)}")
        if (imported == null) {
            showBanner("Invalid preset JSON.")
            return
        }
        val updated = _uiState.value.customPresets + imported
        viewModelScope.launch {
            timerPreferencesRepository.saveCustomPresets(updated)
            showBanner("Imported preset '${imported.name}'.")
        }
    }

    fun setBackgroundImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val previousPath = _uiState.value.settings.style.backgroundImagePath
            val copiedPath = timerPreferencesRepository.copyBackgroundImage(uri)
            if (copiedPath == null) {
                showBanner("Could not load selected image.")
                return@launch
            }
            updateStyle {
                it.copy(
                    useThemeColors = false,
                    backgroundType = com.example.timer.model.TimerBackgroundType.IMAGE,
                    backgroundImagePath = copiedPath,
                )
            }
            if (previousPath != copiedPath) {
                timerPreferencesRepository.deleteBackgroundImage(previousPath)
            }
            showBanner("Background image saved locally.")
        }
    }

    fun clearBackgroundImage() {
        val path = _uiState.value.settings.style.backgroundImagePath
        updateStyle {
            it.copy(
                backgroundImagePath = null,
                backgroundType = com.example.timer.model.TimerBackgroundType.SOLID,
            )
        }
        viewModelScope.launch {
            timerPreferencesRepository.deleteBackgroundImage(path)
        }
    }

    // ---- Backup Export / Import ----

    fun exportBackup() {
        viewModelScope.launch {
            val json = backupManager.exportJson()
            _uiState.value = _uiState.value.copy(exportedBackupJson = json)
        }
    }

    fun clearExportedBackup() {
        _uiState.value = _uiState.value.copy(exportedBackupJson = null)
    }

    fun exportCsv() {
        viewModelScope.launch {
            val csv = backupManager.exportCsv(_uiState.value.settings.precision)
            _uiState.value = _uiState.value.copy(exportedCsvText = csv)
        }
    }

    fun clearExportedCsv() {
        _uiState.value = _uiState.value.copy(exportedCsvText = null)
    }

    fun importBackup(rawJson: String) {
        viewModelScope.launch {
            val summary = backupManager.importJson(rawJson)
            _uiState.value = _uiState.value.copy(importSummary = summary)
            showBanner(summary.message)
        }
    }

    fun clearImportSummary() {
        _uiState.value = _uiState.value.copy(importSummary = null)
    }

    private var bannerDismissJob: Job? = null

    fun showBanner(message: String, autoDismissAfterMs: Long? = null) {
        bannerDismissJob?.cancel()
        _uiState.value = _uiState.value.copy(statusBanner = message)
        if (autoDismissAfterMs != null && autoDismissAfterMs > 0L) {
            bannerDismissJob = viewModelScope.launch {
                kotlinx.coroutines.delay(autoDismissAfterMs)
                if (_uiState.value.statusBanner == message) {
                    _uiState.value = _uiState.value.copy(statusBanner = null)
                }
            }
        }
    }

    fun dismissBanner() {
        bannerDismissJob?.cancel()
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
        bannerDismissJob?.cancel()
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }

    class Factory(
        private val solveRepository: SolveRepository,
        private val timerPreferencesRepository: TimerPreferencesRepository,
        private val scrambleService: ScrambleService,
        private val backupManager: BackupManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(TimerViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return TimerViewModel(
                solveRepository = solveRepository,
                timerPreferencesRepository = timerPreferencesRepository,
                scrambleService = scrambleService,
                backupManager = backupManager,
            ) as T
        }
    }
}
