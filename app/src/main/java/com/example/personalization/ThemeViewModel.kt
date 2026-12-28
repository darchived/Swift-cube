package com.example.personalization

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class ThemeUiState(
    val config: AppThemeConfig = AppThemeConfig(),
    val previewConfig: AppThemeConfig? = null,
    val activePresetId: String = BuiltInAppThemes.swiftMono.id,
    val customPresets: List<AppThemePreset> = emptyList(),
    val exportedJson: String? = null,
    val statusBanner: String? = null,
) {
    val allPresets: List<AppThemePreset>
        get() = BuiltInAppThemes.all + customPresets

    /** Live configuration rendered across the app (unsaved preview draft when active, else saved). */
    val effectiveConfig: AppThemeConfig
        get() = previewConfig ?: config

    val hasUnsavedChanges: Boolean
        get() = previewConfig != null && previewConfig != config
}

class ThemeViewModel(
    private val repository: AppThemePreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ThemeUiState())
    val uiState: StateFlow<ThemeUiState> = _uiState.asStateFlow()
    private val activeSaves = AtomicInteger(0)
    private val hasUserEdited = AtomicBoolean(false)

    init {
        viewModelScope.launch {
            var isFirstEmission = true
            combine(
                repository.activeConfig,
                repository.activePresetId,
                repository.customPresets,
            ) { cfg, presetId, custom ->
                Triple(cfg, presetId, custom)
            }.collect { (cfg, presetId, custom) ->
                val skipStaleInitial = isFirstEmission && hasUserEdited.get()
                isFirstEmission = false
                if (!skipStaleInitial && activeSaves.get() == 0) {
                    _uiState.value = _uiState.value.copy(
                        config = cfg,
                        activePresetId = presetId,
                        customPresets = custom,
                    )
                }
            }
        }
    }

    /** Updates draft preview without persisting until [applyPreview] is called. */
    fun updatePreview(transform: (AppThemeConfig) -> AppThemeConfig) {
        val base = _uiState.value.previewConfig ?: _uiState.value.config
        _uiState.value = _uiState.value.copy(previewConfig = transform(base))
    }

    /** Persists active draft preview changes to DataStore. */
    fun applyPreview() {
        val draft = _uiState.value.previewConfig ?: return
        val presetId = _uiState.value.activePresetId
        val prevImagePath = _uiState.value.config.backgroundImagePath
        hasUserEdited.set(true)
        activeSaves.incrementAndGet()
        _uiState.value = _uiState.value.copy(
            config = draft,
            previewConfig = null,
            statusBanner = "Personalization applied and saved.",
        )
        viewModelScope.launch {
            try {
                repository.saveActiveTheme(draft, presetId)
                if (prevImagePath != null && prevImagePath != draft.backgroundImagePath) {
                    val referenced = _uiState.value.customPresets.mapNotNull { it.config.backgroundImagePath }.toSet() +
                        setOfNotNull(draft.backgroundImagePath)
                    repository.deleteBackgroundImageIfUnused(prevImagePath, referenced)
                }
            } finally {
                activeSaves.decrementAndGet()
            }
        }
    }

    /** Discards unsaved preview draft changes and restores saved configuration. */
    fun cancelPreview() {
        val discardedPath = _uiState.value.previewConfig?.backgroundImagePath
        val savedPath = _uiState.value.config.backgroundImagePath
        _uiState.value = _uiState.value.copy(previewConfig = null)
        if (discardedPath != null && discardedPath != savedPath) {
            viewModelScope.launch {
                val referenced = _uiState.value.customPresets.mapNotNull { it.config.backgroundImagePath }.toSet() +
                    setOfNotNull(savedPath)
                repository.deleteBackgroundImageIfUnused(discardedPath, referenced)
            }
        }
    }

    fun updateConfig(transform: (AppThemeConfig) -> AppThemeConfig) {
        val next = transform(_uiState.value.effectiveConfig)
        val presetId = _uiState.value.activePresetId
        hasUserEdited.set(true)
        activeSaves.incrementAndGet()
        _uiState.value = _uiState.value.copy(config = next, previewConfig = null)
        viewModelScope.launch {
            try {
                repository.saveActiveTheme(next, presetId)
            } finally {
                activeSaves.decrementAndGet()
            }
        }
    }

    fun applyPreset(preset: AppThemePreset) {
        hasUserEdited.set(true)
        activeSaves.incrementAndGet()
        _uiState.value = _uiState.value.copy(
            config = preset.config,
            previewConfig = null,
            activePresetId = preset.id,
            statusBanner = "Applied theme '${preset.name}'.",
        )
        viewModelScope.launch {
            try {
                repository.saveActiveTheme(preset.config, preset.id)
            } finally {
                activeSaves.decrementAndGet()
            }
        }
    }

    fun resetToDefault(): Job {
        val prevPath = _uiState.value.config.backgroundImagePath
        val defaultPreset = BuiltInAppThemes.swiftMono
        hasUserEdited.set(true)
        activeSaves.incrementAndGet()
        _uiState.value = _uiState.value.copy(
            config = defaultPreset.config,
            previewConfig = null,
            activePresetId = defaultPreset.id,
            statusBanner = "Restored SWIFT CUBE v1.0.1 defaults.",
        )
        return viewModelScope.launch {
            try {
                repository.saveActiveTheme(defaultPreset.config, defaultPreset.id)
                if (prevPath != null) {
                    val referenced = _uiState.value.customPresets.mapNotNull { it.config.backgroundImagePath }.toSet()
                    repository.deleteBackgroundImageIfUnused(prevPath, referenced)
                }
            } finally {
                activeSaves.decrementAndGet()
            }
        }
    }

    /** Safely recovers to Pure Black if a stored custom photo/video wallpaper file was deleted externally. */
    fun recoverMissingWallpaper() {
        val current = _uiState.value.config
        if (current.backgroundImagePath == null && current.backgroundVideoPath == null) return
        val recovered = current.copy(
            backgroundImagePath = null,
            backgroundVideoPath = null,
            backgroundType = AppBackgroundType.THEME_DEFAULT,
            selectedWallpaperId = WallpaperId.PURE_BLACK.storageKey,
        )
        hasUserEdited.set(true)
        activeSaves.incrementAndGet()
        _uiState.value = _uiState.value.copy(
            config = recovered,
            previewConfig = null,
            statusBanner = "Missing custom wallpaper restored to Pure Black.",
        )
        viewModelScope.launch {
            try {
                repository.saveActiveTheme(recovered, _uiState.value.activePresetId)
            } finally {
                activeSaves.decrementAndGet()
            }
        }
    }

    fun saveNewPreset(name: String, config: AppThemeConfig = _uiState.value.config) {
        val trimmed = name.trim().ifEmpty { "Custom Theme" }.take(40)
        val preset = AppThemePreset(
            id = "theme_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            isBuiltIn = false,
            config = config,
        )
        val updated = _uiState.value.customPresets + preset
        _uiState.value = _uiState.value.copy(
            customPresets = updated,
            activePresetId = preset.id,
            statusBanner = "Saved theme '${preset.name}'.",
        )
        viewModelScope.launch {
            repository.saveCustomPresets(updated)
            repository.saveActiveTheme(config, preset.id)
        }
    }

    fun renamePreset(presetId: String, newName: String) {
        val trimmed = newName.trim().take(40)
        if (trimmed.isEmpty()) return
        val updated = _uiState.value.customPresets.map {
            if (it.id == presetId) it.copy(name = trimmed) else it
        }
        _uiState.value = _uiState.value.copy(customPresets = updated, statusBanner = "Theme renamed.")
        viewModelScope.launch {
            repository.saveCustomPresets(updated)
        }
    }

    fun duplicatePreset(preset: AppThemePreset) {
        saveNewPreset("${preset.name} Copy", preset.config)
    }

    fun deletePreset(presetId: String) {
        val updated = _uiState.value.customPresets.filterNot { it.id == presetId }
        _uiState.value = _uiState.value.copy(customPresets = updated)
        viewModelScope.launch {
            repository.saveCustomPresets(updated)
            if (_uiState.value.activePresetId == presetId) {
                resetToDefault()
            } else {
                showBanner("Theme deleted.")
            }
        }
    }

    fun exportPresetJson(preset: AppThemePreset) {
        val sanitized = preset.copy(config = preset.config.copy(backgroundImagePath = null))
        _uiState.value = _uiState.value.copy(exportedJson = sanitized.toJson().toString(2))
    }

    fun exportCurrentAsJson() {
        val active = _uiState.value.effectiveConfig
        val temp = AppThemePreset(
            id = _uiState.value.activePresetId,
            name = _uiState.value.allPresets.firstOrNull { it.id == _uiState.value.activePresetId }?.name
                ?: "Current Theme",
            isBuiltIn = false,
            config = active.copy(backgroundImagePath = null),
        )
        exportPresetJson(temp)
    }

    fun clearExportedJson() {
        _uiState.value = _uiState.value.copy(exportedJson = null)
    }

    fun importPresetJson(raw: String) {
        val imported = AppThemePreset.importFromJson(raw, "theme_${UUID.randomUUID().toString().take(8)}")
        if (imported == null) {
            showBanner("Invalid theme JSON (expected ${AppThemePreset.FORMAT_VERSION}).")
            return
        }
        val updated = _uiState.value.customPresets + imported
        _uiState.value = _uiState.value.copy(
            customPresets = updated,
            statusBanner = "Imported theme '${imported.name}'.",
        )
        viewModelScope.launch {
            repository.saveCustomPresets(updated)
        }
    }

    fun setBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val prevDraftPath = _uiState.value.previewConfig?.backgroundImagePath
            val savedPath = _uiState.value.config.backgroundImagePath
            val path = repository.copyBackgroundImage(uri)
            if (path == null) {
                showBanner("Could not import selected image. Use a valid photo file.")
                return@launch
            }
            updatePreview {
                it.copy(
                    backgroundType = AppBackgroundType.IMAGE,
                    backgroundImagePath = path,
                )
            }
            if (prevDraftPath != null && prevDraftPath != savedPath && prevDraftPath != path) {
                val referenced = _uiState.value.customPresets.mapNotNull { it.config.backgroundImagePath }.toSet() +
                    setOfNotNull(savedPath, path)
                repository.deleteBackgroundImageIfUnused(prevDraftPath, referenced)
            }
            showBanner("Wallpaper preview ready. Tap Apply to save.")
        }
    }

    fun clearBackgroundImage() {
        val prevDraftPath = _uiState.value.previewConfig?.backgroundImagePath
        val savedPath = _uiState.value.config.backgroundImagePath
        updatePreview {
            it.copy(
                backgroundImagePath = null,
                backgroundType = AppBackgroundType.THEME_DEFAULT,
                selectedWallpaperId = WallpaperId.PURE_BLACK.storageKey,
            )
        }
        if (prevDraftPath != null && prevDraftPath != savedPath) {
            viewModelScope.launch {
                val referenced = _uiState.value.customPresets.mapNotNull { it.config.backgroundImagePath }.toSet() +
                    setOfNotNull(savedPath)
                repository.deleteBackgroundImageIfUnused(prevDraftPath, referenced)
            }
        }
    }

    fun setBackgroundVideo(uri: Uri) {
        viewModelScope.launch {
            val prevDraftPath = _uiState.value.previewConfig?.backgroundVideoPath
            val savedPath = _uiState.value.config.backgroundVideoPath
            val path = repository.copyBackgroundVideo(uri)
            if (path == null) {
                showBanner("Could not import selected video. Pick a valid MP4/MOV/WebM file.")
                return@launch
            }
            updatePreview {
                it.copy(
                    backgroundType = AppBackgroundType.LIVE_VIDEO,
                    backgroundVideoPath = path,
                )
            }
            if (prevDraftPath != null && prevDraftPath != savedPath && prevDraftPath != path) {
                repository.deleteBackgroundImageIfUnused(prevDraftPath, setOfNotNull(savedPath, path))
            }
            showBanner("Live wallpaper ready (original quality preserved). Tap Apply to save.")
        }
    }

    fun clearBackgroundVideo() {
        val prevDraftPath = _uiState.value.previewConfig?.backgroundVideoPath
        val savedPath = _uiState.value.config.backgroundVideoPath
        updatePreview {
            it.copy(
                backgroundVideoPath = null,
                backgroundType = if (!it.backgroundImagePath.isNullOrBlank()) {
                    AppBackgroundType.IMAGE
                } else {
                    AppBackgroundType.THEME_DEFAULT
                },
            )
        }
        if (prevDraftPath != null && prevDraftPath != savedPath) {
            viewModelScope.launch {
                repository.deleteBackgroundImageIfUnused(prevDraftPath, setOfNotNull(savedPath))
            }
        }
    }

    fun showBanner(message: String) {
        _uiState.value = _uiState.value.copy(statusBanner = message)
    }

    fun dismissBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    class Factory(
        private val repository: AppThemePreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(ThemeViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return ThemeViewModel(repository) as T
        }
    }
}
