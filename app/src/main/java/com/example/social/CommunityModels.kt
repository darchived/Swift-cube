package com.example.social

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.communityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_community"
)

/**
 * Server-aligned Founder allowlist mirroring `firestore.rules`.
 * Regular users can NEVER self-assign `FOUNDER`, `ADMIN`, `MOD`, or `SWIFT_AI`.
 */
object FounderRegistry {
    const val MAIN_FOUNDER_EMAIL = "goiled112@gmail.com"
    const val MAIN_FOUNDER_NAME = "st3rlight"
    const val MAIN_FOUNDER_HEADER = "FOUNDER · ST3RLIGHT"
    val SUB_FOUNDER_EMAILS: Set<String> = setOf(
        "flidestar5@gmail.com",
        "phaethon5090@gmail.com",
    )
    val ALL_FOUNDER_EMAILS: Set<String> = setOf(MAIN_FOUNDER_EMAIL) + SUB_FOUNDER_EMAILS
    val RESERVED_PRIVILEGED_KEYS: Set<String> = setOf(
        "founder", "admin", "mod", "moderator", "staff", "owner", "swift_ai",
    )

    fun isMainFounder(email: String?): Boolean =
        email?.trim()?.lowercase() == MAIN_FOUNDER_EMAIL

    fun isFounderEmail(email: String?): Boolean {
        val norm = email?.trim()?.lowercase() ?: return false
        return norm in ALL_FOUNDER_EMAILS
    }

    fun isSubFounder(email: String?): Boolean {
        val norm = email?.trim()?.lowercase() ?: return false
        return norm in SUB_FOUNDER_EMAILS
    }

    fun sanitizeRolesForUser(requestedKeys: List<String>, verifiedEmail: String?): List<String> {
        val isFounder = isFounderEmail(verifiedEmail)
        val filtered = linkedSetOf<String>()
        if (isFounder) {
            filtered.add(DisplayRole.FOUNDER.key)
        }
        requestedKeys.forEach { raw ->
            val key = raw.trim().lowercase()
            if (key.isEmpty()) return@forEach
            if (key in RESERVED_PRIVILEGED_KEYS && !(key == DisplayRole.FOUNDER.key && isFounder)) {
                return@forEach
            }
            if (filtered.size < 5) filtered.add(key)
        }
        return filtered.toList()
    }
}

object CommunityCooldowns {
    const val USERNAME_COOLDOWN_MS = 30L * 24L * 60L * 60L * 1_000L // 30 days
    const val DISPLAY_NAME_COOLDOWN_MS = 7L * 24L * 60L * 60L * 1_000L // 7 days

