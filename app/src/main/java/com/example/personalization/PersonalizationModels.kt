package com.example.personalization

import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeRenderingStyle
import kotlin.math.pow

/**
 * Curated accent color presets for SWIFT CUBE v1.0.2.
 * UI accent ONLY — never alters Rubik's Cube sticker recognition colors.
 */
enum class AccentColorPreset(
    val storageKey: String,
    val label: String,
    val darkArgb: Long,
    val lightArgb: Long,
) {
    SWIFT_WHITE("swift_white", "SWIFT White", 0xFFF5F5F5L, 0xFF111111L),
    BLUE("blue", "Blue", 0xFF3B82F6L, 0xFF1D4ED8L),
    PURPLE("purple", "Purple", 0xFF8B5CF6L, 0xFF6D28D9L),
    GREEN("green", "Green", 0xFF22C55EL, 0xFF15803DL),
    RED("red", "Red", 0xFFEF4444L, 0xFFB91C1CL),
    ORANGE("orange", "Orange", 0xFFF97316L, 0xFFC2410CL),
    GOLD("gold", "Gold", 0xFFEAB308L, 0xFFA16207L),
    CUSTOM("custom", "Custom", 0xFFF5F5F5L, 0xFF111111L),
    ;

    fun resolveArgb(darkTheme: Boolean, customHex: Long): Long = when (this) {
        CUSTOM -> (customHex or 0xFF000000L)
        else -> if (darkTheme) darkArgb else lightArgb
    }

    companion object {
        fun fromKey(key: String?): AccentColorPreset =
            entries.firstOrNull { it.storageKey == key } ?: SWIFT_WHITE
    }
}

/**
 * Curated built-in monochrome & subtle dark wallpapers (all locally rendered via
 * Compose Canvas / brushes — zero runtime downloads, zero bloated binaries).
 */
enum class WallpaperId(
    val storageKey: String,
    val label: String,
    val baseHex: Long,
    val secondaryHex: Long,
    val isProcedural: Boolean = false,
) {
    PURE_BLACK("pure_black", "Pure Black", 0xFF000000L, 0xFF000000L),
    CHARCOAL("charcoal", "Charcoal", 0xFF141414L, 0xFF181818L),
    GRAPHITE("graphite", "Graphite", 0xFF1E2229L, 0xFF252A33L),
    DARK_GEOMETRIC("dark_geometric", "Dark Geometric", 0xFF0B0C0EL, 0xFF1E2126L, isProcedural = true),
    SUBTLE_GRID("subtle_grid", "Subtle Grid", 0xFF0A0A0CL, 0xFF26262CL, isProcedural = true),
    MIDNIGHT_GRADIENT("midnight_gradient", "Midnight Gradient", 0xFF060911L, 0xFF172033L),
    MINIMAL_ABSTRACT("minimal_abstract", "Minimal Abstract", 0xFF0E0F12L, 0xFF272A32L, isProcedural = true),
    DEEP_BLUE("deep_blue", "Deep Blue", 0xFF0A1426L, 0xFF122340L),
    WARM_GRAY("warm_gray", "Warm Gray", 0xFF1C1917L, 0xFF292524L),
    SOFT_MONOCHROME("soft_monochrome", "Soft Monochrome", 0xFF161618L, 0xFF2D2D32L),
    ;

    companion object {
        fun fromKey(key: String?): WallpaperId =
            entries.firstOrNull { it.storageKey == key } ?: PURE_BLACK
    }
}

/**
 * Background presentation mode for Auto Track (Camera Solve Mode).
 * CRITICAL: Visual backdrop choice NEVER replaces or alters the CameraX ImageAnalysis input.
 */
enum class AutoTrackEnvironmentMode(val storageKey: String, val label: String) {
    CAMERA_LIVE("camera_live", "Live Camera"),
    CAMERA_DARKENED("camera_darkened", "Darkened View"),
    WALLPAPER_BACKDROP("wallpaper_backdrop", "Wallpaper Frame"),
    ;

