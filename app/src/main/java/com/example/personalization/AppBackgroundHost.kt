package com.example.personalization

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.timer.model.TimerImageScaleMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders a curated built-in wallpaper ([WallpaperId]) locally using Compose Canvas/brushes.
 * Zero runtime downloads, zero bloated raster assets, static by default for battery efficiency.
 */
@Composable
fun BuiltInWallpaperLayer(
    wallpaperId: WallpaperId,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    brightness: Float = 1f,
) {
    val base = Color(wallpaperId.baseHex.toInt())
    val secondary = Color(wallpaperId.secondaryHex.toInt())
    val safeAlpha = alpha.coerceIn(0f, 1f)
    val safeBrightness = brightness.coerceIn(0.25f, 1.4f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = safeAlpha },
    ) {
        when (wallpaperId) {
            WallpaperId.PURE_BLACK,
            WallpaperId.CHARCOAL,
            WallpaperId.GRAPHITE,
            WallpaperId.WARM_GRAY,
            -> {
                Box(modifier = Modifier.fillMaxSize().background(base))
            }

            WallpaperId.MIDNIGHT_GRADIENT,
            WallpaperId.DEEP_BLUE,
            WallpaperId.SOFT_MONOCHROME,
            -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(base, secondary, base),
                            ),
                        ),
                )
            }

            WallpaperId.DARK_GEOMETRIC -> {
                Canvas(modifier = Modifier.fillMaxSize().background(base)) {
                    val w = size.width
                    val h = size.height
                    val line = secondary.copy(alpha = 0.85f)
                    val path1 = Path().apply {
                        moveTo(0f, h * 0.28f)
                        lineTo(w * 0.72f, 0f)
                        lineTo(w, h * 0.18f)
                    }
                    val path2 = Path().apply {
                        moveTo(0f, h * 0.78f)
                        lineTo(w * 0.45f, h * 0.42f)
                        lineTo(w, h * 0.64f)
                    }
                    val path3 = Path().apply {
                        moveTo(w * 0.2f, h)
                        lineTo(w * 0.88f, h * 0.56f)
                        lineTo(w, h * 0.92f)
                    }
                    drawPath(path1, color = line, style = Stroke(width = 1.5.dp.toPx()))
                    drawPath(path2, color = line.copy(alpha = 0.65f), style = Stroke(width = 1.dp.toPx()))
                    drawPath(path3, color = line.copy(alpha = 0.5f), style = Stroke(width = 1.dp.toPx()))
                    drawCircle(
                        color = secondary.copy(alpha = 0.22f),
                        radius = minOf(w, h) * 0.42f,
                        center = Offset(w * 0.85f, h * 0.18f),
                    )
                }
            }

            WallpaperId.SUBTLE_GRID -> {
                Canvas(modifier = Modifier.fillMaxSize().background(base)) {
                    val step = 36.dp.toPx().coerceAtLeast(16f)
                    val stroke = 0.8.dp.toPx()
                    val gridColor = secondary.copy(alpha = 0.65f)
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
                        y += step
                    }
                }
            }

            WallpaperId.MINIMAL_ABSTRACT -> {
                Canvas(modifier = Modifier.fillMaxSize().background(base)) {
                    val w = size.width
                    val h = size.height
                    val radius = minOf(w, h) * 0.65f
                    drawCircle(
                        color = secondary.copy(alpha = 0.34f),
                        radius = radius,
                        center = Offset(w * 0.1f, h * 0.14f),
                    )
                    drawCircle(
                        color = secondary.copy(alpha = 0.22f),
                        radius = radius * 0.85f,
                        center = Offset(w * 0.96f, h * 0.86f),
                    )
                    drawCircle(
                        color = secondary.copy(alpha = 0.5f),
                        radius = radius * 0.52f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }
        }

        // Brightness scrim keeps contrast consistent without expensive runtime shaders.
        if (safeBrightness < 0.99f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (1f - safeBrightness).coerceIn(0f, 0.78f))),
            )
        } else if (safeBrightness > 1.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = ((safeBrightness - 1f) * 0.35f).coerceIn(0f, 0.22f))),
            )
        }
    }
}

