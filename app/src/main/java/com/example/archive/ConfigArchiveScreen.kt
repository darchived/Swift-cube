package com.example.archive

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.personalization.AppBackgroundType
import com.example.personalization.applyUiStyleBlend
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun ConfigArchiveScreen(
    uiState: ConfigArchiveUiState,
    viewModel: ConfigArchiveViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val themeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT

    var pendingSaveJson by remember { mutableStateOf<String?>(null) }
    var pasteJsonText by remember { mutableStateOf("") }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingSaveJson
        if (uri != null && !json.isNullOrBlank()) {
            viewModel.writeExportToUri(context, uri, json)
        }
        pendingSaveJson = null
    }

    val openLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.loadImportFromUri(context, uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasActiveWallpaper) Color.Transparent else MaterialTheme.colorScheme.background),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Sm)
                .applyUiStyleBlend(
                    config = themeCfg,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    maxCornerDp = 24f,
                )
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("archive_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = Icons.Outlined.Archive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Config & Archive",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Save locally, download, reload, or share configs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Status / Error banner
        val bannerText = uiState.errorMessage ?: uiState.statusMessage
        if (!bannerText.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp)
                    .applyUiStyleBlend(
                        config = themeCfg,
                        baseColor = if (uiState.errorMessage != null) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        maxCornerDp = 16f,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bannerText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.errorMessage != null) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = viewModel::clearMessages,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            // Export / Download / Share card
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(title = "Export & Share Archive")
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .applyUiStyleBlend(
                            config = themeCfg,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            maxCornerDp = 24f,
                        )
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Choose what to save or share:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val sel = uiState.exportSelection
                    ArchiveCheckRow(
                        label = "All",
                        checked = sel.all,
                        testTag = "archive_export_all",
                        onToggle = { checked -> viewModel.updateExportSelection { it.withAll(checked) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ArchiveCheckRow(
                        label = "Personalization & Design",
                        checked = sel.personalization,
                        testTag = "archive_export_personalization",
                        onToggle = { checked -> viewModel.updateExportSelection { it.copy(personalization = checked) } },
                    )
                    ArchiveCheckRow(
                        label = "Times & Sessions",
                        checked = sel.times,
                        testTag = "archive_export_times",
                        onToggle = { checked -> viewModel.updateExportSelection { it.copy(times = checked) } },
                    )
                    ArchiveCheckRow(
                        label = "Timer Settings",
                        checked = sel.timerSettings,
                        testTag = "archive_export_timer_settings",
                        onToggle = { checked -> viewModel.updateExportSelection { it.copy(timerSettings = checked) } },
                    )
                    ArchiveCheckRow(
                        label = "Music Settings (volume & loop)",
                        checked = sel.musicSettings,
                        testTag = "archive_export_music_settings",
                        onToggle = { checked -> viewModel.updateExportSelection { it.copy(musicSettings = checked) } },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.generateExport { json ->
                                pendingSaveJson = json
                                saveLauncher.launch("swift-cube-archive.json")
                            }
                        },
                        enabled = !uiState.isWorking && sel.hasAnySelected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("archive_download_button"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Download Archive (.json)")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.generateExport { json ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "Swift Cube Config")
                                    putExtra(Intent.EXTRA_TEXT, json)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Swift Cube Config"))
                                }
                            }
                        },
                        enabled = !uiState.isWorking && sel.hasAnySelected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("archive_share_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Config")
                    }
                }
            }

            // Import card
            item {
                SectionHeader(title = "Import Archive / Config Selection")
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .applyUiStyleBlend(
                            config = themeCfg,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            maxCornerDp = 24f,
                        )
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Load a saved archive file after reinstalling, or import a config shared by someone else.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { openLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        enabled = !uiState.isWorking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("archive_import_file_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Archive / Config File")
                    }

                    val preview = uiState.importPreview
                    if (preview != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Found config (${preview.appVersion}) — choose sections to apply:",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val imp = uiState.importSelection
                        if (preview.hasPersonalization) {
                            ArchiveCheckRow(
                                label = "Personalization & Design",
                                checked = imp.personalization,
                                testTag = "archive_import_personalization",
                                onToggle = { c -> viewModel.updateImportSelection { it.copy(personalization = c) } },
                            )
                        }
                        if (preview.hasTimes) {
                            ArchiveCheckRow(
                                label = "Times (${preview.sessionCount} sessions, ${preview.solveCount} solves)",
                                checked = imp.times,
                                testTag = "archive_import_times",
                                onToggle = { c -> viewModel.updateImportSelection { it.copy(times = c) } },
                            )
                        }
                        if (preview.hasTimerSettings) {
                            ArchiveCheckRow(
                                label = "Timer Settings",
                                checked = imp.timerSettings,
                                testTag = "archive_import_timer_settings",
                                onToggle = { c -> viewModel.updateImportSelection { it.copy(timerSettings = c) } },
                            )
                        }
                        if (preview.hasMusicSettings) {
                            ArchiveCheckRow(
                                label = "Music Settings",
                                checked = imp.musicSettings,
                                testTag = "archive_import_music_settings",
                                onToggle = { c -> viewModel.updateImportSelection { it.copy(musicSettings = c) } },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = viewModel::clearImportPreview,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = viewModel::applyImport,
                                enabled = !uiState.isWorking && imp.hasAnySelected,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("archive_apply_import_button"),
                            ) {
                                Text("Apply Selected")
                            }
                        }
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        OutlinedTextField(
                            value = pasteJsonText,
                            onValueChange = { pasteJsonText = it },
                            label = { Text("Or paste config JSON") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("archive_paste_json_input"),
                        )
                        OutlinedButton(
                            onClick = { viewModel.inspectRawJson(pasteJsonText) },
                            enabled = pasteJsonText.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("archive_load_pasted_button"),
                        ) {
                            Text("Preview Pasted Config")
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ArchiveCheckRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onToggle(!checked) }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onToggle,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
