package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.ModelTraining
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppVersion
import com.example.model.PlatformModules
import com.example.personalization.applyUiStyleBlend
import com.example.ui.theme.LocalAppThemeConfig
import com.example.timer.model.TimeFormatter
import com.example.timer.ui.TimerUiState
import com.example.ui.AppUiState
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTag
import com.example.ui.components.SwiftCubeBrandMark
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing
import com.example.ui.tour.GuidedTourStage
import com.example.ui.tour.HomeGuidedTourOverlay
import com.example.ui.tour.HomeTourCatalog
import com.example.ui.tour.rememberTourTargetRegistry
import com.example.ui.tour.tourTarget

@Composable
fun HomeScreen(
    uiState: AppUiState,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    timerState: TimerUiState? = null,
    onCompleteHomeTour: () -> Unit = {},
    onDeclineHomeTour: () -> Unit = {},
) {
    val tourRegistry = rememberTourTargetRegistry()
    val scrollState = rememberScrollState()
    var tourStage by remember { mutableStateOf(GuidedTourStage.HIDDEN) }
    var tourStepIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiState.isLoaded, uiState.homeTourPrompted, uiState.homeTourCompleted, uiState.replayHomeTourRequested) {
        when {
            uiState.replayHomeTourRequested -> {
                tourStepIndex = 0
                tourStage = GuidedTourStage.ACTIVE
            }
            uiState.isLoaded && !uiState.homeTourPrompted && !uiState.homeTourCompleted && tourStage == GuidedTourStage.HIDDEN -> {
                tourStepIndex = 0
                tourStage = GuidedTourStage.PROMPT
            }
        }
    }

    LaunchedEffect(tourStage, tourStepIndex) {
        if (tourStage == GuidedTourStage.ACTIVE) {
            val stepId = HomeTourCatalog.steps.getOrNull(tourStepIndex)?.targetId
            if (stepId == "assistant" || stepId == "theme") {
                scrollState.animateScrollTo(scrollState.maxValue)
            } else if (stepId == "workspace" || stepId == "timer") {
                scrollState.animateScrollTo(0)
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = SwiftCubeSpacing.MaxContentWidth),
        ) {
            val isWide = maxWidth >= 560.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xl),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        SwiftCubeBrandMark(
                            contentDescription = stringResource(R.string.cd_brand_mark),
                            size = 30.dp,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.brand_wordmark),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(R.string.status_foundation),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    StatusTag(
                        label = AppVersion.displayVersion,
                        active = false,
                    )
                }

                // Real user profile banner (avatar photo + display name, taps to edit profile/photo)
                val profileName = uiState.profileDisplayName
                    .ifBlank { uiState.accountProfile?.username.orEmpty() }
                    .ifBlank { "Set up your profile" }
                val profileSubtitle = when {
                    uiState.isAuthenticated -> uiState.accountProfile?.email?.takeIf { it.isNotBlank() } ?: "Cloud account synced"
                    uiState.profileDisplayName.isNotBlank() -> "Tap to update photo or sign in"
                    else -> "Add your name & profile picture"
                }
                val avatarBitmap = remember(uiState.profileAvatarPath) {
                    val path = uiState.profileAvatarPath
                    if (path.isNullOrBlank()) null
                    else runCatching {
                        val file = File(path)
                        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                    }.getOrNull()
                }
                val homeCfg = LocalAppThemeConfig.current
                val profileShape = MaterialTheme.shapes.large
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .applyUiStyleBlend(
                            config = homeCfg,
                            baseColor = if (homeCfg.useDefaultPalette) {
                                MaterialTheme.colorScheme.surfaceContainer
                            } else {
                                Color(homeCfg.surfaceColorHex.toInt())
                            },
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            borderColor = if (homeCfg.useDefaultPalette) {
                                MaterialTheme.colorScheme.outlineVariant
                            } else {
                                Color(homeCfg.borderColorHex.toInt())
                            },
                            maxCornerDp = 24f,
                        )
                        .clickable { onNavigate(PlatformModules.ROUTE_ACCOUNT) }
                        .testTag("home_profile_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap.asImageBitmap(),
                                    contentDescription = "Profile picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = "Default profile picture",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = profileSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Open profile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Workspace overview panel (strictly honest values — zero fake PBs or averages)
                Column(
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    modifier = Modifier.tourTarget(tourRegistry, "workspace"),
                ) {
                    SectionHeader(
                        title = stringResource(R.string.home_section_overview),
                        trailing = "${uiState.preferredEvent} · ${uiState.preferredMethod}",
                    )
                    HairlinePanel {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SwiftCubeSpacing.Base),
                        ) {
                            val precision = timerState?.settings?.precision ?: com.example.timer.model.TimePrecision.CENTISECONDS
                            val bestLabel = timerState?.stats?.bestSingleMs?.let { TimeFormatter.format(it, precision) }
                                ?: stringResource(R.string.home_card_none)
                            val ao5Label = timerState?.stats?.currentAo5Ms?.let { TimeFormatter.format(it, precision) }
                                ?: stringResource(R.string.home_card_none)
                            val eventTag = timerState?.activeEvent?.shortLabel ?: uiState.preferredEvent
                            val solveCount = timerState?.stats?.totalCount ?: 0
                            MetricColumn(
                                label = stringResource(R.string.home_card_pb_label),
                                value = bestLabel,
                                sublabel = if (solveCount > 0) "$eventTag · $solveCount solves" else "No solves yet",
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .padding(vertical = SwiftCubeSpacing.Xs)
                                    .size(width = 1.dp, height = 48.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant),
                            )
                            MetricColumn(
                                label = stringResource(R.string.home_card_ao5_label),
                                value = ao5Label,
                                sublabel = if (solveCount >= 5) "Trimmed avg" else "Need 5 solves",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val profile = uiState.accountProfile
                            val sessionNote = if (profile != null) {
                                "Signed in as @${profile.username} · ${profile.email}"
                            } else {
                                stringResource(R.string.home_guest_note)
                            }
                            Text(
                                text = sessionNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Primary module grid (adaptive 1x4 / 2x2)
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(
                        title = stringResource(R.string.home_section_modules),
                        trailing = "${PlatformModules.all.size} sections",
                    )
                    val tiles = listOf(
                        QuickTileData(
                            icon = Icons.Outlined.Timer,
                            title = stringResource(R.string.home_quick_timer_title),
                            subtitle = "Active · Precision timer",
                            route = PlatformModules.ROUTE_TIMER,
                            tag = "home_tile_timer",
                        ),
                        QuickTileData(
                            icon = Icons.Outlined.ViewInAr,
                            title = stringResource(R.string.home_quick_play_title),
                            subtitle = stringResource(R.string.home_quick_play_sub),
                            route = PlatformModules.ROUTE_PLAY,
                            tag = "home_tile_play",
                        ),
                        QuickTileData(
                            icon = Icons.Outlined.ModelTraining,
                            title = stringResource(R.string.home_quick_learn_title),
                            subtitle = stringResource(R.string.home_quick_learn_sub),
                            route = PlatformModules.ROUTE_TRAINING,
                            tag = "home_tile_training",
                        ),
                        QuickTileData(
                            icon = Icons.Outlined.Group,
                            title = stringResource(R.string.home_quick_social_title),
                            subtitle = stringResource(R.string.home_quick_social_sub),
                            route = PlatformModules.ROUTE_COMMUNITY,
                            tag = "home_tile_community",
                        ),
                    )
                    if (isWide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                            QuickModuleTile(tiles[0], onNavigate, Modifier.weight(1f).tourTarget(tourRegistry, "timer"))
                            QuickModuleTile(tiles[1], onNavigate, Modifier.weight(1f).tourTarget(tourRegistry, "play"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                            QuickModuleTile(tiles[2], onNavigate, Modifier.weight(1f))
                            QuickModuleTile(tiles[3], onNavigate, Modifier.weight(1f).tourTarget(tourRegistry, "community"))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                QuickModuleTile(tiles[0], onNavigate, Modifier.weight(1f).tourTarget(tourRegistry, "timer"))
                                QuickModuleTile(tiles[1], onNavigate, Modifier.weight(1f).tourTarget(tourRegistry, "play"))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                QuickModuleTile(tiles[2], onNavigate, Modifier.weight(1f))
                                QuickModuleTile(tiles[3], onNavigate, Modifier.weight(1f).tourTarget(tourRegistry, "community"))
                            }
                        }
                    }
                }

                // Secondary quick links: Statistics, Assistant, Theme Editor & Platform Map
                HairlinePanel {
                    HomeCompactRow(
                        icon = Icons.Outlined.BarChart,
                        title = "Statistics",
                        trailing = "Active",
                        onClick = { onNavigate(PlatformModules.ROUTE_TIMER_STATS) },
                        testTag = "home_row_statistics",
                        showDivider = true,
                    )
                    HomeCompactRow(
                        icon = Icons.Outlined.ViewInAr,
                        title = "3D Playground",
                        trailing = "2×2–7×7",
                        onClick = { onNavigate(PlatformModules.ROUTE_PLAYGROUND) },
                        testTag = "home_row_playground",
                        showDivider = true,
                    )
                    HomeCompactRow(
                        icon = Icons.Outlined.Extension,
                        title = "Cube Solver",
                        trailing = "2×2 & 3×3",
                        onClick = { onNavigate(PlatformModules.ROUTE_SOLVER) },
                        testTag = "home_row_solver",
                        showDivider = true,
                    )
                    HomeCompactRow(
                        icon = Icons.Outlined.ModelTraining,
                        title = "Training Lab",
                        trailing = "Cross · F2L · LL",
                        onClick = { onNavigate(PlatformModules.ROUTE_TRAINING) },
                        testTag = "home_row_training",
                        showDivider = true,
                    )
                    HomeCompactRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "SWIFT AI Assistant",
                        trailing = if (uiState.offlineOnlyAssistant) "Offline only" else "Online + Offline",
                        onClick = { onNavigate(PlatformModules.ROUTE_ASSISTANT) },
                        testTag = "home_row_assistant",
                        showDivider = true,
                        modifier = Modifier.tourTarget(tourRegistry, "assistant"),
                    )
                    HomeCompactRow(
                        icon = Icons.Outlined.Palette,
                        title = "Global Theme Editor",
                        trailing = "App-wide",
                        onClick = { onNavigate(PlatformModules.ROUTE_THEME_EDITOR) },
                        testTag = "home_row_theme_editor",
                        showDivider = true,
                        modifier = Modifier.tourTarget(tourRegistry, "theme"),
                    )
                    HomeCompactRow(
                        icon = Icons.Outlined.Map,
                        title = stringResource(R.string.action_view_roadmap),
                        trailing = "14 modules",
                        onClick = { onNavigate(PlatformModules.ROUTE_ROADMAP) },
                        testTag = "home_row_roadmap",
                        showDivider = false,
                    )
                }

                // Recent activity — live solves when recorded, honest empty state otherwise
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = stringResource(R.string.home_section_recent))
                    HairlinePanel {
                        val recent = timerState?.solves.orEmpty().take(5)
                        if (recent.isEmpty()) {
                            EmptyStateBlock(
                                icon = Icons.Outlined.Schedule,
                                title = stringResource(R.string.home_empty_solves_title),
                                body = "Open the Timer tab to start your first solve. Recorded solves are saved locally in Room.",
                            )
                        } else {
                            val precision = timerState!!.settings.precision
                            recent.forEachIndexed { idx, solve ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onNavigate(PlatformModules.ROUTE_TIMER_HISTORY) }
                                        .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = solve.formattedResult(precision),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = solve.scramble.take(28),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (idx < recent.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
            }
        }

        HomeGuidedTourOverlay(
            stage = tourStage,
            stepIndex = tourStepIndex,
            registry = tourRegistry,
            onAcceptTour = {
                tourStepIndex = 0
                tourStage = GuidedTourStage.ACTIVE
            },
            onDeclineTour = {
                tourStage = GuidedTourStage.HIDDEN
                onDeclineHomeTour()
            },
            onPrevious = {
                if (tourStepIndex > 0) tourStepIndex--
            },
            onNext = {
                if (tourStepIndex < HomeTourCatalog.steps.lastIndex) {
                    tourStepIndex++
                } else {
                    tourStage = GuidedTourStage.COMPLETE
                }
            },
            onSkip = {
                tourStage = GuidedTourStage.HIDDEN
                onCompleteHomeTour()
            },
            onFinish = {
                tourStage = GuidedTourStage.HIDDEN
                onCompleteHomeTour()
            },
        )
    }
}

