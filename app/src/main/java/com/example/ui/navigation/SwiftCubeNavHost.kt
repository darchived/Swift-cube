package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.personalization.AppBackgroundType
import com.example.personalization.applyUiStyleBlend
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.archive.ConfigArchiveScreen
import com.example.archive.ConfigArchiveViewModel
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.AssistantScreen
import com.example.assistant.AssistantUiState
import com.example.assistant.AssistantViewModel
import com.example.cameratimer.AutoTrackSettingsScreen
import com.example.cameratimer.ArTimerEntryWarningDialog
import com.example.cameratimer.CameraTimerScreen
import com.example.cameratimer.CameraTimerUiState
import com.example.cameratimer.CameraTimerViewModel
import com.example.changelog.ChangelogScreen
import com.example.core.AppVersion
import com.example.externaltimer.ExternalTimerScreen
import com.example.externaltimer.ExternalTimerUiState
import com.example.externaltimer.ExternalTimerViewModel
import com.example.methodbook.LessonStage
import com.example.methodbook.MasteryStatus
import com.example.methodbook.MethodBookCatalog
import com.example.methodbook.MethodBookScreen
import com.example.methodbook.MethodBookUiState
import com.example.methodbook.MethodBookViewModel
import com.example.model.PlatformModules
import com.example.model.ThemeMode
import com.example.music.MusicPlayerScreen
import com.example.music.MusicPlayerViewModel
import com.example.personalization.HudBarFillStyle
import com.example.personalization.ThemeEditorScreen
import com.example.personalization.ThemeUiState
import com.example.personalization.ThemeViewModel
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeAppearanceScreen
import com.example.playground.PlaygroundScreen
import com.example.smartcube.SmartCubeScreen
import com.example.smartcube.SmartCubeViewModel
import com.example.playground.PlaygroundUiState
import com.example.playground.PlaygroundViewModel
import com.example.social.CommunityProfileViewModel
import com.example.solver.SolverScreen
import com.example.solver.SolverUiState
import com.example.solver.SolverViewModel
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimeFormatter
import com.example.timer.model.TimePrecision
import com.example.timer.ui.HistoryAndStatsScreen
import com.example.timer.ui.TimerCustomizationScreen
import com.example.timer.ui.TimerScreen
import com.example.timer.ui.TimerSettingsScreen
import com.example.timer.ui.TimerUiState
import com.example.timer.ui.TimerViewModel
import com.example.training.DrillInteractionMode
import com.example.training.TrainingScreen
import com.example.training.TrainingUiState
import com.example.training.TrainingViewModel
import com.example.ui.AppUiState
import com.example.ui.components.SwiftCubeBrandMark
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ModuleStatusScreen
import com.example.ui.screens.PlayHubScreen
import com.example.ui.screens.RoadmapScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SwiftCubeSpacing

private data class TopLevelItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelItems = listOf(
    TopLevelItem(
        route = PlatformModules.ROUTE_HOME,
        labelRes = R.string.nav_home,
        icon = Icons.Outlined.Home,
        selectedIcon = Icons.Filled.Home,
        testTag = "nav_item_home",
    ),
    TopLevelItem(
        route = PlatformModules.ROUTE_TIMER,
        labelRes = R.string.nav_timer,
        icon = Icons.Outlined.Timer,
        selectedIcon = Icons.Filled.Timer,
        testTag = "nav_item_timer",
    ),
    TopLevelItem(
        route = PlatformModules.ROUTE_PLAY,
        labelRes = R.string.nav_play,
        icon = Icons.Outlined.ViewInAr,
        selectedIcon = Icons.Filled.ViewInAr,
        testTag = "nav_item_play",
    ),
    TopLevelItem(
        route = PlatformModules.ROUTE_LEARNING_BOOK,
        labelRes = R.string.nav_learning_book,
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        testTag = "nav_item_learning_book",
    ),
    TopLevelItem(
        route = PlatformModules.ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        icon = Icons.Outlined.Settings,
        selectedIcon = Icons.Filled.Settings,
        testTag = "nav_item_settings",
    ),
)

