package com.example.personalization

import com.example.timer.model.TimerDensity
import com.example.timer.model.TimerFontId
import org.json.JSONArray
import org.json.JSONObject

data class AppThemePreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean,
    val config: AppThemeConfig,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("format", FORMAT_VERSION)
        put("id", id)
        put("name", name)
        put("isBuiltIn", isBuiltIn)
        put("config", config.toJson())
    }

    companion object {
        const val FORMAT_VERSION = "swift_cube_theme_v1"

        fun fromJson(obj: JSONObject, overrideId: String? = null, forceCustom: Boolean = false): AppThemePreset? {
            return runCatching {
                val cfgObj = obj.optJSONObject("config") ?: return null
                val name = obj.optString("name").trim().ifEmpty { "Imported Theme" }
                val id = overrideId ?: obj.optString("id").ifBlank { "custom_theme" }
                val cfg = AppThemeConfig.fromJson(cfgObj)
                // Never import arbitrary filesystem paths from external JSON.
                val safeCfg = if (forceCustom) cfg.copy(backgroundImagePath = null) else cfg
                AppThemePreset(
                    id = id,
                    name = name.take(40),
                    isBuiltIn = if (forceCustom) false else obj.optBoolean("isBuiltIn", false),
                    config = safeCfg,
                )
            }.getOrNull()
        }

        fun importFromJson(raw: String, newId: String): AppThemePreset? {
            if (raw.isBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                val format = obj.optString("format")
                if (format.isNotBlank() && format != FORMAT_VERSION) return null
                fromJson(obj, overrideId = newId, forceCustom = true)
            }.getOrNull()
        }

        fun listToJsonString(presets: List<AppThemePreset>): String {
            val arr = JSONArray()
            presets.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): List<AppThemePreset> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        fromJson(item)?.let { add(it) }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

object BuiltInAppThemes {
    val swiftMono = AppThemePreset(
        id = "theme_swift_mono",
        name = "SWIFT Mono",
        isBuiltIn = true,
        config = AppThemeConfig(useDefaultPalette = true),
    )

    val pureObsidian = AppThemePreset(
        id = "theme_obsidian",
        name = "Pure Obsidian",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.SOLID,
            backgroundColorHex = 0xFF000000L,
            surfaceColorHex = 0xFF0D0D0DL,
            navBarColorHex = 0xFF050505L,
            borderColorHex = 0xFF242424L,
            primaryColorHex = 0xFFFFFFFFL,
            onPrimaryColorHex = 0xFF000000L,
            iconColorHex = 0xFFE5E5E5L,
            selectedIndicatorHex = 0xFFFFFFFFL,
            unselectedContentHex = 0xFF8C8C8CL,
            textColorHex = 0xFFFFFFFFL,
            secondaryTextColorHex = 0xFF999999L,
            cornerRadiusDp = 6f,
        ),
    )

    val paperLight = AppThemePreset(
        id = "theme_paper_light",
        name = "Paper Light",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.SOLID,
            backgroundColorHex = 0xFFFAFAFAL,
            surfaceColorHex = 0xFFFFFFFFL,
            navBarColorHex = 0xFFF4F4F5L,
            borderColorHex = 0xFFD4D4D8L,
            primaryColorHex = 0xFF111111L,
            onPrimaryColorHex = 0xFFFFFFFFL,
            iconColorHex = 0xFF18181BL,
            selectedIndicatorHex = 0xFF111111L,
            unselectedContentHex = 0xFF71717AL,
            textColorHex = 0xFF111111L,
            secondaryTextColorHex = 0xFF52525BL,
            cornerRadiusDp = 8f,
        ),
    )

    val graphiteSlate = AppThemePreset(
        id = "theme_graphite",
        name = "Graphite Slate",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF14181FL,
            gradientEndHex = 0xFF1E242EL,
            backgroundColorHex = 0xFF171C24L,
            surfaceColorHex = 0xFF1E242EL,
            navBarColorHex = 0xFF13171DL,
            borderColorHex = 0xFF333D4CL,
            primaryColorHex = 0xFFE2E8F0L,
            onPrimaryColorHex = 0xFF0F172AL,
            iconColorHex = 0xFFCBD5E1L,
            selectedIndicatorHex = 0xFFE2E8F0L,
            unselectedContentHex = 0xFF94A3B8L,
            textColorHex = 0xFFF1F5F9L,
            secondaryTextColorHex = 0xFF94A3B8L,
            fontId = TimerFontId.SPACE_GROTESK,
            cornerRadiusDp = 10f,
        ),
    )

    val carbonContrast = AppThemePreset(
        id = "theme_carbon_compact",
        name = "Carbon Compact",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.SOLID,
            backgroundColorHex = 0xFF101010L,
            surfaceColorHex = 0xFF1A1A1AL,
            navBarColorHex = 0xFF0A0A0AL,
            borderColorHex = 0xFF404040L,
            borderWidthDp = 1.25f,
            cornerRadiusDp = 4f,
            density = TimerDensity.COMPACT,
            primaryColorHex = 0xFFF5F5F5L,
            onPrimaryColorHex = 0xFF0A0A0AL,
            iconColorHex = 0xFFF5F5F5L,
            selectedIndicatorHex = 0xFFF5F5F5L,
            unselectedContentHex = 0xFFA3A3A3L,
            textColorHex = 0xFFFAFAFAL,
            secondaryTextColorHex = 0xFFB3B3B3L,
            fontId = TimerFontId.DM_SANS,
        ),
    )

    val all: List<AppThemePreset> = listOf(
        swiftMono,
        pureObsidian,
        paperLight,
        graphiteSlate,
        carbonContrast,
    )
}
