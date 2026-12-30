package com.example.personalization

import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerDensity
import com.example.timer.model.TimerFontId
import com.example.timer.model.TimerImageScaleMode
import org.json.JSONObject

enum class AppBackgroundType(val storageKey: String, val label: String) {
    THEME_DEFAULT("theme_default", "Theme default"),
    SOLID("solid", "Solid color"),
    GRADIENT("gradient", "Gradient"),
    IMAGE("image", "Image"),
    LIVE_VIDEO("live_video", "Live Video"),
    ;

    companion object {
        fun fromKey(key: String?): AppBackgroundType =
            entries.firstOrNull { it.storageKey == key } ?: THEME_DEFAULT
    }
}

/**
 * Extensible registry allowing modules to plug into the global personalization system
 * without refactoring theme storage.
 */
data class ModulePersonalizationSlot(
    val moduleId: String,
    val label: String,
    val availablePhase: String,
    val isActive: Boolean,
)

object PersonalizationSlotRegistry {
    val slots: List<ModulePersonalizationSlot> = listOf(
        ModulePersonalizationSlot("timer", "Precision Timer", "Active", true),
        ModulePersonalizationSlot("assistant", "SWIFT AI Assistant", "Active", true),
        ModulePersonalizationSlot("cube_3d", "3D Cube & Playground", "Active", true),
        ModulePersonalizationSlot("auto_track", "Auto Track Camera", "Active", true),
        ModulePersonalizationSlot("solver", "Cube Solver", "Active", true),
        ModulePersonalizationSlot("community", "Community & Roles", "Active", true),
    )
}

/**
 * Single source of truth for app-wide personalization persisted via DataStore.
 * Default values strictly preserve SWIFT CUBE v1.0.1's crisp monochrome appearance:
 * default palette, Pure Black wallpaper, SWIFT White accent, compact 2D preview enabled.
 */
