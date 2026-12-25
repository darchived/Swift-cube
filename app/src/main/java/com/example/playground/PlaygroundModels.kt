package com.example.playground

import com.example.timer.cube.CubeColor
import org.json.JSONArray
import org.json.JSONObject

enum class CubeRenderingStyle(val storageKey: String, val label: String) {
    CLASSIC_STICKERED("classic", "Classic"),
    STICKERLESS("stickerless", "Stickerless"),
    FLAT_MATTE("flat_matte", "Flat Matte"),
    MINIMAL_MONO("minimal_mono", "Minimal Mono"),
    ;

    companion object {
        fun fromKey(key: String?): CubeRenderingStyle =
            entries.firstOrNull { it.storageKey == key } ?: CLASSIC_STICKERED
    }
}

enum class CubeStickerStyle(val storageKey: String, val label: String) {
    STANDARD("standard", "Standard"),
    ROUNDED("rounded", "Rounded"),
    SHARP("sharp", "Sharp"),
    BORDERLESS("borderless", "Borderless"),
    ;

    companion object {
        fun fromKey(key: String?): CubeStickerStyle =
            entries.firstOrNull { it.storageKey == key } ?: STANDARD
    }
}

enum class CubeLightingPreset(val storageKey: String, val label: String) {
    STUDIO("studio", "Studio"),
    SOFT("soft", "Soft"),
    HIGH_CONTRAST("high_contrast", "High Contrast"),
    FLAT("flat", "Flat"),
    ;

    companion object {
        fun fromKey(key: String?): CubeLightingPreset =
            entries.firstOrNull { it.storageKey == key } ?: STUDIO
    }
}

enum class CubeBackgroundMode(val storageKey: String, val label: String) {
    THEME("theme", "App Theme"),
    SOLID("solid", "Solid"),
    GRADIENT("gradient", "Gradient"),
    IMAGE("image", "Photo"),
    ;

    companion object {
        fun fromKey(key: String?): CubeBackgroundMode =
            entries.firstOrNull { it.storageKey == key } ?: THEME
    }
}

