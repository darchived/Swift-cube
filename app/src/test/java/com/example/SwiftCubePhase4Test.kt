package com.example

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.model.ThemeMode
import com.example.playground.CubeAppearanceConfig
import com.example.solver.CubeValidator
import com.example.solver.SavedSolution
import com.example.solver.SolveResult
import com.example.solver.SolverExplanationMode
import com.example.solver.SolverPreferencesRepository
import com.example.solver.SolverScreen
import com.example.solver.SolverStatus
import com.example.solver.SolverTab
import com.example.solver.SolverViewModel
import com.example.solver.StickerColorClassifier
import com.example.solver.SwiftCubeSolverEngine
import com.example.solver.ValidationIssueCategory
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeSolverPreferencesRepository : SolverPreferencesRepository {
    private val solutionsFlow = MutableStateFlow<List<SavedSolution>>(emptyList())
    private val modeFlow = MutableStateFlow(SolverExplanationMode.BEGINNER)
    private val speedFlow = MutableStateFlow(550)

    override val savedSolutions: Flow<List<SavedSolution>> = solutionsFlow.asStateFlow()
    override val explanationMode: Flow<SolverExplanationMode> = modeFlow.asStateFlow()
    override val playbackSpeedMs: Flow<Int> = speedFlow.asStateFlow()

    override suspend fun saveSolutions(solutions: List<SavedSolution>) {
        solutionsFlow.value = solutions
    }

    override suspend fun saveExplanationMode(mode: SolverExplanationMode) {
        modeFlow.value = mode
    }

    override suspend fun savePlaybackSpeedMs(speedMs: Int) {
        speedFlow.value = speedMs
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubePhase4Test {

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
    fun solverEngine2x2_solvesMultipleScramblesAndVerifiesEverySolution() = runTest {
        val solved = CubeState.solved(2)
        val already = SwiftCubeSolverEngine.solve(solved)
        assertTrue(already is SolveResult.AlreadySolved)

        val scrambleService = ScrambleService()
        val scrambles = mutableListOf(
            "R U R' U'",
            "R U2 F' R2 U' F2",
            "F R U' R' U' R U R' F'",
        )
        repeat(2) {
            val res = scrambleService.generate(CubeEvent.TWO)
            if (res is ScrambleResult.Success) scrambles += res.notation
        }

        for (notation in scrambles) {
            val scrambled = CubeState.solved(2).applyScramble(notation)
            val result = SwiftCubeSolverEngine.solve(scrambled)
            assertTrue("Expected SolveResult.Solved for 2x2 scramble '$notation' but got $result", result is SolveResult.Solved)
            val s = result as SolveResult.Solved
            assertTrue(s.verified)
            assertTrue("2x2 optimal solver must stay <= 11 HTM, got ${s.moves.size}", s.moves.size <= 11)
            assertTrue(SwiftCubeSolverEngine.verifySolution(scrambled, s.moves))

            val check = scrambled.copy()
            s.moves.forEach { check.applyParsedMove(it) }
            assertTrue("Applying solution must produce solved 2x2", check.isSolved())
        }
    }

    @Test
    fun solverEngine3x3_solvesMultipleTnoodleScramblesAndVerifiesEverySolution() = runTest {
        val solved = CubeState.solved(3)
        assertTrue(SwiftCubeSolverEngine.solve(solved) is SolveResult.AlreadySolved)

        val scrambleService = ScrambleService()
        val scrambles = mutableListOf(
            "R U R' U'",
            "R U R' F' R U R' U' R' F R2 U' R'",
            "D2 L2 B' R2 U2 F' D L U' R' B2 L",
        )
        repeat(2) {
            val res = scrambleService.generate(CubeEvent.THREE)
            assertTrue("TNoodle 3x3 scramble failed", res is ScrambleResult.Success)
            scrambles += (res as ScrambleResult.Success).notation
        }

        for (notation in scrambles) {
            val scrambled = CubeState.solved(3).applyScramble(notation)
            val result = SwiftCubeSolverEngine.solve(scrambled)
            assertTrue("Expected SolveResult.Solved for 3x3 '$notation' but got $result", result is SolveResult.Solved)
            val s = result as SolveResult.Solved
            assertTrue(s.verified)
            assertTrue(s.moves.isNotEmpty())
            assertTrue(SwiftCubeSolverEngine.verifySolution(scrambled, s.moves))
        }

        // Honest unsupported check for 4x4+
        val large = CubeState.solved(4).applyScramble("Rw U2 F'")
        val largeResult = SwiftCubeSolverEngine.solve(large)
        assertTrue(largeResult is SolveResult.UnsupportedSize)
    }

    @Test
    fun cubeValidator_rejectsEveryImpossibleStateCategory() {
        // 1. Wrong color counts (swap one sticker)
        val wrongCount = CubeState.solved(3).withSticker(CubeFace.U, 0, 0, CubeColor.RED)
        val rWrongCount = CubeValidator.validate(wrongCount)
        assertFalse(rWrongCount.isValidForSolver)
        assertTrue(rWrongCount.issues.any { it.category == ValidationIssueCategory.COLOR_COUNT })

        // 2. Bad centers (swap U center and R center -> keeps counts valid, breaks center pairing/uniqueness)
        val badCenters = CubeState.solved(3)
            .withSticker(CubeFace.U, 1, 1, CubeColor.RED)
            .withSticker(CubeFace.R, 1, 1, CubeColor.WHITE)
        val rBadCenters = CubeValidator.validate(badCenters)
        assertFalse(rBadCenters.isValidForSolver)
        assertTrue(rBadCenters.issues.any { it.category == ValidationIssueCategory.CENTERS })

        // 3. Impossible 3x3 corner twist (twist URF corner once: U->R, R->F, F->U)
        val twistedCorner3 = CubeState.solved(3)
            .withSticker(CubeFace.U, 2, 2, CubeColor.GREEN)
            .withSticker(CubeFace.R, 0, 0, CubeColor.WHITE)
            .withSticker(CubeFace.F, 0, 2, CubeColor.RED)
        val rTwisted3 = CubeValidator.validate(twistedCorner3)
        assertFalse(rTwisted3.isValidForSolver)
        assertTrue(rTwisted3.issues.any { it.category == ValidationIssueCategory.ORIENTATION || it.category == ValidationIssueCategory.PIECES })

        // 4. Impossible 3x3 single flipped edge (flip UF edge)
        val flippedEdge3 = CubeState.solved(3)
            .withSticker(CubeFace.U, 2, 1, CubeColor.GREEN)
            .withSticker(CubeFace.F, 0, 1, CubeColor.WHITE)
        val rFlipped3 = CubeValidator.validate(flippedEdge3)
        assertFalse(rFlipped3.isValidForSolver)
        assertTrue(rFlipped3.issues.any { it.category == ValidationIssueCategory.ORIENTATION })

        // 5. Impossible 3x3 permutation parity mismatch (single swap of UF and UR edges)
        val edgeSwap = CubeState.solved(3)
            .withSticker(CubeFace.U, 2, 1, CubeColor.WHITE)
            .withSticker(CubeFace.F, 0, 1, CubeColor.RED)
            .withSticker(CubeFace.U, 1, 2, CubeColor.WHITE)
            .withSticker(CubeFace.R, 0, 1, CubeColor.GREEN)
        val rParity = CubeValidator.validate(edgeSwap)
        assertFalse(rParity.isValidForSolver)
        assertTrue(rParity.issues.any { it.category == ValidationIssueCategory.PARITY })

        // 6. Impossible 2x2 single corner twist
        val twistedCorner2 = CubeState.solved(2)
            .withSticker(CubeFace.U, 1, 1, CubeColor.GREEN)
            .withSticker(CubeFace.R, 0, 0, CubeColor.WHITE)
            .withSticker(CubeFace.F, 0, 1, CubeColor.RED)
        val rTwisted2 = CubeValidator.validate(twistedCorner2)
        assertFalse(rTwisted2.isValidForSolver)
    }

    @Test
    fun stickerColorClassifier_classifiesWcaColorsAndFlagsUncertainSamples() {
        assertEquals(CubeColor.WHITE, StickerColorClassifier.classifyRgb(245, 245, 245).color)
        assertEquals(CubeColor.YELLOW, StickerColorClassifier.classifyRgb(245, 225, 25).color)
        assertEquals(CubeColor.RED, StickerColorClassifier.classifyRgb(220, 30, 30).color)
        assertEquals(CubeColor.ORANGE, StickerColorClassifier.classifyRgb(245, 130, 25).color)
        assertEquals(CubeColor.GREEN, StickerColorClassifier.classifyRgb(30, 185, 65).color)
        assertEquals(CubeColor.BLUE, StickerColorClassifier.classifyRgb(25, 85, 220).color)

        val ambiguousDarkGrey = StickerColorClassifier.classifyRgb(40, 42, 40)
        assertTrue("Dim/ambiguous RGB must be flagged uncertain", ambiguousDarkGrey.isUncertain)
        val darkHint = StickerColorClassifier.lightingHint(listOf(ambiguousDarkGrey))
        assertTrue(darkHint.contains("dark", ignoreCase = true))

        val midGrey = StickerColorClassifier.classifyRgb(140, 142, 138)
        assertTrue("Low-confidence pale/grey sample should report uncertain", midGrey.isUncertain || midGrey.color == CubeColor.WHITE)
        val mixedUncertain = midGrey.copy(isUncertain = true)
        val uncertainHint = StickerColorClassifier.lightingHint(
            listOf(
                mixedUncertain,
                StickerColorClassifier.classifyRgb(220, 30, 30),
                StickerColorClassifier.classifyRgb(30, 185, 65),
                StickerColorClassifier.classifyRgb(25, 85, 220),
            ),
        )
        assertTrue(uncertainHint.contains("uncertain", ignoreCase = true))
    }

    @Test
    fun solverViewModel_importsSolvesStepsSavesAndPersistsHistory() = runTest {
        val repo = FakeSolverPreferencesRepository()
        val vm = SolverViewModel(repo, animateTurns = false, solveDispatcher = testDispatcher)
        advanceUntilIdle()

        // 1. Reject 4x4 Playground state honestly
        vm.loadFromPlayground(CubeState.solved(4).applyScramble("Rw U"))
        assertTrue(vm.uiState.value.status is SolverStatus.Unsupported)

        // 2. Import 3x3 Playground state & solve
        val pgCube = CubeState.solved(3).applyScramble("R U R' U'")
        vm.loadFromPlayground(pgCube)
        assertEquals(3, vm.uiState.value.cubeSize)
        assertEquals(pgCube, vm.uiState.value.inputState)
        assertTrue(vm.uiState.value.validation.isValidForSolver)

        vm.solveCurrentCube()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.solutionVerified)
        assertTrue(vm.uiState.value.status is SolverStatus.SolvedVerified)
        assertEquals(SolverTab.SOLUTION, vm.uiState.value.selectedTab)
        val total = vm.uiState.value.solutionMoves.size
        assertTrue(total > 0)

        // 3. Step Next / Prev / Jump / Restart
        vm.stepNext()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentStepIndex)

        vm.stepPrev()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.currentStepIndex)
        assertEquals(pgCube, vm.uiState.value.playbackState)

        vm.jumpToStep(total)
        assertEquals(total, vm.uiState.value.currentStepIndex)
        assertTrue(vm.uiState.value.playbackState.isSolved())

        vm.restartPlayback()
        assertEquals(0, vm.uiState.value.currentStepIndex)
        assertEquals(pgCube, vm.uiState.value.playbackState)

        // 4. Switch explanation mode, save solution, rename, reopen in a fresh ViewModel
        vm.setExplanationMode(SolverExplanationMode.CONCISE)
        vm.saveCurrentSolution("Sexy Undo")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.savedSolutions.size)
        val savedId = vm.uiState.value.savedSolutions.first().id

        vm.renameSolution(savedId, "Trigger Fix")
        advanceUntilIdle()
        assertEquals("Trigger Fix", vm.uiState.value.savedSolutions.first().name)

        val vm2 = SolverViewModel(repo, animateTurns = false, solveDispatcher = testDispatcher)
        advanceUntilIdle()
        assertEquals(SolverExplanationMode.CONCISE, vm2.uiState.value.explanationMode)
        assertEquals(1, vm2.uiState.value.savedSolutions.size)
        val reopened = vm2.uiState.value.savedSolutions.first()
        vm2.reopenSolution(reopened)
        advanceUntilIdle()
        assertTrue(vm2.uiState.value.solutionVerified)
        assertEquals(pgCube, vm2.uiState.value.originalSolvedState)

        vm2.deleteSolution(savedId)
        advanceUntilIdle()
        assertTrue(vm2.uiState.value.savedSolutions.isEmpty())
    }

    @Test
    fun offlineAssistant_readsLiveSolverContextAndExplainsValidationErrors() = runTest {
        val provider = OfflineSpeedcubingAssistantProvider()
        assertFalse(provider.isCloudConnected)

        val invalidCtx = AssistantContextSnapshot(
            displayVersion = "V1-AP-0.4 Testing",
            solverCubeSize = 3,
            solverIsValid = false,
            solverValidationSummary = "Corner twist sum != 0 (mod 3)",
        )
        val validationReply = provider.respond("Why is my cube invalid?", invalidCtx)
        assertTrue(validationReply.text.contains("Corner twist sum != 0"))
        assertTrue(validationReply.text.contains("Impossible", ignoreCase = true) || validationReply.text.contains("corner twist", ignoreCase = true))

        val solvedCtx = AssistantContextSnapshot(
            displayVersion = "V1-AP-0.4 Testing",
            solverCubeSize = 2,
            solverIsValid = true,
            solverNotation = "U R' U' R",
            solverMoveCount = 4,
            solverCurrentStep = 1,
            solverCurrentMoveText = "R' (Right CCW)",
        )
        val solverReply = provider.respond("Explain solver steps", solvedCtx)
        assertTrue(solverReply.text.contains("2×2"))
        assertTrue(solverReply.text.contains("U R' U' R"))
        assertTrue(solverReply.text.contains("Step 1 of 4"))
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun solverScreen_validatesManualPaintBlocksInvalidSolveAndNavigatesSteps() = runTest {
        val repo = FakeSolverPreferencesRepository()
        val vm = SolverViewModel(repo, animateTurns = false, solveDispatcher = testDispatcher)
        advanceUntilIdle()

        composeTestRule.setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                SolverScreen(
                    uiState = state,
                    viewModel = vm,
                    appearance = CubeAppearanceConfig(),
                    playgroundCubeState = CubeState.solved(3),
                    timerEvent = CubeEvent.THREE,
                    timerScramble = "R U R' U'",
                    onSendStateToPlayground = {},
                    onOpenAssistant = {},
                    onBack = {},
                )
            }
        }

        advanceUntilIdle()
        composeTestRule.waitForIdle()
        // Initially solved & enabled
        composeTestRule.onNodeWithTag("solver_solve_button").performScrollTo().assertIsEnabled()

        // Paint a sticker on Front face with White (creates invalid sticker count -> disables Solve)
        composeTestRule.onNodeWithTag("solver_palette_W").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.onNodeWithTag("solver_sticker_F_0_0").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("solver_solve_button").performScrollTo().assertIsNotEnabled()

        // Undo restores valid solved state
        composeTestRule.onNodeWithTag("solver_undo_paint").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("solver_solve_button").performScrollTo().assertIsEnabled()

        // Import active scramble and solve
        composeTestRule.onNodeWithTag("solver_import_scramble").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("solver_solve_button").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()

        assertTrue(vm.uiState.value.solutionVerified)
        assertEquals(SolverTab.SOLUTION, vm.uiState.value.selectedTab)
        composeTestRule.onNodeWithTag("solver_next_move").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        assertEquals(1, vm.uiState.value.currentStepIndex)

        composeTestRule.onNodeWithTag("solver_prev_move").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        assertEquals(0, vm.uiState.value.currentStepIndex)

        // Check Beginner / Concise mode switch
        composeTestRule.onNodeWithTag("solver_mode_concise").performScrollTo().performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        assertEquals(SolverExplanationMode.CONCISE, vm.uiState.value.explanationMode)

        // Check History empty state
        composeTestRule.onNodeWithTag("solver_tab_history").performClick()
        advanceUntilIdle()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No saved solutions yet").assertIsDisplayed()
    }
}
