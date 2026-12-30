package com.example.timer.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.personalization.AppBackgroundType
import com.example.personalization.OutlinedHudText
import com.example.personalization.PersonalizationColorMath
import com.example.personalization.applyUiStyleBlend
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimerPhase
import com.example.ui.theme.LocalAppThemeConfig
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
    onOpenMusicPlayer: () -> Unit = {},
    onOpenConfigArchive: () -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    externalTimerStatusLabel: String? = null,
    onExternalKeyEvent: ((android.view.KeyEvent) -> Boolean)? = null,
) {
    val style = uiState.settings.style
    val colors = resolveTimerColors(style)
    val themeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT
    val phase = uiState.snapshot.phase
    val isTimingOrHolding = phase == TimerPhase.RUNNING || phase == TimerPhase.READY
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isUiHidden by rememberSaveable { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showSessionDialog by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var confirmDeleteLast by remember { mutableStateOf(false) }
    var confirmUndoLast by remember { mutableStateOf(false) }
    val isModalOpen = showEventDialog || showSessionDialog || showMenuSheet || showOverflowMenu || confirmDeleteLast || confirmUndoLast

    BackHandler(enabled = isUiHidden && !isModalOpen) {
        isUiHidden = false
    }

    LaunchedEffect(isModalOpen) {
        if (isModalOpen && phase == TimerPhase.READY) {
            viewModel.onTimerPressUp(cancelled = true)
        }
    }

    LaunchedEffect(uiState.settings.fullscreenMode, isUiHidden) {
        onFullscreenChanged(uiState.settings.fullscreenMode || isUiHidden)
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
        // Top control bar (hidden while running/ready; compact closed-eye header when UI is hidden)
        if (!isTimingOrHolding) {
            if (isUiHidden) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Xs),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (hasActiveWallpaper) {
                            colors.controlBar.copy(alpha = 0.36f)
                        } else {
                            colors.panel
                        },
                        border = BorderStroke(0.8.dp, colors.border.copy(alpha = 0.65f)),
                        shape = MaterialTheme.shapes.small,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        IconButton(
                            onClick = { isUiHidden = false },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("timer_hide_toggle_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = "Show timer controls",
                                tint = colors.icon,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            } else {
                val barBaseColor = when {
                    !themeCfg.useDefaultPalette -> MaterialTheme.colorScheme.surfaceContainerLow
                    hasActiveWallpaper -> colors.controlBar.copy(alpha = 0.40f)
                    else -> colors.controlBar
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Xs)
                        .applyUiStyleBlend(
                            config = themeCfg,
                            baseColor = barBaseColor,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            borderColor = if (themeCfg.useDefaultPalette) colors.border else MaterialTheme.colorScheme.outlineVariant,
                            maxCornerDp = 24f,
                            suppressShadow = hasActiveWallpaper,
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SwiftCubeSpacing.Sm, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            onClick = { showEventDialog = true },
                            color = colors.panel,
                            border = BorderStroke(style.borderWidthDp.coerceAtLeast(0.5f).dp, colors.border),
                            shape = MaterialTheme.shapes.small,
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timer_event_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                OutlinedHudText(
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
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                            modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp).testTag("timer_session_button"),
                        ) {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 10.dp)) {
                                OutlinedHudText(
                                    text = uiState.activeSession?.name ?: "Session",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.timerText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = { isUiHidden = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("timer_hide_toggle_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = "Hide extra timer controls",
                                tint = colors.icon,
                                modifier = Modifier.size(20.dp),
                            )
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
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("timer_quick_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Timer settings",
                                tint = colors.icon,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("timer_menu_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "More timer options",
                                    tint = colors.icon,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (uiState.settings.fullscreenMode) "Exit Fullscreen" else "Fullscreen Mode") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (uiState.settings.fullscreenMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.updateSettings { it.copy(fullscreenMode = !it.fullscreenMode) }
                                    },
                                    modifier = Modifier.testTag("timer_fullscreen_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Music Player") },
                                    leadingIcon = { Icon(Icons.Outlined.MusicNote, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenMusicPlayer()
                                    },
                                    modifier = Modifier.testTag("timer_overflow_music"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Config & Archive") },
                                    leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenConfigArchive()
                                    },
                                    modifier = Modifier.testTag("timer_overflow_config"),
                                )
                                DropdownMenuItem(
                                    text = { Text("What's New") },
                                    leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenChangelog()
                                    },
                                    modifier = Modifier.testTag("timer_overflow_changelog"),
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Statistics") },
                                    leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenHistory(1)
                                    },
                                    modifier = Modifier.testTag("timer_stats_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Solve History") },
                                    leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenHistory(0)
                                    },
                                    modifier = Modifier.testTag("timer_history_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Customize Timer") },
                                    leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenCustomize()
                                    },
                                    modifier = Modifier.testTag("timer_customize_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Timer Settings") },
                                    leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenSettings()
                                    },
                                    modifier = Modifier.testTag("timer_settings_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Full Timer Menu") },
                                    leadingIcon = { Icon(Icons.Outlined.Menu, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showMenuSheet = true
                                    },
                                    modifier = Modifier.testTag("timer_overflow_full_menu"),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Transient status banner
        uiState.statusBanner?.let { banner ->
            Surface(color = colors.panel, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedHudText(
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

        val activeLastSolve = uiState.lastSavedSolveId?.let { savedId ->
            uiState.solves.firstOrNull { it.id == savedId }
        }
        if (phase == TimerPhase.IDLE && activeLastSolve != null) {
            QuickSolvePenaltyBar(
                currentPenalty = activeLastSolve.penalty,
                isLocked = activeLastSolve.isLocked,
                onTogglePenalty = { viewModel.togglePenaltyForLastSolve(it) },
                onRequestDelete = { confirmDeleteLast = true },
                plusTwoTestTag = "timer_quick_plus2",
                dnfTestTag = "timer_quick_dnf",
                deleteTestTag = "timer_quick_delete",
                compact = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Md, vertical = 2.dp),
            )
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
                onToggleBestLock = { bestId -> viewModel.toggleSolveLock(bestId) },
                isUiHidden = isUiHidden,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Bottom quick-action control bar (slim, single clean row, hidden during inspection/solving/hidden mode)
        if (!isUiHidden && !isTimingOrHolding && phase != TimerPhase.INSPECTION) {
            val bottomBaseColor = when {
                !themeCfg.useDefaultPalette -> MaterialTheme.colorScheme.surfaceContainerLow
                hasActiveWallpaper -> colors.controlBar.copy(alpha = 0.36f)
                else -> colors.controlBar
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Md, vertical = 2.dp)
                    .applyUiStyleBlend(
                        config = themeCfg,
                        baseColor = bottomBaseColor,
                        primaryColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = MaterialTheme.colorScheme.secondary,
                        borderColor = if (themeCfg.useDefaultPalette) colors.border else MaterialTheme.colorScheme.outlineVariant,
                        maxCornerDp = 20f,
                        suppressShadow = hasActiveWallpaper,
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Xs, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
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

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedHudText(
                            text = if (uiState.settings.inspectionEnabled) "Tap inspect · Hold" else "Hold to start",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        if (uiState.solves.isNotEmpty()) {
                            IconButton(
                                onClick = { confirmUndoLast = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("timer_undo_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo last solve", tint = colors.icon, modifier = Modifier.size(18.dp))
                            }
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
        val target = uiState.lastSavedSolveId?.let { savedId ->
            uiState.solves.firstOrNull { it.id == savedId }
        } ?: uiState.solves.firstOrNull()
        val locked = target?.isLocked == true
        AlertDialog(
            onDismissRequest = { confirmDeleteLast = false },
            title = { Text(if (locked) "Solve is locked" else "Delete last solve?") },
            text = {
                Text(
                    if (locked && target != null) {
                        "${TimeFormatter.format(target.rawTimeMs, uiState.settings.precision, target.penalty)} is locked to protect it from accidental deletion. Unlock it first if you want to delete it."
                    } else {
                        target?.let {
                            "Delete ${TimeFormatter.format(it.rawTimeMs, uiState.settings.precision, it.penalty)} from ${uiState.activeSession?.name ?: "this session"}?"
                        } ?: "Delete last solve?"
                    },
                )
            },
            confirmButton = {
                if (locked && target != null) {
                    OutlinedButton(
                        onClick = {
                            viewModel.toggleSolveLock(target.id)
                            confirmDeleteLast = false
                        },
                    ) { Text("Unlock solve") }
                } else {
                    OutlinedButton(
                        onClick = {
                            target?.let { viewModel.deleteSolve(it.id) }
                            confirmDeleteLast = false
                        },
                    ) { Text("Delete") }
                }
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
            onOpenMusicPlayer = onOpenMusicPlayer,
            onOpenConfigArchive = onOpenConfigArchive,
            onOpenChangelog = onOpenChangelog,
            externalTimerStatusLabel = externalTimerStatusLabel,
            onToggleFullscreen = {
                viewModel.updateSettings { it.copy(fullscreenMode = !it.fullscreenMode) }
            },
            onUpdateSettingsInspection = { enabled ->
                viewModel.updateSettings { it.copy(inspectionEnabled = enabled) }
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
    val selectedTextColor = remember(colors.accent) {
        Color(PersonalizationColorMath.computeOnAccentArgb(colors.accent.toArgb().toLong()).toInt())
    }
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
                color = if (selected) selectedTextColor else colors.timerText,
            )
        }
    }
}
