package com.example.personalization

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SwiftCubeSpacing

/**
 * Curated one-tap UI style mix presets inspired by modern glass, gradient, pill,
 * neumorphic, and brutalist design systems.
 */
data class UiStyleMixPreset(
    val id: String,
    val label: String,
    val layers: List<UiStyleLayer>,
    val glassType: GlassType,
    val cornerRadiusDp: Float,
    val hudFillOpacity: Float,
    val glassFrostIntensity: Float,
    val hudBarShape: HudBarShape,
)

object UiStyleMixPresets {
    val all: List<UiStyleMixPreset> = listOf(
        UiStyleMixPreset(
            id = "mix_glass_gradient",
            label = "Glass + Gradient",
            layers = listOf(UiStyleLayer.GLASS, UiStyleLayer.GRADIENT, UiStyleLayer.PILL),
            glassType = GlassType.TINTED,
            cornerRadiusDp = 24f,
            hudFillOpacity = 0.44f,
            glassFrostIntensity = 0.72f,
            hudBarShape = HudBarShape.BUBBLE,
        ),
        UiStyleMixPreset(
            id = "mix_liquid_crystal",
            label = "Liquid Crystal",
            layers = listOf(UiStyleLayer.GLASS, UiStyleLayer.OUTLINE, UiStyleLayer.SOFT_SHADOW),
            glassType = GlassType.LIQUID,
            cornerRadiusDp = 22f,
            hudFillOpacity = 0.28f,
            glassFrostIntensity = 0.85f,
            hudBarShape = HudBarShape.BUBBLE,
        ),
        UiStyleMixPreset(
            id = "mix_frosted_obsidian",
            label = "Frosted Dark",
            layers = listOf(UiStyleLayer.GLASS, UiStyleLayer.SOFT_SHADOW),
            glassType = GlassType.SMOKED,
            cornerRadiusDp = 20f,
            hudFillOpacity = 0.68f,
            glassFrostIntensity = 0.65f,
            hudBarShape = HudBarShape.ROUNDED,
        ),
        UiStyleMixPreset(
            id = "mix_pill_clean",
            label = "Soft Pill",
            layers = listOf(UiStyleLayer.PILL, UiStyleLayer.SOLID, UiStyleLayer.SOFT_SHADOW),
            glassType = GlassType.FROSTED,
            cornerRadiusDp = 28f,
            hudFillOpacity = 0.94f,
            glassFrostIntensity = 0.25f,
            hudBarShape = HudBarShape.BUBBLE,
        ),
        UiStyleMixPreset(
            id = "mix_gradient_3d",
            label = "Gradient 3D",
            layers = listOf(UiStyleLayer.GRADIENT, UiStyleLayer.RAISED_3D),
            glassType = GlassType.CRYSTAL,
            cornerRadiusDp = 16f,
            hudFillOpacity = 0.92f,
            glassFrostIntensity = 0.30f,
            hudBarShape = HudBarShape.ROUNDED,
        ),
        UiStyleMixPreset(
            id = "mix_neumorphic",
            label = "Neumorphic",
            layers = listOf(UiStyleLayer.NEUMORPHIC, UiStyleLayer.SOFT_SHADOW),
            glassType = GlassType.FROSTED,
            cornerRadiusDp = 20f,
            hudFillOpacity = 0.86f,
            glassFrostIntensity = 0.45f,
            hudBarShape = HudBarShape.ROUNDED,
        ),
        UiStyleMixPreset(
            id = "mix_brutalist",
            label = "Brutalist",
            layers = listOf(UiStyleLayer.BRUTALIST, UiStyleLayer.SHARP, UiStyleLayer.SOLID),
            glassType = GlassType.SMOKED,
            cornerRadiusDp = 4f,
            hudFillOpacity = 1.0f,
            glassFrostIntensity = 0.0f,
            hudBarShape = HudBarShape.TILE,
        ),
        UiStyleMixPreset(
            id = "mix_clean_outline",
            label = "Clean Outline",
            layers = listOf(UiStyleLayer.OUTLINE, UiStyleLayer.GLASS),
            glassType = GlassType.LIQUID,
            cornerRadiusDp = 18f,
            hudFillOpacity = 0.14f,
            glassFrostIntensity = 0.40f,
            hudBarShape = HudBarShape.ROUNDED,
        ),
    )

    fun applyTo(cfg: AppThemeConfig, preset: UiStyleMixPreset): AppThemeConfig = cfg.copy(
        useDefaultPalette = false,
        uiStyleLayers = preset.layers.map { it.storageKey },
        glassType = preset.glassType,
        cornerRadiusDp = preset.cornerRadiusDp,
        hudFillOpacity = preset.hudFillOpacity,
        glassFrostIntensity = preset.glassFrostIntensity,
        hudBarShape = preset.hudBarShape,
        hudBarFillStyle = when {
            UiStyleLayer.GLASS in preset.layers -> HudBarFillStyle.GLASS
            UiStyleLayer.SOLID in preset.layers -> HudBarFillStyle.FILLED
            else -> HudBarFillStyle.GLASS
        },
    )
}

