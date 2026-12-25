package com.example.personalization

import android.graphics.BitmapFactory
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.example.timer.model.TimerImageScaleMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the configured app-wide background (default theme, solid color, gradient, or local image)
 * behind child screens without leaking raw paths or requiring storage permissions.
 */
@Composable
fun AppBackgroundHost(
    config: AppThemeConfig,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val angleRad = config.gradientAngleDeg * PI / 180.0
    var bitmap by remember(config.backgroundImagePath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(config.backgroundImagePath) {
        val path = config.backgroundImagePath
        bitmap = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                }.getOrNull()
            }
        }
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
        if (!config.useDefaultPalette && config.backgroundType == AppBackgroundType.IMAGE && img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = if (config.imageScaleMode == TimerImageScaleMode.CROP) {
                    ContentScale.Crop
                } else {
                    ContentScale.Fit
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = config.imageZoom
                        scaleY = config.imageZoom
                        translationX = config.imageOffsetX * 220f
                        translationY = config.imageOffsetY * 220f
                    },
            )
            if (config.overlayOpacity > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(config.overlayColorHex.toInt()).copy(alpha = config.overlayOpacity)),
                )
            }
        }
        content()
    }
}
