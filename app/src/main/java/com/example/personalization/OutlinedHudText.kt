package com.example.personalization

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders HUD / Timer / Scrambler text with a crisp configurable outer outline stroke
 * so digits and labels stay clearly legible over bright or animated live wallpapers.
 *
 * The stroke layer uses `clearAndSetSemantics {}` so TalkBack and automated UI tests
 * always see exactly one semantic text node.
 */
@Composable
fun OutlinedHudText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    strokeEnabledOverride: Boolean? = null,
    strokeColorOverride: Color? = null,
    strokeWidthDpOverride: Float? = null,
) {
    val cfg = LocalAppThemeConfig.current
    val strokeEnabled = strokeEnabledOverride ?: cfg.textStrokeEnabled
    val strokeWidthDp = strokeWidthDpOverride ?: cfg.textStrokeWidthDp
    val strokeColor = strokeColorOverride ?: Color(cfg.textStrokeColorHex.toInt())

    val cleanStyle = style.copy(shadow = null)

    if (!strokeEnabled || strokeWidthDp <= 0.1f) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = cleanStyle,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = softWrap,
        )
        return
    }

    val density = LocalDensity.current
    val fontSizeSp = if (cleanStyle.fontSize.value > 0f) cleanStyle.fontSize.value else 14f
    val strokeScale = when {
        fontSizeSp >= 32f -> 2.3f
        fontSizeSp >= 18f -> 1.7f
        fontSizeSp >= 14f -> 1.35f
        else -> 1.15f
    }
    val strokePx = with(density) { (strokeWidthDp * strokeScale).dp.toPx() }.coerceAtLeast(1.5f)
    val effectiveStrokeColor = if (color != Color.Unspecified && color.alpha < 1f) {
        strokeColor.copy(alpha = (strokeColor.alpha * color.alpha).coerceIn(0f, 1f))
    } else {
        strokeColor
    }

    Box(
        modifier = modifier,
        propagateMinConstraints = true,
    ) {
        Text(
            text = text,
            modifier = Modifier.clearAndSetSemantics {},
            color = effectiveStrokeColor,
            style = cleanStyle.copy(
                drawStyle = Stroke(
                    width = strokePx,
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round,
                ),
            ),
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = softWrap,
        )
        Text(
            text = text,
            color = color,
            style = cleanStyle,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = softWrap,
        )
    }
}

val DefaultOutlineSwatches: List<Pair<String, Long>> = listOf(
    "Black" to 0xFF000000L,
    "White" to 0xFFFFFFFFL,
    "Slate" to 0xFF0F172AL,
    "Cyan" to 0xFF22D3EEL,
    "Gold" to 0xFFFBBF24L,
    "Crimson" to 0xFFEF4444L,
)

