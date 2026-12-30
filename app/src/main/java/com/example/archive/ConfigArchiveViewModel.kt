package com.example.archive

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ConfigArchiveUiState(
    val exportSelection: ArchiveSelection = ArchiveSelection(),
    val importSelection: ArchiveSelection = ArchiveSelection(),
    val importPreview: ArchiveImportPreview? = null,
    val lastExportJson: String? = null,
    val isWorking: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class ConfigArchiveViewModel(
    private val archiveManager: ArchiveManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConfigArchiveUiState())
    val uiState: StateFlow<ConfigArchiveUiState> = _uiState.asStateFlow()

    fun updateExportSelection(transform: (ArchiveSelection) -> ArchiveSelection) {
        _uiState.update { it.copy(exportSelection = transform(it.exportSelection)) }
    }

    fun updateImportSelection(transform: (ArchiveSelection) -> ArchiveSelection) {
        _uiState.update { it.copy(importSelection = transform(it.importSelection)) }
    }

    fun generateExport(onReady: (String) -> Unit = {}) {
        val sel = _uiState.value.exportSelection
        if (!sel.hasAnySelected) {
            _uiState.update { it.copy(errorMessage = "Select at least one section to export.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, statusMessage = null) }
            archiveManager.exportArchive(sel).fold(
                onSuccess = { json ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            lastExportJson = json,
                            statusMessage = "Archive ready (${json.length} chars).",
                        )
                    }
                    onReady(json)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = err.message ?: "Export failed.",
                        )
                    }
                },
            )
        }
    }

    fun writeExportToUri(context: Context, uri: Uri, json: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open destination file.")
                }
            }
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Archive saved to device storage.", errorMessage = null) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to write file.") }
                },
            )
        }
    }

    fun loadImportFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, statusMessage = null) }
            val textResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Could not read selected file.")
                }
            }
            textResult.fold(
                onSuccess = { raw -> inspectRawJson(raw) },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false, errorMessage = err.message ?: "Failed to open file.") }
                },
            )
        }
    }

    fun inspectRawJson(rawJson: String) {
        ArchiveSchema.inspectPayload(rawJson).fold(
            onSuccess = { preview ->
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        importPreview = preview,
                        importSelection = ArchiveSelection(
                            personalization = preview.hasPersonalization,
                            times = preview.hasTimes,
                            timerSettings = preview.hasTimerSettings,
                            musicSettings = preview.hasMusicSettings,
                        ),
                        errorMessage = null,
                        statusMessage = "Config loaded — pick sections to apply.",
                    )
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        importPreview = null,
                        errorMessage = err.message ?: "Invalid archive/config JSON.",
                    )
                }
            },
        )
    }

    fun applyImport() {
        val preview = _uiState.value.importPreview ?: return
        val selection = _uiState.value.importSelection
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, statusMessage = null) }
            val result = archiveManager.importArchive(preview, selection)
            _uiState.update {
                if (result.success) {
                    it.copy(
                        isWorking = false,
                        importPreview = null,
                        statusMessage = result.message,
                        errorMessage = null,
                    )
                } else {
                    it.copy(
                        isWorking = false,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    fun clearImportPreview() {
        _uiState.update { it.copy(importPreview = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    class Factory(
        private val archiveManager: ArchiveManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConfigArchiveViewModel(archiveManager) as T
        }
    }
}
