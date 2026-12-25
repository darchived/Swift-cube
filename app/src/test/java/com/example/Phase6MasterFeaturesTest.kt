package com.example

import android.view.KeyEvent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import com.example.externaltimer.ExternalInputDebouncer
import com.example.externaltimer.ExternalTimerCompatibility
import com.example.externaltimer.ExternalTimerInputMapping
import com.example.externaltimer.ExternalTimerSignal
import com.example.externaltimer.ExternalTimerSupportTier
import com.example.externaltimer.GanTimerPacketParser
import com.example.externaltimer.GanTimerState
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.MethodBookCatalog
import com.example.timer.cube.CubeState
import com.example.timer.engine.TimeSource
import com.example.timer.engine.TimerEngine
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerDashboardPanel
import com.example.timer.model.TimerLayoutPreset
import com.example.timer.model.TimerPhase
import com.example.timer.model.TimerSnapshot
import com.example.timer.model.TimerStyleConfig
import com.example.timer.ui.TimerVisualPreviewSurface
import com.example.ui.theme.SwiftCubeTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeClock(var nanos: Long = 1_000_000_000L) : TimeSource {
    override fun elapsedNanos(): Long = nanos
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6MasterFeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun timerTouchIsolation_previewToggleAndPanelsNeverStartInspection() {
        var pressDownCount = 0
        var pressUpCount = 0
        var previewModeChanges = 0

        val style = TimerStyleConfig().withLayoutPreset(TimerLayoutPreset.DETAILED_DASHBOARD)
        val solves = listOf(
            SolveRecord(1, "333", 1, 14_250L, SolvePenalty.NONE, "R U R' U'", 1L, ""),
            SolveRecord(2, "333", 1, 15_800L, SolvePenalty.NONE, "F R U R'", 2L, ""),
        )
        val stats = StatisticsCalculator.calculate(solves)

        composeTestRule.setContent {
            SwiftCubeTheme {
                TimerVisualPreviewSurface(
                    style = style,
                    precision = TimePrecision.CENTISECONDS,
                    snapshot = TimerSnapshot(phase = TimerPhase.IDLE),
                    eventLabel = "3×3",
                    sessionName = "Main",
                    scrambleText = "R U R' U' F2 D L2 B2",
                    stats = stats,
                    recentLabels = listOf("14.25", "15.80"),
                    activeEvent = CubeEvent.THREE,
                    onPreviewModeChanged = { previewModeChanges++ },
                    onTimerPressDown = { pressDownCount++ },
                    onTimerPressUp = { pressUpCount++ },
                )
            }
        }

        // Tapping preview 2D toggle, scramble panel, stats panel, recent solves, goals, and chart MUST NOT fire timer press
        composeTestRule.onNodeWithTag("preview_mode_2d").performClick()
        composeTestRule.onNodeWithTag("timer_scramble_panel").performClick()
        composeTestRule.onNodeWithTag("timer_stats_panel").performClick()
        composeTestRule.onNodeWithTag("timer_recent_solves_panel").performClick()
        assertEquals(1, previewModeChanges)
        assertEquals("Unrelated controls must never trigger timer press down", 0, pressDownCount)
        assertEquals("Unrelated controls must never trigger timer press up", 0, pressUpCount)

        // Tapping the dedicated timer digits surface MUST trigger press down & up
        composeTestRule.onNodeWithTag("timer_touch_surface").performTouchInput { click() }
        assertEquals(1, pressDownCount)
        assertEquals(1, pressUpCount)
    }

    @Test
    fun timerStyleConfig_dashboardCustomizationRoundTripsJsonAndPreservesDefaults() {
        val customOrder = listOf(
            TimerDashboardPanel.SCRAMBLE,
            TimerDashboardPanel.TIMER,
            TimerDashboardPanel.GOALS,
            TimerDashboardPanel.CHART,
            TimerDashboardPanel.STATS,
            TimerDashboardPanel.PREVIEW,
            TimerDashboardPanel.SESSION_BAR,
            TimerDashboardPanel.RECENT_SOLVES,
        )
        val original = TimerStyleConfig(
            layoutPreset = TimerLayoutPreset.CUSTOM,
            panelCornerRadiusDp = 14f,
            panelSpacingDp = 12f,
            borderWidthDp = 1.5f,
            toolbarOutlined = true,
            panelOrder = customOrder,
            hiddenPanels = setOf(TimerDashboardPanel.RECENT_SOLVES, TimerDashboardPanel.TIMER), // TIMER must never be hidden
            showGoalsPanel = true,
            showMiniChartPanel = true,
            showDistributionPanel = true,
            sessionGoalTargetCount = 25,
            sessionGoalTargetMs = 15_000L,
        )
        val restored = TimerStyleConfig.fromJson(JSONObject(original.toJson().toString()))
        assertEquals(TimerLayoutPreset.CUSTOM, restored.layoutPreset)
        assertEquals(14f, restored.panelCornerRadiusDp, 0.01f)
        assertEquals(12f, restored.panelSpacingDp, 0.01f)
        assertTrue(restored.toolbarOutlined)
        assertEquals(customOrder, restored.panelOrder)
        assertTrue(TimerDashboardPanel.RECENT_SOLVES in restored.hiddenPanels)
        assertFalse("Timer panel must always remain visible", TimerDashboardPanel.TIMER in restored.hiddenPanels)
        assertTrue(restored.isPanelVisible(TimerDashboardPanel.TIMER))
        assertTrue(restored.showGoalsPanel)
        assertTrue(restored.showMiniChartPanel)
        assertTrue(restored.showDistributionPanel)
        assertEquals(25, restored.sessionGoalTargetCount)
        assertEquals(15_000L, restored.sessionGoalTargetMs)

        // Legacy JSON missing new fields deserializes cleanly with defaults
        val legacyRestored = TimerStyleConfig.fromJson(JSONObject("""{"timerFontSizeSp":72}"""))
        assertEquals(72f, legacyRestored.timerFontSizeSp, 0.01f)
        assertEquals(TimerLayoutPreset.CLASSIC, legacyRestored.layoutPreset)
        assertEquals(TimerDashboardPanel.defaultOrder, legacyRestored.panelOrder)
    }

    @Test
    fun externalTimer_ganPacketParserDecodesStatesAndRejectsMalformedPayloads() {
        // Framed GAN packet: [0xFE, len=6, seq=0, state=STOPPED(4), min=0, sec=12, msLo=0x58, msHi=0x02] -> 600ms => 12600ms
        val stoppedFrame = byteArrayOf(0xFE.toByte(), 6, 0, 0x04, 0, 12, 0x58, 0x02)
        val parsed = GanTimerPacketParser.parseNotifyPayload(stoppedFrame)
        assertNotNull(parsed)
        assertEquals(GanTimerState.STOPPED, parsed!!.state)
        assertEquals(12_600L, parsed.timeMs)

        // Compact single-byte state packet
        val handsOn = GanTimerPacketParser.parseNotifyPayload(byteArrayOf(0x06))
        assertEquals(GanTimerState.HANDS_ON, handsOn?.state)
        assertNull(handsOn?.timeMs)

        // Stored time payload (1 min 05.432 sec = 65432ms; 432 = 0x01B0)
        val stored = GanTimerPacketParser.parseStoredTimePayload(byteArrayOf(1, 5, 0xB0.toByte(), 0x01))
        assertEquals(65_432L, stored?.timeMs)

        // Malformed / truncated / invalid payloads rejected safely
        assertNull(GanTimerPacketParser.parseNotifyPayload(null))
        assertNull(GanTimerPacketParser.parseNotifyPayload(byteArrayOf()))
        assertNull(GanTimerPacketParser.parseNotifyPayload(byteArrayOf(0xFE.toByte(), 6, 0)))
        assertNull(GanTimerPacketParser.parseNotifyPayload(byteArrayOf(0x7F))) // unknown state
        assertNull(GanTimerPacketParser.parseStoredTimePayload(byteArrayOf(0, 65, 0, 0))) // seconds >= 60
        assertNull(GanTimerPacketParser.parseStoredTimePayload(byteArrayOf(0, 10, 0xE8.toByte(), 0x03))) // ms = 1000
    }

    @Test
    fun externalTimer_debouncerAndCompatibilityHonestyAndSafeRemoteStop() {
        var nowMs = 1_000L
        val debouncer = ExternalInputDebouncer(clockMs = { nowMs })
        assertTrue(debouncer.shouldAccept(KeyEvent.KEYCODE_SPACE, 120L))
        nowMs += 40L
        assertFalse("Bounce within 120ms must be rejected", debouncer.shouldAccept(KeyEvent.KEYCODE_SPACE, 120L))
        nowMs += 100L
        assertTrue("Event after debounce window must be accepted", debouncer.shouldAccept(KeyEvent.KEYCODE_SPACE, 120L))

        val mapping = ExternalTimerInputMapping()
        assertEquals(ExternalTimerInputMapping.keyCodeLabel(KeyEvent.KEYCODE_SPACE), "Spacebar")
        assertNotNull(mapping.actionForKeyCode(KeyEvent.KEYCODE_SPACE))

        val qiyi = ExternalTimerCompatibility.specs.first { it.id == "qiyi_smart_timer" }
        assertEquals(ExternalTimerSupportTier.LIMITED_UNVERIFIED, qiyi.supportTier)
        val gan = ExternalTimerCompatibility.specs.first { it.id == "gan_smart_timer" }
        assertEquals(ExternalTimerSupportTier.SUPPORTED, gan.supportTier)

        // Remote BLE start/stop preserves exact hardware-reported time
        val clock = FakeClock(1_000_000_000L)
        val engine = TimerEngine(clock)
        engine.syncContext("333", "R U R'")
        engine.startRemoteRun()
        assertEquals(TimerPhase.RUNNING, engine.snapshot.value.phase)
        clock.nanos += 9_500_000_000L
        val completed = engine.stopRemoteRun(reportedTimeMs = 9_432L)
        assertNotNull(completed)
        assertEquals(9_432L, completed!!.rawTimeMs)
        assertEquals(TimerPhase.STOPPED, engine.snapshot.value.phase)
    }

    @Test
    fun methodBook_daisyCrossAndAdvCfopCrossStartUnsolvedAndVerifyExactGoal() {
        val daisy = MethodBookCatalog.lessons.first { it.id == "beg_daisy_cross" }
        val daisyStart = MethodBookCatalog.initialState(daisy.cubeSize, daisy.demoSetupNotation)
        assertTrue("Daisy start must be valid", daisyStart.validate().isValid)
        assertFalse("Daisy start must NOT be solved", daisyStart.isSolved())
        assertFalse("Daisy start must NOT already satisfy DAISY_SOLVED", CubeGoalEvaluator.evaluate(daisyStart, ChallengeObjective.DAISY_SOLVED).isSatisfied)
        val daisyEnd = daisyStart.copy().apply {
            daisy.demoAlgorithm.split(" ").filter { it.isNotBlank() }.forEach { applyMove(it) }
        }
        assertTrue("Daisy demoAlgorithm must reach DAISY_SOLVED", CubeGoalEvaluator.evaluate(daisyEnd, ChallengeObjective.DAISY_SOLVED).isSatisfied)
        assertEquals(daisy.demoAlgorithm.split(" ").filter { it.isNotBlank() }, daisy.demoSteps.map { it.moveToken })

        val advCross = MethodBookCatalog.lessons.first { it.id == "adv_cfop_01_cross" }
        val advStart = MethodBookCatalog.initialState(advCross.cubeSize, advCross.demoSetupNotation)
        assertTrue(advStart.validate().isValid)
        assertFalse(advStart.isSolved())
        assertFalse(CubeGoalEvaluator.evaluate(advStart, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied)
        val advEnd = advStart.copy().apply {
            advCross.demoAlgorithm.split(" ").filter { it.isNotBlank() }.forEach { applyMove(it) }
        }
        assertTrue(CubeGoalEvaluator.evaluate(advEnd, ChallengeObjective.BOTTOM_CROSS_SOLVED).isSatisfied)
        assertEquals(advCross.demoAlgorithm.split(" ").filter { it.isNotBlank() }, advCross.demoSteps.map { it.moveToken })
    }
}
