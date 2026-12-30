package com.example.timer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerFontId
import com.example.timer.model.TimerStats

/**
 * Prominent [+2] [DNF] [DELETE] pill row for both Timer and Smart Cube AR,
 * matching the speedcubing quick-penalty layout while honoring solve locks.
 */
@Composable
fun QuickSolvePenaltyBar(
    currentPenalty: SolvePenalty,
    isLocked: Boolean,
    onTogglePenalty: (SolvePenalty) -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    plusTwoTestTag: String = "quick_action_plus2",
    dnfTestTag: String = "quick_action_dnf",
    deleteTestTag: String = "quick_action_delete",
    compact: Boolean = false,
) {
    val greenBorder = Color(0xFF3FA35B)
    val greenFill = Color(0xFF1F6E37).copy(alpha = 0.28f)
    val redBorder = Color(0xFFD96565)
    val redFill = Color(0xFF6E2121).copy(alpha = 0.24f)
    val neutralFill = Color(0xFF121614).copy(alpha = 0.78f)

    val plusTwoSelected = currentPenalty == SolvePenalty.PLUS_TWO
    val dnfSelected = currentPenalty == SolvePenalty.DNF
    val horizPad = if (compact) 10.dp else 12.dp

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = { onTogglePenalty(SolvePenalty.PLUS_TWO) },
            shape = RoundedCornerShape(8.dp),
            color = if (plusTwoSelected) greenFill else neutralFill,
            border = BorderStroke(1.25.dp, if (plusTwoSelected) Color(0xFF4ADE80) else greenBorder),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(plusTwoTestTag),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = horizPad, vertical = 8.dp),
            ) {
                Text(
                    text = "+2",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        Surface(
            onClick = { onTogglePenalty(SolvePenalty.DNF) },
            shape = RoundedCornerShape(8.dp),
            color = if (dnfSelected) greenFill else neutralFill,
            border = BorderStroke(1.25.dp, if (dnfSelected) Color(0xFF4ADE80) else greenBorder),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(dnfTestTag),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = horizPad, vertical = 8.dp),
            ) {
                Text(
                    text = "DNF",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        Surface(
            onClick = onRequestDelete,
            shape = RoundedCornerShape(8.dp),
            color = if (isLocked) neutralFill else redFill,
            border = BorderStroke(1.25.dp, if (isLocked) Color(0xFFF59E0B) else redBorder),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(deleteTestTag),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = horizPad, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Outlined.DeleteOutline,
                    contentDescription = if (isLocked) "Solve locked" else "Delete last solve",
                    tint = if (isLocked) Color(0xFFFBBF24) else Color(0xFFF87171),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "DELETE",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isLocked) Color(0xFFFBBF24) else Color(0xFFF87171),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Formatted display strings for SOLVE / AVERAGE (10+ Sub-X) / BEST / AO5 / AO12.
 */
object SolveStatsDisplayFormatter {
    fun formatAverageWithSub(stats: TimerStats, precision: TimePrecision): String {
        if (stats.totalCount < 10) return "--"
        val avgMs = stats.averageTenPlusMs ?: return "DNF"
        val time = TimeFormatter.format(avgMs, precision)
        val sub = stats.subTierLabel
        return if (sub != null) "$time ($sub)" else time
    }

    fun formatBest(stats: TimerStats, precision: TimePrecision): String =
        stats.bestSingleMs?.let { TimeFormatter.format(it, precision) } ?: "--"

    fun formatAo5(stats: TimerStats, precision: TimePrecision): String = when {
        stats.totalCount < 5 -> "--"
        stats.currentAo5Ms == null -> "DNF"
        else -> TimeFormatter.format(stats.currentAo5Ms, precision)
    }

    fun formatAo12(stats: TimerStats, precision: TimePrecision): String = when {
        stats.totalCount < 12 -> "--"
        stats.currentAo12Ms == null -> "DNF"
        else -> TimeFormatter.format(stats.currentAo12Ms, precision)
    }
}

/**
 * Compact 5-line speedcubing summary block (SOLVE, AVERAGE + Sub-X, BEST + Lock, AO5, AO12)
 * shared by Smart Cube AR and Timer.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SolveSummaryStatsCard(
    stats: TimerStats,
    precision: TimePrecision,
    containerColor: Color,
    borderColor: Color,
    labelColor: Color,
    valueColor: Color,
    onToggleBestLock: ((Long) -> Unit)?,
    onOpenHistory: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showHiddenOnlyAvgAndBest: Boolean = false,
    minimalTransparent: Boolean = false,
    compactGrid: Boolean = false,
) {
    var showWcaInfo by remember { mutableStateOf(false) }
    val monoFont = remember { resolveTimerFont(TimerFontId.JETBRAINS_MONO) }

    val averageText = SolveStatsDisplayFormatter.formatAverageWithSub(stats, precision)
    val bestText = SolveStatsDisplayFormatter.formatBest(stats, precision)
    val ao5Text = SolveStatsDisplayFormatter.formatAo5(stats, precision)
    val ao12Text = SolveStatsDisplayFormatter.formatAo12(stats, precision)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (minimalTransparent) Color.Transparent else containerColor,
        border = if (minimalTransparent) null else BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = modifier.testTag("solve_summary_stats_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (minimalTransparent) 4.dp else 10.dp,
                    vertical = if (minimalTransparent || compactGrid) 2.dp else 6.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (compactGrid && !showHiddenOnlyAvgAndBest) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        StatMetricInline("SOLVE:", "${stats.totalCount}", monoFont, labelColor, valueColor)
                        StatMetricInline("BEST:", bestText, monoFont, labelColor, valueColor, boldValue = true)
                        StatMetricInline("AVERAGE:", averageText, monoFont, labelColor, valueColor)
                    }
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        StatMetricInline("AO5:", ao5Text, monoFont, labelColor, valueColor)
                        StatMetricInline("AO12:", ao12Text, monoFont, labelColor, valueColor)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    if (!showHiddenOnlyAvgAndBest) {
                        StatMetricInline("SOLVE:", "${stats.totalCount}", monoFont, labelColor, valueColor, boldValue = true)
                    }
                    StatMetricInline("AVERAGE:", averageText, monoFont, labelColor, valueColor)
                    StatMetricInline("BEST:", bestText, monoFont, labelColor, valueColor, boldValue = true)
                    if (!showHiddenOnlyAvgAndBest) {
                        StatMetricInline("AO5:", ao5Text, monoFont, labelColor, valueColor)
                        StatMetricInline("AO12:", ao12Text, monoFont, labelColor, valueColor)
                    }
                }
            }

            if (!showHiddenOnlyAvgAndBest) {
                val bestId = stats.bestSingleSolveId
                if (compactGrid) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onOpenHistory != null) {
                            IconButton(
                                onClick = onOpenHistory,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("stats_open_history_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = "Open solve history",
                                    tint = labelColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { showWcaInfo = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stats_wca_info_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                contentDescription = "How Sub, Ao5 and Ao12 work",
                                tint = labelColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (bestId != null && onToggleBestLock != null) {
                            IconButton(
                                onClick = { onToggleBestLock(bestId) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("stats_lock_best_button"),
                            ) {
                                Icon(
                                    imageVector = if (stats.bestSingleIsLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                    contentDescription = if (stats.bestSingleIsLocked) "Unlock best solve" else "Lock best solve",
                                    tint = if (stats.bestSingleIsLocked) Color(0xFFFBBF24) else labelColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onOpenHistory != null) {
                                IconButton(
                                    onClick = onOpenHistory,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stats_open_history_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = "Open solve history",
                                        tint = labelColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showWcaInfo = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("stats_wca_info_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                    contentDescription = "How Sub, Ao5 and Ao12 work",
                                    tint = labelColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (bestId != null && onToggleBestLock != null) {
                            IconButton(
                                onClick = { onToggleBestLock(bestId) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("stats_lock_best_button"),
                            ) {
                                Icon(
                                    imageVector = if (stats.bestSingleIsLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                    contentDescription = if (stats.bestSingleIsLocked) "Unlock best solve" else "Lock best solve",
                                    tint = if (stats.bestSingleIsLocked) Color(0xFFFBBF24) else labelColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWcaInfo) {
        WcaAndSubInfoDialog(onDismiss = { showWcaInfo = false })
    }
}

@Composable
private fun StatMetricInline(
    label: String,
    value: String,
    monoFont: androidx.compose.ui.text.font.FontFamily,
    labelColor: Color,
    valueColor: Color,
    boldValue: Boolean = false,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = labelColor,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = monoFont,
                fontWeight = if (boldValue) FontWeight.Bold else FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WcaAndSubInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How Average, Sub-X, Ao5 & Ao12 Work") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Average & Sub-X (10+ solves): Your session average unlocks at 10 solves. In speedcubing, \"Sub-X\" means strictly under X seconds — e.g. 13.72s is Sub-15 (under 15s), 15.32s is Sub-20 (not yet under 15s), 28.24s is Sub-30, and 50–59s is Sub-1min.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Ao5 (Average of 5): Takes your last 5 solves, drops the single fastest and single slowest times, and averages the middle 3 (standard WCA competition format). 1 DNF is dropped as your slowest; 2+ DNFs make the Ao5 a DNF.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Ao12 (Average of 12): Takes your last 12 solves, drops the fastest and slowest 1 each, and averages the middle 10.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Best Lock: Tap the lock icon next to BEST or in History to protect a PB from accidental Clear or Delete.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it") }
        },
    )
}
