package com.example.cloud

import android.content.Context
import com.example.R
import com.example.assistant.AssistantMessage
import com.example.auth.AuthValidators
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

/**
 * Cloud Firestore repository strictly bound to the single provisioned named database
 * (`R.string.firestore_database_id`). Enforces fail-fast auth checks, atomic username
 * reservations, partial updates preserving `createdAt`, soft-delete tombstones, and
 * structured error logging via [handleFirestoreError].
 */
class SwiftCubeCloudRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext),
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google before accessing cloud storage.")

    // ---- User Profile & Atomic Username Reservation ----

    suspend fun fetchUserProfile(uid: String? = auth.currentUser?.uid): Result<CloudUserProfile?> {
        val targetUid = uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$targetUid"
        return try {
            val snap = db.collection("users").document(targetUid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun isUsernameAvailable(username: String): Result<Boolean> {
        val lower = username.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return Result.success(false)
        val path = "usernames/$lower"
        return try {
            val uid = requireUserId()
            val snap = db.collection("usernames").document(lower).get().await()
            val available = !snap.exists() || snap.getString("uid") == uid
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically reserves `/usernames/{usernameLower}` and creates `/users/{uid}` in a single
     * WriteBatch so `existsAfter`/`getAfter` rules pass and duplicate usernames are impossible.
     */
    suspend fun reserveUsernameAndCreateProfile(
        username: String,
        displayName: String,
        email: String?,
        emailVerified: Boolean,
        languageCode: String,
        preferredEvent: String,
        preferredMethod: String,
        themeMode: String,
    ): Result<CloudUserProfile> {
        val cleanUsername = username.trim()
        val validationError = AuthValidators.validateUsername(cleanUsername)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val lower = cleanUsername.lowercase(Locale.ROOT)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val usernameRef = db.collection("usernames").document(lower)
            val userRef = db.collection("users").document(uid)

            val existingName = usernameRef.get().await()
            if (existingName.exists() && existingName.getString("uid") != uid) {
                return Result.failure(IllegalStateException("Username @$cleanUsername is already taken."))
            }

            val profile = CloudUserProfile(
                userId = uid,
                username = cleanUsername,
                usernameLower = lower,
                displayName = displayName.trim().take(40).ifBlank { cleanUsername },
                email = email,
                emailVerified = emailVerified,
                languageCode = languageCode,
                preferredEvent = preferredEvent,
                preferredMethod = preferredMethod,
                themeMode = themeMode,
                provider = "GOOGLE",
                notificationsEnabled = false,
            )

            val batch = db.batch()
            if (!existingName.exists()) {
                batch.set(
                    usernameRef,
                    mapOf(
                        "uid" to uid,
                        "username" to cleanUsername,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.set(userRef, profile.toCreateMap())
            batch.commit().await()
            Result.success(profile.copy(id = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun changeUsername(
        oldUsername: String,
        newUsername: String,
    ): Result<String> {
        val cleanNew = newUsername.trim()
        val err = AuthValidators.validateUsername(cleanNew)
        if (err != null) return Result.failure(IllegalArgumentException(err))

        val oldLower = oldUsername.trim().lowercase(Locale.ROOT)
        val newLower = cleanNew.lowercase(Locale.ROOT)
        if (oldLower == newLower && oldUsername == cleanNew) return Result.success(cleanNew)

        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val newRef = db.collection("usernames").document(newLower)
            val userRef = db.collection("users").document(uid)

            val existingNew = newRef.get().await()
            if (existingNew.exists() && existingNew.getString("uid") != uid) {
                return Result.failure(IllegalStateException("Username @$cleanNew is already taken."))
            }

            val batch = db.batch()
            if (oldLower != newLower) {
                batch.set(
                    newRef,
                    mapOf(
                        "uid" to uid,
                        "username" to cleanNew,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                if (oldLower.isNotBlank()) {
                    batch.delete(db.collection("usernames").document(oldLower))
                }
            }
            batch.update(
                userRef,
                mapOf(
                    "username" to cleanNew,
                    "usernameLower" to newLower,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(cleanNew)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(
        displayName: String? = null,
        languageCode: String? = null,
        preferredEvent: String? = null,
        preferredMethod: String? = null,
        themeMode: String? = null,
        notificationsEnabled: Boolean? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastActiveAt" to FieldValue.serverTimestamp(),
            )
            displayName?.trim()?.take(40)?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it }
            languageCode?.trim()?.take(16)?.takeIf { it.length >= 2 }?.let { updates["languageCode"] = it }
            preferredEvent?.trim()?.take(32)?.let { updates["preferredEvent"] = it }
            preferredMethod?.trim()?.take(32)?.let { updates["preferredMethod"] = it }
            themeMode?.lowercase(Locale.ROOT)?.takeIf { it in setOf("light", "dark", "system") }?.let {
                updates["themeMode"] = it
            }
            notificationsEnabled?.let { updates["notificationsEnabled"] = it }

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Sessions & Solves Sync ----

    suspend fun fetchSessions(): Result<List<CloudTimerSession>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/sessions"
        return try {
            val snap = db.collection("users").document(uid).collection("sessions").get().await()
            val list = snap.toObjects(
                CloudTimerSession::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSession(sessionId: String, session: CloudTimerSession): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("sessions").document(sessionId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                val existingUpdated = existing.getLong("clientUpdatedAtMs") ?: 0L
                if (CloudSyncKeys.shouldOverwrite(existingUpdated, session.clientUpdatedAtMs)) {
                    ref.update(session.toUpdateMap()).await()
                }
            } else {
                ref.set(session.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchSolves(): Result<List<CloudTimerSolve>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/solves"
        return try {
            val snap = db.collection("users").document(uid).collection("solves").get().await()
            val list = snap.toObjects(
                CloudTimerSolve::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSolve(solveId: String, solve: CloudTimerSolve): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/solves/$solveId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("solves").document(solveId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                val existingUpdated = existing.getLong("clientUpdatedAtMs") ?: 0L
                if (CloudSyncKeys.shouldOverwrite(existingUpdated, solve.clientUpdatedAtMs)) {
                    ref.update(solve.toUpdateMap()).await()
                }
            } else {
                ref.set(solve.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Module Snapshots ----

    suspend fun uploadModuleSnapshot(
        moduleKey: String,
        data: Map<String, Any>,
        schemaVersion: Long = 1L,
        clientUpdatedAtMs: Long = System.currentTimeMillis(),
    ): Result<Unit> {
        if (moduleKey !in CloudSyncKeys.ALLOWED_MODULE_KEYS) {
            return Result.failure(IllegalArgumentException("Unsupported module snapshot key: $moduleKey"))
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/snapshots/$moduleKey"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("snapshots").document(moduleKey)
            path = ref.path
            val snapshot = CloudModuleSnapshot(
                moduleKey = moduleKey,
                schemaVersion = schemaVersion,
                clientUpdatedAtMs = clientUpdatedAtMs,
                data = data,
            )
            val existing = ref.get().await()
            if (existing.exists()) {
                val existingUpdated = existing.getLong("clientUpdatedAtMs") ?: 0L
                if (CloudSyncKeys.shouldOverwrite(existingUpdated, clientUpdatedAtMs)) {
                    ref.update(snapshot.toUpdateMap()).await()
                }
            } else {
                ref.set(snapshot.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Assistant Messages & Daily Quota ----

    fun observeAssistantMessages(limitCount: Long = 120L): Flow<List<AssistantMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/assistant_messages"
        emitAll(
            db.collection("users").document(uid).collection("assistant_messages")
                .orderBy("timestampMs", Query.Direction.ASCENDING)
                .limitToLast(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudAssistantMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { it.toLocal() }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exToLog = fsError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun saveAssistantMessage(
        message: AssistantMessage,
        modelTag: String? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assistant_messages/${message.id}"
        return try {
            val uid = requireUserId()
            val safeId = CloudSyncKeys.messageKey(message.role.storageKey, message.timestampMs, message.text)
            val ref = db.collection("users").document(uid).collection("assistant_messages").document(safeId)
            path = ref.path
            val dto = CloudAssistantMessage(
                role = message.role.storageKey,
                text = message.text,
                timestampMs = message.timestampMs,
                offlineReply = message.isOfflineReply,
                modelTag = modelTag,
            )
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(dto.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAssistantMessages(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assistant_messages"
        return try {
            val uid = requireUserId()
            path = "users/$uid/assistant_messages"
            val col = db.collection("users").document(uid).collection("assistant_messages")
            val docs = col.get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun getDailyAiUsage(dateKey: String = CloudSyncKeys.utcDateKey()): Result<CloudAssistantUsage> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/assistant_usage/$dateKey"
        return try {
            val snap = db.collection("users").document(uid).collection("assistant_usage").document(dateKey).get().await()
            if (!snap.exists()) {
                Result.success(CloudAssistantUsage(dateKey = dateKey, requestCount = 0L))
            } else {
                val obj = snap.toObject(
                    CloudAssistantUsage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: CloudAssistantUsage(dateKey = dateKey)
                Result.success(obj)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Increments today's AI request count by exactly +1 (strictly matched in `firestore.rules`).
     */
    suspend fun incrementDailyAiUsage(
        dateKey: String = CloudSyncKeys.utcDateKey(),
        maxDailyLimit: Long = CloudAssistantUsage.DEFAULT_DAILY_AI_LIMIT,
    ): Result<Long> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assistant_usage/$dateKey"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("assistant_usage").document(dateKey)
            path = ref.path
            val snap = ref.get().await()
            val nextCount = if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "dateKey" to dateKey,
                        "requestCount" to 1L,
                        "maxDailyLimit" to maxDailyLimit,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
                1L
            } else {
                val current = snap.getLong("requestCount") ?: 0L
                ref.update(
                    mapOf(
                        "requestCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
                current + 1L
            }
            Result.success(nextCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Community Profiles, Leaderboards & Feed ----

    fun observeCommunityProfiles(limitCount: Long = 50L): Flow<List<CloudCommunityProfile>> = flow {
        requireUserId()
        val path = "community_profiles"
        emitAll(
            db.collection("community_profiles")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudCommunityProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exToLog = fsError ?: (error as? Exception)
                    if (exToLog != null) handleFirestoreError(exToLog, OperationType.LIST, path)
                    throw error
                },
        )
    }

    suspend fun upsertCommunityProfile(profile: CloudCommunityProfile): Result<Unit> {
        var path = "community_profiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("community_profiles").document(uid)
            path = ref.path
            val normalized = profile.copy(userId = uid)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(normalized.toUpdateMap()).await()
            } else {
                ref.set(normalized.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCommunityPosts(limitCount: Long = 50L): Flow<List<CloudCommunityPost>> = flow {
        requireUserId()
        val path = "community_posts"
        emitAll(
            db.collection("community_posts")
                .orderBy("timestampMs", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudCommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exToLog = fsError ?: (error as? Exception)
                    if (exToLog != null) handleFirestoreError(exToLog, OperationType.LIST, path)
                    throw error
                },
        )
    }

    suspend fun createCommunityPost(postId: String, post: CloudCommunityPost): Result<Unit> {
        var path = "community_posts/$postId"
        return try {
            val uid = requireUserId()
            val safeId = postId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64).ifBlank { "post_${System.currentTimeMillis()}" }
            val ref = db.collection("community_posts").document(safeId)
            path = ref.path
            ref.set(post.copy(authorUid = uid).toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCommunityPost(postId: String): Result<Unit> {
        var path = "community_posts/$postId"
        return try {
            requireUserId()
            val ref = db.collection("community_posts").document(postId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Real-Time World Chat (with live @Swift AI replies) ----

    fun observeWorldChatMessages(limitCount: Long = 80L): Flow<List<CloudWorldChatMessage>> = flow {
        requireUserId()
        val path = "world_chat"
        emitAll(
            db.collection("world_chat")
                .orderBy("timestampMs", Query.Direction.ASCENDING)
                .limitToLast(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudWorldChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val exToLog = fsError ?: (error as? Exception)
                    if (exToLog != null) handleFirestoreError(exToLog, OperationType.LIST, path)
                    throw error
                },
        )
    }

    suspend fun sendWorldChatMessage(messageId: String, message: CloudWorldChatMessage): Result<Unit> {
        var path = "world_chat/$messageId"
        return try {
            val uid = requireUserId()
            val safeId = messageId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64).ifBlank { "msg_${System.currentTimeMillis()}" }
            val ref = db.collection("world_chat").document(safeId)
            path = ref.path
            ref.set(message.copy(senderUid = uid).toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorldChatMessage(messageId: String): Result<Unit> {
        var path = "world_chat/$messageId"
        return try {
            requireUserId()
            val ref = db.collection("world_chat").document(messageId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Account Deletion Cleanup (Spark-plan client-side batch delete) ----

    suspend fun deleteAllUserCloudData(usernameToRelease: String?): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userDoc = db.collection("users").document(uid)
            val subcollections = listOf(
                "sessions",
                "solves",
                "snapshots",
                "assistant_messages",
                "assistant_usage",
            )
            for (sub in subcollections) {
                val docs = userDoc.collection(sub).get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            val authoredPosts = db.collection("community_posts")
                .whereEqualTo("authorUid", uid)
                .get()
                .await()
                .documents
            authoredPosts.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            val batch = db.batch()
            val lower = usernameToRelease?.trim()?.lowercase(Locale.ROOT)
            if (!lower.isNullOrBlank()) {
                batch.delete(db.collection("usernames").document(lower))
            }
            batch.delete(db.collection("community_profiles").document(uid))
            batch.delete(userDoc)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val databaseId = context.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(databaseId)
            runCatching {
                firestore.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder().build(),
                    )
                }
            }
            return firestore
        }
    }
}
