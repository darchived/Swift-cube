package com.example.timer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.timer.model.SolvePenalty
import com.example.timer.model.SolveRecord
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.model.TimerStats
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SolveSort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    FASTEST("Fastest"),
    SLOWEST("Slowest"),
}

private enum class SolveFilter(val label: String) {
    ALL("All"),
    OK("OK"),
    PLUS_TWO("+2"),
    DNF("DNF"),
}

@Composable
fun HistoryAndStatsScreen(
    uiState: TimerUiState,
    onAddManualSolve: (rawTimeMs: Long, penalty: SolvePenalty, scramble: String, note: String) -> Unit,
    onUpdateSolve: (solveId: Long, rawTimeMs: Long, penalty: SolvePenalty, scramble: String, note: String) -> Unit,
    onDeleteSolve: (Long) -> Unit,
    onBack: () -> Unit,
    onToggleLock: (Long) -> Unit = {},
    onDeleteSelectedSolves: (Set<Long>) -> Unit = {},
    onClearHistory: () -> Unit = {},
    initialTab: Int = 0,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedSolve by remember { mutableStateOf<SolveRecord?>(null) }
    val precision = uiState.settings.precision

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
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("history_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to timer",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${uiState.activeEvent.shortLabel} · ${uiState.activeSession?.name ?: "Session"}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${uiState.stats.totalCount} solves stored locally",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("history_add_manual_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add manual solve")
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("History") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("tab_history"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Statistics") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("tab_statistics"),
                )
            }

            if (selectedTab == 0) {
                SolveHistoryTab(
                    solves = uiState.solves,
                    precision = precision,
                    bestSingleMs = uiState.stats.bestSingleMs,
                    onSelectSolve = { selectedSolve = it },
                    onToggleLock = onToggleLock,
                    onDeleteSelectedSolves = onDeleteSelectedSolves,
                    onClearHistory = onClearHistory,
                )
            } else {
                StatisticsTab(
                    stats = uiState.stats,
                    precision = precision,
                    onToggleLock = onToggleLock,
                )
            }
        }
    }

    if (showAddDialog) {
        SolveEditorDialog(
            title = "Add manual solve",
            initialTimeText = "",
            initialPenalty = SolvePenalty.NONE,
            initialScramble = uiState.currentScramble,
            initialNote = "",
            isLocked = false,
            showDelete = false,
            onSave = { rawMs, penalty, scramble, note ->
                onAddManualSolve(rawMs, penalty, scramble, note)
                showAddDialog = false
            },
            onToggleLock = null,
            onDelete = null,
            onDismiss = { showAddDialog = false },
        )
    }

    selectedSolve?.let { solve ->
        val latestSolve = uiState.solves.firstOrNull { it.id == solve.id } ?: solve
        SolveEditorDialog(
            title = "Solve details",
            initialTimeText = TimeFormatter.format(latestSolve.rawTimeMs, TimePrecision.MILLISECONDS, SolvePenalty.NONE),
            initialPenalty = latestSolve.penalty,
            initialScramble = latestSolve.scramble,
            initialNote = latestSolve.note,
            timestampMs = latestSolve.timestampMs,
            isLocked = latestSolve.isLocked,
            showDelete = true,
            onSave = { rawMs, penalty, scramble, note ->
                onUpdateSolve(latestSolve.id, rawMs, penalty, scramble, note)
                selectedSolve = null
            },
            onToggleLock = { onToggleLock(latestSolve.id) },
            onDelete = {
                onDeleteSolve(latestSolve.id)
                selectedSolve = null
            },
            onDismiss = { selectedSolve = null },
        )
    }
}

