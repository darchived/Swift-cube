package com.example.training

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun TrainingAnalyticsTab(
    uiState: TrainingUiState,
    timerPrecision: TimePrecision,
    onOpenMethodBook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val analytics = uiState.analytics
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Lg),
    ) {
        SectionHeader(
            title = "Training Performance Metrics",
            trailing = "${analytics.totalSessions} drills",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            KpiStatTile(
                label = "Drill Accuracy",
                value = analytics.overallAccuracyPct?.let { "$it%" } ?: "—",
                sublabel = "${analytics.totalSessions} sessions",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Recognition",
                value = analytics.recognitionAccuracyPct?.let { "$it%" } ?: "—",
                sublabel = "Quiz accuracy",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Avg Cross",
                value = analytics.avgCrossMoves?.let {
                    String.format(java.util.Locale.US, "%.1f", it)
                } ?: "—",
                sublabel = analytics.avgCrossOptimalMoves?.let {
                    String.format(java.util.Locale.US, "Opt %.1f", it)
                } ?: "HTM",
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            KpiStatTile(
                label = "Best Execution",
                value = analytics.bestExecutionMs?.let { TrainingViewModel.formatMs(it) } ?: "—",
                sublabel = analytics.executionConsistencyMs?.let { "SD ±${TrainingViewModel.formatMs(it)}" } ?: "Alg rounds",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Inspection Pass",
                value = analytics.inspectionSuccessRatePct?.let { "$it%" } ?: "—",
                sublabel = "Within limit",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Timer Best",
                value = analytics.timerBestSingleMs?.let { TimeFormatter.format(it, timerPrecision) } ?: "—",
                sublabel = analytics.timerConsistencyPct?.let { "$it% steady" } ?: "3×3 solves",
                modifier = Modifier.weight(1f),
            )
        }

        // Progress trend chart (Honest empty state when < 2 points)
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Accuracy Progress Trend", trailing = "Recent 12")
            HairlinePanel {
                val points = analytics.trendAccuracyPoints
                if (points.size < 2) {
                    EmptyStateBlock(
                        icon = Icons.Outlined.BarChart,
                        title = "Not enough trend data yet",
                        body = "Complete at least 2 training drills to render a real accuracy trend chart. Sample charts are never fabricated.",
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .testTag("training_trend_chart"),
                        ) {
                            val padX = 16f
                            val padY = 16f
                            val w = (size.width - padX * 2f).coerceAtLeast(1f)
                            val h = (size.height - padY * 2f).coerceAtLeast(1f)

                            // Horizontal 50% & 100% guides
                            drawLine(gridColor, Offset(padX, padY), Offset(size.width - padX, padY), strokeWidth = 1.5f)
                            drawLine(gridColor, Offset(padX, padY + h * 0.5f), Offset(size.width - padX, padY + h * 0.5f), strokeWidth = 1.5f)
                            drawLine(gridColor, Offset(padX, padY + h), Offset(size.width - padX, padY + h), strokeWidth = 1.5f)

                            val path = Path()
                            points.forEachIndexed { idx, pct ->
                                val x = padX + (idx.toFloat() / (points.size - 1)) * w
                                val y = padY + (1f - (pct.coerceIn(0, 100) / 100f)) * h
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                drawCircle(lineColor, radius = 6f, center = Offset(x, y))
                            }
                            drawPath(path, lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                        }
                        Text(
                            text = "Latest drill accuracy: ${points.last()}% (0%–100% scale)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Category breakdown
        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Category Breakdown")
            HairlinePanel {
                analytics.categoryBreakdown.forEachIndexed { idx, stat ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stat.category.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (stat.attempts > 0) {
                                    "${stat.passedCount}/${stat.attempts} · ${stat.accuracyPct ?: 0}%"
                                } else "0 drills",
                                style = MonoMetricStyle,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ((stat.accuracyPct ?: 0) / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    }
                    if (idx < analytics.categoryBreakdown.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        // Method Book tie-in
        HairlinePanel {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SwiftCubeSpacing.Base),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Method Book Mastery", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${analytics.methodMasteredCount} / ${analytics.methodTotalCount} lessons mastered",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onOpenMethodBook,
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Text("Open Book")
                }
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
    }
}
