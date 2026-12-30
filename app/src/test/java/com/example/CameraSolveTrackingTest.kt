package com.example

import android.os.Looper
import com.example.cameratimer.CameraSolveModePhase
import com.example.cameratimer.CameraSolveRecord
import com.example.cameratimer.CameraSolveRepository
import com.example.cameratimer.CameraTimerViewModel
import com.example.cameratimer.CfopStage
import com.example.cameratimer.HandMotionSnapshot
import com.example.cameratimer.LiveSolveAnalyzer
import com.example.cameratimer.NativeOpticalHandMotionTracker
import com.example.cameratimer.ObservedFaceSnapshot
import com.example.cameratimer.PhysicalCubeMoveRecognizer
import com.example.cameratimer.RecognitionOutput
import com.example.cameratimer.RecognitionState
import com.example.cameratimer.RecognizedMoveEvent
import com.example.cameratimer.TemporalStickerSmoother
import com.example.cameratimer.TrackingEventType
import com.example.solver.ClassifiedSticker
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import com.example.timer.model.SolvePenalty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameraSolveTrackingTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun faceSnapshot(
        colors: List<CubeColor>,
        timestampMs: Long,
        confidence: Float = 0.92f,
        brightness: Float = 0.55f,
        centroidX: Float = 0.5f,
        centroidY: Float = 0.5f,
        cubePresent: Boolean = true,
        uncertain: Boolean = false,
    ): ObservedFaceSnapshot = ObservedFaceSnapshot(
        stickers = colors.map {
            ClassifiedSticker(
                color = it,
                confidence = confidence,
                sampledRgb = 0xFF808080.toInt(),
                isUncertain = uncertain,
            )
        },
        meanBrightness = brightness,
        meanConfidence = confidence,
        centroidX = centroidX,
        centroidY = centroidY,
        cubePresent = cubePresent,
        faceSharpness = 0.95f,
        timestampMs = timestampMs,
    )

    private fun feedFrames(
        recognizer: PhysicalCubeMoveRecognizer,
        colors: List<CubeColor>,
        state: CubeState,
        startMs: Long,
        count: Int = 5,
        confidence: Float = 0.92f,
        hand: HandMotionSnapshot = HandMotionSnapshot(),
    ): RecognitionOutput? {
        var lastNonNull: RecognitionOutput? = null
        for (i in 0 until count) {
            val out = recognizer.processObservation(
                rawObs = faceSnapshot(colors, timestampMs = startMs + i * 80L, confidence = confidence),
                handMotion = hand,
                currentCubeState = state,
            )
            if (out != null) lastNonNull = out
        }
        return lastNonNull
    }

    @Test
    fun nativeOpticalHandMotionTracker_detectsMotionOcclusionAndHoldingWithoutAllocFailure() {
        val tracker = NativeOpticalHandMotionTracker()
        val w = 12
        val h = 12
        val baseLuma = FloatArray(w * h) { 0.4f }
        val noSkin = FloatArray(w * h) { 0f }

        // Initial baseline frame
        val first = tracker.analyzeFrame(baseLuma, noSkin, w, h, 0L)
        assertEquals(0, first.handsDetectedEstimate)
        assertFalse(first.isOccluded)

        // Left-hand motion burst
        val movedLuma = baseLuma.copyOf()
        for (y in 0 until h) {
            for (x in 0 until 3) {
                movedLuma[y * w + x] = 0.85f
            }
        }
        val motion = tracker.analyzeFrame(movedLuma, noSkin, w, h, 80L)
        assertTrue("Expected left motion > 0.2, got ${motion.leftMotionEnergy}", motion.leftMotionEnergy > 0.2f)
        assertEquals(0f, motion.rightMotionEnergy, 0.01f)
        assertTrue(motion.handsDetectedEstimate >= 1)

        // Holding quietly with skin on left/right margins only
        val sideSkin = FloatArray(w * h) { 0f }
        for (y in 0 until h) {
            sideSkin[y * w + 0] = 1f
            sideSkin[y * w + 1] = 1f
            sideSkin[y * w + (w - 1)] = 1f
        }
        val holding = tracker.analyzeFrame(movedLuma, sideSkin, w, h, 160L)
        assertTrue("Expected holding-only state when hands present and still", holding.isHoldingOnly)
        assertFalse(holding.isOccluded)

        // Center cube ROI occlusion
        val centerSkin = FloatArray(w * h) { 0f }
        for (y in 3 until 9) {
            for (x in 3 until 9) {
                centerSkin[y * w + x] = 1f
            }
        }
        val occluded = tracker.analyzeFrame(movedLuma, centerSkin, w, h, 240L)
        assertTrue("Expected occlusion >= 0.36, got ${occluded.cubeRegionOcclusion}", occluded.isOccluded)
        assertEquals("Native optical motion (offline CPU)", occluded.sourceLabel)
    }

    @Test
    fun temporalStickerSmoother_filtersSingleGlareOutlierAndTracksStability() {
        val smoother = TemporalStickerSmoother(windowSize = 4)
        val greenFace = List(9) { CubeColor.GREEN }
        val glareFace = greenFace.toMutableList().apply { this[4] = CubeColor.WHITE }

        val s1 = smoother.pushAndSmooth(faceSnapshot(greenFace, 0L))
        val s2 = smoother.pushAndSmooth(faceSnapshot(greenFace, 70L))
        val s3 = smoother.pushAndSmooth(faceSnapshot(glareFace, 140L))
        val s4 = smoother.pushAndSmooth(faceSnapshot(greenFace, 210L))

        assertEquals(CubeColor.GREEN, s1.colors[4])
        assertEquals(CubeColor.GREEN, s2.colors[4])
        assertEquals("Single-frame glare must be smoothed out", CubeColor.GREEN, s3.colors[4])
        assertEquals(CubeColor.GREEN, s4.colors[4])
        assertTrue(smoother.isTemporallyStable())

        smoother.clear()
        assertFalse(smoother.isTemporallyStable())
    }

    @Test
    fun recognizer_confirmsFaceTurnAndWholeCubeRotationDeterministically() {
        val solved = CubeState.solved(3)
        val recognizer = PhysicalCubeMoveRecognizer(
            confidenceThreshold = 0.68f,
            ambiguityMargin = 0.08f,
            stableFramesRequired = 2,
            minMoveIntervalMs = 140L,
        )
        recognizer.startTracking(solved)
        // Establish baseline frame
        recognizer.processObservation(faceSnapshot(solved.getFaceStickers(CubeFace.F), 0L), HandMotionSnapshot(), solved)

        // Apply R turn physically
        val afterR = solved.applyScramble("R")
        val turnOut = feedFrames(
            recognizer = recognizer,
            colors = afterR.getFaceStickers(CubeFace.F),
            state = solved,
            startMs = 200L,
            count = 5,
        )
        assertTrue("Expected MoveConfirmed for R, got $turnOut", turnOut is RecognitionOutput.MoveConfirmed)
        val moveConfirmed = turnOut as RecognitionOutput.MoveConfirmed
        assertEquals("R", moveConfirmed.moveToken)
        assertFalse(moveConfirmed.isRotation)
        assertEquals(afterR.toFaceletStringURFDLB(), moveConfirmed.newCubeState.toFaceletStringURFDLB())
        assertEquals(RecognitionState.TURN_CONFIRMED, recognizer.recognitionState)

        // Whole-cube y rotation from afterR
        val afterY = afterR.applyScramble("y")
        val rotOut = feedFrames(
            recognizer = recognizer,
            colors = afterY.getFaceStickers(CubeFace.F),
            state = afterR,
            startMs = 900L,
            count = 5,
        )
        assertTrue("Expected MoveConfirmed for y rotation, got $rotOut", rotOut is RecognitionOutput.MoveConfirmed)
        val rotConfirmed = rotOut as RecognitionOutput.MoveConfirmed
        assertEquals("y", rotConfirmed.moveToken)
        assertTrue(rotConfirmed.isRotation)
        assertEquals(RecognitionState.WHOLE_CUBE_ROTATION, recognizer.recognitionState)
    }

    @Test
    fun recognizer_distinguishesNonTurnEventsGuardsAndRecoversFromOcclusion() {
        val solved = CubeState.solved(3)
        val front = solved.getFaceStickers(CubeFace.F)
        val recognizer = PhysicalCubeMoveRecognizer()
        recognizer.startTracking(solved)

        // Baseline
        recognizer.processObservation(faceSnapshot(front, 0L), HandMotionSnapshot(), solved)

        // Holding
        val hold = recognizer.processObservation(
            faceSnapshot(front, 80L),
            HandMotionSnapshot(handsDetectedEstimate = 2, isHoldingOnly = true),
            solved,
        ) as RecognitionOutput.StateChanged
        assertEquals(TrackingEventType.HOLDING, hold.eventType)

        // Hand motion only
        val handOnly = recognizer.processObservation(
            faceSnapshot(front, 160L),
            HandMotionSnapshot(handsDetectedEstimate = 1, leftMotionEnergy = 0.5f),
            solved,
        ) as RecognitionOutput.StateChanged
        assertEquals(TrackingEventType.HAND_MOTION_ONLY, handOnly.eventType)

        // Repositioning (smoothed centroid shift > 0.08 across window)
        val repo = (0 until 4).mapNotNull { i ->
            recognizer.processObservation(
                faceSnapshot(front, 240L + i * 20L, centroidX = 0.78f, centroidY = 0.68f),
                HandMotionSnapshot(),
                solved,
            )
        }.firstOrNull { it is RecognitionOutput.StateChanged && it.eventType == TrackingEventType.REPOSITIONING }
        assertNotNull("Expected REPOSITIONING event on sustained centroid shift", repo)

        // Camera shake
        val shake = recognizer.processObservation(
            faceSnapshot(front, 320L),
            HandMotionSnapshot(globalCameraShake = 0.72f),
            solved,
        ) as RecognitionOutput.StateChanged
        assertEquals(TrackingEventType.CAMERA_SHAKE, shake.eventType)
        assertEquals(RecognitionState.TEMPORARILY_OCCLUDED, shake.state)

        // Occlusion
        val occ = recognizer.processObservation(
            faceSnapshot(front, 400L),
            HandMotionSnapshot(cubeRegionOcclusion = 0.65f),
            solved,
        ) as RecognitionOutput.StateChanged
        assertEquals(TrackingEventType.OCCLUSION, occ.eventType)

        // Out of frame (run 4 frames so smoothed cubePresent flips false)
        recognizer.startTracking(solved)
        val lost = (0 until 4).mapNotNull { i ->
            recognizer.processObservation(
                faceSnapshot(front, 100L + i * 70L, cubePresent = false),
                HandMotionSnapshot(),
                solved,
            )
        }.last() as RecognitionOutput.StateChanged
        assertEquals(TrackingEventType.CUBE_OUT_OF_FRAME, lost.eventType)
        assertTrue(recognizer.trackingInterruptions >= 1)

        // Lighting change jump
        recognizer.startTracking(solved)
        recognizer.processObservation(faceSnapshot(front, 0L, brightness = 0.25f), HandMotionSnapshot(), solved)
        val lightJump = (1..4).mapNotNull { i ->
            recognizer.processObservation(
                faceSnapshot(front, i * 80L, brightness = 0.90f),
                HandMotionSnapshot(),
                solved,
            )
        }.firstOrNull { it is RecognitionOutput.StateChanged && it.eventType == TrackingEventType.LIGHTING_CHANGE }
        assertNotNull("Expected LIGHTING_CHANGE event on sudden exposure shift", lightJump)

        // Recovery after occlusion when clean cube returns
        recognizer.processObservation(
            faceSnapshot(front, 900L),
            HandMotionSnapshot(cubeRegionOcclusion = 0.8f),
            solved,
        )
        assertEquals(RecognitionState.TEMPORARILY_OCCLUDED, recognizer.recognitionState)
        recognizer.processObservation(
            faceSnapshot(front, 1000L),
            HandMotionSnapshot(),
            solved,
        )
        assertEquals(RecognitionState.TRACKING_RECOVERED, recognizer.recognitionState)
    }

    @Test
    fun recognizer_neverGuessesSilentlyOnLowConfidenceOrImpossibleFace() {
        val solved = CubeState.solved(3)
        val recognizer = PhysicalCubeMoveRecognizer(confidenceThreshold = 0.72f, stableFramesRequired = 2)
        recognizer.startTracking(solved)

        // Establish baseline
        recognizer.processObservation(faceSnapshot(solved.getFaceStickers(CubeFace.F), 0L), HandMotionSnapshot(), solved)

        // Valid R face visually, but very low color confidence -> NeedsCorrection
        val afterR = solved.applyScramble("R")
        val lowConfOut = feedFrames(
            recognizer = recognizer,
            colors = afterR.getFaceStickers(CubeFace.F),
            state = solved,
            startMs = 200L,
            count = 5,
            confidence = 0.30f,
        )
        assertTrue("Expected NeedsCorrection for low confidence, got $lowConfOut", lowConfOut is RecognitionOutput.NeedsCorrection)
        val lowPrompt = lowConfOut as RecognitionOutput.NeedsCorrection
        assertEquals(solved.toFaceletStringURFDLB(), lowPrompt.lastVerifiedState.toFaceletStringURFDLB())
        assertEquals("R", lowPrompt.prompt.suggestedMove)
        assertEquals(RecognitionState.NEEDS_CORRECTION, recognizer.recognitionState)

        // Impossible face jump (random mismatched stickers) -> NeedsCorrection with null suggestedMove
        recognizer.syncVerifiedState(solved, clearInterruption = true)
        val impossibleFace = listOf(
            CubeColor.ORANGE, CubeColor.BLUE, CubeColor.YELLOW,
            CubeColor.RED, CubeColor.WHITE, CubeColor.GREEN,
            CubeColor.YELLOW, CubeColor.ORANGE, CubeColor.BLUE,
        )
        val impOut = feedFrames(
            recognizer = recognizer,
            colors = impossibleFace,
            state = solved,
            startMs = 1000L,
            count = 5,
            confidence = 0.90f,
        )
        assertTrue("Expected NeedsCorrection for impossible face, got $impOut", impOut is RecognitionOutput.NeedsCorrection)
        val impPrompt = impOut as RecognitionOutput.NeedsCorrection
        assertNull("Impossible face must not suggest an invalid move", impPrompt.prompt.suggestedMove)
        assertEquals(solved.toFaceletStringURFDLB(), impPrompt.lastVerifiedState.toFaceletStringURFDLB())
    }

    @Test
    fun liveSolveAnalyzer_verifiesRealCfopStagesPausesTpsOptimalCrossAndSerialization() {
        val analyzer = LiveSolveAnalyzer(pauseThresholdMs = 750L)
        val scramble = "R U R' U'"
        val start = CubeState.solved(3).applyScramble(scramble)
        assertEquals(CfopStage.F2L, analyzer.detectVerifiedStage(start))
        val pureSolved = CubeState.solved(3)
        assertEquals(CfopStage.SOLVED, analyzer.detectVerifiedStage(pureSolved))

        // Build verified move timeline solving the 4-move scramble (U R U' R')
        val invMoves = listOf("U", "R", "U'", "R'")
        var state = start
        val events = mutableListOf<RecognizedMoveEvent>()
        val times = listOf(400L, 1_400L, 1_700L, 2_000L) // pause of 1000ms before R
        invMoves.forEachIndexed { idx, tok ->
            state = state.applyScramble(tok)
            val prev = if (idx == 0) 0L else times[idx - 1]
            events.add(
                RecognizedMoveEvent(
                    id = idx + 1L,
                    moveToken = tok,
                    timestampMs = times[idx],
                    pauseBeforeMs = times[idx] - prev,
                    confidence = 0.91f,
                    state = RecognitionState.TURN_CONFIRMED,
                    stageAfterMove = analyzer.detectVerifiedStage(state),
                    isRotation = false,
                ),
            )
        }

        val verifiedReport = analyzer.buildReport(
            scramble = scramble,
            startingStateValid = true,
            finalState = state,
            finalTimeMs = 2_000L,
            events = events,
            correctionCount = 0,
            skippedUncertainCount = 0,
            trackingInterruptions = 0,
        )
        assertTrue(verifiedReport.isVerifiedSolved)
        assertEquals(4, verifiedReport.faceTurnCount)
        assertEquals(2.0f, verifiedReport.averageTps, 0.05f)
        assertEquals(1, verifiedReport.pauses.size)
        assertEquals(1_000L, verifiedReport.longestPauseMs)
        assertNotNull(verifiedReport.optimalReferenceMoves)
        assertTrue(verifiedReport.trainingSuggestions.isNotEmpty())

        // Stopped early -> strictly unverified
        val unverifiedReport = analyzer.buildReport(
            scramble = scramble,
            startingStateValid = true,
            finalState = start,
            finalTimeMs = 1_500L,
            events = events.take(1),
            correctionCount = 1,
            skippedUncertainCount = 1,
            trackingInterruptions = 1,
        )
        assertFalse(unverifiedReport.isVerifiedSolved)
        assertTrue(unverifiedReport.efficiencyNote.contains("not verified", ignoreCase = true))

        // JSON round-trip (metadata only, zero video)
        val record = CameraSolveRecord(
            id = "cam_test_01",
            roomSolveId = 42L,
            timestampMs = 1_700_000_000_000L,
            report = verifiedReport,
        )
        val serialized = CameraSolveRecord.listToJson(listOf(record))
        val parsed = CameraSolveRecord.listFromJson(serialized)
        assertEquals(1, parsed.size)
        assertEquals("cam_test_01", parsed[0].id)
        assertEquals(42L, parsed[0].roomSolveId)
        assertEquals(verifiedReport.faceTurnCount, parsed[0].report.faceTurnCount)
        assertEquals(verifiedReport.isVerifiedSolved, parsed[0].report.isVerifiedSolved)
        assertEquals(verifiedReport.moveTimeline.map { it.moveToken }, parsed[0].report.moveTimeline.map { it.moveToken })
    }

    @Test(timeout = 15_000L)
    fun cameraTimerViewModel_handlesRecoveryManualMoveUndoAndDualPersistence() = runTest(testDispatcher) {
        val fakeCameraRepo = FakeCameraSolveRepository()
        val fakeDao = FakeTimerDao()
        val solveRepo = SolveRepository(fakeDao)
        var fakeClock = 1_000L
        val vm = CameraTimerViewModel(
            cameraSolveRepository = fakeCameraRepo,
            solveRepository = solveRepo,
            monotonicClockMs = { fakeClock },
        )

        try {
            vm.loadInitialScramble("R")
            assertEquals(CameraSolveModePhase.SETUP, vm.uiState.value.phase)
            vm.confirmScrambleAndStartInspection(inspectionEnabled = false)
            assertEquals(CameraSolveModePhase.RUNNING, vm.uiState.value.phase)

            // Baseline + low-confidence R' observation -> triggers NeedsCorrection
            val scrambled = CubeState.solved(3).applyScramble("R")
            val solved = CubeState.solved(3)
            vm.processAnalyzedObservation(faceSnapshot(scrambled.getFaceStickers(CubeFace.F), 0L), HandMotionSnapshot())
            for (i in 1..5) {
                fakeClock += 100L
                vm.processAnalyzedObservation(
                    faceSnapshot(solved.getFaceStickers(CubeFace.F), i * 100L, confidence = 0.25f),
                    HandMotionSnapshot(),
                )
            }
            assertNotNull("Expected uncertain prompt on low confidence", vm.uiState.value.uncertainPrompt)

            // Skip preserves last verified cube state (still scrambled by R)
            vm.skipUncertainEvent()
            assertNull(vm.uiState.value.uncertainPrompt)
            assertEquals(1, vm.uiState.value.skippedUncertainCount)
            assertEquals(scrambled.toFaceletStringURFDLB(), vm.uiState.value.cubeState.toFaceletStringURFDLB())

            // Manual move U then Undo restores R state
            fakeClock += 200L
            vm.applyManualMove("U")
            assertEquals(1, vm.uiState.value.recognizedMoves.size)
            vm.undoLastMove()
            assertEquals(0, vm.uiState.value.recognizedMoves.size)
            assertEquals(scrambled.toFaceletStringURFDLB(), vm.uiState.value.cubeState.toFaceletStringURFDLB())

            // Trigger NeedsCorrection again and confirm suggested move R' -> solves cube -> REPORT
            vm.processAnalyzedObservation(faceSnapshot(scrambled.getFaceStickers(CubeFace.F), 800L), HandMotionSnapshot())
            for (i in 1..5) {
                fakeClock += 100L
                vm.processAnalyzedObservation(
                    faceSnapshot(solved.getFaceStickers(CubeFace.F), 800L + i * 100L, confidence = 0.25f),
                    HandMotionSnapshot(),
                )
            }
            assertEquals("R'", vm.uiState.value.uncertainPrompt?.suggestedMove)
            fakeClock += 150L
            vm.confirmSuggestedMove()
            if (vm.uiState.value.phase == CameraSolveModePhase.RUNNING) {
                vm.stopAndReview()
            }

            assertEquals(CameraSolveModePhase.REPORT, vm.uiState.value.phase)
            assertTrue(vm.uiState.value.report?.isVerifiedSolved == true)

            // Save to Room + DataStore (tickerJob already canceled by stopAndReview)
            vm.saveReportToHistory()
            testScheduler.runCurrent()
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            assertTrue(vm.uiState.value.savedToHistory)
            assertEquals(1, fakeCameraRepo.items.size)
            val savedSolves = runBlocking { solveRepo.getAllSolvesSnapshot() }
            assertEquals(1, savedSolves.size)
            assertEquals(SolvePenalty.NONE.storageKey, savedSolves[0].penalty)
            assertTrue(savedSolves[0].note.contains("Camera"))
        } finally {
            vm.returnToSetup()
            testScheduler.runCurrent()
        }
        assertEquals(CameraSolveModePhase.SETUP, vm.uiState.value.phase)
    }

    private class FakeCameraSolveRepository : CameraSolveRepository {
        val items = mutableListOf<CameraSolveRecord>()
        private val flow = MutableStateFlow<List<CameraSolveRecord>>(emptyList())
        override val records: Flow<List<CameraSolveRecord>> = flow

        override suspend fun saveRecord(record: CameraSolveRecord) {
            items.removeAll { it.id == record.id }
            items.add(0, record)
            flow.value = items.toList()
        }

        override suspend fun deleteRecord(id: String) {
            items.removeAll { it.id == id }
            flow.value = items.toList()
        }

        override suspend fun clearAll() {
            items.clear()
            flow.value = emptyList()
        }

        override suspend fun getSnapshot(): List<CameraSolveRecord> = items.toList()
    }

    private class FakeTimerDao : TimerDao {
        private var nextSessionId = 1L
        private var nextSolveId = 1L
        private val sessions = MutableStateFlow<List<SessionEntity>>(emptyList())
        private val solves = MutableStateFlow<List<SolveEntity>>(emptyList())

        override fun observeAllSessions(): Flow<List<SessionEntity>> = sessions
        override fun observeSessionsForEvent(eventId: String): Flow<List<SessionEntity>> =
            sessions.map { list -> list.filter { it.eventId == eventId } }
        override suspend fun getAllSessionsSnapshot(): List<SessionEntity> = sessions.value
        override suspend fun getSessionById(sessionId: Long): SessionEntity? =
            sessions.value.firstOrNull { it.id == sessionId }
        override suspend fun insertSession(session: SessionEntity): Long {
            val id = nextSessionId++
            sessions.value = sessions.value + session.copy(id = id)
            return id
        }
        override suspend fun updateSession(session: SessionEntity) {
            sessions.value = sessions.value.map { if (it.id == session.id) session else it }
        }
        override suspend fun deleteSessionById(sessionId: Long) {
            sessions.value = sessions.value.filterNot { it.id == sessionId }
        }
        override fun observeSolvesForSession(sessionId: Long): Flow<List<SolveEntity>> =
            solves.map { list -> list.filter { it.sessionId == sessionId } }
        override fun observeSolvesForEvent(eventId: String): Flow<List<SolveEntity>> =
            solves.map { list -> list.filter { it.eventId == eventId } }
        override suspend fun getAllSolvesSnapshot(): List<SolveEntity> = solves.value
        override suspend fun insertSolve(solve: SolveEntity): Long {
            val id = nextSolveId++
            solves.value = solves.value + solve.copy(id = id)
            return id
        }
        override suspend fun updateSolve(solve: SolveEntity) {
            solves.value = solves.value.map { if (it.id == solve.id) solve else it }
        }
        override suspend fun getSolveById(solveId: Long): SolveEntity? =
            solves.value.firstOrNull { it.id == solveId }
        override suspend fun updatePenalty(solveId: Long, penalty: String) {
            solves.value = solves.value.map { if (it.id == solveId) it.copy(penalty = penalty) else it }
        }
        override suspend fun updateNote(solveId: Long, note: String) {
            solves.value = solves.value.map { if (it.id == solveId) it.copy(note = note) else it }
        }
        override suspend fun updateLocked(solveId: Long, isLocked: Boolean) {
            solves.value = solves.value.map { if (it.id == solveId) it.copy(isLocked = isLocked) else it }
        }
        override suspend fun deleteSolveById(solveId: Long) {
            solves.value = solves.value.filterNot { it.id == solveId }
        }
        override suspend fun deleteUnlockedSolvesByIds(solveIds: List<Long>): Int {
            val idSet = solveIds.toSet()
            val before = solves.value.size
            solves.value = solves.value.filterNot { it.id in idSet && !it.isLocked }
            return before - solves.value.size
        }
        override suspend fun clearUnlockedSolvesForSession(sessionId: Long): Int {
            val before = solves.value.size
            solves.value = solves.value.filterNot { it.sessionId == sessionId && !it.isLocked }
            return before - solves.value.size
        }
        override suspend fun countDuplicateSolve(sessionId: Long, timestampMs: Long, rawTimeMs: Long, scramble: String): Int =
            solves.value.count { it.sessionId == sessionId && it.timestampMs == timestampMs && it.rawTimeMs == rawTimeMs && it.scramble == scramble }
        override suspend fun clearDefaultForEvent(eventId: String) {
            sessions.value = sessions.value.map { if (it.eventId == eventId) it.copy(isDefault = false) else it }
        }
        override suspend fun setDefaultSession(sessionId: Long) {
            sessions.value = sessions.value.map { if (it.id == sessionId) it.copy(isDefault = true) else it }
        }
    }
}
