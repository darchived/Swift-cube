package com.example.timer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimerPhase
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TimerScreen(
    uiState: TimerUiState,
    viewModel: TimerViewModel,
    onOpenHistory: (initialTab: Int) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSettings: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpenThemeEditor: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
    onOpenPlayground: () -> Unit = {},
    onOpenCameraTimer: (() -> Unit)? = null,
    onOpenAutoTrackSettings: (() -> Unit)? = null,
    onOpenExternalTimer: (() -> Unit)? = null,
    externalTimerStatusLabel: String? = null,
    onExternalKeyEvent: ((android.view.KeyEvent) -> Boolean)? = null,
) {
    val style = uiState.settings.style
    val colors = resolveTimerColors(style)
    val phase = uiState.snapshot.phase
    val isTimingOrHolding = phase == TimerPhase.RUNNING || phase == TimerPhase.READY
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var showEventDialog by remember { mutableStateOf(false) }
    var showSessionDialog by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var confirmDeleteLast by remember { mutableStateOf(false) }
    var confirmUndoLast by remember { mutableStateOf(false) }
    val isModalOpen = showEventDialog || showSessionDialog || showMenuSheet || confirmDeleteLast || confirmUndoLast

    LaunchedEffect(isModalOpen) {
        if (isModalOpen && phase == TimerPhase.READY) {
            viewModel.onTimerPressUp(cancelled = true)
        }
    }

    LaunchedEffect(uiState.settings.fullscreenMode) {
        onFullscreenChanged(uiState.settings.fullscreenMode)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.onLifecyclePause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onFullscreenChanged(false)
        }
    }

    LaunchedEffect(phase) {
        if (uiState.settings.hapticsEnabled) {
            if (phase == TimerPhase.RUNNING || phase == TimerPhase.STOPPED) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val recentLabels = remember(uiState.solves, uiState.settings.precision) {
        uiState.solves.take(5).map { it.formattedResult(uiState.settings.precision) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (isModalOpen) return@onPreviewKeyEvent false
                if (onExternalKeyEvent != null && onExternalKeyEvent(keyEvent.nativeKeyEvent)) {
                    return@onPreviewKeyEvent true
                }
                if (!uiState.settings.keyboardShortcutsEnabled) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Spacebar -> {
                        if (keyEvent.type == KeyEventType.KeyDown && keyEvent.nativeKeyEvent.repeatCount == 0) {
                            viewModel.onTimerPressDown()
                            true
                        } else if (keyEvent.type == KeyEventType.KeyUp) {
                            viewModel.onTimerPressUp()
                            true
                        } else {
                            true
                        }
                    }
                    Key.Escape -> {
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            viewModel.cancelActiveTimer()
                            true
                        } else false
                    }
                    Key.N -> {
                        if (keyEvent.type == KeyEventType.KeyDown && !isTimingOrHolding) {
                            viewModel.generateNewScramble()
                            true
                        } else false
                    }
                    Key.Two -> {
                        if (keyEvent.type == KeyEventType.KeyDown && !isTimingOrHolding) {
                            viewModel.setPenaltyForLastSolve(SolvePenalty.PLUS_TWO)
                            true
                        } else false
                    }
                    Key.D -> {
                        if (keyEvent.type == KeyEventType.KeyDown && !isTimingOrHolding) {
                            viewModel.setPenaltyForLastSolve(SolvePenalty.DNF)
                            true
                        } else false
                    }
                    else -> false
                }
            },
    ) {
        // Top control bar (hidden while running/ready or fullscreen; responsive so pills never clip on narrow phones)
        if (!isTimingOrHolding) {
            Surface(
                color = colors.controlBar,
                border = if (style.toolbarOutlined && style.borderWidthDp > 0.05f) {
                    BorderStroke(style.borderWidthDp.dp, colors.border)
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val isNarrow = maxWidth < 520.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        Surface(
                            onClick = { showEventDialog = true },
                            color = colors.panel,
                            border = BorderStroke(style.borderWidthDp.coerceAtLeast(0.5f).dp, colors.border),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timer_event_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = uiState.activeEvent.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.timerText,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Surface(
                            onClick = { showSessionDialog = true },
                            color = colors.panel,
                            border = BorderStroke(style.borderWidthDp.coerceAtLeast(0.5f).dp, colors.border),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp).testTag("timer_session_button"),
                        ) {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = uiState.activeSession?.name ?: "Session",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.timerText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (!uiState.settings.fullscreenMode && onOpenCameraTimer != null && uiState.settings.arTimerEnabled) {
                            IconButton(
                                onClick = onOpenCameraTimer,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("timer_smart_cube_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bluetooth,
                                    contentDescription = "Open Smart Cube AR",
                                    tint = colors.icon,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                viewModel.updateSettings { it.copy(fullscreenMode = !it.fullscreenMode) }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timer_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = if (uiState.settings.fullscreenMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                contentDescription = "Toggle fullscreen timer",
                                tint = colors.icon,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (!uiState.settings.fullscreenMode) {
                            if (!isNarrow) {
                                IconButton(onClick = { onOpenHistory(0) }, modifier = Modifier.heightIn(min = 48.dp).testTag("timer_history_button")) {
                                    Icon(Icons.Outlined.History, contentDescription = "Solve history", tint = colors.icon, modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(onClick = { onOpenHistory(1) }, modifier = Modifier.heightIn(min = 48.dp).testTag("timer_stats_button")) {
                                Icon(Icons.Outlined.BarChart, contentDescription = "Statistics", tint = colors.icon, modifier = Modifier.size(20.dp))
                            }
                            if (!isNarrow) {
                                IconButton(onClick = onOpenCustomize, modifier = Modifier.heightIn(min = 48.dp).testTag("timer_customize_button")) {
                                    Icon(Icons.Outlined.Palette, contentDescription = "Customize timer", tint = colors.icon, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 48.dp).testTag("timer_settings_button")) {
                                    Icon(Icons.Outlined.Settings, contentDescription = "Timer settings", tint = colors.icon, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        IconButton(
                            onClick = { showMenuSheet = true },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timer_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = "Open timer menu",
                                tint = colors.icon,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
            if (style.borderWidthDp > 0.05f) {
                HorizontalDivider(thickness = style.borderWidthDp.coerceIn(0.5f, 2f).dp, color = colors.border)
            }
        }

        // Transient status banner
        uiState.statusBanner?.let { banner ->
            Surface(color = colors.panel, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.timerText,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.dismissBanner() }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = colors.icon, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Scramble error banner (honest reporting if TNoodle cannot serve an event)
        uiState.scrambleError?.let { err ->
            Surface(color = colors.panel, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.timerText,
                    modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Base, vertical = 8.dp),
                )
            }
        }

        // Main display surface — touch detection is isolated strictly to timer_touch_surface inside TimerVisualPreviewSurface
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            TimerVisualPreviewSurface(
                style = style,
                precision = uiState.settings.precision,
                snapshot = uiState.snapshot,
                eventLabel = uiState.activeEvent.shortLabel,
                sessionName = uiState.activeSession?.name ?: "Main",
                scrambleText = if (uiState.scrambleLoading) "Generating WCA scramble..." else uiState.currentScramble,
                stats = uiState.stats,
                recentLabels = recentLabels,
                isMiniPreview = false,
                activeEvent = uiState.activeEvent,
                isTimingOrHolding = isTimingOrHolding,
                inspectionEnabled = uiState.settings.inspectionEnabled,
                touchActivationMode = uiState.settings.touchActivationMode,
                externalTimerStatusLabel = externalTimerStatusLabel,
                onPreviewModeChanged = { newMode ->
                    viewModel.updateStyle { it.copy(scramblePreviewMode = newMode.storageKey) }
                },
                onTimerPressDown = {
                    if (!isModalOpen) {
                        viewModel.onTimerPressDown()
                    }
                },
                onTimerPressUp = { cancelled ->
                    if (!isModalOpen) {
                        viewModel.onTimerPressUp(cancelled = cancelled)
                    } else {
                        viewModel.onTimerPressUp(cancelled = true)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Bottom quick-action control bar (scramble controls + last-solve penalties)
        if (!isTimingOrHolding) {
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            Surface(color = colors.controlBar, modifier = Modifier.fillMaxWidth()) {
                val scrambleControls: @Composable () -> Unit = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.stepBackScramble() },
                            enabled = uiState.canStepBackScramble,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timer_prev_scramble_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Previous scramble", tint = colors.icon, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { viewModel.stepForwardScramble() },
                            enabled = !uiState.scrambleLoading,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timer_next_scramble_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Next scramble", tint = colors.icon, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                if (uiState.currentScramble.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(uiState.currentScramble))
                                    viewModel.showBanner("Scramble copied.")
                                }
                            },
                            enabled = uiState.currentScramble.isNotBlank(),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy scramble", tint = colors.icon, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { viewModel.generateNewScramble() },
                            enabled = !uiState.scrambleLoading,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timer_new_scramble_button"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "New scramble", tint = colors.icon, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                val lastSolve = uiState.solves.firstOrNull()
                val penaltyAndUndoControls: @Composable () -> Unit = {
                    if (lastSolve != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PenaltyQuickButton("OK", lastSolve.penalty == SolvePenalty.NONE, colors) {
                                viewModel.setPenaltyForLastSolve(SolvePenalty.NONE)
                            }
                            PenaltyQuickButton("+2", lastSolve.penalty == SolvePenalty.PLUS_TWO, colors) {
                                viewModel.setPenaltyForLastSolve(SolvePenalty.PLUS_TWO)
                            }
                            PenaltyQuickButton("DNF", lastSolve.penalty == SolvePenalty.DNF, colors) {
                                viewModel.setPenaltyForLastSolve(SolvePenalty.DNF)
                            }
                            IconButton(
                                onClick = { confirmUndoLast = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("timer_undo_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo last solve", tint = colors.icon, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { confirmDeleteLast = true },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete last solve", tint = colors.icon, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else {
                        Text(
                            text = if (uiState.settings.inspectionEnabled) "Tap to inspect · Hold to start" else "Hold to start",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }

                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
                ) {
                    if (maxWidth < 460.dp && lastSolve != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                scrambleControls()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                penaltyAndUndoControls()
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            scrambleControls()
                            penaltyAndUndoControls()
                        }
                    }
                }
            }
        }
    }

    if (showEventDialog) {
        EventPickerDialog(
            selectedEvent = uiState.activeEvent,
            onSelect = { viewModel.selectEvent(it) },
            onDismiss = { showEventDialog = false },
        )
    }

    if (showSessionDialog) {
        SessionManagerDialog(
            event = uiState.activeEvent,
            sessions = uiState.sessions,
            activeSession = uiState.activeSession,
            onSelectSession = { viewModel.selectSession(it) },
            onCreateSession = { viewModel.createSession(it) },
            onRenameSession = { id, name -> viewModel.renameSession(id, name) },
            onSetDefault = { viewModel.setDefaultSession(it) },
            onDeleteSession = { viewModel.deleteSession(it) },
            onDismiss = { showSessionDialog = false },
        )
    }

    if (confirmDeleteLast) {
        val target = uiState.solves.firstOrNull()
        AlertDialog(
            onDismissRequest = { confirmDeleteLast = false },
            title = { Text("Delete last solve?") },
            text = {
                Text(
                    target?.let {
                        "Delete ${TimeFormatter.format(it.rawTimeMs, uiState.settings.precision, it.penalty)} from ${uiState.activeSession?.name ?: "this session"}?"
                    } ?: "Delete last solve?",
                )
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        target?.let { viewModel.deleteSolve(it.id) }
                        confirmDeleteLast = false
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteLast = false }) { Text("Cancel") }
            },
        )
    }

    if (confirmUndoLast) {
        val target = uiState.solves.firstOrNull()
        AlertDialog(
            onDismissRequest = { confirmUndoLast = false },
            title = { Text("Undo last solve?") },
            text = {
                Text(
                    target?.let {
                        "Remove ${TimeFormatter.format(it.rawTimeMs, uiState.settings.precision, it.penalty)} and reset the timer display?"
                    } ?: "Remove the most recent solve?",
                )
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        viewModel.undoLastSolve()
                        confirmUndoLast = false
                    },
                ) { Text("Undo") }
            },
            dismissButton = {
                TextButton(onClick = { confirmUndoLast = false }) { Text("Cancel") }
            },
        )
    }

    if (showMenuSheet) {
        TimerMenuSheet(
            uiState = uiState,
            onDismiss = { showMenuSheet = false },
            onNewScramble = { viewModel.generateNewScramble() },
            onPrevScramble = { viewModel.stepBackScramble() },
            onNextScramble = { viewModel.stepForwardScramble() },
            onSelectScrambleIndex = { idx -> viewModel.selectScrambleAtIndex(idx) },
            onOpenEventDialog = { showEventDialog = true },
            onOpenSessionDialog = { showSessionDialog = true },
            onOpenHistory = { onOpenHistory(0) },
            onOpenStats = { onOpenHistory(1) },
            onOpenTimerCustomize = onOpenCustomize,
            onOpenGlobalThemeEditor = onOpenThemeEditor,
            onOpenTimerSettings = onOpenSettings,
            onOpenAssistant = onOpenAssistant,
            onOpenPlayground = onOpenPlayground,
            onOpenCameraTimer = onOpenCameraTimer,
            onOpenAutoTrackSettings = onOpenAutoTrackSettings,
            onOpenExternalTimer = onOpenExternalTimer,
            externalTimerStatusLabel = externalTimerStatusLabel,
            onToggleFullscreen = {
                viewModel.updateSettings { it.copy(fullscreenMode = !it.fullscreenMode) }
            },
            onUpdateStyle = { transform -> viewModel.updateStyle(transform) },
        )
    }
}

@Composable
private fun PenaltyQuickButton(
    label: String,
    selected: Boolean,
    colors: ResolvedTimerColors,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (selected) colors.accent else colors.panel,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.heightIn(min = 48.dp).testTag("timer_penalty_$label"),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.background else colors.timerText,
            )
        }
    }
}
