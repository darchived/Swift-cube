package com.example.cameratimer

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Save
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraPostSolveReportView(
    report: CameraSolveReport,
    savedToHistory: Boolean,
    savedRecords: List<CameraSolveRecord>,
    onSaveToHistory: () -> Unit,
    onDeleteRecord: (String) -> Unit,
    onNewCameraSolve: () -> Unit,
    onExitToTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        // Verification status banner
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Icon(
                        imageVector = if (report.isVerifiedSolved) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = if (report.isVerifiedSolved) "Solved and verified" else "Unverified solve",
                        tint = if (report.isVerifiedSolved) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (report.isVerifiedSolved) "VERIFIED SOLVE" else "UNVERIFIED / STOPPED EARLY",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = TimeFormatter.format(report.finalTimeMs, TimePrecision.CENTISECONDS),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = report.efficiencyNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ReportMetric("FACE TURNS", "${report.faceTurnCount}")
                    ReportMetric("ROTATIONS", "${report.rotationCount}")
                    ReportMetric("AVG TPS", String.format(Locale.US, "%.2f", report.averageTps))
                    ReportMetric("PEAK TPS", String.format(Locale.US, "%.2f", report.peakRollingTps))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ReportMetric("PAUSES", "${report.pauses.size}")
                    ReportMetric("LONGEST", "${report.longestPauseMs}ms")
                    ReportMetric("CORRECTIONS", "${report.correctionCount}")
                    ReportMetric("SKIPPED", "${report.skippedUncertainCount}")
                }
            }
        }

        // Verified CFOP stage splits (honestly states "Not detected" if CubeGoalEvaluator never verified a stage)
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "VERIFIED CFOP STAGE SPLITS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val coreStages = listOf(CfopStage.CROSS, CfopStage.F2L, CfopStage.OLL, CfopStage.PLL)
                coreStages.forEach { stage ->
                    val split = report.stageSplits.firstOrNull { it.stage == stage && it.verifiedByCubeState }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stage.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (split != null) {
                            Text(
                                text = "${TimeFormatter.format(split.durationMs, TimePrecision.CENTISECONDS)} · ${split.faceTurnCount} turns · ${String.format(Locale.US, "%.1f", split.tps)} TPS",
                                style = MonoMetricStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        } else {
                            Text(
                                text = "Not detected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (report.optimalReferenceMoves != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Optimal 3×3 Cross reference for scramble: ${report.optimalReferenceMoves} moves (exact BFS).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Move timeline
        if (report.moveTimeline.isNotEmpty()) {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "RECONSTRUCTED MOVE TIMELINE (${report.moveTimeline.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        report.moveTimeline.forEach { ev ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (ev.wasCorrected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    text = if (ev.wasCorrected) "${ev.moveToken}*" else ev.moveToken,
                                    style = MonoMetricStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "* User-confirmed or manually corrected move. No raw camera video is stored.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Training suggestions
        if (report.trainingSuggestions.isNotEmpty()) {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "TRAINING SUGGESTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    report.trainingSuggestions.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Actions
        Button(
            onClick = onSaveToHistory,
            enabled = !savedToHistory,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("camera_report_save_btn"),
        ) {
            Icon(
                imageVector = if (savedToHistory) Icons.Outlined.CheckCircle else Icons.Outlined.Save,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text(
                when {
                    savedToHistory -> "Saved to Timer History"
                    report.isVerifiedSolved -> "Save Verified Solve to History"
                    else -> "Log as DNF with Metadata"
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            OutlinedButton(
                onClick = onNewCameraSolve,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("camera_report_retry_btn"),
            ) {
                Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("New Solve")
            }
            OutlinedButton(
                onClick = onExitToTimer,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("camera_report_exit_btn"),
            ) {
                Text("Back to Timer")
            }
        }

        // Saved camera solve metadata history
        if (savedRecords.isNotEmpty()) {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "SAVED CAMERA SOLVES (${savedRecords.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val fmt = SimpleDateFormat("MMM d · HH:mm", Locale.US)
                    savedRecords.take(8).forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${TimeFormatter.format(rec.report.finalTimeMs, TimePrecision.CENTISECONDS)} · ${rec.report.faceTurnCount} moves · ${if (rec.report.isVerifiedSolved) "Verified" else "Unverified"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${fmt.format(Date(rec.timestampMs))} · ${String.format(Locale.US, "%.2f", rec.report.averageTps)} TPS · No video",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteRecord(rec.id) },
                                modifier = Modifier.testTag("camera_record_delete_${rec.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete camera solve metadata",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
    }
}

@Composable
private fun ReportMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.padding(top = 2.dp)) {
            Text(
                text = value,
                style = MonoMetricStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
