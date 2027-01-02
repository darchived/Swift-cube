package com.example.training.trainer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playground.CubeAppearanceConfig
import com.example.playground.StyledCubeDiagram2D
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun TrainerAlgorithmsView(
    workspace: TrainerWorkspaceUiState,
    appearance: CubeAppearanceConfig,
    onSelectCollection: (TrainerAlgCollectionId) -> Unit,
    onBackToCollections: () -> Unit,
    onSelectGroupFilter: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenCase: (TrainerLessonSpec, List<TrainerLessonSpec>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = workspace.progress

    if (!workspace.isCollectionDetailOpen) {
        // HTML-aligned Collections Browse Grid
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            SectionHeader(
                title = "Algorithm Collections",
                trailing = "Select a collection",
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = if (maxWidth >= 680.dp) 3 else 2
                val rows = remember(cols) { TrainerAlgCollectionId.entries.chunked(cols) }
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    rows.forEach { rowCols ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            rowCols.forEach { col ->
                                val list = remember(col) { TrainerCatalog.lessonsForCollection(col) }
                                val done = list.count { it.id in progress.completedAlgCaseIds }
                                HairlinePanel(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        onClick = { onSelectCollection(col) },
                                        color = androidx.compose.ui.graphics.Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 112.dp)
                                            .testTag("trainer_alg_col_${col.name.lowercase()}"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = col.title,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                StatusTag(
                                                    label = "${list.size}",
                                                    active = done > 0,
                                                )
                                            }
                                            Text(
                                                text = col.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            LinearProgressIndicator(
                                                progress = {
                                                    if (list.isEmpty()) 0f else done.toFloat() / list.size.toFloat()
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp),
                                            )
                                            Text(
                                                text = "$done / ${list.size} mastered",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(cols - rowCols.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val activeCol = workspace.selectedAlgCollection
    val allInCol = remember(activeCol) { TrainerCatalog.lessonsForCollection(activeCol) }
    val groups = remember(activeCol) { TrainerCatalog.groupsForCollection(activeCol) }

    val filtered = remember(allInCol, workspace.selectedAlgGroupFilter, workspace.algSearchQuery) {
        val q = workspace.algSearchQuery.trim()
        allInCol.filter { item ->
            val groupOk = workspace.selectedAlgGroupFilter == null || item.groupLabel == workspace.selectedAlgGroupFilter
            val queryOk = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.codeBadge.contains(q, ignoreCase = true) ||
                item.solutionNotation.contains(q, ignoreCase = true) ||
                item.groupLabel.contains(q, ignoreCase = true)
            groupOk && queryOk
        }
    }

    val colCompletedCount = allInCol.count { it.id in progress.completedAlgCaseIds }
    val groupedFiltered = remember(filtered) {
        filtered.groupBy { it.groupLabel }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
    ) {
        // HTML-style "← Collections" back toolbar
        OutlinedButton(
            onClick = onBackToCollections,
            modifier = Modifier
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("trainer_alg_back_collections"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back to collections",
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text("Collections")
        }

        // Collection header + progress bar + search + group filter chips
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeCol.title} (${allInCol.size} Cases)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = activeCol.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusTag(
                        label = "$colCompletedCount/${allInCol.size}",
                        active = colCompletedCount > 0,
                    )
                }

                LinearProgressIndicator(
                    progress = {
                        if (allInCol.isEmpty()) 0f else colCompletedCount.toFloat() / allInCol.size.toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )

                OutlinedTextField(
                    value = workspace.algSearchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search ${activeCol.title} by code, group, or moves...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (workspace.algSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trainer_alg_search"),
                )

                if (groups.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        GroupFilterChip(
                            label = "All (${allInCol.size})",
                            selected = workspace.selectedAlgGroupFilter == null,
                            onClick = { onSelectGroupFilter(null) },
                            tag = "trainer_alg_group_all",
                        )
                        groups.forEach { group ->
                            GroupFilterChip(
                                label = group,
                                selected = workspace.selectedAlgGroupFilter == group,
                                onClick = { onSelectGroupFilter(group) },
                                tag = "trainer_alg_group_${group.lowercase().replace(" ", "_")}",
                            )
                        }
                    }
                }
            }
        }

        // Grouped Case Grid matching HTML reference sections (e.g. Step 1 / Step 2, Edge cases / Adjacent / G Perms / Diagonal)
        if (filtered.isEmpty()) {
            HairlinePanel {
                Text(
                    text = "No cases match \"${workspace.algSearchQuery}\". Clear search or group filter to see all ${allInCol.size} cases.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                )
            }
        } else {
            groupedFiltered.forEach { (sectionTitle, sectionItems) ->
                SectionHeader(
                    title = sectionTitle,
                    trailing = "${sectionItems.size} ${if (sectionItems.size == 1) "case" else "cases"}",
                )
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cols = if (maxWidth >= 680.dp) 3 else 2
                    val rows = remember(sectionItems, cols) { sectionItems.chunked(cols) }
                    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                rowItems.forEach { item ->
                                    val isDone = item.id in progress.completedAlgCaseIds
                                    val isFav = item.id in progress.favoriteAlgCaseIds
                                    val previewCube = remember(item.setupNotation) {
                                        TrainerCatalog.initialCubeState(item.setupNotation)
                                    }
                                    val moveCount = remember(item.solutionNotation) {
                                        when (val parsed = CubeState.parseMoveSequence(item.solutionNotation, 3)) {
                                            is MoveParseResult.Valid -> parsed.moves.size
                                            is MoveParseResult.Invalid -> 0
                                        }
                                    }
                                    AlgCaseGridCard(
                                        item = item,
                                        previewCube = previewCube,
                                        moveCount = moveCount,
                                        appearance = appearance,
                                        isDone = isDone,
                                        isFavorite = isFav,
                                        onClick = { onOpenCase(item, filtered) },
                                        onToggleFavorite = { onToggleFavorite(item.id) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun AlgCaseGridCard(
    item: TrainerLessonSpec,
    previewCube: CubeState,
    moveCount: Int,
    appearance: CubeAppearanceConfig,
    isDone: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HairlinePanel(modifier = modifier) {
        Surface(
            onClick = onClick,
            color = androidx.compose.ui.graphics.Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("trainer_case_card_${item.id}"),
        ) {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusTag(label = item.codeBadge, active = isDone)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Mastered",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("trainer_fav_${item.id}"),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (isFavorite) "Remove favorite" else "Favorite case",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Crisp 2D top-down or net preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(102.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.lastLayerDiagramMode != null) {
                        LastLayerDiagram2D(
                            cubeState = previewCube,
                            appearance = appearance,
                            mode = item.lastLayerDiagramMode,
                            modifier = Modifier.size(96.dp),
                        )
                    } else {
                        StyledCubeDiagram2D(
                            cubeState = previewCube,
                            appearance = appearance,
                            highlightedFace = item.highlightedFace,
                            unrelatedPiecesMode = item.unrelatedPiecesMode,
                            focusKind = item.focusKind,
                            modifier = Modifier.size(width = 128.dp, height = 96.dp),
                        )
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.solutionNotation,
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (moveCount > 0) {
                    Text(
                        text = "$moveCount moves",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
