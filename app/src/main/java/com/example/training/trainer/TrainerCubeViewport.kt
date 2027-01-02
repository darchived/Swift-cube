package com.example.training.trainer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.personalization.AppBackgroundType
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeFocusKind
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.playground.StyledCubeDiagram2D
import com.example.playground.UnrelatedPiecesMode
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

enum class TrainerCubeVisualMode(val label: String) {
    VIEW_3D("3D"),
    VIEW_2D("2D"),
}

/**
 * Unified SWIFT CUBE Trainer 3D / 2D viewport.
 * - Honors [LocalAppThemeConfig] & wallpaper transparency via [HairlinePanel].
 * - Provides crisp 2D/3D switching.
 * - Shows 3D animated playback controls (`Replay`, `Reverse`, `Play/Pause`, `Forward`, tappable move chips)
 *   only when in 3D mode (`VIEW_3D`) and hides them cleanly in 2D mode (`VIEW_2D`).
 */
@Composable
fun TrainerCubeViewport(
    cubeState: CubeState,
    appearance: CubeAppearanceConfig,
    cameraState: CameraState,
    visualMode: TrainerCubeVisualMode,
    onSelectVisualMode: (TrainerCubeVisualMode) -> Unit,
    onCameraChanged: (CameraState) -> Unit,
    onResetCamera: () -> Unit,
    modifier: Modifier = Modifier,
    interactionMode: CubeInteractionMode = CubeInteractionMode.ORBIT,
    allowTurnMode: Boolean = false,
    onInteractionModeChange: ((CubeInteractionMode) -> Unit)? = null,
    onGestureMove: ((ParsedCubeMove) -> Unit)? = null,
    activeAnimation: ActiveTurnAnimation? = null,
    highlightedFace: CubeFace? = null,
    showFaceLabels: Boolean = true,
    onToggleFaceLabels: (() -> Unit)? = null,
    guideMove: ParsedCubeMove? = null,
    unrelatedPiecesMode: UnrelatedPiecesMode = UnrelatedPiecesMode.NORMAL,
    focusKind: CubeFocusKind = CubeFocusKind.NONE,
    lastLayerDiagramMode: LastLayerDiagramMode? = null,
    stepperMoves: List<ParsedCubeMove> = emptyList(),
    stepIndex: Int = 0,
    isPlaying: Boolean = false,
    onReplay: (() -> Unit)? = null,
    onReverse: (() -> Unit)? = null,
    onPlayPause: (() -> Unit)? = null,
    onForward: (() -> Unit)? = null,
    onJumpToStep: ((Int) -> Unit)? = null,
    height: Dp = 246.dp,
) {
    val themeCfg = LocalAppThemeConfig.current
    val hasWallpaper = themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT
    val canvasBg = if (hasWallpaper) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f)
    }

    HairlinePanel(modifier = modifier.fillMaxWidth()) {
        // Top viewport toolbar: 2D / 3D Switcher + Camera / Label actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 2D / 3D segmented pill switcher
            Row(
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrainerCubeVisualMode.entries.forEach { mode ->
                    val selected = visualMode == mode
                    val tag = if (mode == TrainerCubeVisualMode.VIEW_3D) "trainer_mode_3d" else "trainer_mode_2d"
                    Surface(
                        onClick = { onSelectVisualMode(mode) },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag(tag),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (mode == TrainerCubeVisualMode.VIEW_3D) {
                                    Icons.Outlined.ViewInAr
                                } else {
                                    Icons.Outlined.GridView
                                },
                                contentDescription = "${mode.label} view",
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                if (allowTurnMode && visualMode == TrainerCubeVisualMode.VIEW_3D && onInteractionModeChange != null) {
                    val isTurn = interactionMode == CubeInteractionMode.TURN
                    Surface(
                        onClick = {
                            onInteractionModeChange(
                                if (isTurn) CubeInteractionMode.ORBIT else CubeInteractionMode.TURN,
                            )
                        },
                        shape = MaterialTheme.shapes.small,
                        color = if (isTurn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("trainer_orbit_turn_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (isTurn) Icons.Outlined.TouchApp else Icons.Outlined.Visibility,
                                contentDescription = if (isTurn) "Swipe turns enabled" else "Orbit camera enabled",
                                tint = if (isTurn) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = interactionMode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isTurn) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (visualMode == TrainerCubeVisualMode.VIEW_3D) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleFaceLabels != null) {
                        IconButton(
                            onClick = onToggleFaceLabels,
                            modifier = Modifier.testTag("trainer_toggle_face_labels"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Label,
                                contentDescription = if (showFaceLabels) "Hide face labels" else "Show face labels",
                                tint = if (showFaceLabels) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onResetCamera,
                        modifier = Modifier.testTag("trainer_reset_camera_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "Reset 3D camera",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Cube Canvas area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .background(canvasBg),
            contentAlignment = Alignment.Center,
        ) {
            if (visualMode == TrainerCubeVisualMode.VIEW_2D) {
                if (lastLayerDiagramMode != null) {
                    LastLayerDiagram2D(
                        cubeState = cubeState,
                        appearance = appearance,
                        mode = lastLayerDiagramMode,
                        modifier = Modifier
                            .padding(SwiftCubeSpacing.Md)
                            .testTag("trainer_cube_2d_view"),
                    )
                } else {
                    StyledCubeDiagram2D(
                        cubeState = cubeState,
                        appearance = appearance,
                        highlightedFace = highlightedFace,
                        unrelatedPiecesMode = unrelatedPiecesMode,
                        focusKind = focusKind,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(SwiftCubeSpacing.Md)
                            .testTag("trainer_cube_2d_view"),
                    )
                }
            } else {
                InteractiveCube3D(
                    cubeState = cubeState,
                    appearance = appearance,
                    cameraState = cameraState,
                    onCameraChanged = onCameraChanged,
                    interactionMode = if (allowTurnMode) interactionMode else CubeInteractionMode.ORBIT,
                    activeAnimation = activeAnimation,
                    highlightedFace = highlightedFace,
                    showFaceLabels = showFaceLabels,
                    guideMove = guideMove,
                    unrelatedPiecesMode = unrelatedPiecesMode,
                    focusKind = focusKind,
                    onGestureMove = if (allowTurnMode) onGestureMove else null,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("trainer_cube_3d_view"),
                )
            }
        }

        // 3D Playback Stepper Controls — explicitly hidden when visualMode == VIEW_2D
        if (visualMode == TrainerCubeVisualMode.VIEW_3D && stepperMoves.isNotEmpty() && onForward != null && onReverse != null && onReplay != null && onPlayPause != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (stepIndex == 0) "Ready · ${stepperMoves.size} moves" else "Step $stepIndex / ${stepperMoves.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (stepIndex < stepperMoves.size) {
                        Text(
                            text = "Next: ${stepperMoves[stepIndex].canonicalToken}",
                            style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Text(
                            text = "Complete",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Tappable move chips highlighting current move
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    stepperMoves.forEachIndexed { idx, move ->
                        val isDone = idx < stepIndex
                        val isCurrentNext = idx == stepIndex
                        Surface(
                            onClick = { onJumpToStep?.invoke(idx + 1) },
                            shape = MaterialTheme.shapes.small,
                            color = when {
                                isCurrentNext -> MaterialTheme.colorScheme.primary
                                isDone -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isCurrentNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("trainer_step_chip_$idx"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = move.canonicalToken,
                                    style = MonoCodeStyle,
                                    color = when {
                                        isCurrentNext -> MaterialTheme.colorScheme.onPrimary
                                        isDone -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }

                // Transport buttons: Replay | Reverse | Play/Pause | Forward
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trainer_3d_playback_controls"),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onReplay,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("trainer_stepper_replay"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Replay,
                            contentDescription = "Replay from start",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = onReverse,
                        enabled = stepIndex > 0,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("trainer_stepper_reverse"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Reverse one move",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Back", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("trainer_stepper_play_pause"),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) "Pause animation" else "Play animation",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isPlaying) "Pause" else "Play", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onForward,
                        enabled = stepIndex < stepperMoves.size,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("trainer_stepper_forward"),
                    ) {
                        Text("Next", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Step forward one move",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
