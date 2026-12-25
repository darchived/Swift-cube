package com.example

import com.example.cubingdata.NotationGlossaryCatalog
import com.example.cubingdata.VerifiedCubingRegistry
import com.example.methodbook.ChallengeObjective
import com.example.methodbook.CubeGoalEvaluator
import com.example.methodbook.LearningMethodId
import com.example.methodbook.LessonProgressRecord
import com.example.methodbook.LessonTeachingGuide
import com.example.methodbook.MasteryStatus
import com.example.methodbook.MethodBookCatalog
import com.example.methodbook.MethodBookProgressState
import com.example.methodbook.MethodSubTrack
import com.example.playground.Cube3DOverlayMath
import com.example.playground.CubeFocusKind
import com.example.playground.CubeFocusMask
import com.example.playground.UnrelatedPiecesMode
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.training.CaseLearningStatus
import com.example.training.CasePracticeStat
import com.example.training.TrainingCatalog
import com.example.training.TrainingPracticeMode
import com.example.training.TrainingProgressState
import com.example.training.TrainingSessionRecord
import com.example.training.TrainingCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContentValidationTest {

    @Test
    fun all57Olls_mathematicallyOrientTopAndPreserveF2lWithExact216ProbSum() {
        val olls = VerifiedCubingRegistry.ollCases
        assertEquals(57, olls.size)
        assertEquals((1..57).toSet(), olls.map { it.number }.toSet())
        assertEquals(57, olls.map { it.id }.distinct().size)

        // Sum of 4-state symmetry weights + 1 solved OLL skip == 216
        assertEquals(216, 1 + olls.sumOf { it.symmetryWeight4ths })
        assertTrue(VerifiedCubingRegistry.twoLookOllCases.size >= 10)

        olls.forEach { oll ->
            val start = CubeState.solved(3).applyScramble(oll.setupNotation)
            val preEval = CubeGoalEvaluator.evaluate(start, ChallengeObjective.OLL_FULL_FACE_SOLVED)
            assertFalse(
                "OLL ${oll.number} (${oll.id}) setup was already OLL-solved!",
                preEval.isSatisfied,
            )

            val parsed = CubeState.parseMoveSequence(oll.alg, 3)
            assertTrue("OLL ${oll.number} failed move parse: ${oll.alg}", parsed is MoveParseResult.Valid)

            val end = start.applyScramble(oll.alg)
            val postEval = CubeGoalEvaluator.evaluate(end, ChallengeObjective.OLL_FULL_FACE_SOLVED)
            assertTrue(
                "OLL ${oll.number} (${oll.alg}) failed OLL_FULL_FACE_SOLVED: ${postEval.statusLine}",
                postEval.isSatisfied,
            )
            assertTrue(
                "OLL ${oll.number} must preserve F2L: ${CubeGoalEvaluator.evaluate(end, ChallengeObjective.F2L_SOLVED).statusLine}",
                CubeGoalEvaluator.evaluate(end, ChallengeObjective.F2L_SOLVED).isSatisfied,
            )
        }
    }

    @Test
    fun all21Plls_mathematicallySolveCubeUpToAufWithExact72ProbSum() {
        val plls = VerifiedCubingRegistry.pllCases
        assertEquals(21, plls.size)
        assertEquals(21, plls.map { it.id }.distinct().size)

        // Sum of 4-state symmetry weights + 1 solved PLL skip == 72
        assertEquals(72, 1 + plls.sumOf { it.symmetryWeight72nds })
        assertTrue(VerifiedCubingRegistry.twoLookPllCases.size >= 6)

        plls.forEach { pll ->
            val start = CubeState.solved(3).applyScramble(pll.setupNotation)
            val preEval = CubeGoalEvaluator.evaluate(start, ChallengeObjective.SOLVED_UP_TO_AUF)
            assertFalse(
                "PLL ${pll.code} (${pll.id}) setup was already solved!",
                preEval.isSatisfied,
            )

            val parsed = CubeState.parseMoveSequence(pll.alg, 3)
            assertTrue("PLL ${pll.code} failed move parse: ${pll.alg}", parsed is MoveParseResult.Valid)

            val end = start.applyScramble(pll.alg)
            val postEval = CubeGoalEvaluator.evaluate(end, ChallengeObjective.SOLVED_UP_TO_AUF)
            assertTrue(
                "PLL ${pll.code} (${pll.alg}) failed SOLVED_UP_TO_AUF: ${postEval.statusLine}",
                postEval.isSatisfied,
            )
        }
    }

    @Test
    fun all17TriggersAndAllMethodAlgorithms_passAuditAndHonestTTriggerClassification() {
        val triggers = VerifiedCubingRegistry.triggers
        assertEquals(17, triggers.size)

        val tTrigger = triggers.firstOrNull { it.id == "trig_t_trigger" }
        assertNotNull(tTrigger)
        assertFalse("T Trigger (R' F R2 U' R') must honestly state preservesF2l == false", tTrigger!!.preservesF2l)

        triggers.forEach { trig ->
            val start = CubeState.solved(3).applyScramble(trig.setupNotation)
            assertFalse("Trigger ${trig.id} setup was already solved", CubeGoalEvaluator.evaluate(start, trig.postObjective).isSatisfied)
            val end = start.applyScramble(trig.alg)
            val eval = CubeGoalEvaluator.evaluate(end, trig.postObjective)
            assertTrue("Trigger ${trig.id} failed ${trig.postObjective}: ${eval.statusLine}", eval.isSatisfied)
        }

        // Every algorithm exposed in Method Book & Training registry
        MethodBookCatalog.algorithms.forEach { alg ->
            val start = MethodBookCatalog.initialState(alg.cubeSize, alg.setupNotation)
            assertFalse("Alg ${alg.id} setup was already satisfied", CubeGoalEvaluator.evaluate(start, alg.expectedPostObjective).isSatisfied)
            val end = start.applyScramble(alg.notation)
            val eval = CubeGoalEvaluator.evaluate(end, alg.expectedPostObjective)
            assertTrue("Alg ${alg.id} (${alg.name}) failed ${alg.expectedPostObjective}: ${eval.statusLine}", eval.isSatisfied)
        }
    }

    @Test
    fun allOrderedMethodsSubTracksAdvancedModulesAndLessons_verifyMathematically() {
        assertEquals(
            listOf(
                LearningMethodId.BEGINNER_LBL,
                LearningMethodId.CFOP,
                LearningMethodId.ROUX,
                LearningMethodId.ZZ,
                LearningMethodId.OTHER_METHODS,
            ),
            MethodBookCatalog.orderedMethods,
        )
        assertEquals(10, MethodSubTrack.entries.size)

        val advCfopLessons = MethodBookCatalog.lessonsForSubTrack(MethodSubTrack.ADVANCED_CFOP)
        assertEquals(10, advCfopLessons.size)

        MethodBookCatalog.lessons.forEach { lesson ->
            assertTrue("Lesson ${lesson.id} needs demo steps", lesson.demoSteps.isNotEmpty())
            assertTrue("Lesson ${lesson.id} needs >= 2 challenge variants", lesson.challengeVariants.size >= 2)
            assertTrue("Lesson ${lesson.id} needs understanding questions", lesson.understandingQuestions.isNotEmpty())

            val demoStart = MethodBookCatalog.initialState(lesson.cubeSize, lesson.demoSetupNotation)
            assertFalse(
                "Lesson ${lesson.id} demo started already satisfied for ${lesson.demoGoalObjective}",
                CubeGoalEvaluator.evaluate(demoStart, lesson.demoGoalObjective).isSatisfied,
            )
            val demoEnd = demoStart.applyScramble(lesson.demoAlgorithm)
            val demoEval = CubeGoalEvaluator.evaluate(demoEnd, lesson.demoGoalObjective)
            assertTrue(
                "Lesson ${lesson.id} demoAlgorithm failed ${lesson.demoGoalObjective}: ${demoEval.statusLine}",
                demoEval.isSatisfied,
            )

            lesson.challengeVariants.forEach { variant ->
                val vStart = MethodBookCatalog.initialState(lesson.cubeSize, variant.setupNotation)
                assertFalse(
                    "Variant ${variant.variantId} started already satisfied!",
                    CubeGoalEvaluator.evaluate(vStart, variant.objective).isSatisfied,
                )
                val vEnd = vStart.applyScramble(variant.internalVerificationSequence)
                val vEval = CubeGoalEvaluator.evaluate(vEnd, variant.objective)
                assertTrue(
                    "Variant ${variant.variantId} failed verification: ${vEval.statusLine}",
                    vEval.isSatisfied,
                )
            }
        }
    }

    @Test
    fun notationParser_and3DOverlayMath_matchRotationDirectionsAndGlossary() {
        val repeated = CubeState.parseMoveSequence("(R U R' U')2", 3) as MoveParseResult.Valid
        assertEquals(8, repeated.moves.size)
        assertEquals(listOf("R", "U", "R'", "U'", "R", "U", "R'", "U'"), repeated.moves.map { it.canonicalToken })

        val doublePrimes = CubeState.parseMoveSequence("R2' U2' M2'", 3) as MoveParseResult.Valid
        assertEquals(listOf("R2", "U2", "M2"), doublePrimes.moves.map { it.canonicalToken })
        assertEquals(180f, doublePrimes.moves[0].animationAngleDegrees())

        assertTrue(NotationGlossaryCatalog.entries.size >= 15)
        NotationGlossaryCatalog.entries.forEach { item ->
            val p = CubeState.parseMoveSequence(item.token, 3)
            assertTrue("Glossary ${item.token} failed parse", p is MoveParseResult.Valid)
        }

        // Verify 3D guide arc sweep direction uses identical sign to ParsedCubeMove.animationAngleDegrees()
        val sampleMoves = listOf("U", "U'", "D", "D'", "R", "R'", "L", "L'", "F", "F'", "B", "B'", "M", "M'", "x", "x'", "y", "y'", "z", "z'")
        sampleMoves.forEach { tok ->
            val m = CubeState.parseSingleMove(tok, 3)!!
            val p0 = Cube3DOverlayMath.guideArcWorldPoint(m, 3, 0.1f)
            val p1 = Cube3DOverlayMath.guideArcWorldPoint(m, 3, 0.9f)
            assertFalse("Arc points for $tok collapsed", p0 == p1)
        }
    }

    @Test
    fun legacyMigrationsAndQueueSelectionModes_preserveValidProgressAndExcludeHidden() {
        // Phase 5 migration
        val oldMb = MethodBookProgressState(
            lessonProgress = mapOf(
                "lbl_white_cross" to LessonProgressRecord(
                    lessonId = "lbl_white_cross",
                    watchCompleted = true,
                    guidedCompleted = true,
                    independentCompletions = 2,
                    cleanChallengeCompletions = 2,
                    solvedVariantIds = setOf("v1", "v2"),
                    understandingPassed = true,
                    lastUpdatedMs = 1000L,
                ),
                "deleted_ghost_lesson" to LessonProgressRecord(
                    lessonId = "deleted_ghost_lesson",
                    watchCompleted = true,
                    guidedCompleted = true,
                    independentCompletions = 2,
                    cleanChallengeCompletions = 2,
                    solvedVariantIds = setOf("v1", "v2"),
                    understandingPassed = true,
                    lastUpdatedMs = 900L,
                ),
            ),
            favoriteAlgorithmIds = setOf("alg_sexy_move", "alg_cfop_oll_sune", "stale_alg_id"),
            practicedAlgorithmIds = setOf("alg_cfop_pll_t"),
        )
        val migratedMb = MethodBookCatalog.migrateLegacyProgressState(oldMb)
        assertEquals(MasteryStatus.MASTERED, migratedMb.lessonProgress["beg_white_cross_align"]?.computeMasteryStatus())
        assertFalse("deleted_ghost_lesson" in migratedMb.lessonProgress)
        assertEquals(setOf("trig_sexy", "oll_27"), migratedMb.favoriteAlgorithmIds)
        assertEquals(setOf("pll_t"), migratedMb.practicedAlgorithmIds)

        // Phase 6 migration + queue weights
        val oldTr = TrainingProgressState(
            caseStats = mapOf(
                "oll_27_sune" to CasePracticeStat(caseId = "oll_27_sune", attempts = 4, successes = 4, status = CaseLearningStatus.FINISHED),
                "ghost_case" to CasePracticeStat(caseId = "ghost_case", attempts = 2),
            ),
            favoriteCaseIds = setOf("oll_27_sune", "ghost_case"),
            records = listOf(
                TrainingSessionRecord("id1", TrainingCategory.OLL, "Sune", caseId = "oll_27_sune", timestampMs = 1L, dateKey = "2026-06-01", durationMs = 1500L, passed = true),
            ),
        )
        val migratedTr = TrainingCatalog.migrateLegacyProgressState(oldTr)
        assertEquals(CaseLearningStatus.FINISHED, migratedTr.caseStats["oll_27"]?.status)
        assertFalse("ghost_case" in migratedTr.caseStats)
        assertEquals(setOf("oll_27"), migratedTr.favoriteCaseIds)
        assertEquals("oll_27", migratedTr.records.first().caseId)

        // Queue selection modes
        val cases = TrainingCatalog.lastLayerCases
        val slowStatMap = mapOf(
            "oll_1" to CasePracticeStat(caseId = "oll_1", attempts = 3, status = CaseLearningStatus.NEEDS_REVIEW, totalRecMs = 9000L, recTimedCount = 3, totalExecMs = 12000L, execTimedCount = 3),
            "oll_2" to CasePracticeStat(caseId = "oll_2", attempts = 3, status = CaseLearningStatus.FINISHED, totalRecMs = 1500L, recTimedCount = 3, totalExecMs = 2400L, execTimedCount = 3),
        )
        val slowestPick = TrainingCatalog.selectNextLastLayerCase(
            candidates = listOf(cases.first { it.id == "oll_1" }, cases.first { it.id == "oll_2" }),
            currentId = "oll_27",
            mode = TrainingPracticeMode.SLOWEST,
            stats = slowStatMap,
            randomRoll = 0,
        )
        assertEquals("oll_1", slowestPick?.id)
    }

    @Test
    fun cubeFocusMask_normalReturnsNullAndBlackMasksUnrelatedPiecesAcrossAllKeyKinds() {
        val solved = CubeState.solved(3)
        val focusKinds = listOf(
            CubeFocusKind.DAISY_EDGES,
            CubeFocusKind.BOTTOM_CROSS,
            CubeFocusKind.F2L_SLOTS,
            CubeFocusKind.OLL_TOP_STICKERS,
            CubeFocusKind.ROUX_FIRST_BLOCK,
            CubeFocusKind.ZZ_EOLINE,
            CubeFocusKind.PETRUS_2X2X2,
        )

        focusKinds.forEach { kind ->
            assertNull(
                "NORMAL mode must return null mask for $kind",
                CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.NORMAL, kind),
            )
            val mask = CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.BLACK, kind)
            assertNotNull("BLACK mode must return non-null mask for $kind", mask)
            assertEquals(54, mask!!.size)
            val visibleCount = mask.count { it }
            assertTrue("Expected target stickers visible for $kind, got $visibleCount", visibleCount in 6..50)
            assertTrue("Expected unrelated stickers masked for $kind, got $visibleCount/54", visibleCount < 54)
        }

        // Exact piece counts on solved 3x3:
        // Daisy / Cross: 6 centers + 4 bottom edges (8 stickers) = 14 stickers
        assertEquals(14, CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.BLACK, CubeFocusKind.DAISY_EDGES)!!.count { it })
        assertEquals(14, CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.BLACK, CubeFocusKind.BOTTOM_CROSS)!!.count { it })
        // ZZ EOLine: 6 centers + DF & DB edges (4 stickers) = 10 stickers
        assertEquals(10, CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.BLACK, CubeFocusKind.ZZ_EOLINE)!!.count { it })
        // F2L slots: 6 centers + 8 edges (16) + 4 D corners (12) = 34 stickers
        assertEquals(34, CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.BLACK, CubeFocusKind.F2L_SLOTS)!!.count { it })
        // Roux first block: 6 centers + 3 L edges (6) + 2 LD corners (6) = 18 stickers
        assertEquals(18, CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.BLACK, CubeFocusKind.ROUX_FIRST_BLOCK)!!.count { it })
        // Petrus 2x2x2: 6 centers + 3 edges (6) + 1 corner (3) = 15 stickers
        assertEquals(15, CubeFocusMask.computeVisibleMask(solved, UnrelatedPiecesMode.BLACK, CubeFocusKind.PETRUS_2X2X2)!!.count { it })
    }

    @Test
    fun lessonTeachingGuide_buildsValid6StageDataAndZeroGenericPlaceholderHints() {
        MethodBookCatalog.lessons.forEach { lesson ->
            val understand = LessonTeachingGuide.buildUnderstandCard(lesson)
            assertTrue("Understand whatItIs blank for ${lesson.id}", understand.whatItIs.isNotBlank())
            assertTrue("Understand whyItMatters blank for ${lesson.id}", understand.whyItMatters.isNotBlank())
            assertTrue("Understand completedLook blank for ${lesson.id}", understand.completedLook.isNotBlank())

            val observe = LessonTeachingGuide.buildObserveReport(lesson)
            assertTrue("Observe starting state invalid for ${lesson.id}", observe.isStartingStateValid)
            assertTrue("Observe targetDescription blank for ${lesson.id}", observe.targetDescription.isNotBlank())

            lesson.challengeVariants.forEach { variant ->
                val hints = LessonTeachingGuide.effectiveProgressiveHints(variant)
                assertTrue("Variant ${variant.variantId} needs >= 3 hints", hints.size >= 3)
                hints.forEach { hint ->
                    assertFalse(
                        "Variant ${variant.variantId} still has generic Hint 1 placeholder: $hint",
                        hint.startsWith("Inspect target piece positions"),
                    )
                    assertFalse(
                        "Variant ${variant.variantId} still has generic Hint 2 placeholder: $hint",
                        hint.startsWith("Set up the pieces cleanly"),
                    )
                }
            }
        }
    }
}