    companion object {
        fun fromKey(key: String?): AutoTrackEnvironmentMode =
            entries.firstOrNull { it.storageKey == key } ?: WALLPAPER_BACKDROP
    }
}

/**
 * Editable bar & HUD container geometry across Navigation bars, panels, and Auto Track pills.
 */
enum class HudBarShape(val storageKey: String, val label: String, val cornerRadiusDp: Float) {
    TILE("tile", "Tiles", 4f),
    ROUNDED("rounded", "Rounded", 12f),
    BUBBLE("bubble", "Bubbles", 999f),
    ;

    companion object {
        fun fromKey(key: String?): HudBarShape =
            entries.firstOrNull { it.storageKey == key } ?: BUBBLE
    }
}

/**
 * Editable fill treatment for Navigation bars, panels, and HUD controls.
 */
enum class HudBarFillStyle(val storageKey: String, val label: String) {
    TRANSPARENT("transparent", "Transparent"),
    GLASS("glass", "Translucent Glass"),
    FILLED("filled", "Filled Solid"),
    ;

    companion object {
        fun fromKey(key: String?): HudBarFillStyle =
            entries.firstOrNull { it.storageKey == key } ?: GLASS
    }
}

/**
 * Composable UI design layers users can enable individually OR merge together
 * (e.g., GLASS + GRADIENT, GLASS + OUTLINE, GRADIENT + RAISED_3D).
 */
enum class UiStyleLayer(val storageKey: String, val label: String, val description: String) {
    SOLID("solid", "Solid", "Clean opaque color fill"),
    OUTLINE("outline", "Outline", "Crisp accented border stroke"),
    PILL("pill", "Pill", "Full rounded pill geometry"),
    SHARP("sharp", "Sharp", "Tight crisp architectural corners"),
    SOFT_SHADOW("soft_shadow", "Soft Shadow", "Gentle floating depth glow"),
    GRADIENT("gradient", "Gradient", "Blends main & secondary colors"),
    GLASS("glass", "Glass", "Translucent sheen & specular edge"),
    NEUMORPHIC("neumorphic", "Neumorphic", "Soft dual light/dark bevel"),
    RAISED_3D("raised_3d", "3D", "Tactile bottom lip elevation"),
    BRUTALIST("brutalist", "Brutalist", "Bold thick outline & hard shadow"),
    ;

    companion object {
        fun fromKey(key: String?): UiStyleLayer? =
            entries.firstOrNull { it.storageKey == key }
    }
}

/**
 * Selectable glass surface treatments when the GLASS layer or Translucent Glass fill is active.
 */
enum class GlassType(val storageKey: String, val label: String, val tintAlpha: Float, val highlightAlpha: Float, val borderAlpha: Float) {
    FROSTED("frosted", "Frosted Glass", 0.50f, 0.20f, 0.34f),
    LIQUID("liquid", "Liquid Clear", 0.24f, 0.34f, 0.52f),
    TINTED("tinted", "Tinted Glow", 0.44f, 0.26f, 0.58f),
    SMOKED("smoked", "Smoked Dark", 0.70f, 0.14f, 0.28f),
    CRYSTAL("crystal", "Crystal Edge", 0.30f, 0.40f, 0.70f),
    ;

    companion object {
        fun fromKey(key: String?): GlassType =
            entries.firstOrNull { it.storageKey == key } ?: FROSTED
    }
}

/**
 * Exact aspect-preserving scaling modes for Live Video Wallpapers.
 * Original video resolution and quality are never altered or re-encoded.
 */
enum class LiveWallpaperFitMode(val storageKey: String, val label: String) {
    FILL_SCREEN("fill_screen", "Same as Wallpaper"),
    FIT_PERFECT("fit_perfect", "Exact Fit (No Crop)"),
    ;

    companion object {
        fun fromKey(key: String?): LiveWallpaperFitMode =
            entries.firstOrNull { it.storageKey == key } ?: FILL_SCREEN
    }
}

/**
 * Real renderer styles mapped onto [InteractiveCube3D] / [CubeAppearanceConfig].
 * Visual only — never mutates the authoritative tracked CubeState.
 */
