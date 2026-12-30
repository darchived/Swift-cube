package com.example.music

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File

/**
 * Lightweight local MediaPlayer wrapper that applies independent in-app volume (`0f..1f`)
 * directly to the player instance without modifying the phone's hardware media volume.
 */
class MusicPlayerEngine {
    private var player: MediaPlayer? = null
    private var currentPath: String? = null
    private var volume: Float = 0.7f
    private var looping: Boolean = true
    private var onTrackCompleted: (() -> Unit)? = null

    fun setOnTrackCompleted(listener: () -> Unit) {
        onTrackCompleted = listener
    }

    fun applyVolume(newVolume: Float) {
        volume = newVolume.coerceIn(0f, 1f)
        runCatching {
            player?.setVolume(volume, volume)
        }
    }

    fun applyLooping(loop: Boolean) {
        looping = loop
        runCatching {
            player?.isLooping = loop
        }
    }

    fun loadAndPlay(track: MusicTrack, initialVolume: Float, loop: Boolean): Result<Int> {
        volume = initialVolume.coerceIn(0f, 1f)
        looping = loop
        val file = File(track.localPath)
        if (!file.exists() || file.length() == 0L) {
            return Result.failure(IllegalStateException("Audio file not found on device."))
        }
        return runCatching {
            release()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(file.absolutePath)
                isLooping = looping
                setVolume(volume, volume)
                setOnCompletionListener {
                    if (!looping) {
                        onTrackCompleted?.invoke()
                    }
                }
                prepare()
                start()
            }
            player = mp
            currentPath = file.absolutePath
            mp.duration.coerceAtLeast(0)
        }
    }

    fun togglePlayPause(): Boolean {
        val mp = player ?: return false
        return runCatching {
            if (mp.isPlaying) {
                mp.pause()
                false
            } else {
                mp.setVolume(volume, volume)
                mp.start()
                true
            }
        }.getOrDefault(false)
    }

    fun pause() {
        runCatching {
            if (player?.isPlaying == true) {
                player?.pause()
            }
        }
    }

    fun seekTo(positionMs: Int) {
        runCatching {
            player?.seekTo(positionMs.coerceAtLeast(0))
        }
    }

    fun positionMs(): Int = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
    fun durationMs(): Int = runCatching { player?.duration ?: 0 }.getOrDefault(0)
    fun isPlaying(): Boolean = runCatching { player?.isPlaying ?: false }.getOrDefault(false)
    fun loadedPath(): String? = currentPath

    fun release() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        currentPath = null
    }
}
