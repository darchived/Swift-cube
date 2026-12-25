package com.example.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun TrainingDashboardTab(
    uiState: TrainingUiState,
    timerPrecision: TimePrecision,
    onOpenTab: (TrainingTab) -> Unit,
    onOpenRecommendation: (TrainingRecommendation) -> Unit,
    onSaveGoals: (daily: Int, weekly: Int, crossTarget: Int, inspLimit: Int) -> Unit,
    onOpenMethodBook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val analytics = uiState.analytics
    val goals = uiState.progress.goals
    var showGoalsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Lg),
    ) {
        // 1. Today's Training & Goals
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(
                    title = "Today's Training & Goals",
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { showGoalsDialog = true },
                    modifier = Modifier.testTag("training_edit_goals_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit training goals",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    GoalProgressRow(
                        label = "Daily drills (${analytics.todaySessions} / ${goals.dailySessionTarget})",
                        progress = (analytics.todaySessions.toFloat() / goals.dailySessionTarget).coerceIn(0f, 1f),
                    )
                    GoalProgressRow(
                        label = "Weekly drills (${analytics.weekSessions} / ${goals.weeklySessionTarget})",
                        progress = (analytics.weekSessions.toFloat() / goals.weeklySessionTarget).coerceIn(0f, 1f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Cross target: <= ${goals.crossMoveTarget} HTM · Inspection limit: ${goals.inspectionSecondsLimit}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StatusTag(label = analytics.adaptiveTier.label, active = true)
                    }
                }
            }
        }

        // 2. Real Timer & Training Personal Bests
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(
                title = "Personal Bests & Timer Sync",
                trailing = if (analytics.timerSolveCount > 0) "${analytics.timerSolveCount} 3×3 solves" else "No 3×3 timer solves",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                KpiStatTile(
                    label = "Best Single",
                    value = analytics.timerBestSingleMs?.let { TimeFormatter.format(it, timerPrecision) } ?: "—",
                    sublabel = "Timer Room DB",
                    modifier = Modifier.weight(1f),
                )
                KpiStatTile(
                    label = "Ao5",
                    value = analytics.timerAo5Ms?.let { TimeFormatter.format(it, timerPrecision) } ?: "—",
                    sublabel = if (analytics.timerSolveCount >= 5) "Trimmed avg" else "Need 5 solves",
                    modifier = Modifier.weight(1f),
                )
                KpiStatTile(
                    label = "Ao12",
                    value = analytics.timerAo12Ms?.let { TimeFormatter.format(it, timerPrecision) } ?: "—",
                    sublabel = if (analytics.timerSolveCount >= 12) "Trimmed avg" else "Need 12 solves",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                KpiStatTile(
                    label = "Avg Solve",
                    value = analytics.timerMeanMs?.let { TimeFormatter.format(it, timerPrecision) } ?: "—",
                    sublabel = "Session mean",
                    modifier = Modifier.weight(1f),
                )
                KpiStatTile(
                    label = "Consistency",
                    value = analytics.timerConsistencyPct?.let { "$it%" } ?: "—",
                    sublabel = analytics.timerStdDevMs?.let { "±${TrainingViewModel.formatMs(it)} SD" } ?: "Need 3+ solves",
                    modifier = Modifier.weight(1f),
                )
                KpiStatTile(
                    label = "Best Cross",
                    value = analytics.bestCrossMoves?.let { "$it HTM" } ?: "—",
                    sublabel = analytics.bestExecutionMs?.let { "Exec ${TrainingViewModel.formatMs(it)}" } ?: "No drills yet",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3. Quick Launch Trainers
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Interactive Trainers")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                QuickTrainerButton("Cross Trainer", "training_quick_cross", { onOpenTab(TrainingTab.CROSS) }, Modifier.weight(1f))
                QuickTrainerButton("F2L Trainer", "training_quick_f2l", { onOpenTab(TrainingTab.F2L) }, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                QuickTrainerButton("OLL / PLL", "training_quick_oll_pll", { onOpenTab(TrainingTab.OLL_PLL) }, Modifier.weight(1f))
                QuickTrainerButton("Alg Execution", "training_quick_execution", { onOpenTab(TrainingTab.EXECUTION) }, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                QuickTrainerButton("Inspection Lab", "training_quick_inspection", { onOpenTab(TrainingTab.INSPECTION) }, Modifier.weight(1f))
                QuickTrainerButton("Method Book", "training_quick_method_book", onOpenMethodBook, Modifier.weight(1f))
            }
        }

        // 4. Areas Needing Improvement (Strictly real evidence)
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Areas Needing Improvement")
            HairlinePanel {
                if (analytics.weakAreas.isEmpty()) {
                    Text(
                        text = if (analytics.totalSessions == 0 && analytics.timerSolveCount == 0) {
                            "No performance gaps detected yet because no training drills or 3×3 timer solves are recorded. Complete drills below to generate real diagnostics."
                        } else {
                            "No major weak areas flagged right now across your recorded drills and solves."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    )
                } else {
                    analytics.weakAreas.forEachIndexed { idx, weak ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = weak.area,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = weak.evidence,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (idx < analytics.weakAreas.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        // 5. Personalized Recommendations
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Recommended Exercises")
            analytics.recommendations.forEach { rec ->
                Surface(
                    onClick = { onOpenRecommendation(rec) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("training_rec_${rec.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rec.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            StatusTag(label = rec.difficultyBadge, active = false)
                        }
                        Text(
                            text = rec.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 6. Recent Training History
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Training History", trailing = "${uiState.progress.records.size} total")
            HairlinePanel {
                val recent = uiState.progress.records.take(10)
                if (recent.isEmpty()) {
                    EmptyStateBlock(
                        icon = Icons.Outlined.Schedule,
                        title = "No training drills recorded yet",
                        body = "Complete a Cross, F2L, OLL/PLL, Execution, or Inspection drill to log real training history.",
                    )
                } else {
                    recent.forEachIndexed { idx, rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = rec.detail.ifBlank { rec.category.label },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = rec.accuracyPct?.let { "$it%" } ?: if (rec.passed) "Pass" else "Retry",
                                style = MonoMetricStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (idx < recent.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
    }

    if (showGoalsDialog) {
        EditTrainingGoalsDialog(
            initial = goals,
            onDismiss = { showGoalsDialog = false },
            onConfirm = { d, w, c, i ->
                onSaveGoals(d, w, c, i)
                showGoalsDialog = false
            },
        )
    }
}

@Composable
private fun GoalProgressRow(label: String, progress: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun QuickTrainerButton(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .testTag(testTag),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun EditTrainingGoalsDialog(
    initial: TrainingGoalConfig,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int, Int, Int) -> Unit,
) {
    var daily by remember { mutableIntStateOf(initial.dailySessionTarget) }
    var weekly by remember { mutableIntStateOf(initial.weeklySessionTarget) }
    var crossTarget by remember { mutableIntStateOf(initial.crossMoveTarget) }
    var inspLimit by remember { mutableIntStateOf(initial.inspectionSecondsLimit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Training Goals") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                GoalStepper("Daily drill target", daily, 1, 30) { daily = it }
                GoalStepper("Weekly drill target", weekly, 5, 150, step = 5) { weekly = it }
                GoalStepper("Cross move target (HTM)", crossTarget, 4, 12) { crossTarget = it }
                GoalStepper("Inspection limit (sec)", inspLimit, 5, 25) { inspLimit = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(daily, weekly, crossTarget, inspLimit) },
                modifier = Modifier.testTag("training_save_goals_confirm"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun GoalStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { onChange((value - step).coerceAtLeast(min)) },
                modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
            ) { Text("-") }
            Text(value.toString(), style = MonoMetricStyle)
            OutlinedButton(
                onClick = { onChange((value + step).coerceAtMost(max)) },
                modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
            ) { Text("+") }
        }
    }
}
