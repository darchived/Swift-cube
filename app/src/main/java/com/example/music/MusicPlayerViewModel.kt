package com.example.music

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MusicPlayerUiState(
    val settings: MusicPlayerSettings = MusicPlayerSettings(),
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val activeTrack: MusicTrack?
        get() = settings.tracks.firstOrNull { it.id == settings.activeTrackId }
            ?: settings.tracks.firstOrNull()
}

class MusicPlayerViewModel(
    private val repository: MusicRepository,
    private val engine: MusicPlayerEngine = MusicPlayerEngine(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(MusicPlayerUiState())
    val uiState: StateFlow<MusicPlayerUiState> = _uiState.asStateFlow()

    private var progressJob: Job? = null

    init {
        engine.setOnTrackCompleted {
            nextTrack()
        }
        viewModelScope.launch {
            repository.settings.collect { saved ->
                engine.applyVolume(saved.clampedVolume())
                engine.applyLooping(saved.loopEnabled)
                _uiState.update { it.copy(settings = saved) }
            }
        }
    }

    fun importAudio(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, statusMessage = "Importing MP3...") }
            val imported = repository.importAudioFromUri(uri)
            if (imported != null) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Saved \"${imported.title}\" locally on device.",
                        errorMessage = null,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        statusMessage = null,
                        errorMessage = "Could not import selected audio file.",
                    )
                }
            }
        }
    }

    fun selectAndPlay(track: MusicTrack) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(activeTrackId = track.id) }
            val currentSettings = _uiState.value.settings
            engine.loadAndPlay(
                track = track,
                initialVolume = currentSettings.clampedVolume(),
                loop = currentSettings.loopEnabled,
            ).onSuccess { dur ->
                _uiState.update {
                    it.copy(
                        isPlaying = true,
                        positionMs = 0,
                        durationMs = dur,
                        errorMessage = null,
                        statusMessage = null,
                    )
                }
                startProgressPolling()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        errorMessage = err.message ?: "Unable to play this track.",
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val current = _uiState.value
        val active = current.activeTrack ?: run {
            _uiState.update { it.copy(statusMessage = "Add an MP3 file first to start playing.") }
            return
        }
        if (engine.loadedPath() != active.localPath) {
            selectAndPlay(active)
            return
        }
        val playing = engine.togglePlayPause()
        _uiState.update { it.copy(isPlaying = playing) }
        if (playing) {
            startProgressPolling()
        } else {
            stopProgressPolling()
        }
    }

    fun nextTrack() {
        val list = _uiState.value.settings.tracks
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == _uiState.value.activeTrack?.id }
        val next = list[(idx + 1).mod(list.size)]
        selectAndPlay(next)
    }

    fun previousTrack() {
        val list = _uiState.value.settings.tracks
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == _uiState.value.activeTrack?.id }
        val prev = list[(idx - 1 + list.size).mod(list.size)]
        selectAndPlay(prev)
    }

    fun seekTo(positionMs: Int) {
        engine.seekTo(positionMs)
        _uiState.update { it.copy(positionMs = positionMs.coerceIn(0, it.durationMs.coerceAtLeast(0))) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        engine.applyVolume(clamped)
        _uiState.update { it.copy(settings = it.settings.withVolume(clamped)) }
        viewModelScope.launch {
            repository.updateSettings { it.withVolume(clamped) }
        }
    }

    fun stepVolume(delta: Float) {
        val next = _uiState.value.settings.stepVolume(delta).clampedVolume()
        setVolume(next)
    }

    fun toggleLoop() {
        val next = !_uiState.value.settings.loopEnabled
        engine.applyLooping(next)
        viewModelScope.launch {
            repository.updateSettings { it.copy(loopEnabled = next) }
        }
    }

    fun deleteTrack(trackId: String) {
        val active = _uiState.value.activeTrack
        if (active?.id == trackId) {
            stopProgressPolling()
            engine.release()
            _uiState.update { it.copy(isPlaying = false, positionMs = 0, durationMs = 0) }
        }
        viewModelScope.launch {
            repository.deleteTrack(trackId)
            _uiState.update { it.copy(statusMessage = "Removed track from local storage.") }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                delay(400L)
                val playing = engine.isPlaying()
                val pos = engine.positionMs()
                val dur = engine.durationMs()
                _uiState.update {
                    it.copy(isPlaying = playing, positionMs = pos, durationMs = dur)
                }
                if (!playing) break
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    override fun onCleared() {
        stopProgressPolling()
        engine.release()
        super.onCleared()
    }

    class Factory(
        private val repository: MusicRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MusicPlayerViewModel(repository) as T
        }
    }
}
