package com.example.cloud

import androidx.annotation.Keep
import com.example.assistant.AssistantMessage
import com.example.assistant.AssistantRole
import com.example.auth.AccountProfile
import com.example.auth.AuthProviderType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Zero-trust Firestore DTOs matching `/firebase-blueprint.json` and `/firestore.rules` 1:1.
 * Rules enforced on every DTO:
 * - `@Keep` + `@IgnoreExtraProperties` + default values for every property
 * - `@DocumentId val id: String = ""` is NEVER included in any write map
 * - No `is`-prefixed Boolean properties (avoids CustomClassMapper name mismatch)
 * - Optional null keys omitted via `.filterValues { it != null }`
 */

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val email: String? = null,
    val emailVerified: Boolean = false,
    val languageCode: String = "en",
    val preferredEvent: String = "3×3×3",
    val preferredMethod: String = "Beginner",
    val themeMode: String = "system",
    val provider: String = "GOOGLE",
    val notificationsEnabled: Boolean = false,
    val lastActiveAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toAccountProfile(): AccountProfile = AccountProfile(
        uid = userId.ifBlank { id },
        email = email.orEmpty(),
        username = username,
        languageCode = languageCode.ifBlank { "en" },
        emailVerified = emailVerified,
        provider = AuthProviderType.GOOGLE,
    )

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username,
        "usernameLower" to username.lowercase(Locale.ROOT),
        "displayName" to displayName.trim().take(40).ifBlank { username },
        "email" to email?.take(254),
        "emailVerified" to emailVerified,
        "languageCode" to languageCode.take(16).ifBlank { "en" },
        "preferredEvent" to preferredEvent.take(32),
        "preferredMethod" to preferredMethod.take(32),
        "themeMode" to themeMode.lowercase(Locale.ROOT).let {
            if (it in setOf("light", "dark", "system")) it else "system"
        },
        "provider" to "GOOGLE",
        "notificationsEnabled" to notificationsEnabled,
        "lastActiveAt" to FieldValue.serverTimestamp(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CloudTimerSession(
    @DocumentId val id: String = "",
    val name: String = "",
    val eventId: String = "333",
    val createdAtMs: Long = 0L,
    val defaultSession: Boolean = false,
    val deleted: Boolean = false,
    val clientUpdatedAtMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80).ifBlank { "Session" },
        "eventId" to eventId.trim().take(24).ifBlank { "333" },
        "createdAtMs" to maxOf(0L, createdAtMs),
        "defaultSession" to defaultSession,
        "deleted" to deleted,
        "clientUpdatedAtMs" to maxOf(0L, clientUpdatedAtMs),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80).ifBlank { "Session" },
        "defaultSession" to defaultSession,
        "deleted" to deleted,
        "clientUpdatedAtMs" to maxOf(0L, clientUpdatedAtMs),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudTimerSolve(
    @DocumentId val id: String = "",
    val eventId: String = "333",
    val sessionKey: String = "",
    val rawTimeMs: Long = 1L,
    val penalty: String = "ok",
    val scramble: String = "",
    val timestampMs: Long = 0L,
    val note: String? = null,
    val deleted: Boolean = false,
    val clientUpdatedAtMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "eventId" to eventId.trim().take(24).ifBlank { "333" },
        "sessionKey" to sessionKey.take(128),
        "rawTimeMs" to rawTimeMs.coerceIn(1L, 86_400_000L),
        "penalty" to normalizePenalty(penalty),
        "scramble" to scramble.trim().take(600),
        "timestampMs" to maxOf(0L, timestampMs),
        "note" to note?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
        "deleted" to deleted,
        "clientUpdatedAtMs" to maxOf(0L, clientUpdatedAtMs),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "sessionKey" to sessionKey.take(128),
        "rawTimeMs" to rawTimeMs.coerceIn(1L, 86_400_000L),
        "penalty" to normalizePenalty(penalty),
        "scramble" to scramble.trim().take(600),
        "timestampMs" to maxOf(0L, timestampMs),
        "note" to note?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
        "deleted" to deleted,
        "clientUpdatedAtMs" to maxOf(0L, clientUpdatedAtMs),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }

    companion object {
        private val VALID_PENALTIES = setOf("ok", "plus_two", "dnf")

        fun normalizePenalty(raw: String): String {
            val lower = raw.trim().lowercase(Locale.ROOT)
            return if (lower in VALID_PENALTIES) lower else "ok"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudModuleSnapshot(
    @DocumentId val id: String = "",
    val moduleKey: String = "",
    val schemaVersion: Long = 1L,
    val clientUpdatedAtMs: Long = 0L,
    val data: Map<String, Any> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "moduleKey" to moduleKey,
        "schemaVersion" to schemaVersion.coerceIn(1L, 100L),
        "clientUpdatedAtMs" to maxOf(0L, clientUpdatedAtMs),
        "data" to data.entries.take(100).associate { it.key to it.value },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "schemaVersion" to schemaVersion.coerceIn(1L, 100L),
        "clientUpdatedAtMs" to maxOf(0L, clientUpdatedAtMs),
        "data" to data.entries.take(100).associate { it.key to it.value },
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudAssistantMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val timestampMs: Long = 0L,
    val offlineReply: Boolean = true,
    val modelTag: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toLocal(): AssistantMessage = AssistantMessage(
        id = id.ifBlank { CloudSyncKeys.messageKey(role, timestampMs, text) },
        role = AssistantRole.fromKey(role),
        text = text,
        timestampMs = timestampMs,
        isOfflineReply = offlineReply,
    )

    fun toCreateMap(): Map<String, Any> = mapOf(
        "role" to if (role == "assistant") "assistant" else "user",
        "text" to text.take(12_000).ifBlank { " " },
        "timestampMs" to maxOf(0L, timestampMs),
        "offlineReply" to offlineReply,
        "modelTag" to modelTag?.take(64)?.takeIf { it.isNotBlank() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CloudAssistantUsage(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val requestCount: Long = 0L,
    val maxDailyLimit: Long = DEFAULT_DAILY_AI_LIMIT,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    companion object {
        const val DEFAULT_DAILY_AI_LIMIT = 30L
    }
}

@Keep
@IgnoreExtraProperties
data class CloudCommunityProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val headerTag: String = "",
    val mainEvent: String = "3×3×3",
    val roles: List<String> = emptyList(),
    val customRole: String = "",
    val usernameChangedAtMs: Long = 0L,
    val displayNameChangedAtMs: Long = 0L,
    val bestSingleMs: Long = 0L,
    val bestAo5Ms: Long = 0L,
    val bestAo12Ms: Long = 0L,
    val autoTrackPbMs: Long = 0L,
    val totalSolves: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username.trim().take(16).ifBlank { "cuber" },
        "displayName" to displayName.trim().take(40).ifBlank { username.ifBlank { "Cuber" } },
        "bio" to bio.trim().take(180),
        "headerTag" to headerTag.trim().take(40),
        "mainEvent" to mainEvent.trim().take(32).ifBlank { "3×3×3" },
        "roles" to roles.take(5).map { it.trim().take(32) }.filter { it.isNotEmpty() },
        "customRole" to customRole.trim().take(28),
        "usernameChangedAtMs" to maxOf(0L, usernameChangedAtMs),
        "displayNameChangedAtMs" to maxOf(0L, displayNameChangedAtMs),
        "bestSingleMs" to maxOf(0L, bestSingleMs),
        "bestAo5Ms" to maxOf(0L, bestAo5Ms),
        "bestAo12Ms" to maxOf(0L, bestAo12Ms),
        "autoTrackPbMs" to maxOf(0L, autoTrackPbMs),
        "totalSolves" to maxOf(0L, totalSolves),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "username" to username.trim().take(16).ifBlank { "cuber" },
        "displayName" to displayName.trim().take(40).ifBlank { username.ifBlank { "Cuber" } },
        "bio" to bio.trim().take(180),
        "headerTag" to headerTag.trim().take(40),
        "mainEvent" to mainEvent.trim().take(32).ifBlank { "3×3×3" },
        "roles" to roles.take(5).map { it.trim().take(32) }.filter { it.isNotEmpty() },
        "customRole" to customRole.trim().take(28),
        "usernameChangedAtMs" to maxOf(0L, usernameChangedAtMs),
        "displayNameChangedAtMs" to maxOf(0L, displayNameChangedAtMs),
        "bestSingleMs" to maxOf(0L, bestSingleMs),
        "bestAo5Ms" to maxOf(0L, bestAo5Ms),
        "bestAo12Ms" to maxOf(0L, bestAo12Ms),
        "autoTrackPbMs" to maxOf(0L, autoTrackPbMs),
        "totalSolves" to maxOf(0L, totalSolves),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudCommunityPost(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorRoles: List<String> = emptyList(),
    val eventLabel: String = "3×3×3",
    val message: String = "",
    val resultLabel: String = "",
    val scramble: String = "",
    val timestampMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "authorUid" to authorUid,
        "authorUsername" to authorUsername.trim().take(16).ifBlank { "cuber" },
        "authorDisplayName" to authorDisplayName.trim().take(40).ifBlank { "Cuber" },
        "authorRoles" to authorRoles.take(5).map { it.trim().take(32) }.filter { it.isNotEmpty() },
        "eventLabel" to eventLabel.trim().take(32).ifBlank { "3×3×3" },
        "message" to message.trim().take(400).ifBlank { "PB shared" },
        "resultLabel" to resultLabel.trim().take(40),
        "scramble" to scramble.trim().take(240),
        "timestampMs" to maxOf(0L, timestampMs),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class CloudWorldChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderUsername: String = "",
    val senderDisplayName: String = "",
    val senderRoles: List<String> = emptyList(),
    val text: String = "",
    val aiMessage: Boolean = false,
    val replyTag: String = "",
    val timestampMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "senderUid" to senderUid,
        "senderUsername" to senderUsername.trim().take(16).ifBlank { "cuber" },
        "senderDisplayName" to senderDisplayName.trim().take(40).ifBlank { "Cuber" },
        "senderRoles" to senderRoles.take(5).map { it.trim().take(32) }.filter { it.isNotEmpty() },
        "text" to text.trim().take(600).ifBlank { "..." },
        "aiMessage" to aiMessage,
        "replyTag" to replyTag.trim().take(64),
        "timestampMs" to maxOf(0L, timestampMs),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

/**
 * Deterministic ID and conflict-resolution helpers shared by sync, migration, and unit tests.
 */
object CloudSyncKeys {
    val ALLOWED_MODULE_KEYS = setOf(
        "timer_settings",
        "theme_config",
        "cube_appearance",
        "method_book",
        "training",
        "camera_meta",
    )

    fun sessionKey(eventId: String, name: String, createdAtMs: Long): String {
        val raw = "${eventId.trim().lowercase(Locale.ROOT)}|${name.trim().lowercase(Locale.ROOT)}|$createdAtMs"
        return "sess_${sha256Prefix(raw, 20)}"
    }

    fun solveKey(eventId: String, timestampMs: Long, rawTimeMs: Long, scramble: String): String {
        val raw = "${eventId.trim().lowercase(Locale.ROOT)}|$timestampMs|$rawTimeMs|${scramble.trim()}"
        return "slv_${sha256Prefix(raw, 24)}"
    }

    fun messageKey(role: String, timestampMs: Long, text: String): String {
        val raw = "$role|$timestampMs|${text.take(200)}"
        return "msg_${sha256Prefix(raw, 20)}"
    }

    fun utcDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(nowMs))
    }

    /**
     * Newest-wins conflict resolver: returns true if incoming timestamp is strictly newer.
     */
    fun shouldOverwrite(existingUpdatedAtMs: Long, incomingUpdatedAtMs: Long): Boolean =
        incomingUpdatedAtMs > existingUpdatedAtMs

    /**
     * Safe numeric coercion matching Firestore SDK `Long`/`Double` storage behavior.
     */
    fun readLong(map: Map<String, Any?>, key: String, default: Long = 0L): Long =
        (map[key] as? Number)?.toLong() ?: default

    fun readInt(map: Map<String, Any?>, key: String, default: Int = 0): Int =
        (map[key] as? Number)?.toInt() ?: default

    private fun sha256Prefix(input: String, length: Int): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(length)
    }
}

data class CloudSyncSummary(
    val uploadedSessions: Int = 0,
    val uploadedSolves: Int = 0,
    val downloadedSessions: Int = 0,
    val downloadedSolves: Int = 0,
    val skippedDuplicates: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis(),
)

data class GuestDataSummary(
    val sessionCount: Int = 0,
    val solveCount: Int = 0,
    val assistantMessageCount: Int = 0,
    val hasPreferences: Boolean = false,
) {
    val hasAnyData: Boolean
        get() = sessionCount > 0 || solveCount > 0 || assistantMessageCount > 0
}

sealed class MigrationResult {
    data class Success(val summary: CloudSyncSummary, val message: String) : MigrationResult()
    data class Failure(val message: String) : MigrationResult()
}