private data class QuickTileData(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val route: String,
    val tag: String,
)

@Composable
private fun QuickModuleTile(
    data: QuickTileData,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cfg = LocalAppThemeConfig.current
    Box(
        modifier = modifier
            .heightIn(min = 108.dp)
            .applyUiStyleBlend(
                config = cfg,
                baseColor = if (cfg.useDefaultPalette) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    Color(cfg.surfaceColorHex.toInt())
                },
                primaryColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                borderColor = if (cfg.useDefaultPalette) {
                    MaterialTheme.colorScheme.outlineVariant
                } else {
                    Color(cfg.borderColorHex.toInt())
                },
                maxCornerDp = 22f,
            )
            .clickable { onNavigate(data.route) }
            .testTag(data.tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SwiftCubeSpacing.Base),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = data.icon,
                    contentDescription = null,
                    tint = if (cfg.useDefaultPalette) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        Color(cfg.iconColorHex.toInt())
                    },
                    modifier = Modifier.size(20.dp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xs))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = data.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = data.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    sublabel: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = SwiftCubeSpacing.Base),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoMetricStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HomeCompactRow(
    icon: ImageVector,
    title: String,
    trailing: String,
    onClick: () -> Unit,
    testTag: String,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onClick)
                .testTag(testTag)
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
