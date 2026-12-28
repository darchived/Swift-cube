package com.example.personalization

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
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
    suspend fun copyBackgroundVideo(uri: Uri): String? = null
    suspend fun deleteBackgroundImage(path: String?)
    suspend fun deleteBackgroundImageIfUnused(path: String?, referencedPaths: Set<String>) {
        if (!path.isNullOrBlank() && path !in referencedPaths) {
            deleteBackgroundImage(path)
        }
    }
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

    private val safeData: Flow<Preferences> = dataStore.data.catch { error ->
        if (error is IOException) {
            emit(emptyPreferences())
        } else {
            throw error
        }
    }

    override val activeConfig: Flow<AppThemeConfig> = safeData.map { prefs ->
        val raw = prefs[Keys.ACTIVE_CONFIG_JSON]
        if (raw.isNullOrBlank()) {
            AppThemeConfig()
        } else {
            runCatching { AppThemeConfig.fromJson(JSONObject(raw)) }
                .getOrDefault(AppThemeConfig())
        }
    }

    override val activePresetId: Flow<String> = safeData.map { prefs ->
        prefs[Keys.ACTIVE_PRESET_ID] ?: BuiltInAppThemes.swiftMono.id
    }

    override val customPresets: Flow<List<AppThemePreset>> = safeData.map { prefs ->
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
            val mime = context.contentResolver.getType(uri)
            if (mime != null && !mime.startsWith("image/")) return@runCatching null

            val maxDim = 1600
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while ((bounds.outWidth / sample) > maxDim * 2 || (bounds.outHeight / sample) > maxDim * 2) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            val bitmap = input.use { BitmapFactory.decodeStream(it, null, decodeOpts) } ?: return@runCatching null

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
            val dir = File(context.filesDir, "theme_backgrounds").apply { mkdirs() }
            val dest = File(dir, "app_bg_${UUID.randomUUID().toString().take(8)}.jpg")
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            dest.takeIf { it.exists() && it.length() > 0L }?.absolutePath
        }.getOrNull()
    }

    /**
     * Copies the picked video byte-for-byte into private app storage so original resolution,
     * bitrate, and frame rate remain 100% untouched (zero re-encoding, zero quality loss).
     */
    override suspend fun copyBackgroundVideo(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri)
            if (mime != null && !mime.startsWith("video/")) return@runCatching null
            val ext = when {
                mime?.contains("webm", ignoreCase = true) == true -> "webm"
                mime?.contains("quicktime", ignoreCase = true) == true -> "mov"
                else -> "mp4"
            }
            val dir = File(context.filesDir, "theme_backgrounds").apply { mkdirs() }
            val dest = File(dir, "app_live_bg_${UUID.randomUUID().toString().take(8)}.$ext")
            val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            input.use { stream ->
                FileOutputStream(dest).use { out ->
                    stream.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            dest.takeIf { it.exists() && it.length() > 0L }?.absolutePath
        }.getOrNull()
    }

    override suspend fun deleteBackgroundImage(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                val base = context.filesDir.canonicalPath
                if (file.exists() && file.canonicalPath.startsWith(base)) {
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
