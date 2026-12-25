package com.example.solver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.playground.StyledCubeDiagram2D
import com.example.timer.cube.CubeState
import com.example.timer.model.CubeEvent
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun SolverScreen(
    uiState: SolverUiState,
    viewModel: SolverViewModel,
    appearance: CubeAppearanceConfig,
    playgroundCubeState: CubeState?,
    timerEvent: CubeEvent?,
    timerScramble: String,
    onSendStateToPlayground: (CubeState) -> Unit,
    onOpenAssistant: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCubeState = if (uiState.selectedTab == SolverTab.SOLUTION && uiState.originalSolvedState != null) {
        uiState.playbackState
    } else {
        uiState.inputState
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Monochrome header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("solver_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cube Solver",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${uiState.cubeSize}×${uiState.cubeSize} · ${if (uiState.solutionVerified && uiState.solutionMoves.isNotEmpty()) "${uiState.solutionMoves.size} moves verified" else "2×2 & 3×3 verified engines"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onOpenAssistant,
                modifier = Modifier.testTag("solver_open_assistant"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Open Offline Assistant",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
            val viewportHeight = (maxHeight * 0.38f).coerceIn(190.dp, 310.dp)

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1.0f)
                            .fillMaxHeight()
                            .padding(SwiftCubeSpacing.Md),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        SolverCubeViewport(
                            cubeState = activeCubeState,
                            uiState = uiState,
                            appearance = appearance,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        SolverSizeSelector(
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
                    Column(modifier = Modifier.weight(1.0f).fillMaxHeight()) {
                        SolverTabStrip(
                            selectedTab = uiState.selectedTab,
                            onSelectTab = viewModel::selectTab,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(SwiftCubeSpacing.Base),
                        ) {
                            SolverTabContent(
                                uiState = uiState,
                                viewModel = viewModel,
                                appearance = appearance,
                                playgroundCubeState = playgroundCubeState,
                                timerEvent = timerEvent,
                                timerScramble = timerScramble,
                                onSendStateToPlayground = onSendStateToPlayground,
                            )
                            Spacer(Modifier.height(SwiftCubeSpacing.Lg))
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    SolverCubeViewport(
                        cubeState = activeCubeState,
                        uiState = uiState,
                        appearance = appearance,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm),
                    )
                    SolverSizeSelector(
                        selectedSize = uiState.cubeSize,
                        onSelectSize = viewModel::selectCubeSize,
                        modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Md),
                    )
                    Spacer(Modifier.height(SwiftCubeSpacing.Xs))
                    SolverTabStrip(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = viewModel::selectTab,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        SolverTabContent(
                            uiState = uiState,
                            viewModel = viewModel,
                            appearance = appearance,
                            playgroundCubeState = playgroundCubeState,
                            timerEvent = timerEvent,
                            timerScramble = timerScramble,
                            onSendStateToPlayground = onSendStateToPlayground,
                        )
                        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
                    }
                }
            }
        }
    }
}

@Composable
private fun SolverCubeViewport(
    cubeState: CubeState,
    uiState: SolverUiState,
    appearance: CubeAppearanceConfig,
    viewModel: SolverViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape = MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = uiState.highlightedFace?.let { "Highlight: ${it.notationChar} face" } ?: "Drag to orbit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row {
                IconButton(
                    onClick = viewModel::toggle2DNet,
                    modifier = Modifier.testTag("solver_toggle_2d"),
                ) {
                    Icon(
                        imageVector = if (uiState.show2DNet) Icons.Outlined.ViewInAr else Icons.Outlined.GridView,
                        contentDescription = if (uiState.show2DNet) "Show 3D cube" else "Show 2D net",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = { viewModel.resetCamera(appearance) },
                    modifier = Modifier.testTag("solver_reset_camera"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = "Reset camera",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (uiState.show2DNet) {
                StyledCubeDiagram2D(
                    cubeState = cubeState,
                    appearance = appearance,
                    highlightedFace = uiState.highlightedFace,
                )
            } else {
                InteractiveCube3D(
                    cubeState = cubeState,
                    appearance = appearance,
                    cameraState = uiState.cameraState,
                    onCameraChanged = viewModel::updateCamera,
                    interactionMode = CubeInteractionMode.ORBIT,
                    activeAnimation = uiState.activeAnimation,
                    highlightedFace = uiState.highlightedFace,
                )
            }
        }
    }
}

@Composable
private fun SolverSizeSelector(
    selectedSize: Int,
    onSelectSize: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(2, 3).forEach { size ->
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
                    .weight(1f)
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("solver_size_$size"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${size}×${size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Text(
            text = "4×4+ later",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun SolverTabStrip(
    selectedTab: SolverTab,
    onSelectTab: (SolverTab) -> Unit,
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            SolverTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("solver_tab_${tab.name.lowercase()}"),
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
private fun SolverTabContent(
    uiState: SolverUiState,
    viewModel: SolverViewModel,
    appearance: CubeAppearanceConfig,
    playgroundCubeState: CubeState?,
    timerEvent: CubeEvent?,
    timerScramble: String,
    onSendStateToPlayground: (CubeState) -> Unit,
) {
    when (uiState.selectedTab) {
        SolverTab.INPUT -> SolverManualInputTab(
            uiState = uiState,
            appearance = appearance,
            timerEvent = timerEvent,
            timerScramble = timerScramble,
            playgroundAvailable = playgroundCubeState != null && playgroundCubeState.size in 2..3,
            onSelectFace = viewModel::selectFace,
            onSelectColor = viewModel::selectPaintColor,
            onPaintSticker = viewModel::paintSticker,
            onUndoPaint = viewModel::undoPaint,
            onResetSolved = viewModel::resetInputToSolved,
            onLoadPlayground = { playgroundCubeState?.let(viewModel::loadFromPlayground) },
            onLoadScramble = { viewModel.loadFromScramble(timerEvent, timerScramble) },
            onSolve = viewModel::solveCurrentCube,
        )
        SolverTab.SCAN -> CameraScannerTab(
            uiState = uiState,
            appearance = appearance,
            onLiveSamplesUpdated = viewModel::updateLiveScanSamples,
            onCycleSample = viewModel::cyclePendingScanSticker,
            onConfirmFace = viewModel::confirmScannedFace,
            onSelectScanFaceIndex = viewModel::selectScanFaceIndex,
            onResetScan = viewModel::resetScanProgress,
        )
        SolverTab.SOLUTION -> SolverSolutionTab(
            uiState = uiState,
            onSolve = viewModel::solveCurrentCube,
            onTogglePlay = viewModel::togglePlayback,
            onPrev = viewModel::stepPrev,
            onNext = viewModel::stepNext,
            onRestart = viewModel::restartPlayback,
            onJumpToStep = viewModel::jumpToStep,
            onSpeedChanged = viewModel::setPlaybackSpeedMs,
            onExplanationModeChanged = viewModel::setExplanationMode,
            onSaveSolution = viewModel::saveCurrentSolution,
            onSendToPlayground = {
                val target = uiState.originalSolvedState ?: uiState.inputState
                onSendStateToPlayground(target)
            },
        )
        SolverTab.HISTORY -> SolverHistoryTab(
            uiState = uiState,
            appearance = appearance,
            onReopen = { viewModel.reopenSolution(it, autoPlay = false) },
            onReplay = { viewModel.reopenSolution(it, autoPlay = true) },
            onRename = viewModel::renameSolution,
            onDelete = viewModel::deleteSolution,
        )
    }
}
