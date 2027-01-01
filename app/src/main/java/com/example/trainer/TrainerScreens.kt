package com.example.trainer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private object TrainerColors {
    val Bg = Color(0xFF111022L)
    val Surface = Color(0xFF1E1D34L)
    val SurfaceRaised = Color(0xFF282644L)
    val Line = Color(0xFF343154L)
    val Accent = Color(0xFFA18AF4L)
    val AccentInk = Color(0xFF171329L)
    val Text = Color(0xFFF1EFFFL)
    val Muted = Color(0xFFA5A0C2L)
    val Done = Color(0xFF4ADE80L)
}

@Composable
fun TrainerRootScreen(
    viewModel: TrainerViewModel,
    onExitTrainer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler { viewModel.handleBack(onExitTrainer) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TrainerColors.Bg),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { viewModel.handleBack(onExitTrainer) },
                modifier = Modifier.testTag("trainer_header_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = TrainerColors.Text,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SWIFT CUBE",
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = TrainerColors.Text,
                    maxLines = 1,
                )
                Text(
                    text = "TRAINER · v1.0.8-testing",
                    style = MaterialTheme.typography.labelSmall,
                    color = TrainerColors.Muted,
                    maxLines = 1,
                )
            }
        }
        HorizontalDivider(color = TrainerColors.Line)

        // Responsive content body
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val columns = when {
                maxWidth >= 900.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }
            val wideLesson = maxWidth >= 720.dp

            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1100.dp),
                ) {
                    when {
                        uiState.activeAlgorithmCase != null -> TrainerAlgorithmLessonView(
                            uiState = uiState,
                            case = uiState.activeAlgorithmCase!!,
                            viewModel = viewModel,
                            wide = wideLesson,
                        )
                        uiState.activeMethodStage != null -> TrainerMethodStageLessonView(
                            uiState = uiState,
                            method = uiState.activeMethod!!,
                            stage = uiState.activeMethodStage!!,
                            viewModel = viewModel,
                            wide = wideLesson,
                        )
                        uiState.activeNotation != null -> TrainerNotationLessonView(
                            uiState = uiState,
                            entry = uiState.activeNotation!!,
                            viewModel = viewModel,
                            wide = wideLesson,
                        )
                        uiState.area == TrainerArea.ALGORITHMS && uiState.activeCollection != null ->
                            TrainerCollectionDetailView(
                                collection = uiState.activeCollection!!,
                                progress = uiState.progress,
                                columns = columns,
                                onOpenCase = { id -> viewModel.openAlgorithmCase(id) },
                                onBack = viewModel::closeCollection,
                            )
                        uiState.area == TrainerArea.ALGORITHMS ->
                            TrainerCollectionsBrowserView(
                                progress = uiState.progress,
                                columns = columns,
                                onOpenCollection = viewModel::openCollection,
                            )
                        uiState.area == TrainerArea.METHODS && uiState.activeMethod != null ->
                            TrainerMethodDetailView(
                                method = uiState.activeMethod!!,
                                progress = uiState.progress,
                                onOpenStage = { stageId -> viewModel.openMethodStage(uiState.activeMethod!!.id, stageId) },
                                onOpenCollection = viewModel::openCollection,
                                onBack = viewModel::closeMethod,
                            )
                        uiState.area == TrainerArea.METHODS ->
                            TrainerMethodsBrowserView(
                                progress = uiState.progress,
                                onOpenMethod = viewModel::openMethod,
                            )
                        uiState.area == TrainerArea.NOTATIONS ->
                            TrainerNotationsBrowserView(
                                progress = uiState.progress,
                                columns = columns,
                                onOpenNotation = viewModel::openNotation,
                            )
                        else -> TrainerHomeView(
                            progress = uiState.progress,
                            onSelectArea = viewModel::selectArea,
                        )
                    }
                }
            }
        }

        // Bottom navigation bar with independent areas
        HorizontalDivider(color = TrainerColors.Line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF16152AL))
                .heightIn(min = 58.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                Triple(TrainerArea.HOME, Icons.Outlined.Home, "Home"),
                Triple(TrainerArea.ALGORITHMS, Icons.Outlined.Apps, "Algorithms"),
                Triple(TrainerArea.METHODS, Icons.Outlined.MenuBook, "Methods"),
                Triple(TrainerArea.NOTATIONS, Icons.Outlined.SwapHoriz, "Notations"),
            ).forEach { (area, icon, label) ->
                val selected = uiState.area == area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clickable { viewModel.selectArea(area) }
                        .testTag("trainer_nav_${area.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) TrainerColors.Accent else TrainerColors.Muted,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) TrainerColors.Accent else TrainerColors.Muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrainerHomeView(
    progress: TrainerProgressState,
    onSelectArea: (TrainerArea) -> Unit,
) {
    val algTotal = TrainerCatalog.collections.sumOf { it.caseCount }
    val algDone = progress.completedAlgorithmIds.size
    val methodCount = TrainerCatalog.methods.size
    val notationTotal = TrainerCatalog.notations.size
    val notationDone = progress.completedNotationSymbols.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Trainer",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = TrainerColors.Text,
        )
        Text(
            text = "Three independent learning areas: Algorithms, Methods, and Notations. Each tracks its own progress.",
            style = MaterialTheme.typography.bodyMedium,
            color = TrainerColors.Muted,
        )

        TrainerHomeCard(
            title = "Algorithms",
            subtitle = "Individual cases organized into verified collections: PLL (21), OLL (57), 2-Look OLL (10), 2-Look PLL (6), F2L, Cross, Triggers, Roux, and Ortega.",
            meta = "$algDone / $algTotal completed · Browse collections →",
            testTag = "trainer_home_algorithms",
            onClick = { onSelectArea(TrainerArea.ALGORITHMS) },
        )
        TrainerHomeCard(
            title = "Methods",
            subtitle = "Five independent solving paths: Beginner Method (BM), Advanced Beginner Method, CFOP, Advanced CFOP, and Roux.",
            meta = "$methodCount independent paths · Explore methods →",
            testTag = "trainer_home_methods",
            onClick = { onSelectArea(TrainerArea.METHODS) },
        )
        TrainerHomeCard(
            title = "Notations",
            subtitle = "Learn standard face turns, prime & double modifiers, wide moves, slice moves, and cube rotations separately.",
            meta = "$notationDone / $notationTotal learned · Learn notation →",
            testTag = "trainer_home_notations",
            onClick = { onSelectArea(TrainerArea.NOTATIONS) },
        )
    }
}

