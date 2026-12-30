package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.ludo.LudoGuidanceController
import com.example.ludo.LudoMessage
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.LessonTeachingGuide
import com.example.methodbook.MethodBookCatalog
import com.example.methodbook.MethodBookLessonWorkspace
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.methodbook.MethodBookViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.playground.BuiltInCubePresets
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeFocusKind
import com.example.playground.CubeFocusMask
import com.example.playground.UnrelatedPiecesMode
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ScramblePreviewMode
import com.example.timer.engine.TouchActivationEvent
import com.example.timer.engine.TwoFingerTouchTracker
import com.example.timer.model.CubeEvent
import com.example.timer.model.TimerBehaviorSettings
import com.example.timer.model.TimerStyleConfig
import com.example.timer.model.TouchActivationMode
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
import com.example.ui.onboarding.SwiftTourSections
import com.example.ui.theme.SwiftCubeTheme
import com.example.ui.tour.HomeTourCatalog
import com.example.model.ThemeMode
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase9FullAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun yellowColor_isTrueYellowAndDistinctFromOrangeAcrossAllColoredPresets() {
        fun rgb(argb: Long): Triple<Int, Int, Int> = Triple(
            ((argb shr 16) and 0xFF).toInt(),
            ((argb shr 8) and 0xFF).toInt(),
            (argb and 0xFF).toInt(),
        )

        val (yr, yg, yb) = rgb(CubeColor.YELLOW.argb)
        val (_, og, _) = rgb(CubeColor.ORANGE.argb)
        assertTrue("Yellow red channel should be bright: $yr", yr >= 240)
        assertTrue("Yellow green channel should be bright (not amber/orange): $yg", yg >= 210)
        assertTrue("Yellow blue channel should be low: $yb", yb <= 60)
        assertTrue("Yellow green ($yg) must stand far apart from Orange green ($og)", (yg - og) >= 90)

        val coloredPresets = BuiltInCubePresets.all.filter { it.id != "cube_mono" }
        coloredPresets.forEach { preset ->
            val (pr, pg, pb) = rgb(preset.config.dColorHex)
            assertTrue("${preset.name} yellow R too low: $pr", pr >= 220)
            assertTrue("${preset.name} yellow G too low (looks orange): $pg", pg >= 195)
            assertTrue("${preset.name} yellow B too high: $pb", pb <= 60)
        }
    }

    @Test
    fun ortegaFocusMask_targetsDominantBottomFaceColorDynamically() {
        val state = CubeState.solved(2)
        // Rotate x so a side color (Green/Blue) moves onto the bottom (D) face.
        val rotated = state.applyScramble("x")
        val expectedDColor = rotated.getSticker(CubeFace.D, 0, 0)
        assertTrue("Expected non-white bottom face after x rotation", expectedDColor != CubeColor.WHITE)
        val mask = CubeFocusMask.computeVisibleMask(
            cubeState = rotated,
            mode = UnrelatedPiecesMode.BLACK,
            focus = CubeFocusKind.ORTEGA_FIRST_FACE,
        )
        assertNotNull(mask)
        val nonNullMask = mask!!
        val visibleColors = buildSet<CubeColor> {
            for (face in CubeFace.entries) {
                for (r in 0 until 2) {
                    for (c in 0 until 2) {
                        if (nonNullMask[face.index * 4 + r * 2 + c]) {
                            add(rotated.getSticker(face, r, c))
                        }
                    }
                }
            }
        }
        assertEquals(setOf(expectedDColor), visibleColors)
    }

    @Test
    fun timerDefaults_defaultPreviewIs2D_andTouchActivationDefaultsToOneFingerWithJsonRoundTrip() {
        assertEquals("2d", TimerStyleConfig().scramblePreviewMode)
        assertEquals(ScramblePreviewMode.TWO_D, ScramblePreviewMode.fromKey(null))
        assertEquals(ScramblePreviewMode.TWO_D, ScramblePreviewMode.fromKey("unknown"))
        assertEquals(ScramblePreviewMode.THREE_D, ScramblePreviewMode.fromKey("3d"))

        val defaults = TimerBehaviorSettings()
        assertEquals(TouchActivationMode.ONE_FINGER, defaults.touchActivationMode)

        val custom = defaults.copy(
            touchActivationMode = TouchActivationMode.TWO_FINGER,
            style = defaults.style.copy(scramblePreviewMode = "3d"),
        )
        val parsed = TimerBehaviorSettings.fromJson(custom.toJson().toString())
        assertEquals(TouchActivationMode.TWO_FINGER, parsed.touchActivationMode)
        assertEquals("3d", parsed.style.scramblePreviewMode)

        val legacyParsed = TimerBehaviorSettings.fromJson("""{"style":{}}""")
        assertEquals("2d", legacyParsed.style.scramblePreviewMode)
        assertEquals(TouchActivationMode.ONE_FINGER, legacyParsed.touchActivationMode)
    }

    @Test
    fun twoFingerTouchTracker_handlesAllSixEdgeCasesCleanly() {
        // 1. Accidental single tap in TWO_FINGER mode emits nothing
        val t1 = TwoFingerTouchTracker(TouchActivationMode.TWO_FINGER)
        assertEquals(TouchActivationEvent.NONE, t1.onPointerState(pressedCount = 1, anyConsumed = false))
        assertEquals(TouchActivationEvent.NONE, t1.onPointerState(pressedCount = 0, anyConsumed = false))
        assertFalse(t1.isEngaged)

        // 2. First finger down ignored, second finger down arms timer
        val t2 = TwoFingerTouchTracker(TouchActivationMode.TWO_FINGER)
        assertEquals(TouchActivationEvent.NONE, t2.onPointerState(pressedCount = 1, anyConsumed = false))
        assertEquals(TouchActivationEvent.PRESS_DOWN, t2.onPointerState(pressedCount = 2, anyConsumed = false))
        assertTrue(t2.isEngaged)

        // 3. Early release of one finger before hold satisfied cancels cleanly
        assertEquals(
            TouchActivationEvent.PRESS_UP_CANCELLED,
            t2.onPointerState(pressedCount = 1, anyConsumed = false, canEarlyCancelOnSingleLift = true),
        )
        assertEquals(TouchActivationEvent.NONE, t2.onPointerState(pressedCount = 0, anyConsumed = false))

        // 4. Both fingers released after hold satisfied triggers clean PRESS_UP start
        val t3 = TwoFingerTouchTracker(TouchActivationMode.TWO_FINGER)
        assertEquals(TouchActivationEvent.NONE, t3.onPointerState(pressedCount = 1, anyConsumed = false))
        assertEquals(TouchActivationEvent.PRESS_DOWN, t3.onPointerState(pressedCount = 2, anyConsumed = false))
        assertEquals(
            TouchActivationEvent.NONE,
            t3.onPointerState(pressedCount = 1, anyConsumed = false, canEarlyCancelOnSingleLift = false),
        )
        assertEquals(TouchActivationEvent.PRESS_UP, t3.onPointerState(pressedCount = 0, anyConsumed = false))

        // 5. Consumed/interrupted event cancels release cleanly
        val t4 = TwoFingerTouchTracker(TouchActivationMode.TWO_FINGER)
        assertEquals(TouchActivationEvent.NONE, t4.onPointerState(pressedCount = 1, anyConsumed = false))
        assertEquals(TouchActivationEvent.PRESS_DOWN, t4.onPointerState(pressedCount = 2, anyConsumed = false))
        assertEquals(TouchActivationEvent.NONE, t4.onPointerState(pressedCount = 2, anyConsumed = true))
        assertEquals(TouchActivationEvent.PRESS_UP_CANCELLED, t4.onPointerState(pressedCount = 0, anyConsumed = false))

        // 6. ONE_FINGER default starts on 1 pointer and releases cleanly
        val t5 = TwoFingerTouchTracker(TouchActivationMode.ONE_FINGER)
        assertEquals(TouchActivationEvent.PRESS_DOWN, t5.onPointerState(pressedCount = 1, anyConsumed = false))
        assertEquals(TouchActivationEvent.PRESS_UP, t5.onPointerState(pressedCount = 0, anyConsumed = false))
    }

    @Test
    fun unifiedTour_v100HasFiveSectionsWithZeroStaleClaims() {
        assertEquals(
            listOf("Dashboard", "Timer", "Play & Solve", "AI & Local Tools", "Settings & Setup"),
            SwiftTourSections.all.map { it.title },
        )
        assertEquals(
            listOf("Dashboard", "Timer", "Play & Solve", "Smart Cube AR", "Tools & Settings"),
            HomeTourCatalog.steps.map { it.title },
        )

        val allCopy = buildString {
            SwiftTourSections.all.forEach {
                append(it.title).append(' ').append(it.body).append(' ').append(it.previewNote).append(' ')
                it.items.forEach { item -> append(item.title).append(' ').append(item.description).append(' ') }
            }
            HomeTourCatalog.steps.forEach {
                append(it.title).append(' ').append(it.description).append(' ').append(it.tip).append(' ')
            }
        }
        assertFalse("Tour must not mention Community", allCopy.contains("Community", ignoreCase = true))
        assertFalse("Tour must not mention Google Sign-In", allCopy.contains("Google Sign-In", ignoreCase = true))
        assertFalse("Tour must not mention Cloud Firestore", allCopy.contains("Firestore", ignoreCase = true))
        assertFalse("Tour must not mention old Auto Track", allCopy.contains("Auto Track", ignoreCase = true))
        assertFalse("Tour must not mention Upcoming", allCopy.contains("Upcoming", ignoreCase = true))
    }

    @Test
    fun ludoGuidanceController_enforcesSequentialSingleMessageQueueAndDeduplication() {
        val spoken = mutableListOf<LudoMessage>()
        val controller = LudoGuidanceController(
            speakAction = { msg, _, _ ->
                spoken += msg
                true
            },
            fallbackScheduler = { _, _ -> {} },
        )

        // Queue 3 messages plus duplicate of message 2
        controller.enqueue("First step: find white edges.")
        controller.enqueue("Second step: align with centers.")
        controller.enqueue("Second step: align with centers.") // duplicate ignored
        controller.enqueue("Third step: turn F2.")

        assertEquals(1, spoken.size)
        assertEquals("First step: find white edges.", controller.state.value.activeMessage?.text)
        assertEquals(2, controller.state.value.pendingCount)

        // Mismatched utterance ID must NOT advance queue
        controller.onUtteranceCompleted("wrong_id")
        assertEquals("First step: find white edges.", controller.state.value.activeMessage?.text)

        // Completing message 1 advances to message 2
        val firstId = controller.state.value.activeMessage!!.id
        controller.onUtteranceCompleted(firstId)
        assertEquals(2, spoken.size)
        assertEquals("Second step: align with centers.", controller.state.value.activeMessage?.text)
        assertEquals(1, controller.state.value.pendingCount)

        // Mute stops speaking without losing active message
        controller.toggleMuted()
        assertTrue(controller.state.value.isMuted)
        assertFalse(controller.state.value.isSpeaking)

        // Skip advances to message 3
        controller.skipCurrent()
        assertEquals("Third step: turn F2.", controller.state.value.activeMessage?.text)
        assertEquals(0, controller.state.value.pendingCount)

        // Stop & clear removes everything
        controller.stopAndClear()
        assertNull(controller.state.value.activeMessage)
        assertEquals(0, controller.state.value.pendingCount)
    }

    @Test
    fun methodBookCurriculum_everyLessonDemoChallengeAndQuizIsMathematicallyValid() {
        val lessons = MethodBookCatalog.lessons
        assertTrue("Expected full Method Book catalog", lessons.size >= 25)

        val failures = mutableListOf<String>()

        for (lesson in lessons) {
            val start = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
            if (!start.validate().isValid) {
                failures += "${lesson.id}: invalid demo start state"
            }
            val demoTokens = lesson.demoAlgorithm.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (demoTokens.isEmpty()) {
                failures += "${lesson.id}: empty demoAlgorithm"
            } else {
                val end = runCatching { start.applyScramble(lesson.demoAlgorithm) }.getOrNull()
                if (end == null || !end.validate().isValid) {
                    failures += "${lesson.id}: demoAlgorithm failed or produced invalid state"
                } else {
                    val goalCheck = CubeGoalEvaluator.evaluate(end, lesson.demoGoalObjective)
                    if (!goalCheck.isSatisfied) {
                        failures += "${lesson.id}: demoAlgorithm did not satisfy ${lesson.demoGoalObjective} (${goalCheck.statusLine})"
                    }
                }
            }

            // Challenge variants
            if (lesson.challengeVariants.isEmpty()) {
                failures += "${lesson.id}: missing challengeVariants"
            }
            for (variant in lesson.challengeVariants) {
                val vStart = MethodBookCatalog.initialState(lesson.cubeSize, variant.setupNotation)
                if (!vStart.validate().isValid) {
                    failures += "${lesson.id}/${variant.variantId}: invalid challenge start state"
                }
                val vEnd = runCatching { vStart.applyScramble(variant.internalVerificationSequence) }.getOrNull()
                if (vEnd == null || !vEnd.validate().isValid) {
                    failures += "${lesson.id}/${variant.variantId}: verification sequence invalid"
                } else {
                    val eval = CubeGoalEvaluator.evaluate(vEnd, variant.objective)
                    if (!eval.isSatisfied) {
                        failures += "${lesson.id}/${variant.variantId}: verification sequence failed ${variant.objective} (${eval.statusLine})"
                    }
                }
                val hints = LessonTeachingGuide.effectiveProgressiveHints(variant)
                hints.forEachIndexed { idx, h ->
                    if (h.startsWith("Inspect target piece positions")) {
                        failures += "${lesson.id}/${variant.variantId}: placeholder hint[$idx] leaked"
                    }
                    if (h.startsWith("Reference sequence:")) {
                        failures += "${lesson.id}/${variant.variantId}: raw spoiler hint[$idx] leaked"
                    }
                }
            }

            // Quiz integrity
            if (lesson.understandingQuestions.isEmpty()) {
                failures += "${lesson.id}: missing understandingQuestions"
            }
            for (q in lesson.understandingQuestions) {
                if (q.correctOptionIndex !in q.options.indices) {
                    failures += "${lesson.id}/${q.id}: invalid correctOptionIndex"
                }
                if (q.options.distinct().size != q.options.size) {
                    failures += "${lesson.id}/${q.id}: duplicate quiz options"
                }
                if (q.explanation.isBlank()) {
                    failures += "${lesson.id}/${q.id}: blank quiz explanation"
                }
            }
        }

        assertTrue("Curriculum audit failures:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun tnoodleScrambleService_generatesDistinctValidUnsolved3x3Scrambles() = runTest {
        val service = ScrambleService()
        val seen = mutableSetOf<String>()
        repeat(10) { idx ->
            val res = service.generate(CubeEvent.THREE)
            assertTrue("TNoodle scramble #$idx failed: $res", res is ScrambleResult.Success)
            val notation = (res as ScrambleResult.Success).notation
            assertTrue("Blank scramble #$idx", notation.isNotBlank())
            val state = CubeState.solved(3).applyScramble(notation)
            assertTrue("Scramble #$idx produced invalid state", state.validate().isValid)
            assertFalse("Scramble #$idx left cube solved", state.isSolved())
            seen += notation
        }
        assertTrue("Expected distinct TNoodle scrambles, got ${seen.size}", seen.size >= 9)
    }

    @Test
    fun methodBookLessonScreen_hasNoContinueButtonOrStageNumberedHeaderAndShowsLudoBar() {
        val lesson = MethodBookCatalog.lessons.first()
        val fakeRepo = object : MethodBookPreferencesRepository {
            private val backing = MutableStateFlow(MethodBookProgressState())
            override val progressState: Flow<MethodBookProgressState> = backing.asStateFlow()
            override suspend fun saveProgressState(state: MethodBookProgressState) {
                backing.value = state
            }
        }
        val vm = MethodBookViewModel(repository = fakeRepo, animateTurns = false)
        vm.openLesson(lesson.id)

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                MethodBookLessonWorkspace(
                    lesson = lesson,
                    uiState = vm.uiState.value,
                    viewModel = vm,
                    appearance = CubeAppearanceConfig(),
                    onSendStateToPlayground = {},
                    onOpenAssistant = {},
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithText("STAGE 1 OF 6", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Continue to Guided Practice", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("ludo_guidance_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("ludo_message_text").assertIsDisplayed()
    }
}