@Composable
fun SwiftCubeAppShell(
    uiState: AppUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectPreferredEvent: (String) -> Unit,
    onSelectPreferredMethod: (String) -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSignIn: () -> Unit = {},
    onOpenSignUp: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onRefreshGuestSummary: () -> Unit = {},
    onSaveDisplayName: (String) -> Unit = {},
    onChangeUsername: (String) -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit = {},
    onSyncNow: () -> Unit = {},
    onMigrateGuestData: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onClearAuthMessages: () -> Unit = {},
    onCompleteHomeTour: () -> Unit = {},
    onDeclineHomeTour: () -> Unit = {},
    onReplayHomeTour: () -> Unit = {},
    onPickAvatar: (Uri) -> Unit = {},
    onRemoveAvatar: () -> Unit = {},
    onToggleCloudSync: (Boolean) -> Unit = {},
    onToggleOfflineOnlyAi: (Boolean) -> Unit = {},
    timerViewModel: TimerViewModel? = null,
    themeViewModel: ThemeViewModel? = null,
    assistantViewModel: AssistantViewModel? = null,
    playgroundViewModel: PlaygroundViewModel? = null,
    solverViewModel: SolverViewModel? = null,
    methodBookViewModel: MethodBookViewModel? = null,
    trainingViewModel: TrainingViewModel? = null,
    cameraTimerViewModel: CameraTimerViewModel? = null,
    externalTimerViewModel: ExternalTimerViewModel? = null,
    smartCubeViewModel: SmartCubeViewModel? = null,
    musicPlayerViewModel: MusicPlayerViewModel? = null,
    configArchiveViewModel: ConfigArchiveViewModel? = null,
    communityViewModel: CommunityProfileViewModel? = null,
    onImmersiveArChanged: (Boolean) -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var timerFullscreen by remember { mutableStateOf(false) }

    val timerUiState: TimerUiState? = timerViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val themeUiState: ThemeUiState? = themeViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val assistantUiState: AssistantUiState? = assistantViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val playgroundUiState: PlaygroundUiState? = playgroundViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val solverUiState: SolverUiState? = solverViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val methodBookUiState: MethodBookUiState? = methodBookViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val trainingUiState: TrainingUiState? = trainingViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val cameraTimerUiState: CameraTimerUiState? = cameraTimerViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val externalTimerUiState: ExternalTimerUiState? = externalTimerViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val smartCubeUiState = smartCubeViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val musicPlayerUiState = musicPlayerViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val configArchiveUiState = configArchiveViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val hideChrome = (timerFullscreen && currentRoute == PlatformModules.ROUTE_TIMER) ||
        currentRoute == PlatformModules.ROUTE_TIMER_CUSTOMIZE ||
        currentRoute == PlatformModules.ROUTE_TIMER_HISTORY ||
        currentRoute == PlatformModules.ROUTE_TIMER_STATS ||
        currentRoute == PlatformModules.ROUTE_TIMER_SETTINGS ||
        currentRoute == PlatformModules.ROUTE_TIMER_CAMERA ||
        currentRoute == PlatformModules.ROUTE_SMART_CUBE ||
        currentRoute == PlatformModules.ROUTE_AUTO_TRACK_SETTINGS ||
        currentRoute == PlatformModules.ROUTE_TIMER_EXTERNAL ||
        currentRoute == PlatformModules.ROUTE_THEME_EDITOR ||
        currentRoute == PlatformModules.ROUTE_ASSISTANT ||
        currentRoute == PlatformModules.ROUTE_PLAYGROUND ||
        currentRoute == PlatformModules.ROUTE_PLAYGROUND_APPEARANCE ||
        currentRoute == PlatformModules.ROUTE_SOLVER ||
        currentRoute == PlatformModules.ROUTE_TRAINING ||
        currentRoute == PlatformModules.ROUTE_MUSIC_PLAYER ||
        currentRoute == PlatformModules.ROUTE_CHANGELOG ||
        currentRoute == PlatformModules.ROUTE_CONFIG_ARCHIVE ||
        currentRoute == PlatformModules.ROUTE_ACCOUNT

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isSmartCubeRoute = currentRoute == PlatformModules.ROUTE_SMART_CUBE ||
        currentRoute == PlatformModules.ROUTE_TIMER_CAMERA ||
        currentRoute == PlatformModules.ROUTE_AUTO_TRACK_SETTINGS
    val activeThemeCfg = themeUiState?.effectiveConfig ?: com.example.personalization.AppThemeConfig()
    val hasActiveWallpaper = activeThemeCfg.isUsingCustomWallpaper ||
        activeThemeCfg.isUsingLiveWallpaper ||
        activeThemeCfg.hasBuiltInWallpaperOverride ||
        activeThemeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT
    val rootSurfaceColor = if (hasActiveWallpaper) {
        Color.Transparent
    } else if (isSmartCubeRoute) {
        Color(0xFF0A0A0A)
    } else {
        MaterialTheme.colorScheme.background
    }
    androidx.compose.runtime.LaunchedEffect(isSmartCubeRoute) {
        // Keep the user's selected wallpaper visible behind Smart Cube AR too.
        onImmersiveArChanged(false)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onImmersiveArChanged(false) }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(rootSurfaceColor),
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent),
            ) {
                if (!hideChrome) {
                    val navBase = if (activeThemeCfg.useDefaultPalette) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        Color(activeThemeCfg.navBarColorHex.toInt())
                    }
                    val navAlpha = when {
                        !activeThemeCfg.useDefaultPalette && activeThemeCfg.hudBarFillStyle == HudBarFillStyle.TRANSPARENT -> 0f
                        !activeThemeCfg.useDefaultPalette && activeThemeCfg.hudBarFillStyle == HudBarFillStyle.GLASS ->
                            activeThemeCfg.hudFillOpacity.coerceIn(0f, 1f)
                        !activeThemeCfg.useDefaultPalette -> activeThemeCfg.panelAlpha.coerceIn(0f, 1f)
                        else -> if (hasActiveWallpaper) 0.72f else 1f
                    }
                    val navSelectedIndicator = if (activeThemeCfg.useDefaultPalette) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color(activeThemeCfg.primaryColorHex.toInt())
                    }
                    val navSelectedIcon = if (activeThemeCfg.useDefaultPalette) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        Color(activeThemeCfg.onPrimaryColorHex.toInt())
                    }
                    val navUnselected = if (activeThemeCfg.useDefaultPalette) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        Color(activeThemeCfg.unselectedContentHex.toInt())
                    }
                    NavigationRail(
                        containerColor = navBase.copy(alpha = navAlpha),
                        header = {
                            SwiftCubeBrandMark(
                                contentDescription = stringResource(R.string.cd_brand_mark),
                                size = 24.dp,
                                modifier = Modifier.padding(vertical = SwiftCubeSpacing.Sm),
                            )
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        topLevelItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val shortLabel = when (item.route) {
                                PlatformModules.ROUTE_COMMUNITY -> "Social"
                                PlatformModules.ROUTE_PLAY -> "Play"
                                PlatformModules.ROUTE_LEARNING_BOOK -> "Learn"
                                else -> stringResource(item.labelRes)
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.icon,
                                        contentDescription = stringResource(item.labelRes),
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = shortLabel,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                alwaysShowLabel = true,
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = navSelectedIcon,
                                    selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                    indicatorColor = navSelectedIndicator,
                                    unselectedIconColor = navUnselected,
                                    unselectedTextColor = navUnselected,
                                ),
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (activeThemeCfg.borderWidthDp > 0.05f) {
                        VerticalDivider(
                            thickness = activeThemeCfg.borderWidthDp.coerceIn(0.5f, 2f).dp,
                            color = if (!activeThemeCfg.useDefaultPalette) {
                                Color(activeThemeCfg.borderColorHex.toInt())
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        )
                    }
                }
                SwiftCubeNavHost(
                    navController = navController,
                    uiState = uiState,
                    timerUiState = timerUiState,
                    timerViewModel = timerViewModel,
                    themeUiState = themeUiState,
                    themeViewModel = themeViewModel,
                    assistantUiState = assistantUiState,
                    assistantViewModel = assistantViewModel,
                    playgroundUiState = playgroundUiState,
                    playgroundViewModel = playgroundViewModel,
                    solverUiState = solverUiState,
                    solverViewModel = solverViewModel,
                    methodBookUiState = methodBookUiState,
                    methodBookViewModel = methodBookViewModel,
                    trainingUiState = trainingUiState,
                    trainingViewModel = trainingViewModel,
                    cameraTimerUiState = cameraTimerUiState,
                    cameraTimerViewModel = cameraTimerViewModel,
                    externalTimerUiState = externalTimerUiState,
                    externalTimerViewModel = externalTimerViewModel,
                    smartCubeUiState = smartCubeUiState,
                    smartCubeViewModel = smartCubeViewModel,
                    musicPlayerUiState = musicPlayerUiState,
                    musicPlayerViewModel = musicPlayerViewModel,
                    configArchiveUiState = configArchiveUiState,
                    configArchiveViewModel = configArchiveViewModel,
                    communityViewModel = communityViewModel,
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectPreferredEvent = onSelectPreferredEvent,
                    onSelectPreferredMethod = onSelectPreferredMethod,
                    onReplayOnboarding = onReplayOnboarding,
                    onOpenSignIn = onOpenSignIn,
                    onOpenSignUp = onOpenSignUp,
                    onSignOut = onSignOut,
                    onRefreshGuestSummary = onRefreshGuestSummary,
                    onSaveDisplayName = onSaveDisplayName,
                    onChangeUsername = onChangeUsername,
                    onToggleNotifications = onToggleNotifications,
                    onSyncNow = onSyncNow,
                    onMigrateGuestData = onMigrateGuestData,
                    onDeleteAccount = onDeleteAccount,
                    onClearAuthMessages = onClearAuthMessages,
                    onCompleteHomeTour = onCompleteHomeTour,
                    onDeclineHomeTour = onDeclineHomeTour,
                    onReplayHomeTour = {
                        onReplayHomeTour()
                        navigateTopLevel(PlatformModules.ROUTE_HOME)
                    },
                    onPickAvatar = onPickAvatar,
                    onRemoveAvatar = onRemoveAvatar,
                    onToggleCloudSync = onToggleCloudSync,
                    onToggleOfflineOnlyAi = onToggleOfflineOnlyAi,
                    onFullscreenChanged = { timerFullscreen = it },
                    modifier = Modifier
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                )
            }
        } else {
            Scaffold(
                containerColor = rootSurfaceColor,
                contentWindowInsets = WindowInsets.statusBars,
                bottomBar = {
                    if (!hideChrome) {
                        val activeCfg = activeThemeCfg
                        val navBarBase = if (activeCfg.useDefaultPalette) {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (hasActiveWallpaper) 0.72f else 0.94f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val navSelectedBg = if (activeCfg.useDefaultPalette) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(activeCfg.primaryColorHex.toInt())
                        }
                        val navSelectedTint = if (activeCfg.useDefaultPalette) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            Color(activeCfg.onPrimaryColorHex.toInt())
                        }
                        val navUnselectedTint = if (activeCfg.useDefaultPalette) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            Color(activeCfg.unselectedContentHex.toInt())
                        }
                        val navOuterModifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .applyUiStyleBlend(
                                config = if (activeCfg.useDefaultPalette) {
                                    activeCfg.copy(
                                        useDefaultPalette = false,
                                        hudBarShape = com.example.personalization.HudBarShape.BUBBLE,
                                        cornerRadiusDp = 32f,
                                        hudBarFillStyle = HudBarFillStyle.GLASS,
                                        hudFillOpacity = if (hasActiveWallpaper) 0.38f else 0.72f,
                                        uiStyleLayers = listOf(
                                            com.example.personalization.UiStyleLayer.PILL.storageKey,
                                            com.example.personalization.UiStyleLayer.GLASS.storageKey,
                                        ),
                                    )
                                } else {
                                    activeCfg
                                },
                                baseColor = navBarBase,
                                primaryColor = navSelectedBg,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                borderColor = if (activeCfg.useDefaultPalette) {
                                    MaterialTheme.colorScheme.outlineVariant
                                } else {
                                    Color(activeCfg.borderColorHex.toInt())
                                },
                                forButton = true,
                                maxCornerDp = 34f,
                                suppressShadow = hasActiveWallpaper,
                            )
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = navOuterModifier
                                    .heightIn(min = 62.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("floating_bottom_nav_bar"),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                topLevelItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    val pillBg = if (selected) navSelectedBg else Color.Transparent
                                    val iconTint = if (selected) navSelectedTint else navUnselectedTint
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .clickable { navigateTopLevel(item.route) }
                                            .testTag(item.testTag),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(pillBg),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.icon,
                                                contentDescription = stringResource(item.labelRes),
                                                tint = iconTint,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                SwiftCubeNavHost(
                    navController = navController,
                    uiState = uiState,
                    timerUiState = timerUiState,
                    timerViewModel = timerViewModel,
                    themeUiState = themeUiState,
                    themeViewModel = themeViewModel,
                    assistantUiState = assistantUiState,
                    assistantViewModel = assistantViewModel,
                    playgroundUiState = playgroundUiState,
                    playgroundViewModel = playgroundViewModel,
                    solverUiState = solverUiState,
                    solverViewModel = solverViewModel,
                    methodBookUiState = methodBookUiState,
                    methodBookViewModel = methodBookViewModel,
                    trainingUiState = trainingUiState,
                    trainingViewModel = trainingViewModel,
                    cameraTimerUiState = cameraTimerUiState,
                    cameraTimerViewModel = cameraTimerViewModel,
                    externalTimerUiState = externalTimerUiState,
                    externalTimerViewModel = externalTimerViewModel,
                    smartCubeUiState = smartCubeUiState,
                    smartCubeViewModel = smartCubeViewModel,
                    musicPlayerUiState = musicPlayerUiState,
                    musicPlayerViewModel = musicPlayerViewModel,
                    configArchiveUiState = configArchiveUiState,
                    configArchiveViewModel = configArchiveViewModel,
                    communityViewModel = communityViewModel,
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectPreferredEvent = onSelectPreferredEvent,
                    onSelectPreferredMethod = onSelectPreferredMethod,
                    onReplayOnboarding = onReplayOnboarding,
                    onOpenSignIn = onOpenSignIn,
                    onOpenSignUp = onOpenSignUp,
                    onSignOut = onSignOut,
                    onRefreshGuestSummary = onRefreshGuestSummary,
                    onSaveDisplayName = onSaveDisplayName,
                    onChangeUsername = onChangeUsername,
                    onToggleNotifications = onToggleNotifications,
                    onSyncNow = onSyncNow,
                    onMigrateGuestData = onMigrateGuestData,
                    onDeleteAccount = onDeleteAccount,
                    onClearAuthMessages = onClearAuthMessages,
                    onCompleteHomeTour = onCompleteHomeTour,
                    onDeclineHomeTour = onDeclineHomeTour,
                    onReplayHomeTour = {
                        onReplayHomeTour()
                        navigateTopLevel(PlatformModules.ROUTE_HOME)
                    },
                    onPickAvatar = onPickAvatar,
                    onRemoveAvatar = onRemoveAvatar,
                    onToggleCloudSync = onToggleCloudSync,
                    onToggleOfflineOnlyAi = onToggleOfflineOnlyAi,
                    onFullscreenChanged = { timerFullscreen = it },
                    modifier = Modifier.padding(innerPadding).let {
                        if (hideChrome) it.windowInsetsPadding(WindowInsets.navigationBars) else it
                    },
                )
            }
        }
    }
}

