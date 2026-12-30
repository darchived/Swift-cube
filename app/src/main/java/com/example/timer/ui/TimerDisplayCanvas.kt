package com.example.timer.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.personalization.OutlinedHudText
import com.example.personalization.applyUiStyleBlend
import com.example.timer.cube.ScramblePreviewMode
import com.example.timer.cube.ScramblePreviewPanel
import com.example.ui.theme.LocalAppThemeConfig
import com.example.timer.engine.TouchActivationEvent
import com.example.timer.engine.TwoFingerTouchTracker
import com.example.timer.model.ChartPoint
import com.example.timer.model.CubeEvent
import com.example.timer.model.DistributionBucket
import com.example.timer.model.ScramblePlacement
import com.example.timer.model.SolvePenalty
import com.example.timer.model.StatsPlacement
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerDashboardPanel
import com.example.timer.model.TimerDensity
import com.example.timer.model.TimerImageScaleMode
import com.example.timer.model.TimerPhase
import com.example.timer.model.TimerSnapshot
import com.example.timer.model.TimerStats
import com.example.timer.model.TimerStyleConfig
import com.example.timer.model.TimerTextAlign
import com.example.timer.model.TimerVerticalPosition
import com.example.timer.model.TouchActivationMode
import kotlinx.coroutines.CancellationException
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
    val appCfg = com.example.ui.theme.LocalAppThemeConfig.current
    val hasActiveWallpaper = appCfg.isUsingCustomWallpaper ||
        appCfg.isUsingLiveWallpaper ||
        appCfg.hasBuiltInWallpaperOverride ||
        appCfg.backgroundType != com.example.personalization.AppBackgroundType.THEME_DEFAULT
    val customAlpha = when {
        !appCfg.useDefaultPalette && appCfg.hudBarFillStyle == com.example.personalization.HudBarFillStyle.TRANSPARENT -> 0f
        !appCfg.useDefaultPalette && appCfg.hudBarFillStyle == com.example.personalization.HudBarFillStyle.GLASS ->
            appCfg.hudFillOpacity.coerceIn(0f, 1f)
        !appCfg.useDefaultPalette -> appCfg.panelAlpha.coerceIn(0f, 1f)
        else -> style.panelAlpha.coerceIn(0f, 1f)
    }
    return if (style.useThemeColors) {
        val bg = if (hasActiveWallpaper) Color.Transparent else scheme.background
        val barBase = if (appCfg.useDefaultPalette) scheme.surface else Color(appCfg.navBarColorHex.toInt())
        val barAlpha = when {
            !appCfg.useDefaultPalette -> customAlpha
            hasActiveWallpaper -> 0.55f
            else -> 1f
        }
        val panelBase = if (appCfg.useDefaultPalette) scheme.surfaceContainerLow else Color(appCfg.surfaceColorHex.toInt())
        val panelAlpha = if (appCfg.useDefaultPalette) style.panelAlpha.coerceIn(0f, 1f) else customAlpha
        val borderCol = if (appCfg.useDefaultPalette) scheme.outlineVariant else Color(appCfg.borderColorHex.toInt())
        val iconCol = if (appCfg.useDefaultPalette) scheme.onSurface else Color(appCfg.iconColorHex.toInt())
        ResolvedTimerColors(
            background = bg,
            panel = panelBase.copy(alpha = panelAlpha),
            border = borderCol,
            timerText = scheme.onBackground,
            scrambleText = scheme.onSurface,
            accent = scheme.primary,
            icon = iconCol,
            controlBar = barBase.copy(alpha = barAlpha),
            secondaryText = scheme.onSurfaceVariant,
        )
    } else {
        val bg = if (hasActiveWallpaper) Color.Transparent else Color(style.backgroundColorHex.toInt())
        val timerColor = Color(style.timerTextColorHex.toInt())
        val alpha = style.panelAlpha.coerceIn(0f, 1f)
        ResolvedTimerColors(
            background = bg,
            panel = Color(style.panelBackgroundHex.toInt()).copy(alpha = alpha),
            border = Color(style.borderColorHex.toInt()),
            timerText = timerColor,
            scrambleText = Color(style.scrambleTextColorHex.toInt()),
            accent = Color(style.accentColorHex.toInt()),
            icon = Color(style.iconColorHex.toInt()),
            controlBar = Color(style.controlBarBackgroundHex.toInt()).copy(alpha = alpha),
            secondaryText = timerColor.copy(alpha = 0.72f),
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
 *
 * CRITICAL TOUCH ISOLATION:
 * Pointer down/up/cancel handling for inspection/timing is attached STRICTLY to
 * the dedicated timer digits touch pad (`timer_touch_surface`). Controls such as
 * scramble text, 2D/3D preview toggles, 3D cube orbiting, stats, goals, charts,
 * and recent solves sit OUTSIDE that touch pad so interacting with them can NEVER
 * accidentally start the 15-second inspection timer.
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
    inspectionEnabled: Boolean = true,
    touchActivationMode: TouchActivationMode = TouchActivationMode.ONE_FINGER,
    externalTimerStatusLabel: String? = null,
    onPreviewModeChanged: ((ScramblePreviewMode) -> Unit)? = null,
    onTimerPressDown: (() -> Unit)? = null,
    onTimerPressUp: ((Boolean) -> Unit)? = null,
    onToggleBestLock: ((Long) -> Unit)? = null,
    isUiHidden: Boolean = false,
    topOverlayInset: Dp = 0.dp,
    bottomOverlayInset: Dp = 0.dp,
) {
    val colors = resolveTimerColors(style)
    val themeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.backgroundType != com.example.personalization.AppBackgroundType.THEME_DEFAULT
    val blendBase = if (themeCfg.useDefaultPalette) colors.panel else MaterialTheme.colorScheme.surfaceContainerLow
    val blendBorder = if (themeCfg.useDefaultPalette) colors.border else MaterialTheme.colorScheme.outlineVariant
    val scaleFactor = if (isMiniPreview) 0.54f else 1f
    val pad = when (style.density) {
        TimerDensity.COMPACT -> 8.dp
        TimerDensity.STANDARD -> 12.dp
        TimerDensity.SPACIOUS -> 16.dp
    } * scaleFactor
    val panelRadius = style.panelCornerRadiusDp.coerceIn(0f, 20f).dp
    val panelSpacing = (style.panelSpacingDp.coerceIn(4f, 20f) * scaleFactor).dp
    val panelBorder = if (style.borderWidthDp > 0.05f) {
        BorderStroke(style.borderWidthDp.dp, colors.border)
    } else {
        null
    }

    val currentOnPressDown by rememberUpdatedState(onTimerPressDown)
    val currentOnPressUp by rememberUpdatedState(onTimerPressUp)
    val currentSnapshot by rememberUpdatedState(snapshot)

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

    val isTwoFinger = touchActivationMode == TouchActivationMode.TWO_FINGER
    val timerHintText = when (snapshot.phase) {
        TimerPhase.INSPECTION -> if (isTwoFinger) {
            "Inspection active · Hold 2 fingers to ready"
        } else {
            "Inspection active · Hold digits to ready"
        }
        TimerPhase.READY -> if (snapshot.isHoldSatisfied) "Release to start" else "Keep holding..."
        TimerPhase.RUNNING -> "Tap digits to stop"
        else -> when {
            isTwoFinger && inspectionEnabled -> "Hold 2 fingers to start (tap inspects)"
            isTwoFinger -> "Hold with 2 fingers to start"
            inspectionEnabled -> "Tap digits to inspect · Hold to start"
            else -> "Hold digits to start"
        }
    }

    TimerBackgroundLayer(
        style = style,
        modifier = modifier.clip(RoundedCornerShape(panelRadius)),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
        ) {
            val isWideSplit = maxWidth >= 560.dp && style.landscapeSideBySide && !isMiniPreview
            val isTabletExpanded = maxWidth >= 840.dp && !isMiniPreview
            val effectiveOrder = remember(style.panelOrder) {
                val missing = TimerDashboardPanel.defaultOrder.filter { it !in style.panelOrder }
                style.panelOrder + missing
            }

            val sessionChip: @Composable () -> Unit = {
                if (!isTimingOrHolding && style.isPanelVisible(TimerDashboardPanel.SESSION_BAR)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(panelSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.applyUiStyleBlend(
                                config = themeCfg,
                                baseColor = blendBase,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                borderColor = blendBorder,
                                maxCornerDp = 20f,
                                suppressShadow = hasActiveWallpaper,
                            ),
                        ) {
                            OutlinedHudText(
                                text = "$eventLabel · $sessionName",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        if (!externalTimerStatusLabel.isNullOrBlank() && !isMiniPreview) {
                            Box(
                                modifier = Modifier.applyUiStyleBlend(
                                    config = themeCfg,
                                    baseColor = blendBase,
                                    primaryColor = MaterialTheme.colorScheme.primary,
                                    secondaryColor = MaterialTheme.colorScheme.secondary,
                                    borderColor = blendBorder,
                                    maxCornerDp = 20f,
                                    suppressShadow = hasActiveWallpaper,
                                ),
                            ) {
                                OutlinedHudText(
                                    text = externalTimerStatusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.timerText,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            val consumeNonTimerTouch = Modifier.clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {},
            )

            val scrambleBlock: @Composable () -> Unit = {
                if (!isTimingOrHolding && style.isPanelVisible(TimerDashboardPanel.SCRAMBLE) && scrambleText.isNotBlank()) {
                    val scrambleBgMod = if (isUiHidden || hasActiveWallpaper) {
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (isUiHidden) {
                                    Modifier
                                } else {
                                    Modifier.background(
                                        blendBase.copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                },
                            )
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .applyUiStyleBlend(
                                config = themeCfg,
                                baseColor = blendBase,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                borderColor = blendBorder,
                                maxCornerDp = 22f,
                                suppressShadow = true,
                            )
                    }
                    Box(
                        modifier = scrambleBgMod
                            .then(consumeNonTimerTouch)
                            .testTag("timer_scramble_panel"),
                        contentAlignment = Alignment.Center,
                    ) {
                        OutlinedHudText(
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
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (isUiHidden) 4.dp else 8.dp * scaleFactor),
                        )
                    }
                }
            }

            val previewBlock: @Composable (Modifier) -> Unit = { extraMod ->
                if (style.isPanelVisible(TimerDashboardPanel.PREVIEW) &&
                    !isMiniPreview &&
                    !isTimingOrHolding &&
                    scrambleText.isNotBlank()
                ) {
                    ScramblePreviewPanel(
                        event = activeEvent,
                        scramble = scrambleText,
                        mode = ScramblePreviewMode.fromKey(style.scramblePreviewMode),
                        height = if (isUiHidden) 66.dp else if (isTabletExpanded) 110.dp else 74.dp,
                        onModeChanged = if (isUiHidden) null else onPreviewModeChanged,
                        compactClean = true,
                        modifier = extraMod
                            .then(consumeNonTimerTouch)
                            .testTag("timer_preview_panel"),
                    )
                }
            }

            var showWcaHelp by remember { mutableStateOf(false) }
            if (showWcaHelp) {
                WcaAndSubInfoDialog(onDismiss = { showWcaHelp = false })
            }
            val statsStrip: @Composable () -> Unit = {
                if (!isTimingOrHolding && style.isPanelVisible(TimerDashboardPanel.STATS)) {
                    val stripMod = if (hasActiveWallpaper) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp * scaleFactor)
                            .background(blendBase.copy(alpha = 0.22f), shape = RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp * scaleFactor)
                            .applyUiStyleBlend(
                                config = themeCfg,
                                baseColor = blendBase,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                borderColor = blendBorder,
                                maxCornerDp = 18f,
                                suppressShadow = true,
                            )
                    }
                    Box(
                        modifier = stripMod
                            .then(consumeNonTimerTouch)
                            .testTag("timer_stats_panel"),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp * scaleFactor),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MiniStat("Solve", "${stats.totalCount}", colors.secondaryText, colors.timerText)
                            MiniStat(
                                "Average",
                                SolveStatsDisplayFormatter.formatAverageWithSub(stats, precision),
                                colors.secondaryText,
                                colors.timerText,
                            )
                            val bestLabel = if (stats.bestSingleIsLocked) "Best \uD83D\uDD12" else "Best"
                            MiniStat(
                                label = bestLabel,
                                value = SolveStatsDisplayFormatter.formatBest(stats, precision),
                                labelColor = if (stats.bestSingleIsLocked) Color(0xFFFBBF24) else colors.secondaryText,
                                valueColor = colors.timerText,
                                modifier = if (!isMiniPreview && stats.bestSingleSolveId != null && onToggleBestLock != null) {
                                    Modifier.clickable { onToggleBestLock(stats.bestSingleSolveId) }
                                } else {
                                    Modifier
                                },
                            )
                            MiniStat("Ao5", SolveStatsDisplayFormatter.formatAo5(stats, precision), colors.secondaryText, colors.timerText)
                            MiniStat("Ao12", SolveStatsDisplayFormatter.formatAo12(stats, precision), colors.secondaryText, colors.timerText)
                            if (!isMiniPreview) {
                                MiniStat(
                                    label = "Info",
                                    value = "?",
                                    labelColor = colors.secondaryText,
                                    valueColor = colors.accent,
                                    modifier = Modifier.clickable { showWcaHelp = true },
                                )
                            }
                        }
                    }
                }
            }

            val recentStrip: @Composable () -> Unit = {
                if (!isTimingOrHolding &&
                    style.isPanelVisible(TimerDashboardPanel.RECENT_SOLVES) &&
                    recentLabels.isNotEmpty()
                ) {
                    val recentMod = if (hasActiveWallpaper) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 34.dp * scaleFactor)
                            .background(blendBase.copy(alpha = 0.18f), shape = RoundedCornerShape(10.dp))
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp * scaleFactor)
                            .applyUiStyleBlend(
                                config = themeCfg,
                                baseColor = blendBase,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                borderColor = blendBorder,
                                maxCornerDp = 16f,
                                suppressShadow = true,
                            )
                    }
                    Box(
                        modifier = recentMod
                            .then(consumeNonTimerTouch)
                            .testTag("timer_recent_solves_panel"),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 4.dp * scaleFactor),
                        ) {
                            OutlinedHudText(
                                text = "RECENT",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText,
                                maxLines = 1,
                            )
                            recentLabels.take(if (isTabletExpanded) 6 else 5).forEach { label ->
                                Surface(
                                    color = Color.Transparent,
                                    border = panelBorder,
                                    shape = RoundedCornerShape((style.panelCornerRadiusDp * 0.5f).coerceAtLeast(4f).dp),
                                ) {
                                    OutlinedHudText(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.timerText,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val goalsPanel: @Composable () -> Unit = {
                if (!isTimingOrHolding && style.isPanelVisible(TimerDashboardPanel.GOALS)) {
                    GoalsDashboardPanel(
                        stats = stats,
                        targetCount = style.sessionGoalTargetCount,
                        targetMs = style.sessionGoalTargetMs,
                        precision = precision,
                        colors = colors,
                        border = panelBorder,
                        cornerRadius = panelRadius,
                        scaleFactor = scaleFactor,
                    )
                }
            }

            val chartPanel: @Composable () -> Unit = {
                if (!isTimingOrHolding && style.isPanelVisible(TimerDashboardPanel.CHART)) {
                    TrendAndDistributionPanel(
                        points = stats.chartPoints,
                        buckets = stats.distribution,
                        showTrend = style.showMiniChartPanel,
                        showDistribution = style.showDistributionPanel,
                        precision = precision,
                        colors = colors,
                        border = panelBorder,
                        cornerRadius = panelRadius,
                        scaleFactor = scaleFactor,
                    )
                }
            }

            val timerTouchModifier = if (!isMiniPreview && currentOnPressDown != null && currentOnPressUp != null) {
                Modifier
                    .testTag("timer_touch_surface")
                    .pointerInput(touchActivationMode) {
                        awaitEachGesture {
                            var sentDown = false
                            var sentUp = false
                            try {
                                val firstDown = awaitFirstDown(requireUnconsumed = true)
                                val effectiveMode = if (currentSnapshot.phase == TimerPhase.RUNNING) {
                                    TouchActivationMode.ONE_FINGER
                                } else {
                                    touchActivationMode
                                }
                                val tracker = TwoFingerTouchTracker(effectiveMode)
                                val ev = tracker.onPointerState(
                                    pressedCount = 1,
                                    anyConsumed = firstDown.isConsumed,
                                    canEarlyCancelOnSingleLift = false,
                                )
                                if (ev == TouchActivationEvent.PRESS_DOWN) {
                                    sentDown = true
                                    currentOnPressDown?.invoke()
                                }
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    val anyConsumed = event.changes.any { it.isConsumed }
                                    val canEarlyCancel = currentSnapshot.phase == TimerPhase.READY &&
                                        !currentSnapshot.isHoldSatisfied
                                    val nextEv = tracker.onPointerState(
                                        pressedCount = pressedCount,
                                        anyConsumed = anyConsumed,
                                        canEarlyCancelOnSingleLift = canEarlyCancel,
                                    )
                                    when (nextEv) {
                                        TouchActivationEvent.PRESS_DOWN -> {
                                            sentDown = true
                                            currentOnPressDown?.invoke()
                                        }
                                        TouchActivationEvent.PRESS_UP -> {
                                            sentUp = true
                                            currentOnPressUp?.invoke(false)
                                        }
                                        TouchActivationEvent.PRESS_UP_CANCELLED -> {
                                            sentUp = true
                                            currentOnPressUp?.invoke(true)
                                        }
                                        TouchActivationEvent.NONE -> Unit
                                    }
                                    if (pressedCount == 0) {
                                        if (sentDown && !sentUp) {
                                            sentUp = true
                                            currentOnPressUp?.invoke(false)
                                        }
                                        break
                                    }
                                }
                            } catch (ce: CancellationException) {
                                // Prevent stuck isPointerDown state if Compose ever cancels a hold coroutine mid-gesture.
                                if (sentDown && !sentUp) {
                                    currentOnPressUp?.invoke(true)
                                }
                                throw ce
                            }
                        }
                    }
            } else {
                Modifier.testTag("timer_touch_surface")
            }

            // CRITICAL FIX: Host timerTouchModifier on a SINGLE persistent root Box that NEVER
            // moves between if/else branches when isTimingOrHolding flips (previously caused
            // mid-hold pointer cancellation -> stuck inspection -> false DNF).
            val digitsVisualContent: @Composable (Modifier) -> Unit = { contentMod ->
                Column(
                    modifier = contentMod
                        .padding(horizontal = 8.dp * scaleFactor, vertical = 12.dp * scaleFactor),
                    verticalArrangement = verticalArrangement,
                    horizontalAlignment = when (style.timerTextAlign) {
                        TimerTextAlign.START -> Alignment.Start
                        TimerTextAlign.CENTER -> Alignment.CenterHorizontally
                        TimerTextAlign.END -> Alignment.End
                    },
                ) {
                    OutlinedHudText(
                        text = displayedText,
                        style = TextStyle(
                            fontFamily = timerFont,
                            fontWeight = resolveFontWeight(style.timerFontWeight),
                            fontSize = (style.timerFontSizeSp * scaleFactor).sp,
                            letterSpacing = (style.timerLetterSpacingSp * scaleFactor).sp,
                            color = digitColor,
                            textAlign = timerAlign,
                            fontFeatureSettings = "tnum",
                            shadow = null,
                        ),
                        maxLines = 1,
                        modifier = if (style.timerFullWidth) Modifier.fillMaxWidth() else Modifier,
                    )
                    val isMinimalTimer = com.example.ui.theme.LocalAppThemeConfig.current.timerStyle ==
                        com.example.personalization.TimerPresentationStyle.MINIMAL
                    if (snapshot.phase == TimerPhase.READY && !snapshot.isHoldSatisfied) {
                        Spacer(modifier = Modifier.height(8.dp * scaleFactor))
                        LinearProgressIndicator(
                            progress = { snapshot.holdProgress },
                            color = colors.accent,
                            trackColor = colors.border,
                            modifier = Modifier
                                .width(120.dp * scaleFactor)
                                .height(2.dp),
                        )
                    } else if (!isMiniPreview && !isMinimalTimer) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedHudText(
                            text = timerHintText,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            textAlign = timerAlign,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(timerTouchModifier),
            ) {
                if (isTimingOrHolding) {
                    // Full distraction-free digits centered over the persistent touch Box.
                    digitsVisualContent(Modifier.fillMaxSize())
                } else if (isUiHidden && !isMiniPreview) {
                    // Hide/Unhide Eye mode: ONLY scrambler, timer digits, small preview + Average & Best.
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topOverlayInset, bottom = bottomOverlayInset),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        scrambleBlock()
                        digitsVisualContent(Modifier.weight(1f).fillMaxWidth())
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(consumeNonTimerTouch)
                                .testTag("timer_hidden_hud_row"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            previewBlock(Modifier.width(96.dp))
                            SolveSummaryStatsCard(
                                stats = stats,
                                precision = precision,
                                containerColor = Color.Transparent,
                                borderColor = Color.Transparent,
                                labelColor = colors.secondaryText,
                                valueColor = colors.timerText,
                                onToggleBestLock = null,
                                onOpenHistory = null,
                                showHiddenOnlyAvgAndBest = true,
                                minimalTransparent = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topOverlayInset, bottom = bottomOverlayInset),
                    ) {
                        if (isWideSplit) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(panelSpacing.coerceAtLeast(10.dp)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(if (isTabletExpanded) 1.35f else 1.25f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(panelSpacing),
                                ) {
                                    sessionChip()
                                    if (style.scramblePlacement == ScramblePlacement.TOP ||
                                        style.scramblePlacement == ScramblePlacement.ABOVE_TIMER
                                    ) {
                                        scrambleBlock()
                                    }
                                    digitsVisualContent(Modifier.weight(1f).fillMaxWidth())
                                    if (style.scramblePlacement == ScramblePlacement.BOTTOM) {
                                        scrambleBlock()
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(panelSpacing),
                                ) {
                                    effectiveOrder.forEach { panel ->
                                        when (panel) {
                                            TimerDashboardPanel.PREVIEW -> previewBlock(Modifier.fillMaxWidth())
                                            TimerDashboardPanel.STATS -> statsStrip()
                                            TimerDashboardPanel.RECENT_SOLVES -> recentStrip()
                                            TimerDashboardPanel.GOALS -> goalsPanel()
                                            TimerDashboardPanel.CHART -> chartPanel()
                                            TimerDashboardPanel.SESSION_BAR,
                                            TimerDashboardPanel.SCRAMBLE,
                                            TimerDashboardPanel.TIMER,
                                            -> Unit
                                        }
                                    }
                                }
                            }
                        } else {
                            val hasExtraCards = style.isPanelVisible(TimerDashboardPanel.GOALS) ||
                                style.isPanelVisible(TimerDashboardPanel.CHART)
                            if (hasExtraCards && !isMiniPreview) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(panelSpacing),
                                ) {
                                    effectiveOrder.forEach { panel ->
                                        when (panel) {
                                            TimerDashboardPanel.SESSION_BAR -> sessionChip()
                                            TimerDashboardPanel.SCRAMBLE -> scrambleBlock()
                                            TimerDashboardPanel.TIMER -> digitsVisualContent(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 180.dp),
                                            )
                                            TimerDashboardPanel.PREVIEW -> previewBlock(Modifier.fillMaxWidth())
                                            TimerDashboardPanel.STATS -> statsStrip()
                                            TimerDashboardPanel.RECENT_SOLVES -> recentStrip()
                                            TimerDashboardPanel.GOALS -> goalsPanel()
                                            TimerDashboardPanel.CHART -> chartPanel()
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (style.scramblePlacement != ScramblePlacement.BOTTOM) scrambleBlock()
                                    digitsVisualContent(Modifier.weight(1f).fillMaxWidth())
                                    val showPreview = style.isPanelVisible(TimerDashboardPanel.PREVIEW) && !isMiniPreview && scrambleText.isNotBlank()
                                    val showStats = style.isPanelVisible(TimerDashboardPanel.STATS)
                                    val showRecent = style.isPanelVisible(TimerDashboardPanel.RECENT_SOLVES) && recentLabels.isNotEmpty()
                                    if (showPreview || showStats || showRecent) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Bottom,
                                        ) {
                                            if (showStats || showRecent) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    if (showStats) statsStrip()
                                                    if (showRecent) recentStrip()
                                                }
                                            }
                                            if (showPreview) {
                                                previewBlock(Modifier.width(104.dp))
                                            }
                                        }
                                    }
                                    if (style.scramblePlacement == ScramblePlacement.BOTTOM) scrambleBlock()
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
private fun GoalsDashboardPanel(
    stats: TimerStats,
    targetCount: Int,
    targetMs: Long,
    precision: TimePrecision,
    colors: ResolvedTimerColors,
    border: BorderStroke?,
    cornerRadius: Dp,
    scaleFactor: Float,
) {
    val countProgress = (stats.totalCount.toFloat() / targetCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    val bestMs = stats.bestSingleMs
    val targetMet = bestMs != null && bestMs <= targetMs

    val themeCfg = LocalAppThemeConfig.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .applyUiStyleBlend(
                config = themeCfg,
                baseColor = if (themeCfg.useDefaultPalette) colors.panel else MaterialTheme.colorScheme.surfaceContainerLow,
                primaryColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                borderColor = if (themeCfg.useDefaultPalette) colors.border else MaterialTheme.colorScheme.outlineVariant,
                maxCornerDp = 22f,
            )
            .testTag("timer_goals_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp * scaleFactor),
            verticalArrangement = Arrangement.spacedBy(6.dp * scaleFactor),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SESSION GOAL", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                Text(
                    text = "${stats.totalCount} / $targetCount solves",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.timerText,
                )
            }
            LinearProgressIndicator(
                progress = { countProgress },
                color = colors.accent,
                trackColor = colors.border,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
            Text(
                text = if (bestMs == null) {
                    "Target time: ${TimeFormatter.format(targetMs, precision)}"
                } else if (targetMet) {
                    "Target ${TimeFormatter.format(targetMs, precision)} reached (Best ${TimeFormatter.format(bestMs, precision)})"
                } else {
                    "Target ${TimeFormatter.format(targetMs, precision)} · +${TimeFormatter.format(bestMs - targetMs, precision)} from best"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TrendAndDistributionPanel(
    points: List<ChartPoint>,
    buckets: List<DistributionBucket>,
    showTrend: Boolean,
    showDistribution: Boolean,
    precision: TimePrecision,
    colors: ResolvedTimerColors,
    border: BorderStroke?,
    cornerRadius: Dp,
    scaleFactor: Float,
) {
    val themeCfg = LocalAppThemeConfig.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .applyUiStyleBlend(
                config = themeCfg,
                baseColor = if (themeCfg.useDefaultPalette) colors.panel else MaterialTheme.colorScheme.surfaceContainerLow,
                primaryColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                borderColor = if (themeCfg.useDefaultPalette) colors.border else MaterialTheme.colorScheme.outlineVariant,
                maxCornerDp = 22f,
            )
            .testTag("timer_chart_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp * scaleFactor),
            verticalArrangement = Arrangement.spacedBy(8.dp * scaleFactor),
        ) {
            if (showTrend) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("SOLVE TREND", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    val latestMs = points.lastOrNull()?.effectiveMs
                    Text(
                        text = if (latestMs != null) "Last ${TimeFormatter.format(latestMs, precision)}" else "No valid solves",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                    )
                }
                if (points.size >= 2) {
                    val lineColor = colors.accent
                    val gridColor = colors.border
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp * scaleFactor),
                    ) {
                        val minMs = points.minOf { it.effectiveMs }.toFloat()
                        val maxMs = points.maxOf { it.effectiveMs }.toFloat()
                        val span = (maxMs - minMs).coerceAtLeast(100f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 1f,
                        )
                        val path = Path()
                        points.takeLast(30).let { window ->
                            window.forEachIndexed { idx, p ->
                                val x = if (window.size == 1) 0f else (idx.toFloat() / (window.size - 1)) * size.width
                                val y = size.height - ((p.effectiveMs.toFloat() - minMs) / span) * (size.height - 6f) - 3f
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                } else {
                    Text(
                        text = "Complete 2+ solves to plot trend.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                    )
                }
            }

            if (showDistribution) {
                Text("DISTRIBUTION", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                if (buckets.isNotEmpty()) {
                    val maxCount = buckets.maxOf { it.count }.coerceAtLeast(1)
                    val barColor = colors.accent
                    val trackColor = colors.border
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        buckets.forEach { bucket ->
                            val frac = (bucket.count.toFloat() / maxCount).coerceIn(0.05f, 1f)
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp * scaleFactor),
                                ) {
                                    val barH = size.height * frac
                                    drawRoundRect(
                                        color = trackColor.copy(alpha = 0.25f),
                                        topLeft = Offset.Zero,
                                        size = size,
                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                    )
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(0f, size.height - barH),
                                        size = Size(size.width, barH),
                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                    )
                                }
                                Text(
                                    text = "${bucket.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No solves recorded in this session yet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                    )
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
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        OutlinedHudText(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
        )
        OutlinedHudText(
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
