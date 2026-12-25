package com.example.playground

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.timer.model.CubeEvent
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun PlaygroundScreen(
    uiState: PlaygroundUiState,
    viewModel: PlaygroundViewModel,
    timerEvent: CubeEvent?,
    timerScramble: String,
    onOpenAppearance: () -> Unit,
    onOpenAssistant: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSendToSolver: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Minimal monochrome header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("playground_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "3D Playground",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${uiState.cubeSize}×${uiState.cubeSize} · ${if (uiState.isSolved) "Solved" else "${uiState.historyCursor} moves"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onSendToSolver != null) {
                IconButton(
                    onClick = onSendToSolver,
                    modifier = Modifier.testTag("playground_send_to_solver"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Extension,
                        contentDescription = "Send Cube to Solver",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            IconButton(
                onClick = onOpenAssistant,
                modifier = Modifier.testTag("playground_open_assistant"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Open Offline Assistant",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onOpenAppearance,
                modifier = Modifier.testTag("playground_open_appearance"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = "Cube Appearance Settings",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Honest feedback banner
        if (uiState.bannerMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SwiftCubeSpacing.Base, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.bannerMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::dismissBanner) {
                        Text("OK")
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp
            val viewportHeight = (maxHeight * 0.43f).coerceIn(220.dp, 360.dp)

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left: Interactive 3D cube viewport
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                            .padding(SwiftCubeSpacing.Md),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        PlaygroundCubeViewport(
                            uiState = uiState,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        CubeSizeSelectorRow(
                            selectedSize = uiState.cubeSize,
                            onSelectSize = viewModel::selectCubeSize,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    // Right: Workspace tabs
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight(),
                    ) {
                        PlaygroundTabStrip(
                            selectedTab = uiState.selectedTab,
                            onSelectTab = viewModel::selectTab,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(SwiftCubeSpacing.Base),
                        ) {
                            PlaygroundWorkspaceContent(
                                uiState = uiState,
                                viewModel = viewModel,
                                timerEvent = timerEvent,
                                timerScramble = timerScramble,
                            )
                            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Lg))
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    PlaygroundCubeViewport(
                        uiState = uiState,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm),
                    )
                    CubeSizeSelectorRow(
                        selectedSize = uiState.cubeSize,
                        onSelectSize = viewModel::selectCubeSize,
                        modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Md),
                    )
                    Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xs))
                    PlaygroundTabStrip(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = viewModel::selectTab,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        PlaygroundWorkspaceContent(
                            uiState = uiState,
                            viewModel = viewModel,
                            timerEvent = timerEvent,
                            timerScramble = timerScramble,
                        )
                        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Lg))
                    }
                }
            }
        }
    }

    uiState.exportedStateJson?.let { json ->
        AlertDialog(
            onDismissRequest = viewModel::clearExportedStateJson,
            title = { Text("Exported Cube State") },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = MonoCodeStyle,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(json))
                    viewModel.clearExportedStateJson()
                }) { Text("Copy & Close") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::clearExportedStateJson) { Text("Close") }
            },
        )
    }
}

@Composable
private fun PlaygroundCubeViewport(
    uiState: PlaygroundUiState,
    viewModel: PlaygroundViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape = MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium),
    ) {
        // Compact camera & interaction toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CubeInteractionMode.entries.forEach { mode ->
                    val selected = uiState.interactionMode == mode
                    Surface(
                        onClick = { viewModel.setInteractionMode(mode) },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("mode_chip_${mode.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (mode == CubeInteractionMode.ORBIT) Icons.Outlined.ViewInAr else Icons.Outlined.TouchApp,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.zoomBy(-0.15f) },
                    modifier = Modifier.testTag("camera_zoom_out"),
                ) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { viewModel.zoomBy(0.15f) },
                    modifier = Modifier.testTag("camera_zoom_in"),
                ) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = viewModel::toggle2DNet,
                    modifier = Modifier.testTag("camera_toggle_2d"),
                ) {
                    Icon(
                        imageVector = if (uiState.show2DNet) Icons.Outlined.ViewInAr else Icons.Outlined.GridView,
                        contentDescription = if (uiState.show2DNet) "Show 3D cube" else "Show 2D net",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = viewModel::resetCamera,
                    modifier = Modifier.testTag("camera_reset"),
                ) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset camera", modifier = Modifier.size(18.dp))
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (uiState.show2DNet) {
                StyledCubeDiagram2D(
                    cubeState = uiState.cubeState,
                    appearance = uiState.appearance,
                )
            } else {
                InteractiveCube3D(
                    cubeState = uiState.cubeState,
                    appearance = uiState.appearance,
                    cameraState = uiState.cameraState,
                    onCameraChanged = viewModel::updateCamera,
                    interactionMode = uiState.interactionMode,
                    activeAnimation = uiState.activeAnimation,
                    onGestureMove = viewModel::performMove,
                )
            }
        }
    }
}