/**
 * Resolves corner radius considering active style layers (SHARP, PILL) and user slider.
 */
fun AppThemeConfig.resolveBlendCornerRadiusDp(maxDp: Float = 32f, forButton: Boolean = false): Dp {
    val layers = activeStyleLayers
    val raw = when {
        UiStyleLayer.SHARP in layers -> 4f
        UiStyleLayer.PILL in layers -> if (forButton) 999f else 28f
        else -> when (hudBarShape) {
            HudBarShape.TILE -> cornerRadiusDp.coerceIn(2f, 10f)
            HudBarShape.ROUNDED -> cornerRadiusDp.coerceIn(10f, 24f)
            HudBarShape.BUBBLE -> {
                if (forButton) {
                    999f
                } else {
                    val safeMax = maxDp.coerceAtLeast(4f)
                    cornerRadiusDp.coerceIn(18f.coerceAtMost(safeMax), safeMax)
                }
            }
        }
    }
    return raw.dp
}

fun AppThemeConfig.resolveBlendShape(maxDp: Float = 28f, forButton: Boolean = false): Shape =
    RoundedCornerShape(resolveBlendCornerRadiusDp(maxDp = maxDp, forButton = forButton))

/**
 * Builds the live layered background Brush combining Glass + Gradient + Solid/Neumorphic modes.
 */
