package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.timer.data.BackupManager
import com.example.timer.data.SolveRepository
import com.example.timer.data.SwiftCubeDatabase
import com.example.timer.engine.TimeSource
import com.example.timer.engine.TimerEngine
import com.example.timer.model.BuiltInTimerPresets
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.StartMode
import com.example.timer.model.StatisticsCalculator
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerBackgroundType
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.model.TimerFontId
import com.example.timer.model.TimerPhase
import com.example.timer.model.TimerPreset
import com.example.timer.model.TimerStyleConfig
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
import com.example.timer.scramble.TnoodleSecureRandomProvider
import java.security.SecureRandom
import com.example.timer.ui.TimerCustomizationScreen
import com.example.timer.ui.TimerUiState
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeTimeSource(var nowNanos: Long = 1_000_000_000L) : TimeSource {
    override fun elapsedNanos(): Long = nowNanos
    fun advanceMs(ms: Long) {
        nowNanos += ms * 1_000_000L
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubePhase2Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: SwiftCubeDatabase
    private lateinit var repo: SolveRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = SolveRepository(db.timerDao())
        backupManager = BackupManager(repo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ---- TimerEngine ----

    @Test
    fun timerEngine_holdToStartAccurateElapsedTimeAndStop() {
        val clock = FakeTimeSource()
        val engine = TimerEngine(clock).apply {
            inspectionEnabled = false
            holdDelayMs = 300L
            startMode = StartMode.HOLD_TO_START
        }
        engine.syncContext("333", "R U R' U'")

        // Early release cancels back to IDLE
        assertNull(engine.onPressDown())
        assertEquals(TimerPhase.READY, engine.snapshot.value.phase)
        clock.advanceMs(150L)
        engine.tick()
        assertFalse(engine.snapshot.value.isHoldSatisfied)
        engine.onPressUp()
        assertEquals(TimerPhase.IDLE, engine.snapshot.value.phase)

        // Full hold starts running
        assertNull(engine.onPressDown())
        clock.advanceMs(350L)
        engine.tick()
        assertTrue(engine.snapshot.value.isHoldSatisfied)
        engine.onPressUp()
        assertEquals(TimerPhase.RUNNING, engine.snapshot.value.phase)

        // Rapid stop within 100ms debounce is ignored
        clock.advanceMs(50L)
        assertNull(engine.onPressDown())
        assertEquals(TimerPhase.RUNNING, engine.snapshot.value.phase)

        // True elapsed stop after 12.345s
        clock.advanceMs(12_295L)
        engine.tick()
        assertEquals(12_345L, engine.snapshot.value.elapsedMs)
        val completed = engine.onPressDown()
        assertNotNull(completed)
        assertEquals(12_345L, completed!!.rawTimeMs)
        assertEquals(SolvePenalty.NONE, completed.penalty)
        assertEquals("R U R' U'", completed.scramble)
        assertEquals(TimerPhase.STOPPED, engine.snapshot.value.phase)
        engine.onPressUp()

        // Double-tap guard inside 250ms post-stop lockout
        clock.advanceMs(100L)
        assertNull(engine.onPressDown())
        assertEquals(TimerPhase.STOPPED, engine.snapshot.value.phase)
    }

    @Test
    fun timerEngine_inspectionPenaltiesPlusTwoAndDnf() {
        val clock = FakeTimeSource()
        val engine = TimerEngine(clock).apply {
            inspectionEnabled = true
            inspectionDurationSec = 15
            startMode = StartMode.TAP_TO_START
        }

        // First press enters INSPECTION
        engine.onPressDown()
        engine.onPressUp()
        assertEquals(TimerPhase.INSPECTION, engine.snapshot.value.phase)

        // 8s alert level 1
        clock.advanceMs(8_500L)
        engine.tick()
        assertEquals(1, engine.snapshot.value.inspectionWarningLevel)
        assertEquals(SolvePenalty.NONE, engine.snapshot.value.inspectionPenalty)

        // 15.5s -> +2 penalty
        clock.advanceMs(7_000L)
        engine.tick()
        assertEquals(SolvePenalty.PLUS_TWO, engine.snapshot.value.inspectionPenalty)

        // Start & stop preserves +2 separately from raw time
        engine.onPressDown()
        engine.onPressUp()
        assertEquals(TimerPhase.RUNNING, engine.snapshot.value.phase)
        clock.advanceMs(9_000L)
        val res = engine.onPressDown()
        assertNotNull(res)
        assertEquals(9_000L, res!!.rawTimeMs)
        assertEquals(SolvePenalty.PLUS_TWO, res.penalty)
        engine.onPressUp()
        engine.finishSaving()

        // Next inspection >= 17s -> DNF
        clock.advanceMs(500L)
        engine.onPressDown()
        engine.onPressUp()
        clock.advanceMs(17_500L)
        engine.tick()
        assertEquals(SolvePenalty.DNF, engine.snapshot.value.inspectionPenalty)
    }

    @Test
    fun timerEngine_lifecyclePauseRevertsReadyButPreservesRunning() {
        val clock = FakeTimeSource()
        val engine = TimerEngine(clock).apply {
            inspectionEnabled = false
            holdDelayMs = 300L
        }

        engine.onPressDown()
        assertEquals(TimerPhase.READY, engine.snapshot.value.phase)
        engine.onLifecyclePause()
        assertEquals(TimerPhase.IDLE, engine.snapshot.value.phase)

        engine.onPressDown()
        clock.advanceMs(320L)
        engine.onPressUp()
        assertEquals(TimerPhase.RUNNING, engine.snapshot.value.phase)
        clock.advanceMs(5_000L)
        engine.onLifecyclePause()
        clock.advanceMs(3_000L)
        engine.tick()
        assertEquals(TimerPhase.RUNNING, engine.snapshot.value.phase)
        assertEquals(8_000L, engine.snapshot.value.elapsedMs)
    }

    // ---- TimeFormatter ----

    @Test
    fun timeFormatter_formatsAndParsesAccurately() {
        assertEquals("12.34", TimeFormatter.format(12_345L, TimePrecision.CENTISECONDS))
        assertEquals("12.345", TimeFormatter.format(12_345L, TimePrecision.MILLISECONDS))
        assertEquals("12.3", TimeFormatter.format(12_345L, TimePrecision.TENTHS))
        assertEquals("14.34+", TimeFormatter.format(12_345L, TimePrecision.CENTISECONDS, SolvePenalty.PLUS_TWO))
        assertEquals("DNF", TimeFormatter.format(12_345L, TimePrecision.CENTISECONDS, SolvePenalty.DNF))
        assertEquals("01:05.20", TimeFormatter.format(65_200L, TimePrecision.CENTISECONDS))

        assertEquals(12_340L, TimeFormatter.parseManualTimeToMs("12.34"))
        assertEquals(65_200L, TimeFormatter.parseManualTimeToMs("1:05.20"))
        assertNull(TimeFormatter.parseManualTimeToMs("-5.0"))
        assertNull(TimeFormatter.parseManualTimeToMs("1:70.0"))
        assertNull(TimeFormatter.parseManualTimeToMs("abc"))
    }

    // ---- StatisticsCalculator ----

    @Test
    fun statisticsCalculator_handlesMo3Ao5Ao12PlusTwoAndDnfRules() {
        fun solve(id: Long, ms: Long, penalty: SolvePenalty = SolvePenalty.NONE) = SolveRecord(
            id = id,
            eventId = "333",
            sessionId = 1L,
            rawTimeMs = ms,
            penalty = penalty,
            scramble = "R U",
            timestampMs = id * 1000L,
            note = "",
        )

        // Newest first: [12s, 10s +2 (12s), 15s, 8s, 20s DNF]
        // Chronological: 20s DNF, 8s, 15s, 12s, 12s -> drop 8s (best) & DNF (worst) -> avg(12, 12, 15) = 13s
        val fiveSolves = listOf(
            solve(5, 12_000L),
            solve(4, 10_000L, SolvePenalty.PLUS_TWO),
            solve(3, 15_000L),
            solve(2, 8_000L),
            solve(1, 20_000L, SolvePenalty.DNF),
        )
        val stats5 = StatisticsCalculator.calculate(fiveSolves)
        assertEquals(5, stats5.totalCount)
        assertEquals(4, stats5.validCount)
        assertEquals(1, stats5.plusTwoCount)
        assertEquals(1, stats5.dnfCount)
        assertEquals(8_000L, stats5.bestSingleMs)
        assertEquals(13_000L, stats5.currentAo5Ms)
        assertEquals(13_000L, stats5.bestAo5Ms)
        assertEquals(13_000L, stats5.meanOf3Ms) // (12 + 12 + 15) / 3
        assertNull(stats5.currentAo12Ms)

        // 2 DNFs in Ao5 -> Ao5 = DNF (null)
        val twoDnfs = listOf(
            solve(5, 10_000L, SolvePenalty.DNF),
            solve(4, 11_000L, SolvePenalty.DNF),
            solve(3, 12_000L),
            solve(2, 13_000L),
            solve(1, 14_000L),
        )
        assertNull(StatisticsCalculator.calculate(twoDnfs).currentAo5Ms)
    }

    // ---- Room SolveRepository & BackupManager ----

    @Test
    fun roomAndBackup_preserveRawTimeSeparateSessionsAndSkipDuplicates() = runTest {
        val s3 = repo.ensureDefaultSessionForEvent("333")
        val s2 = repo.ensureDefaultSessionForEvent("222")
        val alt3 = repo.createSession("Practice", "333")

        repo.saveSolve("333", s3.id, 11_500L, SolvePenalty.PLUS_TWO, "R U R'", "smooth", timestampMs = 100_000L)
        repo.saveSolve("333", alt3.id, 15_000L, SolvePenalty.NONE, "F R U", "", timestampMs = 200_000L)
        repo.saveSolve("222", s2.id, 4_200L, SolvePenalty.NONE, "R U2 F'", "", timestampMs = 300_000L)

        // Event & session separation
        assertEquals(1, repo.solvesForSession(s3.id).first().size)
        assertEquals(1, repo.solvesForSession(alt3.id).first().size)
        assertEquals(1, repo.solvesForSession(s2.id).first().size)
        assertEquals(11_500L, repo.solvesForSession(s3.id).first().first().rawTimeMs)
        assertEquals(SolvePenalty.PLUS_TWO, repo.solvesForSession(s3.id).first().first().penalty)

        // Cannot delete last session for an event
        assertFalse(repo.deleteSession(s2.id))
        assertTrue(repo.deleteSession(alt3.id))

        // Export & re-import detects duplicates and rejects invalid JSON
        val exported = backupManager.exportJson()
        val badImport = backupManager.importJson("{not valid json")
        assertFalse(badImport.success)

        val dupImport = backupManager.importJson(exported)
        assertTrue(dupImport.success)
        assertEquals(0, dupImport.solvesImported)
        assertEquals(2, dupImport.duplicatesSkipped)
    }

    // ---- Customization JSON & Presets ----

    @Test
    fun timerSettingsAndPresets_jsonRoundTrip() {
        val customStyle = TimerStyleConfig(
            useThemeColors = false,
            backgroundType = TimerBackgroundType.GRADIENT,
            gradientStartHex = 0xFF101010L,
            gradientEndHex = 0xFF303030L,
            timerFontId = TimerFontId.IBM_PLEX_MONO,
            timerFontSizeSp = 82f,
            timerFontWeight = 600,
            compactMode = true,
        )
        val settings = TimerBehaviorSettings(
            inspectionEnabled = false,
            precision = TimePrecision.MILLISECONDS,
            holdDelayMs = 500L,
            style = customStyle,
        )
        val restored = TimerBehaviorSettings.fromJson(settings.toJson().toString())
        assertFalse(restored.inspectionEnabled)
        assertEquals(TimePrecision.MILLISECONDS, restored.precision)
        assertEquals(500L, restored.holdDelayMs)
        assertEquals(TimerFontId.IBM_PLEX_MONO, restored.style.timerFontId)
        assertEquals(82f, restored.style.timerFontSizeSp, 0.01f)

        val preset = TimerPreset("p1", "Night", false, customStyle)
        val imported = TimerPreset.importPresetFromJson(preset.toJson().toString(), "p2")
        assertNotNull(imported)
        assertEquals("p2", imported!!.id)
        assertEquals("Night", imported.name)
        assertTrue(BuiltInTimerPresets.all.size >= 5)
    }

    // ---- Authentic WCA TNoodle Scramble Verification ----

    @Test
    fun tnoodleScrambleService_verifiesOfficialEventSupport() = runTest {
        val service = ScrambleService()
        val results = mutableMapOf<CubeEvent, ScrambleResult>()
        // Verify fast official WCA events generate non-blank authentic scramble notation
        val fastEvents = listOf(
            CubeEvent.TWO,
            CubeEvent.THREE,
            CubeEvent.FOUR,
            CubeEvent.THREE_OH,
            CubeEvent.THREE_BLD,
            CubeEvent.PYRAMINX,
            CubeEvent.SKEWB,
            CubeEvent.CLOCK,
            CubeEvent.MEGAMINX,
            CubeEvent.FIVE,
            CubeEvent.SIX,
            CubeEvent.SEVEN,
            CubeEvent.SQUARE_1,
        )
        fastEvents.forEach { event ->
            val res = service.generate(event)
            results[event] = res
            println("SCRAMBLE_VERIFY ${event.id}: ${if (res is ScrambleResult.Success) "OK len=${res.notation.length} sample=${res.notation.take(40)}" else "UNAVAILABLE ${(res as ScrambleResult.Unavailable).reason}"}")
        }
        assertTrue("3x3 scramble must succeed via TNoodle", results[CubeEvent.THREE] is ScrambleResult.Success)
        assertTrue("2x2 scramble must succeed via TNoodle", results[CubeEvent.TWO] is ScrambleResult.Success)
        assertTrue("Pyraminx scramble must succeed via TNoodle", results[CubeEvent.PYRAMINX] is ScrambleResult.Success)
        assertTrue("Skewb scramble must succeed via TNoodle", results[CubeEvent.SKEWB] is ScrambleResult.Success)
    }

    @Test
    fun tnoodleSecureRandomProvider_servesPlatformRandomBytes() {
        val provider = TnoodleSecureRandomProvider.createProvider()
        val random = SecureRandom.getInstance(TnoodleSecureRandomProvider.ALGORITHM, provider)
        val first = ByteArray(16)
        val second = ByteArray(16)
        random.setSeed(byteArrayOf(1, 2, 3, 4))
        random.nextBytes(first)
        random.nextBytes(second)
        assertFalse("Consecutive random buffers should differ", first.contentEquals(second))
        assertEquals(16, random.generateSeed(16).size)
    }

    // ---- Compose UI: Customization Live Preview & Preset Saving ----

    @Test
    fun timerCustomization_switchesTabsAndSavesPreset() {
        var savedName: String? = null
        composeTestRule.setContent {
            SwiftCubeTheme {
                TimerCustomizationScreen(
                    uiState = TimerUiState(),
                    onUpdateStyle = {},
                    onPickBackgroundImage = {},
                    onClearBackgroundImage = {},
                    onApplyPreset = {},
                    onSaveNewPreset = { name, _ -> savedName = name },
                    onRenamePreset = { _, _ -> },
                    onDuplicatePreset = {},
                    onDeletePreset = {},
                    onRestoreDefault = {},
                    onExportPreset = {},
                    onClearExportedPreset = {},
                    onImportPreset = {},
                    onBack = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Timer customization").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customize_tab_4").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preset_name_input").performScrollTo().performTextInput("My Mono")
        composeTestRule.onNodeWithTag("preset_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("My Mono", savedName)
    }
}
