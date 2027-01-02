package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.SessionMode
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.cubingdata.VerifiedCubeMath
import com.example.cubingdata.VerifiedOllCatalog
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.model.ThemeMode
import com.example.personalization.AppThemeConfig
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeAppearancePreset
import com.example.playground.PlaygroundPreferencesRepository
import com.example.playground.SavedAlgorithm
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.data.SolveRepository
import com.example.timer.data.SwiftCubeDatabase
import com.example.timer.model.TimePrecision
import com.example.timer.scramble.ScrambleService
import com.example.training.TrainingPreferencesRepository
import com.example.training.TrainingProgressState
import com.example.training.TrainingScreen
import com.example.training.TrainingViewModel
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

private class Phase13TrainingRepo(
    initialTrainerProgress: TrainerProgressState = TrainerProgressState(onboardingCompleted = true),
) : TrainingPreferencesRepository {
    private val prog = MutableStateFlow(TrainingProgressState())
    private val trainerProg = MutableStateFlow(initialTrainerProgress)
    override val progressState: Flow<TrainingProgressState> = prog.asStateFlow()
    override val trainerProgressState: Flow<TrainerProgressState> = trainerProg.asStateFlow()
    override suspend fun saveProgressState(state: TrainingProgressState) {
        prog.value = state
    }

    override suspend fun saveTrainerProgressState(state: TrainerProgressState) {
        trainerProg.value = state
    }
}

private class Phase13PrefsRepo : PreferencesRepository {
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

private class Phase13MethodBookRepo : MethodBookPreferencesRepository {
    private val state = MutableStateFlow(MethodBookProgressState())
    override val progressState: Flow<MethodBookProgressState> = state.asStateFlow()
    override suspend fun saveProgressState(state: MethodBookProgressState) {}
}

private class Phase13PlaygroundRepo : PlaygroundPreferencesRepository {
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
class Phase13TrainerAuditTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildVm(db: SwiftCubeDatabase): TrainingViewModel = TrainingViewModel(
        trainingRepository = Phase13TrainingRepo(),
        solveRepository = SolveRepository(db.timerDao()),
        methodBookRepository = Phase13MethodBookRepo(),
        preferencesRepository = Phase13PrefsRepo(),
        playgroundRepository = Phase13PlaygroundRepo(),
        scrambleService = ScrambleService(),
        animateTurns = false,
    )

