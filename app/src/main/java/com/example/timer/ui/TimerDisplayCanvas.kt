package com.example.timer.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.timer.cube.ScramblePreviewMode
import com.example.timer.cube.ScramblePreviewPanel
import com.example.timer.model.CubeEvent
import com.example.timer.model.ScramblePlacement
import com.example.timer.model.SolvePenalty
import com.example.timer.model.StatsPlacement
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerDensity
import com.example.timer.model.TimerImageScaleMode
import com.example.timer.model.TimerPhase
import com.example.timer.model.TimerSnapshot
import com.example.timer.model.TimerStats
import com.example.timer.model.TimerStyleConfig
import com.example.timer.model.TimerTextAlign
import com.example.timer.model.TimerVerticalPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ResolvedTimerColors(
    val background: Color,
    val panel: Color,
    val border: Color,
    val timerText: Color,
    val scrambleText: Color,
    val accent: Color,
    val icon: Color,
    val controlBar: Color,
    val secondaryText: Color,
)

@Composable
fun resolveTimerColors(style: TimerStyleConfig): ResolvedTimerColors {
    val scheme = MaterialTheme.colorScheme
    return if (style.useThemeColors) {
        ResolvedTimerColors(
            background = scheme.background,
            panel = scheme.surfaceContainerLow,
            border = scheme.outlineVariant,
            timerText = scheme.onBackground,
            scrambleText = scheme.onSurface,
            accent = scheme.primary,
            icon = scheme.onSurface,
            controlBar = scheme.surface,
            secondaryText = scheme.onSurfaceVariant,
        )
    } else {
        val bg = Color(style.backgroundColorHex.toInt())
        val timerColor = Color(style.timerTextColorHex.toInt())
        ResolvedTimerColors(
            background = bg,
            panel = Color(style.panelBackgroundHex.toInt()).copy(alpha = style.panelAlpha),
            border = Color(style.borderColorHex.toInt()),
            timerText = timerColor,
            scrambleText = Color(style.scrambleTextColorHex.toInt()),
            accent = Color(style.accentColorHex.toInt()),
            icon = Color(style.iconColorHex.toInt()),
            controlBar = Color(style.controlBarBackgroundHex.toInt()).copy(alpha = style.panelAlpha.coerceAtLeast(0.75f)),
            secondaryText = timerColor.copy(alpha = 0.68f),
        )
    }
}

@Composable
fun TimerBackgroundLayer(
    style: TimerStyleConfig,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = resolveTimerColors(style)
    val angleRad = (style.gradientAngleDeg * PI / 180.0)
    val hasImage = !style.backgroundImagePath.isNullOrBlank()
    var decodedBitmap by remember(style.backgroundImagePath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(style.backgroundImagePath) {
        val path = style.backgroundImagePath
        decodedBitmap = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (file.exists()) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else {
                        null
                    }
                }.getOrNull()
            }
        }
    }

    val backgroundModifier = if (!style.useThemeColors &&
        style.backgroundType == com.example.timer.model.TimerBackgroundType.GRADIENT
    ) {
        val c1 = Color(style.gradientStartHex.toInt())
        val c2 = Color(style.gradientEndHex.toInt())
        modifier.background(
            Brush.linearGradient(
                colors = listOf(c1, c2),
                start = Offset.Zero,
                end = Offset(
                    (cos(angleRad).toFloat() * 1200f).coerceAtLeast(100f),
                    (sin(angleRad).toFloat() * 1200f).coerceAtLeast(100f),
                ),
            ),
        )
    } else {
        modifier.background(colors.background)
    }

    Box(modifier = backgroundModifier) {
        val bitmap = decodedBitmap
        if (!style.useThemeColors &&
            style.backgroundType == com.example.timer.model.TimerBackgroundType.IMAGE &&
            bitmap != null
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = if (style.imageScaleMode == TimerImageScaleMode.CROP) {
                    ContentScale.Crop
                } else {
                    ContentScale.Fit
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = style.imageZoom
                        scaleY = style.imageZoom
                        translationX = style.imageOffsetX * 220f
                        translationY = style.imageOffsetY * 220f
                    },
            )
        }

        val effectiveOverlayAlpha = when {
            !style.useThemeColors &&
                style.backgroundType == com.example.timer.model.TimerBackgroundType.IMAGE &&
                hasImage -> style.overlayOpacity.coerceIn(0f, 0.92f)
            !style.useThemeColors &&
                style.backgroundType == com.example.timer.model.TimerBackgroundType.GRADIENT &&
                style.overlayOpacity > 0.01f -> (style.overlayOpacity * 0.4f).coerceIn(0f, 0.7f)
            else -> 0f
        }
        if (effectiveOverlayAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(style.overlayColorHex.toInt()).copy(alpha = effectiveOverlayAlpha)),
            )
        }
        content()
    }
}

