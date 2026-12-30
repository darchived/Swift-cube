package com.example.timer.data

import com.example.timer.model.CubeEvent
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.model.effectiveDurationMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ImportSummary(
    val success: Boolean,
    val sessionsCreated: Int = 0,
    val solvesImported: Int = 0,
    val duplicatesSkipped: Int = 0,
    val invalidSkipped: Int = 0,
    val message: String,
)

/**
 * Validated JSON backup export & import for local SWIFT CUBE timer data.
 * Never overwrites existing records silently; validates fields strictly and skips duplicates.
 */
class BackupManager(
    private val repository: SolveRepository,
) {
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val sessions = repository.getAllSessionsSnapshot()
        val solves = repository.getAllSolvesSnapshot()

        val sessionsArr = JSONArray()
        sessions.forEach { s ->
            sessionsArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("eventId", s.eventId)
                    put("createdAtMs", s.createdAtMs)
                    put("isDefault", s.isDefault)
                },
            )
        }

        val solvesArr = JSONArray()
        solves.forEach { solve ->
            solvesArr.put(
                JSONObject().apply {
                    put("eventId", solve.eventId)
                    put("sessionId", solve.sessionId)
                    put("rawTimeMs", solve.rawTimeMs)
                    put("penalty", solve.penalty)
                    put("scramble", solve.scramble)
                    put("timestampMs", solve.timestampMs)
                    put("note", solve.note)
                    put("isLocked", solve.isLocked)
                },
            )
        }

        JSONObject().apply {
            put("schema", BACKUP_SCHEMA)
            put("exportedAtMs", System.currentTimeMillis())
            put("sessions", sessionsArr)
            put("solves", solvesArr)
        }.toString(2)
    }

    /**
     * Exports all sessions and solves as RFC-4180 escaped CSV text.
     * Columns: session,event,rawTimeMs,penalty,effectiveMs,formatted,scramble,timestampMs,note
     */
    suspend fun exportCsv(precision: TimePrecision = TimePrecision.CENTISECONDS): String = withContext(Dispatchers.IO) {
        val sessionsById = repository.getAllSessionsSnapshot().associateBy { it.id }
        val solves = repository.getAllSolvesSnapshot().sortedBy { it.timestampMs }
        buildString {
            appendLine(CSV_HEADER)
            solves.forEach { solve ->
                val sessionName = sessionsById[solve.sessionId]?.name ?: "Session ${solve.sessionId}"
                val penalty = SolvePenalty.entries.firstOrNull { it.storageKey == solve.penalty } ?: SolvePenalty.NONE
                val effMs = effectiveDurationMs(solve.rawTimeMs, penalty)
                val formatted = TimeFormatter.format(solve.rawTimeMs, precision, penalty)
                append(csvEscape(sessionName)).append(',')
                append(csvEscape(solve.eventId)).append(',')
                append(solve.rawTimeMs).append(',')
                append(csvEscape(penalty.storageKey)).append(',')
                append(effMs?.toString() ?: "").append(',')
                append(csvEscape(formatted)).append(',')
                append(csvEscape(solve.scramble)).append(',')
                append(solve.timestampMs).append(',')
                appendLine(csvEscape(solve.note))
            }
        }
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    suspend fun importJson(raw: String): ImportSummary = withContext(Dispatchers.IO) {
        val root = runCatching { JSONObject(raw) }.getOrElse {
            return@withContext ImportSummary(
                success = false,
                message = "Invalid JSON format. Backup was not imported.",
            )
        }

        val schema = root.optString("schema")
        if (schema != BACKUP_SCHEMA) {
            return@withContext ImportSummary(
                success = false,
                message = "Unsupported backup schema '${schema.ifEmpty { "missing" }}'. Expected '$BACKUP_SCHEMA'.",
            )
        }

        val sessionsArr = root.optJSONArray("sessions")
        val solvesArr = root.optJSONArray("solves")
        if (sessionsArr == null || solvesArr == null) {
            return@withContext ImportSummary(
                success = false,
                message = "Backup is missing 'sessions' or 'solves' sections.",
            )
        }

        val existingSessions = repository.getAllSessionsSnapshot().toMutableList()
        val sessionIdMap = mutableMapOf<Long, Long>()
        var sessionsCreated = 0
        var invalidSkipped = 0

        for (i in 0 until sessionsArr.length()) {
            val obj = sessionsArr.optJSONObject(i)
            if (obj == null) {
                invalidSkipped++
                continue
            }
            val oldId = obj.optLong("id", -1L)
            val name = obj.optString("name").trim()
            val eventId = obj.optString("eventId").trim()
            if (oldId <= 0L || name.isEmpty() || CubeEvent.entries.none { it.id == eventId }) {
                invalidSkipped++
                continue
            }
            val match = existingSessions.firstOrNull { it.eventId == eventId && it.name.equals(name, ignoreCase = true) }
            if (match != null) {
                sessionIdMap[oldId] = match.id
            } else {
                val created = repository.createSession(name = name, eventId = eventId)
                existingSessions.add(created)
                sessionIdMap[oldId] = created.id
                sessionsCreated++
            }
        }

        var solvesImported = 0
        var duplicatesSkipped = 0

        for (i in 0 until solvesArr.length()) {
            val obj = solvesArr.optJSONObject(i)
            if (obj == null) {
                invalidSkipped++
                continue
            }
            val eventId = obj.optString("eventId").trim()
            val oldSessionId = obj.optLong("sessionId", -1L)
            val rawTimeMs = obj.optLong("rawTimeMs", -1L)
            val penaltyKey = obj.optString("penalty", "none")
            val scramble = obj.optString("scramble").trim()
            val timestampMs = obj.optLong("timestampMs", -1L)
            val note = obj.optString("note", "")
            val isLocked = obj.optBoolean("isLocked", false)

            if (CubeEvent.entries.none { it.id == eventId } || rawTimeMs <= 0L || timestampMs <= 0L) {
                invalidSkipped++
                continue
            }
            val penalty = SolvePenalty.entries.firstOrNull { it.storageKey == penaltyKey }
            if (penalty == null) {
                invalidSkipped++
                continue
            }

            val targetSessionId = sessionIdMap[oldSessionId]
                ?: repository.ensureDefaultSessionForEvent(eventId).id

            if (repository.isDuplicateSolve(targetSessionId, timestampMs, rawTimeMs, scramble)) {
                duplicatesSkipped++
            } else {
                repository.saveSolve(
                    eventId = eventId,
                    sessionId = targetSessionId,
                    rawTimeMs = rawTimeMs,
                    penalty = penalty,
                    scramble = scramble,
                    note = note,
                    timestampMs = timestampMs,
                    isLocked = isLocked,
                )
                solvesImported++
            }
        }

        val message = buildString {
            append("Imported $solvesImported solve(s)")
            if (sessionsCreated > 0) append(", $sessionsCreated session(s)")
            if (duplicatesSkipped > 0) append(". Skipped $duplicatesSkipped duplicate(s)")
            if (invalidSkipped > 0) append(". Rejected $invalidSkipped invalid record(s)")
            append(".")
        }

        ImportSummary(
            success = true,
            sessionsCreated = sessionsCreated,
            solvesImported = solvesImported,
            duplicatesSkipped = duplicatesSkipped,
            invalidSkipped = invalidSkipped,
            message = message,
        )
    }

    companion object {
        const val BACKUP_SCHEMA = "swift_cube_backup_v1"
        const val CSV_HEADER = "session,event,rawTimeMs,penalty,effectiveMs,formatted,scramble,timestampMs,note"
    }
}
