package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.changelog.ChangelogCatalog
import com.example.model.ThemeMode
import com.example.personalization.AppThemeConfig
import com.example.personalization.PersonalizationTextOutlineSection
import com.example.smartcube.DiscoveredSmartCube
import com.example.smartcube.SmartCubeBleManager
import com.example.smartcube.SmartCubeBrand
import com.example.smartcube.SmartCubeConnectionState
import com.example.smartcube.SmartCubeScreen
import com.example.smartcube.SmartCubeSolvePhase
import com.example.smartcube.SmartCubeUiState
import com.example.smartcube.SmartCubeViewModel
import com.example.timer.data.BackupManager
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import com.example.timer.data.TimerPreferencesRepository
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
import com.example.timer.model.SubTierCalculator
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.model.TimerPhase
import com.example.timer.model.TimerSnapshot
import com.example.timer.scramble.ScrambleService
import com.example.timer.ui.HistoryAndStatsScreen
import com.example.timer.ui.SolveStatsDisplayFormatter
import com.example.timer.ui.TimerScreen
import com.example.timer.ui.TimerUiState
import com.example.timer.ui.TimerViewModel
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
import org.junit.Assert.assertNull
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
class StatsLockAndQuickActionsTest {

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
    fun subTierAndWcaAo5Ao12_requireThresholdsAndFollowSpeedcubingRules() {
        // Sub-X milestones: strictly under X seconds
        assertEquals("Sub-15", SubTierCalculator.labelFor(13_720L))
        assertEquals("Sub-20", SubTierCalculator.labelFor(15_320L))
        assertEquals("Sub-30", SubTierCalculator.labelFor(28_240L))
        assertEquals("Sub-1min", SubTierCalculator.labelFor(54_100L))

        // Below 10 solves: averageTenPlusMs is null ("--")
        val nineSolves = (1..9).map { idx ->
            SolveRecord(
                id = idx.toLong(),
                eventId = CubeEvent.THREE.id,
                sessionId = 1L,
                rawTimeMs = 15_320L,
                penalty = SolvePenalty.NONE,
                scramble = "R U R' U'",
                timestampMs = idx * 1_000L,
                note = "",
            )
        }
        val stats9 = StatisticsCalculator.calculate(nineSolves)
        assertNull(stats9.averageTenPlusMs)
        assertNull(stats9.subTierLabel)
        assertEquals("--", SolveStatsDisplayFormatter.formatAverageWithSub(stats9, TimePrecision.CENTISECONDS))
        assertEquals("15.32", SolveStatsDisplayFormatter.formatAo5(stats9, TimePrecision.CENTISECONDS))
        assertEquals("--", SolveStatsDisplayFormatter.formatAo12(stats9, TimePrecision.CENTISECONDS))

        // 12 solves with mixed +2 / DNF -> unlocks 10+ average & Ao12
        val twelveSolves = listOf(
            SolveRecord(12, "333", 1, 14_000, SolvePenalty.NONE, "R U", 12_000, ""),
            SolveRecord(11, "333", 1, 16_000, SolvePenalty.NONE, "R U", 11_000, ""),
            SolveRecord(10, "333", 1, 15_000, SolvePenalty.DNF, "R U", 10_000, ""), // 1 DNF dropped in Ao5 & Ao12
            SolveRecord(9, "333", 1, 13_000, SolvePenalty.PLUS_TWO, "R U", 9_000, ""), // effective 15_000
            SolveRecord(8, "333", 1, 12_000, SolvePenalty.NONE, "R U", 8_000, ""),
            SolveRecord(7, "333", 1, 15_000, SolvePenalty.NONE, "R U", 7_000, ""),
            SolveRecord(6, "333", 1, 15_500, SolvePenalty.NONE, "R U", 6_000, ""),
            SolveRecord(5, "333", 1, 16_200, SolvePenalty.NONE, "R U", 5_000, ""),
            SolveRecord(4, "333", 1, 15_800, SolvePenalty.NONE, "R U", 4_000, ""),
            SolveRecord(3, "333", 1, 14_900, SolvePenalty.NONE, "R U", 3_000, ""),
            SolveRecord(2, "333", 1, 15_100, SolvePenalty.NONE, "R U", 2_000, ""),
            SolveRecord(1, "333", 1, 15_400, SolvePenalty.NONE, "R U", 1_000, "", isLocked = true),
        )
        val stats12 = StatisticsCalculator.calculate(twelveSolves)
        assertTrue(stats12.averageTenPlusMs != null)
        assertEquals("Sub-20", stats12.subTierLabel)
        // Last 5 solves: 12_000, 15_000(+2), DNF, 16_000, 14_000 -> drop best(12_000) & worst(DNF) -> mean(14_000, 15_000, 16_000) = 15_000
        assertEquals(15_000L, stats12.currentAo5Ms)
        assertTrue(stats12.currentAo12Ms != null)

        // Two DNFs in last 5 -> Ao5 = null ("DNF")
        val twoDnfTop = twelveSolves.mapIndexed { index, record ->
            if (index == 0) record.copy(penalty = SolvePenalty.DNF) else record
        }
        val statsTwoDnf = StatisticsCalculator.calculate(twoDnfTop)
        assertNull(statsTwoDnf.currentAo5Ms)
        assertEquals("DNF", SolveStatsDisplayFormatter.formatAo5(statsTwoDnf, TimePrecision.CENTISECONDS))
    }

