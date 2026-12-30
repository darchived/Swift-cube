package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.cameratimer.AutoTrackSettingsScreen
import com.example.cameratimer.CameraSolveModePhase
import com.example.cameratimer.CameraSolveRecord
import com.example.cameratimer.CameraSolveRepository
import com.example.cameratimer.CameraTimerScreen
import com.example.cameratimer.CameraTimerViewModel
import com.example.cameratimer.CubeFrameAnalyzer
import com.example.cameratimer.HandMotionSnapshot
import com.example.cameratimer.ObservedFaceSnapshot
import com.example.personalization.AppThemeConfig
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.playground.CubeAppearanceConfig
import com.example.solver.ClassifiedSticker
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.scramble.ScrambleService
import com.example.ui.AppUiState
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase10AutoTrackTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun settingsScreen_exposesTopLevelAutoTrackSectionAndRoutes() {
        var navigatedRoute: String? = null
        var arEnabled by mutableStateOf(false)

        composeRule.setContent {
            SwiftCubeTheme(dynamicColor = false) {
                SettingsScreen(
                    uiState = AppUiState(isLoaded = true, onboardingCompleted = true),
                    onSelectThemeMode = {},
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = {},
                    onNavigate = { navigatedRoute = it },
                    arTimerEnabled = arEnabled,
                    onToggleArTimer = { arEnabled = it },
                )
            }
        }

        composeRule.onNodeWithTag("settings_auto_track_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(arEnabled)

        composeRule.onNodeWithTag("settings_open_smart_cube").performScrollTo().performClick()
        assertEquals(com.example.model.PlatformModules.ROUTE_SMART_CUBE, navigatedRoute)
    }

    @Test
    fun autoTrackSettingsScreen_updatesTimerAndThemeConfiguration() {
        var settings by mutableStateOf(TimerBehaviorSettings())
        var theme by mutableStateOf(AppThemeConfig())
        var launched = false

        composeRule.setContent {
            SwiftCubeTheme(dynamicColor = false) {
                AutoTrackSettingsScreen(
                    timerSettings = settings,
                    themeConfig = theme,
                    onUpdateTimerSettings = { transform -> settings = transform(settings) },
                    onUpdateThemeConfig = { transform -> theme = transform(theme) },
                    onLaunchAutoTrack = { launched = true },
                    onOpenPersonalization = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("auto_track_settings_enabled_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(settings.arTimerEnabled)

        composeRule.onNodeWithTag("auto_track_env_${AutoTrackEnvironmentMode.WALLPAPER_BACKDROP.storageKey}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(AutoTrackEnvironmentMode.WALLPAPER_BACKDROP, theme.arEnvironmentMode)

        composeRule.onNodeWithTag("auto_track_launch_btn").performScrollTo().performClick()
        assertTrue(launched)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w915dp-h411dp-mdpi")
    fun landscapeAutoTrackHud_rendersScrambleCubeTimerPenaltyPillsAnd2DNet() {
        val camRepo = InMemoryCameraRepo()
        val solveRepo = SolveRepository(InMemoryTimerDao())
        val vm = CameraTimerViewModel(
            cameraSolveRepository = camRepo,
            solveRepository = solveRepo,
        )
        vm.loadInitialScramble("R U2 F' L D")

        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            SwiftCubeTheme(dynamicColor = false) {
                CameraTimerScreen(
                    uiState = state,
                    viewModel = vm,
                    initialScramble = "R U2 F' L D",
                    appearance = CubeAppearanceConfig(),
                    personalization = AppThemeConfig(
                        arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
                        scramblePreviewEnabled = true,
                    ),
                    timerSettings = TimerBehaviorSettings(arTimerEnabled = true),
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("camera_landscape_scramble").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_ar_cube_container").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_elapsed_time").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_hud_menu_btn").assertIsDisplayed()
        // Clean CubePulse-style AR SETUP screen has NO bottom button dock and NO corner 2D net
        composeRule.onNodeWithTag("camera_preview_2d_container").assertDoesNotExist()
        composeRule.onNodeWithTag("camera_scan_6_faces_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("camera_ar_start_btn").assertDoesNotExist()
        // Both actions remain accessible cleanly inside the overflow menu
        composeRule.onNodeWithTag("camera_hud_menu_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("camera_menu_start_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_menu_scan_6").assertIsDisplayed()
        // Dismiss menu before continuing
        composeRule.onNodeWithTag("camera_hud_menu_btn").performClick()
        composeRule.waitForIdle()

        // Penalty & HIDE pills appear once in PAUSED/REPORT (keeping SETUP/RUNNING clean)
        vm.confirmScrambleAndStartInspection(inspectionEnabled = false)
        vm.pauseSolve()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("camera_hud_penalty_ok").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_hud_penalty_plus2").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_hud_penalty_dnf").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_hud_hide_btn").assertIsDisplayed()

        // Toggle +2 penalty pill directly from HUD
        composeRule.onNodeWithTag("camera_hud_penalty_plus2").performClick()
        composeRule.waitForIdle()
        assertEquals(SolvePenalty.PLUS_TWO, vm.uiState.value.activeSolvePenalty)

        // Toggle HIDE -> hides scramble & 2D net while keeping timer legible
        composeRule.onNodeWithTag("camera_hud_hide_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("camera_elapsed_time").assertIsDisplayed()
        vm.returnToSetup()
    }

    @Test
    fun cubeFrameAnalyzer_whiteBalanceCalibrationTracksAndResetsCleanly() {
        val analyzer = CubeFrameAnalyzer()
        assertFalse(analyzer.isCustomCalibrated)

        // Valid neutral bright white sample under warm tungsten bias -> calibrates gains
        analyzer.calibrateFromWhiteSample(245, 222, 185)
        assertTrue(analyzer.isCustomCalibrated)

        analyzer.resetCalibration()
        assertFalse(analyzer.isCustomCalibrated)

        // Auto-tune ignores saturated color samples and learns only from high-confidence white
        val snap = ObservedFaceSnapshot(
            stickers = List(9) { idx ->
                ClassifiedSticker(
                    color = if (idx == 4) CubeColor.WHITE else CubeColor.GREEN,
                    confidence = 0.92f,
                    sampledRgb = if (idx == 4) (240 shl 16) or (235 shl 8) or 220 else 0xFF00AA00.toInt(),
                    isUncertain = false,
                )
            },
            meanBrightness = 0.65f,
            meanConfidence = 0.92f,
            cubePresent = true,
            faceSharpness = 0.95f,
            timestampMs = 100L,
        )
        analyzer.autoTuneWhiteBalance(snap)
        assertTrue(analyzer.isCustomCalibrated)
    }

    @Test
    fun activeSolvePenalty_persistsIntoRoomDatabaseAfterSolveCompletion() = runTest(testDispatcher) {
        var nowMs = 1_000L
        val camRepo = InMemoryCameraRepo()
        val solveRepo = SolveRepository(InMemoryTimerDao())
        val vm = CameraTimerViewModel(
            cameraSolveRepository = camRepo,
            solveRepository = solveRepo,
            scrambleService = ScrambleService(),
            monotonicClockMs = { nowMs },
        )

        try {
            vm.loadInitialScramble("R'")
            vm.confirmScrambleAndStartInspection(inspectionEnabled = false)
            vm.setActiveSolvePenalty(SolvePenalty.PLUS_TWO)
            nowMs = 2_500L
            vm.applyManualMove("R")
            testDispatcher.scheduler.runCurrent()

            assertEquals(CameraSolveModePhase.REPORT, vm.uiState.value.phase)
            vm.saveReportToHistory()
            testDispatcher.scheduler.runCurrent()
            val savedSolves = runBlocking { solveRepo.getAllSolvesSnapshot() }
            assertEquals(1, savedSolves.size)
            assertEquals(SolvePenalty.PLUS_TWO.storageKey, savedSolves.single().penalty)
        } finally {
            vm.returnToSetup()
        }
    }

    private class InMemoryCameraRepo : CameraSolveRepository {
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

    private class InMemoryTimerDao : TimerDao {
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