@Composable
private fun SwiftCubeNavHost(
    navController: NavHostController,
    uiState: AppUiState,
    timerUiState: TimerUiState?,
    timerViewModel: TimerViewModel?,
    themeUiState: ThemeUiState?,
    themeViewModel: ThemeViewModel?,
    assistantUiState: AssistantUiState?,
    assistantViewModel: AssistantViewModel?,
    playgroundUiState: PlaygroundUiState?,
    playgroundViewModel: PlaygroundViewModel?,
    solverUiState: SolverUiState?,
    solverViewModel: SolverViewModel?,
    methodBookUiState: MethodBookUiState?,
    methodBookViewModel: MethodBookViewModel?,
    trainingUiState: TrainingUiState?,
    trainingViewModel: TrainingViewModel?,
    cameraTimerUiState: CameraTimerUiState?,
    cameraTimerViewModel: CameraTimerViewModel?,
    externalTimerUiState: ExternalTimerUiState?,
    externalTimerViewModel: ExternalTimerViewModel?,
    smartCubeUiState: com.example.smartcube.SmartCubeUiState?,
    smartCubeViewModel: SmartCubeViewModel?,
    musicPlayerUiState: com.example.music.MusicPlayerUiState?,
    musicPlayerViewModel: MusicPlayerViewModel?,
    configArchiveUiState: com.example.archive.ConfigArchiveUiState?,
    configArchiveViewModel: ConfigArchiveViewModel?,
    communityViewModel: CommunityProfileViewModel?,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectPreferredEvent: (String) -> Unit,
    onSelectPreferredMethod: (String) -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenSignUp: () -> Unit,
    onSignOut: () -> Unit,
    onRefreshGuestSummary: () -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onChangeUsername: (String) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onMigrateGuestData: () -> Unit,
    onDeleteAccount: () -> Unit,
    onClearAuthMessages: () -> Unit,
    onCompleteHomeTour: () -> Unit,
    onDeclineHomeTour: () -> Unit,
    onReplayHomeTour: () -> Unit,
    onPickAvatar: (Uri) -> Unit,
    onRemoveAvatar: () -> Unit,
    onToggleCloudSync: (Boolean) -> Unit,
    onToggleOfflineOnlyAi: (Boolean) -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    fun requestOpenSmartCubeAr() {
        navController.navigate(PlatformModules.ROUTE_SMART_CUBE)
    }

    NavHost(
        navController = navController,
        startDestination = PlatformModules.ROUTE_HOME,
        modifier = modifier.fillMaxSize(),
    ) {
        composable(PlatformModules.ROUTE_HOME) {
            HomeScreen(
                uiState = uiState,
                timerState = timerUiState,
                onCompleteHomeTour = onCompleteHomeTour,
                onDeclineHomeTour = onDeclineHomeTour,
                onNavigate = { route ->
                    if (route in topLevelItems.map { it.route }) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    } else {
                        navController.navigate(route)
                    }
                },
            )
        }
        composable(PlatformModules.ROUTE_TIMER) {
            if (timerViewModel != null && timerUiState != null) {
                TimerScreen(
                    uiState = timerUiState,
                    viewModel = timerViewModel,
                    onOpenHistory = { tab ->
                        navController.navigate(if (tab == 1) PlatformModules.ROUTE_TIMER_STATS else PlatformModules.ROUTE_TIMER_HISTORY)
                    },
                    onOpenCustomize = { navController.navigate(PlatformModules.ROUTE_TIMER_CUSTOMIZE) },
                    onOpenSettings = { navController.navigate(PlatformModules.ROUTE_TIMER_SETTINGS) },
                    onOpenThemeEditor = { navController.navigate(PlatformModules.ROUTE_THEME_EDITOR) },
                    onOpenAssistant = { navController.navigate(PlatformModules.ROUTE_ASSISTANT) },
                    onOpenPlayground = { navController.navigate(PlatformModules.ROUTE_PLAYGROUND) },
                    onOpenCameraTimer = if (smartCubeViewModel != null) {
                        { requestOpenSmartCubeAr() }
                    } else null,
                    onOpenAutoTrackSettings = {
                        requestOpenSmartCubeAr()
                    },
                    onOpenExternalTimer = if (externalTimerViewModel != null) {
                        { navController.navigate(PlatformModules.ROUTE_TIMER_EXTERNAL) }
                    } else null,
                    onOpenMusicPlayer = { navController.navigate(PlatformModules.ROUTE_MUSIC_PLAYER) },
                    onOpenConfigArchive = { navController.navigate(PlatformModules.ROUTE_CONFIG_ARCHIVE) },
                    onOpenChangelog = { navController.navigate(PlatformModules.ROUTE_CHANGELOG) },
                    externalTimerStatusLabel = externalTimerUiState?.shortBadge,
                    onExternalKeyEvent = if (externalTimerViewModel != null) {
                        { event -> externalTimerViewModel.handleHidKeyEvent(event) }
                    } else null,
                    onFullscreenChanged = onFullscreenChanged,
                )
            } else {
                val timerModule = PlatformModules.findById("timer") ?: PlatformModules.all.first()
                ModuleStatusScreen(
                    module = timerModule,
                    onBack = null,
                    onOpenStatistics = { navController.navigate(PlatformModules.moduleRoute("statistics")) },
                )
            }
        }
        composable(PlatformModules.ROUTE_TIMER_HISTORY) {
            if (timerViewModel != null && timerUiState != null) {
                HistoryAndStatsScreen(
                    uiState = timerUiState,
                    initialTab = 0,
                    onAddManualSolve = timerViewModel::addManualSolve,
                    onUpdateSolve = timerViewModel::updateSolveFull,
                    onDeleteSolve = timerViewModel::deleteSolve,
                    onToggleLock = timerViewModel::toggleSolveLock,
                    onDeleteSelectedSolves = timerViewModel::deleteSelectedSolves,
                    onClearHistory = timerViewModel::clearActiveSessionHistory,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_TIMER_STATS) {
            if (timerViewModel != null && timerUiState != null) {
                HistoryAndStatsScreen(
                    uiState = timerUiState,
                    initialTab = 1,
                    onAddManualSolve = timerViewModel::addManualSolve,
                    onUpdateSolve = timerViewModel::updateSolveFull,
                    onDeleteSolve = timerViewModel::deleteSolve,
                    onToggleLock = timerViewModel::toggleSolveLock,
                    onDeleteSelectedSolves = timerViewModel::deleteSelectedSolves,
                    onClearHistory = timerViewModel::clearActiveSessionHistory,
                    onBack = { navController.popBackStack() },
                )
            } else {
                val statsModule = PlatformModules.findById("statistics") ?: PlatformModules.all.first()
                ModuleStatusScreen(module = statsModule, onBack = { navController.popBackStack() })
            }
        }
        composable(PlatformModules.ROUTE_TIMER_CUSTOMIZE) {
            if (timerViewModel != null && timerUiState != null) {
                TimerCustomizationScreen(
                    uiState = timerUiState,
                    onUpdateStyle = timerViewModel::updateStyle,
                    onPickBackgroundImage = timerViewModel::setBackgroundImageFromUri,
                    onClearBackgroundImage = timerViewModel::clearBackgroundImage,
                    onApplyPreset = timerViewModel::applyPreset,
                    onSaveNewPreset = timerViewModel::saveNewPreset,
                    onRenamePreset = timerViewModel::renamePreset,
                    onDuplicatePreset = timerViewModel::duplicatePreset,
                    onDeletePreset = timerViewModel::deletePreset,
                    onRestoreDefault = timerViewModel::restoreDefaultPreset,
                    onExportPreset = timerViewModel::exportPresetJson,
                    onClearExportedPreset = timerViewModel::clearExportedPresetJson,
                    onImportPreset = timerViewModel::importPresetJson,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_TIMER_SETTINGS) {
            if (timerViewModel != null && timerUiState != null) {
                TimerSettingsScreen(
                    uiState = timerUiState,
                    onUpdateSettings = timerViewModel::updateSettings,
                    onOpenCustomize = { navController.navigate(PlatformModules.ROUTE_TIMER_CUSTOMIZE) },
                    onExportBackup = timerViewModel::exportBackup,
                    onClearExportedBackup = timerViewModel::clearExportedBackup,
                    onImportBackup = timerViewModel::importBackup,
                    onClearImportSummary = timerViewModel::clearImportSummary,
                    onBack = { navController.popBackStack() },
                    onOpenArTimer = if (smartCubeViewModel != null) {
                        { requestOpenSmartCubeAr() }
                    } else null,
                    onOpenAutoTrackSettings = {
                        requestOpenSmartCubeAr()
                    },
                    onExportCsv = timerViewModel::exportCsv,
                    onClearExportedCsv = timerViewModel::clearExportedCsv,
                )
            }
        }
        composable(PlatformModules.ROUTE_SMART_CUBE) {
            if (smartCubeViewModel != null && smartCubeUiState != null) {
                val active3x3Scramble = if (timerUiState?.activeEvent?.id == "333") {
                    timerUiState.currentScramble
                } else {
                    ""
                }
                SmartCubeScreen(
                    uiState = smartCubeUiState,
                    viewModel = smartCubeViewModel,
                    initialScramble = active3x3Scramble,
                    appearance = playgroundUiState?.appearance ?: CubeAppearanceConfig(),
                    timerPrecision = timerUiState?.settings?.precision ?: TimePrecision.CENTISECONDS,
                    inspectionEnabled = timerUiState?.settings?.inspectionEnabled ?: true,
                    inspectionDurationSec = timerUiState?.settings?.inspectionDurationSec ?: 15,
                    inspectionAudioAlerts = timerUiState?.settings?.inspectionAudioAlerts ?: true,
                    onToggleInspection = timerViewModel?.let { tvm ->
                        { enabled -> tvm.updateSettings { it.copy(inspectionEnabled = enabled) } }
                    },
                    onBack = { navController.popBackStack() },
                    onOpenHistory = { navController.navigate(PlatformModules.ROUTE_TIMER_HISTORY) },
                    onOpenSettings = { navController.navigate(PlatformModules.ROUTE_SETTINGS) },
                    onOpenConfigArchive = { navController.navigate(PlatformModules.ROUTE_CONFIG_ARCHIVE) },
                    onOpenMusicPlayer = { navController.navigate(PlatformModules.ROUTE_MUSIC_PLAYER) },
                    onOpenChangelog = { navController.navigate(PlatformModules.ROUTE_CHANGELOG) },
                )
            }
        }
        composable(PlatformModules.ROUTE_TIMER_CAMERA) {
            // Replaced camera AR with real Bluetooth Smart Cube AR (CubePulse-style).
            if (smartCubeViewModel != null && smartCubeUiState != null) {
                val active3x3Scramble = if (timerUiState?.activeEvent?.id == "333") {
                    timerUiState.currentScramble
                } else {
                    ""
                }
                SmartCubeScreen(
                    uiState = smartCubeUiState,
                    viewModel = smartCubeViewModel,
                    initialScramble = active3x3Scramble,
                    appearance = playgroundUiState?.appearance ?: CubeAppearanceConfig(),
                    timerPrecision = timerUiState?.settings?.precision ?: TimePrecision.CENTISECONDS,
                    inspectionEnabled = timerUiState?.settings?.inspectionEnabled ?: true,
                    inspectionDurationSec = timerUiState?.settings?.inspectionDurationSec ?: 15,
                    inspectionAudioAlerts = timerUiState?.settings?.inspectionAudioAlerts ?: true,
                    onToggleInspection = timerViewModel?.let { tvm ->
                        { enabled -> tvm.updateSettings { it.copy(inspectionEnabled = enabled) } }
                    },
                    onBack = { navController.popBackStack() },
                    onOpenHistory = { navController.navigate(PlatformModules.ROUTE_TIMER_HISTORY) },
                    onOpenSettings = { navController.navigate(PlatformModules.ROUTE_SETTINGS) },
                    onOpenConfigArchive = { navController.navigate(PlatformModules.ROUTE_CONFIG_ARCHIVE) },
                    onOpenMusicPlayer = { navController.navigate(PlatformModules.ROUTE_MUSIC_PLAYER) },
                    onOpenChangelog = { navController.navigate(PlatformModules.ROUTE_CHANGELOG) },
                )
            }
        }
        composable(PlatformModules.ROUTE_AUTO_TRACK_SETTINGS) {
            if (smartCubeViewModel != null && smartCubeUiState != null) {
                val active3x3Scramble = if (timerUiState?.activeEvent?.id == "333") {
                    timerUiState.currentScramble
                } else {
                    ""
                }
                SmartCubeScreen(
                    uiState = smartCubeUiState,
                    viewModel = smartCubeViewModel,
                    initialScramble = active3x3Scramble,
                    appearance = playgroundUiState?.appearance ?: CubeAppearanceConfig(),
                    timerPrecision = timerUiState?.settings?.precision ?: TimePrecision.CENTISECONDS,
                    inspectionEnabled = timerUiState?.settings?.inspectionEnabled ?: true,
                    inspectionDurationSec = timerUiState?.settings?.inspectionDurationSec ?: 15,
                    inspectionAudioAlerts = timerUiState?.settings?.inspectionAudioAlerts ?: true,
                    onToggleInspection = timerViewModel?.let { tvm ->
                        { enabled -> tvm.updateSettings { it.copy(inspectionEnabled = enabled) } }
                    },
                    onBack = { navController.popBackStack() },
                    onOpenHistory = { navController.navigate(PlatformModules.ROUTE_TIMER_HISTORY) },
                    onOpenSettings = { navController.navigate(PlatformModules.ROUTE_SETTINGS) },
                    onOpenConfigArchive = { navController.navigate(PlatformModules.ROUTE_CONFIG_ARCHIVE) },
                    onOpenMusicPlayer = { navController.navigate(PlatformModules.ROUTE_MUSIC_PLAYER) },
                    onOpenChangelog = { navController.navigate(PlatformModules.ROUTE_CHANGELOG) },
                )
            }
        }
        composable(PlatformModules.ROUTE_MUSIC_PLAYER) {
            if (musicPlayerViewModel != null && musicPlayerUiState != null) {
                MusicPlayerScreen(
                    uiState = musicPlayerUiState,
                    viewModel = musicPlayerViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_CHANGELOG) {
            ChangelogScreen(
                onBack = { navController.popBackStack() },
                onCheckItOut = { targetRoute ->
                    if (targetRoute in topLevelItems.map { it.route }) {
                        navController.navigate(targetRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    } else if (targetRoute != PlatformModules.ROUTE_CHANGELOG) {
                        navController.navigate(targetRoute)
                    }
                },
            )
        }
        composable(PlatformModules.ROUTE_CONFIG_ARCHIVE) {
            if (configArchiveViewModel != null && configArchiveUiState != null) {
                ConfigArchiveScreen(
                    uiState = configArchiveUiState,
                    viewModel = configArchiveViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_TIMER_EXTERNAL) {
            if (externalTimerViewModel != null && externalTimerUiState != null) {
                ExternalTimerScreen(
                    uiState = externalTimerUiState,
                    viewModel = externalTimerViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_THEME_EDITOR) {
            if (themeViewModel != null && themeUiState != null) {
                ThemeEditorScreen(
                    uiState = themeUiState,
                    onUpdateConfig = themeViewModel::updateConfig,
                    onApplyPreset = themeViewModel::applyPreset,
                    onSaveNewPreset = { name -> themeViewModel.saveNewPreset(name) },
                    onRenamePreset = themeViewModel::renamePreset,
                    onDuplicatePreset = themeViewModel::duplicatePreset,
                    onDeletePreset = themeViewModel::deletePreset,
                    onResetDefault = themeViewModel::resetToDefault,
                    onExportPreset = themeViewModel::exportPresetJson,
                    onExportCurrent = themeViewModel::exportCurrentAsJson,
                    onClearExportedJson = themeViewModel::clearExportedJson,
                    onImportJson = themeViewModel::importPresetJson,
                    onPickBackgroundImage = themeViewModel::setBackgroundImage,
                    onClearBackgroundImage = themeViewModel::clearBackgroundImage,
                    onPickBackgroundVideo = themeViewModel::setBackgroundVideo,
                    onClearBackgroundVideo = themeViewModel::clearBackgroundVideo,
                    onDismissBanner = themeViewModel::dismissBanner,
                    onBack = { navController.popBackStack() },
                    themeMode = uiState.themeMode,
                    onSelectThemeMode = onSelectThemeMode,
                    onUpdatePreview = themeViewModel::updatePreview,
                    onApplyPreview = themeViewModel::applyPreview,
                    onCancelPreview = themeViewModel::cancelPreview,
                )
            }
        }
        composable(PlatformModules.ROUTE_ASSISTANT) {
            if (assistantViewModel != null && assistantUiState != null) {
                val precision = timerUiState?.settings?.precision ?: TimePrecision.CENTISECONDS
                val snapshot = AssistantContextSnapshot(
                    eventLabel = timerUiState?.activeEvent?.shortLabel ?: uiState.preferredEvent,
                    sessionName = timerUiState?.activeSession?.name ?: "Main",
                    currentScramble = timerUiState?.currentScramble.orEmpty(),
                    totalSolves = timerUiState?.stats?.totalCount ?: 0,
                    bestSingleFormatted = timerUiState?.stats?.bestSingleMs?.let { TimeFormatter.format(it, precision) },
                    ao5Formatted = timerUiState?.stats?.currentAo5Ms?.let { TimeFormatter.format(it, precision) },
                    ao12Formatted = timerUiState?.stats?.currentAo12Ms?.let { TimeFormatter.format(it, precision) },
                    meanFormatted = timerUiState?.stats?.sessionMeanMs?.let { TimeFormatter.format(it, precision) },
                    dnfCount = timerUiState?.solves?.count { it.penalty == SolvePenalty.DNF } ?: 0,
                    plusTwoCount = timerUiState?.solves?.count { it.penalty == SolvePenalty.PLUS_TWO } ?: 0,
                    displayVersion = AppVersion.displayVersion,
                    preferredMethod = uiState.preferredMethod,
                    authConfigured = uiState.isAuthBackendConfigured,
                    playgroundCubeSize = playgroundUiState?.cubeSize,
                    playgroundIsSolved = playgroundUiState?.isSolved,
                    playgroundMoveCount = playgroundUiState?.historyCursor ?: 0,
                    playgroundLastMove = playgroundUiState?.lastAppliedMove?.raw,
                    playgroundAlgorithm = playgroundUiState?.algorithmInput.orEmpty(),
                    playgroundLoadedScramble = playgroundUiState?.loadedScrambleText.orEmpty(),
                    solverCubeSize = solverUiState?.cubeSize,
                    solverIsValid = solverUiState?.validation?.isValidForSolver,
                    solverValidationSummary = solverUiState?.validation?.summary,
                    solverNotation = solverUiState?.solutionNotation.orEmpty(),
                    solverMoveCount = solverUiState?.solutionMoves?.size ?: 0,
                    solverCurrentStep = solverUiState?.currentStepIndex ?: 0,
                    solverCurrentMoveText = solverUiState?.currentExplanation?.headline,
                    solverExplanationMode = solverUiState?.explanationMode?.name,
                    methodBookCurrentMethod = methodBookUiState?.selectedMethod?.title,
                    methodBookCurrentLessonTitle = methodBookUiState?.activeLesson?.title,
                    methodBookCurrentStage = methodBookUiState?.activeLesson?.let { methodBookUiState.activeStage.title },
                    methodBookMasteredCount = methodBookUiState?.progress?.lessonProgress?.values?.count {
                        it.computeMasteryStatus() == MasteryStatus.MASTERED
                    } ?: 0,
                    methodBookTotalLessons = MethodBookCatalog.lessons.size,
                    methodBookNeedsReviewTitle = methodBookUiState?.let { mb ->
                        MethodBookCatalog.lessons.firstOrNull { l ->
                            mb.progress.lessonProgress[l.id]?.computeMasteryStatus() == MasteryStatus.NEEDS_REVIEW
                        }?.title
                    },
                    methodBookInChallenge = methodBookUiState?.activeLesson != null &&
                        methodBookUiState.activeStage == LessonStage.STAGE_C_CHALLENGE,
                    methodBookChallengeObjective = methodBookUiState?.activeChallengeVariant?.title,
                    trainingTodaySessions = trainingUiState?.analytics?.todaySessions ?: 0,
                    trainingDailyGoal = trainingUiState?.progress?.goals?.dailySessionTarget ?: 5,
                    trainingTotalSessions = trainingUiState?.analytics?.totalSessions ?: 0,
                    trainingOverallAccuracyPct = trainingUiState?.analytics?.overallAccuracyPct,
                    trainingCrossAvgMoves = trainingUiState?.analytics?.avgCrossMoves,
                    trainingWeakAreaTop = trainingUiState?.analytics?.weakAreas?.firstOrNull()?.area,
                    trainingActiveTab = trainingUiState?.activeTab?.label,
                    trainingInChallenge = trainingUiState?.let { tr ->
                        (tr.activeTab == com.example.training.TrainingTab.F2L && tr.f2l.mode == DrillInteractionMode.CHALLENGE) ||
                            (tr.activeTab == com.example.training.TrainingTab.OLL_PLL && tr.lastLayer.mode == DrillInteractionMode.CHALLENGE)
                    } ?: false,
                )
                AssistantScreen(
                    uiState = assistantUiState,
                    contextSnapshot = snapshot,
                    onSendMessage = assistantViewModel::sendMessage,
                    onClearConversation = assistantViewModel::clearConversation,
                    onNavigate = { route ->
                        if (route in topLevelItems.map { it.route }) {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        } else {
                            navController.navigate(route)
                        }
                    },
                    onUpdateAssistantPrefs = { transform ->
                        themeViewModel?.updateConfig(transform)
                    },
                    onRetryOnline = assistantViewModel::retryOnline,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_PLAYGROUND) {
            if (playgroundViewModel != null && playgroundUiState != null) {
                PlaygroundScreen(
                    uiState = playgroundUiState,
                    viewModel = playgroundViewModel,
                    timerEvent = timerUiState?.activeEvent,
                    timerScramble = timerUiState?.currentScramble.orEmpty(),
                    onOpenAppearance = { navController.navigate(PlatformModules.ROUTE_PLAYGROUND_APPEARANCE) },
                    onOpenAssistant = { navController.navigate(PlatformModules.ROUTE_ASSISTANT) },
                    onBack = { navController.popBackStack() },
                    onSendToSolver = if (solverViewModel != null) {
                        {
                            solverViewModel.loadFromPlayground(playgroundUiState.cubeState)
                            navController.navigate(PlatformModules.ROUTE_SOLVER)
                        }
                    } else null,
                )
            } else {
                val playgroundModule = PlatformModules.findById("playground_3d") ?: PlatformModules.all.first()
                ModuleStatusScreen(
                    module = playgroundModule,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_PLAYGROUND_APPEARANCE) {
            if (playgroundViewModel != null && playgroundUiState != null) {
                CubeAppearanceScreen(
                    uiState = playgroundUiState,
                    viewModel = playgroundViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_SOLVER) {
            if (solverViewModel != null && solverUiState != null) {
                SolverScreen(
                    uiState = solverUiState,
                    viewModel = solverViewModel,
                    appearance = playgroundUiState?.appearance ?: CubeAppearanceConfig(),
                    playgroundCubeState = playgroundUiState?.cubeState,
                    timerEvent = timerUiState?.activeEvent,
                    timerScramble = timerUiState?.currentScramble.orEmpty(),
                    onSendStateToPlayground = { cubeState ->
                        playgroundViewModel?.restoreCubeStateFromJson(cubeState.serialize())
                        navController.navigate(PlatformModules.ROUTE_PLAYGROUND)
                    },
                    onOpenAssistant = { navController.navigate(PlatformModules.ROUTE_ASSISTANT) },
                    onBack = { navController.popBackStack() },
                )
            } else {
                val solverModule = PlatformModules.findById("solver") ?: PlatformModules.all.first()
                ModuleStatusScreen(
                    module = solverModule,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_TRAINING) {
            if (trainingViewModel != null && trainingUiState != null) {
                TrainingScreen(
                    uiState = trainingUiState,
                    viewModel = trainingViewModel,
                    appearance = playgroundUiState?.appearance ?: CubeAppearanceConfig(),
                    timerPrecision = timerUiState?.settings?.precision ?: TimePrecision.CENTISECONDS,
                    onOpenAssistant = { navController.navigate(PlatformModules.ROUTE_ASSISTANT) },
                    onBack = { navController.popBackStack() },
                    isTopLevelLearningBook = false,
                )
            } else {
                val trainingModule = PlatformModules.findById("training") ?: PlatformModules.all.first()
                ModuleStatusScreen(
                    module = trainingModule,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable(PlatformModules.ROUTE_LEARNING_BOOK) {
            if (trainingViewModel != null && trainingUiState != null) {
                TrainingScreen(
                    uiState = trainingUiState,
                    viewModel = trainingViewModel,
                    appearance = playgroundUiState?.appearance ?: CubeAppearanceConfig(),
                    timerPrecision = timerUiState?.settings?.precision ?: TimePrecision.CENTISECONDS,
                    onOpenAssistant = { navController.navigate(PlatformModules.ROUTE_ASSISTANT) },
                    onBack = {
                        navController.navigate(PlatformModules.ROUTE_HOME) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    isTopLevelLearningBook = true,
                )
            } else {
                val trainingModule = PlatformModules.findById("training") ?: PlatformModules.all.first()
                ModuleStatusScreen(
                    module = trainingModule,
                    onBack = null,
                )
            }
        }
        composable(PlatformModules.ROUTE_PLAY) {
            PlayHubScreen(
                onOpenModule = { spec -> navController.navigate(spec.route) },
            )
        }
        composable(PlatformModules.ROUTE_COMMUNITY) {
            // Accounts and Community are removed in V1.0.0; redirect legacy deep links to Changelog.
            ChangelogScreen(
                onBack = { navController.popBackStack() },
                onCheckItOut = { targetRoute ->
                    if (targetRoute in topLevelItems.map { it.route }) {
                        navController.navigate(targetRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    } else if (targetRoute != PlatformModules.ROUTE_CHANGELOG) {
                        navController.navigate(targetRoute)
                    }
                },
            )
        }
        composable(PlatformModules.ROUTE_SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                onSelectThemeMode = onSelectThemeMode,
                onSelectPreferredEvent = onSelectPreferredEvent,
                onSelectPreferredMethod = onSelectPreferredMethod,
                onReplayOnboarding = onReplayOnboarding,
                onReplayHomeTour = onReplayHomeTour,
                onOpenSignIn = onOpenSignIn,
                onOpenSignUp = onOpenSignUp,
                onSignOut = onSignOut,
                onToggleNotifications = onToggleNotifications,
                onToggleCloudSync = onToggleCloudSync,
                onToggleOfflineOnlyAi = onToggleOfflineOnlyAi,
                reducedMotion = themeUiState?.config?.reducedMotion ?: false,
                onToggleReducedMotion = { reduced ->
                    themeViewModel?.updateConfig { it.copy(reducedMotion = reduced) }
                },
                fontScale = themeUiState?.config?.fontScale ?: 1f,
                onSelectFontScale = { scale ->
                    themeViewModel?.updateConfig { it.copy(fontScale = scale) }
                },
                timerInspectionEnabled = timerUiState?.settings?.inspectionEnabled ?: false,
                timerInspectionSeconds = timerUiState?.settings?.inspectionDurationSec ?: 15,
                onClearAssistantCache = { assistantViewModel?.clearConversation() },
                assistantMessageCount = assistantUiState?.messages?.size ?: 0,
                solveCount = timerUiState?.stats?.totalCount ?: 0,
                sessionCount = timerUiState?.sessions?.size ?: 0,
                arTimerEnabled = timerUiState?.settings?.arTimerEnabled ?: false,
                onToggleArTimer = timerViewModel?.let { tvm ->
                    { enabled -> tvm.updateSettings { it.copy(arTimerEnabled = enabled) } }
                },
                onNavigate = { route ->
                    if (route == PlatformModules.ROUTE_TIMER_CAMERA || route == PlatformModules.ROUTE_AUTO_TRACK_SETTINGS) {
                        requestOpenSmartCubeAr()
                    } else {
                        navController.navigate(route)
                    }
                },
            )
        }
        composable(PlatformModules.ROUTE_ACCOUNT) {
            // Accounts/profiles removed in V1.0.0; route legacy links to local Config & Archive.
            if (configArchiveViewModel != null && configArchiveUiState != null) {
                ConfigArchiveScreen(
                    uiState = configArchiveUiState,
                    viewModel = configArchiveViewModel,
                    onBack = { navController.popBackStack() },
                )
            } else {
                ChangelogScreen(
                    onBack = { navController.popBackStack() },
                    onCheckItOut = { targetRoute -> navController.navigate(targetRoute) },
                )
            }
        }
        composable(PlatformModules.ROUTE_SOCIAL) {
            ChangelogScreen(
                onBack = { navController.popBackStack() },
                onCheckItOut = { targetRoute -> navController.navigate(targetRoute) },
            )
        }
        composable(PlatformModules.ROUTE_ROADMAP) {
            RoadmapScreen(
                onOpenModule = { spec ->
                    when (spec.route) {
                        PlatformModules.ROUTE_HOME,
                        PlatformModules.ROUTE_TIMER,
                        PlatformModules.ROUTE_SETTINGS,
                        -> {
                            navController.navigate(spec.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                            }
                        }
                        else -> navController.navigate(spec.route)
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "${PlatformModules.ROUTE_MODULE_PREFIX}{moduleId}",
            arguments = listOf(navArgument("moduleId") { type = NavType.StringType }),
        ) { entry ->
            val moduleId = entry.arguments?.getString("moduleId")
            val module = PlatformModules.findById(moduleId)
            if (module != null) {
                ModuleStatusScreen(
                    module = module,
                    onBack = { navController.popBackStack() },
                )
            } else {
                RoadmapScreen(
                    onOpenModule = { spec -> navController.navigate(spec.route) },
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