    @Test
    fun repository_lockedSolveIsProtectedFromSingleBulkAndClearDeletion() = runTest {
        val dao = InMemoryTimerDao()
        val repo = SolveRepository(dao)
        val sessionId = repo.ensureDefaultSessionForEvent(CubeEvent.THREE.id).id

        val lockedId = repo.saveSolve(
            eventId = CubeEvent.THREE.id,
            sessionId = sessionId,
            rawTimeMs = 3_410L,
            penalty = SolvePenalty.NONE,
            scramble = "R U R' U'",
            timestampMs = 1_000L,
            isLocked = true,
        )
        val unlockedId1 = repo.saveSolve(
            eventId = CubeEvent.THREE.id,
            sessionId = sessionId,
            rawTimeMs = 14_200L,
            penalty = SolvePenalty.NONE,
            scramble = "F R U'",
            timestampMs = 2_000L,
        )
        val unlockedId2 = repo.saveSolve(
            eventId = CubeEvent.THREE.id,
            sessionId = sessionId,
            rawTimeMs = 15_800L,
            penalty = SolvePenalty.NONE,
            scramble = "L D R'",
            timestampMs = 3_000L,
        )

        // Single delete refuses locked solve
        assertFalse(repo.deleteSolve(lockedId))
        assertTrue(dao.getSolveById(lockedId) != null)

        // Bulk delete removes only unlocked solves in selection
        val bulkDeleted = repo.deleteUnlockedSolves(setOf(lockedId, unlockedId1))
        assertEquals(1, bulkDeleted)
        assertTrue(dao.getSolveById(lockedId) != null)
        assertNull(dao.getSolveById(unlockedId1))

        // Session clear keeps locked solve
        val cleared = repo.clearUnlockedSolvesForSession(sessionId)
        assertEquals(1, cleared)
        assertTrue(dao.getSolveById(lockedId) != null)
        assertNull(dao.getSolveById(unlockedId2))

        // Unlocking lets delete succeed
        repo.updateSolveLocked(lockedId, false)
        assertTrue(repo.deleteSolve(lockedId))
        assertNull(dao.getSolveById(lockedId))
    }