/**
 * Shared 1:1 timer preview/display surface used both on the live TimerScreen
 * and inside the Timer Customization Live Preview.
 */
@Composable
fun TimerVisualPreviewSurface(
    style: TimerStyleConfig,
    precision: TimePrecision,
    snapshot: TimerSnapshot,
    eventLabel: String,
    sessionName: String,
    scrambleText: String,
    stats: TimerStats,
    recentLabels: List<String>,
    modifier: Modifier = Modifier,
    isMiniPreview: Boolean = false,
    activeEvent: CubeEvent = CubeEvent.THREE,
    isTimingOrHolding: Boolean = false,
    onPreviewModeChanged: ((ScramblePreviewMode) -> Unit)? = null,
) {
    val colors = resolveTimerColors(style)
    val scaleFactor = if (isMiniPreview) 0.56f else 1f
    val pad = when (style.density) {
        TimerDensity.COMPACT -> 10.dp
        TimerDensity.STANDARD -> 14.dp
        TimerDensity.SPACIOUS -> 18.dp
    } * scaleFactor

    val timerFont = resolveTimerFont(style.timerFontId)
    val scrambleFont = resolveTimerFont(style.scrambleFontId)
    val timerAlign = when (style.timerTextAlign) {
        TimerTextAlign.START -> TextAlign.Start
        TimerTextAlign.CENTER -> TextAlign.Center
        TimerTextAlign.END -> TextAlign.End
    }
    val verticalArrangement = when (style.timerPosition) {
        TimerVerticalPosition.TOP -> Arrangement.Top
        TimerVerticalPosition.CENTER -> Arrangement.Center
        TimerVerticalPosition.BOTTOM -> Arrangement.Bottom
    }
    val displayedText = when (snapshot.phase) {
        TimerPhase.INSPECTION -> when (snapshot.inspectionPenalty) {
            SolvePenalty.DNF -> "DNF"
            SolvePenalty.PLUS_TWO -> "+2"
            SolvePenalty.NONE -> "${snapshot.inspectionRemainingSec.coerceAtLeast(0)}"
        }
        TimerPhase.READY -> TimeFormatter.format(0L, precision)
        TimerPhase.RUNNING -> TimeFormatter.format(snapshot.elapsedMs, precision)
        TimerPhase.STOPPED, TimerPhase.SAVING -> {
            val raw = snapshot.lastCompletedRawMs ?: snapshot.elapsedMs
            TimeFormatter.format(raw, precision, snapshot.lastCompletedPenalty)
        }
        TimerPhase.IDLE -> {
            val last = snapshot.lastCompletedRawMs
            if (last != null) {
                TimeFormatter.format(last, precision, snapshot.lastCompletedPenalty)
            } else {
                TimeFormatter.format(0L, precision)
            }
        }
    }

    val digitColor = when {
        snapshot.phase == TimerPhase.READY && snapshot.isHoldSatisfied -> Color(0xFF1F9D55)
        snapshot.phase == TimerPhase.READY -> Color(0xFFD94848)
        snapshot.phase == TimerPhase.INSPECTION && snapshot.inspectionWarningLevel >= 3 -> Color(0xFFD94848)
        snapshot.phase == TimerPhase.INSPECTION && snapshot.inspectionWarningLevel >= 1 -> Color(0xFFD9822B)
        else -> colors.timerText
    }

    TimerBackgroundLayer(
        style = style,
        modifier = modifier.clip(RoundedCornerShape(8.dp)),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
        ) {
            val useSplit = maxWidth >= 560.dp && style.landscapeSideBySide && !isMiniPreview

            val sessionChip: @Composable () -> Unit = {
                if (style.showSessionInfo) {
                    Surface(
                        color = colors.panel,
                        border = BorderStroke(style.borderWidthDp.dp, colors.border),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "$eventLabel · $sessionName",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            val scrambleBlock: @Composable () -> Unit = {
                if (style.showScrambleText && scrambleText.isNotBlank()) {
                    Surface(
                        color = colors.panel,
                        border = BorderStroke(style.borderWidthDp.dp, colors.border),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = scrambleText,
                            style = TextStyle(
                                fontFamily = scrambleFont,
                                fontSize = (style.scrambleFontSizeSp * scaleFactor).sp,
                                lineHeight = (style.scrambleFontSizeSp * scaleFactor * 1.4f).sp,
                                color = colors.scrambleText,
                                textAlign = TextAlign.Center,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = if (isMiniPreview) 2 else 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp * scaleFactor),
                        )
                    }
                }
            }

            val previewBlock: @Composable () -> Unit = {
                if (style.showScramblePreview && !isMiniPreview && !isTimingOrHolding && !style.compactMode && scrambleText.isNotBlank()) {
                    ScramblePreviewPanel(
                        event = activeEvent,
                        scramble = scrambleText,
                        mode = ScramblePreviewMode.fromKey(style.scramblePreviewMode),
                        height = 116.dp,
                        onModeChanged = onPreviewModeChanged,
                    )
                }
            }

            val statsStrip: @Composable () -> Unit = {
                if (style.statsPlacement != StatsPlacement.HIDDEN && !style.compactMode) {
                    Surface(
                        color = colors.panel,
                        border = BorderStroke(style.borderWidthDp.dp, colors.border),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp * scaleFactor),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MiniStat("N", "${stats.totalCount}", colors.secondaryText, colors.timerText)
                            MiniStat("Best", TimeFormatter.formatNullable(stats.bestSingleMs, precision), colors.secondaryText, colors.timerText)
                            MiniStat("Ao5", TimeFormatter.formatNullable(stats.currentAo5Ms, precision), colors.secondaryText, colors.timerText)
                            MiniStat("Ao12", TimeFormatter.formatNullable(stats.currentAo12Ms, precision), colors.secondaryText, colors.timerText)
                        }
                    }
                }
            }

            val digitsBlock: @Composable (Modifier) -> Unit = { blockMod ->
                Column(
                    modifier = blockMod,
                    verticalArrangement = verticalArrangement,
                    horizontalAlignment = when (style.timerTextAlign) {
                        TimerTextAlign.START -> Alignment.Start
                        TimerTextAlign.CENTER -> Alignment.CenterHorizontally
                        TimerTextAlign.END -> Alignment.End
                    },
                ) {
                    if (style.scramblePlacement == ScramblePlacement.ABOVE_TIMER) {
                        scrambleBlock()
                        Spacer(modifier = Modifier.height(10.dp * scaleFactor))
                    }
                    Text(
                        text = displayedText,
                        style = TextStyle(
                            fontFamily = timerFont,
                            fontWeight = resolveFontWeight(style.timerFontWeight),
                            fontSize = (style.timerFontSizeSp * scaleFactor).sp,
                            letterSpacing = (style.timerLetterSpacingSp * scaleFactor).sp,
                            color = digitColor,
                            textAlign = timerAlign,
                            fontFeatureSettings = "tnum",
                            shadow = if (style.boostTextContrast && !style.useThemeColors) {
                                androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black.copy(alpha = 0.5f),
                                    offset = Offset(0f, 1.5f),
                                    blurRadius = 3f,
                                )
                            } else {
                                null
                            },
                        ),
                        maxLines = 1,
                        modifier = if (style.timerFullWidth) Modifier.fillMaxWidth() else Modifier,
                    )
                    if (snapshot.phase == TimerPhase.READY && !snapshot.isHoldSatisfied) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { snapshot.holdProgress },
                            color = colors.accent,
                            trackColor = colors.border,
                            modifier = Modifier
                                .width(120.dp * scaleFactor)
                                .height(2.dp),
                        )
                    }
                }
            }

            if (useSplit) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    digitsBlock(Modifier.weight(1.4f).fillMaxHeight())
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        sessionChip()
                        if (style.scramblePlacement != ScramblePlacement.ABOVE_TIMER) scrambleBlock()
                        previewBlock()
                        statsStrip()
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp * scaleFactor),
                ) {
                    if (style.showSessionInfo) sessionChip()
                    if (style.statsPlacement == StatsPlacement.TOP) statsStrip()
                    if (style.scramblePlacement == ScramblePlacement.TOP) scrambleBlock()
                    digitsBlock(Modifier.weight(1f).fillMaxWidth())
                    if (style.scramblePlacement == ScramblePlacement.BOTTOM) scrambleBlock()
                    previewBlock()
                    if (style.statsPlacement == StatsPlacement.BOTTOM) statsStrip()
                    if (style.showRecentHistoryStrip && !style.compactMode && recentLabels.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.dp, Color.Transparent),
                        ) {
                            recentLabels.take(4).forEach { label ->
                                Surface(
                                    color = colors.panel,
                                    border = BorderStroke(style.borderWidthDp.dp, colors.border),
                                    shape = RoundedCornerShape(4.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = resolveTimerFont(com.example.timer.model.TimerFontId.JETBRAINS_MONO),
                fontSize = 11.sp,
                color = valueColor,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
