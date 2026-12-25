package com.example.personalization

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.appThemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swift_cube_app_theme",
)

interface AppThemePreferencesRepository {
    val activeConfig: Flow<AppThemeConfig>
    val activePresetId: Flow<String>
    val customPresets: Flow<List<AppThemePreset>>

    suspend fun saveActiveTheme(config: AppThemeConfig, presetId: String)
    suspend fun saveCustomPresets(presets: List<AppThemePreset>)
    suspend fun copyBackgroundImage(uri: Uri): String?
    suspend fun deleteBackgroundImage(path: String?)
}

class DataStoreAppThemePreferencesRepository(
    private val context: Context,
    private val dataStore: DataStore<Preferences> = context.appThemeDataStore,
) : AppThemePreferencesRepository {

    private object Keys {
        val ACTIVE_CONFIG_JSON = stringPreferencesKey("active_theme_config_json")
        val ACTIVE_PRESET_ID = stringPreferencesKey("active_theme_preset_id")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_theme_presets_json")
    }

    override val activeConfig: Flow<AppThemeConfig> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.ACTIVE_CONFIG_JSON]
        if (raw.isNullOrBlank()) {
            AppThemeConfig()
        } else {
            runCatching { AppThemeConfig.fromJson(JSONObject(raw)) }
                .getOrDefault(AppThemeConfig())
        }
    }

    override val activePresetId: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_PRESET_ID] ?: BuiltInAppThemes.swiftMono.id
    }

    override val customPresets: Flow<List<AppThemePreset>> = dataStore.data.map { prefs ->
        AppThemePreset.listFromJsonString(prefs[Keys.CUSTOM_PRESETS_JSON])
    }

    override suspend fun saveActiveTheme(config: AppThemeConfig, presetId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_CONFIG_JSON] = config.toJson().toString()
            prefs[Keys.ACTIVE_PRESET_ID] = presetId
        }
    }

    override suspend fun saveCustomPresets(presets: List<AppThemePreset>) {
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRESETS_JSON] = AppThemePreset.listToJsonString(presets)
        }
    }

    override suspend fun copyBackgroundImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "theme_backgrounds").apply { mkdirs() }
            val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            val bitmap = input.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val maxDim = 1600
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
            val dest = File(dir, "app_bg_${UUID.randomUUID().toString().take(8)}.jpg")
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            dest.absolutePath
        }.getOrNull()
    }

    override suspend fun deleteBackgroundImage(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (file.exists() && file.canonicalPath.startsWith(context.filesDir.canonicalPath)) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        fun create(context: Context): AppThemePreferencesRepository =
            DataStoreAppThemePreferencesRepository(context.applicationContext)
    }
}
