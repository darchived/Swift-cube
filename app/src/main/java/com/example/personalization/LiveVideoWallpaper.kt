package com.example.personalization

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

/**
 * Lossless full-screen Live Video Wallpaper player using hardware-accelerated TextureView
 * and native MediaPlayer.
 *
 * Strictly guarantees:
 * - Zero re-encoding, zero compression, zero quality degradation of the user's video
 * - Exact aspect-preserving transform Matrix computed from actual video dimensions
 *   (FILL_SCREEN = proportional cover just like a normal wallpaper; FIT_PERFECT = full video frame)
 * - Automatic lifecycle pause/resume & clean resource release
 */
@Composable
fun LiveVideoWallpaperLayer(
    videoPath: String,
    fitMode: LiveWallpaperFitMode,
    muted: Boolean,
    alpha: Float = 1f,
    modifier: Modifier = Modifier,
    onMissingVideo: (() -> Unit)? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentFitMode by rememberUpdatedState(fitMode)
    val currentMuted by rememberUpdatedState(muted)
    val currentOnMissingVideo by rememberUpdatedState(onMissingVideo)

    key(videoPath) {
        var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
        var videoWidth by remember { mutableIntStateOf(0) }
        var videoHeight by remember { mutableIntStateOf(0) }

        fun applyExactVideoMatrix(view: TextureView, vw: Int, vh: Int, mode: LiveWallpaperFitMode) {
            val viewW = view.width.toFloat()
            val viewH = view.height.toFloat()
            if (viewW <= 0f || viewH <= 0f || vw <= 0 || vh <= 0) return

            val scaleXRaw = viewW / vw.toFloat()
            val scaleYRaw = viewH / vh.toFloat()
            // Uniform scale keeps exact native aspect ratio (zero stretching, zero distortion)
            val uniformScale = when (mode) {
                LiveWallpaperFitMode.FILL_SCREEN -> maxOf(scaleXRaw, scaleYRaw)
                LiveWallpaperFitMode.FIT_PERFECT -> minOf(scaleXRaw, scaleYRaw)
            }
            val scaledW = vw * uniformScale
            val scaledH = vh * uniformScale
            val matrix = Matrix()
            matrix.setScale(scaledW / viewW, scaledH / viewH)
            matrix.postTranslate((viewW - scaledW) / 2f, (viewH - scaledH) / 2f)
            view.setTransform(matrix)
        }

        DisposableEffect(lifecycleOwner, mediaPlayerRef) {
            val observer = LifecycleEventObserver { _, event ->
                val mp = mediaPlayerRef ?: return@LifecycleEventObserver
                runCatching {
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> if (!mp.isPlaying) mp.start()
                        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> if (mp.isPlaying) mp.pause()
                        else -> Unit
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { context ->
                TextureView(context).apply {
                    val textureView = this
                    isOpaque = false
                    this.alpha = alpha.coerceIn(0f, 1f)
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var activeSurface: Surface? = null

                        override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                            val file = File(videoPath)
                            if (!file.exists() || file.length() <= 0L) {
                                currentOnMissingVideo?.invoke()
                                return
                            }
                            var createdPlayer: MediaPlayer? = null
                            var createdSurface: Surface? = null
                            runCatching {
                                val surface = Surface(surfaceTexture)
                                createdSurface = surface
                                activeSurface = surface
                                val player = MediaPlayer()
                                createdPlayer = player
                                player.apply {
                                    setDataSource(file.absolutePath)
                                    setSurface(surface)
                                    isLooping = true
                                    val vol = if (currentMuted) 0f else 1f
                                    setVolume(vol, vol)
                                    setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT)
                                    setOnVideoSizeChangedListener { _, vw, vh ->
                                        if (vw > 0 && vh > 0) {
                                            videoWidth = vw
                                            videoHeight = vh
                                            textureView.post {
                                                applyExactVideoMatrix(textureView, vw, vh, currentFitMode)
                                            }
                                        }
                                    }
                                    setOnPreparedListener { mp ->
                                        val vw = mp.videoWidth
                                        val vh = mp.videoHeight
                                        if (vw > 0 && vh > 0) {
                                            videoWidth = vw
                                            videoHeight = vh
                                            textureView.post {
                                                applyExactVideoMatrix(textureView, vw, vh, currentFitMode)
                                            }
                                        }
                                        mp.start()
                                    }
                                    prepareAsync()
                                }
                                mediaPlayerRef = player
                            }.onFailure {
                                runCatching { createdPlayer?.release() }
                                runCatching { createdSurface?.release() }
                                activeSurface = null
                                currentOnMissingVideo?.invoke()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                            applyExactVideoMatrix(textureView, videoWidth, videoHeight, currentFitMode)
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            runCatching { mediaPlayerRef?.stop() }
                            runCatching { mediaPlayerRef?.release() }
                            mediaPlayerRef = null
                            runCatching { activeSurface?.release() }
                            activeSurface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                    }
                }
            },
            update = { view ->
                view.alpha = alpha.coerceIn(0f, 1f)
                runCatching {
                    val vol = if (currentMuted) 0f else 1f
                    mediaPlayerRef?.setVolume(vol, vol)
                }
                if (videoWidth > 0 && videoHeight > 0) {
                    view.post { applyExactVideoMatrix(view, videoWidth, videoHeight, currentFitMode) }
                }
            },
        )
    }
}