data class CubeAppearanceConfig(
    // Face colors (individual customization)
    val uColorHex: Long = CubeColor.WHITE.argb,
    val rColorHex: Long = CubeColor.RED.argb,
    val fColorHex: Long = CubeColor.GREEN.argb,
    val dColorHex: Long = CubeColor.YELLOW.argb,
    val lColorHex: Long = CubeColor.ORANGE.argb,
    val bColorHex: Long = CubeColor.BLUE.argb,
    // Body & sticker styling
    val bodyColorHex: Long = 0xFF141414L,
    val renderingStyle: CubeRenderingStyle = CubeRenderingStyle.CLASSIC_STICKERED,
    val stickerStyle: CubeStickerStyle = CubeStickerStyle.STANDARD,
    val borderWidth: Float = 1.2f,
    val borderColorHex: Long = 0xFF0A0A0AL,
    val stickerSpacing: Float = 0.06f,
    val stickerRounding: Float = 0.16f,
    // Environment
    val backgroundMode: CubeBackgroundMode = CubeBackgroundMode.THEME,
    val backgroundColorHex: Long = 0xFF111111L,
    val gradientStartHex: Long = 0xFF161616L,
    val gradientEndHex: Long = 0xFF090909L,
    val backgroundImagePath: String? = null,
    val backgroundOverlayAlpha: Float = 0.35f,
    val lightingPreset: CubeLightingPreset = CubeLightingPreset.STUDIO,
    val lightingIntensity: Float = 0.65f,
    val showShadow: Boolean = true,
    // Camera & interaction
    val defaultYawDeg: Float = -36f,
    val defaultPitchDeg: Float = 28f,
    val defaultZoom: Float = 1.0f,
    val animationSpeedMs: Int = 180,
    val turnGesturesEnabled: Boolean = true,
) {
    fun colorFor(color: CubeColor): Long = when (color) {
        CubeColor.WHITE -> uColorHex
        CubeColor.RED -> rColorHex
        CubeColor.GREEN -> fColorHex
        CubeColor.YELLOW -> dColorHex
        CubeColor.ORANGE -> lColorHex
        CubeColor.BLUE -> bColorHex
    }

    fun effectiveStickerSpacing(): Float = when {
        renderingStyle == CubeRenderingStyle.STICKERLESS -> 0.015f
        stickerStyle == CubeStickerStyle.BORDERLESS -> 0.012f
        else -> stickerSpacing.coerceIn(0.01f, 0.16f)
    }

    fun effectiveStickerRounding(): Float = when (stickerStyle) {
        CubeStickerStyle.SHARP -> 0.0f
        CubeStickerStyle.ROUNDED -> maxOf(stickerRounding, 0.28f).coerceIn(0f, 0.45f)
        CubeStickerStyle.BORDERLESS -> 0.08f
        CubeStickerStyle.STANDARD -> stickerRounding.coerceIn(0f, 0.45f)
    }

    fun effectiveBorderWidth(): Float = when {
        renderingStyle == CubeRenderingStyle.STICKERLESS -> 0.5f
        stickerStyle == CubeStickerStyle.BORDERLESS -> 0f
        else -> borderWidth.coerceIn(0f, 3.5f)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("uColorHex", uColorHex)
        put("rColorHex", rColorHex)
        put("fColorHex", fColorHex)
        put("dColorHex", dColorHex)
        put("lColorHex", lColorHex)
        put("bColorHex", bColorHex)
        put("bodyColorHex", bodyColorHex)
        put("renderingStyle", renderingStyle.storageKey)
        put("stickerStyle", stickerStyle.storageKey)
        put("borderWidth", borderWidth.toDouble())
        put("borderColorHex", borderColorHex)
        put("stickerSpacing", stickerSpacing.toDouble())
        put("stickerRounding", stickerRounding.toDouble())
        put("backgroundMode", backgroundMode.storageKey)
        put("backgroundColorHex", backgroundColorHex)
        put("gradientStartHex", gradientStartHex)
        put("gradientEndHex", gradientEndHex)
        if (backgroundImagePath != null) put("backgroundImagePath", backgroundImagePath)
        put("backgroundOverlayAlpha", backgroundOverlayAlpha.toDouble())
        put("lightingPreset", lightingPreset.storageKey)
        put("lightingIntensity", lightingIntensity.toDouble())
        put("showShadow", showShadow)
        put("defaultYawDeg", defaultYawDeg.toDouble())
        put("defaultPitchDeg", defaultPitchDeg.toDouble())
        put("defaultZoom", defaultZoom.toDouble())
        put("animationSpeedMs", animationSpeedMs)
        put("turnGesturesEnabled", turnGesturesEnabled)
    }

    companion object {
        fun fromJson(obj: JSONObject, sanitizeImagePath: Boolean = false): CubeAppearanceConfig {
            val d = CubeAppearanceConfig()
            val rawPath = obj.optString("backgroundImagePath").takeIf { it.isNotBlank() }
            return CubeAppearanceConfig(
                uColorHex = obj.optLong("uColorHex", d.uColorHex),
                rColorHex = obj.optLong("rColorHex", d.rColorHex),
                fColorHex = obj.optLong("fColorHex", d.fColorHex),
                dColorHex = obj.optLong("dColorHex", d.dColorHex),
                lColorHex = obj.optLong("lColorHex", d.lColorHex),
                bColorHex = obj.optLong("bColorHex", d.bColorHex),
                bodyColorHex = obj.optLong("bodyColorHex", d.bodyColorHex),
                renderingStyle = CubeRenderingStyle.fromKey(obj.optString("renderingStyle")),
                stickerStyle = CubeStickerStyle.fromKey(obj.optString("stickerStyle")),
                borderWidth = obj.optDouble("borderWidth", d.borderWidth.toDouble()).toFloat().coerceIn(0f, 3.5f),
                borderColorHex = obj.optLong("borderColorHex", d.borderColorHex),
                stickerSpacing = obj.optDouble("stickerSpacing", d.stickerSpacing.toDouble()).toFloat().coerceIn(0.01f, 0.16f),
                stickerRounding = obj.optDouble("stickerRounding", d.stickerRounding.toDouble()).toFloat().coerceIn(0f, 0.45f),
                backgroundMode = CubeBackgroundMode.fromKey(obj.optString("backgroundMode")),
                backgroundColorHex = obj.optLong("backgroundColorHex", d.backgroundColorHex),
                gradientStartHex = obj.optLong("gradientStartHex", d.gradientStartHex),
                gradientEndHex = obj.optLong("gradientEndHex", d.gradientEndHex),
                backgroundImagePath = if (sanitizeImagePath) null else rawPath,
                backgroundOverlayAlpha = obj.optDouble("backgroundOverlayAlpha", d.backgroundOverlayAlpha.toDouble()).toFloat().coerceIn(0f, 0.9f),
                lightingPreset = CubeLightingPreset.fromKey(obj.optString("lightingPreset")),
                lightingIntensity = obj.optDouble("lightingIntensity", d.lightingIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                showShadow = obj.optBoolean("showShadow", d.showShadow),
                defaultYawDeg = obj.optDouble("defaultYawDeg", d.defaultYawDeg.toDouble()).toFloat(),
                defaultPitchDeg = obj.optDouble("defaultPitchDeg", d.defaultPitchDeg.toDouble()).toFloat().coerceIn(-85f, 85f),
                defaultZoom = obj.optDouble("defaultZoom", d.defaultZoom.toDouble()).toFloat().coerceIn(0.65f, 1.65f),
                animationSpeedMs = obj.optInt("animationSpeedMs", d.animationSpeedMs).coerceIn(60, 600),
                turnGesturesEnabled = obj.optBoolean("turnGesturesEnabled", d.turnGesturesEnabled),
            )
        }
    }
}

data class CubeAppearancePreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean,
    val config: CubeAppearanceConfig,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("format", EXPORT_FORMAT)
        put("id", id)
        put("name", name)
        put("isBuiltIn", isBuiltIn)
        put("config", config.toJson())
    }

    companion object {
        const val EXPORT_FORMAT = "swift_cube_appearance_v1"

        fun importFromJson(raw: String, newId: String): CubeAppearancePreset? = runCatching {
            val obj = JSONObject(raw)
            if (obj.optString("format") != EXPORT_FORMAT) return null
            val name = obj.optString("name").trim().ifBlank { "Imported Cube" }.take(40)
            val cfgObj = obj.optJSONObject("config") ?: return null
            val safeConfig = CubeAppearanceConfig.fromJson(cfgObj, sanitizeImagePath = true).let { cfg ->
                if (cfg.backgroundMode == CubeBackgroundMode.IMAGE) {
                    cfg.copy(backgroundMode = CubeBackgroundMode.THEME)
                } else cfg
            }
            CubeAppearancePreset(
                id = newId,
                name = name,
                isBuiltIn = false,
                config = safeConfig,
            )
        }.getOrNull()

        fun listToJsonString(presets: List<CubeAppearancePreset>): String =
            JSONArray().apply { presets.forEach { put(it.toJson()) } }.toString()

        fun listFromJsonString(raw: String?): List<CubeAppearancePreset> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val cfg = obj.optJSONObject("config") ?: continue
                        add(
                            CubeAppearancePreset(
                                id = id,
                                name = name,
                                isBuiltIn = false,
                                config = CubeAppearanceConfig.fromJson(cfg, sanitizeImagePath = false),
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

object BuiltInCubePresets {
    val swiftStandard = CubeAppearancePreset(
        id = "cube_standard",
        name = "SWIFT Standard",
        isBuiltIn = true,
        config = CubeAppearanceConfig(),
    )

    val stickerlessBright = CubeAppearancePreset(
        id = "cube_stickerless",
        name = "Stickerless WCA",
        isBuiltIn = true,
        config = CubeAppearanceConfig(
            uColorHex = 0xFFFAFAFAL,
            rColorHex = 0xFFD93025L,
            fColorHex = 0xFF1E8E3EL,
            dColorHex = 0xFFFBC02DL,
            lColorHex = 0xFFFF6D00L,
            bColorHex = 0xFF1A73E8L,
            bodyColorHex = 0xFF1C1C1CL,
            renderingStyle = CubeRenderingStyle.STICKERLESS,
            stickerStyle = CubeStickerStyle.BORDERLESS,
            borderWidth = 0.4f,
            stickerSpacing = 0.015f,
            stickerRounding = 0.08f,
            lightingPreset = CubeLightingPreset.SOFT,
            lightingIntensity = 0.55f,
        ),
    )

    val carbonMatte = CubeAppearancePreset(
        id = "cube_carbon",
        name = "Carbon Matte",
        isBuiltIn = true,
        config = CubeAppearanceConfig(
            uColorHex = 0xFFE6E6E6L,
            rColorHex = 0xFFB02A2AL,
            fColorHex = 0xFF286E37L,
            dColorHex = 0xFFD4A024L,
            lColorHex = 0xFFC95C16L,
            bColorHex = 0xFF1E4F8AL,
            bodyColorHex = 0xFF0A0A0AL,
            renderingStyle = CubeRenderingStyle.FLAT_MATTE,
            stickerStyle = CubeStickerStyle.ROUNDED,
            borderWidth = 1.6f,
            borderColorHex = 0xFF050505L,
            stickerSpacing = 0.08f,
            stickerRounding = 0.28f,
            lightingPreset = CubeLightingPreset.STUDIO,
            lightingIntensity = 0.5f,
        ),
    )

    val monochromeLab = CubeAppearancePreset(
        id = "cube_mono",
        name = "Monochrome Lab",
        isBuiltIn = true,
        config = CubeAppearanceConfig(
            uColorHex = 0xFFFFFFFFL,
            rColorHex = 0xFF404040L,
            fColorHex = 0xFF737373L,
            dColorHex = 0xFFD4D4D8L,
            lColorHex = 0xFFA3A3A3L,
            bColorHex = 0xFF262626L,
            bodyColorHex = 0xFF000000L,
            renderingStyle = CubeRenderingStyle.MINIMAL_MONO,
            stickerStyle = CubeStickerStyle.SHARP,
            borderWidth = 1.5f,
            borderColorHex = 0xFF000000L,
            stickerSpacing = 0.06f,
            stickerRounding = 0.0f,
            lightingPreset = CubeLightingPreset.HIGH_CONTRAST,
            lightingIntensity = 0.45f,
        ),
    )

    val highContrastColorblind = CubeAppearancePreset(
        id = "cube_colorblind",
        name = "High-Contrast CB",
        isBuiltIn = true,
        config = CubeAppearanceConfig(
            uColorHex = 0xFFFFFFFFL,
            rColorHex = 0xFFD81B60L,
            fColorHex = 0xFF004D40L,
            dColorHex = 0xFFFFC107L,
            lColorHex = 0xFF64B5F6L,
            bColorHex = 0xFF1A237EL,
            bodyColorHex = 0xFF121212L,
            renderingStyle = CubeRenderingStyle.CLASSIC_STICKERED,
            stickerStyle = CubeStickerStyle.ROUNDED,
            borderWidth = 1.8f,
            borderColorHex = 0xFF000000L,
            stickerSpacing = 0.065f,
            stickerRounding = 0.2f,
            lightingPreset = CubeLightingPreset.FLAT,
            lightingIntensity = 0.25f,
        ),
    )

    val all: List<CubeAppearancePreset> = listOf(
        swiftStandard,
        stickerlessBright,
        carbonMatte,
        monochromeLab,
        highContrastColorblind,
    )
}

data class SavedAlgorithm(
    val id: String,
    val name: String,
    val notation: String,
    val cubeSize: Int = 3,
    val isFavorite: Boolean = false,
    val notes: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("notation", notation)
        put("cubeSize", cubeSize)
        put("isFavorite", isFavorite)
        put("notes", notes)
        put("createdAtMs", createdAtMs)
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromJson(obj: JSONObject): SavedAlgorithm? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return null
            val notation = obj.optString("notation").takeIf { it.isNotBlank() } ?: return null
            return SavedAlgorithm(
                id = id,
                name = name,
                notation = notation,
                cubeSize = obj.optInt("cubeSize", 3).coerceIn(2, 7),
                isFavorite = obj.optBoolean("isFavorite", false),
                notes = obj.optString("notes", ""),
                createdAtMs = obj.optLong("createdAtMs", 0L),
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
            )
        }

        fun listToJsonString(items: List<SavedAlgorithm>): String =
            JSONArray().apply { items.forEach { put(it.toJson()) } }.toString()

        fun listFromJsonString(raw: String?): List<SavedAlgorithm> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { fromJson(it)?.let(::add) }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

val CubeFaceColorSwatches = listOf(
    0xFFFFFFFFL, 0xFFF5F5F5L, 0xFFD4D4D8L, 0xFFA3A3A3L, 0xFF737373L, 0xFF404040L,
    0xFF1A1A1AL, 0xFF000000L, 0xFFC62828L, 0xFFD93025L, 0xFFD81B60L, 0xFFEF6C00L,
    0xFFFF6D00L, 0xFFF9A825L, 0xFFFFC107L, 0xFF2E7D32L, 0xFF1E8E3EL, 0xFF004D40L,
    0xFF1565C0L, 0xFF1A73E8L, 0xFF64B5F6L, 0xFF1A237EL,
)
