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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
                        Text(
                            text = "STAGE 1 OF 6 · UNDERSTAND",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        UnderstandRow("What it is", understand.whatItIs)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("Why it matters", understand.whyItMatters)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("Goal", understand.goal)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("Key pieces", understand.keyPieces)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("How to spot them", understand.howToSpotThem)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        UnderstandRow("Completed look", understand.completedLook)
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
                                    text = "FOCUS VIEW TIP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (uiState.unrelatedPiecesMode == UnrelatedPiecesMode.BLACK) {
                                        "Unrelated stickers are dimmed black so target pieces stand out."
                                    } else {
                                        "Try setting 'Other cube pieces' to Black to spotlight this step."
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
                        Text("Next: Observe Cube")
                    }
                }
            }
        }
        TeachingSubStage.OBSERVE -> {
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
                                text = "STAGE 2 OF 6 · OBSERVE STARTING CUBE",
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
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Setup: ${observe.startingNotation}",
                            style = MonoMetricStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "What must change (${observe.statusLineAtStart}):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        observe.checksAtStart.forEach { (label, ok) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        UnderstandRow("Target look", observe.targetDescription)
                        UnderstandRow("Watch closely", observe.piecesToWatch)
                    }
                }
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
                                    text = if (mode == BeforeAfterMode.BEFORE) "Starting State" else "Goal Preview",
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
                        Text("Next: Step-by-Step Demo")
                    }
                }
            }
        }
        TeachingSubStage.DEMONSTRATE -> {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Concept overview
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "STAGE 3 OF 6 · DEMONSTRATE STEP BY STEP",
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

        // Before / After toggle & playback speed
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

                // Transport buttons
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

                // Speed chips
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

                // Selectable move strip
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

        // Structured step breakdown: Situation -> Goal -> Move -> What Changed -> Verify -> Next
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
                        if (nextMove != null) "Proceed to step ${currentIdx + 2}: $nextMove" else "Demo complete — continue to Guided Practice (Stage 4).",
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
                    Text(
                        text = "Supplementary external reference only — complete Stages B, C, and D below to prove independent mastery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        Button(
            onClick = { viewModel.selectLessonStage(LessonStage.STAGE_B_GUIDED) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("lesson_proceed_stage_b"),
        ) {
            Text("Continue to Guided Practice (Stage 4)")
        }
    }
        }
    }
}