    fun daysRemaining(lastChangedAtMs: Long, cooldownMs: Long, nowMs: Long): Int {
        if (lastChangedAtMs <= 0L) return 0
        val elapsed = (nowMs - lastChangedAtMs).coerceAtLeast(0L)
        if (elapsed >= cooldownMs) return 0
        val remainingMs = cooldownMs - elapsed
        return ((remainingMs + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(1)
    }
}

/**
 * Curated display role badges that cubers can equip on their profile and community posts.
 * Privileged badges (`FOUNDER`) are strictly locked to verified emails and excluded from Sub Drawer.
 */
enum class DisplayRole(
    val key: String,
    val label: String,
    val badgeText: String,
    val isPrivileged: Boolean = false,
) {
    FOUNDER("founder", "Founder", "FOUNDER", isPrivileged = true),
    SUB_8("sub_8", "Sub-8", "SUB-8"),
    SUB_10("sub_10", "Sub-10", "SUB-10"),
    SUB_12("sub_12", "Sub-12", "SUB-12"),
    SUB_15("sub_15", "Sub-15", "SUB-15"),
    SUB_20("sub_20", "Sub-20", "SUB-20"),
    SUB_30("sub_30", "Sub-30", "SUB-30"),
    SUB_60("sub_60", "Sub-60", "SUB-60"),
    AUTO_TRACK_PRO("auto_track_pro", "Auto Track Pro", "AUTO TRACK"),
    FRONT_CAM_SPECIALIST("front_cam_specialist", "Front-Cam Specialist", "FRONT-CAM");

    companion object {
        val publicSubDrawerRoles: List<DisplayRole> = entries.filterNot { it.isPrivileged }

        fun fromKey(key: String?): DisplayRole? {
            if (key.isNullOrBlank()) return null
            val normalized = key.trim().lowercase()
            if (normalized == "swift_ai") return null
            return entries.firstOrNull { it.key == normalized || it.name.lowercase() == normalized }
        }
    }
}

enum class CommunityLeaderboardEvent(
    val key: String,
    val label: String,
    val shortLabel: String,
) {
    THREE("333", "3×3×3", "3×3"),
    AUTO_TRACK("auto_track", "Auto Track AR", "AR"),
    TWO("222", "2×2×2", "2×2");
}

enum class CommunityTab(val key: String, val label: String) {
    PROFILE("profile", "Profile & Roles"),
    LEADERBOARDS("leaderboards", "Leaderboards"),
    WORLD_CHAT("world_chat", "World Chat"),
    FEED("feed", "Feed"),
}

data class CommunityStatsSummary(
    val bestSingleMs: Long? = null,
    val ao5Ms: Long? = null,
    val ao12Ms: Long? = null,
    val autoTrackPbMs: Long? = null,
    val bestTwoByTwoMs: Long? = null,
    val totalSolves: Int = 0,
)

data class WorldChatItem(
    val id: String,
    val senderUid: String,
    val senderUsername: String,
    val senderDisplayName: String,
    val senderRoles: List<String>,
    val text: String,
    val isAiMessage: Boolean = false,
    val replyTag: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)

data class LocalCommunityProfile(
    val userId: String = "",
    val handle: String = "",
    val displayName: String = "",
    val headerTag: String = "",
    val bio: String = "",
    val roles: List<String> = emptyList(),
    val customRoleTag: String = "",
    val usernameChangedAtMs: Long = 0L,
    val displayNameChangedAtMs: Long = 0L,
    val bestSingleMs: Long? = null,
    val ao5Ms: Long? = null,
    val ao12Ms: Long? = null,
    val autoTrackPbMs: Long? = null,
    val bestTwoByTwoMs: Long? = null,
    val totalSolves: Int = 0,
    val updatedAtEpochMs: Long = 0L,
    val isSyncedToCloud: Boolean = false,
) {
    val isHeaderLocked: Boolean get() = headerTag.isNotBlank()

    fun usernameCooldownDaysLeft(nowMs: Long = System.currentTimeMillis()): Int =
        CommunityCooldowns.daysRemaining(usernameChangedAtMs, CommunityCooldowns.USERNAME_COOLDOWN_MS, nowMs)

    fun displayNameCooldownDaysLeft(nowMs: Long = System.currentTimeMillis()): Int =
        CommunityCooldowns.daysRemaining(displayNameChangedAtMs, CommunityCooldowns.DISPLAY_NAME_COOLDOWN_MS, nowMs)

    fun normalizedRoles(maxCount: Int = 5): List<String> {
        val result = linkedSetOf<String>()
        roles.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && result.size < maxCount) {
                result.add(trimmed)
            }
        }
        return result.toList()
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("userId", userId)
        put("handle", handle)
        put("displayName", displayName)
        put("headerTag", headerTag)
        put("bio", bio)
        put("roles", JSONArray(normalizedRoles()))
        put("customRoleTag", customRoleTag)
        put("usernameChangedAtMs", usernameChangedAtMs)
        put("displayNameChangedAtMs", displayNameChangedAtMs)
        if (bestSingleMs != null) put("bestSingleMs", bestSingleMs)
        if (ao5Ms != null) put("ao5Ms", ao5Ms)
        if (ao12Ms != null) put("ao12Ms", ao12Ms)
        if (autoTrackPbMs != null) put("autoTrackPbMs", autoTrackPbMs)
        if (bestTwoByTwoMs != null) put("bestTwoByTwoMs", bestTwoByTwoMs)
        put("totalSolves", totalSolves)
        put("updatedAtEpochMs", updatedAtEpochMs)
        put("isSyncedToCloud", isSyncedToCloud)
    }

    companion object {
        fun fromJson(json: JSONObject?): LocalCommunityProfile {
            if (json == null) return LocalCommunityProfile()
            val rolesList = mutableListOf<String>()
            val rolesArr = json.optJSONArray("roles")
            if (rolesArr != null) {
                for (i in 0 until rolesArr.length()) {
                    val value = rolesArr.optString(i, "").trim()
                    if (value.isNotEmpty()) rolesList.add(value)
                }
            }
            return LocalCommunityProfile(
                userId = json.optString("userId", ""),
                handle = json.optString("handle", ""),
                displayName = json.optString("displayName", ""),
                headerTag = json.optString("headerTag", ""),
                bio = json.optString("bio", ""),
                roles = rolesList.take(5),
                customRoleTag = json.optString("customRoleTag", ""),
                usernameChangedAtMs = json.optLong("usernameChangedAtMs", 0L).coerceAtLeast(0L),
                displayNameChangedAtMs = json.optLong("displayNameChangedAtMs", 0L).coerceAtLeast(0L),
                bestSingleMs = json.optLong("bestSingleMs", -1L).takeIf { it > 0L },
                ao5Ms = json.optLong("ao5Ms", -1L).takeIf { it > 0L },
                ao12Ms = json.optLong("ao12Ms", -1L).takeIf { it > 0L },
                autoTrackPbMs = json.optLong("autoTrackPbMs", -1L).takeIf { it > 0L },
                bestTwoByTwoMs = json.optLong("bestTwoByTwoMs", -1L).takeIf { it > 0L },
                totalSolves = json.optInt("totalSolves", 0).coerceAtLeast(0),
                updatedAtEpochMs = json.optLong("updatedAtEpochMs", 0L).coerceAtLeast(0L),
                isSyncedToCloud = json.optBoolean("isSyncedToCloud", false),
            )
        }
    }
}

