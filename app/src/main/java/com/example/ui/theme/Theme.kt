package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeMode
import com.example.personalization.AccentColorPreset
import com.example.personalization.AppThemeConfig
import com.example.personalization.PersonalizationColorMath
import com.example.timer.ui.resolveFontWeight
import com.example.timer.ui.resolveTimerFont

val LocalAppThemeConfig = staticCompositionLocalOf { AppThemeConfig() }

private val SwiftCubeDarkColorScheme = darkColorScheme(
    primary = DarkInkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkSurfaceContainerHigh,
    onPrimaryContainer = DarkInkPrimary,
    secondary = DarkInkSecondary,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSurfaceContainer,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = DarkInkPrimary,
    onTertiary = DarkOnPrimary,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkOutline,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
)

private val SwiftCubeLightColorScheme = lightColorScheme(
    primary = LightInkPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightSurfaceContainerHigh,
    onPrimaryContainer = LightInkPrimary,
    secondary = LightInkSecondary,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightSurfaceContainer,
    onSecondaryContainer = LightInkPrimary,
    tertiary = LightInkPrimary,
    onTertiary = LightOnPrimary,
    background = LightBackground,
    onBackground = LightInkPrimary,
    surface = LightSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkSecondary,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightOutline,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
)

private fun buildCustomColorScheme(cfg: AppThemeConfig): ColorScheme {
    val bg = Color(cfg.backgroundColorHex.toInt())
    val surface = Color(cfg.surfaceColorHex.toInt()).copy(alpha = cfg.panelAlpha)
    val nav = Color(cfg.navBarColorHex.toInt()).copy(alpha = cfg.panelAlpha)
    val isDarkBg = bg.luminance() < 0.5f
    val primary = Color(cfg.primaryColorHex.toInt())
    val onPrimary = Color(PersonalizationColorMath.computeOnAccentArgb(cfg.primaryColorHex).toInt())
    val text = Color(cfg.textColorHex.toInt())
    val secondaryText = Color(cfg.secondaryTextColorHex.toInt())
    val secondaryAccent = Color(cfg.secondaryColorHex.toInt())
    val onSecondaryAccent = Color(PersonalizationColorMath.computeOnAccentArgb(cfg.secondaryColorHex).toInt())
    val border = Color(cfg.borderColorHex.toInt())

    return if (isDarkBg) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = surface,
            onPrimaryContainer = text,
            secondary = secondaryAccent,
            onSecondary = onSecondaryAccent,
            secondaryContainer = surface,
            onSecondaryContainer = text,
            tertiary = primary,
            onTertiary = onPrimary,
            background = bg,
            onBackground = text,
            surface = nav,
            onSurface = text,
            surfaceVariant = surface,
            onSurfaceVariant = secondaryText,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = nav,
            surfaceContainerHighest = border,
            outline = border,
            outlineVariant = border,
            error = DarkError,
            onError = DarkOnError,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = surface,
            onPrimaryContainer = text,
            secondary = secondaryAccent,
            onSecondary = onSecondaryAccent,
            secondaryContainer = surface,
            onSecondaryContainer = text,
            tertiary = primary,
            onTertiary = onPrimary,
            background = bg,
            onBackground = text,
            surface = nav,
            onSurface = text,
            surfaceVariant = surface,
            onSurfaceVariant = secondaryText,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = nav,
            surfaceContainerHighest = border,
            outline = border,
            outlineVariant = border,
            error = LightError,
            onError = LightOnError,
        )
    }
}

@Composable
private fun buildCustomTypography(cfg: AppThemeConfig): Typography {
    if (cfg.useDefaultPalette) return SwiftCubeTypography
    val family = resolveTimerFont(cfg.fontId)
    val scale = cfg.fontScale.coerceIn(0.85f, 1.25f)
    val spacing = cfg.letterSpacingSp.sp
    val headlineWeight = resolveFontWeight(cfg.headlineWeight)
    val base = SwiftCubeTypography
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = family, fontWeight = headlineWeight, fontSize = base.displayLarge.fontSize * scale, letterSpacing = spacing),
        headlineLarge = base.headlineLarge.copy(fontFamily = family, fontWeight = headlineWeight, fontSize = base.headlineLarge.fontSize * scale, letterSpacing = spacing),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, fontWeight = headlineWeight, fontSize = base.headlineMedium.fontSize * scale, letterSpacing = spacing),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, fontWeight = headlineWeight, fontSize = base.headlineSmall.fontSize * scale, letterSpacing = spacing),
        titleLarge = base.titleLarge.copy(fontFamily = family, fontWeight = headlineWeight, fontSize = base.titleLarge.fontSize * scale, letterSpacing = spacing),
        titleMedium = base.titleMedium.copy(fontFamily = family, fontSize = base.titleMedium.fontSize * scale, letterSpacing = spacing),
        titleSmall = base.titleSmall.copy(fontFamily = family, fontSize = base.titleSmall.fontSize * scale, letterSpacing = spacing),
        bodyLarge = base.bodyLarge.copy(fontFamily = family, fontSize = base.bodyLarge.fontSize * scale, letterSpacing = spacing),
        bodyMedium = base.bodyMedium.copy(fontFamily = family, fontSize = base.bodyMedium.fontSize * scale, letterSpacing = spacing),
        bodySmall = base.bodySmall.copy(fontFamily = family, fontSize = base.bodySmall.fontSize * scale, letterSpacing = spacing),
        labelLarge = base.labelLarge.copy(fontFamily = family, fontSize = base.labelLarge.fontSize * scale, letterSpacing = spacing),
        labelMedium = base.labelMedium.copy(fontFamily = family, fontSize = base.labelMedium.fontSize * scale, letterSpacing = spacing),
        labelSmall = base.labelSmall.copy(fontFamily = family, fontSize = base.labelSmall.fontSize * scale, letterSpacing = spacing),
    )
}