/**
 * Interactive HSV Color Wheel + Brightness slider + quick presets for picking any
 * custom text outline color (including pure black #000000).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorWheelPicker(
    selectedColorHex: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hsv = remember(selectedColorHex) {
        val out = FloatArray(3)
        android.graphics.Color.colorToHSV(selectedColorHex.toInt(), out)
        out
    }
    var hue by remember(selectedColorHex) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(selectedColorHex) { mutableFloatStateOf(hsv[1]) }
    var brightness by remember(selectedColorHex) { mutableFloatStateOf(hsv[2]) }
    val latestOnSelect by rememberUpdatedState(onColorSelected)

    fun emitColor(h: Float, s: Float, v: Float) {
        val argb = android.graphics.Color.HSVToColor(
            255,
            floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)),
        )
        latestOnSelect(argb.toLong() or 0xFF000000L)
    }

    val wheelColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Outline Color Wheel",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(selectedColorHex.toInt()))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
                Text(
                    text = "#${(selectedColorHex and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(188.dp)
                    .clip(CircleShape)
                    .testTag("text_stroke_color_wheel")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            fun updateFromOffset(pos: Offset) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val radius = minOf(cx, cy).coerceAtLeast(1f)
                                val dx = pos.x - cx
                                val dy = pos.y - cy
                                val dist = hypot(dx, dy).coerceAtMost(radius)
                                val angleDeg = ((atan2(dy, dx) * 180.0 / PI) + 360.0) % 360.0
                                hue = angleDeg.toFloat()
                                sat = (dist / radius).coerceIn(0f, 1f)
                                val activeVal = if (brightness < 0.08f) 1f else brightness
                                brightness = activeVal
                                emitColor(hue, sat, activeVal)
                            }
                            down.consume()
                            updateFromOffset(down.position)
                            while (true) {
                                val event = awaitPointerEvent()
                                val active = event.changes.firstOrNull() ?: break
                                if (!active.pressed) break
                                active.consume()
                                updateFromOffset(active.position)
                            }
                        }
                    },
            ) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    brush = Brush.sweepGradient(colors = wheelColors, center = center),
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
                if (brightness < 1f) {
                    drawCircle(
                        color = Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.92f)),
                        radius = radius,
                        center = center,
                    )
                }

                // Selector reticle
                val radAngle = hue * PI / 180.0
                val dist = sat * radius
                val knob = Offset(
                    x = center.x + (cos(radAngle) * dist).toFloat(),
                    y = center.y + (sin(radAngle) * dist).toFloat(),
                )
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = knob,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                drawCircle(
                    color = Color.Black,
                    radius = 11.dp.toPx(),
                    center = knob,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Brightness",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${(brightness * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Slider(
                value = brightness.coerceIn(0f, 1f),
                onValueChange = { v ->
                    brightness = v
                    emitColor(hue, sat, v)
                },
                valueRange = 0f..1f,
                modifier = Modifier.testTag("text_stroke_brightness_slider"),
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DefaultOutlineSwatches.forEach { (label, hex) ->
                val isSelected = (hex and 0xFFFFFFFFL) == (selectedColorHex and 0xFFFFFFFFL)
                Surface(
                    onClick = { onColorSelected(hex) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        width = if (isSelected) 1.8.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.testTag("text_stroke_preset_${label.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color(hex.toInt()))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable Personalization section controlling Text/Scrambler/Timer Outline Stroke ON/OFF,
 * thickness, and Color Wheel picker.
 */
@Composable
fun PersonalizationTextOutlineSection(
    cfg: AppThemeConfig,
    onUpdatePreview: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
) {
    HairlinePanel {
        Column(
            modifier = Modifier.padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            ThemeSwitchRow(
                title = "Text & Timer Outline",
                subtitle = "Adds a crisp border around timer digits, scrambler, and stats so they stay readable over live wallpapers",
                checked = cfg.textStrokeEnabled,
                onCheckedChange = { enabled ->
                    onUpdatePreview { it.copy(textStrokeEnabled = enabled) }
                },
                testTag = "text_stroke_enabled_switch",
            )

            // Live outline preview strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF475569)),
                        ),
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedHudText(
                        text = "R U R' U' F2 L2 D'",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.Center,
                        strokeEnabledOverride = cfg.textStrokeEnabled,
                        strokeColorOverride = Color(cfg.textStrokeColorHex.toInt()),
                        strokeWidthDpOverride = cfg.textStrokeWidthDp,
                    )
                    OutlinedHudText(
                        text = "12.34",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        textAlign = TextAlign.Center,
                        strokeEnabledOverride = cfg.textStrokeEnabled,
                        strokeColorOverride = Color(cfg.textStrokeColorHex.toInt()),
                        strokeWidthDpOverride = cfg.textStrokeWidthDp,
                    )
                }
            }

            if (cfg.textStrokeEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ThemeSliderRow(
                    label = "Outline thickness",
                    value = cfg.textStrokeWidthDp,
                    valueRange = 0.5f..5.0f,
                    formattedValue = "${"%.1f".format(cfg.textStrokeWidthDp)} dp",
                    testTag = "text_stroke_width_slider",
                    onValueChange = { w ->
                        onUpdatePreview { it.copy(textStrokeWidthDp = w.coerceIn(0.5f, 5.0f)) }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ColorWheelPicker(
                    selectedColorHex = cfg.textStrokeColorHex,
                    onColorSelected = { hex ->
                        onUpdatePreview { it.copy(textStrokeColorHex = hex) }
                    },
                )
            }
        }
    }
}
