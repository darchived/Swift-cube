package com.example

import com.example.timer.data.BackupManager
import com.example.timer.data.SessionEntity
import com.example.timer.data.SolveEntity
import com.example.timer.data.SolveRepository
import com.example.timer.data.TimerDao
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase10TimerDataBackupTest {

    @Test
    fun backupExportAndImport_preservesSessionsSolvesPenaltiesAndDeduplicates() = runTest {
        val sourceRepo = SolveRepository(MemoryTimerDao())
        val backupSource = BackupManager(sourceRepo)
        val session = sourceRepo.createSession("Phase 10 Practice", CubeEvent.THREE.id)

        sourceRepo.saveSolve(
            eventId = CubeEvent.THREE.id,
            sessionId = session.id,
            rawTimeMs = 9_450L,
            penalty = SolvePenalty.NONE,
            scramble = "R U R' U'",
            note = "Clean PB",
            timestampMs = 1_760_000_000_000L,
        )
        sourceRepo.saveSolve(
            eventId = CubeEvent.THREE.id,
            sessionId = session.id,
            rawTimeMs = 11_200L,
            penalty = SolvePenalty.PLUS_TWO,
            scramble = "F R U R' U' F'",
            note = "+2 AUFs",
            timestampMs = 1_760_000_005_000L,
        )

        val json = backupSource.exportJson()
        assertTrue(json.contains(BackupManager.BACKUP_SCHEMA))

        val targetRepo = SolveRepository(MemoryTimerDao())
        val backupTarget = BackupManager(targetRepo)

        val firstImport = backupTarget.importJson(json)
        assertTrue(firstImport.success)
        assertEquals(2, firstImport.solvesImported)
        assertEquals(0, firstImport.duplicatesSkipped)

        // Second import skips duplicates cleanly
        val secondImport = backupTarget.importJson(json)
        assertTrue(secondImport.success)
        assertEquals(0, secondImport.solvesImported)
        assertEquals(2, secondImport.duplicatesSkipped)

        val importedSolves = targetRepo.getAllSolvesSnapshot()
        assertEquals(2, importedSolves.size)
        assertTrue(importedSolves.any { it.rawTimeMs == 9_450L && it.note == "Clean PB" })
        assertTrue(importedSolves.any { it.rawTimeMs == 11_200L && it.penalty == SolvePenalty.PLUS_TWO.storageKey })

        val badImport = backupTarget.importJson("{not valid json")
        assertFalse(badImport.success)
    }

    private class MemoryTimerDao : TimerDao {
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
