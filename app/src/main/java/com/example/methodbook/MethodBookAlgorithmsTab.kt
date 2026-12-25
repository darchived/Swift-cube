package com.example.methodbook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
internal fun MethodBookAlgorithmsTab(
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    modifier: Modifier = Modifier,
) {
    val stages = MethodBookCatalog.algorithms.map { it.stageTag }.distinct()
    val filtered = MethodBookCatalog.algorithms.filter { alg ->
        val matchesQuery = uiState.algorithmSearch.isBlank() ||
            alg.name.contains(uiState.algorithmSearch, ignoreCase = true) ||
            alg.notation.contains(uiState.algorithmSearch, ignoreCase = true) ||
            alg.purpose.contains(uiState.algorithmSearch, ignoreCase = true) ||
            alg.shapeGroup.contains(uiState.algorithmSearch, ignoreCase = true) ||
            alg.stageTag.contains(uiState.algorithmSearch, ignoreCase = true)
        val matchesMethod = uiState.algorithmMethodFilter == null || alg.methodId == uiState.algorithmMethodFilter
        val matchesSubTrack = uiState.algorithmSubTrackFilter == null || alg.subTrack == uiState.algorithmSubTrackFilter
        val matchesStage = uiState.algorithmStageFilter == null || alg.stageTag == uiState.algorithmStageFilter
        val matchesTwoLook = !uiState.algorithmTwoLookOnly || alg.isTwoLook
        val matchesFav = !uiState.algorithmFavoritesOnly || alg.id in uiState.progress.favoriteAlgorithmIds
        matchesQuery && matchesMethod && matchesSubTrack && matchesStage && matchesTwoLook && matchesFav
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        OutlinedTextField(
            value = uiState.algorithmSearch,
            onValueChange = viewModel::updateAlgorithmSearch,
            label = { Text("Search OLL 1–57, PLL, triggers, shape groups") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("alg_search_input"),
        )

        // Filter row: Favorites + 2-Look + Methods
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            FilterChipButton(
                label = "Favorites (${uiState.progress.favoriteAlgorithmIds.size})",
                selected = uiState.algorithmFavoritesOnly,
                tag = "alg_filter_favorites",
                onClick = viewModel::toggleAlgorithmFavoritesFilter,
            )
            FilterChipButton(
                label = "2-Look Core",
                selected = uiState.algorithmTwoLookOnly,
                tag = "alg_filter_twolook",
                onClick = viewModel::toggleAlgorithmTwoLookOnly,
            )
            FilterChipButton(
                label = "All Methods",
                selected = uiState.algorithmMethodFilter == null,
                tag = "alg_filter_method_all",
                onClick = { viewModel.setAlgorithmMethodFilter(null) },
            )
            MethodBookCatalog.orderedMethods.forEach { method ->
                FilterChipButton(
                    label = "${method.orderIndex}. ${method.title}",
                    selected = uiState.algorithmMethodFilter == method,
                    tag = "alg_filter_method_${method.id}",
                    onClick = { viewModel.setAlgorithmMethodFilter(method) },
                )
            }
        }

        // Stage filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            FilterChipButton(
                label = "All Stages",
                selected = uiState.algorithmStageFilter == null,
                tag = "alg_filter_stage_all",
                onClick = { viewModel.setAlgorithmStageFilter(null) },
            )
            stages.forEach { stage ->
                FilterChipButton(
                    label = stage,
                    selected = uiState.algorithmStageFilter == stage,
                    tag = "alg_filter_stage_$stage",
                    onClick = { viewModel.setAlgorithmStageFilter(stage) },
                )
            }
        }

        SectionHeader(
            title = "Verified Library",
            trailing = "${filtered.size} / ${MethodBookCatalog.algorithms.size}",
        )

        if (filtered.isEmpty()) {
            HairlinePanel {
                Text(
                    text = "No algorithms match your current filters. Clear search or switch method/stage filters.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                )
            }
        } else {
            HairlinePanel {
                filtered.forEachIndexed { idx, alg ->
                    val isFav = alg.id in uiState.progress.favoriteAlgorithmIds
                    val isSaved = alg.id in uiState.progress.savedAlgorithmIds
                    val isPracticed = alg.id in uiState.progress.practicedAlgorithmIds
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.openAlgorithmDetail(alg.id) }
                                .testTag("alg_card_${alg.id}")
                                .padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (isPracticed) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Practiced",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = alg.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { viewModel.toggleFavoriteAlgorithm(alg.id) },
                                        modifier = Modifier.testTag("alg_fav_${alg.id}"),
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                            contentDescription = if (isFav) "Unfavorite" else "Favorite",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleSavedAlgorithm(alg.id) },
                                        modifier = Modifier.testTag("alg_save_${alg.id}"),
                                    ) {
                                        Icon(
                                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = if (isSaved) "Remove saved algorithm" else "Save algorithm",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = alg.notation,
                                style = MonoMetricStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = alg.purpose,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val metaBadges = buildList {
                                add(alg.methodId.title)
                                add(alg.stageTag)
                                if (alg.shapeGroup.isNotBlank()) add(alg.shapeGroup)
                                if (alg.isTwoLook) add("2-Look")
                                if (alg.probabilityLabel != null) add("Prob ${alg.probabilityLabel}")
                                add(alg.difficulty)
                                add("${alg.cubeSize}×${alg.cubeSize}")
                            }.joinToString(" · ")
                            Text(
                                text = metaBadges,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (idx < filtered.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
    }
}

@Composable
internal fun AlgorithmDetailWorkspace(
    alg: AlgorithmEntry,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
    appearance: CubeAppearanceConfig,
    modifier: Modifier = Modifier,
) {
    BackHandler { viewModel.closeAlgorithmDetail() }
    val isFav = alg.id in uiState.progress.favoriteAlgorithmIds
    val isPracticed = alg.id in uiState.progress.practicedAlgorithmIds

    val nextAlgGuideMove = if (uiState.activeAlgorithmPracticeMode) {
        uiState.algMoves.getOrNull(uiState.algPracticeIndex)
    } else {
        uiState.algMoves.getOrNull(uiState.algStepIndex)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = SwiftCubeSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = viewModel::closeAlgorithmDetail,
                modifier = Modifier.testTag("alg_detail_back"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to algorithms")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alg.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${alg.methodId.title} · ${alg.stageTag}${alg.probabilityLabel?.let { " · $it" } ?: ""}${if (isPracticed) " · Practiced" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { viewModel.toggleFavoriteAlgorithm(alg.id) },
                modifier = Modifier.testTag("alg_detail_fav"),
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorite algorithm",
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 680.dp
            val viewportHeight = (maxHeight * 0.36f).coerceIn(180.dp, 290.dp)

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(SwiftCubeSpacing.Md)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
                    ) {
                        InteractiveCube3D(
                            cubeState = uiState.algCubeState,
                            appearance = appearance,
                            cameraState = uiState.cameraState,
                            onCameraChanged = viewModel::updateCamera,
                            interactionMode = CubeInteractionMode.ORBIT,
                            activeAnimation = uiState.activeAnimation,
                            highlightedFace = uiState.highlightedFace,
                            showFaceLabels = uiState.showFaceLabels,
                            guideMove = nextAlgGuideMove,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        AlgorithmDetailControls(alg, uiState, viewModel)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight)
                            .padding(horizontal = SwiftCubeSpacing.Md, vertical = SwiftCubeSpacing.Sm)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
                    ) {
                        InteractiveCube3D(
                            cubeState = uiState.algCubeState,
                            appearance = appearance,
                            cameraState = uiState.cameraState,
                            onCameraChanged = viewModel::updateCamera,
                            interactionMode = CubeInteractionMode.ORBIT,
                            activeAnimation = uiState.activeAnimation,
                            highlightedFace = uiState.highlightedFace,
                            showFaceLabels = uiState.showFaceLabels,
                            guideMove = nextAlgGuideMove,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(SwiftCubeSpacing.Base),
                    ) {
                        AlgorithmDetailControls(alg, uiState, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlgorithmDetailControls(
    alg: AlgorithmEntry,
    uiState: MethodBookUiState,
    viewModel: MethodBookViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Mode switcher: Watch vs Practice
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            listOf(false to "Watch 3D Demo", true to "Practice Moves").forEach { (isPractice, label) ->
                val selected = uiState.activeAlgorithmPracticeMode == isPractice
                Surface(
                    onClick = { viewModel.setAlgorithmPracticeMode(isPractice) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag(if (isPractice) "alg_mode_practice" else "alg_mode_watch"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = alg.notation,
                    style = MonoMetricStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = alg.purpose,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Why it works: ${alg.explanation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Recognition: ${alg.recognitionCue}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!uiState.activeAlgorithmPracticeMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                OutlinedButton(
                    onClick = viewModel::restartAlgorithmDemo,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("alg_demo_restart"),
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = "Restart", modifier = Modifier.size(18.dp))
                }
                Button(
                    onClick = viewModel::toggleAlgorithmPlay,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("alg_demo_play"),
                ) {
                    Icon(
                        imageVector = if (uiState.algPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(if (uiState.algPlaying) "Pause" else "Replay (${uiState.algStepIndex}/${uiState.algMoves.size})")
                }
                OutlinedButton(
                    onClick = viewModel::stepAlgorithmNext,
                    enabled = uiState.algStepIndex < uiState.algMoves.size,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("alg_demo_next"),
                ) {
                    Icon(Icons.Outlined.FastForward, contentDescription = "Next step", modifier = Modifier.size(18.dp))
                }
            }
        } else {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = uiState.algPracticeFeedback ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (uiState.algPracticeLastWasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    val uniqueTokens = (uiState.algMoves.map { it.raw } + listOf("U", "U'", "R", "R'", "F", "F'"))
                        .distinct()
                    MovePadGrid(
                        tokens = uniqueTokens,
                        enabled = !uiState.algPracticeCompleted,
                        tagPrefix = "alg_practice_move_",
                        onMove = viewModel::performAlgorithmPracticeMove,
                    )
                }
            }
        }
        Spacer(Modifier.height(SwiftCubeSpacing.Lg))
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
