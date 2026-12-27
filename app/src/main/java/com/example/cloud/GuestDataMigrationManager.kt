package com.example.cloud

import com.example.assistant.AssistantHistoryRepository
import com.example.core.PreferencesRepository
import com.example.timer.data.SolveRepository
import com.example.timer.model.SolvePenalty
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Inspects local Guest data (Room sessions/solves + DataStore assistant history + preferences)
 * and performs safe, idempotent, non-destructive two-way sync / migration into Cloud Firestore.
 * Local data is NEVER deleted during migration.
 */
class GuestDataMigrationManager(
    private val solveRepository: SolveRepository,
    private val assistantHistoryRepository: AssistantHistoryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val cloudRepository: SwiftCubeCloudRepository? = null,
) {
    suspend fun inspectLocalGuestData(): GuestDataSummary {
        val sessions = solveRepository.getAllSessionsSnapshot()
        val solves = solveRepository.getAllSolvesSnapshot()
        val messages = assistantHistoryRepository.messages.first()
        val prefs = preferencesRepository.preferences.first()
        return GuestDataSummary(
            sessionCount = sessions.size,
            solveCount = solves.size,
            assistantMessageCount = messages.size,
            hasPreferences = prefs.onboardingCompleted,
        )
    }

    /**
     * Uploads local sessions, solves, preferences snapshot, and assistant messages using
     * deterministic keys so repeated runs are completely idempotent and never duplicate records.
     * Optionally pulls newer cloud sessions/solves back into Room without deleting local records.
     */
    suspend fun syncAndMigrate(pullFromCloud: Boolean = true): MigrationResult {
        val remote = cloudRepository
            ?: return MigrationResult.Failure(
                "Cloud sync is unavailable because Firebase is not configured for this build. Your local data is safe and unchanged.",
            )
        return try {
            val nowMs = System.currentTimeMillis()
            val localSessions = solveRepository.getAllSessionsSnapshot()
            val localSolves = solveRepository.getAllSolvesSnapshot()
            val localSessionKeyById = localSessions.associate { sess ->
                sess.id to CloudSyncKeys.sessionKey(sess.eventId, sess.name, sess.createdAtMs)
            }

            var uploadedSessions = 0
            var uploadedSolves = 0
            var downloadedSessions = 0
            var downloadedSolves = 0
            var skippedDuplicates = 0

            val remoteSessionsResult = remote.fetchSessions()
            if (remoteSessionsResult.isFailure) {
                return MigrationResult.Failure(
                    formatFirestoreUserMessage(
                        remoteSessionsResult.exceptionOrNull()!!,
                        "Could not reach cloud sessions.",
                    ),
                )
            }
            val remoteSessionsByKey = remoteSessionsResult.getOrDefault(emptyList()).associateBy { it.id }

            for (sess in localSessions) {
                val key = localSessionKeyById[sess.id] ?: continue
                val existingRemote = remoteSessionsByKey[key]
                if (existingRemote != null && existingRemote.name == sess.name && !CloudSyncKeys.shouldOverwrite(existingRemote.clientUpdatedAtMs, sess.createdAtMs)) {
                    skippedDuplicates++
                    continue
                }
                val dto = CloudTimerSession(
                    name = sess.name,
                    eventId = sess.eventId,
                    createdAtMs = sess.createdAtMs,
                    defaultSession = sess.isDefault,
                    deleted = false,
                    clientUpdatedAtMs = maxOf(sess.createdAtMs, nowMs),
                )
                remote.upsertSession(key, dto).onSuccess {
                    uploadedSessions++
                }.onFailure { err ->
                    return MigrationResult.Failure(formatFirestoreUserMessage(err, "Failed uploading session ${sess.name}."))
                }
            }

            val remoteSolvesResult = remote.fetchSolves()
            if (remoteSolvesResult.isFailure) {
                return MigrationResult.Failure(
                    formatFirestoreUserMessage(
                        remoteSolvesResult.exceptionOrNull()!!,
                        "Could not reach cloud solves.",
                    ),
                )
            }
            val remoteSolvesByKey = remoteSolvesResult.getOrDefault(emptyList()).associateBy { it.id }

            for (solve in localSolves) {
                val sessionKey = localSessionKeyById[solve.sessionId] ?: continue
                val solveKey = CloudSyncKeys.solveKey(solve.eventId, solve.timestampMs, solve.rawTimeMs, solve.scramble)
                val existingRemote = remoteSolvesByKey[solveKey]
                if (existingRemote != null) {
                    skippedDuplicates++
                    continue
                }
                val dto = CloudTimerSolve(
                    eventId = solve.eventId,
                    sessionKey = sessionKey,
                    rawTimeMs = solve.rawTimeMs,
                    penalty = solve.penalty,
                    scramble = solve.scramble,
                    timestampMs = solve.timestampMs,
                    note = solve.note.takeIf { it.isNotBlank() },
                    deleted = false,
                    clientUpdatedAtMs = maxOf(solve.timestampMs, nowMs),
                )
                remote.upsertSolve(solveKey, dto).onSuccess {
                    uploadedSolves++
                }.onFailure { err ->
                    return MigrationResult.Failure(formatFirestoreUserMessage(err, "Failed uploading solve record."))
                }
            }

            if (pullFromCloud) {
                val currentLocalSessions = solveRepository.getAllSessionsSnapshot().toMutableList()
                val sessionIdByCloudKey = currentLocalSessions.associate {
                    CloudSyncKeys.sessionKey(it.eventId, it.name, it.createdAtMs) to it.id
                }.toMutableMap()

                for (remoteSess in remoteSessionsByKey.values) {
                    if (remoteSess.deleted) continue
                    val key = remoteSess.id.ifBlank {
                        CloudSyncKeys.sessionKey(remoteSess.eventId, remoteSess.name, remoteSess.createdAtMs)
                    }
                    if (key !in sessionIdByCloudKey) {
                        val created = solveRepository.createSession(
                            name = remoteSess.name,
                            eventId = remoteSess.eventId,
                            createdAtMs = if (remoteSess.createdAtMs > 0L) remoteSess.createdAtMs else nowMs,
                            isDefault = false,
                        )
                        sessionIdByCloudKey[key] = created.id
                        currentLocalSessions.add(created)
                        downloadedSessions++
                    }
                }

                for (remoteSolve in remoteSolvesByKey.values) {
                    if (remoteSolve.deleted) continue
                    val targetSessionId = sessionIdByCloudKey[remoteSolve.sessionKey]
                        ?: solveRepository.ensureDefaultSessionForEvent(remoteSolve.eventId).id
                    val isDup = solveRepository.isDuplicateSolve(
                        sessionId = targetSessionId,
                        timestampMs = remoteSolve.timestampMs,
                        rawTimeMs = remoteSolve.rawTimeMs,
                        scramble = remoteSolve.scramble,
                    )
                    if (!isDup) {
                        solveRepository.saveSolve(
                            eventId = remoteSolve.eventId,
                            sessionId = targetSessionId,
                            rawTimeMs = remoteSolve.rawTimeMs,
                            penalty = SolvePenalty.fromStorageKey(remoteSolve.penalty),
                            scramble = remoteSolve.scramble,
                            note = remoteSolve.note.orEmpty(),
                            timestampMs = remoteSolve.timestampMs,
                        )
                        downloadedSolves++
                    }
                }
            }

            // Upload local assistant messages & preferences snapshot (non-destructive)
            val messages = assistantHistoryRepository.messages.first()
            for (msg in messages.takeLast(120)) {
                remote.saveAssistantMessage(msg, modelTag = if (msg.isOfflineReply) "offline" else "gemini")
            }

            val prefs = preferencesRepository.preferences.first()
            remote.uploadModuleSnapshot(
                moduleKey = "timer_settings",
                data = mapOf(
                    "preferredEvent" to prefs.preferredEvent,
                    "preferredMethod" to prefs.preferredMethod,
                    "preferredLanguage" to prefs.preferredLanguage,
                    "themeMode" to prefs.themeMode.storageKey,
                ),
                clientUpdatedAtMs = nowMs,
            )

            val summary = CloudSyncSummary(
                uploadedSessions = uploadedSessions,
                uploadedSolves = uploadedSolves,
                downloadedSessions = downloadedSessions,
                downloadedSolves = downloadedSolves,
                skippedDuplicates = skippedDuplicates,
                syncedAtMs = nowMs,
            )
            MigrationResult.Success(
                summary = summary,
                message = "Synced cleanly: uploaded $uploadedSessions sessions / $uploadedSolves solves, downloaded $downloadedSessions / $downloadedSolves ($skippedDuplicates already matched). Local data preserved.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MigrationResult.Failure(formatFirestoreUserMessage(e, "Sync failed. Your local data was not changed."))
        }
    }
}
