package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.cameratimer.CameraSolveModePhase
import com.example.cameratimer.CameraSolveRecord
import com.example.cameratimer.CameraSolveRepository
import com.example.cameratimer.CameraTimerScreen
import com.example.cameratimer.CameraTimerViewModel
import com.example.cameratimer.HandMotionSnapshot
import com.example.cameratimer.ObservedFaceSnapshot
import com.example.playground.CubeAppearanceConfig
import com.example.solver.ClassifiedSticker
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.data.DataStoreTimerPreferencesRepository
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import com.example.timer.engine.TimerEngine
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.model.TimerPreset
import com.example.timer.scramble.ScrambleService
import com.example.timer.ui.TimerScreen
import com.example.timer.ui.TimerSettingsScreen
import com.example.timer.ui.TimerUiState
import com.example.timer.ui.TimerViewModel
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ArTimerFeatureTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun timerBehaviorSettings_arFields_roundTripInDataStore() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dsFile = File(tempFolder.newFolder("ar_prefs"), "timer_settings.preferences_pb")

        val ds1 = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val repo1 = DataStoreTimerPreferencesRepository(context, ds1)
        val updated = TimerBehaviorSettings(
            arTimerEnabled = true,
            arInspectionVoiceAlert = false,
            arScrambleVerificationRequired = false,
            inspectionEnabled = true,
            inspectionDurationSec = 15,
        )
        repo1.saveSettings(updated)

        val decoded = TimerBehaviorSettings.fromJson(updated.toJson().toString())
        assertTrue(decoded.arTimerEnabled)
        assertFalse(decoded.arInspectionVoiceAlert)
        assertFalse(decoded.arScrambleVerificationRequired)

        val reloaded = repo1.settings.first()
        assertTrue(reloaded.arTimerEnabled)
        assertFalse(reloaded.arInspectionVoiceAlert)
        assertFalse(reloaded.arScrambleVerificationRequired)
    }

    @Test
    fun timerSettingsScreen_exposesArTimerSwitchAndSubOptions() {
        var currentSettings by mutableStateOf(TimerBehaviorSettings(arTimerEnabled = false))

        composeRule.setContent {
            SwiftCubeTheme(dynamicColor = false) {
                TimerSettingsScreen(
                    uiState = TimerUiState(settings = currentSettings),
                    onUpdateSettings = { transform -> currentSettings = transform(currentSettings) },
                    onOpenCustomize = {},
                    onExportBackup = {},
                    onClearExportedBackup = {},
                    onImportBackup = {},
                    onClearImportSummary = {},
                    onBack = {},
                    onOpenArTimer = {},
                )
            }
        }

        composeRule.onNodeWithTag("ar_timer_switch").assertIsDisplayed().assertIsOff()
        assertEquals(0, composeRule.onAllNodesWithTag("ar_timer_voice_switch").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("ar_timer_switch").performClick()
        composeRule.waitForIdle()
        assertTrue(currentSettings.arTimerEnabled)

        composeRule.onNodeWithTag("ar_timer_switch").assertIsOn()
        composeRule.onNodeWithTag("ar_timer_open_button").assertIsDisplayed()
    }

    @Test
    fun timerScreen_gatesArTimerButtonByArTimerEnabledSetting() {
        val dao = FakeTimerDao()
        val solveRepo = SolveRepository(dao)
        val timerPrefs = FakeTimerPreferencesRepository()
        val timerVm = TimerViewModel(
            solveRepository = solveRepo,
            timerPreferencesRepository = timerPrefs,
            scrambleService = ScrambleService(),
            backupManager = com.example.timer.data.BackupManager(solveRepo),
            timerEngine = TimerEngine(),
        )
        var openedAr = false
        var arEnabled by mutableStateOf(false)

        composeRule.setContent {
            SwiftCubeTheme(dynamicColor = false) {
                TimerScreen(
                    uiState = TimerUiState(settings = TimerBehaviorSettings(arTimerEnabled = arEnabled)),
                    viewModel = timerVm,
                    onOpenHistory = {},
                    onOpenCustomize = {},
                    onOpenSettings = {},
                    onFullscreenChanged = {},
                    onOpenCameraTimer = { openedAr = true },
                )
            }
        }
        assertEquals(0, composeRule.onAllNodesWithTag("timer_smart_cube_button").fetchSemanticsNodes().size)

        composeRule.runOnIdle { arEnabled = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("timer_smart_cube_button").assertIsDisplayed().performClick()
        assertTrue(openedAr)
    }

    @Test
    fun arWorkflow_scrambleCheck_inspectionVoiceAlert_autoStart_autoStop_andDeleteSync() = runTest(testDispatcher) {
        var nowMs = 1_000L
        val dao = FakeTimerDao()
        val solveRepo = SolveRepository(dao)
        val camRepo = FakeCameraSolveRepository()
        val voiceCues = mutableListOf<String>()

        val vm = CameraTimerViewModel(
            cameraSolveRepository = camRepo,
            solveRepository = solveRepo,
            scrambleService = ScrambleService(),
            monotonicClockMs = { nowMs },
            onVoiceCue = { voiceCues += it },
        )

        try {
            // 1. Load 2-move "R' U'" scramble (so applying U then R solves the cube with positive solve time)
            vm.loadInitialScramble("R' U'")
            assertEquals(CameraSolveModePhase.SETUP, vm.uiState.value.phase)

            // 2. Enter AR session with scramble verification + 15s inspection + voice cue
            vm.beginArSession(
                scrambleVerificationRequired = true,
                inspectionEnabled = true,
                voiceAlertEnabled = true,
                inspectionDurationSec = 15,
            )
            assertEquals(CameraSolveModePhase.SCRAMBLE_CHECK, vm.uiState.value.phase)

            // Wrong front colors first -> should not verify (0/9 or partial, certainly < 9)
            val allYellow = List(9) { CubeColor.YELLOW }
            vm.processAnalyzedObservation(faceSnapshot(allYellow, nowMs), HandMotionSnapshot())
            assertFalse(vm.uiState.value.scrambleVerified)

            // Expected front colors for R' U' scramble held steady for 2 frames -> verified 9/9
            val expectedFront = CubeState.solved(3).applyScramble("R' U'").getFaceStickers(CubeFace.F)
            vm.processAnalyzedObservation(faceSnapshot(expectedFront, nowMs + 80L), HandMotionSnapshot())
            vm.processAnalyzedObservation(faceSnapshot(expectedFront, nowMs + 160L), HandMotionSnapshot())
            assertEquals(9, vm.uiState.value.scrambleMatchCount)
            assertTrue(vm.uiState.value.scrambleVerified)

            // 3. Confirm scrambled -> enters 15s inspection
            nowMs = 5_000L
            vm.confirmScrambleAndStartInspection(inspectionEnabled = true, voiceAlertEnabled = true)
            assertEquals(CameraSolveModePhase.INSPECTION, vm.uiState.value.phase)
            assertEquals(15_000L, vm.uiState.value.inspectionRemainingMs)
            assertTrue(voiceCues.isEmpty())

            // False-positive guard during inspection: shake, occlusion, holding, and hand motion alone must NOT start solve
            vm.processAnalyzedObservation(
                faceSnapshot(expectedFront, nowMs + 100L),
                HandMotionSnapshot(leftMotionEnergy = 0.8f, globalCameraShake = 0.5f, isHoldingOnly = true),
            )
            assertEquals(CameraSolveModePhase.INSPECTION, vm.uiState.value.phase)

            vm.processAnalyzedObservation(
                faceSnapshot(expectedFront, nowMs + 200L),
                HandMotionSnapshot(cubeRegionOcclusion = 0.9f),
            )
            assertEquals(CameraSolveModePhase.INSPECTION, vm.uiState.value.phase)

            // Sudden lighting jump without genuine sticker permutation stays suppressed
            vm.processAnalyzedObservation(
                faceSnapshot(expectedFront, nowMs + 300L, brightness = 0.95f),
                HandMotionSnapshot(rightMotionEnergy = 0.5f),
            )
            assertEquals(CameraSolveModePhase.INSPECTION, vm.uiState.value.phase)

            // 4. Advance clock past 7s into inspection (remaining = 8_000ms) -> voice cue fires once
            nowMs = 12_000L
            vm.tickInspection()
            assertEquals(listOf("8 seconds left"), voiceCues)
            assertEquals(1L, vm.uiState.value.voiceAlertSequence)
            assertEquals("8 seconds left", vm.uiState.value.voiceAlertText)
            assertEquals(SolvePenalty.NONE, vm.uiState.value.inspectionPenalty)

            // Second tick at 7_500ms left must NOT fire duplicate alert
            nowMs = 12_500L
            vm.tickInspection()
            assertEquals(1, voiceCues.size)

            // 5. Execute real first turn (U) and final turn (R) to solve "R' U'": calibrate baseline then feed U, pause, then R
            val afterUState = CubeState.solved(3).applyScramble("R' U' U")
            val afterUFront = afterUState.getFaceStickers(CubeFace.F)
            val solvedFront = CubeState.solved(3).getFaceStickers(CubeFace.F)
            repeat(4) {
                nowMs += 80L
                vm.processAnalyzedObservation(faceSnapshot(expectedFront, nowMs), HandMotionSnapshot())
            }
            repeat(5) {
                nowMs += 80L
                vm.processAnalyzedObservation(
                    faceSnapshot(afterUFront, nowMs),
                    HandMotionSnapshot(rightMotionEnergy = 0.45f),
                )
            }
            assertEquals(CameraSolveModePhase.RUNNING, vm.uiState.value.phase)
            assertEquals("U", vm.uiState.value.recognizedMoves.single().moveToken)

            // Advance solve clock & execute final R turn -> solves cube -> auto-stops & auto-saves!
            repeat(5) {
                nowMs += 90L
                vm.processAnalyzedObservation(
                    faceSnapshot(solvedFront, nowMs),
                    HandMotionSnapshot(rightMotionEnergy = 0.45f),
                )
            }
            testDispatcher.scheduler.runCurrent()

            // Auto-stopped into REPORT & auto-saved!
            assertEquals(CameraSolveModePhase.REPORT, vm.uiState.value.phase)
            assertTrue(vm.uiState.value.report?.isVerifiedSolved == true)
            assertEquals(listOf("U", "R"), vm.uiState.value.recognizedMoves.map { it.moveToken })
            assertTrue((vm.uiState.value.report?.finalTimeMs ?: 0L) > 0L)
            assertTrue(vm.uiState.value.savedToHistory)
            assertEquals(1, camRepo.items.size)
            val savedSolves = runBlocking { solveRepo.getAllSolvesSnapshot() }
            assertEquals(1, savedSolves.size)
            assertEquals(SolvePenalty.NONE.storageKey, savedSolves.single().penalty)

            // 6. Deleting the camera record deletes the linked Room solve too (stats/PB consistency)
            val recordId = camRepo.items.single().id
            vm.deleteSavedRecord(recordId)
            testDispatcher.scheduler.runCurrent()
            assertTrue(camRepo.items.isEmpty())
            assertTrue(runBlocking { solveRepo.getAllSolvesSnapshot() }.isEmpty())

            // 7. Return to setup & generate fresh scramble
            vm.returnToSetup(generateNextScramble = true)
            val deadlineMs = System.currentTimeMillis() + 15_000L
            while (vm.uiState.value.scrambleText == "R' U'" && System.currentTimeMillis() < deadlineMs) {
                Thread.sleep(25L)
                testDispatcher.scheduler.runCurrent()
            }
            val freshScramble = vm.uiState.value.scrambleText
            assertTrue(freshScramble.isNotBlank())
            assertNotEquals("R' U'", freshScramble)
        } finally {
            vm.returnToSetup()
        }
    }

    @Test
    fun inspectionOvertime_appliesPlusTwoAndDnfAccurately() = runTest {
        var nowMs = 10_000L
        val camRepo = FakeCameraSolveRepository()
        val solveRepo = SolveRepository(FakeTimerDao())
        val vm = CameraTimerViewModel(
            cameraSolveRepository = camRepo,
            solveRepository = solveRepo,
            monotonicClockMs = { nowMs },
        )

        vm.startArInspection(voiceAlertEnabled = false, durationSec = 15)
        assertEquals(SolvePenalty.NONE, vm.uiState.value.inspectionPenalty)

        nowMs = 25_000L // exact 15s elapsed (0ms remaining) -> +2
        vm.tickInspection()
        assertEquals(SolvePenalty.PLUS_TWO, vm.uiState.value.inspectionPenalty)

        nowMs = 27_500L // >17s elapsed (-2500ms remaining) -> DNF
        vm.tickInspection()
        assertEquals(SolvePenalty.DNF, vm.uiState.value.inspectionPenalty)

        vm.returnToSetup()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w915dp-h411dp-mdpi")
    fun cameraTimerScreen_rendersSetupScrambleCheckAndInspectionStatesCleanly() {
        val camRepo = FakeCameraSolveRepository()
        val solveRepo = SolveRepository(FakeTimerDao())
        val vm = CameraTimerViewModel(
            cameraSolveRepository = camRepo,
            solveRepository = solveRepo,
        )
        vm.loadInitialScramble("R U R' U'")
        vm.beginArSession(
            scrambleVerificationRequired = true,
            inspectionEnabled = true,
            voiceAlertEnabled = true,
            inspectionDurationSec = 15,
        )

        composeRule.setContent {
            val state = vm.uiState.collectAsState().value
            SwiftCubeTheme(dynamicColor = false) {
                CameraTimerScreen(
                    uiState = state,
                    viewModel = vm,
                    initialScramble = "R U R' U'",
                    appearance = CubeAppearanceConfig(),
                    timerSettings = TimerBehaviorSettings(arTimerEnabled = true),
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("ar_scramble_check_panel")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("ar_confirm_scrambled_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ar_inspection_panel")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("camera_inspection_countdown")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("camera_landscape_scramble").assertIsDisplayed()
        vm.returnToSetup()
    }

    private fun faceSnapshot(
        colors: List<CubeColor>,
        timestampMs: Long,
        confidence: Float = 0.94f,
        brightness: Float = 0.55f,
    ): ObservedFaceSnapshot = ObservedFaceSnapshot(
        stickers = colors.map {
            ClassifiedSticker(
                color = it,
                confidence = confidence,
                sampledRgb = 0xFF808080.toInt(),
                isUncertain = false,
            )
        },
        meanBrightness = brightness,
        meanConfidence = confidence,
        centroidX = 0.5f,
        centroidY = 0.5f,
        cubePresent = true,
        faceSharpness = 0.95f,
        timestampMs = timestampMs,
    )

    private class FakeTimerPreferencesRepository : com.example.timer.data.TimerPreferencesRepository {
        private val flow = MutableStateFlow(TimerBehaviorSettings())
        override val settings: Flow<TimerBehaviorSettings> = flow
        override val customPresets: Flow<List<TimerPreset>> = MutableStateFlow(emptyList())
        override suspend fun saveSettings(settings: TimerBehaviorSettings) { flow.value = settings }
        override suspend fun saveCustomPresets(presets: List<TimerPreset>) {}
        override suspend fun copyBackgroundImage(sourceUri: android.net.Uri): String? = null
        override suspend fun deleteBackgroundImage(path: String?) {}
    }

    private class FakeCameraSolveRepository : CameraSolveRepository {
        val items = mutableListOf<CameraSolveRecord>()
        private val flow = MutableStateFlow<List<CameraSolveRecord>>(emptyList())
        override val records: Flow<List<CameraSolveRecord>> = flow
        override suspend fun saveRecord(record: CameraSolveRecord) {
            items.removeAll { it.id == record.id }
            items.add(0, record)
            flow.value = items.toList()
        }
        override suspend fun deleteRecord(id: String) {
            items.removeAll { it.id == id }
            flow.value = items.toList()
        }
        override suspend fun clearAll() {
            items.clear()
            flow.value = emptyList()
        }
        override suspend fun getSnapshot(): List<CameraSolveRecord> = items.toList()
    }

    private class FakeTimerDao : TimerDao {
        private var nextSessionId = 1L
        private var nextSolveId = 1L
        private val sessions = MutableStateFlow<List<SessionEntity>>(emptyList())
        private val solves = MutableStateFlow<List<SolveEntity>>(emptyList())
        override fun observeAllSessions(): Flow<List<SessionEntity>> = sessions
        override fun observeSessionsForEvent(eventId: String): Flow<List<SessionEntity>> =
            sessions.map { list -> list.filter { it.eventId == eventId } }
        override suspend fun getAllSessionsSnapshot(): List<SessionEntity> = sessions.value
        override suspend fun getSessionById(sessionId: Long): SessionEntity? =
            sessions.value.firstOrNull { it.id == sessionId }
        override suspend fun insertSession(session: SessionEntity): Long {
            val id = nextSessionId++
            sessions.value = sessions.value + session.copy(id = id)
            return id
        }
        override suspend fun updateSession(session: SessionEntity) {
            sessions.value = sessions.value.map { if (it.id == session.id) session else it }
        }
        override suspend fun deleteSessionById(sessionId: Long) {
            sessions.value = sessions.value.filterNot { it.id == sessionId }
        }
        override fun observeSolvesForSession(sessionId: Long): Flow<List<SolveEntity>> =
            solves.map { list -> list.filter { it.sessionId == sessionId } }
        override fun observeSolvesForEvent(eventId: String): Flow<List<SolveEntity>> =
            solves.map { list -> list.filter { it.eventId == eventId } }
        override suspend fun getAllSolvesSnapshot(): List<SolveEntity> = solves.value
        override suspend fun insertSolve(solve: SolveEntity): Long {
            val id = nextSolveId++
            solves.value = solves.value + solve.copy(id = id)
            return id
        }
        override suspend fun updateSolve(solve: SolveEntity) {
            solves.value = solves.value.map { if (it.id == solve.id) solve else it }
        }
        override suspend fun getSolveById(solveId: Long): SolveEntity? =
            solves.value.firstOrNull { it.id == solveId }
        override suspend fun updatePenalty(solveId: Long, penalty: String) {
            solves.value = solves.value.map { if (it.id == solveId) it.copy(penalty = penalty) else it }
        }
        override suspend fun updateNote(solveId: Long, note: String) {
            solves.value = solves.value.map { if (it.id == solveId) it.copy(note = note) else it }
        }
        override suspend fun updateLocked(solveId: Long, isLocked: Boolean) {
            solves.value = solves.value.map { if (it.id == solveId) it.copy(isLocked = isLocked) else it }
        }
        override suspend fun deleteSolveById(solveId: Long) {
            solves.value = solves.value.filterNot { it.id == solveId }
        }
        override suspend fun deleteUnlockedSolvesByIds(solveIds: List<Long>): Int {
            val idSet = solveIds.toSet()
            val before = solves.value.size
            solves.value = solves.value.filterNot { it.id in idSet && !it.isLocked }
            return before - solves.value.size
        }
        override suspend fun clearUnlockedSolvesForSession(sessionId: Long): Int {
            val before = solves.value.size
            solves.value = solves.value.filterNot { it.sessionId == sessionId && !it.isLocked }
            return before - solves.value.size
        }
        override suspend fun countDuplicateSolve(sessionId: Long, timestampMs: Long, rawTimeMs: Long, scramble: String): Int =
            solves.value.count { it.sessionId == sessionId && it.timestampMs == timestampMs && it.rawTimeMs == rawTimeMs && it.scramble == scramble }
        override suspend fun clearDefaultForEvent(eventId: String) {
            sessions.value = sessions.value.map { if (it.eventId == eventId) it.copy(isDefault = false) else it }
        }
        override suspend fun setDefaultSession(sessionId: Long) {
            sessions.value = sessions.value.map { if (it.id == sessionId) it.copy(isDefault = true) else it }
        }
    }
}
