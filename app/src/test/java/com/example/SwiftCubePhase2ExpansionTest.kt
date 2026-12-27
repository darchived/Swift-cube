package com.example

import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.auth.AppFlowState
import com.example.auth.AuthRepository
import com.example.auth.AuthResult
import com.example.auth.GoogleIdentity
import com.example.auth.GoogleSelectionResult
import com.example.auth.UnconfiguredAuthRepository
import com.example.core.UserPreferences
import com.example.personalization.AppBackgroundType
import com.example.personalization.AppThemeConfig
import com.example.personalization.AppThemePreset
import com.example.personalization.BuiltInAppThemes
import com.example.timer.cube.CubeState
import com.example.timer.engine.TimerEngine
import com.example.timer.engine.TimeSource
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
import com.example.ui.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubePhase2ExpansionTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ---- CubeState mathematical accuracy & honest non-cube flags ----

    @Test
    fun cubeState_identitiesHoldAcrossSizesWideTurnsAndSlices() {
        for (n in 2..7) {
            val cube = CubeState.solved(n)
            assertTrue("Solved $n×$n cube must report isSolved", cube.isSolved())

            // R then R' returns to solved
            val rAndPrime = CubeState.solved(n).applyScramble("R R'")
            assertTrue("R R' failed on $n×$n", rAndPrime.isSolved())

            // R^4 returns to solved
            val r4 = CubeState.solved(n).applyScramble("R R R R")
            assertTrue("R4 failed on $n×$n", r4.isSolved())

            // Sexy move x6 returns to solved
            var sexy = CubeState.solved(n)
            repeat(6) {
                sexy = sexy.applyScramble("R U R' U'")
            }
            assertTrue("6×(R U R' U') failed on $n×$n", sexy.isSolved())
        }

        // Wide turns on 4x4: Rw Rw' = solved, Uw4 = solved
        assertTrue(CubeState.solved(4).applyScramble("Rw Rw'").isSolved())
        assertTrue(CubeState.solved(4).applyScramble("Uw Uw Uw Uw").isSolved())
        assertTrue(CubeState.solved(5).applyScramble("3Uw 3Uw'").isSolved())

        // Slice turns on 3x3: M M' = solved, E4 = solved, S2 S2 = solved
        assertTrue(CubeState.solved(3).applyScramble("M M'").isSolved())
        assertTrue(CubeState.solved(3).applyScramble("E E E E").isSolved())
        assertTrue(CubeState.solved(3).applyScramble("S2 S2").isSolved())
        assertFalse(CubeState.solved(3).applyScramble("M").isSolved())
    }

    @Test
    fun cubeState_appliesRealTnoodleScramblesAndMarksNonCubesHonestly() = runTest {
        val service = ScrambleService()
        val cubeEvents = listOf(
            CubeEvent.TWO,
            CubeEvent.THREE,
            CubeEvent.FOUR,
            CubeEvent.FIVE,
            CubeEvent.SIX,
            CubeEvent.SEVEN,
            CubeEvent.THREE_OH,
            CubeEvent.THREE_BLD,
        )
        cubeEvents.forEach { event ->
            assertTrue("${event.displayName} should support cube preview", CubeState.supportsCubeVisualization(event))
            val result = service.generate(event)
            assertTrue("TNoodle failed for ${event.displayName}: $result", result is ScrambleResult.Success)
            val notation = (result as ScrambleResult.Success).notation
            val state = CubeState.fromScramble(event, notation)
            assertNotNull("CubeState should parse scramble for ${event.displayName}", state)
            assertFalse("Scrambled ${event.displayName} should not remain solved", state!!.isSolved())
        }

        val nonCubeEvents = listOf(
            CubeEvent.PYRAMINX,
            CubeEvent.SKEWB,
            CubeEvent.MEGAMINX,
            CubeEvent.SQUARE_1,
            CubeEvent.CLOCK,
        )
        nonCubeEvents.forEach { event ->
            assertFalse("${event.displayName} must not fake a cube net", CubeState.supportsCubeVisualization(event))
            assertNull(CubeState.fromScramble(event, "R U R'"))
            assertTrue(CubeState.unsupportedReason(event).isNotBlank())
        }
    }

    // ---- Timer resetToIdle for Undo ----

    @Test
    fun timerEngine_resetToIdleClearsLastCompletedResult() {
        var clockNanos = 1_000_000_000L
        val engine = TimerEngine(object : TimeSource {
            override fun elapsedNanos(): Long = clockNanos
        })
        engine.inspectionEnabled = false
        engine.holdDelayMs = 200L

        engine.onPressDown()
        clockNanos += 250_000_000L
        engine.tick()
        engine.onPressUp()
        clockNanos += 2_000_000_000L
        val completed = engine.onPressDown()
        engine.onPressUp()
        assertNotNull(completed)
        assertNotNull(engine.snapshot.value.lastCompletedRawMs)

        engine.resetToIdle()
        assertEquals(0L, engine.snapshot.value.elapsedMs)
        assertNull(engine.snapshot.value.lastCompletedRawMs)
        assertEquals(SolvePenalty.NONE, engine.snapshot.value.lastCompletedPenalty)
    }

    // ---- Global Theme Config & Preset JSON Round-Trip ----

    @Test
    fun appThemePreset_roundTripsJsonAndSanitizesImagePathsOnImport() {
        val custom = AppThemePreset(
            id = "theme_test",
            name = "Slate Studio",
            isBuiltIn = false,
            config = AppThemeConfig(
                useDefaultPalette = false,
                backgroundType = AppBackgroundType.GRADIENT,
                gradientStartHex = 0xFF101010L,
                gradientEndHex = 0xFF222222L,
                backgroundImagePath = "/private/local/secret.jpg",
                cornerRadiusDp = 12f,
                fontScale = 1.1f,
                reducedMotion = true,
                assistantName = "Cube Helper",
                assistantCompactBubbles = true,
            ),
        )
        val raw = custom.toJson().toString()
        val imported = AppThemePreset.importFromJson(raw, "new_id")
        assertNotNull(imported)
        assertEquals("new_id", imported!!.id)
        assertEquals("Slate Studio", imported.name)
        assertFalse(imported.isBuiltIn)
        assertFalse(imported.config.useDefaultPalette)
        assertEquals(AppBackgroundType.GRADIENT, imported.config.backgroundType)
        assertNull("Imported JSON must not keep arbitrary filesystem paths", imported.config.backgroundImagePath)
        assertEquals(12f, imported.config.cornerRadiusDp, 0.01f)
        assertEquals(1.1f, imported.config.fontScale, 0.01f)
        assertTrue(imported.config.reducedMotion)
        assertEquals("Cube Helper", imported.config.assistantName)
        assertTrue(imported.config.assistantCompactBubbles)

        // Built-in list check
        assertEquals(11, BuiltInAppThemes.all.size)
        assertTrue(BuiltInAppThemes.swiftMono.config.useDefaultPalette)

        // Invalid JSON rejected safely
        assertNull(AppThemePreset.importFromJson("not-json", "x"))
        assertNull(AppThemePreset.importFromJson("""{"format":"wrong_v9","name":"Bad","config":{}}""", "x"))
    }

    // ---- Offline SWIFT AI Assistant Honesty & Real Context ----

    @Test
    fun offlineAssistant_distinguishesEmptyVsRecordedStatsAndNeverFabricates() = runTest {
        val provider = OfflineSpeedcubingAssistantProvider()
        assertFalse(provider.isCloudConnected)
        assertTrue(provider.modeLabel.contains("Offline", ignoreCase = true))

        val emptyCtx = AssistantContextSnapshot(
            eventLabel = "3×3",
            sessionName = "Main",
            currentScramble = "R U R' U' F2 L2",
            totalSolves = 0,
            displayVersion = "V1-AP-0.2 Testing",
        )
        val emptyStats = provider.respond("Analyze my stats", emptyCtx)
        assertTrue(emptyStats.text.contains("No solves are recorded", ignoreCase = true))
        assertTrue(emptyStats.isOfflineReply)
        assertTrue(emptyStats.actions.isNotEmpty())

        val scrambleReply = provider.respond("Break down my scramble", emptyCtx)
        assertTrue(scrambleReply.text.contains("6 moves"))
        assertTrue(scrambleReply.text.contains("R U R' U' F2 L2"))

        val recordedCtx = emptyCtx.copy(
            totalSolves = 12,
            bestSingleFormatted = "11.42",
            ao5Formatted = "13.10",
            ao12Formatted = "13.85",
            dnfCount = 1,
            plusTwoCount = 2,
        )
        val recordedStats = provider.respond("Analyze my stats", recordedCtx)
        assertTrue(recordedStats.text.contains("11.42"))
        assertTrue(recordedStats.text.contains("13.10"))
        assertTrue(recordedStats.text.contains("13.85"))
        assertTrue(recordedStats.text.contains("1 (DNF)"))

        val notationReply = provider.respond("Explain cube notation", recordedCtx)
        assertTrue(notationReply.text.contains("Prime"))

        val authReply = provider.respond("Why can't I sign in with Google?", recordedCtx)
        assertTrue(authReply.text.contains("NOT connected", ignoreCase = true))
    }

    // ---- Forgot Password Username & Google Selection Honesty ----

    @Test
    fun authFollowUp_forgotPasswordUsesUsernameAndGoogleHandlesCancelAndUnavailable() = runTest {
        val prefs = object : com.example.core.PreferencesRepository {
            override val preferences = kotlinx.coroutines.flow.MutableStateFlow(
                UserPreferences(onboardingCompleted = true),
            )
            override suspend fun setThemeMode(themeMode: com.example.model.ThemeMode) {}
            override suspend fun setOnboardingCompleted(completed: Boolean) {}
            override suspend fun setSessionMode(sessionMode: com.example.auth.SessionMode) {}
            override suspend fun setPreferredLanguage(languageCode: String) {}
            override suspend fun setPreferredEvent(event: String) {}
            override suspend fun setPreferredMethod(method: String) {}
            override suspend fun completeOnboarding(
                themeMode: com.example.model.ThemeMode,
                preferredEvent: String,
                preferredMethod: String,
            ) {}
        }

        // Unconfigured backend: username recovery shows honest instructions without claiming emails sent
        val vm = AppViewModel(prefs, UnconfiguredAuthRepository())
        val job = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.openForgotPassword()
        vm.submitPasswordReset("bad-name!")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.authError)
        assertNull(vm.uiState.value.recoveryInstructions)

        vm.submitPasswordReset("cuber_1")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.recoveryInstructions)
        assertEquals("cuber_1", vm.uiState.value.recoveryUsername)
        assertTrue(vm.uiState.value.recoveryInstructions!!.contains("No email was sent", ignoreCase = true))

        // Google selection unavailable on unconfigured backend
        vm.openSignIn()
        vm.submitGoogleSignIn()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.authError)
        assertTrue(vm.uiState.value.flowState is AppFlowState.SigningIn)

        // Cancelled Google selection shows neutral cancellation message
        val cancelRepo = object : AuthRepository by UnconfiguredAuthRepository() {
            override suspend fun selectGoogleAccount(): GoogleSelectionResult = GoogleSelectionResult.Cancelled
        }
        val cancelVm = AppViewModel(prefs, cancelRepo)
        val j2 = launch { cancelVm.uiState.collect {} }
        advanceUntilIdle()
        cancelVm.openSignIn()
        cancelVm.submitGoogleSignIn()
        advanceUntilIdle()
        assertTrue(cancelVm.uiState.value.authInfo!!.contains("cancelled", ignoreCase = true))

        // Selected new Google identity transitions to GoogleRegistration screen
        val selectRepo = object : AuthRepository by UnconfiguredAuthRepository() {
            override suspend fun selectGoogleAccount(): GoogleSelectionResult =
                GoogleSelectionResult.Selected(GoogleIdentity("tok", "cuber@gmail.com", "Alex"))
        }
        val regVm = AppViewModel(prefs, selectRepo)
        val j3 = launch { regVm.uiState.collect {} }
        advanceUntilIdle()
        regVm.openSignIn()
        regVm.submitGoogleSignIn()
        advanceUntilIdle()
        assertTrue(regVm.uiState.value.flowState is AppFlowState.GoogleRegistration)

        j3.cancel()
        j2.cancel()
        job.cancel()
    }
}