@Composable
private fun SolveHistoryTab(
    solves: List<SolveRecord>,
    precision: TimePrecision,
    bestSingleMs: Long?,
    onSelectSolve: (SolveRecord) -> Unit,
    onToggleLock: (Long) -> Unit,
    onDeleteSelectedSolves: (Set<Long>) -> Unit,
    onClearHistory: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SolveFilter.ALL) }
    var sort by remember { mutableStateOf(SolveSort.NEWEST) }
    var isSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showConfirmDeleteSelected by remember { mutableStateOf(false) }
    var showConfirmClear by remember { mutableStateOf(false) }
    var clearConfirmText by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val filtered = remember(solves, search, filter, sort) {
        solves
            .filter { s ->
                when (filter) {
                    SolveFilter.ALL -> true
                    SolveFilter.OK -> s.penalty == SolvePenalty.NONE
                    SolveFilter.PLUS_TWO -> s.penalty == SolvePenalty.PLUS_TWO
                    SolveFilter.DNF -> s.penalty == SolvePenalty.DNF
                }
            }
            .filter { s ->
                if (search.isBlank()) true
                else s.scramble.contains(search, ignoreCase = true) || s.note.contains(search, ignoreCase = true)
            }
            .let { list ->
                when (sort) {
                    SolveSort.NEWEST -> list.sortedByDescending { it.timestampMs }
                    SolveSort.OLDEST -> list.sortedBy { it.timestampMs }
                    SolveSort.FASTEST -> list.sortedBy { it.effectiveMs ?: Long.MAX_VALUE }
                    SolveSort.SLOWEST -> list.sortedByDescending { it.effectiveMs ?: Long.MAX_VALUE }
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Filter by scramble or note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SolveFilter.entries.forEach { f ->
                    val selected = filter == f
                    Surface(
                        onClick = { filter = f },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = f.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SolveSort.entries.forEach { s ->
                    val selected = sort == s
                    Surface(
                        onClick = { sort = s },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = s.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Select, Delete Selected & Clear action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        isSelectMode = !isSelectMode
                        if (!isSelectMode) selectedIds = emptySet()
                    },
                    enabled = solves.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("history_select_mode_button"),
                ) {
                    Text(if (isSelectMode) "Cancel (${selectedIds.size})" else "Select")
                }

                if (isSelectMode) {
                    val allFilteredIds = filtered.map { it.id }.toSet()
                    val allSelected = allFilteredIds.isNotEmpty() && allFilteredIds.all { it in selectedIds }
                    OutlinedButton(
                        onClick = {
                            selectedIds = if (allSelected) emptySet() else allFilteredIds
                        },
                        enabled = filtered.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_select_all_button"),
                    ) {
                        Text(if (allSelected) "None" else "All")
                    }
                    Button(
                        onClick = { showConfirmDeleteSelected = true },
                        enabled = selectedIds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("history_delete_selected_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Delete (${selectedIds.size})", maxLines = 1)
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            clearConfirmText = ""
                            showConfirmClear = true
                        },
                        enabled = solves.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_clear_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Clear")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(SwiftCubeSpacing.Base)) {
                HairlinePanel {
                    EmptyStateBlock(
                        icon = Icons.Outlined.Schedule,
                        title = "No matching solves",
                        body = if (solves.isEmpty()) {
                            "Complete a solve on the timer or tap + to log one manually."
                        } else {
                            "Adjust the search text or penalty filter to see saved solves."
                        },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SwiftCubeSpacing.Base)
                    .testTag("history_solve_list"),
            ) {
                itemsIndexed(filtered, key = { _, item -> item.id }) { idx, solve ->
                    val isPb = bestSingleMs != null && solve.effectiveMs == bestSingleMs
                    val isChecked = solve.id in selectedIds
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isSelectMode) {
                                    selectedIds = if (isChecked) {
                                        selectedIds - solve.id
                                    } else {
                                        selectedIds + solve.id
                                    }
                                } else {
                                    onSelectSolve(solve)
                                }
                            }
                            .padding(vertical = SwiftCubeSpacing.Sm)
                            .testTag("history_solve_row_${solve.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (isSelectMode) {
                                    Icon(
                                        imageVector = if (isChecked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                        contentDescription = if (isChecked) "Selected" else "Not selected",
                                        tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    text = solve.formattedResult(precision),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (isPb) {
                                    Text(
                                        text = "PB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                if (solve.isLocked) {
                                    Text(
                                        text = "LOCKED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = androidx.compose.ui.graphics.Color(0xFFFBBF24),
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = dateFmt.format(Date(solve.timestampMs)),
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                IconButton(
                                    onClick = { onToggleLock(solve.id) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_lock_solve_${solve.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (solve.isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                        contentDescription = if (solve.isLocked) "Unlock solve" else "Lock solve",
                                        tint = if (solve.isLocked) androidx.compose.ui.graphics.Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        if (solve.scramble.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = solve.scramble,
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (solve.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = solve.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (idx < filtered.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }

    if (showConfirmDeleteSelected) {
        val lockedInSelection = solves.count { it.id in selectedIds && it.isLocked }
        AlertDialog(
            onDismissRequest = { showConfirmDeleteSelected = false },
            title = { Text("Are you sure?") },
            text = {
                val base = "Delete ${selectedIds.size} selected solve(s) from history?"
                val lockNote = if (lockedInSelection > 0) {
                    "\n\n$lockedInSelection locked solve(s) will stay protected."
                } else {
                    ""
                }
                Text(base + lockNote)
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSelectedSolves(selectedIds)
                        selectedIds = emptySet()
                        isSelectMode = false
                        showConfirmDeleteSelected = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("history_delete_selected_yes"),
                ) { Text("Yes") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteSelected = false }) { Text("Cancel") }
            },
        )
    }

    if (showConfirmClear) {
        val lockedCount = solves.count { it.isLocked }
        val isYesTyped = clearConfirmText.trim().equals("yes", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("Clear session history?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (lockedCount > 0) {
                            "Enter yes to agree and clear all unlocked solves. Your $lockedCount locked solve(s) will stay protected."
                        } else {
                            "Enter yes to agree and clear all solves in this session."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = clearConfirmText,
                        onValueChange = { clearConfirmText = it },
                        label = { Text("Type yes to confirm") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_clear_confirm_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showConfirmClear = false
                        clearConfirmText = ""
                    },
                    enabled = isYesTyped,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("history_clear_confirm_button"),
                ) { Text("Yes, Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StatisticsTab(
    stats: TimerStats,
    precision: TimePrecision,
    onToggleLock: (Long) -> Unit,
) {
    if (stats.totalCount == 0) {
        Box(modifier = Modifier.padding(SwiftCubeSpacing.Base)) {
            HairlinePanel {
                EmptyStateBlock(
                    icon = Icons.Outlined.BarChart,
                    title = "Not enough data yet",
                    body = "Record solves in this session to compute real singles, Mo3, Ao5, Ao12, distribution, and progress charts.",
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xl),
    ) {
        // Headline cards
        Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            StatSummaryBox(
                label = "Best single",
                value = TimeFormatter.formatNullable(stats.bestSingleMs, precision),
                modifier = Modifier.weight(1f),
            )
            StatSummaryBox(
                label = "Best Ao5",
                value = TimeFormatter.formatNullable(stats.bestAo5Ms, precision),
                modifier = Modifier.weight(1f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Averages & records")
            HairlinePanel {
                KeyValueRow(
                    "Current single",
                    stats.currentSingleMs?.let { TimeFormatter.format(it, precision, stats.currentSinglePenalty) } ?: "—",
                )
                KeyValueRow("Average (10+ solves)", SolveStatsDisplayFormatter.formatAverageWithSub(stats, precision))
                KeyValueRow("Sub-X tier", stats.subTierLabel ?: "Need 10+ solves (${stats.totalCount}/10)")
                KeyValueRow("Worst single", TimeFormatter.formatNullable(stats.worstSingleMs, precision))
                KeyValueRow("Mean of 3", TimeFormatter.formatNullable(stats.meanOf3Ms, precision))
                KeyValueRow("Current Ao5", SolveStatsDisplayFormatter.formatAo5(stats, precision))
                KeyValueRow("Current Ao12", SolveStatsDisplayFormatter.formatAo12(stats, precision))
                KeyValueRow("Best Ao12", TimeFormatter.formatNullable(stats.bestAo12Ms, precision))
                KeyValueRow("Current Ao50", TimeFormatter.formatNullable(stats.currentAo50Ms, precision))
                KeyValueRow("Best Ao50", TimeFormatter.formatNullable(stats.bestAo50Ms, precision))
                KeyValueRow("Current Ao100", TimeFormatter.formatNullable(stats.currentAo100Ms, precision))
                KeyValueRow("Best Ao100", TimeFormatter.formatNullable(stats.bestAo100Ms, precision))
                KeyValueRow("Session average (trimmed)", TimeFormatter.formatNullable(stats.sessionAverageMs, precision))
                KeyValueRow("Session mean (valid)", TimeFormatter.formatNullable(stats.sessionMeanMs, precision))
                KeyValueRow(
                    label = "Trend (first 5 vs last 5)",
                    value = stats.improvementMs?.let { delta ->
                        val sign = if (delta <= 0L) "-" else "+"
                        "$sign${TimeFormatter.format(kotlin.math.abs(delta), precision)}"
                    } ?: "Need 10+ solves",
                    showDivider = false,
                )
            }
        }

        val bestId = stats.bestSingleSolveId
        if (bestId != null) {
            OutlinedButton(
                onClick = { onToggleLock(bestId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("stats_tab_lock_best_button"),
            ) {
                Icon(
                    imageVector = if (stats.bestSingleIsLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(if (stats.bestSingleIsLocked) "Best Single Locked (Tap to Unlock)" else "Lock Best Single PB")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
            SectionHeader(title = "Counts & penalties")
            HairlinePanel {
                KeyValueRow("Total solves", "${stats.totalCount}")
                KeyValueRow("Valid solves", "${stats.validCount}")
                KeyValueRow("+2 penalties", "${stats.plusTwoCount}")
                KeyValueRow("DNF penalties", "${stats.dnfCount}", showDivider = false)
            }
        }

        if (stats.chartPoints.size >= 2) {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Progress over time", trailing = "Singles + Ao5")
                HairlinePanel {
                    SolveProgressChart(
                        points = stats.chartPoints,
                        precision = precision,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .padding(SwiftCubeSpacing.Base),
                    )
                }
            }
        }

        if (stats.distribution.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Time distribution")
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        val maxCount = stats.distribution.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
                        stats.distribution.forEach { bucket ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Text(
                                    text = bucket.label,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.widthIn(min = 76.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(14.dp)
                                        .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraSmall),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(bucket.count.toFloat() / maxCount.toFloat())
                                            .height(14.dp)
                                            .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall),
                                    )
                                }
                                Text(
                                    text = "${bucket.count}",
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.widthIn(min = 24.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatSummaryBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(SwiftCubeSpacing.Base)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MonoMetricStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SolveProgressChart(
    points: List<com.example.timer.model.ChartPoint>,
    precision: TimePrecision,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.onSurface
    val avgColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val minVal = points.minOf { minOf(it.effectiveMs, it.ao5Ms ?: it.effectiveMs) }
    val maxVal = points.maxOf { maxOf(it.effectiveMs, it.ao5Ms ?: it.effectiveMs) }
    val range = (maxVal - minVal).coerceAtLeast(1L)

    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Max ${TimeFormatter.format(maxVal, precision)}", style = MonoCodeStyle, color = avgColor)
            Text("Min ${TimeFormatter.format(minVal, precision)}", style = MonoCodeStyle, color = avgColor)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())

            val singlePath = Path()
            val ao5Path = Path()
            var ao5Started = false

            points.forEachIndexed { idx, pt ->
                val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
                val y = h - ((pt.effectiveMs - minVal).toFloat() / range.toFloat()) * h
                if (idx == 0) singlePath.moveTo(x, y) else singlePath.lineTo(x, y)
                drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = Offset(x, y))

                val ao5 = pt.ao5Ms
                if (ao5 != null) {
                    val ay = h - ((ao5 - minVal).toFloat() / range.toFloat()) * h
                    if (!ao5Started) {
                        ao5Path.moveTo(x, ay)
                        ao5Started = true
                    } else {
                        ao5Path.lineTo(x, ay)
                    }
                }
            }
            drawPath(singlePath, color = lineColor.copy(alpha = 0.55f), style = Stroke(width = 1.5.dp.toPx()))
            if (ao5Started) {
                drawPath(ao5Path, color = lineColor, style = Stroke(width = 2.5.dp.toPx()))
            }
        }
    }
}

@Composable
private fun SolveEditorDialog(
    title: String,
    initialTimeText: String,
    initialPenalty: SolvePenalty,
    initialScramble: String,
    initialNote: String,
    isLocked: Boolean,
    showDelete: Boolean,
    onSave: (rawTimeMs: Long, penalty: SolvePenalty, scramble: String, note: String) -> Unit,
    onToggleLock: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    timestampMs: Long? = null,
) {
    var timeInput by remember { mutableStateOf(initialTimeText) }
    var penalty by remember { mutableStateOf(initialPenalty) }
    var scramble by remember { mutableStateOf(initialScramble) }
    var note by remember { mutableStateOf(initialNote) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                if (timestampMs != null) {
                    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
                    Text(
                        text = fmt.format(Date(timestampMs)),
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = timeInput,
                    onValueChange = {
                        timeInput = it
                        errorMsg = null
                    },
                    label = { Text("Raw time (e.g. 12.34 or 1:05.20)") },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("solve_time_input"),
                )
                Text("Penalty (stored separately from raw time)", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SolvePenalty.entries.forEach { p ->
                        val selected = penalty == p
                        Surface(
                            onClick = { penalty = p },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = p.label,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = scramble,
                    onValueChange = { scramble = it },
                    label = { Text("Scramble") },
                    trailingIcon = {
                        if (scramble.isNotBlank()) {
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(scramble)) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy scramble", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onToggleLock != null) {
                    OutlinedButton(
                        onClick = onToggleLock,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("solve_editor_lock_button"),
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (isLocked) "Locked (Tap to Unlock)" else "Lock Solve Against Delete")
                    }
                }
                if (showDelete && onDelete != null) {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        enabled = !isLocked,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (isLocked) "Locked — unlock to delete" else "Delete solve")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ms = TimeFormatter.parseManualTimeToMs(timeInput)
                    if (ms == null) {
                        errorMsg = "Enter a valid positive time like 14.25 or 1:02.40"
                    } else {
                        onSave(ms, penalty, scramble, note)
                    }
                },
                modifier = Modifier.testTag("solve_save_button"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this solve?") },
            text = { Text("This action cannot be undone unless you have exported a backup.") },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}
