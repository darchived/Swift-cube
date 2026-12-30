package com.example.timer.data

import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SolveRepository(
    private val dao: TimerDao,
) {
    val allSessions: Flow<List<SessionEntity>> = dao.observeAllSessions()

    fun sessionsForEvent(eventId: String): Flow<List<SessionEntity>> =
        dao.observeSessionsForEvent(eventId)

    fun solvesForSession(sessionId: Long): Flow<List<SolveRecord>> =
        dao.observeSolvesForSession(sessionId).map { list -> list.map { it.toModel() } }

    fun solvesForEvent(eventId: String): Flow<List<SolveRecord>> =
        dao.observeSolvesForEvent(eventId).map { list -> list.map { it.toModel() } }

    suspend fun ensureDefaultSessionForEvent(eventId: String): SessionEntity {
        val existing = dao.getAllSessionsSnapshot().filter { it.eventId == eventId }
        val defaultExisting = existing.firstOrNull { it.isDefault } ?: existing.firstOrNull()
        if (defaultExisting != null) return defaultExisting

        val eventName = CubeEvent.fromId(eventId).shortLabel
        val newEntity = SessionEntity(
            name = "$eventName Main",
            eventId = eventId,
            createdAtMs = System.currentTimeMillis(),
            isDefault = true,
        )
        val id = dao.insertSession(newEntity)
        return newEntity.copy(id = id)
    }

    suspend fun createSession(
        name: String,
        eventId: String,
        createdAtMs: Long = System.currentTimeMillis(),
        isDefault: Boolean = false,
    ): SessionEntity {
        val trimmed = name.trim().ifEmpty { "${CubeEvent.fromId(eventId).shortLabel} Session" }
        val entity = SessionEntity(
            name = trimmed,
            eventId = eventId,
            createdAtMs = createdAtMs,
            isDefault = isDefault,
        )
        val id = dao.insertSession(entity)
        return entity.copy(id = id)
    }

    suspend fun renameSession(sessionId: Long, newName: String) {
        val existing = dao.getSessionById(sessionId) ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        dao.updateSession(existing.copy(name = trimmed))
    }

    suspend fun setDefaultSession(sessionId: Long, eventId: String) {
        dao.replaceDefaultSessionForEvent(eventId, sessionId)
    }

    suspend fun deleteSession(sessionId: Long): Boolean {
        val target = dao.getSessionById(sessionId) ?: return false
        val sameEventSessions = dao.getAllSessionsSnapshot().filter { it.eventId == target.eventId }
        if (sameEventSessions.size <= 1) {
            return false // Always keep at least one session per event.
        }
        dao.deleteSessionById(sessionId)
        if (target.isDefault) {
            val replacement = sameEventSessions.firstOrNull { it.id != sessionId }
            if (replacement != null) {
                dao.replaceDefaultSessionForEvent(target.eventId, replacement.id)
            }
        }
        return true
    }

    suspend fun saveSolve(
        eventId: String,
        sessionId: Long,
        rawTimeMs: Long,
        penalty: SolvePenalty,
        scramble: String,
        note: String = "",
        timestampMs: Long = System.currentTimeMillis(),
        isLocked: Boolean = false,
    ): Long {
        val entity = SolveEntity(
            eventId = eventId,
            sessionId = sessionId,
            rawTimeMs = maxOf(1L, rawTimeMs),
            penalty = penalty.storageKey,
            scramble = scramble.trim(),
            timestampMs = timestampMs,
            note = note.trim(),
            isLocked = isLocked,
        )
        return dao.insertSolve(entity)
    }

    suspend fun updateSolvePenalty(solveId: Long, penalty: SolvePenalty) {
        dao.updatePenalty(solveId, penalty.storageKey)
    }

    suspend fun updateSolveNote(solveId: Long, note: String) {
        dao.updateNote(solveId, note.trim())
    }

    suspend fun updateSolveLocked(solveId: Long, isLocked: Boolean) {
        dao.updateLocked(solveId, isLocked)
    }

    suspend fun updateSolveFull(
        solveId: Long,
        rawTimeMs: Long,
        penalty: SolvePenalty,
        scramble: String,
        note: String,
    ) {
        val existing = dao.getSolveById(solveId) ?: return
        dao.updateSolve(
            existing.copy(
                rawTimeMs = maxOf(1L, rawTimeMs),
                penalty = penalty.storageKey,
                scramble = scramble.trim(),
                note = note.trim(),
            ),
        )
    }

    suspend fun deleteSolve(solveId: Long): Boolean {
        val existing = dao.getSolveById(solveId) ?: return false
        if (existing.isLocked) return false
        dao.deleteSolveById(solveId)
        return true
    }

    suspend fun deleteUnlockedSolves(solveIds: Collection<Long>): Int {
        if (solveIds.isEmpty()) return 0
        return dao.deleteUnlockedSolvesByIds(solveIds.toList())
    }

    suspend fun clearUnlockedSolvesForSession(sessionId: Long): Int =
        dao.clearUnlockedSolvesForSession(sessionId)

    suspend fun getAllSessionsSnapshot(): List<SessionEntity> = dao.getAllSessionsSnapshot()

    suspend fun getAllSolvesSnapshot(): List<SolveEntity> = dao.getAllSolvesSnapshot()

    suspend fun isDuplicateSolve(
        sessionId: Long,
        timestampMs: Long,
        rawTimeMs: Long,
        scramble: String,
    ): Boolean = dao.countDuplicateSolve(sessionId, timestampMs, rawTimeMs, scramble) > 0
}
