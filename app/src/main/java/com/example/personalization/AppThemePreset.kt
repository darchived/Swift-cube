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

    val cyberNeon = AppThemePreset(
        id = "theme_cyber_neon",
        name = "Cyber Neon",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF040B1AL,
            gradientEndHex = 0xFF0B2540L,
            backgroundColorHex = 0xFF050D1FL,
            surfaceColorHex = 0xFF0A1B33L,
            navBarColorHex = 0xFF040C1BL,
            borderColorHex = 0xFF00E5FFL,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFF00E5FFL,
            primaryColorHex = 0xFF00E5FFL,
            onPrimaryColorHex = 0xFF02131AL,
            secondaryColorHex = 0xFFFF2EC4L,
            selectedIndicatorHex = 0xFF00E5FFL,
            textColorHex = 0xFFF0FDFFL,
            secondaryTextColorHex = 0xFF7DD3FCL,
            hudBarShape = HudBarShape.BUBBLE,
            hudBarFillStyle = HudBarFillStyle.GLASS,
            hudFillOpacity = 0.52f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val crimsonPulse = AppThemePreset(
        id = "theme_crimson_pulse",
        name = "Crimson Pulse",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF190609L,
            gradientEndHex = 0xFF3A0D18L,
            backgroundColorHex = 0xFF1C070BL,
            surfaceColorHex = 0xFF280B12L,
            navBarColorHex = 0xFF160508L,
            borderColorHex = 0xFFFF4D6DL,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFFFF2E55L,
            primaryColorHex = 0xFFFF2E55L,
            onPrimaryColorHex = 0xFFFFFFFFL,
            secondaryColorHex = 0xFFFFB703L,
            selectedIndicatorHex = 0xFFFF2E55L,
            textColorHex = 0xFFFFF1F2L,
            secondaryTextColorHex = 0xFFFDA4AFL,
            hudBarShape = HudBarShape.TILE,
            hudBarFillStyle = HudBarFillStyle.FILLED,
            hudFillOpacity = 0.9f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val auroraMint = AppThemePreset(
        id = "theme_aurora_mint",
        name = "Aurora Mint",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF041714L,
            gradientEndHex = 0xFF0A3236L,
            backgroundColorHex = 0xFF051A18L,
            surfaceColorHex = 0xFF0A2724L,
            navBarColorHex = 0xFF041512L,
            borderColorHex = 0xFF2DD4BFL,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFF34D399L,
            primaryColorHex = 0xFF34D399L,
            onPrimaryColorHex = 0xFF022015L,
            secondaryColorHex = 0xFF38BDF8L,
            selectedIndicatorHex = 0xFF34D399L,
            textColorHex = 0xFFECFDF5L,
            secondaryTextColorHex = 0xFF6EE7B7L,
            hudBarShape = HudBarShape.BUBBLE,
            hudBarFillStyle = HudBarFillStyle.GLASS,
            hudFillOpacity = 0.48f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val electricViolet = AppThemePreset(
        id = "theme_electric_violet",
        name = "Electric Violet",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF100824L,
            gradientEndHex = 0xFF28104CL,
            backgroundColorHex = 0xFF13092AL,
            surfaceColorHex = 0xFF1E113DL,
            navBarColorHex = 0xFF0E0720L,
            borderColorHex = 0xFFA855F7L,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFFA855F7L,
            primaryColorHex = 0xFFA855F7L,
            onPrimaryColorHex = 0xFFFFFFFFL,
            secondaryColorHex = 0xFF22D3EEL,
            selectedIndicatorHex = 0xFFA855F7L,
            textColorHex = 0xFFFAF5FFL,
            secondaryTextColorHex = 0xFFD8B4FEL,
            hudBarShape = HudBarShape.ROUNDED,
            hudBarFillStyle = HudBarFillStyle.GLASS,
            hudFillOpacity = 0.54f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val solarGold = AppThemePreset(
        id = "theme_solar_gold",
        name = "Solar Gold",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF161004L,
            gradientEndHex = 0xFF312106L,
            backgroundColorHex = 0xFF181205L,
            surfaceColorHex = 0xFF241B08L,
            navBarColorHex = 0xFF130E03L,
            borderColorHex = 0xFFFACC15L,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFFFACC15L,
            primaryColorHex = 0xFFFACC15L,
            onPrimaryColorHex = 0xFF1A1200L,
            secondaryColorHex = 0xFFFB923CL,
            selectedIndicatorHex = 0xFFFACC15L,
            textColorHex = 0xFFFEFCE8L,
            secondaryTextColorHex = 0xFFFDE047L,
            hudBarShape = HudBarShape.TILE,
            hudBarFillStyle = HudBarFillStyle.TRANSPARENT,
            hudFillOpacity = 0.28f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val hyperSunset = AppThemePreset(
        id = "theme_hyper_sunset",
        name = "Hyper Sunset",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF21081FL,
            gradientEndHex = 0xFF4C1D13L,
            backgroundColorHex = 0xFF240921L,
            surfaceColorHex = 0xFF321123L,
            navBarColorHex = 0xFF1B0619L,
            borderColorHex = 0xFFFB7185L,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFFFF6B35L,
            primaryColorHex = 0xFFFF6B35L,
            onPrimaryColorHex = 0xFFFFFFFFL,
            secondaryColorHex = 0xFFE879F9L,
            selectedIndicatorHex = 0xFFFF6B35L,
            textColorHex = 0xFFFFF7EDL,
            secondaryTextColorHex = 0xFFFDBA74L,
            hudBarShape = HudBarShape.BUBBLE,
            hudBarFillStyle = HudBarFillStyle.FILLED,
            hudFillOpacity = 0.88f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val liquidGlass = AppThemePreset(
        id = "theme_liquid_glass",
        name = "Liquid Glass",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF0E0B1EL,
            gradientEndHex = 0xFF28183BL,
            backgroundColorHex = 0xFF100C21L,
            surfaceColorHex = 0xFF1E1734L,
            navBarColorHex = 0xFF140F26L,
            borderColorHex = 0xFFFFFFFFL,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFFA78BFAL,
            primaryColorHex = 0xFFA78BFAL,
            onPrimaryColorHex = 0xFF0E0720L,
            secondaryColorHex = 0xFFF472B6L,
            selectedIndicatorHex = 0xFFA78BFAL,
            textColorHex = 0xFFFAF5FFL,
            secondaryTextColorHex = 0xFFC4B5FDL,
            cornerRadiusDp = 24f,
            hudBarShape = HudBarShape.BUBBLE,
            hudBarFillStyle = HudBarFillStyle.GLASS,
            hudFillOpacity = 0.44f,
            uiStyleLayers = listOf(UiStyleLayer.GLASS.storageKey, UiStyleLayer.GRADIENT.storageKey, UiStyleLayer.PILL.storageKey, UiStyleLayer.SOFT_SHADOW.storageKey),
            glassType = GlassType.TINTED,
            glassFrostIntensity = 0.78f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val auroraGlass = AppThemePreset(
        id = "theme_aurora_glass",
        name = "Aurora Glass",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
            gradientStartHex = 0xFF16112AL,
            gradientEndHex = 0xFF3E1F3FL,
            backgroundColorHex = 0xFF19132EL,
            surfaceColorHex = 0xFF281D3FL,
            navBarColorHex = 0xFF17112BL,
            borderColorHex = 0xFFE879F9L,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFFE879F9L,
            primaryColorHex = 0xFFE879F9L,
            onPrimaryColorHex = 0xFF1F0626L,
            secondaryColorHex = 0xFFFB923CL,
            selectedIndicatorHex = 0xFFE879F9L,
            textColorHex = 0xFFFFF7EDL,
            secondaryTextColorHex = 0xFFFBCFE8L,
            cornerRadiusDp = 26f,
            hudBarShape = HudBarShape.BUBBLE,
            hudBarFillStyle = HudBarFillStyle.GLASS,
            hudFillOpacity = 0.36f,
            uiStyleLayers = listOf(UiStyleLayer.GLASS.storageKey, UiStyleLayer.GRADIENT.storageKey, UiStyleLayer.OUTLINE.storageKey),
            glassType = GlassType.CRYSTAL,
            glassFrostIntensity = 0.85f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val softPill = AppThemePreset(
        id = "theme_soft_pill",
        name = "Soft Pill",
        isBuiltIn = true,
        config = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.SOLID,
            backgroundColorHex = 0xFFF7F7F8L,
            surfaceColorHex = 0xFFFFFFFFL,
            navBarColorHex = 0xFF181A1FL,
            borderColorHex = 0xFFE4E4E7L,
            accentPreset = AccentColorPreset.CUSTOM,
            customAccentHex = 0xFF181A1FL,
            primaryColorHex = 0xFF181A1FL,
            onPrimaryColorHex = 0xFFFFFFFFL,
            secondaryColorHex = 0xFF3B82F6L,
            iconColorHex = 0xFF181A1FL,
            selectedIndicatorHex = 0xFFFFFFFFL,
            unselectedContentHex = 0xFF71717AL,
            textColorHex = 0xFF181A1FL,
            secondaryTextColorHex = 0xFF71717AL,
            cornerRadiusDp = 28f,
            hudBarShape = HudBarShape.BUBBLE,
            hudBarFillStyle = HudBarFillStyle.FILLED,
            hudFillOpacity = 0.96f,
            uiStyleLayers = listOf(UiStyleLayer.PILL.storageKey, UiStyleLayer.SOLID.storageKey, UiStyleLayer.SOFT_SHADOW.storageKey),
            glassType = GlassType.FROSTED,
            glassFrostIntensity = 0.35f,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        ),
    )

    val all: List<AppThemePreset> = listOf(
        swiftMono,
        liquidGlass,
        auroraGlass,
        softPill,
        pureObsidian,
        paperLight,
        graphiteSlate,
        carbonContrast,
        cyberNeon,
        crimsonPulse,
        auroraMint,
        electricViolet,
        solarGold,
        hyperSunset,
    )
}