@Composable
private fun CubeSizeSelectorRow(
    selectedSize: Int,
    onSelectSize: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
    ) {
        (2..7).forEach { size ->
            val selected = selectedSize == size
            Surface(
                onClick = { onSelectSize(size) },
                shape = MaterialTheme.shapes.small,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("cube_size_$size"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = "${size}×${size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaygroundTabStrip(
    selectedTab: PlaygroundTab,
    onSelectTab: (PlaygroundTab) -> Unit,
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            PlaygroundTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("playground_tab_${tab.name.lowercase()}"),
                ) {
                    Surface(
                        onClick = { onSelectTab(tab) },
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun PlaygroundWorkspaceContent(
    uiState: PlaygroundUiState,
    viewModel: PlaygroundViewModel,
    timerEvent: CubeEvent?,
    timerScramble: String,
) {
    when (uiState.selectedTab) {
        PlaygroundTab.MOVES -> MovesWorkspaceTab(
            uiState = uiState,
            onMoveToken = viewModel::performMoveToken,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onReset = viewModel::resetCubeToSolved,
        )
        PlaygroundTab.SCRAMBLE -> ScrambleWorkspaceTab(
            uiState = uiState,
            timerEvent = timerEvent,
            timerScramble = timerScramble,
            onLoadTimerScramble = viewModel::loadTimerScramble,
            onApplyAll = viewModel::applyLoadedScrambleAll,
            onTogglePlay = viewModel::toggleScramblePlayback,
            onPrev = viewModel::stepScramblePrev,
            onNext = viewModel::stepScrambleNext,
            onRestart = viewModel::restartScramblePlayback,
            onSpeedChanged = viewModel::setPlaybackSpeedMs,
            onResetCube = viewModel::resetCubeToSolved,
        )
        PlaygroundTab.ALGORITHMS -> AlgorithmsWorkspaceTab(
            uiState = uiState,
            onInputChanged = viewModel::updateAlgorithmInput,
            onExecuteAll = viewModel::executeAlgorithmAll,
            onTogglePlay = viewModel::toggleAlgorithmPlayback,
            onStepPrev = viewModel::stepAlgorithmPrev,
            onStepNext = viewModel::stepAlgorithmNext,
            onReverse = viewModel::reverseAlgorithmInput,
            onSave = viewModel::saveAlgorithm,
            onRename = viewModel::renameAlgorithm,
            onToggleFavorite = viewModel::toggleFavoriteAlgorithm,
            onDelete = viewModel::deleteAlgorithm,
            onLoadSaved = { viewModel.loadSavedAlgorithm(it, resetToSolved = false) },
            onReplaySaved = viewModel::replaySavedAlgorithm,
        )
        PlaygroundTab.HISTORY -> HistoryWorkspaceTab(
            uiState = uiState,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onJumpTo = viewModel::jumpToHistory,
            onReplayFromStart = viewModel::replayHistoryFromStart,
            onReset = viewModel::resetCubeToSolved,
            onExportState = viewModel::exportCubeStateJson,
            onRestoreState = viewModel::restoreCubeStateFromJson,
        )
    }
}
