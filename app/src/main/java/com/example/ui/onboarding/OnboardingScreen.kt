package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ModelTraining
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CubingDefaults
import com.example.model.ThemeMode
import com.example.ui.components.ArchitecturalWireframe
import com.example.ui.components.HairlinePanel
import com.example.ui.components.StatusTag
import com.example.ui.components.SwiftCubeBrandMark
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing

private data class TourModuleItem(
    val icon: ImageVector,
    val title: String,
    val status: String,
    val isActive: Boolean,
    val description: String,
)

private data class TourStepSpec(
    val indexLabel: String,
    val title: String,
    val body: String,
    val previewHeader: String,
    val previewMetric: String,
    val previewNote: String,
    val modules: List<TourModuleItem>,
)

private val tourSteps: List<TourStepSpec> = listOf(
    TourStepSpec(
        indexLabel = "01 / CORE WORKSPACE",
        title = "Home & Settings.",
        body = "Your central starting point stays monochrome, structured, and free of placeholder data.",
        previewHeader = "WORKSPACE",
        previewMetric = "00",
        previewNote = "Live overview updates only from real recorded solves",
        modules = listOf(
            TourModuleItem(
                icon = Icons.Outlined.Home,
                title = "Home",
                status = "Active",
                isActive = true,
                description = "Quick access to every section, honest empty states, and recent activity once solves exist.",
            ),
            TourModuleItem(
                icon = Icons.Outlined.Settings,
                title = "Settings",
                status = "Active",
                isActive = true,
                description = "Light, dark, and system monochrome themes, default event/method, account status, and tour replay.",
            ),
        ),
    ),
    TourStepSpec(
        indexLabel = "02 / TIMING & SCRAMBLES",
        title = "Timer & Scramble Generator.",
        body = "Precision timing and authentic event-appropriate scrambles built without fabricated results.",
        previewHeader = "TIMING",
        previewMetric = "0.00",
        previewNote = "Monotonic clock engine and WCA TNoodle scrambles",
        modules = listOf(
            TourModuleItem(
                icon = Icons.Outlined.Timer,
                title = "Timer",
                status = "Phase 2",
                isActive = true,
                description = "Hold-to-start, inspection countdown, +2/DNF penalties, sessions, and hardware keyboard controls.",
            ),
            TourModuleItem(
                icon = Icons.Outlined.Shuffle,
                title = "Scramble Generator",
                status = "Phase 2",
                isActive = true,
                description = "Real WCA TNoodle scramble generation across supported puzzle events, with copy and history navigation.",
            ),
        ),
    ),
    TourStepSpec(
        indexLabel = "03 / PLAY & SOLVE",
        title = "3D Playground & Solver.",
        body = "Upcoming interactive cube manipulation and mathematical solving tools.",
        previewHeader = "UPCOMING · PHASES 3–4",
        previewMetric = "3×3",
        previewNote = "Planned — not implemented yet",
        modules = listOf(
            TourModuleItem(
                icon = Icons.Outlined.ViewInAr,
                title = "3D Playground",
                status = "Upcoming · Phase 3",
                isActive = false,
                description = "Interactive 3D cube with manual turns, camera orbit, zoom, undo/redo, and algorithm playback.",
            ),
            TourModuleItem(
                icon = Icons.Outlined.Extension,
                title = "Solver",
                status = "Upcoming · Phase 4",
                isActive = false,
                description = "Manual sticker or scramble input, solvability validation, genuine solving engine, and step playback.",
            ),
        ),
    ),
    TourStepSpec(
        indexLabel = "04 / LEARN & TRAIN",
        title = "Method Book & Training.",
        body = "Upcoming structured lessons and targeted drills for beginners through advanced solvers.",
        previewHeader = "UPCOMING · PHASES 5–6",
        previewMetric = "OLL",
        previewNote = "Planned — not implemented yet",
        modules = listOf(
            TourModuleItem(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "Method Book",
                status = "Upcoming · Phase 5",
                isActive = false,
                description = "Guided tracks for Beginner, CFOP, Roux, ZZ, and Petrus with verified algorithms and progress tracking.",
            ),
            TourModuleItem(
                icon = Icons.Outlined.ModelTraining,
                title = "Training",
                status = "Upcoming · Phase 6",
                isActive = false,
                description = "OLL, PLL, F2L, and Cross drills with recognition practice and weak-case tracking.",
            ),
        ),
    ),
    TourStepSpec(
        indexLabel = "05 / PROGRESS",
        title = "Statistics.",
        body = "Competition-style calculations derived directly from stored solves—never simulated averages.",
        previewHeader = "METRICS",
        previewMetric = "Ao5",
        previewNote = "Singles, Mo3, Ao5, Ao12, PBs, and penalty breakdown",
        modules = listOf(
            TourModuleItem(
                icon = Icons.Outlined.BarChart,
                title = "Statistics",
                status = "Phase 2",
                isActive = true,
                description = "Tracks personal bests, session averages, progress charts, and time distributions from real solve records.",
            ),
        ),
    ),
    TourStepSpec(
        indexLabel = "06 / COMMUNITY & ACCOUNTS",
        title = "Profiles, Social & Battles.",
        body = "Upcoming cloud identity and competitive features once Firebase accounts are connected.",
        previewHeader = "UPCOMING · PHASES 7–9",
        previewMetric = "1v1",
        previewNote = "Planned — Firebase backend not connected yet",
        modules = listOf(
            TourModuleItem(
                icon = Icons.Outlined.Person,
                title = "Profiles",
                status = "Upcoming · Phase 7–8",
                isActive = false,
                description = "Cuber identity, records summary, learning progress, and privacy controls.",
            ),
            TourModuleItem(
                icon = Icons.Outlined.Group,
                title = "Friends and Social",
                status = "Upcoming · Phase 9",
                isActive = false,
                description = "Friend requests, direct messaging, challenges, blocking, and reporting.",
            ),
            TourModuleItem(
                icon = Icons.Outlined.SportsEsports,
                title = "Multiplayer Battles",
                status = "Upcoming · Phase 9",
                isActive = false,
                description = "Single, Bo3, Bo5, and Bo12 head-to-head rooms using shared scrambles.",
            ),
            TourModuleItem(
                icon = Icons.Outlined.Forum,
                title = "Community",
                status = "Upcoming · Phase 9",
                isActive = false,
                description = "Moderated posts, discussions, algorithm sharing, clubs, and leaderboards.",
            ),
        ),
    ),
)

