package com.example.music

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.personalization.AppBackgroundType
import com.example.personalization.applyUiStyleBlend
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.roundToInt

@Composable
fun MusicPlayerScreen(
    uiState: MusicPlayerUiState,
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importAudio(uri)
        }
    }

    val activeTrack = uiState.activeTrack
    val volumePct = (uiState.settings.clampedVolume() * 100f).roundToInt()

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
                    .testTag("music_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Music Player",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Local MP3s · Independent in-app volume",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = { audioPicker.launch(arrayOf("audio/mpeg", "audio/*")) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("music_add_mp3_icon_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Upload MP3",
                    tint = MaterialTheme.colorScheme.primary,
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
            // Now Playing Card
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .applyUiStyleBlend(
                            config = themeCfg,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            maxCornerDp = 24f,
                        )
                        .padding(SwiftCubeSpacing.Lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Text(
                        text = activeTrack?.title ?: "No MP3 selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (activeTrack != null) {
                            "${formatTrackTime(uiState.positionMs)} / ${formatTrackTime(uiState.durationMs)}"
                        } else {
                            "Upload an MP3 to save & play locally"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (uiState.durationMs > 0) {
                        Slider(
                            value = uiState.positionMs.toFloat().coerceIn(0f, uiState.durationMs.toFloat()),
                            onValueChange = { viewModel.seekTo(it.roundToInt()) },
                            valueRange = 0f..uiState.durationMs.toFloat(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("music_seek_slider"),
                        )
                    }

                    // Playback controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = viewModel::toggleLoop,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_loop_button"),
                        ) {
                            Icon(
                                imageVector = if (uiState.settings.loopEnabled) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                contentDescription = "Toggle loop",
                                tint = if (uiState.settings.loopEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        IconButton(
                            onClick = viewModel::previousTrack,
                            enabled = uiState.settings.tracks.isNotEmpty(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_prev_button"),
                        ) {
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous track")
                        }
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(onClick = viewModel::togglePlayPause)
                                .testTag("music_play_pause_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (uiState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        IconButton(
                            onClick = viewModel::nextTrack,
                            enabled = uiState.settings.tracks.isNotEmpty(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_next_button"),
                        ) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "Next track")
                        }
                        Spacer(modifier = Modifier.width(48.dp))
                    }
                }
            }

            // Independent In-App Volume (− / + buttons + slider + %)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .applyUiStyleBlend(
                            config = themeCfg,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            maxCornerDp = 22f,
                        )
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "IN-APP VOLUME",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "$volumePct%",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("music_volume_percent"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.stepVolume(-MusicPlayerSettings.VOLUME_STEP) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_volume_minus_button"),
                        ) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Decrease app volume", modifier = Modifier.size(18.dp))
                        }
                        Slider(
                            value = uiState.settings.clampedVolume(),
                            onValueChange = viewModel::setVolume,
                            valueRange = 0f..1f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("music_volume_slider"),
                        )
                        OutlinedButton(
                            onClick = { viewModel.stepVolume(MusicPlayerSettings.VOLUME_STEP) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_volume_plus_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Increase app volume", modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = "Adjusts only music inside Swift Cube — your phone volume stays untouched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Library section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(
                        title = "Saved MP3 Library",
                        trailing = "${uiState.settings.tracks.size} tracks",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { audioPicker.launch(arrayOf("audio/mpeg", "audio/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("music_upload_mp3_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload MP3 from Device")
                }
            }

            if (uiState.settings.tracks.isEmpty()) {
                item {
                    Text(
                        text = "No MP3 files saved yet. Tap \"Upload MP3 from Device\" to store music locally — no storage permission needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                    )
                }
            } else {
                items(uiState.settings.tracks, key = { it.id }) { track ->
                    val isActive = track.id == activeTrack?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .applyUiStyleBlend(
                                config = themeCfg,
                                baseColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                maxCornerDp = 18f,
                            )
                            .clickable { viewModel.selectAndPlay(track) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("music_track_${track.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isActive && uiState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = "Play ${track.title}",
                            tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isActive) "Selected · Local file" else "Tap to play",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.deleteTrack(track.id) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_delete_${track.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete ${track.title}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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

private fun formatTrackTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}