    @Test
    fun historyScreen_clearRequiresTypedYes_andSelectDeleteConfirmsSelection() {
        val solves = listOf(
            SolveRecord(10L, "333", 1L, 12_340L, SolvePenalty.NONE, "R U R'", 2_000L, "", isLocked = true),
            SolveRecord(11L, "333", 1L, 15_670L, SolvePenalty.PLUS_TWO, "F U R", 1_000L, "", isLocked = false),
        )
        var clearedCalled = false
        var deletedSelection: Set<Long>? = null

        val uiState = TimerUiState(
            activeEvent = CubeEvent.THREE,
            activeSession = SessionEntity(1L, "Main", "333", 0L, true),
            solves = solves,
            stats = StatisticsCalculator.calculate(solves),
            settings = TimerBehaviorSettings(),
        )

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                HistoryAndStatsScreen(
                    uiState = uiState,
                    onAddManualSolve = { _, _, _, _ -> },
                    onUpdateSolve = { _, _, _, _, _ -> },
                    onDeleteSolve = {},
                    onBack = {},
                    onToggleLock = {},
                    onDeleteSelectedSolves = { deletedSelection = it },
                    onClearHistory = { clearedCalled = true },
                )
            }
        }
        composeRule.waitForIdle()

        // Locked badge renders
        composeRule.onNodeWithText("LOCKED").assertIsDisplayed()

        // 1. Clear requires typing "yes"
        composeRule.onNodeWithTag("history_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_clear_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("history_clear_confirm_input").performTextInput("yes")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_clear_confirm_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertTrue(clearedCalled)

        // 2. Select -> pick solves -> Delete -> "Are you sure?" -> "Yes"
        composeRule.onNodeWithTag("history_select_mode_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_solve_list").performScrollToKey(11L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_solve_row_11").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_delete_selected_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Are you sure?").assertIsDisplayed()
        composeRule.onNodeWithTag("history_delete_selected_yes").performClick()
        composeRule.waitForIdle()
        assertEquals(setOf(11L), deletedSelection)
    }

    @Test
    fun smartCubeScreen_noCubeTimer_showsQuickPenaltyBarOnlyAfterFinishAndSupportsHideToggle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var clockMs = 1_000L
        val dao = InMemoryTimerDao()
        val repo = SolveRepository(dao)
        val vm = SmartCubeViewModel(
            bleManager = SmartCubeBleManager(context),
            solveRepository = repo,
            scrambleService = ScrambleService(),
            monotonicClockMs = { clockMs },
        )
        var settingsClicks = 0

        composeRule.setContent {
            val state = vm.uiState.collectAsState().value
            SwiftCubeTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                SmartCubeScreen(
                    uiState = state,
                    viewModel = vm,
                    initialScramble = "R U R' U'",
                    inspectionEnabled = false,
                    inspectionDurationSec = 15,
                    inspectionAudioAlerts = false,
                    onBack = {},
                    onOpenSettings = { settingsClicks++ },
                )
            }
        }

        // Enter NoCube workspace — quick [+2]/[DNF]/[DELETE] MUST NOT appear before a solve finishes!
        composeRule.onNodeWithTag("smart_cube_continue_anyway_button").performClick()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithTag("smart_cube_quick_plus2").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_quick_dnf").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_quick_delete").fetchSemanticsNodes().isEmpty())

        // Settings gear next to 3 dots works
        composeRule.onNodeWithTag("smart_cube_quick_settings_button").assertIsDisplayed().performClick()
        assertEquals(1, settingsClicks)

        composeRule.onNodeWithTag("solve_summary_stats_card").assertIsDisplayed()
        composeRule.onNodeWithText("SOLVE:").assertIsDisplayed()
        composeRule.onNodeWithText("AVERAGE:").assertIsDisplayed()
        composeRule.onNodeWithText("BEST:").assertIsDisplayed()
        composeRule.onNodeWithText("AO5:").assertIsDisplayed()
        composeRule.onNodeWithText("AO12:").assertIsDisplayed()

        // Start & stop timer to finish & save -> unlocks [+2] [DNF] [DELETE]
        composeRule.onNodeWithTag("smart_cube_no_cube_timer").performClick()
        composeRule.waitForIdle()
        clockMs += 2_500L
        composeRule.onNodeWithTag("smart_cube_no_cube_timer").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_cube_quick_plus2").assertIsDisplayed().performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_cube_quick_dnf").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_quick_delete").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_cube_delete_confirm_yes").performClick()
        testDispatcher.scheduler.advanceUntilIdle()
        composeRule.waitForIdle()

        // Deleting must clear lastSavedSolveId and hide the quick penalty bar cleanly (never fall back to older solves!)
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_quick_plus2").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_quick_delete").fetchSemanticsNodes().isEmpty())

        // Hide/Unhide eye toggle -> hides extra controls/buttons, keeps scrambler + 2D preview + AVERAGE + BEST, NO 3D cube
        composeRule.onNodeWithTag("smart_cube_hide_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_inspection_toggle").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_no_cube_new_scramble").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("SOLVE:").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("AO5:").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_virtual_3d").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("smart_cube_no_cube_scrambler").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_no_cube_2d_preview").assertIsDisplayed()
        composeRule.onNodeWithText("AVERAGE:").assertIsDisplayed()
        composeRule.onNodeWithText("BEST:").assertIsDisplayed()

        // Unhide back to full controls
        composeRule.onNodeWithTag("smart_cube_hide_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_cube_inspection_toggle").assertIsDisplayed()
        composeRule.onNodeWithText("SOLVE:").assertIsDisplayed()
    }

    @Test
    fun smartCubeScreen_connectedAndHidden_keeps3dMagicCubeWithAvgBestScramblerAnd2dPreview() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = SmartCubeViewModel(
            bleManager = SmartCubeBleManager(context),
            solveRepository = SolveRepository(InMemoryTimerDao()),
            scrambleService = ScrambleService(),
        )
        val connectedState = SmartCubeUiState(
            connectionState = SmartCubeConnectionState.Connected(
                device = DiscoveredSmartCube("GAN356 i3", "AA:BB:CC:DD:EE:FF", -54, SmartCubeBrand.GAN),
                supportsGyro = true,
                batteryPercent = 90,
            ),
            scrambleText = "R U R' U' F2 L2",
            solvePhase = SmartCubeSolvePhase.SOLVED,
            elapsedMs = 9_420L,
            solves = listOf(SolveRecord(1L, "333", 1L, 9_420L, SolvePenalty.NONE, "R U R' U' F2 L2", 1_000L, "")),
            stats = StatisticsCalculator.calculate(
                listOf(SolveRecord(1L, "333", 1L, 9_420L, SolvePenalty.NONE, "R U R' U' F2 L2", 1_000L, "")),
            ),
            lastSavedSolveId = 1L,
        )

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                SmartCubeScreen(
                    uiState = connectedState,
                    viewModel = vm,
                    onBack = {},
                )
            }
        }

        // Quick bar shows when SOLVED + lastSavedSolveId matches
        composeRule.onNodeWithTag("smart_cube_connected_plus2").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_virtual_3d").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_reset_sync_button").assertIsDisplayed()

        // Toggle Hide -> 3D Magic Cube + Scrambler + 2D preview + AVERAGE & BEST remain visible; action buttons hide
        composeRule.onNodeWithTag("smart_cube_hide_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_cube_virtual_3d").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_connected_scrambler").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_cube_connected_2d_preview").assertIsDisplayed()
        composeRule.onNodeWithText("AVERAGE:").assertIsDisplayed()
        composeRule.onNodeWithText("BEST:").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("smart_cube_reset_sync_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("SOLVE:").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun timerScreen_quickBarStrictlyGatesOnSavedSolve_andHideEyeShowsOnlyCleanHud() {
        val repo = SolveRepository(InMemoryTimerDao())
        val prefs = object : TimerPreferencesRepository {
            private val settingsFlow = MutableStateFlow(TimerBehaviorSettings())
            private val presetsFlow = MutableStateFlow(emptyList<com.example.timer.model.TimerPreset>())
            override val settings: Flow<TimerBehaviorSettings> = settingsFlow
            override val customPresets: Flow<List<com.example.timer.model.TimerPreset>> = presetsFlow
            override suspend fun saveSettings(settings: TimerBehaviorSettings) {
                settingsFlow.value = settings
            }
            override suspend fun saveCustomPresets(presets: List<com.example.timer.model.TimerPreset>) {
                presetsFlow.value = presets
            }
            override suspend fun copyBackgroundImage(sourceUri: android.net.Uri): String? = null
            override suspend fun deleteBackgroundImage(path: String?) = Unit
        }
        val scramble = ScrambleService()
        val vm = TimerViewModel(
            solveRepository = repo,
            timerPreferencesRepository = prefs,
            scrambleService = scramble,
            backupManager = BackupManager(repo),
        )
        val existingSolve = SolveRecord(7L, "333", 1L, 11_120L, SolvePenalty.NONE, "R U R'", 1_000L, "")
        var timerUiState by mutableStateOf(
            TimerUiState(
                activeEvent = CubeEvent.THREE,
                activeSession = SessionEntity(1L, "Main", "333", 0L, true),
                solves = listOf(existingSolve),
                stats = StatisticsCalculator.calculate(listOf(existingSolve)),
                snapshot = TimerSnapshot(phase = TimerPhase.IDLE),
                scrambleHistory = listOf("R U R' U' L2 D2"),
                scrambleIndex = 0,
                lastSavedSolveId = null,
            ),
        )
        var settingsClicks = 0

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                TimerScreen(
                    uiState = timerUiState,
                    viewModel = vm,
                    onOpenHistory = {},
                    onOpenCustomize = {},
                    onOpenSettings = { settingsClicks++ },
                    onFullscreenChanged = {},
                )
            }
        }

        // Initially lastSavedSolveId == null -> [+2] [DNF] [DELETE] MUST NOT show even with solves in history!
        assertTrue(composeRule.onAllNodesWithTag("timer_quick_plus2").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("timer_quick_settings_button").assertIsDisplayed().performClick()
        assertEquals(1, settingsClicks)

        // When a solve just finished saving (IDLE + lastSavedSolveId != null) -> bar appears
        timerUiState = timerUiState.copy(lastSavedSolveId = 7L, snapshot = TimerSnapshot(phase = TimerPhase.IDLE, elapsedMs = 11_120L))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timer_quick_plus2").assertIsDisplayed()
        composeRule.onNodeWithTag("timer_quick_dnf").assertIsDisplayed()
        composeRule.onNodeWithTag("timer_quick_delete").assertIsDisplayed()

        // During inspection -> bar hides
        timerUiState = timerUiState.copy(snapshot = TimerSnapshot(phase = TimerPhase.INSPECTION))
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("timer_quick_plus2").fetchSemanticsNodes().isEmpty())

        // Back to IDLE and test Eye Hide/Unhide toggle
        timerUiState = timerUiState.copy(snapshot = TimerSnapshot(phase = TimerPhase.IDLE), lastSavedSolveId = null)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timer_hide_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithTag("timer_event_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("timer_new_scramble_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("AO5:").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("timer_scramble_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("timer_preview_panel").assertIsDisplayed()
        composeRule.onNodeWithText("AVERAGE:").assertIsDisplayed()
        composeRule.onNodeWithText("BEST:").assertIsDisplayed()

        // Unhide back
        composeRule.onNodeWithTag("timer_hide_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timer_event_button").assertIsDisplayed()
    }

    @Test
    fun textStrokeConfig_defaultsBlackEnabled_roundTripsJson_andControlsToggleAndColorWheel() {
        val def = AppThemeConfig()
        assertTrue(def.textStrokeEnabled)
        assertEquals(0xFF000000L, def.textStrokeColorHex)
        assertEquals(2.0f, def.textStrokeWidthDp, 0.001f)

        val custom = def.copy(
            textStrokeEnabled = false,
            textStrokeColorHex = 0xFF22D3EEL,
            textStrokeWidthDp = 3.5f,
        )
        val parsed = AppThemeConfig.fromJson(custom.toJson())
        assertFalse(parsed.textStrokeEnabled)
        assertEquals(0xFF22D3EEL, parsed.textStrokeColorHex)
        assertEquals(3.5f, parsed.textStrokeWidthDp, 0.001f)

        var currentCfg by mutableStateOf(AppThemeConfig())
        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.DARK, dynamicColor = false, appThemeConfig = currentCfg) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    PersonalizationTextOutlineSection(
                        cfg = currentCfg,
                        onUpdatePreview = { transform -> currentCfg = transform(currentCfg) },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("text_stroke_enabled_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("text_stroke_width_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("text_stroke_color_wheel").assertIsDisplayed()

        // Selecting preset color updates textStrokeColorHex
        composeRule.onNodeWithTag("text_stroke_preset_cyan").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0xFF22D3EEL, currentCfg.textStrokeColorHex)

        // Turning stroke OFF hides wheel and slider cleanly
        composeRule.onNodeWithTag("text_stroke_enabled_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(currentCfg.textStrokeEnabled)
        assertTrue(composeRule.onAllNodesWithTag("text_stroke_color_wheel").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun quickPenaltyBar_usesCompactTrashIconWithoutDeleteWord_andAutoDismissesDeleteBannerIn500ms() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var clockMs = 1_000L
        val dao = InMemoryTimerDao()
        val repo = SolveRepository(dao)
        val vm = SmartCubeViewModel(
            bleManager = SmartCubeBleManager(context),
            solveRepository = repo,
            scrambleService = ScrambleService(),
            monotonicClockMs = { clockMs },
        )

        composeRule.setContent {
            val state = vm.uiState.collectAsState().value
            SwiftCubeTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                SmartCubeScreen(
                    uiState = state,
                    viewModel = vm,
                    initialScramble = "R U R' U'",
                    inspectionEnabled = false,
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("smart_cube_continue_anyway_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("smart_cube_no_cube_timer").performClick()
        composeRule.waitForIdle()
        clockMs += 1_500L
        composeRule.onNodeWithTag("smart_cube_no_cube_timer").performClick()
        testDispatcher.scheduler.advanceTimeBy(100L)
        testDispatcher.scheduler.runCurrent()
        composeRule.waitForIdle()

        // Compact trashcan icon button is shown WITHOUT a "DELETE" text label
        composeRule.onNodeWithTag("smart_cube_quick_delete").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("DELETE").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("smart_cube_quick_delete").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_cube_delete_confirm_yes").performClick()
        testDispatcher.scheduler.advanceTimeBy(100L)
        testDispatcher.scheduler.runCurrent()

        assertEquals("Solve deleted.", vm.uiState.value.statusNote)

        // Advance past 500ms auto-dismiss window -> disappears cleanly
        testDispatcher.scheduler.advanceTimeBy(500L)
        testDispatcher.scheduler.runCurrent()
        assertNull(vm.uiState.value.statusNote)

        // Changelog V1.0.1 entry checks
        val v101 = ChangelogCatalog.releases.first { it.version == "Version 1.0.1" }
        assertEquals("Version 1.0.1", v101.version)
        assertEquals("First update", v101.subtitle)
        assertTrue(v101.description.startsWith("Desc:"))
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