data class LocalCommunityPost(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorRoles: List<String>,
    val customRoleTag: String = "",
    val message: String,
    val eventKey: String = CommunityLeaderboardEvent.THREE.key,
    val timeMs: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val isDeviceDraft: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("authorId", authorId)
        put("authorName", authorName)
        put("authorHandle", authorHandle)
        put("authorRoles", JSONArray(authorRoles))
        put("customRoleTag", customRoleTag)
        put("message", message)
        put("eventKey", eventKey)
        if (timeMs != null) put("timeMs", timeMs)
        put("createdAtEpochMs", createdAtEpochMs)
        put("isDeviceDraft", isDeviceDraft)
    }

    companion object {
        fun fromJson(json: JSONObject): LocalCommunityPost {
            val rolesList = mutableListOf<String>()
            val rolesArr = json.optJSONArray("authorRoles")
            if (rolesArr != null) {
                for (i in 0 until rolesArr.length()) {
                    val value = rolesArr.optString(i, "").trim()
                    if (value.isNotEmpty()) rolesList.add(value)
                }
            }
            return LocalCommunityPost(
                id = json.optString("id", ""),
                authorId = json.optString("authorId", ""),
                authorName = json.optString("authorName", "Cuber"),
                authorHandle = json.optString("authorHandle", ""),
                authorRoles = rolesList.take(5),
                customRoleTag = json.optString("customRoleTag", ""),
                message = json.optString("message", ""),
                eventKey = json.optString("eventKey", CommunityLeaderboardEvent.THREE.key),
                timeMs = json.optLong("timeMs", -1L).takeIf { it > 0L },
                createdAtEpochMs = json.optLong("createdAtEpochMs", 0L),
                isDeviceDraft = json.optBoolean("isDeviceDraft", true),
            )
        }
    }
}

interface CommunityPreferencesRepository {
    val localProfileFlow: Flow<LocalCommunityProfile>
    val localDraftPostsFlow: Flow<List<LocalCommunityPost>>
    suspend fun saveLocalProfile(profile: LocalCommunityProfile)
    suspend fun saveLocalDraftPosts(posts: List<LocalCommunityPost>)
}

class DataStoreCommunityPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : CommunityPreferencesRepository {

    private val profileKey = stringPreferencesKey("local_community_profile_json")
    private val draftPostsKey = stringPreferencesKey("local_community_draft_posts_json")

    override val localProfileFlow: Flow<LocalCommunityProfile> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            val raw = prefs[profileKey].orEmpty()
            if (raw.isBlank()) {
                LocalCommunityProfile()
            } else {
                runCatching { LocalCommunityProfile.fromJson(JSONObject(raw)) }
                    .getOrDefault(LocalCommunityProfile())
            }
        }

    override val localDraftPostsFlow: Flow<List<LocalCommunityPost>> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            val raw = prefs[draftPostsKey].orEmpty()
            if (raw.isBlank()) {
                emptyList()
            } else {
                runCatching {
                    val arr = JSONArray(raw)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            add(LocalCommunityPost.fromJson(obj))
                        }
                    }
                }.getOrDefault(emptyList())
            }
        }

    override suspend fun saveLocalProfile(profile: LocalCommunityProfile) {
        dataStore.edit { prefs ->
            prefs[profileKey] = profile.toJson().toString()
        }
    }

    override suspend fun saveLocalDraftPosts(posts: List<LocalCommunityPost>) {
        val arr = JSONArray()
        posts.take(40).forEach { arr.put(it.toJson()) }
        dataStore.edit { prefs ->
            prefs[draftPostsKey] = arr.toString()
        }
    }

    companion object {
        fun create(context: Context): DataStoreCommunityPreferencesRepository =
            DataStoreCommunityPreferencesRepository(context.applicationContext.communityDataStore)
    }
}