private fun buildCustomShapes(cfg: AppThemeConfig): Shapes {
    if (cfg.useDefaultPalette) return SwiftCubeShapes
    val layers = cfg.activeStyleLayers
    val baseRadius = when {
        com.example.personalization.UiStyleLayer.SHARP in layers -> 4f
        com.example.personalization.UiStyleLayer.PILL in layers -> 26f
        else -> cfg.cornerRadiusDp.coerceIn(0f, 32f)
    }
    val r = baseRadius.dp
    return Shapes(
        extraSmall = RoundedCornerShape((r * 0.45f).coerceAtLeast(0.dp)),
        small = RoundedCornerShape((r * 0.72f).coerceAtLeast(0.dp)),
        medium = RoundedCornerShape(r),
        large = RoundedCornerShape((r * 1.18f).coerceAtMost(32.dp)),
        extraLarge = RoundedCornerShape((r * 1.35f).coerceAtMost(36.dp)),
    )
}

@Composable
fun resolveDarkTheme(
    themeMode: ThemeMode,
    appThemeConfig: AppThemeConfig = AppThemeConfig(),
): Boolean {
    if (!appThemeConfig.useDefaultPalette) {
        return Color(appThemeConfig.backgroundColorHex.toInt()).luminance() < 0.5f
    }
    return when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun SwiftCubeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    // Disabled by default to preserve the monochrome SWIFT CUBE identity.
    dynamicColor: Boolean = false,
    appThemeConfig: AppThemeConfig = AppThemeConfig(),
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveDarkTheme(themeMode, appThemeConfig)
    val baseScheme = when {
        !appThemeConfig.useDefaultPalette -> buildCustomColorScheme(appThemeConfig)
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SwiftCubeDarkColorScheme
        else -> SwiftCubeLightColorScheme
    }

    val secondaryAccent = Color(appThemeConfig.secondaryColorHex.toInt())
    val onSecondaryAccent = Color(PersonalizationColorMath.computeOnAccentArgb(appThemeConfig.secondaryColorHex).toInt())
    val colorScheme = if (appThemeConfig.useDefaultPalette && appThemeConfig.accentPreset != AccentColorPreset.SWIFT_WHITE) {
        val (accentArgb, onAccentArgb) = appThemeConfig.resolveAccentPair(darkTheme)
        val accent = Color(accentArgb.toInt())
        val onAccent = Color(onAccentArgb.toInt())
        baseScheme.copy(
            primary = accent,
            onPrimary = onAccent,
            secondary = secondaryAccent,
            onSecondary = onSecondaryAccent,
            tertiary = secondaryAccent,
            onTertiary = onSecondaryAccent,
        )
    } else if (!appThemeConfig.useDefaultPalette) {
        baseScheme.copy(
            primary = Color(appThemeConfig.primaryColorHex.toInt()),
            onPrimary = Color(PersonalizationColorMath.computeOnAccentArgb(appThemeConfig.primaryColorHex).toInt()),
            secondary = secondaryAccent,
            onSecondary = onSecondaryAccent,
            tertiary = secondaryAccent,
            onTertiary = onSecondaryAccent,
        )
    } else {
        baseScheme
    }

    // Keep transparent background when a built-in procedural wallpaper or custom image is active
    // so child Scaffolds let AppBackgroundHost shine through without reducing legibility.
    val surfaceScheme = if (appThemeConfig.hasBuiltInWallpaperOverride ||
        appThemeConfig.isUsingCustomWallpaper ||
        appThemeConfig.isUsingLiveWallpaper
    ) {
        colorScheme.copy(background = Color.Transparent)
    } else {
        colorScheme
    }

    CompositionLocalProvider(LocalAppThemeConfig provides appThemeConfig) {
        MaterialTheme(
            colorScheme = surfaceScheme,
            typography = buildCustomTypography(appThemeConfig),
            shapes = buildCustomShapes(appThemeConfig),
            content = content,
        )
    }
}
