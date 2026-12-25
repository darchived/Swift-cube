package com.example

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.model.ThemeMode
import com.example.playground.BuiltInCubePresets
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeAppearancePreset
import com.example.playground.CubeBackgroundMode
import com.example.playground.CubeInteractionMode
import com.example.playground.CubeLightingPreset
import com.example.playground.CubeRenderingStyle
import com.example.playground.CubeStickerStyle
import com.example.playground.MoveHistoryController
import com.example.playground.PlaygroundPreferencesRepository
import com.example.playground.PlaygroundScreen
import com.example.playground.PlaygroundTab
import com.example.playground.PlaygroundViewModel
import com.example.playground.SavedAlgorithm
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.model.CubeEvent
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakePlaygroundPreferencesRepository : PlaygroundPreferencesRepository {
    private val sizeFlow = MutableStateFlow(3)
    private val speedFlow = MutableStateFlow(380)
    private val appearanceFlow = MutableStateFlow(CubeAppearanceConfig())
    private val presetIdFlow = MutableStateFlow(BuiltInCubePresets.swiftStandard.id)
    private val customPresetsFlow = MutableStateFlow<List<CubeAppearancePreset>>(emptyList())
    private val savedAlgosFlow = MutableStateFlow<List<SavedAlgorithm>>(emptyList())

    override val selectedCubeSize: Flow<Int> = sizeFlow.asStateFlow()
    override val playbackSpeedMs: Flow<Int> = speedFlow.asStateFlow()
    override val activeAppearance: Flow<CubeAppearanceConfig> = appearanceFlow.asStateFlow()
    override val activePresetId: Flow<String> = presetIdFlow.asStateFlow()
    override val customPresets: Flow<List<CubeAppearancePreset>> = customPresetsFlow.asStateFlow()
    override val savedAlgorithms: Flow<List<SavedAlgorithm>> = savedAlgosFlow.asStateFlow()

    override suspend fun saveSelectedCubeSize(size: Int) { sizeFlow.value = size }
    override suspend fun savePlaybackSpeedMs(speedMs: Int) { speedFlow.value = speedMs }
    override suspend fun saveActiveAppearance(config: CubeAppearanceConfig, presetId: String) {
        appearanceFlow.value = config
        presetIdFlow.value = presetId
    }
    override suspend fun saveCustomPresets(presets: List<CubeAppearancePreset>) { customPresetsFlow.value = presets }
    override suspend fun saveAlgorithms(algorithms: List<SavedAlgorithm>) { savedAlgosFlow.value = algorithms }
    override suspend fun copyBackgroundImage(uri: Uri): String? = null
    override suspend fun deleteBackgroundImage(path: String?) {}
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubePhase3Test {

    @get:Rule
    val composeTestRule = createComposeRule()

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
    fun cubeEngine_allSizesMoveTypesRotationsAndValidationWork() {
        for (n in 2..7) {
            val solved = CubeState.solved(n)
            assertTrue("Solved $n×$n must be valid", solved.validate().isValid)
            assertTrue(solved.isSolved())

            // CW, CCW, double, inverse
            assertTrue(solved.applyScramble("R R'").isSolved())
            assertTrue(solved.applyScramble("R2 R2").isSolved())
            assertTrue(solved.applyScramble("U D' F2 B' L R2 R2 L' B F2 D U'").isSolved())
            assertTrue(solved.applyScramble("x x x x").isSolved())
            assertTrue(solved.applyScramble("y y y y").isSolved())
            assertTrue(solved.applyScramble("z z z z").isSolved())

            // Applying scramble then exact inverse returns to solved
            val seq = "R U2 F' L D' B2"
            val inv = CubeState.invertNotation(seq, n)
            assertNotNull(inv)
            val roundTrip = solved.applyScramble("$seq $inv")
            assertTrue("Inverse failed on $n×$n", roundTrip.isSolved())
            assertTrue(roundTrip.validate().isValid)
        }

        // Slices on odd and even cubes >= 3
        for (n in 3..7) {
            assertTrue(CubeState.solved(n).applyScramble("M M'").isSolved())
            assertTrue(CubeState.solved(n).applyScramble("E E'").isSolved())
            assertTrue(CubeState.solved(n).applyScramble("S S'").isSolved())
            assertTrue(CubeState.solved(n).applyScramble("Rw Uw' Fw2 Fw2 Uw Rw'").isSolved())
        }
    }

    @Test
    fun cubeEngine_serializationRoundTripsAndRejectsCorruptData() {
        val scrambled = CubeState.solved(4).applyScramble("Rw U2 F' Lw2 D R' Bw")
        val json = scrambled.serialize()
        val restored = CubeState.deserialize(json)
        assertNotNull(restored)
        assertEquals(scrambled, restored)
        assertTrue(restored!!.validate().isValid)

        assertNull(CubeState.deserialize("not-json"))
        assertNull(CubeState.deserialize("""{"format":"wrong_v9","size":3,"faces":{}}"""))
        // Tampered face colors (all white -> fails color count validation)
        val allWhite = """{"format":"swift_cube_state_v1","size":2,"faces":{"U":"WWWW","R":"WWWW","F":"WWWW","D":"WWWW","L":"WWWW","B":"WWWW"}}"""
        assertNull(CubeState.deserialize(allWhite))
    }

    @Test
    fun algorithmValidation_reportsClearErrorsForBadNotation() {
        val valid = CubeState.parseMoveSequence("R U R' U' F2 M' Uw x", 3)
        assertTrue(valid is MoveParseResult.Valid)
        assertEquals(8, (valid as MoveParseResult.Valid).moves.size)

        val badToken = CubeState.parseMoveSequence("R Q U'", 3)
        assertTrue(badToken is MoveParseResult.Invalid)
        assertTrue((badToken as MoveParseResult.Invalid).summary.contains("'Q'"))

        val sliceOn2x2 = CubeState.parseMoveSequence("M U", 2)
        assertTrue(sliceOn2x2 is MoveParseResult.Invalid)
        assertTrue((sliceOn2x2 as MoveParseResult.Invalid).summary.contains("3×3"))

        val oversizedPrefix = CubeState.parseMoveSequence("5Uw R", 3)
        assertTrue(oversizedPrefix is MoveParseResult.Invalid)
        assertTrue((oversizedPrefix as MoveParseResult.Invalid).summary.contains("exceeds"))

        val missingWide = CubeState.parseMoveSequence("2U R", 4)
        assertTrue(missingWide is MoveParseResult.Invalid)
        assertTrue((missingWide as MoveParseResult.Invalid).summary.contains("'w'"))
    }

    @Test
    fun moveHistoryController_undoRedoJumpAndBranchStaySynchronized() {
        val controller = MoveHistoryController(3)
        val r = CubeState.parseSingleMove("R", 3)!!
        val u = CubeState.parseSingleMove("U", 3)!!
        val f = CubeState.parseSingleMove("F'", 3)!!

        controller.applyMove(r)
        val afterR = controller.snapshot().currentState
        controller.applyMove(u)
        val afterRU = controller.snapshot().currentState
        assertEquals(2, controller.snapshot().cursor)

        controller.undo()
        assertEquals(afterR, controller.snapshot().currentState)
        assertTrue(controller.snapshot().canRedo)

        controller.redo()
        assertEquals(afterRU, controller.snapshot().currentState)

        // Jump directly to starting state (cursor 0)
        controller.jumpTo(0)
        assertTrue(controller.snapshot().isSolved)

        // Jump forward, then diverge with a new move (truncates old redo branch)
        controller.jumpTo(1)
        assertEquals(afterR, controller.snapshot().currentState)
        controller.applyMove(f)
        assertEquals(2, controller.snapshot().moves.size)
        assertFalse(controller.snapshot().canRedo)
        assertEquals(CubeState.solved(3).applyScramble("R F'"), controller.snapshot().currentState)

        // Reset restores solved and clears history
        controller.resetToSolved(4)
        assertEquals(4, controller.snapshot().cubeSize)
        assertTrue(controller.snapshot().isSolved)
        assertEquals(0, controller.snapshot().moves.size)
    }

    @Test
    fun scramblePlayback_matchesRealTnoodleScramblesAcrossCubeSizes() = runTest {
        val repo = FakePlaygroundPreferencesRepository()
        val vm = PlaygroundViewModel(repo, animateTurns = false)
        advanceUntilIdle()

        val scrambleService = ScrambleService()
        for (event in listOf(CubeEvent.TWO, CubeEvent.THREE, CubeEvent.FOUR, CubeEvent.FIVE)) {
            val res = scrambleService.generate(event)
            assertTrue("TNoodle failed for $event", res is ScrambleResult.Success)
            val notation = (res as ScrambleResult.Success).notation
            val expected = CubeState.fromScramble(event, notation)!!

            vm.loadTimerScramble(event, notation)
            advanceUntilIdle()
            assertEquals(expected.size, vm.uiState.value.cubeSize)
            assertTrue(vm.uiState.value.isSolved)

            // Step through every move one by one
            repeat(vm.uiState.value.scrambleMoves.size) {
                vm.stepScrambleNext()
            }
            assertEquals("Step playback must match TNoodle scramble for $event", expected, vm.uiState.value.cubeState)

            // Restart and apply all produces identical state
            vm.restartScramblePlayback()
            assertTrue(vm.uiState.value.isSolved)
            vm.applyLoadedScrambleAll()
            assertEquals(expected, vm.uiState.value.cubeState)
        }

        // Honest notice for non-cube event
        vm.loadTimerScramble(CubeEvent.PYRAMINX, "U R' L B'")
        assertNotNull(vm.uiState.value.scrambleNotice)
        assertTrue(vm.uiState.value.scrambleMoves.isEmpty())
    }

    @Test
    fun playgroundViewModel_persistsSavedAlgorithmsAppearancePresetsAndSize() = runTest {
        val repo = FakePlaygroundPreferencesRepository()
        val vm = PlaygroundViewModel(repo, animateTurns = false)
        advanceUntilIdle()

        // Switch size & verify persistence
        vm.selectCubeSize(5)
        advanceUntilIdle()
        assertEquals(5, vm.uiState.value.cubeSize)

        // Algorithm save, favorite, rename, reverse, delete
        vm.updateAlgorithmInput("R U R' U'")
        vm.saveAlgorithm("Sexy Move", "Classic trigger")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.savedAlgorithms.size)
        val algoId = vm.uiState.value.savedAlgorithms.first().id

        vm.toggleFavoriteAlgorithm(algoId)
        vm.renameAlgorithm(algoId, "Trigger 1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.savedAlgorithms.first().isFavorite)
        assertEquals("Trigger 1", vm.uiState.value.savedAlgorithms.first().name)

        vm.reverseAlgorithmInput()
        assertEquals("U R U' R'", vm.uiState.value.algorithmInput)

        // Execute and check cube changes
        vm.updateAlgorithmInput("R U R' U'")
        vm.executeAlgorithmAll()
        assertFalse(vm.uiState.value.isSolved)
        assertEquals(4, vm.uiState.value.historyCursor)

        // Appearance customization & preset CRUD + JSON import/export sanitization
        vm.updateAppearance {
            it.copy(
                renderingStyle = CubeRenderingStyle.MINIMAL_MONO,
                stickerStyle = CubeStickerStyle.ROUNDED,
                lightingPreset = CubeLightingPreset.HIGH_CONTRAST,
                backgroundMode = CubeBackgroundMode.IMAGE,
                backgroundImagePath = "/private/path/bg.jpg",
            )
        }
        vm.saveCustomAppearancePreset("My Mono")
        advanceUntilIdle()
        val customPreset = vm.uiState.value.customPresets.first()
        val exported = customPreset.toJson().toString()
        val imported = CubeAppearancePreset.importFromJson(exported, "imp_1")
        assertNotNull(imported)
        assertNull("Imported cube JSON must strip local image paths", imported!!.config.backgroundImagePath)
        assertEquals(CubeBackgroundMode.THEME, imported.config.backgroundMode)
        assertEquals(CubeRenderingStyle.MINIMAL_MONO, imported.config.renderingStyle)

        vm.duplicatePreset(customPreset)
        vm.renameCustomPreset(customPreset.id, "Mono v2")
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.customPresets.size)
        assertEquals("Mono v2", vm.uiState.value.customPresets.first().name)

        // Restart ViewModel against same repository to verify persistence
        val vm2 = PlaygroundViewModel(repo, animateTurns = false)
        advanceUntilIdle()
        assertEquals(5, vm2.uiState.value.cubeSize)
        assertEquals(1, vm2.uiState.value.savedAlgorithms.size)
        assertEquals("Trigger 1", vm2.uiState.value.savedAlgorithms.first().name)
        assertEquals(2, vm2.uiState.value.customPresets.size)
        assertEquals(CubeRenderingStyle.MINIMAL_MONO, vm2.uiState.value.appearance.renderingStyle)

        vm2.deleteCustomPreset(customPreset.id)
        vm2.deleteAlgorithm(algoId)
        advanceUntilIdle()
        assertEquals(0, vm2.uiState.value.savedAlgorithms.size)
        assertEquals(1, vm2.uiState.value.customPresets.size)
    }

    @Test
    fun offlineAssistant_readsRealPlaygroundContextAndStaysHonest() = runTest {
        val provider = OfflineSpeedcubingAssistantProvider()
        assertFalse(provider.isCloudConnected)

        val noCtx = AssistantContextSnapshot(displayVersion = "V1-AP-0.3 Testing")
        val noCubeReply = provider.respond("Check my 3D cube state", noCtx)
        assertTrue(noCubeReply.text.contains("never invent", ignoreCase = true))

        val liveCtx = AssistantContextSnapshot(
            displayVersion = "V1-AP-0.3 Testing",
            playgroundCubeSize = 4,
            playgroundIsSolved = false,
            playgroundMoveCount = 7,
            playgroundLastMove = "Rw'",
            playgroundAlgorithm = "R U R' U'",
            playgroundLoadedScramble = "Rw U2 F'",
        )
        val stateReply = provider.respond("Check my 3D cube state", liveCtx)
        assertTrue(stateReply.text.contains("4×4"))
        assertTrue(stateReply.text.contains("Unsolved"))
        assertTrue(stateReply.text.contains("Rw'"))

        val algoReply = provider.respond("Explain my algorithm", liveCtx)
        assertTrue(algoReply.text.contains("4 valid moves"))
        assertTrue(algoReply.text.contains("U R U' R'"))

        val badCtx = liveCtx.copy(playgroundAlgorithm = "R BADMOVE U")
        val badAlgoReply = provider.respond("Explain my algorithm", badCtx)
        assertTrue(badAlgoReply.text.contains("notation errors", ignoreCase = true))
    }

    @Test
    fun playgroundScreen_switchesSizesModesMovesTabsAndValidatesAlgorithms() = runTest {
        val repo = FakePlaygroundPreferencesRepository()
        val vm = PlaygroundViewModel(repo, animateTurns = false)
        advanceUntilIdle()

        composeTestRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                PlaygroundScreen(
                    uiState = state,
                    viewModel = vm,
                    timerEvent = CubeEvent.THREE,
                    timerScramble = "R U R' U'",
                    onOpenAppearance = {},
                    onOpenAssistant = {},
                    onBack = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("interactive_cube_3d").assertIsDisplayed()

        // Toggle Orbit -> Turn
        composeTestRule.onNodeWithTag("mode_chip_turn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(CubeInteractionMode.TURN, vm.uiState.value.interactionMode)

        // Switch to 4x4 cube
        composeTestRule.onNodeWithTag("cube_size_4").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(4, vm.uiState.value.cubeSize)

        // Apply R move & Undo
        val before = vm.uiState.value.cubeState
        composeTestRule.onNodeWithTag("move_key_R").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        assertNotEquals(before, vm.uiState.value.cubeState)
        assertEquals(1, vm.uiState.value.historyCursor)

        composeTestRule.onNodeWithTag("playground_undo_button").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        assertEquals(before, vm.uiState.value.cubeState)

        // Switch to Algorithms tab and verify invalid notation shows error message
        composeTestRule.onNodeWithTag("playground_tab_algorithms").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("algorithm_input_field").performScrollTo().performTextReplacement("R XYZ U'")
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("algorithm_validation_error").performScrollTo().assertIsDisplayed()

        // Switch to Scramble tab and load timer scramble
        composeTestRule.onNodeWithTag("playground_tab_scramble").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playground_load_timer_scramble").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(4, vm.uiState.value.scrambleMoves.size)
        assertEquals(PlaygroundTab.SCRAMBLE, vm.uiState.value.selectedTab)
    }
}
