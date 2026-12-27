package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.auth.RegistrationLanguages
import com.example.auth.SessionMode
import com.example.model.CubingDefaults
import com.example.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private val Context.swiftCubePreferences: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_preferences",
)

/**
 * Local-only device preferences. Strictly excludes passwords, tokens, or auth secrets.
 * Note: [sessionMode] = AUTHENTICATED is verified against [com.example.auth.AuthRepository]
 * at runtime and is never trusted alone to grant an authenticated session.
 */
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingCompleted: Boolean = false,
    val sessionMode: SessionMode = SessionMode.LOGGED_OUT,
    val preferredLanguage: String = RegistrationLanguages.DEFAULT_CODE,
    val preferredEvent: String = CubingDefaults.DEFAULT_EVENT,
    val preferredMethod: String = CubingDefaults.DEFAULT_METHOD,
    // Phase 8 additions
    val homeTourPrompted: Boolean = false,
    val homeTourCompleted: Boolean = false,
    val profileAvatarPath: String? = null,
    val cloudSyncEnabled: Boolean = true,
    val offlineOnlyAssistant: Boolean = false,
    val localNotificationsEnabled: Boolean = false,
)

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setSessionMode(sessionMode: SessionMode)
    suspend fun setPreferredLanguage(languageCode: String)
    suspend fun setPreferredEvent(event: String)
    suspend fun setPreferredMethod(method: String)
    suspend fun completeOnboarding(
        themeMode: ThemeMode,
        preferredEvent: String,
        preferredMethod: String,
    )

    // Phase 8 methods (default no-ops keep existing test fakes compatible)
    suspend fun setHomeTourState(prompted: Boolean, completed: Boolean) {}
    suspend fun setProfileAvatarPath(path: String?) {}
    suspend fun setCloudSyncEnabled(enabled: Boolean) {}
    suspend fun setOfflineOnlyAssistant(enabled: Boolean) {}
    suspend fun setLocalNotificationsEnabled(enabled: Boolean) {}
    suspend fun copyProfileAvatarFromUri(uri: Uri): String? = null
    suspend fun clearProfileAvatar() {}
}

class DataStorePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
    private val appContext: Context? = null,
) : PreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SESSION_MODE = stringPreferencesKey("session_mode")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val PREFERRED_EVENT = stringPreferencesKey("preferred_event")
        val PREFERRED_METHOD = stringPreferencesKey("preferred_method")
        val HOME_TOUR_PROMPTED = booleanPreferencesKey("home_tour_prompted")
        val HOME_TOUR_COMPLETED = booleanPreferencesKey("home_tour_completed")
        val PROFILE_AVATAR_PATH = stringPreferencesKey("profile_avatar_path")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val OFFLINE_ONLY_ASSISTANT = booleanPreferencesKey("offline_only_assistant")
        val LOCAL_NOTIFICATIONS_ENABLED = booleanPreferencesKey("local_notifications_enabled")
    }

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
        UserPreferences(
            themeMode = ThemeMode.fromStorageKey(prefs[Keys.THEME_MODE]),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            sessionMode = SessionMode.fromStorageKey(prefs[Keys.SESSION_MODE]),
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: RegistrationLanguages.DEFAULT_CODE,
            preferredEvent = prefs[Keys.PREFERRED_EVENT] ?: CubingDefaults.DEFAULT_EVENT,
            preferredMethod = prefs[Keys.PREFERRED_METHOD] ?: CubingDefaults.DEFAULT_METHOD,
            homeTourPrompted = prefs[Keys.HOME_TOUR_PROMPTED] ?: false,
            homeTourCompleted = prefs[Keys.HOME_TOUR_COMPLETED] ?: false,
            profileAvatarPath = prefs[Keys.PROFILE_AVATAR_PATH]?.takeIf { it.isNotBlank() },
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: true,
            offlineOnlyAssistant = prefs[Keys.OFFLINE_ONLY_ASSISTANT] ?: false,
            localNotificationsEnabled = prefs[Keys.LOCAL_NOTIFICATIONS_ENABLED] ?: false,
        )
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = themeMode.storageKey }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setSessionMode(sessionMode: SessionMode) {
        // Never persist an unverified AUTHENTICATED flag on disk.
        val safeMode = if (sessionMode == SessionMode.AUTHENTICATED) {
            SessionMode.LOGGED_OUT
        } else {
            sessionMode
        }
        dataStore.edit { it[Keys.SESSION_MODE] = safeMode.storageKey }
    }

    override suspend fun setPreferredLanguage(languageCode: String) {
        dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = languageCode }
    }

    override suspend fun setPreferredEvent(event: String) {
        dataStore.edit { it[Keys.PREFERRED_EVENT] = event }
    }

    override suspend fun setPreferredMethod(method: String) {
        dataStore.edit { it[Keys.PREFERRED_METHOD] = method }
    }

    override suspend fun completeOnboarding(
        themeMode: ThemeMode,
        preferredEvent: String,
        preferredMethod: String,
    ) {
        dataStore.edit {
            it[Keys.THEME_MODE] = themeMode.storageKey
            it[Keys.PREFERRED_EVENT] = preferredEvent
            it[Keys.PREFERRED_METHOD] = preferredMethod
            it[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    override suspend fun setHomeTourState(prompted: Boolean, completed: Boolean) {
        dataStore.edit {
            it[Keys.HOME_TOUR_PROMPTED] = prompted
            it[Keys.HOME_TOUR_COMPLETED] = completed
        }
    }

    override suspend fun setProfileAvatarPath(path: String?) {
        dataStore.edit {
            if (path.isNullOrBlank()) it.remove(Keys.PROFILE_AVATAR_PATH)
            else it[Keys.PROFILE_AVATAR_PATH] = path
        }
    }

    override suspend fun setCloudSyncEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }

    override suspend fun setOfflineOnlyAssistant(enabled: Boolean) {
        dataStore.edit { it[Keys.OFFLINE_ONLY_ASSISTANT] = enabled }
    }

    override suspend fun setLocalNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.LOCAL_NOTIFICATIONS_ENABLED] = enabled }
    }

    override suspend fun copyProfileAvatarFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val ctx = appContext ?: return@withContext null
        runCatching {
            val input = ctx.contentResolver.openInputStream(uri) ?: return@runCatching null
            val bitmap = input.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val maxDim = 512
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap
            }
            val dest = File(ctx.filesDir, "profile_avatar.jpg")
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            setProfileAvatarPath(dest.absolutePath)
            dest.absolutePath
        }.getOrNull()
    }

    override suspend fun clearProfileAvatar() {
        val ctx = appContext
        withContext(Dispatchers.IO) {
            if (ctx != null) {
                runCatching {
                    val file = File(ctx.filesDir, "profile_avatar.jpg")
                    if (file.exists()) file.delete()
                }
            }
        }
        setProfileAvatarPath(null)
    }

    companion object {
        fun create(context: Context): DataStorePreferencesRepository {
            val appCtx = context.applicationContext
            return DataStorePreferencesRepository(appCtx.swiftCubePreferences, appCtx)
        }
    }
}
