package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cloud.BackendStatus
import com.example.core.AppVersion
import com.example.model.CubingDefaults
import com.example.model.PlatformModules
import com.example.model.ThemeMode
import com.example.ui.AppUiState
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.onboarding.SelectionChip
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: AppUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectPreferredEvent: (String) -> Unit,
    onSelectPreferredMethod: (String) -> Unit,
    onReplayOnboarding: () -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSignIn: () -> Unit = {},
    onOpenSignUp: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onReplayHomeTour: () -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit = {},
    onToggleCloudSync: (Boolean) -> Unit = {},
    onToggleOfflineOnlyAi: (Boolean) -> Unit = {},
    reducedMotion: Boolean = false,
    onToggleReducedMotion: (Boolean) -> Unit = {},
    fontScale: Float = 1f,
    onSelectFontScale: (Float) -> Unit = {},
    timerInspectionEnabled: Boolean = false,
    timerInspectionSeconds: Int = 15,
    onClearAssistantCache: () -> Unit = {},
    assistantMessageCount: Int = 0,
    solveCount: Int = 0,
    sessionCount: Int = 0,
    arTimerEnabled: Boolean = false,
    onToggleArTimer: ((Boolean) -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = SwiftCubeSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xl),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Organized controls across your workspace, account, privacy, and device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 1. Account
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Account")
                HairlinePanel {
                    val profile = uiState.accountProfile
                    val statusLabel = when (uiState.backendStatus) {
                        BackendStatus.CONNECTED -> "Google Sign-In · Connected"
                        BackendStatus.CONNECTING -> "Connecting…"
                        BackendStatus.OFFLINE -> "Google Sign-In · Offline"
                        BackendStatus.CONFIGURATION_MISSING -> "Configuration missing"
                        BackendStatus.AUTHENTICATION_REQUIRED -> "Sign in required"
                        BackendStatus.AUTHENTICATION_FAILED -> "Authentication failed"
                    }
                    if (profile != null) {
                        KeyValueRow(
                            label = "Status",
                            value = when (uiState.backendStatus) {
                                BackendStatus.OFFLINE -> "Signed in · Offline"
                                BackendStatus.CONNECTING -> "Syncing…"
                                BackendStatus.AUTHENTICATION_FAILED -> "Signed in · Attention needed"
                                else -> "Signed in · Connected"
                            },
                            monoValue = false,
                        )
                        KeyValueRow(label = "Username", value = "@${profile.username}")
                        KeyValueRow(label = "Email", value = profile.email, monoValue = false)
                        SettingsActionRow(
                            title = "Manage Profile & Account",
                            trailing = if (uiState.backendStatus == BackendStatus.OFFLINE) "Cached" else "Cloud",
                            onClick = { onNavigate(PlatformModules.ROUTE_ACCOUNT) },
                            testTag = "settings_open_account",
                            showDivider = true,
                        )
                        SettingsActionRow(
                            title = "Sign out",
                            trailing = "Google",
                            onClick = onSignOut,
                            testTag = "settings_sign_out_button",
                            showDivider = false,
                        )
                    } else {
                        KeyValueRow(
                            label = "Session",
                            value = if (uiState.isGuest) "Guest (local only)" else "Signed out",
                            monoValue = false,
                        )
                        KeyValueRow(
                            label = "Backend status",
                            value = statusLabel,
                            monoValue = false,
                        )
                        if (uiState.backendStatus != BackendStatus.CONNECTED) {
                            Text(
                                text = uiState.backendStatusDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Xs),
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        SettingsActionRow(
                            title = "Sign In",
                            trailing = if (uiState.backendStatus == BackendStatus.AUTHENTICATION_REQUIRED ||
                                uiState.backendStatus == BackendStatus.CONNECTED
                            ) "Google" else uiState.backendStatus.label,
                            onClick = onOpenSignIn,
                            testTag = "settings_open_sign_in",
                            showDivider = true,
                        )
                        SettingsActionRow(
                            title = "Create Cloud Profile",
                            trailing = if (uiState.backendStatus == BackendStatus.AUTHENTICATION_REQUIRED ||
                                uiState.backendStatus == BackendStatus.CONNECTED
                            ) "Google" else "Guest ready",
                            onClick = onOpenSignUp,
                            testTag = "settings_open_sign_up",
                            showDivider = false,
                        )
                    }
                }
            }

            // 1b. Auto Track (AR Camera Timer)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Auto Track")
                HairlinePanel {
                    if (onToggleArTimer != null) {
                        SettingsSwitchRow(
                            title = "Enable Auto Track",
                            subtitle = "Track your physical 3×3 cube via rear camera for auto-start, live 3D sync, and WCA inspection.",
                            checked = arTimerEnabled,
                            onCheckedChange = onToggleArTimer,
                            testTag = "settings_auto_track_switch",
                        )
                    }
                    SettingsActionRow(
                        title = "Auto Track Settings & Calibration",
                        subtitle = "Backdrop mode, wallpaper, lighting calibration, 8s voice cue & 3D cube layout.",
                        trailing = if (arTimerEnabled) "Active" else "Configure",
                        onClick = { onNavigate(PlatformModules.ROUTE_AUTO_TRACK_SETTINGS) },
                        testTag = "settings_open_auto_track_settings",
                        showDivider = arTimerEnabled,
                    )
                    if (arTimerEnabled) {
                        SettingsActionRow(
                            title = "Launch Auto Track",
                            subtitle = "Open full-screen landscape/portrait Auto Track camera solve HUD.",
                            trailing = "Camera",
                            onClick = { onNavigate(PlatformModules.ROUTE_TIMER_CAMERA) },
                            testTag = "settings_open_auto_track_camera",
                            showDivider = false,
                        )
                    }
                }
            }

            // 2. General
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "General")
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_preferred_event),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            CubingDefaults.supportedEvents.forEach { event ->
                                SelectionChip(
                                    label = event,
                                    selected = uiState.preferredEvent == event,
                                    onClick = { onSelectPreferredEvent(event) },
                                    testTag = "settings_event_${event.replace(" ", "_")}",
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = stringResource(R.string.onboarding_preferred_method),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            CubingDefaults.supportedMethods.forEach { method ->
                                SelectionChip(
                                    label = method,
                                    selected = uiState.preferredMethod == method,
                                    onClick = { onSelectPreferredMethod(method) },
                                    testTag = "settings_method_$method",
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        title = stringResource(R.string.action_replay_tour),
                        trailing = "Home spotlight",
                        onClick = onReplayHomeTour,
                        testTag = "settings_replay_home_tour",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.action_replay_onboarding),
                        trailing = "Setup flow",
                        onClick = onReplayOnboarding,
                        testTag = "settings_replay_onboarding",
                        showDivider = false,
                    )
                }
            }

            // 3. Timer, 4. Inspection, 5. Scramble
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Timer, Inspection & Scramble")
                HairlinePanel {
                    SettingsActionRow(
                        title = "Timer",
                        subtitle = "Precision, hold-to-start, keyboard, haptics, and penalties.",
                        trailing = "Configure",
                        onClick = { onNavigate(PlatformModules.ROUTE_TIMER_SETTINGS) },
                        testTag = "settings_open_timer_settings",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Inspection",
                        subtitle = if (timerInspectionEnabled) "Enabled (${timerInspectionSeconds}s WCA countdown)" else "Disabled",
                        trailing = "Adjust",
                        onClick = { onNavigate(PlatformModules.ROUTE_TIMER_SETTINGS) },
                        testTag = "settings_open_inspection_settings",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Scramble",
                        subtitle = "WCA TNoodle random-state scrambles and display options.",
                        trailing = "Manage",
                        onClick = { onNavigate(PlatformModules.ROUTE_TIMER_SETTINGS) },
                        testTag = "settings_open_scramble_settings",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "External Timer (BLE / HID)",
                        trailing = "Pair",
                        onClick = { onNavigate(PlatformModules.ROUTE_TIMER_EXTERNAL) },
                        testTag = "settings_open_external_timer",
                        showDivider = false,
                    )
                }
            }

            // 6. Cube
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Cube")
                HairlinePanel {
                    SettingsActionRow(
                        title = "Cube & playground appearance",
                        subtitle = "Stickers, color schemes, borders, and 3D presets.",
                        trailing = "Active",
                        onClick = { onNavigate(PlatformModules.ROUTE_PLAYGROUND_APPEARANCE) },
                        testTag = "settings_open_cube_appearance",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Cube Solver",
                        trailing = "2×2 & 3×3",
                        onClick = { onNavigate(PlatformModules.ROUTE_SOLVER) },
                        testTag = "settings_open_solver",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Method Book",
                        trailing = "6 stages",
                        onClick = { onNavigate(PlatformModules.ROUTE_METHOD_BOOK) },
                        testTag = "settings_open_method_book",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Training Lab",
                        trailing = "Cross · F2L · LL",
                        onClick = { onNavigate(PlatformModules.ROUTE_TRAINING) },
                        testTag = "settings_open_training",
                        showDivider = false,
                    )
                }
            }

            // 7. Appearance & 8. Personalization
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Appearance & Personalization")
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_theme_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                SelectionChip(
                                    label = mode.label,
                                    selected = uiState.themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "settings_theme_${mode.storageKey}",
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.settings_dynamic_color_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        title = "Personalization",
                        subtitle = "Wallpapers, accents, Auto Track cube, timer, preview, presets & reset.",
                        trailing = "App-wide",
                        onClick = { onNavigate(PlatformModules.ROUTE_THEME_EDITOR) },
                        testTag = "settings_open_theme_editor",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Timer customization",
                        subtitle = "Dashboard panels, arrangement, typography, and presets.",
                        trailing = "Active",
                        onClick = { onNavigate(PlatformModules.ROUTE_TIMER_CUSTOMIZE) },
                        testTag = "settings_open_timer_customize",
                        showDivider = false,
                    )
                }
            }

            // 9. AI Assistant & 10. Online/Offline Assistant
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "AI Assistant · Online / Offline")
                HairlinePanel {
                    SettingsActionRow(
                        title = "SWIFT AI Assistant",
                        trailing = if (uiState.offlineOnlyAssistant) "Offline only" else "Online + Offline",
                        onClick = { onNavigate(PlatformModules.ROUTE_ASSISTANT) },
                        testTag = "settings_open_assistant",
                        showDivider = true,
                    )
                    SettingsSwitchRow(
                        title = "Offline-only assistant mode",
                        subtitle = "Routes all prompts to the built-in speedcubing coach and blocks cloud AI requests.",
                        checked = uiState.offlineOnlyAssistant,
                        onCheckedChange = onToggleOfflineOnlyAi,
                        testTag = "settings_offline_ai_switch",
                        showDivider = false,
                    )
                }
            }

            // 11. Notifications, 12. Cloud Sync, 13. Privacy
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Notifications, Cloud Sync & Privacy")
                HairlinePanel {
                    SettingsSwitchRow(
                        title = "Notifications preference",
                        subtitle = "Persisted locally and synced when signed in. Push delivery (FCM) is not enabled in this build.",
                        checked = uiState.notificationsEnabled,
                        onCheckedChange = onToggleNotifications,
                        testTag = "settings_notifications_switch",
                    )
                    SettingsSwitchRow(
                        title = "Cloud sync enabled",
                        subtitle = if (uiState.isCloudOnline) {
                            "Sync sessions and solves with your Google account when signed in."
                        } else {
                            "Currently offline — changes stay queued on this device."
                        },
                        checked = uiState.cloudSyncEnabled,
                        onCheckedChange = onToggleCloudSync,
                        testTag = "settings_cloud_sync_switch",
                    )
                    Text(
                        text = "Privacy: Your profile, sessions, solves, snapshots, and AI history are strictly scoped to your account UID via zero-trust Firestore rules. Profile photos use the zero-permission Android Photo Picker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    )
                }
            }

            // 14. Accessibility
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Accessibility")
                HairlinePanel {
                    SettingsSwitchRow(
                        title = "Reduced motion",
                        subtitle = "Minimizes animations across the app and UI transitions.",
                        checked = reducedMotion,
                        onCheckedChange = onToggleReducedMotion,
                        testTag = "settings_reduced_motion_switch",
                    )
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = "App text scale",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val scales = listOf(0.9f to "90%", 1.0f to "100%", 1.15f to "115%", 1.25f to "125%")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            scales.forEach { (value, label) ->
                                SelectionChip(
                                    label = label,
                                    selected = abs(fontScale - value) < 0.03f,
                                    onClick = { onSelectFontScale(value) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "settings_font_scale_${label.removeSuffix("%")}",
                                )
                            }
                        }
                    }
                }
            }

            // 15. Storage and Cache
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Storage and Cache")
                HairlinePanel {
                    KeyValueRow(label = "Local sessions", value = sessionCount.toString())
                    KeyValueRow(label = "Local solves", value = solveCount.toString())
                    KeyValueRow(label = "AI messages cached", value = assistantMessageCount.toString())
                    SettingsActionRow(
                        title = "Backup & restore JSON",
                        subtitle = "Export solves before uninstalling a testing APK.",
                        trailing = "Open",
                        onClick = { onNavigate(PlatformModules.ROUTE_TIMER_SETTINGS) },
                        testTag = "settings_open_backup_restore",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Clear AI chat cache",
                        trailing = if (assistantMessageCount > 0) "Clear" else "Empty",
                        onClick = onClearAssistantCache,
                        testTag = "settings_clear_ai_cache",
                        showDivider = false,
                    )
                }
            }

            // 16. About
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = stringResource(R.string.settings_section_about))
                HairlinePanel {
                    KeyValueRow(label = stringResource(R.string.settings_build_version), value = AppVersion.displayVersion)
                    KeyValueRow(label = "Gradle version", value = "${AppVersion.versionName} (${AppVersion.versionCode})")
                    KeyValueRow(label = stringResource(R.string.settings_package_id), value = AppVersion.applicationId)
                    KeyValueRow(label = "Publisher", value = AppVersion.PUBLISHER, monoValue = false)
                    KeyValueRow(label = "Team", value = AppVersion.TEAM, monoValue = false)
                    KeyValueRow(label = stringResource(R.string.settings_phase), value = AppVersion.CURRENT_PHASE, monoValue = false)
                    SettingsActionRow(
                        title = stringResource(R.string.dest_social_hub_title),
                        trailing = "Directory",
                        onClick = { onNavigate(PlatformModules.ROUTE_SOCIAL) },
                        testTag = "settings_open_social",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.action_view_roadmap),
                        trailing = "15 modules",
                        onClick = { onNavigate(PlatformModules.ROUTE_ROADMAP) },
                        testTag = "settings_open_roadmap",
                        showDivider = true,
                    )
                    Text(
                        text = stringResource(R.string.settings_signing_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    )
                }
            }

            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
        }
    }
}
