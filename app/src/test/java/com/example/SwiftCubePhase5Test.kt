package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.methodbook.BeforeAfterMode
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.LearningMethodId
import com.example.methodbook.LessonProgressRecord
import com.example.methodbook.LessonStage
import com.example.methodbook.MasteryStatus
import com.example.methodbook.MethodBookCatalog
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.methodbook.MethodBookScreen
import com.example.methodbook.MethodBookTab
import com.example.methodbook.MethodBookViewModel
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeState
import com.example.ui.AppUiState
import com.example.ui.navigation.SwiftCubeAppShell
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

private class FakeMethodBookPreferencesRepository(
    initial: MethodBookProgressState = MethodBookProgressState(),
) : MethodBookPreferencesRepository {
    private val state = MutableStateFlow(initial)
    override val progressState: Flow<MethodBookProgressState> = state.asStateFlow()

    override suspend fun saveProgressState(state: MethodBookProgressState) {
        this.state.value = state
    }

    fun currentSnapshot(): MethodBookProgressState = state.value
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubePhase5Test {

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
    fun methodBookCatalog_allLessonsAlgorithmsAndChallengesAreMathematicallyValid() {
        assertEquals(5, MethodBookCatalog.orderedMethods.size)
        assertTrue(MethodBookCatalog.lessons.size >= 25)
        assertTrue(MethodBookCatalog.algorithms.size >= 100)
        assertEquals(6, MethodBookCatalog.mixedChallenges.size)
        assertEquals(8, MethodBookCatalog.achievements.size)

        // 1. Every lesson's demoSetupNotation + demoAlgorithm must strictly satisfy demoGoalObjective
        MethodBookCatalog.lessons.forEach { lesson ->
            assertTrue("Lesson ${lesson.id} needs demo steps", lesson.demoSteps.isNotEmpty())
            assertTrue("Lesson ${lesson.id} needs >= 2 challenge variants", lesson.challengeVariants.size >= 2)
            assertTrue("Lesson ${lesson.id} needs understanding questions", lesson.understandingQuestions.isNotEmpty())

            val start = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
            val preEval = CubeGoalEvaluator.evaluate(start, lesson.demoGoalObjective)
            assertFalse(
                "Lesson ${lesson.id} demoSetupNotation should not already satisfy ${lesson.demoGoalObjective}",
                preEval.isSatisfied,
            )

            val afterDemo = start.applyScramble(lesson.demoAlgorithm)
            val postEval = CubeGoalEvaluator.evaluate(afterDemo, lesson.demoGoalObjective)
            assertTrue(
                "Lesson ${lesson.id} demoAlgorithm failed ${lesson.demoGoalObjective}: ${postEval.statusLine}",
                postEval.isSatisfied,
            )

            // Every lesson's ChallengeVariants must start unsatisfied and be strictly satisfied by internalVerificationSequence
            lesson.challengeVariants.forEach { variant ->
                assertTrue("Variant ${variant.variantId} needs 3 progressive hints", variant.progressiveHints.size >= 3)
                val vStart = MethodBookCatalog.initialState(lesson.cubeSize, variant.setupNotation)
                val vPre = CubeGoalEvaluator.evaluate(vStart, variant.objective)
                assertFalse(
                    "Variant ${variant.variantId} started already satisfied!",
                    vPre.isSatisfied,
                )
                val vEnd = vStart.applyScramble(variant.internalVerificationSequence)
                val vPost = CubeGoalEvaluator.evaluate(vEnd, variant.objective)
                assertTrue(
                    "Variant ${variant.variantId} failed verification: ${vPost.statusLine}",
                    vPost.isSatisfied,
                )
            }
        }

        // 2. Every AlgorithmEntry must start unsolved and satisfy expectedPostObjective after executing notation
        MethodBookCatalog.algorithms.forEach { alg ->
            val start = MethodBookCatalog.initialState(alg.cubeSize, alg.setupNotation)
            assertFalse("Alg ${alg.id} setup was already solved", start.isSolved())
            val end = start.applyScramble(alg.notation)
            val eval = CubeGoalEvaluator.evaluate(end, alg.expectedPostObjective)
            assertTrue(
                "Alg ${alg.id} (${alg.name}) did not satisfy ${alg.expectedPostObjective}: ${eval.statusLine}",
                eval.isSatisfied,
            )
        }

        // 3. Every non-quiz MixedChallengeSpec must start unsatisfied and be strictly solved by internalVerificationSequence
        MethodBookCatalog.mixedChallenges.filter { !it.isRecognitionQuiz }.forEach { spec ->
            val obj = spec.objective!!
            val start = MethodBookCatalog.initialState(spec.cubeSize, spec.setupNotation)
            assertFalse("Mixed ${spec.id} started already satisfied", CubeGoalEvaluator.evaluate(start, obj).isSatisfied)
            val end = start.applyScramble(spec.internalVerificationSequence)
            val eval = CubeGoalEvaluator.evaluate(end, obj)
            assertTrue("Mixed ${spec.id} failed verification: ${eval.statusLine}", eval.isSatisfied)
        }
    }

    @Test
    fun masteryProgression_blocksPassiveCompletionRequiresVariedChallengesAndQuiz() = runTest {
        val repo = FakeMethodBookPreferencesRepository()
        val vm = MethodBookViewModel(repo, animateTurns = false, todayProvider = { LocalDate.of(2026, 5, 1) })
        advanceUntilIdle()

        val lessonId = "beg_daisy_cross"
        val lesson = MethodBookCatalog.findLesson(lessonId)!!

        // Step 1: Open & finish Stage A Watch -> ONLY LEARNING (never MASTERED)
        vm.openLesson(lessonId, LessonStage.STAGE_A_WATCH)
        advanceUntilIdle()
        vm.jumpDemoToStep(lesson.demoSteps.size)
        advanceUntilIdle()

        val afterWatch = vm.uiState.value.activeLessonRecord!!
        assertTrue(afterWatch.watchCompleted)
        assertEquals(MasteryStatus.LEARNING, afterWatch.computeMasteryStatus())
        assertTrue(vm.uiState.value.progress.unlockedAchievementIds.isEmpty())

        // Test Before/After mode toggles cleanly without crashing
        vm.setBeforeAfterMode(BeforeAfterMode.AFTER)
        assertTrue(CubeGoalEvaluator.evaluate(vm.uiState.value.currentLessonCubeState, lesson.demoGoalObjective).isSatisfied)
        vm.setBeforeAfterMode(BeforeAfterMode.BEFORE)
        assertFalse(CubeGoalEvaluator.evaluate(vm.uiState.value.currentLessonCubeState, lesson.demoGoalObjective).isSatisfied)
        vm.setBeforeAfterMode(BeforeAfterMode.PLAYBACK)

        // Step 2: Stage B Guided Practice -> wrong move triggers error + undo; completing earns PRACTICING
        vm.selectLessonStage(LessonStage.STAGE_B_GUIDED)
        advanceUntilIdle()

        vm.performGuidedMove("F") // Expected first move is R
        assertTrue(vm.uiState.value.guidedLastWasError)
        assertEquals(1, vm.uiState.value.guidedMistakeCount)
        assertNotNull(vm.uiState.value.guidedWrongMovePendingUndo)

        // Attempting another forward move before undoing mistake keeps reminder active
        vm.performGuidedMove("R")
        assertTrue(vm.uiState.value.guidedLastWasError)

        vm.undoGuidedMistake()
        assertFalse(vm.uiState.value.guidedLastWasError)
        assertNull(vm.uiState.value.guidedWrongMovePendingUndo)

        // Execute exact guided demo sequence
        lesson.demoSteps.forEach { step ->
            vm.performGuidedMove(step.moveToken)
        }
        advanceUntilIdle()
        assertTrue(vm.uiState.value.guidedCompletedThisRun)
        assertEquals(MasteryStatus.PRACTICING, vm.uiState.value.activeLessonRecord!!.computeMasteryStatus())

        // Step 3: Stage C Independent Challenge Variant 1 -> DEMONSTRATING_UNDERSTANDING (NOT yet MASTERED!)
        vm.selectLessonStage(LessonStage.STAGE_C_CHALLENGE)
        advanceUntilIdle()
        vm.selectChallengeVariant(0)
        val v1 = lesson.challengeVariants[0]
        v1.internalVerificationSequence.split(" ").forEach { tok ->
            vm.performChallengeMove(tok)
        }
        advanceUntilIdle()
        assertTrue(vm.uiState.value.challengeCompletedThisRun)
        assertEquals(
            MasteryStatus.DEMONSTRATING_UNDERSTANDING,
            vm.uiState.value.activeLessonRecord!!.computeMasteryStatus(),
        )
        assertTrue("ach_first_independent" in vm.uiState.value.progress.unlockedAchievementIds)
        assertFalse("ach_first_mastered" in vm.uiState.value.progress.unlockedAchievementIds)

        // Step 4: Stage D failed quiz -> NEEDS_REVIEW
        vm.selectLessonStage(LessonStage.STAGE_D_CHECK)
        advanceUntilIdle()
        lesson.understandingQuestions.forEach { q ->
            val wrongIdx = (q.correctOptionIndex + 1) % q.options.size
            vm.selectQuizAnswer(q.id, wrongIdx)
        }
        vm.submitUnderstandingCheck()
        advanceUntilIdle()
        assertEquals(MasteryStatus.NEEDS_REVIEW, vm.uiState.value.activeLessonRecord!!.computeMasteryStatus())

        // Step 5: Complete Stage C Variant 2 + pass Stage D 100% -> EARNS MASTERED!
        vm.selectLessonStage(LessonStage.STAGE_C_CHALLENGE)
        vm.selectChallengeVariant(1)
        val v2 = lesson.challengeVariants[1]
        v2.internalVerificationSequence.split(" ").forEach { tok ->
            vm.performChallengeMove(tok)
        }
        advanceUntilIdle()

        vm.selectLessonStage(LessonStage.STAGE_D_CHECK)
        lesson.understandingQuestions.forEach { q ->
            vm.selectQuizAnswer(q.id, q.correctOptionIndex)
        }
        vm.submitUnderstandingCheck()
        advanceUntilIdle()

        val finalRec = vm.uiState.value.activeLessonRecord!!
        assertEquals(MasteryStatus.MASTERED, finalRec.computeMasteryStatus())
        assertTrue("ach_understanding_proven" in vm.uiState.value.progress.unlockedAchievementIds)
        assertTrue("ach_first_mastered" in vm.uiState.value.progress.unlockedAchievementIds)

        // Step 6: JSON Serialization & DataStore Persistence Round-Trip into fresh ViewModel
        val persistedJson = repo.currentSnapshot().toJsonString()
        val parsedBack = MethodBookProgressState.fromJsonString(persistedJson)
        val freshVm = MethodBookViewModel(
            repository = FakeMethodBookPreferencesRepository(parsedBack),
            animateTurns = false,
            todayProvider = { LocalDate.of(2026, 5, 1) },
        )
        advanceUntilIdle()
        assertEquals(
            MasteryStatus.MASTERED,
            freshVm.uiState.value.progress.lessonProgress[lessonId]?.computeMasteryStatus(),
        )
        assertTrue(freshVm.uiState.value.progress.history.isNotEmpty())
    }

    @Test
    fun algorithmLibraryAndDailyMixedChallenges_trackPracticeFavoritesAndAchievements() = runTest {
        val repo = FakeMethodBookPreferencesRepository()
        val fixedDate = LocalDate.of(2026, 5, 15)
        val vm = MethodBookViewModel(repo, animateTurns = false, todayProvider = { fixedDate })
        advanceUntilIdle()

        // Favorite and practice 3 distinct algorithms to unlock Algorithm Explorer achievement
        val targetAlgs = listOf("trig_sexy", "trig_left_sexy", "ortega_pbl_opp_opp")
        targetAlgs.forEach { algId ->
            val alg = MethodBookCatalog.findAlgorithm(algId)!!
            vm.toggleFavoriteAlgorithm(algId)
            vm.openAlgorithmDetail(algId, startInPractice = true)
            alg.notation.split(" ").forEach { move ->
                vm.performAlgorithmPracticeMove(move)
            }
            assertTrue(vm.uiState.value.algPracticeCompleted)
            vm.closeAlgorithmDetail()
        }
        advanceUntilIdle()
        assertTrue("ach_algorithm_curator" in vm.uiState.value.progress.unlockedAchievementIds)

        // Complete today's Daily Challenge cleanly -> unlocks Daily Challenger achievement
        val daily = vm.uiState.value.dailyChallenge
        vm.openMixedChallenge(daily.id, isDaily = true)
        if (daily.isRecognitionQuiz) {
            vm.selectMixedQuizOption(daily.correctOptionIndex)
            vm.submitMixedQuiz()
        } else {
            daily.internalVerificationSequence.split(" ").forEach { tok ->
                vm.performMixedChallengeMove(tok)
            }
        }
        advanceUntilIdle()
        assertTrue(vm.uiState.value.mixedCompleted)
        assertTrue(vm.uiState.value.todayDateKey in vm.uiState.value.progress.dailyChallengeCompletedDates)
        assertTrue("ach_daily_thinker" in vm.uiState.value.progress.unlockedAchievementIds)
    }

    @Test
    fun offlineAssistant_enforcesZeroSpoilerChallengeCoachingAndReadsLiveMethodBookState() = runTest {
        val provider = OfflineSpeedcubingAssistantProvider()

        val inChallengeCtx = AssistantContextSnapshot(
            displayVersion = "V1-AP-0.5 Testing",
            methodBookCurrentMethod = "CFOP",
            methodBookCurrentLessonTitle = "Free-Pair F2L Insertion (Corner + Edge)",
            methodBookCurrentStage = "Stage C",
            methodBookMasteredCount = 2,
            methodBookTotalLessons = 19,
            methodBookNeedsReviewTitle = "Ortega PBL (Permute Both Layers)",
            methodBookInChallenge = true,
            methodBookChallengeObjective = "Mirrored Left-Slot Pair Insert",
        )

        val spoilerReply = provider.respond("Give me the answer moves to solve challenge", inChallengeCtx)
        assertTrue(spoilerReply.text.contains("Zero Spoiler Policy"))
        assertTrue(spoilerReply.text.contains("will NOT reveal"))
        assertTrue(spoilerReply.actions.any { it.label == "Return to Challenge" })

        val reviewReply = provider.respond("What should I review?", inChallengeCtx)
        assertTrue(reviewReply.text.contains("Ortega PBL"))
        assertTrue(reviewReply.text.contains("2/19"))

        val statusReply = provider.respond("App status & backup", inChallengeCtx)
        assertTrue(statusReply.text.contains("Interactive Method Book (Phase 5)"))
        assertTrue(statusReply.text.contains("2/19 mastered"))
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun methodBookScreen_portraitNavigationLessonStagesAlgorithmsAndChallenges() = runTest {
        val repo = FakeMethodBookPreferencesRepository()
        val vm = MethodBookViewModel(repo, animateTurns = false, todayProvider = { LocalDate.of(2026, 5, 1) })
        advanceUntilIdle()

        composeTestRule.setContent {
            SwiftCubeTheme {
                MethodBookScreen(
                    uiState = vm.uiState.collectAsState().value,
                    viewModel = vm,
                    appearance = CubeAppearanceConfig(),
                    onSendStateToPlayground = {},
                    onOpenAssistant = {},
                    onBack = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Method Book").assertIsDisplayed()
        composeTestRule.onNodeWithTag("method_chip_beginner_lbl").assertIsDisplayed()

        // Switch method track to Other Methods -> Ortega (2x2)
        composeTestRule.onNodeWithTag("method_chip_other_methods").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subtrack_chip_ortega_2x2").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Open Ortega PBL lesson and verify 4-stage UI + 2D/3D toggle + Stage transitions
        composeTestRule.onNodeWithTag("lesson_card_ortega_oll_pbl").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ortega Step 2–3: 2×2 OLL & Simultaneous PBL").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lesson_toggle_2d").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lesson_toggle_2d").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("lesson_to_observe").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lesson_to_demo").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lesson_stage_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("guided_move_R2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("lesson_stage_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("INDEPENDENT CONTROLS (DEMO HIDDEN)").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("lesson_stage_3").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quiz_submit_button").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("lesson_back_button").performClick()
        composeTestRule.waitForIdle()

        // Switch to Algorithms tab -> search for "Sune" -> open OLL 27 -> back
        composeTestRule.onNodeWithTag("method_book_tab_algorithms").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("alg_search_input").performTextInput("Sune")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("alg_card_oll_27").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("OLL 27 · Sune").assertIsDisplayed()
        composeTestRule.onNodeWithTag("alg_detail_back").performClick()
        composeTestRule.waitForIdle()

        // Switch to Challenges & Stats tab -> inspect Daily Challenge & Achievements
        composeTestRule.onNodeWithTag("method_book_tab_challenges").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("daily_challenge_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Skill Achievements", ignoreCase = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h768dp-mdpi")
    fun tabletAppShell_exposesActiveMethodBookEntryPoint() = runTest {
        val repo = FakeMethodBookPreferencesRepository()
        val vm = MethodBookViewModel(repo, animateTurns = false, todayProvider = { LocalDate.of(2026, 5, 1) })
        advanceUntilIdle()

        composeTestRule.setContent {
            SwiftCubeTheme {
                SwiftCubeAppShell(
                    uiState = AppUiState(isLoaded = true, onboardingCompleted = true),
                    onSelectThemeMode = {},
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = {},
                    methodBookViewModel = vm,
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_row_method_book").performScrollTo().assertTextContains("4-stage coach", substring = true)
        composeTestRule.onNodeWithTag("home_row_method_book").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("trainer_home_algorithms").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trainer_home_methods").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trainer_home_notations").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trainer_header_back").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_row_method_book").assertIsDisplayed()
    }
}