    @Test
    fun exactYellowTopOrientationAndWideMoveCounts() {
        val base = VerifiedCubeMath.yellowTopSolvedBase()
        assertEquals(CubeColor.YELLOW, base.getSticker(CubeFace.U, 1, 1))
        assertEquals(CubeColor.WHITE, base.getSticker(CubeFace.D, 1, 1))
        assertEquals(CubeColor.GREEN, base.getSticker(CubeFace.F, 1, 1))
        assertEquals(CubeColor.BLUE, base.getSticker(CubeFace.B, 1, 1))
        assertEquals(CubeColor.RED, base.getSticker(CubeFace.R, 1, 1))
        assertEquals(CubeColor.ORANGE, base.getSticker(CubeFace.L, 1, 1))

        val rotationLessons = TrainerCatalog.notationLessonsByGroup[TrainerNotationGroupId.ROTATIONS].orEmpty()
        assertTrue(rotationLessons.isNotEmpty())
        rotationLessons.forEach { lesson ->
            val post = TrainerCatalog.lessonPostState(lesson)
            assertEquals(CubeColor.YELLOW, post.getSticker(CubeFace.U, 1, 1))
            assertEquals(CubeColor.GREEN, post.getSticker(CubeFace.F, 1, 1))
            assertTrue("Rotation lesson ${lesson.id} should restore solved state", post.isSolved())
        }

        assertEquals(10, TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.CROSS).size)
        assertEquals(41, TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.F2L).size)
        assertEquals(10, TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.TWO_LOOK_OLL).size)
        assertEquals(57, TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.OLL).size)
        assertEquals(6, TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.TWO_LOOK_PLL).size)
        assertEquals(21, TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.PLL).size)
        assertEquals(42, TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.CMLL).size)
        assertEquals(5, TrainerMethodTrackId.entries.size)

        val wideTokens = TrainerCatalog.notationLessonsByGroup[TrainerNotationGroupId.WIDE_MOVES].orEmpty()
            .map { it.solutionNotation.trim() }
        listOf("r", "u", "f", "l", "d", "b").forEach { token ->
            assertTrue("WIDE_MOVES missing $token (found: $wideTokens)", wideTokens.contains(token))
        }
    }

    @Test
    fun all57OllAndTwoLookOll_leaveUnsolvedPllAndMatchContinuation_withHtmlGrouping() {
        val twoLookOll = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.TWO_LOOK_OLL)
        val twoLookGroups = twoLookOll.map { it.groupLabel }.distinct()
        assertEquals(listOf("Step 1 — Make the Cross", "Step 2 — Cross Cases"), twoLookGroups)

        val pll = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.PLL)
        val pllGroups = pll.map { it.groupLabel }.distinct()
        assertEquals(listOf("Edge cases", "Adjacent", "G Perms", "Diagonal"), pllGroups)

        val ollLessons = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.OLL)
        assertEquals(57, ollLessons.size)
        assertEquals(57, VerifiedOllCatalog.all.size)

        val initialSignatures = mutableSetOf<String>()
        ollLessons.forEach { lesson ->
            val start = TrainerCatalog.initialCubeState(lesson.setupNotation)
            val sig = buildString {
                CubeFace.entries.forEach { face ->
                    for (r in 0..2) {
                        for (c in 0..2) {
                            append(start.getSticker(face, r, c).ordinal)
                        }
                    }
                }
            }
            assertTrue("Duplicate initial cube state detected for ${lesson.id}", initialSignatures.add(sig))

            val post = TrainerCatalog.lessonPostState(lesson)
            assertTrue(
                "${lesson.id} post-OLL must satisfy OLL_FULL_FACE_SOLVED",
                CubeGoalEvaluator.evaluate(post, ChallengeObjective.OLL_FULL_FACE_SOLVED).isSatisfied,
            )
            assertTrue(
                "${lesson.id} post-OLL must preserve F2L_SOLVED",
                CubeGoalEvaluator.evaluate(post, ChallengeObjective.F2L_SOLVED).isSatisfied,
            )
            assertFalse(
                "${lesson.id} post-OLL must NOT already be solved up to AUF",
                CubeGoalEvaluator.evaluate(post, ChallengeObjective.SOLVED_UP_TO_AUF).isSatisfied,
            )

            val match = VerifiedCubeMath.matchPostOllPll(post)
            assertNotNull("${lesson.id} must match a non-trivial PLL continuation", match)
            val finalState = post.applyScramble(match!!.fullMovesNotation)
            assertTrue(
                "${lesson.id} -> ${match.pllCase.code} (${match.fullMovesNotation}) must solve up to AUF",
                CubeGoalEvaluator.evaluate(finalState, ChallengeObjective.SOLVED_UP_TO_AUF).isSatisfied,
            )
        }
    }

    @Test
    fun launcherForegroundDrawableLoadsCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resId = context.resources.getIdentifier("ic_launcher_foreground", "drawable", context.packageName)
        assertTrue("ic_launcher_foreground resource missing", resId != 0)
        assertNotNull(ContextCompat.getDrawable(context, resId))
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun ollToPllContinuation_dotAndSune_andHtmlBackNavigation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val vm = buildVm(db)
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

            // Collections Grid -> open 2-Look OLL -> back to Collections
            composeTestRule.onNodeWithTag("trainer_alg_col_two_look_oll").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_alg_back_collections").assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()

            // Re-open 2-Look OLL and verify Dot OLL (oll_2) continuation flow
            composeTestRule.onNodeWithTag("trainer_alg_col_two_look_oll").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_case_card_alg_2oll_oll_2").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("trainer_lesson_counter").assertIsDisplayed()
            composeTestRule.onNodeWithText("1 of 10").assertIsDisplayed()

            // Step to end of Dot OLL Stage 3
            composeTestRule.onNodeWithTag("trainer_stage_tab_${TrainerLessonStage.STAGE_3_STEPPER.index}")
                .performScrollTo().performClick()
            composeTestRule.waitForIdle()
            val dotTokens = vm.uiState.value.trainer.stepperMoves.size
            vm.trainerStepperJumpTo(dotTokens)
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("trainer_post_oll_banner").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText("OLL is complete — the cube is not solved yet").assertIsDisplayed()
            composeTestRule.onNodeWithTag("trainer_continue_to_pll").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            val dotCont = vm.uiState.value.trainer.pllContinuation
            assertNotNull(dotCont)
            vm.trainerSetPllContPracticeMode(true)
            composeTestRule.waitForIdle()
            dotCont!!.match.fullMovesNotation.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { token ->
                vm.trainerPllContMove(token)
            }
            composeTestRule.waitForIdle()
            assertTrue(vm.uiState.value.trainer.pllContinuation!!.practiceSolved)

            // Exit continuation, pass Stage 5 Quiz to unlock Stage 6 Summary, then test Next & Previous
            vm.trainerExitPllContinuation()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_stage_tab_${TrainerLessonStage.STAGE_5_QUIZ.index}")
                .performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_quiz_option_0").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_stage_tab_${TrainerLessonStage.STAGE_6_SUMMARY.index}")
                .performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_lesson_next").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("2 of 10").assertIsDisplayed()
            composeTestRule.onNodeWithTag("trainer_stage_tab_${TrainerLessonStage.STAGE_5_QUIZ.index}")
                .performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_quiz_option_0").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_stage_tab_${TrainerLessonStage.STAGE_6_SUMMARY.index}")
                .performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_lesson_previous").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("1 of 10").assertIsDisplayed()

            // Verify Sune (oll_27) continuation flow directly
            val twoLookTrack = TrainerCatalog.lessonsForCollection(TrainerAlgCollectionId.TWO_LOOK_OLL)
            val suneLesson = twoLookTrack.first { it.id == "alg_2oll_oll_27" }
            vm.openTrainerLesson(suneLesson, twoLookTrack)
            vm.selectTrainerStage(TrainerLessonStage.STAGE_3_STEPPER)
            vm.trainerStepperJumpTo(vm.uiState.value.trainer.stepperMoves.size)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_continue_to_pll").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            val suneCont = vm.uiState.value.trainer.pllContinuation
            assertNotNull(suneCont)
            vm.trainerSetPllContPracticeMode(true)
            suneCont!!.match.fullMovesNotation.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { token ->
                vm.trainerPllContMove(token)
            }
            composeTestRule.waitForIdle()
            assertTrue(vm.uiState.value.trainer.pllContinuation!!.practiceSolved)

            // Exit PLL continuation and close active lesson via real Back button, then verify Methods list/detail back
            composeTestRule.onNodeWithTag("trainer_lesson_back").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_lesson_back").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(TrainerArea.METHODS.testTag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_method_roux").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_method_back_list").performScrollTo().assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_method_roux").performScrollTo().assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