@Composable
private fun TrainerHomeCard(
    title: String,
    subtitle: String,
    meta: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = TrainerColors.Surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TrainerColors.Line),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TrainerColors.Text,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TrainerColors.Muted,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium,
                color = TrainerColors.Accent,
            )
        }
    }
}

@Composable
private fun TrainerCollectionsBrowserView(
    progress: TrainerProgressState,
    columns: Int,
    onOpenCollection: (TrainerCollectionId) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Algorithms",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = TrainerColors.Text,
        )
        Text(
            text = "Verified standard collections and clearly labeled core subsets. Zero duplicate or invented cases.",
            style = MaterialTheme.typography.bodySmall,
            color = TrainerColors.Muted,
        )

        val rows = TrainerCatalog.collections.chunked(columns)
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { spec ->
                    val done = spec.allCases.count { progress.isAlgorithmCompleted(it.id) }
                    Surface(
                        onClick = { onOpenCollection(spec.id) },
                        color = TrainerColors.Surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, TrainerColors.Line),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 128.dp)
                            .testTag("trainer_collection_${spec.id.key}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = spec.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TrainerColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = spec.shortDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TrainerColors.Muted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${spec.countLabel} · $done done",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (spec.isCompleteStandardSet) TrainerColors.Accent else TrainerColors.Muted,
                                )
                                if (spec.caseCount > 0) {
                                    LinearProgressIndicator(
                                        progress = { done.toFloat() / spec.caseCount.toFloat() },
                                        color = TrainerColors.Accent,
                                        trackColor = TrainerColors.Line,
                                        modifier = Modifier.fillMaxWidth().height(3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TrainerCollectionDetailView(
    collection: TrainerCollectionSpec,
    progress: TrainerProgressState,
    columns: Int,
    onOpenCase: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(
            onClick = onBack,
            border = BorderStroke(1.dp, TrainerColors.Line),
        ) {
            Text("← Collections", color = TrainerColors.Text)
        }
        Text(
            text = collection.title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = TrainerColors.Text,
        )
        Text(
            text = "${collection.countLabel} · ${collection.fullDescription}",
            style = MaterialTheme.typography.bodySmall,
            color = TrainerColors.Muted,
        )

        collection.groups.forEach { group ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${group.title} (${group.cases.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TrainerColors.Accent,
            )
            Text(
                text = group.description,
                style = MaterialTheme.typography.bodySmall,
                color = TrainerColors.Muted,
            )

            group.cases.chunked(columns).forEach { rowCases ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowCases.forEach { algCase ->
                        val previewState = TrainerCubeEngine.buildStartingState(algCase)
                        val completed = progress.isAlgorithmCompleted(algCase.id)
                        Surface(
                            onClick = { onOpenCase(algCase.id) },
                            color = TrainerColors.Surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (completed) TrainerColors.Done.copy(alpha = 0.55f) else TrainerColors.Line,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("trainer_case_${algCase.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(modifier = Modifier.size(92.dp)) {
                                    TrainerStaticCaseDiagram2D(
                                        state = previewState,
                                        highlightTopYellowOnly = algCase.highlightTopOnly,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (completed) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = "Completed",
                                            tint = TrainerColors.Done,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Text(
                                        text = algCase.name,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = TrainerColors.Accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = algCase.alg,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                    ),
                                    color = TrainerColors.Text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${algCase.moveCount} moves · ${algCase.difficulty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrainerColors.Muted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    repeat(columns - rowCases.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainerMethodsBrowserView(
    progress: TrainerProgressState,
    onOpenMethod: (TrainerMethodId) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Methods",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = TrainerColors.Text,
        )
        Text(
            text = "Five independent solving paths. Completing one method never automatically completes another.",
            style = MaterialTheme.typography.bodySmall,
            color = TrainerColors.Muted,
        )

        TrainerCatalog.methods.forEach { method ->
            val done = progress.completedStageCount(method.id, method.stages)
            val total = method.stages.size
            val complete = progress.isMethodCompleted(method.id, method.stages)
            Surface(
                onClick = { onOpenMethod(method.id) },
                color = TrainerColors.Surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (complete) TrainerColors.Done.copy(alpha = 0.6f) else TrainerColors.Line,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trainer_method_${method.id.key}"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = method.id.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TrainerColors.Text,
                        )
                        Text(
                            text = if (complete) "Complete" else "$done / $total stages",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (complete) TrainerColors.Done else TrainerColors.Accent,
                        )
                    }
                    Text(
                        text = method.id.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TrainerColors.Muted,
                    )
                    LinearProgressIndicator(
                        progress = { if (total > 0) done.toFloat() / total.toFloat() else 0f },
                        color = if (complete) TrainerColors.Done else TrainerColors.Accent,
                        trackColor = TrainerColors.Line,
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrainerMethodDetailView(
    method: TrainerMethodSpec,
    progress: TrainerProgressState,
    onOpenStage: (String) -> Unit,
    onOpenCollection: (TrainerCollectionId) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(onClick = onBack, border = BorderStroke(1.dp, TrainerColors.Line)) {
            Text("← Methods", color = TrainerColors.Text)
        }
        Text(
            text = method.id.title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = TrainerColors.Text,
        )
        Text(
            text = method.introduction,
            style = MaterialTheme.typography.bodyMedium,
            color = TrainerColors.Text,
        )
        Text(
            text = method.description,
            style = MaterialTheme.typography.bodySmall,
            color = TrainerColors.Muted,
        )

        Spacer(Modifier.height(4.dp))
        method.stages.forEach { stage ->
            val done = progress.isMethodStageCompleted(method.id, stage.id)
            Surface(
                onClick = { onOpenStage(stage.id) },
                color = TrainerColors.Surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (done) TrainerColors.Done.copy(alpha = 0.55f) else TrainerColors.Line),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trainer_stage_${stage.id}"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${stage.order}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (done) TrainerColors.Done else TrainerColors.Accent,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stage.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TrainerColors.Text,
                        )
                        Text(
                            text = stage.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TrainerColors.Muted,
                        )
                    }
                    if (stage.linkedCollectionId != null) {
                        OutlinedButton(
                            onClick = { onOpenCollection(stage.linkedCollectionId) },
                            border = BorderStroke(1.dp, TrainerColors.Line),
                        ) {
                            Text("Algs", style = MaterialTheme.typography.labelSmall, color = TrainerColors.Accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainerNotationsBrowserView(
    progress: TrainerProgressState,
    columns: Int,
    onOpenNotation: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Notations",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = TrainerColors.Text,
        )
        Text(
            text = "Independent notation reference covering face turns, modifiers, wide moves, slice moves, and cube rotations.",
            style = MaterialTheme.typography.bodySmall,
            color = TrainerColors.Muted,
        )

        TrainerNotationCategory.entries.forEach { category ->
            val items = TrainerCatalog.notations.filter { it.category == category }
            Text(
                text = category.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TrainerColors.Accent,
            )
            Text(
                text = category.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TrainerColors.Muted,
            )
            items.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEach { entry ->
                        val done = progress.isNotationCompleted(entry.symbol)
                        Surface(
                            onClick = { onOpenNotation(entry.symbol) },
                            color = TrainerColors.Surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (done) TrainerColors.Done.copy(alpha = 0.55f) else TrainerColors.Line),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 96.dp)
                                .testTag("trainer_notation_${entry.symbol}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = entry.symbol,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    color = TrainerColors.Text,
                                )
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TrainerColors.Accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TrainerColors.Muted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainerAlgorithmLessonView(
    uiState: TrainerUiState,
    case: TrainerAlgorithmCase,
    viewModel: TrainerViewModel,
    wide: Boolean,
) {
    val total = uiState.activeAlgorithmSequenceIds.size.coerceAtLeast(1)
    val index = uiState.activeAlgorithmSequenceIndex.coerceIn(0, total - 1)
    val isLast = index == total - 1
    val playback = uiState.playback
    val startState = playback?.startState ?: TrainerCubeEngine.buildStartingState(case)

    TrainerLessonFrame(
        eyebrow = "${case.collectionId.name.replace('_', ' ')} · ${case.groupTitle}",
        title = case.name,
        subtitle = case.description,
        progressLabel = "${index + 1} of $total",
        progressFraction = (index + 1).toFloat() / total.toFloat(),
        step = uiState.lessonStep,
        viewMode = uiState.viewMode,
        onStepSelect = viewModel::setLessonStep,
        onModeSelect = viewModel::setViewMode,
        introBody = case.introduction,
        descriptionBody = "Recognition cue: ${case.recognitionCue}\n\nAlgorithm (${case.moveCount} moves): ${case.alg}",
        staticState = startState,
        highlightTopOnly = case.highlightTopOnly,
        algText = case.alg,
        playback = playback,
        onReplay = viewModel::playbackReplay,
        onReverse = viewModel::playbackReverse,
        onForward = viewModel::playbackForward,
        primaryLabel = if (isLast) "Done" else "Next →",
        onBack = viewModel::closeLesson,
        onPrimary = viewModel::finishCurrentLessonOrAdvance,
        wide = wide,
    )
}

@Composable
private fun TrainerMethodStageLessonView(
    uiState: TrainerUiState,
    method: TrainerMethodSpec,
    stage: TrainerMethodStage,
    viewModel: TrainerViewModel,
    wide: Boolean,
) {
    val idx = method.stages.indexOfFirst { it.id == stage.id }.coerceAtLeast(0)
    val total = method.stages.size
    val isLast = idx == total - 1
    val playback = uiState.playback
    val startState = playback?.startState ?: TrainerCubeState.solved(stage.cubeSize).applyMoves(stage.setupMoves)

    TrainerLessonFrame(
        eyebrow = "${method.id.title} · Stage ${stage.order}",
        title = stage.title,
        subtitle = stage.summary,
        progressLabel = "${idx + 1} of $total",
        progressFraction = (idx + 1).toFloat() / total.toFloat(),
        step = uiState.lessonStep,
        viewMode = uiState.viewMode,
        onStepSelect = viewModel::setLessonStep,
        onModeSelect = viewModel::setViewMode,
        introBody = "${stage.whatYouLearn}\n\nWhy it matters: ${stage.whyItMatters}",
        descriptionBody = "${stage.howToPerform}\n\nExample sequence: ${stage.exampleAlg}",
        staticState = startState,
        highlightTopOnly = false,
        algText = stage.exampleAlg,
        playback = playback,
        onReplay = viewModel::playbackReplay,
        onReverse = viewModel::playbackReverse,
        onForward = viewModel::playbackForward,
        primaryLabel = if (isLast) "Done" else "Next Stage →",
        onBack = viewModel::closeLesson,
        onPrimary = viewModel::finishCurrentLessonOrAdvance,
        wide = wide,
    )
}

@Composable
private fun TrainerNotationLessonView(
    uiState: TrainerUiState,
    entry: TrainerNotationEntry,
    viewModel: TrainerViewModel,
    wide: Boolean,
) {
    val list = TrainerCatalog.notations
    val idx = list.indexOfFirst { it.symbol == entry.symbol }.coerceAtLeast(0)
    val total = list.size
    val isLast = idx == total - 1
    val playback = uiState.playback
    val startState = playback?.startState ?: TrainerCubeState.solved(3)

    TrainerLessonFrame(
        eyebrow = "NOTATIONS · ${entry.category.title.uppercase()}",
        title = "${entry.symbol} — ${entry.name}",
        subtitle = entry.summary,
        progressLabel = "${idx + 1} of $total",
        progressFraction = (idx + 1).toFloat() / total.toFloat(),
        step = uiState.lessonStep,
        viewMode = uiState.viewMode,
        onStepSelect = viewModel::setLessonStep,
        onModeSelect = viewModel::setViewMode,
        introBody = entry.movementDescription,
        descriptionBody = entry.exampleUsage,
        staticState = startState,
        highlightTopOnly = false,
        algText = entry.demoMoves,
        playback = playback,
        onReplay = viewModel::playbackReplay,
        onReverse = viewModel::playbackReverse,
        onForward = viewModel::playbackForward,
        primaryLabel = if (isLast) "Done" else "Next →",
        onBack = viewModel::closeLesson,
        onPrimary = viewModel::finishCurrentLessonOrAdvance,
        wide = wide,
    )
}

@Composable
private fun TrainerLessonFrame(
    eyebrow: String,
    title: String,
    subtitle: String,
    progressLabel: String,
    progressFraction: Float,
    step: TrainerLessonStep,
    viewMode: TrainerViewMode,
    onStepSelect: (TrainerLessonStep) -> Unit,
    onModeSelect: (TrainerViewMode) -> Unit,
    introBody: String,
    descriptionBody: String,
    staticState: TrainerCubeState,
    highlightTopOnly: Boolean,
    algText: String,
    playback: TrainerPlaybackState?,
    onReplay: () -> Unit,
    onReverse: () -> Unit,
    onForward: () -> Unit,
    primaryLabel: String,
    onBack: () -> Unit,
    onPrimary: () -> Unit,
    wide: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = TrainerColors.Accent)
            Text(
                text = progressLabel,
                style = MaterialTheme.typography.labelMedium,
                color = TrainerColors.Muted,
                modifier = Modifier.testTag("trainer_lesson_progress"),
            )
        }
        LinearProgressIndicator(
            progress = { progressFraction },
            color = TrainerColors.Accent,
            trackColor = TrainerColors.Line,
            modifier = Modifier.fillMaxWidth().height(4.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = TrainerColors.Text,
        )
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TrainerColors.Muted)

        // 3-Step pills
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainerLessonStep.entries.forEach { st ->
                val active = st == step
                Surface(
                    onClick = { onStepSelect(st) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) TrainerColors.Accent else TrainerColors.Surface,
                    border = BorderStroke(1.dp, if (active) TrainerColors.Accent else TrainerColors.Line),
                ) {
                    Text(
                        text = "${st.index} · ${st.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) TrainerColors.AccentInk else TrainerColors.Muted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // Main card
        Surface(
            color = TrainerColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, TrainerColors.Line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (step) {
                    TrainerLessonStep.INTRO -> {
                        Text("STEP 1 · INTRODUCTION", style = MaterialTheme.typography.labelSmall, color = TrainerColors.Accent)
                        Text(introBody, style = MaterialTheme.typography.bodyMedium, color = TrainerColors.Text)
                    }
                    TrainerLessonStep.DESCRIPTION -> {
                        Text("STEP 2 · SUBJECT & DESCRIPTION", style = MaterialTheme.typography.labelSmall, color = TrainerColors.Accent)
                        Text(descriptionBody, style = MaterialTheme.typography.bodyMedium, color = TrainerColors.Text)
                    }
                    TrainerLessonStep.EXAMPLE -> {
                        Text("STEP 3 · INTERACTIVE EXAMPLE", style = MaterialTheme.typography.labelSmall, color = TrainerColors.Accent)
                        // 2D | 3D selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(TrainerViewMode.VIEW_2D to "2D", TrainerViewMode.VIEW_3D to "3D").forEach { (mode, label) ->
                                val active = viewMode == mode
                                Surface(
                                    onClick = { onModeSelect(mode) },
                                    color = if (active) TrainerColors.Accent else TrainerColors.SurfaceRaised,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, TrainerColors.Line),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("trainer_mode_${label.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) TrainerColors.AccentInk else TrainerColors.Text,
                                        )
                                    }
                                }
                            }
                        }

                        if (viewMode == TrainerViewMode.VIEW_2D) {
                            // Static 2D view — zero 3D playback controls shown here!
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.size(if (wide) 210.dp else 148.dp)) {
                                    TrainerStaticCaseDiagram2D(
                                        state = staticState,
                                        highlightTopYellowOnly = highlightTopOnly,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        color = TrainerColors.SurfaceRaised,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, TrainerColors.Line),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = algText,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                            color = TrainerColors.Text,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                    Text(
                                        text = "2D is a static reference diagram only. Switch to 3D for interactive rotation and move playback.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TrainerColors.Muted,
                                    )
                                }
                            }
                        } else if (playback != null) {
                            // Interactive 3D mode with genuine move playback
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (wide) 320.dp else 260.dp)
                                    .background(Color(0xFF0E0D1CL), RoundedCornerShape(10.dp)),
                            ) {
                                TrainerCube3DView(
                                    state = playback.currentState,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = playback.currentMoveLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = TrainerColors.Accent,
                                )
                                Text(
                                    text = "${playback.stepIndex} / ${playback.moves.size} moves",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrainerColors.Muted,
                                    modifier = Modifier.testTag("trainer_move_counter"),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onReplay,
                                    border = BorderStroke(1.dp, TrainerColors.Line),
                                    modifier = Modifier.weight(1f).testTag("trainer_btn_replay"),
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = TrainerColors.Text)
                                    Spacer(Modifier.size(4.dp))
                                    Text("Replay", color = TrainerColors.Text, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onReverse,
                                    enabled = playback.canReverse,
                                    border = BorderStroke(1.dp, TrainerColors.Line),
                                    modifier = Modifier.weight(1f).testTag("trainer_btn_reverse"),
                                ) {
                                    Text("← Reverse", color = if (playback.canReverse) TrainerColors.Text else TrainerColors.Muted, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onForward,
                                    enabled = playback.canForward,
                                    border = BorderStroke(1.dp, TrainerColors.Line),
                                    modifier = Modifier.weight(1f).testTag("trainer_btn_forward"),
                                ) {
                                    Text("Forward →", color = if (playback.canForward) TrainerColors.Text else TrainerColors.Muted, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Bottom Back / Next / Done navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        border = BorderStroke(1.dp, TrainerColors.Line),
                        modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    ) {
                        Text("← Back", color = TrainerColors.Text)
                    }
                    Button(
                        onClick = {
                            when (step) {
                                TrainerLessonStep.INTRO -> onStepSelect(TrainerLessonStep.DESCRIPTION)
                                TrainerLessonStep.DESCRIPTION -> onStepSelect(TrainerLessonStep.EXAMPLE)
                                TrainerLessonStep.EXAMPLE -> onPrimary()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrainerColors.Accent,
                            contentColor = TrainerColors.AccentInk,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .testTag("trainer_lesson_primary"),
                    ) {
                        val text = when (step) {
                            TrainerLessonStep.INTRO, TrainerLessonStep.DESCRIPTION -> "Next →"
                            TrainerLessonStep.EXAMPLE -> primaryLabel
                        }
                        Text(text, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
