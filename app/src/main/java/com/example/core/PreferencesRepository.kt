package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CubingDefaults
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.swiftCubePreferences: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_preferences",
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingCompleted: Boolean = false,
    val preferredEvent: String = CubingDefaults.DEFAULT_EVENT,
    val preferredMethod: String = CubingDefaults.DEFAULT_METHOD,
)

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setPreferredEvent(event: String)
    suspend fun setPreferredMethod(method: String)
    suspend fun completeOnboarding(
        themeMode: ThemeMode,
        preferredEvent: String,
        preferredMethod: String,
    )
}

class DataStorePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PREFERRED_EVENT = stringPreferencesKey("preferred_event")
        val PREFERRED_METHOD = stringPreferencesKey("preferred_method")
    }

    override val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = ThemeMode.fromStorageKey(prefs[Keys.THEME_MODE]),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            preferredEvent = prefs[Keys.PREFERRED_EVENT] ?: CubingDefaults.DEFAULT_EVENT,
            preferredMethod = prefs[Keys.PREFERRED_METHOD] ?: CubingDefaults.DEFAULT_METHOD,
        )
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = themeMode.storageKey }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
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

    companion object {
        fun create(context: Context): DataStorePreferencesRepository =
            DataStorePreferencesRepository(context.applicationContext.swiftCubePreferences)
    }
}
