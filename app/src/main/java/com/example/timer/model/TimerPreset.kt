package com.example.timer.model

import org.json.JSONArray
import org.json.JSONObject

data class TimerPreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean,
    val style: TimerStyleConfig,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("schema", PRESET_SCHEMA)
        put("id", id)
        put("name", name)
        put("isBuiltIn", isBuiltIn)
        put("style", style.toJson())
    }

    companion object {
        const val PRESET_SCHEMA = "swift_cube_timer_preset_v1"

        fun fromJson(obj: JSONObject): TimerPreset? {
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim()
            val styleObj = obj.optJSONObject("style") ?: return null
            if (id.isEmpty() || name.isEmpty()) return null
            return TimerPreset(
                id = id,
                name = name,
                isBuiltIn = obj.optBoolean("isBuiltIn", false),
                style = TimerStyleConfig.fromJson(styleObj),
            )
        }

        fun listToJsonString(presets: List<TimerPreset>): String {
            val array = JSONArray()
            presets.forEach { array.put(it.toJson()) }
            return array.toString()
        }

        fun listFromJsonString(raw: String?): List<TimerPreset> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        fromJson(item)?.copy(isBuiltIn = false)?.let { add(it) }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun importPresetFromJson(raw: String, newId: String): TimerPreset? = runCatching {
            val obj = JSONObject(raw)
            val parsed = fromJson(obj) ?: return null
            parsed.copy(id = newId, isBuiltIn = false)
        }.getOrNull()
    }
}

object BuiltInTimerPresets {
    val swiftMono = TimerPreset(
        id = "builtin_swift_mono",
        name = "Swift Mono (Default)",
        isBuiltIn = true,
        style = TimerStyleConfig(useThemeColors = true),
    )

    val oledBlack = TimerPreset(
        id = "builtin_oled_black",
        name = "OLED Black",
        isBuiltIn = true,
        style = TimerStyleConfig(
            useThemeColors = false,
            backgroundType = TimerBackgroundType.SOLID,
            backgroundColorHex = 0xFF000000L,
            timerFontId = TimerFontId.JETBRAINS_MONO,
            timerFontSizeSp = 74f,
            timerFontWeight = 500,
            timerTextColorHex = 0xFFFFFFFFL,
            scrambleTextColorHex = 0xFFD4D4D4L,
            panelBackgroundHex = 0xFF0C0C0CL,
            borderColorHex = 0xFF222222L,
            accentColorHex = 0xFFFFFFFFL,
            iconColorHex = 0xFFE5E5E5L,
            controlBarBackgroundHex = 0xFF080808L,
        ),
    )

    val paperLight = TimerPreset(
        id = "builtin_paper_light",
        name = "Paper Light",
        isBuiltIn = true,
        style = TimerStyleConfig(
            useThemeColors = false,
            backgroundType = TimerBackgroundType.SOLID,
            backgroundColorHex = 0xFFF7F7F5L,
            timerFontId = TimerFontId.IBM_PLEX_MONO,
            timerFontSizeSp = 68f,
            timerFontWeight = 500,
            timerTextColorHex = 0xFF111111L,
            scrambleFontId = TimerFontId.IBM_PLEX_MONO,
            scrambleTextColorHex = 0xFF3F3F3FL,
            panelBackgroundHex = 0xFFFFFFFFL,
            borderColorHex = 0xFFDADAD7L,
            accentColorHex = 0xFF111111L,
            iconColorHex = 0xFF262626L,
            controlBarBackgroundHex = 0xFFF0F0ECL,
        ),
    )

    val slateGradient = TimerPreset(
        id = "builtin_slate_gradient",
        name = "Slate Gradient",
        isBuiltIn = true,
        style = TimerStyleConfig(
            useThemeColors = false,
            backgroundType = TimerBackgroundType.GRADIENT,
            gradientStartHex = 0xFF111111L,
            gradientEndHex = 0xFF2E2E2EL,
            gradientAngleDeg = 135f,
            timerFontId = TimerFontId.ROBOTO_MONO,
            timerFontSizeSp = 70f,
            timerFontWeight = 400,
            timerTextColorHex = 0xFFF5F5F5L,
            scrambleFontId = TimerFontId.ROBOTO_MONO,
            scrambleTextColorHex = 0xFFE0E0E0L,
            panelBackgroundHex = 0xFF181818L,
            panelAlpha = 0.82f,
            borderColorHex = 0xFF3D3D3DL,
            accentColorHex = 0xFFFFFFFFL,
            iconColorHex = 0xFFEDEDEDL,
            controlBarBackgroundHex = 0xFF141414L,
        ),
    )

    val compactFocus = TimerPreset(
        id = "builtin_compact_focus",
        name = "Compact Focus",
        isBuiltIn = true,
        style = TimerStyleConfig(
            useThemeColors = true,
            timerFontId = TimerFontId.SPACE_GROTESK,
            timerFontSizeSp = 78f,
            timerFontWeight = 600,
            scrambleFontSizeSp = 15f,
            density = TimerDensity.COMPACT,
            showSessionInfo = false,
            showRecentHistoryStrip = false,
            compactMode = true,
        ).withLayoutPreset(TimerLayoutPreset.COMPACT),
    )

    val detailedDashboard = TimerPreset(
        id = "builtin_detailed_dashboard",
        name = "Detailed Dashboard",
        isBuiltIn = true,
        style = TimerStyleConfig(
            useThemeColors = true,
            timerFontId = TimerFontId.JETBRAINS_MONO,
            timerFontSizeSp = 64f,
            timerFontWeight = 500,
            scrambleFontSizeSp = 15f,
        ).withLayoutPreset(TimerLayoutPreset.DETAILED_DASHBOARD),
    )

    val all: List<TimerPreset> = listOf(
        swiftMono,
        detailedDashboard,
        oledBlack,
        paperLight,
        slateGradient,
        compactFocus,
    )
}
