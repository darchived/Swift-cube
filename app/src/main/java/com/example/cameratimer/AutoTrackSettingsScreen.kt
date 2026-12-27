package com.example.cameratimer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.personalization.AppBackgroundType
import com.example.personalization.AppThemeConfig
import com.example.personalization.AutoTrackCubeStyle
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.personalization.BuiltInWallpaperLayer
import com.example.personalization.PreviewPositionPreset
import com.example.personalization.WallpaperId
import com.example.timer.model.AutoTrackCameraLens
import com.example.timer.model.TimerBehaviorSettings
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing

/**
 * Dedicated top-level Auto Track (AR Camera Solve) configuration screen.
 * Connects Timer behavior, optical camera calibration, full-screen backdrop/wallpaper styling,
 * 3D cube layout, and HUD options directly to [CameraTimerScreen].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoTrackSettingsScreen(
    timerSettings: TimerBehaviorSettings,
    themeConfig: AppThemeConfig,
    isCalibrationCustom: Boolean = false,
    onUpdateTimerSettings: ((TimerBehaviorSettings) -> TimerBehaviorSettings) -> Unit,
    onUpdateThemeConfig: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
    onPickWallpaperPhoto: (Uri) -> Unit = {},
    onClearWallpaperPhoto: () -> Unit = {},
    onResetOpticalCalibration: () -> Unit = {},
    onLaunchAutoTrack: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickWallpaperPhoto(uri)
            onUpdateThemeConfig { it.copy(arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = SwiftCubeSpacing.MaxContentWidth),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auto_track_settings_back"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto Track Settings", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Optical cube tracking, inspection voice cue & HUD backdrop",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xl),
            ) {
                // 1. Core Auto Track behavior
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Tracking & WCA Inspection")
                    HairlinePanel {
                        AutoTrackSwitchRow(
                            title = "Auto Track (AR Timer)",
                            subtitle = "Enable camera-driven move detection, auto-start on first turn, and auto-stop on solved cube.",
                            checked = timerSettings.arTimerEnabled,
                            testTag = "auto_track_settings_enabled_switch",
                            onCheckedChange = { checked ->
                                onUpdateTimerSettings { it.copy(arTimerEnabled = checked) }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AutoTrackSwitchRow(
                            title = "8-second inspection voice cue",
                            subtitle = "Speaks \"8 seconds left\" once at 8 seconds remaining via Android Text-to-Speech.",
                            checked = timerSettings.arInspectionVoiceAlert,
                            testTag = "auto_track_settings_voice_switch",
                            onCheckedChange = { checked ->
                                onUpdateTimerSettings { it.copy(arInspectionVoiceAlert = checked) }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AutoTrackSwitchRow(
                            title = "Scramble verification before inspection",
                            subtitle = "Checks front-face sticker alignment against the WCA scramble or lets you confirm manually.",
                            checked = timerSettings.arScrambleVerificationRequired,
                            testTag = "auto_track_settings_verify_switch",
                            onCheckedChange = { checked ->
                                onUpdateTimerSettings { it.copy(arScrambleVerificationRequired = checked) }
                            },
                        )
                    }
                }

                // 2. Backdrop & Wallpaper for Landscape/Portrait HUD
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "HUD Backdrop & Wallpaper")
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Text("Environment backdrop", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                AutoTrackEnvironmentMode.entries.forEach { mode ->
                                    AutoTrackChip(
                                        label = mode.label,
                                        selected = themeConfig.arEnvironmentMode == mode,
                                        testTag = "auto_track_env_${mode.storageKey}",
                                        onClick = { onUpdateThemeConfig { it.copy(arEnvironmentMode = mode) } },
                                    )
                                }
                            }
                            Text(
                                text = "Wallpaper Frame renders your selected dark or custom photo wallpaper full-screen behind the timer and 3D cube while CameraX keeps tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("Quick HUD wallpaper", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                WallpaperId.entries.take(6).forEach { wp ->
                                    val selected = !themeConfig.isUsingCustomWallpaper && themeConfig.resolvedWallpaper == wp
                                    Column(
                                        modifier = Modifier
                                            .width(92.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable {
                                                onUpdateThemeConfig {
                                                    it.copy(
                                                        selectedWallpaperId = wp.storageKey,
                                                        backgroundType = AppBackgroundType.THEME_DEFAULT,
                                                        useDefaultPalette = true,
                                                        arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
                                                    )
                                                }
                                            }
                                            .testTag("auto_track_wp_${wp.storageKey}"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .clip(MaterialTheme.shapes.small)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = MaterialTheme.shapes.small,
                                                ),
                                        ) {
                                            BuiltInWallpaperLayer(wallpaperId = wp)
                                            if (selected) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = CircleShape,
                                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.Check,
                                                        contentDescription = "Selected",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = wp.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("auto_track_pick_wallpaper_btn"),
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (themeConfig.isUsingCustomWallpaper) "Change Photo" else "Pick Photo")
                                }
                                if (themeConfig.isUsingCustomWallpaper) {
                                    OutlinedButton(
                                        onClick = onClearWallpaperPhoto,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auto_track_clear_wallpaper_btn"),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear photo", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = onOpenPersonalization,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("auto_track_open_personalization_btn"),
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Full Personalization Center")
                            }
                        }
                    }
                }

                // 3. 3D Cube & 2D Corner Preview Layout
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "3D Cube & Corner Net")
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Text("3D cube size", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                listOf("Compact" to 0.8f, "Standard" to 1.0f, "Large" to 1.25f).forEach { (label, scale) ->
                                    AutoTrackChip(
                                        label = label,
                                        selected = kotlin.math.abs(themeConfig.arCubeScale - scale) < 0.05f,
                                        testTag = "auto_track_cube_size_${label.lowercase()}",
                                        onClick = { onUpdateThemeConfig { it.copy(arCubeScale = scale) } },
                                    )
                                }
                            }
                            Text("3D cube style", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                AutoTrackCubeStyle.entries.forEach { style ->
                                    AutoTrackChip(
                                        label = style.label,
                                        selected = themeConfig.arRenderingStyle == style,
                                        testTag = "auto_track_cube_style_${style.storageKey}",
                                        onClick = { onUpdateThemeConfig { it.copy(arRenderingStyle = style) } },
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Show 2D unfolded net", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Compact 2D diagram synced to the live tracked state.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = themeConfig.scramblePreviewEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateThemeConfig { it.copy(scramblePreviewEnabled = enabled) }
                                    },
                                    modifier = Modifier.testTag("auto_track_2d_net_switch"),
                                )
                            }
                            if (themeConfig.scramblePreviewEnabled) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                    PreviewPositionPreset.entries.forEach { pos ->
                                        AutoTrackChip(
                                            label = "2D Net: ${pos.label}",
                                            selected = themeConfig.scramblePreviewPosition == pos,
                                            testTag = "auto_track_2d_pos_${pos.storageKey}",
                                            onClick = { onUpdateThemeConfig { it.copy(scramblePreviewPosition = pos) } },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Camera Lens, Distance Guide & Optical Calibration
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Camera Lens, Desk Setup & Calibration")
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Text("Tracking camera source", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                AutoTrackCameraLens.entries.forEach { lens ->
                                    AutoTrackChip(
                                        label = lens.label,
                                        selected = timerSettings.arCameraLens == lens,
                                        testTag = "auto_track_lens_${lens.storageKey}",
                                        onClick = { onUpdateTimerSettings { it.copy(arCameraLens = lens) } },
                                    )
                                }
                            }
                            Text(
                                text = "Recommended Desk Setup: Place phone in Landscape ~35–45 cm (14–18 in) in front of you tilted ~25°. Front Camera gives the widest desk view for hands and cube; External USB Webcam falls back automatically if unplugged.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = if (hasCameraPermission) {
                                    "Camera permission active. Optical white-balance & glare filtering adapt automatically; reset if lighting shifts noticeably."
                                } else {
                                    "Grant camera permission so Auto Track can detect your physical turns locally with zero saved video."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                if (!hasCameraPermission) {
                                    OutlinedButton(
                                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("auto_track_grant_camera_btn"),
                                    ) {
                                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Allow Camera")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                        data = Uri.fromParts("package", context.packageName, null)
                                                    },
                                                )
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("System Settings")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onResetOpticalCalibration,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("auto_track_reset_calibration_btn"),
                                    ) {
                                        Text(if (isCalibrationCustom) "Reset Lighting Calibration" else "Lighting Calibration Ready")
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (!timerSettings.arTimerEnabled) {
                            onUpdateTimerSettings { it.copy(arTimerEnabled = true) }
                        }
                        onLaunchAutoTrack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("auto_track_launch_btn"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Launch Auto Track HUD")
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
            }
        }
    }
}

@Composable
private fun AutoTrackSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun AutoTrackChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