private const val TOTAL_STEPS = 8 // 6 guided module tour steps + 1 defaults step + 1 theme step

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialThemeMode: ThemeMode,
    initialEvent: String,
    initialMethod: String,
    onPreviewThemeMode: (ThemeMode) -> Unit,
    onComplete: (ThemeMode, String, String) -> Unit,
    onSkip: () -> Unit,
    onBackFromFirstStep: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var selectedEvent by rememberSaveable { mutableStateOf(initialEvent) }
    var selectedMethod by rememberSaveable { mutableStateOf(initialMethod) }
    var selectedTheme by rememberSaveable { mutableStateOf(initialThemeMode) }
    val scrollState = rememberScrollState()

    LaunchedEffect(step) {
        scrollState.scrollTo(0)
    }

    BackHandler(enabled = step > 0 || onBackFromFirstStep != null) {
        if (step > 0) {
            step -= 1
        } else {
            onBackFromFirstStep?.invoke()
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = SwiftCubeSpacing.Xl, vertical = SwiftCubeSpacing.Base),
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        SwiftCubeBrandMark(
                            contentDescription = stringResource(R.string.cd_brand_mark),
                            size = 24.dp,
                        )
                        Text(
                            text = "${(step + 1).toString().padStart(2, '0')} / ${TOTAL_STEPS.toString().padStart(2, '0')}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("onboarding_skip_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_skip_tour),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Minimal progress indicator bars
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                ) {
                    repeat(TOTAL_STEPS) { index ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp),
                            color = if (index <= step) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            content = {},
                        )
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))

                // Main content area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                ) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
                        },
                        label = "onboarding_step",
                    ) { currentStep ->
                        when {
                            currentStep < tourSteps.size -> OnboardingTourStep(tourSteps[currentStep])
                            currentStep == tourSteps.size -> OnboardingPreferencesStep(
                                selectedEvent = selectedEvent,
                                selectedMethod = selectedMethod,
                                onSelectEvent = { selectedEvent = it },
                                onSelectMethod = { selectedMethod = it },
                            )
                            else -> OnboardingAppearanceStep(
                                selectedTheme = selectedTheme,
                                onSelectTheme = { mode ->
                                    selectedTheme = mode
                                    onPreviewThemeMode(mode)
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))

                // Navigation controls (Previous / Next / Finish)
                val isLastStep = step == TOTAL_STEPS - 1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step > 0 || onBackFromFirstStep != null) {
                        OutlinedButton(
                            onClick = {
                                if (step > 0) step -= 1 else onBackFromFirstStep?.invoke()
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("onboarding_back_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_previous),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (!isLastStep) {
                                step += 1
                            } else {
                                onComplete(selectedTheme, selectedEvent, selectedMethod)
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag(if (!isLastStep) "onboarding_continue_button" else "onboarding_finish_button"),
                    ) {
                        Text(
                            text = stringResource(
                                if (!isLastStep) R.string.action_next else R.string.action_finish,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingTourStep(spec: TourStepSpec) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
        Text(
            text = spec.indexLabel,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = spec.title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = spec.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Restrained architectural preview frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                )
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.medium,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ArchitecturalWireframe(modifier = Modifier.fillMaxSize())
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = spec.previewHeader,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = spec.previewMetric,
                    style = MonoMetricStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = spec.previewNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Honest module list with status tags
        HairlinePanel {
            spec.modules.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Base),
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.small,
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.small,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            StatusTag(label = item.status, active = item.isActive)
                        }
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (idx < spec.modules.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingPreferencesStep(
    selectedEvent: String,
    selectedMethod: String,
    onSelectEvent: (String) -> Unit,
    onSelectMethod: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
        Text(
            text = "07 / DEFAULTS",
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.onboarding_step_2_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.onboarding_step_2_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        Text(
            text = stringResource(R.string.onboarding_preferred_event).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            CubingDefaults.supportedEvents.forEach { event ->
                SelectionChip(
                    label = event,
                    selected = selectedEvent == event,
                    onClick = { onSelectEvent(event) },
                    testTag = "onboarding_event_${event.replace(" ", "_")}",
                )
            }
        }

        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        Text(
            text = stringResource(R.string.onboarding_preferred_method).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            CubingDefaults.supportedMethods.forEach { method ->
                SelectionChip(
                    label = method,
                    selected = selectedMethod == method,
                    onClick = { onSelectMethod(method) },
                    testTag = "onboarding_method_$method",
                )
            }
        }
    }
}

@Composable
private fun OnboardingAppearanceStep(
    selectedTheme: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base)) {
        Text(
            text = "08 / APPEARANCE",
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.onboarding_step_3_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.onboarding_step_3_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        Text(
            text = stringResource(R.string.onboarding_theme_mode).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            ThemeMode.entries.forEach { mode ->
                SelectionChip(
                    label = mode.label,
                    selected = selectedTheme == mode,
                    onClick = { onSelectTheme(mode) },
                    modifier = Modifier.weight(1f),
                    testTag = "onboarding_theme_${mode.storageKey}",
                )
            }
        }
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = "Next step: Account entry",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Finishing this tour takes you to the Sign In, Create Account, or Continue as Guest screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun SelectionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier
            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}
