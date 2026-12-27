package com.example.methodbook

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.playground.CubeFocusKind
import com.example.playground.UnrelatedPiecesMode
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StageAWatchContent(
    lesson: LessonSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
) {
    val understand = remember(lesson.id) { LessonTeachingGuide.buildUnderstandCard(lesson) }
    val observe = remember(lesson.id) { LessonTeachingGuide.buildObserveReport(lesson) }
    val focusKind = remember(lesson.id) { LessonTeachingGuide.focusKindFor(lesson) }

    when (uiState.teachingSubStage) {
        TeachingSubStage.UNDERSTAND -> {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "1 · CORE IDEA & TARGET LOOK",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = lesson.difficultyLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        UnderstandRow("Goal", understand.goal)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("Key pieces to track", understand.keyPieces)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("Completed look", understand.completedLook)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            BeforeAfterMode.entries.filter { it != BeforeAfterMode.PLAYBACK }.forEach { mode ->
                                val selected = uiState.beforeAfterMode == mode
                                Surface(
                                    onClick = { viewModel.setBeforeAfterMode(mode) },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("lesson_understand_preview_${mode.name.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (mode == BeforeAfterMode.BEFORE) "3D Start State" else "3D Goal State",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Interactive Concept Spotter micro-task (replaces passive read-only sheet)
                val spotter = understand.spotterCheck
                HairlinePanel(modifier = Modifier.testTag("lesson_understand_spotter_card")) {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "INTERACTIVE PIECE & RULE CHECK",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (uiState.understandSpotterSubmitted &&
                                uiState.understandSpotterSelected == spotter.correctIndex
                            ) {
                                Text(
                                    text = "VERIFIED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            text = spotter.prompt,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        spotter.options.forEachIndexed { idx, optText ->
                            val isChosen = uiState.understandSpotterSelected == idx
                            val isRight = idx == spotter.correctIndex
                            val borderColor = when {
                                uiState.understandSpotterSubmitted && isChosen && isRight -> MaterialTheme.colorScheme.primary
                                uiState.understandSpotterSubmitted && isChosen && !isRight -> MaterialTheme.colorScheme.error
                                isChosen -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .border(1.dp, borderColor, MaterialTheme.shapes.small)
                                    .background(
                                        if (isChosen) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
                                        MaterialTheme.shapes.small,
                                    )
                                    .clickable { viewModel.selectUnderstandSpotterOption(idx) }
                                    .testTag("lesson_understand_spotter_opt_$idx")
                                    .padding(SwiftCubeSpacing.Md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Icon(
                                    imageVector = if (isChosen) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = optText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = viewModel::submitUnderstandSpotter,
                            enabled = uiState.understandSpotterSelected != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("lesson_understand_verify"),
                        ) {
                            Text("Verify Concept")
                        }
                        if (uiState.understandSpotterSubmitted) {
                            val ok = uiState.understandSpotterSelected == spotter.correctIndex
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = spotter.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (focusKind != CubeFocusKind.NONE) {
                    HairlinePanel {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SwiftCubeSpacing.Base),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "SPOTLIGHT PIECES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (uiState.unrelatedPiecesMode == UnrelatedPiecesMode.BLACK) {
                                        "Unrelated stickers are hidden so ONLY target pieces stand out."
                                    } else {
                                        "Dim unrelated stickers Black on the 3D cube to isolate target pieces."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            OutlinedButton(
                                onClick = viewModel::toggleUnrelatedPiecesMode,
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("lesson_understand_focus_toggle"),
                            ) {
                                Text(if (uiState.unrelatedPiecesMode == UnrelatedPiecesMode.BLACK) "Normal" else "Black")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    TextButton(
                        onClick = { viewModel.selectTeachingSubStage(TeachingSubStage.DEMONSTRATE) },
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("lesson_skip_to_demo"),
                    ) {
                        Text("Skip to Demo")
                    }
                    Button(
                        onClick = { viewModel.selectTeachingSubStage(TeachingSubStage.OBSERVE) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("lesson_to_observe"),
                    ) {
                        Text("Explore Live Cube")
                    }
                }
            }
        }

        TeachingSubStage.OBSERVE -> {
            val liveEval = uiState.observeEvaluation
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "2 · LIVE SANDBOX & STATE CHECK",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (observe.isStartingStateValid) "VALID STATE" else "INVALID",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (observe.isStartingStateValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                            )
                        }
                        Text(
                            text = observe.pedagogicalNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val checksToShow = liveEval?.subChecks ?: observe.checksAtStart
                        val statusText = liveEval?.statusLine ?: observe.statusLineAtStart
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (liveEval?.isSatisfied == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        checksToShow.forEach { (label, ok) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("Watch closely", observe.piecesToWatch)
                    }
                }

                // Interactive move sandbox right inside Observe so user tests faces live before Demo
                HairlinePanel(modifier = Modifier.testTag("lesson_observe_sandbox_card")) {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "TEST TURNS ON STARTING CUBE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = viewModel::resetObserveSandbox,
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("lesson_observe_reset"),
                            ) {
                                Text("Reset (${uiState.observeSandboxMoves.size})")
                            }
                        }
                        MovePadGrid(
                            tokens = lesson.guidedMovePadTokens.take(9),
                            enabled = true,
                            tagPrefix = "observe_move_",
                            onMove = viewModel::performObserveSandboxMove,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            BeforeAfterMode.entries.filter { it != BeforeAfterMode.PLAYBACK }.forEach { mode ->
                                val selected = uiState.beforeAfterMode == mode
                                Surface(
                                    onClick = { viewModel.setBeforeAfterMode(mode) },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("lesson_observe_${mode.name.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (mode == BeforeAfterMode.BEFORE) "Live Sandbox" else "Goal Preview",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.selectTeachingSubStage(TeachingSubStage.UNDERSTAND) },
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("lesson_back_to_understand"),
                    ) {
                        Text("Previous")
                    }
                    Button(
                        onClick = { viewModel.selectTeachingSubStage(TeachingSubStage.DEMONSTRATE) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("lesson_to_demo"),
                    ) {
                        Text("Step-by-Step Demo")
                    }
                }
            }
        }

        TeachingSubStage.DEMONSTRATE -> {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = "STEP-BY-STEP DEMO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = lesson.conceptSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Focus: ${lesson.highlightedPiecesNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Sequence: ${lesson.demoAlgorithm}",
                                style = MonoMetricStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${uiState.demoStepIndex} / ${uiState.demoMoves.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            BeforeAfterMode.entries.forEach { mode ->
                                val selected = uiState.beforeAfterMode == mode
                                Surface(
                                    onClick = { viewModel.setBeforeAfterMode(mode) },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("lesson_before_after_${mode.name.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.replayDemoFromStart(startPlaying = false) },
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("lesson_demo_replay"),
                            ) {
                                Icon(Icons.Outlined.Replay, contentDescription = "Replay", modifier = Modifier.size(18.dp))
                            }
                            OutlinedButton(
                                onClick = viewModel::stepDemoPrev,
                                enabled = uiState.demoStepIndex > 0,
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("lesson_demo_prev"),
                            ) {
                                Icon(Icons.Outlined.FastRewind, contentDescription = "Previous move", modifier = Modifier.size(18.dp))
                            }
                            Button(
                                onClick = viewModel::toggleDemoPlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("lesson_demo_play"),
                            ) {
                                Icon(
                                    imageVector = if (uiState.demoPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(if (uiState.demoPlaying) "Pause" else "Play")
                            }
                            OutlinedButton(
                                onClick = viewModel::stepDemoNext,
                                enabled = uiState.demoStepIndex < uiState.demoMoves.size,
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("lesson_demo_next"),
                            ) {
                                Icon(Icons.Outlined.FastForward, contentDescription = "Next move", modifier = Modifier.size(18.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Speed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            listOf(900 to "0.5×", 550 to "1×", 280 to "2×").forEach { (ms, label) ->
                                val active = uiState.demoSpeedMs == ms
                                Surface(
                                    onClick = { viewModel.setDemoSpeedMs(ms) },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .widthIn(min = 52.dp)
                                        .testTag("lesson_speed_$label"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        ) {
                            lesson.demoSteps.forEachIndexed { idx, step ->
                                val isCurrent = idx == uiState.demoStepIndex || (uiState.demoStepIndex == lesson.demoSteps.size && idx == lesson.demoSteps.lastIndex)
                                val isDone = idx < uiState.demoStepIndex
                                Surface(
                                    onClick = { viewModel.jumpDemoToStep(idx) },
                                    shape = MaterialTheme.shapes.small,
                                    color = when {
                                        isCurrent -> MaterialTheme.colorScheme.primary
                                        isDone -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        else -> MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .widthIn(min = 48.dp)
                                        .testTag("lesson_demo_chip_$idx"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(
                                            text = step.moveToken,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                uiState.activeDemoStep?.let { step ->
                    val currentIdx = uiState.demoStepIndex.coerceAtMost(lesson.demoSteps.lastIndex)
                    val nextMove = lesson.demoSteps.getOrNull(currentIdx + 1)?.moveToken
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            Text(
                                text = "STEP ${currentIdx + 1} OF ${lesson.demoSteps.size} · MOVE ${step.moveToken}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            UnderstandRow("Situation & Goal", step.purposeNote)
                            UnderstandRow("Move", "${step.moveToken} — watch the highlighted face turn on the 3D cube.")
                            UnderstandRow("What changed", step.piecesChangedNote)
                            UnderstandRow("Verify", step.observePrompt)
                            UnderstandRow(
                                "Next step",
                                if (nextMove != null) "Next move ${currentIdx + 2}: $nextMove" else "Demo complete. Switch to Guided above when you are ready to try.",
                            )
                        }
                    }
                }

                if (lesson.supplementaryVideoUrl != null) {
                    val uriHandler = LocalUriHandler.current
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        ) {
                            Text(
                                text = "OPTIONAL SUPPLEMENTARY VIDEO RESOURCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = lesson.supplementaryVideoTitle ?: "External video walkthrough",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri(lesson.supplementaryVideoUrl) } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("lesson_external_video_btn"),
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Open External Video Reference")
                            }
                        }
                    }
                }
            }
        }
    }
}