enum class AutoTrackCubeStyle(val storageKey: String, val label: String) {
    STANDARD("standard", "Standard"),
    OUTLINE("outline", "Clean Outline"),
    SUBTLE_EDGE("subtle_edge", "Subtle Edge"),
    ;

    fun applyToCubeAppearance(
        base: CubeAppearanceConfig,
        lightingIntensity: Float,
        shadowIntensity: Float,
    ): CubeAppearanceConfig {
        val safeLighting = lightingIntensity.coerceIn(0f, 1f)
        val showShadow = shadowIntensity > 0.1f
        return when (this) {
            STANDARD -> base.copy(
                renderingStyle = base.renderingStyle,
                lightingIntensity = safeLighting,
                showShadow = showShadow,
            )
            OUTLINE -> base.copy(
                renderingStyle = CubeRenderingStyle.CLASSIC_STICKERED,
                borderWidth = 2.6f,
                borderColorHex = 0xFFE5E5E5L,
                lightingIntensity = (safeLighting * 0.65f).coerceIn(0f, 1f),
                showShadow = showShadow,
            )
            SUBTLE_EDGE -> base.copy(
                renderingStyle = CubeRenderingStyle.FLAT_MATTE,
                borderWidth = 0.65f,
                stickerSpacing = 0.04f,
                lightingIntensity = safeLighting,
                showShadow = showShadow,
            )
        }
    }

    companion object {
        fun fromKey(key: String?): AutoTrackCubeStyle =
            entries.firstOrNull { it.storageKey == key } ?: STANDARD
    }
}

enum class TimerPresentationStyle(val storageKey: String, val label: String) {
    STANDARD("standard", "Standard"),
    MINIMAL("minimal", "Minimal"),
    ;

    companion object {
        fun fromKey(key: String?): TimerPresentationStyle =
            entries.firstOrNull { it.storageKey == key } ?: STANDARD
    }
}

enum class PreviewSizePreset(val storageKey: String, val label: String, val heightDp: Int) {
    COMPACT("compact", "Compact", 76),
    STANDARD("standard", "Standard", 112),
    ;

    companion object {
        fun fromKey(key: String?): PreviewSizePreset =
            entries.firstOrNull { it.storageKey == key } ?: COMPACT
    }
}

enum class PreviewPositionPreset(val storageKey: String, val label: String) {
    BOTTOM("bottom", "Bottom"),
    TOP("top", "Top"),
    ;

    companion object {
        fun fromKey(key: String?): PreviewPositionPreset =
            entries.firstOrNull { it.storageKey == key } ?: BOTTOM
    }
}

/**
 * Pure ARGB relative luminance and accessible foreground contrast utilities
 * (safe for JVM unit tests with zero Android framework dependency).
 */
object PersonalizationColorMath {
    fun relativeLuminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        fun channel(v: Double): Double = if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val bright = maxOf(l1, l2)
        val dark = minOf(l1, l2)
        return (bright + 0.05) / (dark + 0.05)
    }

    fun computeOnAccentArgb(accentArgb: Long): Long {
        val darkInk = 0xFF0A0A0AL
        val lightInk = 0xFFFFFFFFL
        return if (contrastRatio(darkInk, accentArgb) >= contrastRatio(lightInk, accentArgb)) {
            darkInk
        } else {
            lightInk
        }
    }

    /**
     * Parses `#RRGGBB`, `RRGGBB`, or `#AARRGGBB` into an opaque ARGB Long (or null if invalid).
     */
    fun parseHexColorOrNull(input: String): Long? {
        val cleaned = input.trim().removePrefix("#").uppercase()
        val normalized = when (cleaned.length) {
            6 -> "FF$cleaned"
            8 -> "FF${cleaned.substring(2)}"
            else -> return null
        }
        return normalized.toLongOrNull(16)?.let { it or 0xFF000000L }
    }

    fun formatHexRgb(argb: Long): String =
        "#${(argb and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')}"
}
