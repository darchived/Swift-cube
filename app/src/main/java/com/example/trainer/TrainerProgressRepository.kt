package com.example.trainer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.trainerProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_trainer_v108",
)

/**
 * Persistence contract for independent progress across Algorithms, the 5 Methods, and Notations.
 */
interface TrainerProgressRepository {
    val progress: Flow<TrainerProgressState>
    suspend fun markAlgorithmCompleted(id: String)
    suspend fun markMethodStageCompleted(methodId: TrainerMethodId, stageId: String)
    suspend fun markNotationCompleted(symbol: String)
    suspend fun resetAll()
}

class InMemoryTrainerProgressRepository(
    initial: TrainerProgressState = TrainerProgressState(),
) : TrainerProgressRepository {
    private val state = MutableStateFlow(initial)
    override val progress: Flow<TrainerProgressState> = state

    override suspend fun markAlgorithmCompleted(id: String) {
        state.value = state.value.markAlgorithmCompleted(id)
    }

    override suspend fun markMethodStageCompleted(methodId: TrainerMethodId, stageId: String) {
        state.value = state.value.markMethodStageCompleted(methodId, stageId)
    }

    override suspend fun markNotationCompleted(symbol: String) {
        state.value = state.value.markNotationCompleted(symbol)
    }

    override suspend fun resetAll() {
        state.value = TrainerProgressState()
    }
}

class DataStoreTrainerProgressRepository(
    private val dataStore: DataStore<Preferences>,
) : TrainerProgressRepository {

    override val progress: Flow<TrainerProgressState> = dataStore.data.map { prefs ->
        decode(prefs[KEY_PROGRESS_JSON])
    }

    override suspend fun markAlgorithmCompleted(id: String) {
        dataStore.edit { prefs ->
            val next = decode(prefs[KEY_PROGRESS_JSON]).markAlgorithmCompleted(id)
            prefs[KEY_PROGRESS_JSON] = encode(next)
        }
    }

    override suspend fun markMethodStageCompleted(methodId: TrainerMethodId, stageId: String) {
        dataStore.edit { prefs ->
            val next = decode(prefs[KEY_PROGRESS_JSON]).markMethodStageCompleted(methodId, stageId)
            prefs[KEY_PROGRESS_JSON] = encode(next)
        }
    }

    override suspend fun markNotationCompleted(symbol: String) {
        dataStore.edit { prefs ->
            val next = decode(prefs[KEY_PROGRESS_JSON]).markNotationCompleted(symbol)
            prefs[KEY_PROGRESS_JSON] = encode(next)
        }
    }

    override suspend fun resetAll() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_PROGRESS_JSON)
        }
    }

    companion object {
        private val KEY_PROGRESS_JSON = stringPreferencesKey("trainer_progress_json")

        fun create(context: Context): DataStoreTrainerProgressRepository =
            DataStoreTrainerProgressRepository(context.applicationContext.trainerProgressDataStore)

        internal fun encode(state: TrainerProgressState): String {
            val root = JSONObject()
            root.put("algorithms", JSONArray(state.completedAlgorithmIds.sorted()))
            root.put("notations", JSONArray(state.completedNotationSymbols.sorted()))
            val methodsObj = JSONObject()
            state.completedMethodStages.forEach { (methodId, stages) ->
                methodsObj.put(methodId.key, JSONArray(stages.sorted()))
            }
            root.put("methods", methodsObj)
            return root.toString()
        }

        internal fun decode(raw: String?): TrainerProgressState {
            if (raw.isNullOrBlank()) return TrainerProgressState()
            return runCatching {
                val root = JSONObject(raw)
                val algs = buildSet {
                    val arr = root.optJSONArray("algorithms")
                    if (arr != null) {
                        for (i in 0 until arr.length()) add(arr.getString(i))
                    }
                }
                val notations = buildSet {
                    val arr = root.optJSONArray("notations")
                    if (arr != null) {
                        for (i in 0 until arr.length()) add(arr.getString(i))
                    }
                }
                val methodsObj = root.optJSONObject("methods")
                val methods = buildMap<TrainerMethodId, Set<String>> {
                    if (methodsObj != null) {
                        for (methodId in TrainerMethodId.entries) {
                            val arr = methodsObj.optJSONArray(methodId.key) ?: continue
                            val set = buildSet {
                                for (i in 0 until arr.length()) add(arr.getString(i))
                            }
                            if (set.isNotEmpty()) put(methodId, set)
                        }
                    }
                }
                TrainerProgressState(
                    completedAlgorithmIds = algs,
                    completedMethodStages = methods,
                    completedNotationSymbols = notations,
                )
            }.getOrDefault(TrainerProgressState())
        }
    }
}
