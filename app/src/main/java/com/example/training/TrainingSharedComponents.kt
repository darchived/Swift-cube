package com.example.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.playground.StyledCubeDiagram2D
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun TrainingCubeViewport(
    cubeState: CubeState,
    appearance: CubeAppearanceConfig,
    cameraState: CameraState,
    interactionMode: CubeInteractionMode,
    show2DNet: Boolean,
    allowTurnMode: Boolean,
    activeAnimation: ActiveTurnAnimation?,
    onCameraChanged: (CameraState) -> Unit,
    onResetCamera: () -> Unit,
    onInteractionModeChange: (CubeInteractionMode) -> Unit,
    onToggle2DNet: () -> Unit,
    onGestureMove: ((ParsedCubeMove) -> Unit)? = null,
    showFaceLabels: Boolean = false,
    guideMove: ParsedCubeMove? = null,
    onToggleFaceLabels: (() -> Unit)? = null,
    height: Dp = 230.dp,
    modifier: Modifier = Modifier,
) {
    val effectiveMode = if (allowTurnMode) interactionMode else CubeInteractionMode.ORBIT

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                if (show2DNet) {
                    StyledCubeDiagram2D(
                        cubeState = cubeState,
                        appearance = appearance,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(SwiftCubeSpacing.Md)
                            .testTag("training_cube_2d"),
                    )
                } else {
                    InteractiveCube3D(
                        cubeState = cubeState,
                        appearance = appearance,
                        cameraState = cameraState,
                        onCameraChanged = onCameraChanged,
                        interactionMode = effectiveMode,
                        activeAnimation = activeAnimation,
                        showFaceLabels = showFaceLabels,
                        guideMove = guideMove,
                        onGestureMove = if (allowTurnMode) onGestureMove else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("training_cube_3d"),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (allowTurnMode) {
                        CubeInteractionMode.entries.forEach { mode ->
                            val selected = effectiveMode == mode
                            Surface(
                                onClick = { onInteractionModeChange(mode) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("training_mode_${mode.name.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (mode == CubeInteractionMode.ORBIT) {
                                            Icons.Outlined.Visibility
                                        } else {
                                            Icons.Outlined.TouchApp
                                        },
                                        contentDescription = mode.label,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Drag to inspect all sides",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleFaceLabels != null && !show2DNet) {
                        IconButton(
                            onClick = onToggleFaceLabels,
                            modifier = Modifier.testTag("training_toggle_face_labels"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Label,
                                contentDescription = if (showFaceLabels) "Hide U/F/R/L/B/D labels" else "Show U/F/R/L/B/D labels",
                                tint = if (showFaceLabels) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggle2DNet,
                        modifier = Modifier.testTag("training_toggle_2d_button"),
                    ) {
                        Icon(
                            imageVector = if (show2DNet) Icons.Outlined.ViewInAr else Icons.Outlined.GridView,
                            contentDescription = if (show2DNet) "Show 3D cube" else "Show 2D net",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onResetCamera,
                        modifier = Modifier.testTag("training_reset_camera_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "Reset camera",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrainingMovePad(
    tokens: List<String>,
    enabled: Boolean,
    canUndo: Boolean,
    onMove: (String) -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            tokens.forEach { token ->
                Surface(
                    onClick = { if (enabled) onMove(token) },
                    enabled = enabled,
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("training_move_$token"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = token,
                            style = MonoMetricStyle,
                            color = if (enabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            OutlinedButton(
                onClick = onUndo,
                enabled = enabled && canUndo,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("training_undo_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Undo,
                    contentDescription = "Undo move",
                    modifier = Modifier.size(18.dp),
                )
                Text(" Undo", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("training_reset_attempt_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = "Reset attempt",
                    modifier = Modifier.size(18.dp),
                )
                Text(" Reset", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrainingModeSelectorRow(
    selectedMode: DrillInteractionMode,
    onSelectMode: (DrillInteractionMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
    ) {
        DrillInteractionMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            Surface(
                onClick = { onSelectMode(mode) },
                shape = MaterialTheme.shapes.small,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("training_drill_mode_${mode.name.lowercase()}"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
internal fun KpiStatTile(
    label: String,
    value: String,
    sublabel: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .padding(SwiftCubeSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoMetricStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!sublabel.isNullOrBlank()) {
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