@Composable
private fun UnderstandRow(label: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StageBGuidedContent(
    lesson: LessonSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
) {
    val total = uiState.demoMoves.size.coerceAtLeast(1)
    val progress = uiState.guidedMoveIndex.toFloat() / total.toFloat()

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
                        text = "GUIDED EXECUTION (${uiState.guidedMoveIndex}/$total)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Mistakes: ${uiState.guidedMistakeCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = uiState.guidedFeedback ?: "Perform each move in order on the cube below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (uiState.guidedLastWasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    if (uiState.guidedWrongMovePendingUndo != null) {
                        Button(
                            onClick = viewModel::undoGuidedMistake,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("lesson_guided_undo_mistake"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Undo Mistake")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::toggleGuidedHint,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("lesson_guided_hint_btn"),
                    ) {
                        Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(if (uiState.guidedHintVisible) "Hide Hint" else "Optional Hint")
                    }
                    OutlinedButton(
                        onClick = { viewModel.selectTeachingSubStage(TeachingSubStage.DEMONSTRATE) },
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("lesson_guided_replay_demo"),
                    ) {
                        Text("Demo")
                    }
                    IconButton(
                        onClick = viewModel::resetGuidedPractice,
                        modifier = Modifier.testTag("lesson_guided_reset"),
                    ) {
                        Icon(Icons.Outlined.Replay, contentDescription = "Reset guided practice")
                    }
                }

                if (uiState.guidedHintVisible && !uiState.guidedCompletedThisRun) {
                    val expected = uiState.demoMoves.getOrNull(uiState.guidedMoveIndex)
                    val step = lesson.demoSteps.getOrNull(uiState.guidedMoveIndex)
                    if (expected != null) {
                        Text(
                            text = "Hint: Turn ${expected.raw} — ${step?.purposeNote ?: expected.explain()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Physical cube control pad (also works via 3D Turn gesture mode!)
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "CUBE CONTROLS (OR SWITCH VIEWPORT TO TURN MODE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MovePadGrid(
                    tokens = lesson.guidedMovePadTokens,
                    enabled = !uiState.guidedCompletedThisRun,
                    tagPrefix = "guided_move_",
                    onMove = viewModel::performGuidedMove,
                )
            }
        }

        if (uiState.guidedCompletedThisRun) {
            Button(
                onClick = { viewModel.selectLessonStage(LessonStage.STAGE_C_CHALLENGE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("lesson_proceed_stage_c"),
            ) {
                Text("Proceed to Independent Challenge (Stage 5)")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StageCChallengeContent(
    lesson: LessonSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
) {
    val variant = uiState.activeChallengeVariant ?: return
    val eval = uiState.challengeEvaluation
    val solvedVariants = uiState.activeLessonRecord?.solvedVariantIds.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Variant switcher so learners prove repeatability across varied cube states
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            lesson.challengeVariants.forEachIndexed { idx, v ->
                val selected = idx == uiState.challengeVariantIndex
                val cleared = v.variantId in solvedVariants
                Surface(
                    onClick = { viewModel.selectChallengeVariant(idx) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("challenge_variant_$idx"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (cleared) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = "Solved variant",
                                modifier = Modifier.size(14.dp),
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.size(4.dp))
                        }
                        Text(
                            text = "Variant ${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Challenge objective card — ZERO demonstration or answer algorithm shown!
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
                        text = variant.title.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Moves: ${uiState.challengeMoveCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = variant.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Live mathematical state evaluation
                if (eval != null) {
                    Text(
                        text = eval.statusLine,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    eval.subChecks.forEach { (label, ok) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Controls: Undo, Reset, Progressive Hint (never gives move answer!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedButton(
                        onClick = viewModel::undoChallengeMove,
                        enabled = uiState.challengeUndoStack.isNotEmpty() && !uiState.challengeCompletedThisRun,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("challenge_undo_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Undo")
                    }
                    OutlinedButton(
                        onClick = viewModel::resetChallengeVariant,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("challenge_reset_btn"),
                    ) {
                        Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Reset")
                    }
                    OutlinedButton(
                        onClick = viewModel::requestChallengeHint,
                        enabled = uiState.challengeHintTier < variant.progressiveHints.size && !uiState.challengeCompletedThisRun,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("challenge_hint_btn"),
                    ) {
                        Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Hint (${uiState.challengeHintTier}/${variant.progressiveHints.size})")
                    }
                }

                if (uiState.challengeHintTier > 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                            .padding(SwiftCubeSpacing.Md),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val hints = LessonTeachingGuide.effectiveProgressiveHints(variant)
                        hints.take(uiState.challengeHintTier).forEachIndexed { i, hint ->
                            Text(
                                text = "Hint ${i + 1}: $hint",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Full outer / layer move controls
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "INDEPENDENT CONTROLS (DEMO HIDDEN)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val fullTokens = if (lesson.cubeSize == 2) {
                    listOf("R", "R'", "R2", "U", "U'", "U2", "F", "F'", "F2", "L", "L'", "B2", "D", "D'")
                } else {
                    listOf(
                        "R", "R'", "R2", "U", "U'", "U2",
                        "F", "F'", "F2", "L", "L'", "L2",
                        "D", "D'", "D2", "B", "B'", "B2",
                        "M", "M'", "M2",
                    )
                }
                MovePadGrid(
                    tokens = fullTokens,
                    enabled = !uiState.challengeCompletedThisRun,
                    tagPrefix = "challenge_move_",
                    onMove = viewModel::performChallengeMove,
                )
            }
        }

        if (uiState.challengeCompletedThisRun) {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "Challenge solved independently in ${uiState.challengeMoveCount} move(s)!",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (lesson.challengeVariants.size > 1) {
                        val nextIdx = (uiState.challengeVariantIndex + 1) % lesson.challengeVariants.size
                        OutlinedButton(
                            onClick = { viewModel.selectChallengeVariant(nextIdx) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("challenge_next_variant_btn"),
                        ) {
                            Text("Test Another Variant (${solvedVariants.size}/${lesson.challengeVariants.size} solved)")
                        }
                    }
                    Button(
                        onClick = { viewModel.selectLessonStage(LessonStage.STAGE_D_CHECK) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("lesson_proceed_stage_d"),
                    ) {
                        Text("Proceed to Understanding Check (Stage 6)")
                    }
                }
            }
        }
    }
}

@Composable
internal fun StageDCheckContent(
    lesson: LessonSpec,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    onOpenAssistant: () -> Unit,
) {
    val record = uiState.activeLessonRecord
    val mastery = record?.computeMasteryStatus() ?: MasteryStatus.NOT_STARTED

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Mastery evidence transparency panel (no fake mastery!)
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
                        text = "STATUS: ${mastery.label.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = { viewModel.flagLessonForReview(lesson.id) }) {
                        Text("Flag Review")
                    }
                }
                Text(
                    text = mastery.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val evidence = record?.masteryEvidenceChecklist() ?: LessonProgressRecord(lesson.id).masteryEvidenceChecklist()
                evidence.forEach { (label, met) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Icon(
                            imageVector = if (met) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Understanding check questions
        lesson.understandingQuestions.forEachIndexed { qIdx, q ->
            val selectedOpt = uiState.quizSelections[q.id]
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "QUESTION ${qIdx + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = q.prompt,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    q.options.forEachIndexed { optIdx, optText ->
                        val isChosen = selectedOpt == optIdx
                        val isRight = optIdx == q.correctOptionIndex
                        val borderColor = when {
                            uiState.quizSubmitted && isChosen && isRight -> MaterialTheme.colorScheme.primary
                            uiState.quizSubmitted && isChosen && !isRight -> MaterialTheme.colorScheme.error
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
                                .clickable { viewModel.selectQuizAnswer(q.id, optIdx) }
                                .testTag("quiz_${q.id}_opt_$optIdx")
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

                    if (uiState.quizSubmitted) {
                        val gotRight = selectedOpt == q.correctOptionIndex
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (gotRight) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (gotRight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = q.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        val allAnswered = lesson.understandingQuestions.all { uiState.quizSelections.containsKey(it.id) }
        Button(
            onClick = viewModel::submitUnderstandingCheck,
            enabled = allAnswered,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("quiz_submit_button"),
        ) {
            Text(if (uiState.quizSubmitted) "Re-evaluate Understanding (${uiState.quizScore}/${uiState.quizTotal})" else "Check Understanding")
        }

        OutlinedButton(
            onClick = onOpenAssistant,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("lesson_ask_coach"),
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Discuss Concept with SWIFT Coach (Offline)")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MovePadGrid(
    tokens: List<String>,
    enabled: Boolean,
    tagPrefix: String,
    onMove: (String) -> Unit,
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
                color = if (enabled) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .widthIn(min = 48.dp)
                    .testTag("$tagPrefix$token"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(
                        text = token,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
