package com.example.timer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TimerDao {
    @Query("SELECT * FROM sessions ORDER BY isDefault DESC, createdAtMs ASC, id ASC")
    fun observeAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE eventId = :eventId ORDER BY isDefault DESC, createdAtMs ASC, id ASC")
    fun observeSessionsForEvent(eventId: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions")
    suspend fun getAllSessionsSnapshot(): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): SessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: SessionEntity): Long

    @Update
    suspend fun updateSession(session: SessionEntity)

    @Query("DELETE FROM sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("SELECT * FROM solves WHERE sessionId = :sessionId ORDER BY timestampMs DESC, id DESC")
    fun observeSolvesForSession(sessionId: Long): Flow<List<SolveEntity>>

    @Query("SELECT * FROM solves WHERE eventId = :eventId ORDER BY timestampMs DESC, id DESC")
    fun observeSolvesForEvent(eventId: String): Flow<List<SolveEntity>>

    @Query("SELECT * FROM solves ORDER BY timestampMs DESC, id DESC")
    suspend fun getAllSolvesSnapshot(): List<SolveEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSolve(solve: SolveEntity): Long

    @Update
    suspend fun updateSolve(solve: SolveEntity)

    @Query("SELECT * FROM solves WHERE id = :solveId LIMIT 1")
    suspend fun getSolveById(solveId: Long): SolveEntity?

    @Query("UPDATE solves SET penalty = :penalty WHERE id = :solveId")
    suspend fun updatePenalty(solveId: Long, penalty: String)

    @Query("UPDATE solves SET note = :note WHERE id = :solveId")
    suspend fun updateNote(solveId: Long, note: String)

    @Query("UPDATE solves SET isLocked = :isLocked WHERE id = :solveId")
    suspend fun updateLocked(solveId: Long, isLocked: Boolean)

    @Query("DELETE FROM solves WHERE id = :solveId")
    suspend fun deleteSolveById(solveId: Long)

    @Query("DELETE FROM solves WHERE id IN (:solveIds) AND isLocked = 0")
    suspend fun deleteUnlockedSolvesByIds(solveIds: List<Long>): Int

    @Query("DELETE FROM solves WHERE sessionId = :sessionId AND isLocked = 0")
    suspend fun clearUnlockedSolvesForSession(sessionId: Long): Int

    @Query("SELECT COUNT(*) FROM solves WHERE sessionId = :sessionId AND timestampMs = :timestampMs AND rawTimeMs = :rawTimeMs AND scramble = :scramble")
    suspend fun countDuplicateSolve(
        sessionId: Long,
        timestampMs: Long,
        rawTimeMs: Long,
        scramble: String,
    ): Int

    @Transaction
    suspend fun replaceDefaultSessionForEvent(eventId: String, newDefaultId: Long) {
        clearDefaultForEvent(eventId)
        setDefaultSession(newDefaultId)
    }

    @Query("UPDATE sessions SET isDefault = 0 WHERE eventId = :eventId")
    suspend fun clearDefaultForEvent(eventId: String)

    @Query("UPDATE sessions SET isDefault = 1 WHERE id = :sessionId")
    suspend fun setDefaultSession(sessionId: Long)
}