fun AppThemeConfig.resolveBlendBrush(
    baseColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    isAccentControl: Boolean = false,
): Brush {
    val layers = activeStyleLayers
    val hasGlass = UiStyleLayer.GLASS in layers || (!useDefaultPalette && hudBarFillStyle == HudBarFillStyle.GLASS && UiStyleLayer.SOLID !in layers)
    val hasGradient = UiStyleLayer.GRADIENT in layers
    val hasTransparent = !useDefaultPalette && hudBarFillStyle == HudBarFillStyle.TRANSPARENT && !hasGradient && !hasGlass

    if (hasTransparent) {
        return Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val effectiveAlpha = when {
        hasGlass -> {
            val baseAlpha = (glassType.tintAlpha * 0.35f + hudFillOpacity * 0.65f).coerceIn(0f, 0.96f)
            if (isAccentControl) (baseAlpha + 0.12f).coerceAtMost(0.98f) else baseAlpha
        }
        UiStyleLayer.SOLID in layers -> panelAlpha.coerceIn(0f, 1f)
        else -> panelAlpha.coerceIn(0f, 1f)
    }

    return when {
        hasGradient && hasGlass -> {
            // Merged Glass + Gradient (like dark frosted gradient cards!)
            val startCol = if (isAccentControl) {
                primaryColor.copy(alpha = (effectiveAlpha + 0.12f).coerceAtMost(0.92f))
            } else {
                lerpColor(baseColor, primaryColor, 0.34f).copy(alpha = effectiveAlpha)
            }
            val endCol = if (isAccentControl) {
                secondaryColor.copy(alpha = effectiveAlpha)
            } else {
                lerpColor(baseColor, secondaryColor, 0.28f).copy(alpha = (effectiveAlpha * 0.88f).coerceAtLeast(0.16f))
            }
            Brush.linearGradient(
                colors = listOf(startCol, endCol),
                start = Offset.Zero,
                end = Offset(900f, 700f),
            )
        }
        hasGradient -> {
            val startCol = if (isAccentControl) primaryColor else lerpColor(baseColor, primaryColor, 0.28f)
            val endCol = if (isAccentControl) secondaryColor else lerpColor(baseColor, secondaryColor, 0.22f)
            Brush.linearGradient(
                colors = listOf(startCol, endCol),
                start = Offset.Zero,
                end = Offset(900f, 500f),
            )
        }
        hasGlass -> {
            val topTint = when (glassType) {
                GlassType.LIQUID, GlassType.CRYSTAL -> lerpColor(baseColor, Color.White, 0.16f + glassFrostIntensity * 0.12f)
                GlassType.TINTED -> lerpColor(baseColor, primaryColor, 0.24f + glassFrostIntensity * 0.12f)
                GlassType.FROSTED -> lerpColor(baseColor, Color.White, 0.08f + glassFrostIntensity * 0.10f)
                GlassType.SMOKED -> lerpColor(baseColor, Color.Black, 0.28f)
            }.copy(alpha = (effectiveAlpha + if (effectiveAlpha > 0.01f) glassType.highlightAlpha * 0.2f else 0f).coerceIn(0f, 0.96f))
            val bottomTint = when (glassType) {
                GlassType.TINTED -> lerpColor(baseColor, secondaryColor, 0.16f)
                else -> baseColor
            }.copy(alpha = effectiveAlpha)
            Brush.verticalGradient(listOf(topTint, bottomTint))
        }
        else -> {
            val c = (if (isAccentControl) primaryColor else baseColor).copy(alpha = effectiveAlpha)
            Brush.verticalGradient(listOf(c, c))
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k,
    )
}

/**
 * Reusable Modifier rendering merged Glass, Gradient, Outline, Soft Shadow,
 * Neumorphic dual bevel, 3D raised lip, and Brutalist hard offset shadow effects.
 */
@Composable
fun Modifier.applyUiStyleBlend(
    config: AppThemeConfig,
    baseColor: Color,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    forButton: Boolean = false,
    isAccentControl: Boolean = false,
    maxCornerDp: Float = 28f,
    suppressShadow: Boolean = false,
): Modifier {
    val layers = config.activeStyleLayers
    val hasGlass = UiStyleLayer.GLASS in layers || (!config.useDefaultPalette && config.hudBarFillStyle == HudBarFillStyle.GLASS && UiStyleLayer.SOLID !in layers)
    val hasOutline = UiStyleLayer.OUTLINE in layers
    val hasShadow = !suppressShadow && (UiStyleLayer.SOFT_SHADOW in layers)
    val hasNeu = !suppressShadow && (UiStyleLayer.NEUMORPHIC in layers)
    val has3d = !suppressShadow && (UiStyleLayer.RAISED_3D in layers)
    val hasBrutalist = !suppressShadow && (UiStyleLayer.BRUTALIST in layers)

    val cornerDp = config.resolveBlendCornerRadiusDp(maxDp = maxCornerDp, forButton = forButton)
    val shape = RoundedCornerShape(cornerDp)
    val brush = config.resolveBlendBrush(baseColor, primaryColor, secondaryColor, isAccentControl)

    val borderStrokeWidth = when {
        config.borderWidthDp <= 0.05f && !hasBrutalist && !hasOutline -> 0.dp
        hasBrutalist -> 2.dp
        hasOutline -> 1.8.dp
        hasGlass -> config.borderWidthDp.coerceIn(0.5f, 2f).dp
        else -> config.borderWidthDp.coerceIn(0f, 2.5f).dp
    }

    val effectiveBorderBrush = when {
        hasBrutalist -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), primaryColor))
        hasOutline -> Brush.linearGradient(listOf(primaryColor.copy(alpha = 0.90f), secondaryColor.copy(alpha = 0.80f)))
        hasGlass -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (config.glassType.borderAlpha * (0.65f + config.glassFrostIntensity * 0.45f)).coerceIn(0.18f, 0.88f)),
                when (config.glassType) {
                    GlassType.TINTED, GlassType.CRYSTAL -> secondaryColor.copy(alpha = 0.45f)
                    else -> borderColor.copy(alpha = 0.35f)
                },
            ),
        )
        else -> Brush.linearGradient(listOf(borderColor, borderColor))
    }

    val shadowMod = when {
        hasShadow -> Modifier.shadow(
            elevation = if (forButton) 10.dp else 14.dp,
            shape = shape,
            ambientColor = primaryColor.copy(alpha = 0.35f),
            spotColor = secondaryColor.copy(alpha = 0.42f),
        )
        else -> Modifier
    }

    return this
        .then(shadowMod)
        .drawBehind {
            val cr = CornerRadius(cornerDp.toPx(), cornerDp.toPx())
            if (hasBrutalist) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.78f),
                    topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = cr,
                )
            }
            if (has3d) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.48f),
                    topLeft = Offset(0f, 3.5.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = cr,
                )
            }
            if (hasNeu) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f),
                    topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = cr,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
        .clip(shape)
        .background(brush)
        .drawBehind {
            // Subtle glass specular top-edge sheen for Liquid / Crystal / Frosted / Tinted finishes
            if (hasGlass) {
                val cr = CornerRadius(cornerDp.toPx(), cornerDp.toPx())
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (config.glassType.highlightAlpha * config.glassFrostIntensity).coerceIn(0.05f, 0.38f)),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.48f,
                    ),
                    cornerRadius = cr,
                )
            }
        }
        .then(
            if (borderStrokeWidth > 0.dp) {
                Modifier.border(BorderStroke(borderStrokeWidth, effectiveBorderBrush), shape)
            } else {
                Modifier
            },
        )
}

@Composable
fun BlendActionButton(
    onClick: () -> Unit,
    config: AppThemeConfig,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val base = if (isPrimary) primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val blendMod = modifier.applyUiStyleBlend(
        config = config,
        baseColor = base,
        primaryColor = primary,
        secondaryColor = secondary,
        forButton = true,
        isAccentControl = isPrimary,
    )
    Box(
        modifier = blendMod
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
fun BlendSurfaceBox(
    config: AppThemeConfig,
    modifier: Modifier = Modifier,
    baseColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.applyUiStyleBlend(
            config = config,
            baseColor = baseColor,
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.secondary,
            borderColor = borderColor,
        ),
        content = content,
    )
}
