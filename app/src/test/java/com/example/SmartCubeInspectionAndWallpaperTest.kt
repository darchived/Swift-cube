package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AppFlowState
import com.example.model.PlatformModules
import com.example.model.ThemeMode
import com.example.personalization.AppBackgroundType
import com.example.personalization.AppThemeConfig
import com.example.personalization.WallpaperId
import com.example.smartcube.SmartCubeBleManager
import com.example.smartcube.SmartCubeScreen
import com.example.smartcube.SmartCubeViewModel
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import com.example.timer.model.SolvePenalty
import com.example.timer.scramble.ScrambleService
import com.example.ui.AppUiState
import com.example.ui.navigation.SwiftCubeAppShell
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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
@Config(sdk = [34])
class SmartCubeInspectionAndWallpaperTest {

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
    fun noCubeMode_wcaInspectionLifecycle_tracksWarningsPlusTwoDnfAndReset() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var clockMs = 1_000L
        val vm = SmartCubeViewModel(
            bleManager = SmartCubeBleManager(context),
            solveRepository = SolveRepository(InMemoryTimerDao()),
            scrambleService = ScrambleService(),
            monotonicClockMs = { clockMs },
        )
        vm.enterNoCubeMode()
        assertTrue(vm.uiState.value.inspectionEnabled)
        assertFalse(vm.uiState.value.noCubeInspectionActive)

        // 1. First tap starts 15s WCA inspection
        vm.onNoCubeTimerTap()
        assertTrue(vm.uiState.value.noCubeInspectionActive)
        assertEquals(15, vm.uiState.value.noCubeInspectionRemainingSec)
        assertEquals(SolvePenalty.NONE, vm.uiState.value.noCubeInspectionPenalty)

        // 2. 8.5s elapsed -> first warning level (remaining = 7s)
        clockMs += 8_500L
        vm.tickInspectionsForTest()
        assertEquals(7, vm.uiState.value.noCubeInspectionRemainingSec)
        assertEquals(1, vm.uiState.value.noCubeInspectionWarningLevel)
        assertEquals(SolvePenalty.NONE, vm.uiState.value.noCubeInspectionPenalty)

        // 3. 15.5s elapsed -> +2 penalty
        clockMs += 7_000L
        vm.tickInspectionsForTest()
        assertEquals(3, vm.uiState.value.noCubeInspectionWarningLevel)
        assertEquals(SolvePenalty.PLUS_TWO, vm.uiState.value.noCubeInspectionPenalty)

        // 4. Tap during inspection starts solve carrying +2 penalty
        vm.onNoCubeTimerTap()
        assertFalse(vm.uiState.value.noCubeInspectionActive)
        assertTrue(vm.uiState.value.noCubeTimerRunning)
        assertEquals(SolvePenalty.PLUS_TWO, vm.uiState.value.noCubeLastPenalty)

        // 5. Stop after 3.25s
        clockMs += 3_250L
        vm.onNoCubeTimerTap()
        assertFalse(vm.uiState.value.noCubeTimerRunning)
        assertEquals(3_250L, vm.uiState.value.noCubeElapsedMs)
        assertEquals(SolvePenalty.PLUS_TWO, vm.uiState.value.noCubeLastPenalty)

        // 6. Reset clears elapsed and penalty
        vm.resetNoCubeTimer()
        assertEquals(0L, vm.uiState.value.noCubeElapsedMs)
        assertEquals(SolvePenalty.NONE, vm.uiState.value.noCubeLastPenalty)

        // 7. Cancel inspection aborts cleanly without starting timer
        vm.onNoCubeTimerTap()
        assertTrue(vm.uiState.value.noCubeInspectionActive)
        vm.cancelNoCubeInspection()
        assertFalse(vm.uiState.value.noCubeInspectionActive)
        assertFalse(vm.uiState.value.noCubeTimerRunning)

        // 8. Turning inspection off starts timer directly on tap
        vm.setInspectionEnabled(false)
        vm.onNoCubeTimerTap()
        assertFalse(vm.uiState.value.noCubeInspectionActive)
        assertTrue(vm.uiState.value.noCubeTimerRunning)
        vm.resetNoCubeTimer()
    }

    @Test
    fun smartCubeScreen_noCubeWorkspace_surfacesInspectionToggleAndCountdown_andHides3dCube() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = SmartCubeViewModel(
            bleManager = SmartCubeBleManager(context),
            solveRepository = SolveRepository(InMemoryTimerDao()),
            scrambleService = ScrambleService(),
        )
        val wallpaperAndCustomUi = AppThemeConfig(
            useDefaultPalette = false,
            primaryColorHex = 0xFF7C3AED,
            backgroundType = AppBackgroundType.IMAGE,
            selectedWallpaperId = WallpaperId.DEEP_BLUE.storageKey,
        )

        composeRule.setContent {
            val state = vm.uiState.collectAsState().value
            SwiftCubeTheme(
                themeMode = ThemeMode.DARK,
                dynamicColor = false,
                appThemeConfig = wallpaperAndCustomUi,
            ) {
                SmartCubeScreen(
                    uiState = state,
                    viewModel = vm,
                    initialScramble = "R U R' U'",
                    inspectionEnabled = true,
                    inspectionDurationSec = 15,
                    inspectionAudioAlerts = false,
                    onBack = {},
                )
            }
        }

        // Continue anyway -> enters NoCubeTimerWorkspace (no 3D virtual cube)
        composeRule.onNodeWithTag("smart_cube_continue_anyway_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_cube_no_cube_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_inspection_toggle").assertIsDisplayed()
        composeRule.onNodeWithText("Inspection: 15s").assertIsDisplayed()
        composeRule.onNodeWithText("Tap to inspect (15s)").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_virtual_3d").fetchSemanticsNodes().isEmpty())

        // Tap timer surface -> enters WCA 15s inspection countdown
        composeRule.onNodeWithTag("smart_cube_no_cube_timer").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("15").assertIsDisplayed()
        composeRule.onNodeWithText("Inspecting · Tap timer to start solve").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_cancel_inspection_button").assertIsDisplayed()
    }

    @Test
    fun swiftCubeAppShell_smartCubeRouteDoesNotSuppressWallpaper() {
        val navEvents = mutableListOf<Boolean>()
        lateinit var navController: androidx.navigation.NavHostController

        composeRule.setContent {
            navController = androidx.navigation.compose.rememberNavController()
            SwiftCubeTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                SwiftCubeAppShell(
                    uiState = AppUiState(flowState = AppFlowState.Guest),
                    onSelectThemeMode = {},
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = {},
                    onImmersiveArChanged = { navEvents.add(it) },
                    navController = navController,
                )
            }
        }

        composeRule.runOnUiThread {
            navController.navigate(PlatformModules.ROUTE_SMART_CUBE)
        }
        composeRule.waitForIdle()

        // Wallpaper overlay host must NEVER be suppressed on Smart Cube AR.
        assertFalse(navEvents.any { it })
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
