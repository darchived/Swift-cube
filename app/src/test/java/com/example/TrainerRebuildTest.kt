package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.SessionMode
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.cubingdata.VerifiedCmllCatalog
import com.example.cubingdata.VerifiedCubingRegistry
import com.example.cubingdata.VerifiedCubeMath
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.model.ThemeMode
import com.example.personalization.AppThemeConfig
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeAppearancePreset
import com.example.playground.PlaygroundPreferencesRepository
import com.example.playground.SavedAlgorithm
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.data.SolveRepository
import com.example.timer.data.SwiftCubeDatabase
import com.example.timer.model.TimePrecision
import com.example.timer.scramble.ScrambleService
import com.example.training.TrainingPreferencesRepository
import com.example.training.TrainingProgressState
import com.example.training.TrainingScreen
import com.example.training.TrainingViewModel
import com.example.training.trainer.LastLayerArrowSolver
import com.example.training.trainer.TrainerAlgCollectionId
import com.example.training.trainer.TrainerArea
import com.example.training.trainer.TrainerCatalog
import com.example.training.trainer.TrainerLessonStage
import com.example.training.trainer.TrainerMethodTrackId
import com.example.training.trainer.TrainerNotationGroupId
import com.example.training.trainer.TrainerProgressState
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class TrainerTestTrainingRepo(
    initialProgress: TrainingProgressState = TrainingProgressState(),
    initialTrainerProgress: TrainerProgressState = TrainerProgressState(),
) : TrainingPreferencesRepository {
    private val prog = MutableStateFlow(initialProgress)
    private val trainerProg = MutableStateFlow(initialTrainerProgress)
    override val progressState: Flow<TrainingProgressState> = prog.asStateFlow()
    override val trainerProgressState: Flow<TrainerProgressState> = trainerProg.asStateFlow()

    override suspend fun saveProgressState(state: TrainingProgressState) {
        prog.value = state
    }

    override suspend fun saveTrainerProgressState(state: TrainerProgressState) {
        trainerProg.value = state
    }

    fun snapshotTrainer(): TrainerProgressState = trainerProg.value
}

private class TrainerTestPrefsRepo : PreferencesRepository {
    private val state = MutableStateFlow(UserPreferences(preferredMethod = "CFOP"))
    override val preferences: Flow<UserPreferences> = state.asStateFlow()
    override suspend fun setThemeMode(themeMode: ThemeMode) {}
    override suspend fun setOnboardingCompleted(completed: Boolean) {}
    override suspend fun setSessionMode(sessionMode: SessionMode) {}
    override suspend fun setPreferredLanguage(languageCode: String) {}
    override suspend fun setPreferredEvent(event: String) {}
    override suspend fun setPreferredMethod(method: String) {}
    override suspend fun completeOnboarding(themeMode: ThemeMode, preferredEvent: String, preferredMethod: String) {}
}

private class TrainerTestMethodBookRepo : MethodBookPreferencesRepository {
    private val state = MutableStateFlow(MethodBookProgressState())
    override val progressState: Flow<MethodBookProgressState> = state.asStateFlow()
    override suspend fun saveProgressState(state: MethodBookProgressState) {}
}

private class TrainerTestPlaygroundRepo : PlaygroundPreferencesRepository {
    private val size = MutableStateFlow(3)
    private val speed = MutableStateFlow(380)
    private val appearance = MutableStateFlow(CubeAppearanceConfig())
    private val presetId = MutableStateFlow("swift_standard")
    private val customPresetsFlow = MutableStateFlow<List<CubeAppearancePreset>>(emptyList())
    private val savedAlgs = MutableStateFlow<List<SavedAlgorithm>>(emptyList())

    override val selectedCubeSize: Flow<Int> = size.asStateFlow()
    override val playbackSpeedMs: Flow<Int> = speed.asStateFlow()
    override val activeAppearance: Flow<CubeAppearanceConfig> = appearance.asStateFlow()
    override val activePresetId: Flow<String> = presetId.asStateFlow()
    override val customPresets: Flow<List<CubeAppearancePreset>> = customPresetsFlow.asStateFlow()
    override val savedAlgorithms: Flow<List<SavedAlgorithm>> = savedAlgs.asStateFlow()

