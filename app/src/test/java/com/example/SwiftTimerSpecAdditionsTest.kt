package com.example

import com.example.cameratimer.CubePoseTracker
import com.example.cameratimer.HandMotionSnapshot
import com.example.cameratimer.ObservedFaceSnapshot
import com.example.playground.CameraState
import com.example.solver.ClassifiedSticker
import com.example.timer.cube.CubeColor
import com.example.timer.data.BackupManager
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
import com.example.timer.model.TimePrecision
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwiftTimerSpecAdditionsTest {

    // ---- CubePoseTracker ----

    private fun faceSnap(
        centerColor: CubeColor,
        centroidX: Float = 0.5f,
        centroidY: Float = 0.5f,
        confidence: Float = 0.85f,
        cubePresent: Boolean = true,
        tsMs: Long = 100L,
    ): ObservedFaceSnapshot = ObservedFaceSnapshot(
        stickers = List(9) { idx ->
            ClassifiedSticker(
                color = if (idx == 4) centerColor else CubeColor.GREEN,
                confidence = confidence,
                sampledRgb = centerColor.argb.toInt(),
                isUncertain = false,
            )
        },
        meanBrightness = 0.6f,
        meanConfidence = confidence,
        centroidX = centroidX,
        centroidY = centroidY,
        cubePresent = cubePresent,
        faceSharpness = 0.9f,
        timestampMs = tsMs,
    )

    @Test
    fun cubePoseTracker_hysteresisSnapsToConfirmedCenterFaceAndFollowsParallax() {
        val tracker = CubePoseTracker()
        val steadyHand = HandMotionSnapshot()

        // Single stray frame should not snap away from default GREEN front (-34, 26)
        val singleRed = tracker.update(faceSnap(CubeColor.RED, tsMs = 100L), steadyHand)
        assertTrue(singleRed.cubeLocked)
        assertNull(singleRed.dominantCenterColor)

        // 3 consecutive RED frames confirm RED front (56, 24) and smoothly rotate yaw upward
        tracker.update(faceSnap(CubeColor.RED, tsMs = 150L), steadyHand)
        val confirmed = tracker.update(faceSnap(CubeColor.RED, tsMs = 200L), steadyHand)
        assertEquals(CubeColor.RED, confirmed.dominantCenterColor)
        assertTrue("Expected yaw to move toward +56°, got ${confirmed.cameraState.yawDeg}", confirmed.cameraState.yawDeg > -34f)

        // Moving centroid right increases yaw slightly relative to centered pose
        val baseline = tracker.update(faceSnap(CubeColor.RED, centroidX = 0.5f, tsMs = 260L), steadyHand)
        val shiftedRight = tracker.update(faceSnap(CubeColor.RED, centroidX = 0.8f, tsMs = 320L), steadyHand)
        assertTrue(shiftedRight.cameraState.yawDeg > baseline.cameraState.yawDeg)
    }

    @Test
    fun cubePoseTracker_holdsPoseOnOcclusionAndYieldsToManualOrbit() {
        val tracker = CubePoseTracker()
        val steadyHand = HandMotionSnapshot()
        val occludedHand = HandMotionSnapshot(cubeRegionOcclusion = 0.8f)

        val locked = tracker.update(faceSnap(CubeColor.GREEN, tsMs = 100L), steadyHand)
        val duringOcclusion = tracker.update(
            faceSnap(CubeColor.BLUE, centroidX = 0.9f, tsMs = 160L),
            occludedHand,
        )
        assertEquals(locked.cameraState.yawDeg, duringOcclusion.cameraState.yawDeg, 0.001f)
        assertTrue(duringOcclusion.trackingStatusHint.contains("Occluded"))

        // Manual orbit suppresses auto-snapping during cooldown
        val custom = CameraState(yawDeg = 12f, pitchDeg = -8f, zoom = 1.1f)
        tracker.notifyManualOrbit(custom, nowMs = 200L)
        val afterManual = tracker.update(faceSnap(CubeColor.YELLOW, tsMs = 400L), steadyHand)
        assertEquals(12f, afterManual.cameraState.yawDeg, 0.5f)
        assertEquals("Manual angle", afterManual.trackingStatusHint)
        assertFalse(afterManual.dominantCenterColor == CubeColor.YELLOW)
    }

    // ---- StatisticsCalculator: worstSingle, Ao50, Ao100 ----

    private fun record(id: Long, rawMs: Long, penalty: SolvePenalty = SolvePenalty.NONE): SolveRecord =
        SolveRecord(
            id = id,
            eventId = "333",
            sessionId = 1L,
            rawTimeMs = rawMs,
            penalty = penalty,
            scramble = "R U R'",
            timestampMs = 1_000L + id,
            note = "",
        )

    @Test
    fun statisticsCalculator_computesWorstSingleAo50AndAo100WithDnfRules() {
        // 49 solves -> Ao50/Ao100 null, worst single computed from valid solves only
        val fortyNine = (1L..49L).map { record(it, it * 1_000L) }.reversed()
        val stats49 = StatisticsCalculator.calculate(fortyNine)
        assertEquals(1_000L, stats49.bestSingleMs)
        assertEquals(49_000L, stats49.worstSingleMs)
        assertNull(stats49.currentAo50Ms)
        assertNull(stats49.currentAo100Ms)

        // 50 identical solves of 10s -> Ao50 = 10_000ms (even with 3 DNFs, trim(50)=3)
        val fiftyWith3Dnfs = (1L..50L).map { idx ->
            if (idx <= 3L) record(idx, 10_000L, SolvePenalty.DNF) else record(idx, 10_000L)
        }.reversed()
        val stats50Ok = StatisticsCalculator.calculate(fiftyWith3Dnfs)
        assertEquals(10_000L, stats50Ok.currentAo50Ms)
        assertEquals(10_000L, stats50Ok.bestAo50Ms)
        assertEquals(10_000L, stats50Ok.worstSingleMs)

        // 4 DNFs in 50 exceeds trim(50)=3 -> Ao50 is DNF (null)
        val fiftyWith4Dnfs = (1L..50L).map { idx ->
            if (idx <= 4L) record(idx, 10_000L, SolvePenalty.DNF) else record(idx, 10_000L)
        }.reversed()
        val stats50Dnf = StatisticsCalculator.calculate(fiftyWith4Dnfs)
        assertNull(stats50Dnf.currentAo50Ms)
        assertNull(stats50Dnf.bestAo50Ms)

        // 105 solves: first 100 are 12s, last 5 are 8s -> trim(100)=5 drops all 5 fastest, so Ao100 = 12_000ms
        val oneOhFive = (1L..105L).map { idx ->
            val ms = if (idx <= 100L) 12_000L else 8_000L
            record(idx, ms)
        }.reversed()
        val stats105 = StatisticsCalculator.calculate(oneOhFive)
        assertEquals(12_000L, stats105.currentAo100Ms)
        assertEquals(12_000L, stats105.bestAo100Ms)
        assertEquals(12_000L, stats105.worstSingleMs)
        assertEquals(8_000L, stats105.bestSingleMs)

        // 106 solves: 6 fastest (8s) exceeds trim(100)=5, so Ao100 drops strictly below 12_000ms
        val oneOhSix = (1L..106L).map { idx ->
            val ms = if (idx <= 100L) 12_000L else 8_000L
            record(idx, ms)
        }.reversed()
        val stats106 = StatisticsCalculator.calculate(oneOhSix)
        assertNotNull(stats106.currentAo100Ms)
        assertTrue(stats106.currentAo100Ms!! < 12_000L)
    }

    // ---- BackupManager CSV Export ----

    @Test
    fun backupManager_exportCsvEscapesSpecialCharsAndIncludesPenalties() = runBlocking {
        val dao = FakeTimerDao()
        val repo = SolveRepository(dao)
        val session = repo.createSession(name = "Main, \"Speed\"", eventId = "333")
        repo.saveSolve(
            eventId = "333",
            sessionId = session.id,
            rawTimeMs = 10_250L,
            penalty = SolvePenalty.PLUS_TWO,
            scramble = "R U2 F'",
            note = "Nice, \"smooth\" cross",
            timestampMs = 100_000L,
        )
        repo.saveSolve(
            eventId = "333",
            sessionId = session.id,
            rawTimeMs = 9_100L,
            penalty = SolvePenalty.DNF,
            scramble = "L' D2 B",
            note = "Corner twist",
            timestampMs = 200_000L,
        )

        val csv = BackupManager(repo).exportCsv(TimePrecision.CENTISECONDS)
        val lines = csv.trim().lines()
        assertEquals(BackupManager.CSV_HEADER, lines[0])
        assertEquals(3, lines.size)
        assertTrue("Unexpected CSV line 1: ${lines[1]}", lines[1].startsWith("\"Main, \"\"Speed\"\"\",333,10250,plus2,12250,12.25+,R U2 F',100000,\"Nice, \"\"smooth\"\" cross\""))
        assertTrue("Unexpected CSV line 2: ${lines[2]}", lines[2].startsWith("\"Main, \"\"Speed\"\"\",333,9100,dnf,,DNF,L' D2 B,200000,Corner twist"))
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
