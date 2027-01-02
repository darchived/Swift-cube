package com.example.training.trainer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.ui.components.HairlinePanel
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TrainerOnboardingTourCard(
    workspace: TrainerWorkspaceUiState,
    appearance: CubeAppearanceConfig,
    cameraState: CameraState,
    onCameraChanged: (CameraState) -> Unit,
    onReplayDemo: () -> Unit,
    onBackStep: () -> Unit,
    onNextOrFinish: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = TrainerCatalog.onboardingSteps
    val idx = workspace.tourStepIndex.coerceIn(0, steps.lastIndex)
    val step = steps[idx]
    val isLast = idx == steps.lastIndex

    HairlinePanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trainer_onboarding_tour"),
    ) {
        Column(
            modifier = Modifier.padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            // Top bar: Tour badge + step counter (1/8..8/8) + Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    StatusTag(
                        label = "Tour ${idx + 1} / ${steps.size}",
                        active = true,
                        modifier = Modifier.testTag("trainer_tour_step_counter"),
                    )
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("trainer_tour_skip"),
                ) {
                    Text("Skip Tour")
                }
            }

            LinearProgressIndicator(
                progress = { (idx + 1).toFloat() / steps.size.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 660.dp
                val cubeBlock: @Composable (Modifier) -> Unit = { m ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = m,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (step.visualMode == TrainerCubeVisualMode.VIEW_2D && step.diagramMode != null) {
                                    LastLayerDiagram2D(
                                        cubeState = workspace.tourCubeState,
                                        appearance = appearance,
                                        mode = step.diagramMode,
                                        modifier = Modifier
                                            .padding(SwiftCubeSpacing.Md)
                                            .testTag("trainer_tour_2d_diagram"),
                                    )
                                } else {
                                    InteractiveCube3D(
                                        cubeState = workspace.tourCubeState,
                                        appearance = appearance,
                                        cameraState = cameraState,
                                        onCameraChanged = onCameraChanged,
                                        interactionMode = CubeInteractionMode.ORBIT,
                                        activeAnimation = workspace.activeAnimation,
                                        showFaceLabels = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(210.dp)
                                            .testTag("trainer_tour_3d_cube"),
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = step.demoMovesNotation,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onReplayDemo,
                                    modifier = Modifier
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("trainer_tour_replay_demo"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = "Replay demo turn",
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Animate")
                                }
                            }
                        }
                    }
                }

                val textBlock: @Composable (Modifier) -> Unit = { m ->
                    Column(
                        modifier = m,
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = step.headline,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = step.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    MaterialTheme.shapes.small,
                                )
                                .padding(SwiftCubeSpacing.Sm),
                        ) {
                            Text(
                                text = step.tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        cubeBlock(Modifier.weight(0.46f))
                        textBlock(Modifier.weight(0.54f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                        cubeBlock(Modifier.fillMaxWidth())
                        textBlock(Modifier.fillMaxWidth())
                    }
                }
            }

            // Navigation footer: Back | Next / Finish Tour
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                OutlinedButton(
                    onClick = onBackStep,
                    enabled = idx > 0,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("trainer_tour_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Back")
                }
                Button(
                    onClick = onNextOrFinish,
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("trainer_tour_next"),
                ) {
                    Text(if (isLast) "Finish Tour" else "Next Step")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isLast) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
