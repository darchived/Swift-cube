package com.example.personalization

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.UUID

data class ThemeUiState(
    val config: AppThemeConfig = AppThemeConfig(),
    val activePresetId: String = BuiltInAppThemes.swiftMono.id,
    val customPresets: List<AppThemePreset> = emptyList(),
    val exportedJson: String? = null,
    val statusBanner: String? = null,
) {
    val allPresets: List<AppThemePreset>
        get() = BuiltInAppThemes.all + customPresets
}

class ThemeViewModel(
    private val repository: AppThemePreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ThemeUiState())
    val uiState: StateFlow<ThemeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.activeConfig,
                repository.activePresetId,
                repository.customPresets,
            ) { cfg, presetId, custom ->
                Triple(cfg, presetId, custom)
            }.collect { (cfg, presetId, custom) ->
                _uiState.value = _uiState.value.copy(
                    config = cfg,
                    activePresetId = presetId,
                    customPresets = custom,
                )
            }
        }
    }

    fun updateConfig(transform: (AppThemeConfig) -> AppThemeConfig) {
        val next = transform(_uiState.value.config)
        val presetId = _uiState.value.activePresetId
        _uiState.value = _uiState.value.copy(config = next)
        viewModelScope.launch {
            repository.saveActiveTheme(next, presetId)
        }
    }

    fun applyPreset(preset: AppThemePreset) {
        _uiState.value = _uiState.value.copy(
            config = preset.config,
            activePresetId = preset.id,
            statusBanner = "Applied theme '${preset.name}'.",
        )
        viewModelScope.launch {
            repository.saveActiveTheme(preset.config, preset.id)
        }
    }

    fun resetToDefault() {
        applyPreset(BuiltInAppThemes.swiftMono)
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
        _uiState.value = _uiState.value.copy(exportedJson = preset.toJson().toString(2))
    }

    fun exportCurrentAsJson() {
        val temp = AppThemePreset(
            id = _uiState.value.activePresetId,
            name = _uiState.value.allPresets.firstOrNull { it.id == _uiState.value.activePresetId }?.name
                ?: "Current Theme",
            isBuiltIn = false,
            config = _uiState.value.config.copy(backgroundImagePath = null),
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
            val prevPath = _uiState.value.config.backgroundImagePath
            val path = repository.copyBackgroundImage(uri)
            if (path == null) {
                showBanner("Could not import selected image.")
                return@launch
            }
            updateConfig {
                it.copy(
                    useDefaultPalette = false,
                    backgroundType = AppBackgroundType.IMAGE,
                    backgroundImagePath = path,
                )
            }
            if (prevPath != path) {
                repository.deleteBackgroundImage(prevPath)
            }
            showBanner("Global background image saved locally.")
        }
    }

    fun clearBackgroundImage() {
        val prevPath = _uiState.value.config.backgroundImagePath
        updateConfig {
            it.copy(
                backgroundImagePath = null,
                backgroundType = AppBackgroundType.SOLID,
            )
        }
        viewModelScope.launch {
            repository.deleteBackgroundImage(prevPath)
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
