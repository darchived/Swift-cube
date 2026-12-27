package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.LessonTeachingGuide
import com.example.methodbook.MethodBookCatalog
import com.example.methodbook.MethodBookLessonWorkspace
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.methodbook.MethodBookViewModel
import com.example.playground.BuiltInCubePresets
import com.example.playground.CubeAppearanceCache
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeState
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class Phase10LearnBookAuditTest {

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
    fun allLessonsVariantsAlgorithmsAndMixedChallenges_solveMathematicallyToGoal() {
        val lessons = MethodBookCatalog.lessons
        assertTrue("Expected non-empty lessons catalog", lessons.size >= 25)

        lessons.forEach { lesson ->
            val start = CubeState.solved(lesson.cubeSize).applyScramble(lesson.demoSetupNotation)
            val afterDemo = start.applyScramble(lesson.demoAlgorithm)
            val demoResult = CubeGoalEvaluator.evaluate(afterDemo, lesson.demoGoalObjective)
            assertTrue(
                "Lesson ${lesson.id} demo failed goal ${lesson.demoGoalObjective}: ${demoResult.statusLine}",
                demoResult.isSatisfied,
            )

            assertTrue("Lesson ${lesson.id} needs >= 2 challenge variants", lesson.challengeVariants.size >= 2)
            lesson.challengeVariants.forEach { variant ->
                val vStart = CubeState.solved(lesson.cubeSize).applyScramble(variant.setupNotation)
                val vSolved = vStart.applyScramble(variant.internalVerificationSequence)
                val vResult = CubeGoalEvaluator.evaluate(vSolved, variant.objective)
                assertTrue(
                    "Variant ${variant.variantId} failed goal ${variant.objective}: ${vResult.statusLine}",
                    vResult.isSatisfied,
                )
            }

            // Every lesson produces a valid interactive Concept Spotter check
            val spotter = LessonTeachingGuide.buildUnderstandCard(lesson).spotterCheck
            assertTrue("Spotter options invalid in ${lesson.id}", spotter.options.size >= 3)
            assertTrue("Spotter correctIndex out of range in ${lesson.id}", spotter.correctIndex in spotter.options.indices)
        }

        MethodBookCatalog.algorithms.forEach { alg ->
            val start = CubeState.solved(alg.cubeSize).applyScramble(alg.setupNotation)
            val end = start.applyScramble(alg.notation)
            val eval = CubeGoalEvaluator.evaluate(end, alg.expectedPostObjective)
            assertTrue(
                "Algorithm ${alg.id} (${alg.name}) failed post-objective ${alg.expectedPostObjective}: ${eval.statusLine}",
                eval.isSatisfied,
            )
        }

        MethodBookCatalog.mixedChallenges.filter { !it.isRecognitionQuiz }.forEach { mix ->
            val start = CubeState.solved(mix.cubeSize).applyScramble(mix.setupNotation)
            val end = start.applyScramble(mix.internalVerificationSequence)
            val eval = CubeGoalEvaluator.evaluate(end, mix.objective!!)
            assertTrue(
                "Mixed challenge ${mix.id} failed objective ${mix.objective}: ${eval.statusLine}",
                eval.isSatisfied,
            )
        }
    }

    @Test
    fun yellow3DShading_retainsVividLemonYellowLuminanceOnObliqueFaces() {
        val defaultAppearance = BuiltInCubePresets.stickerlessBright.config
        val cache = CubeAppearanceCache(defaultAppearance)
        val baseYellow = Color(CubeColor.YELLOW.argb.toInt())
        // Shaded oblique brightness ~0.68f should stay boosted to >= 0.90f luminance on vivid yellow
        val packed = cache.litColorPacked(baseYellow, brightness = 0.68f)
        val argb = (packed ushr 32).toInt()
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF

        assertTrue("Shaded 3D yellow R dropped too low ($r)", r >= 228)
        assertTrue("Shaded 3D yellow G dropped too low ($g, looks olive)", g >= 210)
        assertTrue("Shaded 3D yellow B too high ($b)", b <= 40)
    }

    @Test
    fun stageA_interactiveSpotterAndObserveLiveSandboxWorkEndToEnd() {
        val prefsRepo = FakeMethodBookPrefsRepo()
        val vm = MethodBookViewModel(prefsRepo)
        val crossLesson = MethodBookCatalog.findLesson("beg_white_cross_align")!!
        vm.openLesson(crossLesson.id)

        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            SwiftCubeTheme(dynamicColor = false) {
                MethodBookLessonWorkspace(
                    lesson = crossLesson,
                    uiState = state,
                    viewModel = vm,
                    appearance = CubeAppearanceConfig(),
                    onSendStateToPlayground = {},
                    onOpenAssistant = {},
                )
            }
        }

        // 1. UNDERSTAND sub-stage: interactive Concept Spotter check & 3D Start/Goal toggle
        composeRule.onNodeWithTag("lesson_understand_spotter_card").performScrollTo().assertIsDisplayed()
        val spotter = LessonTeachingGuide.buildUnderstandCard(crossLesson).spotterCheck
        composeRule.onNodeWithTag("lesson_understand_spotter_opt_${spotter.correctIndex}").performScrollTo().performClick()
        composeRule.onNodeWithTag("lesson_understand_verify").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("VERIFIED").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("lesson_understand_preview_after").performScrollTo().performClick()
        composeRule.onNodeWithTag("lesson_to_observe").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 2. OBSERVE sub-stage: interactive move sandbox mutates state and Reset restores starting state
        val startFacelets = vm.uiState.value.observeSandboxState?.toFaceletStringURFDLB()
        composeRule.onNodeWithTag("lesson_observe_sandbox_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("observe_move_R").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, vm.uiState.value.observeSandboxMoves.size)
        assertNotEquals(startFacelets, vm.uiState.value.observeSandboxState?.toFaceletStringURFDLB())

        composeRule.onNodeWithTag("lesson_observe_reset").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, vm.uiState.value.observeSandboxMoves.size)
        assertEquals(startFacelets, vm.uiState.value.observeSandboxState?.toFaceletStringURFDLB())

        // 3. Advance to DEMONSTRATE sub-stage
        composeRule.onNodeWithTag("lesson_to_demo").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lesson_demo_play").performScrollTo().assertIsDisplayed()
    }

    private class FakeMethodBookPrefsRepo : MethodBookPreferencesRepository {
        private val flow = MutableStateFlow(MethodBookProgressState())
        override val progressState: Flow<MethodBookProgressState> = flow
        override suspend fun saveProgressState(state: MethodBookProgressState) {
            flow.value = state
        }
    }
}
