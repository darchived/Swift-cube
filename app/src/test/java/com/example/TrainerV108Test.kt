package com.example

import com.example.trainer.DataStoreTrainerProgressRepository
import com.example.trainer.InMemoryTrainerProgressRepository
import com.example.trainer.TrainerCatalog
import com.example.trainer.TrainerCollectionId
import com.example.trainer.TrainerCubeEngine
import com.example.trainer.TrainerCubeState
import com.example.trainer.TrainerFace
import com.example.trainer.TrainerMethodId
import com.example.trainer.TrainerNotationCategory
import com.example.trainer.TrainerPlaybackState
import com.example.trainer.TrainerProgressState
import com.example.trainer.TrainerStickerColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * SWIFT CUBE Trainer v1.0.8-testing verification suite.
 * Audits real mathematical cube transformations, exact collection counts,
 * OLL/PLL starting-state invariants, playback restoration, method independence,
 * notations coverage, and progress persistence serialization.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrainerV108Test {

    @Test
    fun t01_standardOrientation_matchesExactRequiredScheme() {
        val solved = TrainerCubeState.solved(3)
        assertEquals(TrainerStickerColor.YELLOW, solved.sticker(TrainerFace.U, 1, 1))
        assertEquals(TrainerStickerColor.WHITE, solved.sticker(TrainerFace.D, 1, 1))
        assertEquals(TrainerStickerColor.GREEN, solved.sticker(TrainerFace.F, 1, 1))
        assertEquals(TrainerStickerColor.BLUE, solved.sticker(TrainerFace.B, 1, 1))
        assertEquals(TrainerStickerColor.RED, solved.sticker(TrainerFace.R, 1, 1))
        assertEquals(TrainerStickerColor.ORANGE, solved.sticker(TrainerFace.L, 1, 1))
    }

    @Test
    fun t02_all18BaseMoves_satisfyOrderFourAndInverseIdentity() {
        val solved = TrainerCubeState.solved(3)
        val moves = listOf("U", "D", "L", "R", "F", "B", "u", "d", "l", "r", "f", "b", "M", "E", "S", "x", "y", "z")
        moves.forEach { m ->
            val fourTurns = solved.applyMove(m).applyMove(m).applyMove(m).applyMove(m)
            assertEquals("Move $m applied 4 times must return solved", solved, fourTurns)
            val roundTrip = solved.applyMove(m).applyMove("$m'")
            assertEquals("Move $m followed by $m' must return solved", solved, roundTrip)
        }
    }

    @Test
    fun t03_pllCollection_hasExact21UniqueCasesWithVerifiedGroups() {
        val pll = TrainerCatalog.findCollection(TrainerCollectionId.PLL)
        assertTrue(pll.isCompleteStandardSet)
        assertEquals(21, pll.caseCount)
        val ids = pll.allCases.map { it.id }
        assertEquals("PLL must have zero duplicate IDs", 21, ids.toSet().size)
        val groupCounts = pll.groups.associate { it.title to it.cases.size }
        assertEquals(4, groupCounts["Edge cases"])
        assertEquals(12, groupCounts["Adjacent cases"])
        assertEquals(4, groupCounts["Diagonal cases"])
        assertEquals(1, groupCounts["Corner cases"])

        pll.allCases.forEach { c ->
            assertEquals(TrainerCubeEngine.parseMoves(c.alg).size, c.moveCount)
            val start = TrainerCubeEngine.buildStartingState(c)
            assertTrue("${c.name}: Cross must be solved at start", start.isBottomCrossSolved())
            assertTrue("${c.name}: F2L must be solved at start", start.isF2lSolved())
            assertTrue("${c.name}: U must already be yellow at start", start.isTopOriented())
            assertFalse("${c.name}: PLL must be unsolved at start", start.isSolvedUpToAuf())
            val end = start.applyMoves(c.alg)
            assertTrue("${c.name}: must solve up to AUF", end.isSolvedUpToAuf())
        }
    }

    @Test
    fun t04_ollCollection_hasExact57Cases_preservesF2lAndLeavesPllUnsolved() {
        val oll = TrainerCatalog.findCollection(TrainerCollectionId.OLL)
        assertTrue(oll.isCompleteStandardSet)
        assertEquals(57, oll.caseCount)
        assertEquals(57, oll.allCases.map { it.id }.toSet().size)

        oll.allCases.forEach { c ->
            assertEquals(TrainerCubeEngine.parseMoves(c.alg).size, c.moveCount)
            val start = TrainerCubeEngine.buildStartingState(c)
            assertTrue("${c.name}: Cross must be solved at start", start.isBottomCrossSolved())
            assertTrue("${c.name}: F2L must be solved at start", start.isF2lSolved())
            assertFalse("${c.name}: U must NOT be oriented at start", start.isTopOriented())
            val end = start.applyMoves(c.alg)
            assertTrue("${c.name}: Cross must remain solved after OLL", end.isBottomCrossSolved())
            assertTrue("${c.name}: F2L must remain solved after OLL", end.isF2lSolved())
            assertTrue("${c.name}: U must be 100% oriented after OLL", end.isTopOriented())
            assertFalse("${c.name}: PLL must remain UNSOLVED after OLL", end.isSolvedUpToAuf())
        }
    }

    @Test
    fun t05_twoLookCollections_matchExactStandardCounts() {
        val twoOll = TrainerCatalog.findCollection(TrainerCollectionId.TWO_LOOK_OLL)
        assertEquals(10, twoOll.caseCount)
        assertEquals(3, twoOll.groups[0].cases.size)
        assertEquals(7, twoOll.groups[1].cases.size)
        twoOll.allCases.forEach { c ->
            val start = TrainerCubeEngine.buildStartingState(c)
            val end = start.applyMoves(c.alg)
            assertTrue("${c.name}: U must become oriented", end.isTopOriented())
            assertFalse("${c.name}: PLL must remain unsolved", end.isSolvedUpToAuf())
        }

        val twoPll = TrainerCatalog.findCollection(TrainerCollectionId.TWO_LOOK_PLL)
        assertEquals(6, twoPll.caseCount)
        assertEquals(2, twoPll.groups[0].cases.size)
        assertEquals(4, twoPll.groups[1].cases.size)
    }

    @Test
    fun t06_playback_forwardReverseAndReplayRestoreExactCubeStates() {
        val sune = TrainerCatalog.findAlgorithmById("oll_27")!!
        val start = TrainerCubeEngine.buildStartingState(sune)
        val moves = TrainerCubeEngine.parseMoves(sune.alg)
        var pb = TrainerPlaybackState(startState = start, moves = moves, stepIndex = 0)
        assertEquals(start, pb.currentState)
        assertFalse(pb.canReverse)
        assertTrue(pb.canForward)

        pb = pb.forward()
        val afterOne = pb.currentState
        assertNotEquals(start, afterOne)
        assertEquals(1, pb.stepIndex)

        pb = pb.forward()
        assertEquals(2, pb.stepIndex)
        pb = pb.reverse()
        assertEquals(afterOne, pb.currentState)

        while (pb.canForward) pb = pb.forward()
        assertTrue(pb.currentState.isTopOriented())
        assertFalse(pb.currentState.isSolvedUpToAuf())

        pb = pb.replay()
        assertEquals(0, pb.stepIndex)
        assertEquals(start, pb.currentState)
    }

    @Test
    fun t07_fiveMethods_trackProgressStrictlyIndependently() {
        assertEquals(5, TrainerCatalog.methods.size)
        val bm = TrainerCatalog.findMethod(TrainerMethodId.BM)
        val advBm = TrainerCatalog.findMethod(TrainerMethodId.ADV_BM)
        val cfop = TrainerCatalog.findMethod(TrainerMethodId.CFOP)
        val advCfop = TrainerCatalog.findMethod(TrainerMethodId.ADV_CFOP)

        var progress = TrainerProgressState()
        bm.stages.forEach { progress = progress.markMethodStageCompleted(TrainerMethodId.BM, it.id) }
        assertTrue(progress.isMethodCompleted(TrainerMethodId.BM, bm.stages))
        assertFalse(progress.isMethodCompleted(TrainerMethodId.ADV_BM, advBm.stages))
        assertEquals(0, progress.completedStageCount(TrainerMethodId.ADV_BM, advBm.stages))

        cfop.stages.forEach { progress = progress.markMethodStageCompleted(TrainerMethodId.CFOP, it.id) }
        assertTrue(progress.isMethodCompleted(TrainerMethodId.CFOP, cfop.stages))
        assertFalse(progress.isMethodCompleted(TrainerMethodId.ADV_CFOP, advCfop.stages))
        assertEquals(0, progress.completedStageCount(TrainerMethodId.ADV_CFOP, advCfop.stages))
    }

    @Test
    fun t08_notations_coverAllRequiredCategoriesAndRoundTripProgress() {
        val categories = TrainerCatalog.notations.map { it.category }.toSet()
        assertEquals(TrainerNotationCategory.entries.toSet(), categories)

        val original = TrainerProgressState()
            .markAlgorithmCompleted("pll_t")
            .markMethodStageCompleted(TrainerMethodId.BM, "bm_1_daisy")
            .markNotationCompleted("R")
        val encoded = DataStoreTrainerProgressRepository.encode(original)
        val decoded = DataStoreTrainerProgressRepository.decode(encoded)
        assertEquals(original, decoded)
    }
}