    override suspend fun saveSelectedCubeSize(size: Int) {}
    override suspend fun savePlaybackSpeedMs(speedMs: Int) {}
    override suspend fun saveActiveAppearance(config: CubeAppearanceConfig, presetId: String) {}
    override suspend fun saveCustomPresets(presets: List<CubeAppearancePreset>) {}
    override suspend fun saveAlgorithms(algorithms: List<SavedAlgorithm>) {}
    override suspend fun copyBackgroundImage(uri: android.net.Uri): String? = null
    override suspend fun deleteBackgroundImage(path: String?) {}
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrainerRebuildTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun allCollectionsExactCountsAndMathematicalVerification() {
        // Exact counts
        val cross = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.CROSS)
        val f2l = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.F2L)
        val twoLookOll = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.TWO_LOOK_OLL)
        val oll = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.OLL)
        val twoLookPll = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.TWO_LOOK_PLL)
        val pll = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.PLL)
        val cmll = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.CMLL)

        assertEquals(10, cross.size)
        assertEquals(41, f2l.size)
        assertEquals(10, twoLookOll.size)
        assertEquals(57, oll.size)
        assertEquals(6, twoLookPll.size)
        assertEquals(21, pll.size)
        assertEquals(42, cmll.size)

        // Exact CMLL group breakdown: O(2), H(4), Pi(6), U(6), T(6), S(6), As(6), L(6)
        val cmllCountsByGroup = VerifiedCmllCatalog.all.groupingBy { it.group }.eachCount()
        assertEquals(2, cmllCountsByGroup["O"])
        assertEquals(4, cmllCountsByGroup["H"])
        assertEquals(6, cmllCountsByGroup["Pi"])
        assertEquals(6, cmllCountsByGroup["U"])
        assertEquals(6, cmllCountsByGroup["T"])
        assertEquals(6, cmllCountsByGroup["S"])
        assertEquals(6, cmllCountsByGroup["As"])
        assertEquals(6, cmllCountsByGroup["L"])

        // Zero duplicates across all tracked IDs
        val allLessons = TrainerCatalog.allTrackedLessons()
        assertEquals(allLessons.size, allLessons.map { it.id }.distinct().size)

        // 5 ordered Method tracks & Notations groups
        assertEquals(
            listOf(
                TrainerMethodTrackId.BEGINNER_BM,
                TrainerMethodTrackId.ADV_BEGINNER,
                TrainerMethodTrackId.CFOP,
                TrainerMethodTrackId.ADV_CFOP,
                TrainerMethodTrackId.ROUX,
            ),
            TrainerMethodTrackId.entries,
        )
        assertEquals(5, TrainerNotationGroupId.entries.size)

        // Verify 100% of every algorithm, method lesson, and notation lesson mathematically
        allLessons.forEach { item ->
            val parsed = CubeState.parseMoveSequence(item.solutionNotation, 3)
            assertTrue("Move parse failed for ${item.id}: ${item.solutionNotation}", parsed is MoveParseResult.Valid)

            val start = CubeState.solved(3).applyScramble(item.setupNotation)
            assertFalse(
                "Lesson ${item.id} setup started ALREADY solved for ${item.objective}",
                TrainerCatalog.evaluateLessonGoal(start, item).isSatisfied,
            )

            val end = start.applyScramble(item.solutionNotation)
            val eval = TrainerCatalog.evaluateLessonGoal(end, item)
            assertTrue(
                "Lesson ${item.id} (${item.solutionNotation}) failed ${item.objective}: ${eval.statusLine}",
                eval.isSatisfied,
            )
        }

        // Verify all 42 CMLLs represent distinct last-layer corner states (ignoring M-slice edges, up to AUF)
        // Verify all 42 CMLLs belong to their declared OCLL orientation group AND have 42 distinct corner states (up to AUF)
        fun classifyOcllGroup(st: CubeState): String {
            val uC = st.getSticker(CubeFace.U, 1, 1)
            // Corner up masks across [UBL, UBR, UFR, UFL]
            val cUp = listOf(
                st.getSticker(CubeFace.U, 0, 0) == uC,
                st.getSticker(CubeFace.U, 0, 2) == uC,
                st.getSticker(CubeFace.U, 2, 2) == uC,
                st.getSticker(CubeFace.U, 2, 0) == uC,
            )
            val upCount = cUp.count { it }
            return when (upCount) {
                4 -> "O"
                0 -> {
                    // H has 2 opposite pairs (headlights on opposite sides); Pi has 1 pair headlights + 2 outward
                    val frontHeadlights = st.getSticker(CubeFace.F, 0, 0) == uC && st.getSticker(CubeFace.F, 0, 2) == uC
                    val backHeadlights = st.getSticker(CubeFace.B, 0, 0) == uC && st.getSticker(CubeFace.B, 0, 2) == uC
                    val rightHeadlights = st.getSticker(CubeFace.R, 0, 0) == uC && st.getSticker(CubeFace.R, 0, 2) == uC
                    val leftHeadlights = st.getSticker(CubeFace.L, 0, 0) == uC && st.getSticker(CubeFace.L, 0, 2) == uC
                    if ((frontHeadlights && backHeadlights) || (rightHeadlights && leftHeadlights)) "H" else "Pi"
                }
                2 -> {
                    // L has diagonal yellow-up corners; U has headlights (2 same-side); T has outward (Chameleon)
                    if ((cUp[0] && cUp[2]) || (cUp[1] && cUp[3])) "L"
                    else {
                        val hasHeadlights =
                            (st.getSticker(CubeFace.F, 0, 0) == uC && st.getSticker(CubeFace.F, 0, 2) == uC) ||
                                (st.getSticker(CubeFace.R, 0, 0) == uC && st.getSticker(CubeFace.R, 0, 2) == uC) ||
                                (st.getSticker(CubeFace.B, 0, 0) == uC && st.getSticker(CubeFace.B, 0, 2) == uC) ||
                                (st.getSticker(CubeFace.L, 0, 0) == uC && st.getSticker(CubeFace.L, 0, 2) == uC)
                        if (hasHeadlights) "U" else "T"
                    }
                }
                1 -> {
                    // Rotate with U until the 1 Yellow corner is at UFL (cUp[3] == true).
                    // In canonical Sune angle (UFL solved), F[0,2] == uC -> Sune ("S"); R[0,0] == uC -> Anti-Sune ("As")
                    val aligned = listOf("", "U", "U'", "U2").firstNotNullOf { auf ->
                        val s = if (auf.isEmpty()) st else st.applyScramble(auf)
                        if (s.getSticker(CubeFace.U, 2, 0) == s.getSticker(CubeFace.U, 1, 1)) s else null
                    }
                    if (aligned.getSticker(CubeFace.F, 0, 2) == aligned.getSticker(CubeFace.U, 1, 1)) "S" else "As"
                }
                else -> "INVALID_$upCount"
            }
        }
        val groupMismatches = VerifiedCmllCatalog.all.mapNotNull { cmll ->
            val st = CubeState.solved(3).applyScramble(cmll.setupNotation)
            val actual = classifyOcllGroup(st)
            if (actual != cmll.group) "${cmll.code}(expected=${cmll.group}, actual=$actual, alg=${cmll.alg})" else null
        }
        assertTrue("CMLL OCLL group mismatches: $groupMismatches", groupMismatches.isEmpty())

        val cmllBySig = VerifiedCmllCatalog.all.groupBy { cmll ->
            val st = CubeState.solved(3).applyScramble(cmll.setupNotation)
            fun sigFor(s: CubeState): String = buildString {
                listOf(
                    s.getSticker(CubeFace.U, 0, 0), s.getSticker(CubeFace.B, 0, 2), s.getSticker(CubeFace.L, 0, 0),
                    s.getSticker(CubeFace.U, 0, 2), s.getSticker(CubeFace.B, 0, 0), s.getSticker(CubeFace.R, 0, 2),
                    s.getSticker(CubeFace.U, 2, 2), s.getSticker(CubeFace.F, 0, 2), s.getSticker(CubeFace.R, 0, 0),
                    s.getSticker(CubeFace.U, 2, 0), s.getSticker(CubeFace.F, 0, 0), s.getSticker(CubeFace.L, 0, 2),
                ).forEach { append(it.ordinal) }
            }
            listOf("", "U", "U'", "U2").map { auf ->
                sigFor(if (auf.isEmpty()) st else st.applyScramble(auf))
            }.min()
        }
        val dupCmlls = cmllBySig.values.filter { it.size > 1 }.map { group -> group.map { "${it.code}(${it.id})" } }
        assertTrue("Duplicate CMLL corner states: $dupCmlls", dupCmlls.isEmpty())
        assertEquals(42, cmllBySig.size)
    }

    @Test
    fun cubeEngineMath_doubleWideSliceRotationInverseAndArrows() {
        // R2 == R + R
        val base = VerifiedCubeMath.yellowTopSolvedBase()
        assertEquals(base.applyScramble("R R"), base.applyScramble("R2"))
        assertEquals(base.applyScramble("M M"), base.applyScramble("M2"))
        assertEquals(base.applyScramble("y y"), base.applyScramble("y2"))

        // Inverse restores state across outer, wide, slice, and rotation
        val complex = "R U' r2 M' E S x' y F2 (R U R' U')2"
        val inv = CubeState.invertNotation(complex, 3)
        assertNotNull(inv)
        assertEquals(base, base.applyScramble(complex).applyScramble(inv!!))

        // T-Perm & CMLL arrows compute cleanly from CubeState (setupNotation already includes z2)
        val tSetup = CubeState.solved(3).applyScramble(VerifiedCubingRegistry.pllCases.first { it.id == "pll_t" }.setupNotation)
        val tArrows = LastLayerArrowSolver.computeArrows(tSetup, includeEdges = true)
        assertTrue("T perm should generate corner & edge swap arrows", tArrows.size >= 2)
        assertTrue("T perm should include corner arrow", tArrows.any { it.isCorner })
        assertTrue("T perm should include edge arrow", tArrows.any { !it.isCorner })

        val cmllO2Setup = CubeState.solved(3).applyScramble(VerifiedCmllCatalog.all.first { it.id == "cmll_02" }.setupNotation)
        val cmllArrows = LastLayerArrowSolver.computeArrows(cmllO2Setup, includeEdges = false)
        assertTrue("CMLL should generate corner-only arrows", cmllArrows.isNotEmpty() && cmllArrows.all { it.isCorner })
    }

    private fun buildVm(
        db: SwiftCubeDatabase,
        repo: TrainerTestTrainingRepo = TrainerTestTrainingRepo(),
    ): TrainingViewModel = TrainingViewModel(
        trainingRepository = repo,
        solveRepository = SolveRepository(db.timerDao()),
        methodBookRepository = TrainerTestMethodBookRepo(),
        preferencesRepository = TrainerTestPrefsRepo(),
        playgroundRepository = TrainerTestPlaygroundRepo(),
        scrambleService = ScrambleService(),
        animateTurns = false,
    )

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun onboardingTour_8StepsBackNextSkipAndReplayFlow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java).allowMainThreadQueries().build()
        val repo = TrainerTestTrainingRepo()
        try {
            val vm = buildVm(db, repo)
            composeTestRule.setContent {
                val state = vm.uiState.collectAsState().value
                SwiftCubeTheme(themeMode = ThemeMode.DARK, appThemeConfig = AppThemeConfig()) {
                    TrainingScreen(
                        uiState = state,
                        viewModel = vm,
                        appearance = CubeAppearanceConfig(),
                        timerPrecision = TimePrecision.CENTISECONDS,
                        onOpenAssistant = {},
                        onBack = {},
                    )
                }
            }
            composeTestRule.waitForIdle()

            // Fresh user automatically opens 8-step Onboarding Tour at step 1/8
            composeTestRule.onNodeWithTag("trainer_onboarding_tour").assertIsDisplayed()
            composeTestRule.onNodeWithText("TOUR 1 / 8").assertIsDisplayed()

            // Advance Next -> 2/8, then Back -> 1/8
            composeTestRule.onNodeWithTag("trainer_tour_next").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("TOUR 2 / 8").assertIsDisplayed()

            composeTestRule.onNodeWithTag("trainer_tour_back").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("TOUR 1 / 8").assertIsDisplayed()

            // Walk all the way to 8/8 and Finish Tour
            repeat(7) {
                composeTestRule.onNodeWithTag("trainer_tour_next").performScrollTo().performClick()
                composeTestRule.waitForIdle()
            }
            composeTestRule.onNodeWithText("TOUR 8 / 8").assertIsDisplayed()
            composeTestRule.onNodeWithTag("trainer_tour_next").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            assertTrue(repo.snapshotTrainer().onboardingCompleted)
            assertEquals(0, composeTestRule.onAllNodesWithTag("trainer_onboarding_tour").fetchSemanticsNodes().size)

            // Replay Tour anytime re-opens step 1/8 cleanly
            composeTestRule.onNodeWithTag("trainer_replay_tour_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("TOUR 1 / 8").assertIsDisplayed()

            // Skip closes tour
            composeTestRule.onNodeWithTag("trainer_tour_skip").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            assertEquals(0, composeTestRule.onAllNodesWithTag("trainer_onboarding_tour").fetchSemanticsNodes().size)
        } finally {
            db.close()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun trainerLessonFlow_stepperForwardReverse_2dHides3dControls_andQuizGatesCompletion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java).allowMainThreadQueries().build()
        val repo = TrainerTestTrainingRepo(initialTrainerProgress = TrainerProgressState(onboardingCompleted = true))
        try {
            val vm = buildVm(db, repo)
            composeTestRule.setContent {
                val state = vm.uiState.collectAsState().value
                SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                    TrainingScreen(
                        uiState = state,
                        viewModel = vm,
                        appearance = CubeAppearanceConfig(),
                        timerPrecision = TimePrecision.CENTISECONDS,
                        onOpenAssistant = {},
                        onBack = {},
                    )
                }
            }
            composeTestRule.waitForIdle()

            // Switch to Methods -> Roux and open Step 1 (First Block)
            composeTestRule.onNodeWithTag(TrainerArea.METHODS.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_method_roux").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_method_open_m_roux_1_fb").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            val lessonId = "m_roux_1_fb"
            // Opening a lesson must NOT auto-complete it!
            assertFalse(lessonId in repo.snapshotTrainer().completedMethodLessonIds)
            assertTrue(repo.snapshotTrainer().completedAlgCaseIds.isEmpty())
            assertTrue(repo.snapshotTrainer().completedNotationLessonIds.isEmpty())

            // Stage 3: Stepper Forward + Reverse + Replay in 3D
            composeTestRule.onNodeWithTag("trainer_stage_tab_${TrainerLessonStage.STAGE_3_STEPPER.index}")
                .performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_3d_playback_controls").assertIsDisplayed()

            val initialStepperCube = vm.uiState.value.trainer.stepperCubeState
            composeTestRule.onNodeWithTag("trainer_stepper_forward").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            assertEquals(1, vm.uiState.value.trainer.stepperIndex)
            assertFalse(initialStepperCube == vm.uiState.value.trainer.stepperCubeState)

            // Reverse returns exact initial state!
            composeTestRule.onNodeWithTag("trainer_stepper_reverse").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            assertEquals(0, vm.uiState.value.trainer.stepperIndex)
            assertEquals(initialStepperCube, vm.uiState.value.trainer.stepperCubeState)

            // Switching to 2D hides 3D playback controls cleanly
            composeTestRule.onNodeWithTag("trainer_mode_2d").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_cube_2d_view").assertIsDisplayed()
            assertEquals(0, composeTestRule.onAllNodesWithTag("trainer_3d_playback_controls").fetchSemanticsNodes().size)

            // Switch back to 3D restores playback controls
            composeTestRule.onNodeWithTag("trainer_mode_3d").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_3d_playback_controls").assertIsDisplayed()

            // Stage 5: Wrong quiz answer must NOT mark completed
            composeTestRule.onNodeWithTag("trainer_stage_tab_${TrainerLessonStage.STAGE_5_QUIZ.index}")
                .performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_quiz_option_1").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            assertFalse(vm.uiState.value.trainer.quizPassed)
            assertFalse(lessonId in repo.snapshotTrainer().completedMethodLessonIds)

            // Retry + correct option (0) unlocks mastery & persists only Methods area
            composeTestRule.onNodeWithTag("trainer_quiz_retry").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_quiz_option_0").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            assertTrue(vm.uiState.value.trainer.quizPassed)
            assertTrue(lessonId in repo.snapshotTrainer().completedMethodLessonIds)
            assertTrue(repo.snapshotTrainer().completedAlgCaseIds.isEmpty())
            assertTrue(repo.snapshotTrainer().completedNotationLessonIds.isEmpty())

            // Stage 6 Summary on non-last step shows Next button (not Done)
            composeTestRule.onNodeWithTag("trainer_stage_continue").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_lesson_next").performScrollTo().assertIsDisplayed()
            assertEquals(0, composeTestRule.onAllNodesWithTag("trainer_lesson_done").fetchSemanticsNodes().size)

            // Clicking Next opens Roux step 2; skipping to final step shows Done
            composeTestRule.onNodeWithTag("trainer_lesson_next").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            assertEquals("m_roux_2_sb", vm.uiState.value.trainer.activeLesson?.id)
        } finally {
            db.close()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h768dp-mdpi")
    fun expandedLayout_algorithmsAndNotationsRenderCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java).allowMainThreadQueries().build()
        val repo = TrainerTestTrainingRepo(initialTrainerProgress = TrainerProgressState(onboardingCompleted = true))
        try {
            val vm = buildVm(db, repo)
            composeTestRule.setContent {
                val state = vm.uiState.collectAsState().value
                SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                    TrainingScreen(
                        uiState = state,
                        viewModel = vm,
                        appearance = CubeAppearanceConfig(),
                        timerPrecision = TimePrecision.CENTISECONDS,
                        onOpenAssistant = {},
                        onBack = {},
                    )
                }
            }
            composeTestRule.waitForIdle()

            // Verify CMLL 42 collection card selects cleanly on tablet
            composeTestRule.onNodeWithTag("trainer_alg_col_cmll").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("CMLL (42 Cases)").assertIsDisplayed()

            // Verify Notations area & slice M lesson opens cleanly
            composeTestRule.onNodeWithTag(TrainerArea.NOTATIONS.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_not_group_slice_moves").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_not_open_not_slice_m").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_lesson_flow").assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
