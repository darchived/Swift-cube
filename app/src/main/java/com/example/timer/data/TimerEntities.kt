package com.example.timer.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord

@Entity(
    tableName = "sessions",
    indices = [Index(value = ["eventId"])],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val eventId: String,
    val createdAtMs: Long,
    val isDefault: Boolean = false,
)

@Entity(
    tableName = "solves",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["eventId"]),
        Index(value = ["timestampMs"]),
    ],
)
data class SolveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventId: String,
    val sessionId: Long,
    val rawTimeMs: Long,
    val penalty: String,
    val scramble: String,
    val timestampMs: Long,
    val note: String = "",
    val isLocked: Boolean = false,
) {
    fun toModel(): SolveRecord = SolveRecord(
        id = id,
        eventId = eventId,
        sessionId = sessionId,
        rawTimeMs = rawTimeMs,
        penalty = SolvePenalty.fromStorageKey(penalty),
        scramble = scramble,
        timestampMs = timestampMs,
        note = note,
        isLocked = isLocked,
    )
}
