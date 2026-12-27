package com.example

import com.example.methodbook.MethodBookCatalog
import com.example.methodbook.CubeGoalEvaluator
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.model.CubeEvent
import com.example.timer.scramble.ScrambleResult
import com.example.timer.scramble.ScrambleService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9 regression gate: every learning path must start from a real, valid unsolved
 * cube and every authored demonstration must contain parseable moves. This deliberately
 * covers the complete Method Book catalog, not only Cross/F2L.
 */
class Phase9CubeLearningIntegrityTest {

    @Test
    fun everyLessonStartsFromAValidUnsolvedCubeAndHasValidDemoNotation() {
        val failures = mutableListOf<String>()

        MethodBookCatalog.lessons.forEach { lesson ->
            val start = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
            if (!start.validate().isValid) {
                failures += "${lesson.id}: invalid demo starting cube: ${start.validate().issues.joinToString()}"
            }
            if (start.isSolved()) {
                failures += "${lesson.id}: demo setup produces an already-solved cube"
            }
            when (val parsed = CubeState.parseMoveSequence(lesson.demoAlgorithm, lesson.cubeSize)) {
                is MoveParseResult.Valid -> if (parsed.moves.isEmpty()) {
                    failures += "${lesson.id}: demo algorithm is empty"
                }
                is MoveParseResult.Invalid -> failures += "${lesson.id}: invalid demo algorithm: ${parsed.summary}"
            }

            lesson.challengeVariants.forEach { variant ->
                val challenge = MethodBookCatalog.initialState(lesson.cubeSize, variant.setupNotation)
                if (!challenge.validate().isValid) {
                    failures += "${variant.variantId}: invalid challenge cube: ${challenge.validate().issues.joinToString()}"
                }
                if (challenge.isSolved()) {
                    failures += "${variant.variantId}: challenge setup produces an already-solved cube"
                }
                when (val parsed = CubeState.parseMoveSequence(variant.internalVerificationSequence, lesson.cubeSize)) {
                    is MoveParseResult.Valid -> if (parsed.moves.isEmpty()) {
                        failures += "${variant.variantId}: verification sequence is empty"
                    }
                    is MoveParseResult.Invalid -> failures += "${variant.variantId}: invalid verification sequence: ${parsed.summary}"
                }
            }
        }

        assertTrue(
            "Phase 9 curriculum integrity failures (${failures.size}):\n" + failures.take(100).joinToString("\n"),
            failures.isEmpty(),
        )
    }

    @Test
    fun everyMethodBookAlgorithmStartsFromAValidUnsolvedCubeAndParses() {
        val failures = mutableListOf<String>()
        MethodBookCatalog.algorithms.forEach { algorithm ->
            val start = MethodBookCatalog.initialState(algorithm.cubeSize, algorithm.setupNotation)
            if (!start.validate().isValid) failures += "${algorithm.id}: invalid starting cube"
            if (start.isSolved()) failures += "${algorithm.id}: algorithm setup is solved"
            when (val parsed = CubeState.parseMoveSequence(algorithm.notation, algorithm.cubeSize)) {
                is MoveParseResult.Valid -> if (parsed.moves.isEmpty()) failures += "${algorithm.id}: empty algorithm"
                is MoveParseResult.Invalid -> failures += "${algorithm.id}: ${parsed.summary}"
            }
        }
        assertTrue(
            "Phase 9 algorithm integrity failures (${failures.size}):\n" + failures.take(100).joinToString("\n"),
            failures.isEmpty(),
        )
    }

    @Test
    fun everyLessonDemonstrationActuallyReachesItsDeclaredLearningGoal() {
        val failures = mutableListOf<String>()
        MethodBookCatalog.lessons.forEach { lesson ->
            val start = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
            val afterDemo = start.applyScramble(lesson.demoAlgorithm)
            val result = CubeGoalEvaluator.evaluate(afterDemo, lesson.demoGoalObjective)
            if (!result.isSatisfied) {
                failures += "${lesson.id}: demo does not reach ${lesson.demoGoalObjective}: ${result.statusLine}"
            }
            if (lesson.demoSteps.isEmpty()) failures += "${lesson.id}: no teaching breakdown steps"
            if (lesson.guidedMovePadTokens.isEmpty()) failures += "${lesson.id}: no guided practice move choices"
            if (lesson.challengeVariants.size < 2) failures += "${lesson.id}: fewer than two independent challenge variants"
            if (lesson.understandingQuestions.isEmpty()) failures += "${lesson.id}: no understanding questions"
            lesson.understandingQuestions.forEach { question ->
                if (question.options.size < 2 || question.correctOptionIndex !in question.options.indices) {
                    failures += "${lesson.id}/${question.id}: invalid quiz options or answer index"
                }
                if (question.explanation.isBlank()) failures += "${lesson.id}/${question.id}: missing answer explanation"
            }
        }
        assertTrue(
            "Phase 9 teaching-quality failures (${failures.size}):\n" + failures.take(150).joinToString("\n"),
            failures.isEmpty(),
        )
    }

    @Test
    fun timerDefaultsAndFingerActivationPreferencePersist() {
        val defaults = com.example.timer.model.TimerBehaviorSettings()
        assertTrue("One-finger activation must be the default", defaults.activationFingerCount == 1)
        assertTrue("Inspection should remain enabled by default", defaults.inspectionEnabled)
        assertTrue("2D scramble preview should be the default", defaults.style.scramblePreviewMode == "2d")

        val twoFinger = defaults.copy(activationFingerCount = 2, inspectionEnabled = false)
        val restored = com.example.timer.model.TimerBehaviorSettings.fromJson(twoFinger.toJson().toString())
        assertTrue("Two-finger preference did not persist", restored.activationFingerCount == 2)
        assertTrue("Inspection toggle did not persist", !restored.inspectionEnabled)
        assertTrue("2D preview default was not retained", restored.style.scramblePreviewMode == "2d")
    }

    @Test
    fun freshWcaThreeByThreeScramblesAlwaysProduceNewValidUnsolvedStates() = runBlocking {
        val service = ScrambleService()
        val seen = mutableSetOf<String>()
        repeat(12) { index ->
            val result = service.generate(CubeEvent.THREE)
            assertTrue("TNoodle failed to generate scramble #${index + 1}: $result", result is ScrambleResult.Success)
            val success = result as ScrambleResult.Success
            assertTrue("Scramble #${index + 1} is blank", success.notation.isNotBlank())
            assertTrue("Duplicate fresh scramble at #${index + 1}", seen.add(success.notation))
            val state = CubeState.solved(3).applyScramble(success.notation)
            assertTrue("Scramble #${index + 1} produced invalid cube: ${success.notation}", state.validate().isValid)
            assertFalse("Scramble #${index + 1} left cube solved: ${success.notation}", state.isSolved())
        }
    }
}