/**
 * Renders the configured app-wide background (default theme, built-in curated wallpaper,
 * solid color, gradient, or local custom image) behind child screens without leaking raw paths
 * or requiring storage permissions.
 */
@Composable
fun AppBackgroundHost(
    config: AppThemeConfig,
    modifier: Modifier = Modifier,
    showOverlay: Boolean = true,
    onMissingWallpaper: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val angleRad = config.gradientAngleDeg * PI / 180.0
    var bitmap by remember(config.backgroundImagePath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(config.backgroundImagePath, config.backgroundType) {
        val path = config.backgroundImagePath
        if (path.isNullOrBlank()) {
            bitmap = null
        } else {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (file.exists() && file.length() > 0L) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else {
                        null
                    }
                }.getOrNull()
            }
            bitmap = loaded
            if (loaded == null && config.backgroundType == AppBackgroundType.IMAGE) {
                onMissingWallpaper?.invoke()
            }
        }
    }

    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.wallpaperBlurDp > 0.5f) {
        Modifier.blur(config.wallpaperBlurDp.coerceIn(0f, 20f).dp)
    } else {
        Modifier
    }

    val boxMod = if (!config.useDefaultPalette && config.backgroundType == AppBackgroundType.GRADIENT) {
        modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    Color(config.gradientStartHex.toInt()),
                    Color(config.gradientEndHex.toInt()),
                ),
                start = Offset.Zero,
                end = Offset(
                    (cos(angleRad).toFloat() * 1400f).coerceAtLeast(120f),
                    (sin(angleRad).toFloat() * 1400f).coerceAtLeast(120f),
                ),
            ),
        )
    } else {
        modifier.background(bgColor)
    }

    Box(modifier = boxMod) {
        val img = bitmap
        when {
            config.backgroundType == AppBackgroundType.IMAGE && img != null -> {
                val b = config.wallpaperBrightness.coerceIn(0.25f, 1.4f)
                val colorMatrix = remember(b) {
                    ColorMatrix(
                        floatArrayOf(
                            b, 0f, 0f, 0f, 0f,
                            0f, b, 0f, 0f, 0f,
                            0f, 0f, b, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    )
                }
                Image(
                    bitmap = img,
                    contentDescription = null,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    contentScale = if (config.imageScaleMode == TimerImageScaleMode.CROP) {
                        ContentScale.Crop
                    } else {
                        ContentScale.Fit
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurMod)
                        .graphicsLayer {
                            alpha = config.wallpaperOpacity.coerceIn(0f, 1f)
                            scaleX = config.imageZoom.coerceIn(1f, 2.5f)
                            scaleY = config.imageZoom.coerceIn(1f, 2.5f)
                            translationX = config.imageOffsetX.coerceIn(-1f, 1f) * 220f
                            translationY = config.imageOffsetY.coerceIn(-1f, 1f) * 220f
                        },
                )
                if (showOverlay && config.overlayOpacity > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(config.overlayColorHex.toInt()).copy(alpha = config.overlayOpacity)),
                    )
                }
            }

            config.isUsingLiveWallpaper && !config.backgroundVideoPath.isNullOrBlank() -> {
                LiveVideoWallpaperLayer(
                    videoPath = config.backgroundVideoPath,
                    fitMode = config.liveWallpaperFitMode,
                    muted = config.liveWallpaperMuted,
                    alpha = config.wallpaperOpacity.coerceIn(0f, 1f),
                    onMissingVideo = onMissingWallpaper,
                    modifier = Modifier.fillMaxSize(),
                )
                if (showOverlay && config.overlayOpacity > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(config.overlayColorHex.toInt()).copy(alpha = config.overlayOpacity)),
                    )
                }
            }

            config.hasBuiltInWallpaperOverride -> {
                BuiltInWallpaperLayer(
                    wallpaperId = config.resolvedWallpaper,
                    alpha = config.wallpaperOpacity,
                    brightness = config.wallpaperBrightness,
                    modifier = blurMod,
                )
            }
        }
        content()
    }
}
