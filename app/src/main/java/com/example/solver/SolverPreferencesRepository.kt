package com.example.solver

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.solverDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_solver",
)

interface SolverPreferencesRepository {
    val savedSolutions: Flow<List<SavedSolution>>
    val explanationMode: Flow<SolverExplanationMode>
    val playbackSpeedMs: Flow<Int>

    suspend fun saveSolutions(solutions: List<SavedSolution>)
    suspend fun saveExplanationMode(mode: SolverExplanationMode)
    suspend fun savePlaybackSpeedMs(speedMs: Int)
}

class DataStoreSolverPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : SolverPreferencesRepository {

    private object Keys {
        val SAVED_SOLUTIONS_JSON = stringPreferencesKey("solver_saved_solutions_json")
        val EXPLANATION_MODE = stringPreferencesKey("solver_explanation_mode")
        val PLAYBACK_SPEED_MS = intPreferencesKey("solver_playback_speed_ms")
    }

    private val safeData: Flow<Preferences> = dataStore.data.catch { err ->
        if (err is IOException) emit(emptyPreferences()) else throw err
    }

    override val savedSolutions: Flow<List<SavedSolution>> = safeData.map { prefs ->
        SavedSolution.listFromJsonString(prefs[Keys.SAVED_SOLUTIONS_JSON])
    }

    override val explanationMode: Flow<SolverExplanationMode> = safeData.map { prefs ->
        SolverExplanationMode.fromKey(prefs[Keys.EXPLANATION_MODE])
    }

    override val playbackSpeedMs: Flow<Int> = safeData.map { prefs ->
        (prefs[Keys.PLAYBACK_SPEED_MS] ?: 550).coerceIn(180, 1400)
    }

    override suspend fun saveSolutions(solutions: List<SavedSolution>) {
        dataStore.edit { prefs ->
            prefs[Keys.SAVED_SOLUTIONS_JSON] = SavedSolution.listToJsonString(solutions)
        }
    }

    override suspend fun saveExplanationMode(mode: SolverExplanationMode) {
        dataStore.edit { prefs ->
            prefs[Keys.EXPLANATION_MODE] = mode.storageKey
        }
    }

    override suspend fun savePlaybackSpeedMs(speedMs: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED_MS] = speedMs.coerceIn(180, 1400)
        }
    }

    companion object {
        fun create(context: Context): SolverPreferencesRepository =
            DataStoreSolverPreferencesRepository(context.applicationContext.solverDataStore)
    }
}