data class AppThemeConfig(
    val useDefaultPalette: Boolean = true,

    // Global background
    val backgroundType: AppBackgroundType = AppBackgroundType.THEME_DEFAULT,
    val backgroundColorHex: Long = 0xFF0A0A0AL,
    val gradientStartHex: Long = 0xFF0A0A0AL,
    val gradientEndHex: Long = 0xFF232323L,
    val gradientAngleDeg: Float = 135f,
    val selectedWallpaperId: String = WallpaperId.PURE_BLACK.storageKey,
    val backgroundImagePath: String? = null,
    val backgroundVideoPath: String? = null,
    val liveWallpaperFitMode: LiveWallpaperFitMode = LiveWallpaperFitMode.FILL_SCREEN,
    val liveWallpaperMuted: Boolean = true,
    val imageScaleMode: TimerImageScaleMode = TimerImageScaleMode.CROP,
    val imageZoom: Float = 1f,
    val imageOffsetX: Float = 0f,
    val imageOffsetY: Float = 0f,
    val wallpaperBrightness: Float = 1f, // 0.25f..1.4f
    val wallpaperOpacity: Float = 1f, // 0f..1f
    val wallpaperBlurDp: Float = 0f, // 0f..20f
    val overlayColorHex: Long = 0xFF000000L,
    val overlayOpacity: Float = 0f,

    // Bars, surfaces, borders & spacing (rounder modern defaults in v1.0.6)
    val surfaceColorHex: Long = 0xFF141414L,
    val navBarColorHex: Long = 0xFF0F0F0FL,
    val borderColorHex: Long = 0xFF2B2B2BL,
    val borderWidthDp: Float = 1f,
    val cornerRadiusDp: Float = 18f,
    val panelAlpha: Float = 1f,
    val hudBarShape: HudBarShape = HudBarShape.BUBBLE,
    val hudBarFillStyle: HudBarFillStyle = HudBarFillStyle.GLASS,
    val hudFillOpacity: Float = 0.52f, // 0f..1f
    val uiStyleLayers: List<String> = emptyList(),
    val glassType: GlassType = GlassType.FROSTED,
    val glassFrostIntensity: Float = 0.55f, // 0f..1f
    val density: TimerDensity = TimerDensity.STANDARD,

    // Interactive controls & accents
    val accentPreset: AccentColorPreset = AccentColorPreset.SWIFT_WHITE,
    val customAccentHex: Long = 0xFFF5F5F5L,
    val primaryColorHex: Long = 0xFFF5F5F5L,
    val onPrimaryColorHex: Long = 0xFF0A0A0AL,
    val secondaryColorHex: Long = 0xFF38BDF8L,
    val iconColorHex: Long = 0xFFE5E5E5L,
    val selectedIndicatorHex: Long = 0xFFF5F5F5L,
    val unselectedContentHex: Long = 0xFF9E9E9EL,

    // Global typography
    val fontId: TimerFontId = TimerFontId.INTER,
    val textColorHex: Long = 0xFFF5F5F5L,
    val secondaryTextColorHex: Long = 0xFFA3A3A3L,
    val fontScale: Float = 1f, // 0.85f..1.25f
    val letterSpacingSp: Float = 0f, // -0.5f..1.5f
    val headlineWeight: Int = 600, // 400..700

    // Motion & accessibility
    val reducedMotion: Boolean = false,

    // Auto Track (Camera Solve Mode) appearance — visual only, never mutates CubeState or camera CV input
    val arCubeScale: Float = 1.0f, // 0.65f..1.45f
    val arCubePositionX: Float = 0f, // -1f..1f
    val arCubePositionY: Float = 0f, // -1f..1f
    val arRenderingStyle: AutoTrackCubeStyle = AutoTrackCubeStyle.STANDARD,
    val arLightingIntensity: Float = 0.65f, // 0f..1f
    val arShadowIntensity: Float = 0.7f, // 0f..1f
    val arEnvironmentMode: AutoTrackEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
    val arShowOptionalOverlays: Boolean = true,

    // Timer & 2D preview appearance — presentation only, never changes timing calculations
    val timerTextSizeSp: Float = 68f, // 36f..104f
    val timerDisplayPrecision: TimePrecision = TimePrecision.CENTISECONDS,
    val timerStyle: TimerPresentationStyle = TimerPresentationStyle.STANDARD,
    val scramblePreviewEnabled: Boolean = true,
    val scramblePreviewSize: PreviewSizePreset = PreviewSizePreset.COMPACT,
    val scramblePreviewPosition: PreviewPositionPreset = PreviewPositionPreset.BOTTOM,

    // HUD & Timer text outline/stroke for live-wallpaper readability (default black #000000 ON)
    val textStrokeEnabled: Boolean = true,
    val textStrokeColorHex: Long = 0xFF000000L,
    val textStrokeWidthDp: Float = 2.0f, // 0.5f..5.0f

    // Assistant personalization
    val assistantName: String = "SWIFT Assistant",
    val assistantLanguage: String = "en",
    val assistantCompactBubbles: Boolean = false,
) {
    /**
     * Resolves the effective UI accent foreground/background pair with guaranteed contrast.
     */
    fun resolveAccentPair(darkTheme: Boolean): Pair<Long, Long> {
        val accent = if (!useDefaultPalette && accentPreset == AccentColorPreset.SWIFT_WHITE) {
            primaryColorHex or 0xFF000000L
        } else {
            accentPreset.resolveArgb(darkTheme, customAccentHex)
        }
        val onAccent = PersonalizationColorMath.computeOnAccentArgb(accent)
        return accent to onAccent
    }

    val resolvedWallpaper: WallpaperId
        get() = WallpaperId.fromKey(selectedWallpaperId)

    val isUsingCustomWallpaper: Boolean
        get() = backgroundType == AppBackgroundType.IMAGE && !backgroundImagePath.isNullOrBlank()

    val isUsingLiveWallpaper: Boolean
        get() = backgroundType == AppBackgroundType.LIVE_VIDEO && !backgroundVideoPath.isNullOrBlank()

    val hasBuiltInWallpaperOverride: Boolean
        get() = backgroundType != AppBackgroundType.IMAGE &&
            backgroundType != AppBackgroundType.LIVE_VIDEO &&
            resolvedWallpaper != WallpaperId.PURE_BLACK

    val activeStyleLayers: Set<UiStyleLayer>
        get() = uiStyleLayers.mapNotNull { UiStyleLayer.fromKey(it) }.toSet()

    fun hasStyleLayer(layer: UiStyleLayer): Boolean = layer in activeStyleLayers

    fun toggleStyleLayer(layer: UiStyleLayer): AppThemeConfig {
        val current = activeStyleLayers.toMutableSet()
        if (layer in current) {
            current.remove(layer)
        } else {
            // Pill and Sharp are mutually exclusive geometry overrides
            if (layer == UiStyleLayer.PILL) current.remove(UiStyleLayer.SHARP)
            if (layer == UiStyleLayer.SHARP) current.remove(UiStyleLayer.PILL)
            current.add(layer)
        }
        return copy(
            useDefaultPalette = false,
            uiStyleLayers = current.map { it.storageKey },
            hudBarShape = when {
                UiStyleLayer.PILL in current -> HudBarShape.BUBBLE
                UiStyleLayer.SHARP in current -> HudBarShape.TILE
                else -> hudBarShape
            },
            cornerRadiusDp = when {
                UiStyleLayer.PILL in current -> 26f
                UiStyleLayer.SHARP in current -> 4f
                else -> cornerRadiusDp
            },
            hudBarFillStyle = when {
                UiStyleLayer.GLASS in current -> HudBarFillStyle.GLASS
                UiStyleLayer.SOLID in current -> HudBarFillStyle.FILLED
                else -> hudBarFillStyle
            },
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("useDefaultPalette", useDefaultPalette)
        put("backgroundType", backgroundType.storageKey)
        put("backgroundColorHex", backgroundColorHex)
        put("gradientStartHex", gradientStartHex)
        put("gradientEndHex", gradientEndHex)
        put("gradientAngleDeg", gradientAngleDeg.toDouble())
        put("selectedWallpaperId", selectedWallpaperId)
        if (backgroundImagePath != null) put("backgroundImagePath", backgroundImagePath)
        if (backgroundVideoPath != null) put("backgroundVideoPath", backgroundVideoPath)
        put("liveWallpaperFitMode", liveWallpaperFitMode.storageKey)
        put("liveWallpaperMuted", liveWallpaperMuted)
        put("imageScaleMode", imageScaleMode.storageKey)
        put("imageZoom", imageZoom.toDouble())
        put("imageOffsetX", imageOffsetX.toDouble())
        put("imageOffsetY", imageOffsetY.toDouble())
        put("wallpaperBrightness", wallpaperBrightness.toDouble())
        put("wallpaperOpacity", wallpaperOpacity.toDouble())
        put("wallpaperBlurDp", wallpaperBlurDp.toDouble())
        put("overlayColorHex", overlayColorHex)
        put("overlayOpacity", overlayOpacity.toDouble())
        put("surfaceColorHex", surfaceColorHex)
        put("navBarColorHex", navBarColorHex)
        put("borderColorHex", borderColorHex)
        put("borderWidthDp", borderWidthDp.toDouble())
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
        put("panelAlpha", panelAlpha.toDouble())
        put("hudBarShape", hudBarShape.storageKey)
        put("hudBarFillStyle", hudBarFillStyle.storageKey)
        put("hudFillOpacity", hudFillOpacity.toDouble())
        put("uiStyleLayers", org.json.JSONArray(uiStyleLayers))
        put("glassType", glassType.storageKey)
        put("glassFrostIntensity", glassFrostIntensity.toDouble())
        put("density", density.storageKey)
        put("accentPreset", accentPreset.storageKey)
        put("customAccentHex", customAccentHex)
        put("primaryColorHex", primaryColorHex)
        put("onPrimaryColorHex", onPrimaryColorHex)
        put("secondaryColorHex", secondaryColorHex)
        put("iconColorHex", iconColorHex)
        put("selectedIndicatorHex", selectedIndicatorHex)
        put("unselectedContentHex", unselectedContentHex)
        put("fontId", fontId.storageKey)
        put("textColorHex", textColorHex)
        put("secondaryTextColorHex", secondaryTextColorHex)
        put("fontScale", fontScale.toDouble())
        put("letterSpacingSp", letterSpacingSp.toDouble())
        put("headlineWeight", headlineWeight)
        put("reducedMotion", reducedMotion)
        put("arCubeScale", arCubeScale.toDouble())
        put("arCubePositionX", arCubePositionX.toDouble())
        put("arCubePositionY", arCubePositionY.toDouble())
        put("arRenderingStyle", arRenderingStyle.storageKey)
        put("arLightingIntensity", arLightingIntensity.toDouble())
        put("arShadowIntensity", arShadowIntensity.toDouble())
        put("arEnvironmentMode", arEnvironmentMode.storageKey)
        put("arShowOptionalOverlays", arShowOptionalOverlays)
        put("timerTextSizeSp", timerTextSizeSp.toDouble())
        put("timerDisplayPrecision", timerDisplayPrecision.storageKey)
        put("timerStyle", timerStyle.storageKey)
        put("scramblePreviewEnabled", scramblePreviewEnabled)
        put("scramblePreviewSize", scramblePreviewSize.storageKey)
        put("scramblePreviewPosition", scramblePreviewPosition.storageKey)
        put("textStrokeEnabled", textStrokeEnabled)
        put("textStrokeColorHex", textStrokeColorHex)
        put("textStrokeWidthDp", textStrokeWidthDp.toDouble())
        put("assistantName", assistantName)
        put("assistantLanguage", assistantLanguage)
        put("assistantCompactBubbles", assistantCompactBubbles)
    }

    companion object {
        private fun optFiniteFloat(obj: JSONObject, key: String, fallback: Double): Float {
            val raw = obj.optDouble(key, fallback)
            return if (raw.isFinite()) raw.toFloat() else fallback.toFloat()
        }

        fun fromJson(obj: JSONObject): AppThemeConfig = AppThemeConfig(
            useDefaultPalette = obj.optBoolean("useDefaultPalette", true),
            backgroundType = AppBackgroundType.fromKey(obj.optString("backgroundType")),
            backgroundColorHex = obj.optLong("backgroundColorHex", 0xFF0A0A0AL),
            gradientStartHex = obj.optLong("gradientStartHex", 0xFF0A0A0AL),
            gradientEndHex = obj.optLong("gradientEndHex", 0xFF232323L),
            gradientAngleDeg = optFiniteFloat(obj, "gradientAngleDeg", 135.0).coerceIn(0f, 360f),
            selectedWallpaperId = WallpaperId.fromKey(obj.optString("selectedWallpaperId", "")).storageKey,
            backgroundImagePath = obj.optString("backgroundImagePath").takeIf { it.isNotBlank() },
            backgroundVideoPath = obj.optString("backgroundVideoPath").takeIf { it.isNotBlank() },
            liveWallpaperFitMode = LiveWallpaperFitMode.fromKey(obj.optString("liveWallpaperFitMode", "")),
            liveWallpaperMuted = obj.optBoolean("liveWallpaperMuted", true),
            imageScaleMode = TimerImageScaleMode.fromKey(obj.optString("imageScaleMode")),
            imageZoom = optFiniteFloat(obj, "imageZoom", 1.0).coerceIn(1f, 2.5f),
            imageOffsetX = optFiniteFloat(obj, "imageOffsetX", 0.0).coerceIn(-1f, 1f),
            imageOffsetY = optFiniteFloat(obj, "imageOffsetY", 0.0).coerceIn(-1f, 1f),
            wallpaperBrightness = optFiniteFloat(obj, "wallpaperBrightness", 1.0).coerceIn(0.25f, 1.4f),
            wallpaperOpacity = optFiniteFloat(obj, "wallpaperOpacity", 1.0).coerceIn(0f, 1f),
            wallpaperBlurDp = optFiniteFloat(obj, "wallpaperBlurDp", 0.0).coerceIn(0f, 20f),
            overlayColorHex = obj.optLong("overlayColorHex", 0xFF000000L),
            overlayOpacity = optFiniteFloat(obj, "overlayOpacity", 0.0).coerceIn(0f, 0.92f),
            surfaceColorHex = obj.optLong("surfaceColorHex", 0xFF141414L),
            navBarColorHex = obj.optLong("navBarColorHex", 0xFF0F0F0FL),
            borderColorHex = obj.optLong("borderColorHex", 0xFF2B2B2BL),
            borderWidthDp = optFiniteFloat(obj, "borderWidthDp", 1.0).coerceIn(0f, 2.5f),
            cornerRadiusDp = optFiniteFloat(obj, "cornerRadiusDp", 18.0).coerceIn(0f, 32f),
            panelAlpha = optFiniteFloat(obj, "panelAlpha", 1.0).coerceIn(0.4f, 1f),
            hudBarShape = HudBarShape.fromKey(obj.optString("hudBarShape")),
            hudBarFillStyle = HudBarFillStyle.fromKey(obj.optString("hudBarFillStyle")),
            hudFillOpacity = optFiniteFloat(obj, "hudFillOpacity", 0.52).coerceIn(0f, 1f),
            uiStyleLayers = run {
                val arr = obj.optJSONArray("uiStyleLayers")
                if (arr == null) emptyList()
                else buildList {
                    for (i in 0 until arr.length()) {
                        val key = arr.optString(i)
                        if (UiStyleLayer.fromKey(key) != null) add(key)
                    }
                }.distinct()
            },
            glassType = GlassType.fromKey(obj.optString("glassType", "")),
            glassFrostIntensity = optFiniteFloat(obj, "glassFrostIntensity", 0.55).coerceIn(0f, 1f),
            density = TimerDensity.fromKey(obj.optString("density")),
            accentPreset = AccentColorPreset.fromKey(obj.optString("accentPreset", "")),
            customAccentHex = obj.optLong("customAccentHex", 0xFFF5F5F5L) or 0xFF000000L,
            primaryColorHex = obj.optLong("primaryColorHex", 0xFFF5F5F5L),
            onPrimaryColorHex = obj.optLong("onPrimaryColorHex", 0xFF0A0A0AL),
            secondaryColorHex = obj.optLong("secondaryColorHex", 0xFF38BDF8L) or 0xFF000000L,
            iconColorHex = obj.optLong("iconColorHex", 0xFFE5E5E5L),
            selectedIndicatorHex = obj.optLong("selectedIndicatorHex", 0xFFF5F5F5L),
            unselectedContentHex = obj.optLong("unselectedContentHex", 0xFF9E9E9EL),
            fontId = TimerFontId.fromKey(obj.optString("fontId")),
            textColorHex = obj.optLong("textColorHex", 0xFFF5F5F5L),
            secondaryTextColorHex = obj.optLong("secondaryTextColorHex", 0xFFA3A3A3L),
            fontScale = optFiniteFloat(obj, "fontScale", 1.0).coerceIn(0.85f, 1.25f),
            letterSpacingSp = optFiniteFloat(obj, "letterSpacingSp", 0.0).coerceIn(-0.5f, 1.5f),
            headlineWeight = obj.optInt("headlineWeight", 600).coerceIn(400, 700),
            reducedMotion = obj.optBoolean("reducedMotion", false),
            arCubeScale = optFiniteFloat(obj, "arCubeScale", 1.0).coerceIn(0.65f, 1.45f),
            arCubePositionX = optFiniteFloat(obj, "arCubePositionX", 0.0).coerceIn(-1f, 1f),
            arCubePositionY = optFiniteFloat(obj, "arCubePositionY", 0.0).coerceIn(-1f, 1f),
            arRenderingStyle = AutoTrackCubeStyle.fromKey(obj.optString("arRenderingStyle", "")),
            arLightingIntensity = optFiniteFloat(obj, "arLightingIntensity", 0.65).coerceIn(0f, 1f),
            arShadowIntensity = optFiniteFloat(obj, "arShadowIntensity", 0.7).coerceIn(0f, 1f),
            arEnvironmentMode = AutoTrackEnvironmentMode.fromKey(obj.optString("arEnvironmentMode", "")),
            arShowOptionalOverlays = obj.optBoolean("arShowOptionalOverlays", true),
            timerTextSizeSp = optFiniteFloat(obj, "timerTextSizeSp", 68.0).coerceIn(36f, 104f),
            timerDisplayPrecision = TimePrecision.fromStorageKey(obj.optString("timerDisplayPrecision", "")),
            timerStyle = TimerPresentationStyle.fromKey(obj.optString("timerStyle", "")),
            scramblePreviewEnabled = obj.optBoolean("scramblePreviewEnabled", true),
            scramblePreviewSize = PreviewSizePreset.fromKey(obj.optString("scramblePreviewSize", "")),
            scramblePreviewPosition = PreviewPositionPreset.fromKey(obj.optString("scramblePreviewPosition", "")),
            textStrokeEnabled = obj.optBoolean("textStrokeEnabled", true),
            textStrokeColorHex = obj.optLong("textStrokeColorHex", 0xFF000000L) or 0xFF000000L,
            textStrokeWidthDp = optFiniteFloat(obj, "textStrokeWidthDp", 2.0).coerceIn(0.5f, 5.0f),
            assistantName = obj.optString("assistantName", "SWIFT Assistant").ifBlank { "SWIFT Assistant" }.take(28),
            assistantLanguage = obj.optString("assistantLanguage", "en").ifBlank { "en" },
            assistantCompactBubbles = obj.optBoolean("assistantCompactBubbles", false),
        )
    }
}
