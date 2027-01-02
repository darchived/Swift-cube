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
import com.example.core.AppVersion
import com.example.model.CubingDefaults
import com.example.model.PlatformModules
import com.example.model.ThemeMode
import com.example.ui.AppUiState
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectionChip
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
                    text = "Organized controls across your local workspace, Smart Cube AR, music, archive, and appearance.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 1. Local Data, Config Selection & Archive
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Config Selection & Local Archive")
                HairlinePanel {
                    KeyValueRow(
                        label = "Storage mode",
                        value = "100% Local on device (no accounts)",
                        monoValue = false,
                    )
                    SettingsActionRow(
                        title = "Config & Archive",
                        subtitle = "Selectively export, download, share, or import your design, times, timer & music settings.",
                        trailing = "Select",
                        onClick = { onNavigate(PlatformModules.ROUTE_CONFIG_ARCHIVE) },
                        testTag = "settings_open_config_archive",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "Music Player",
                        subtitle = "Play local MP3 files with independent in-app volume (− / +).",
                        trailing = "MP3",
                        onClick = { onNavigate(PlatformModules.ROUTE_MUSIC_PLAYER) },
                        testTag = "settings_open_music_player",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = "What's New (Changelog)",
                        subtitle = "See every addition and fix, and jump straight to each feature.",
                        trailing = AppVersion.displayVersion,
                        onClick = { onNavigate(PlatformModules.ROUTE_CHANGELOG) },
                        testTag = "settings_open_changelog",
                        showDivider = false,
                    )
                }
            }

            // 1b. Smart Cube AR (Bluetooth)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Smart Cube AR")
                HairlinePanel {
                    if (onToggleArTimer != null) {
                        SettingsSwitchRow(
                            title = "Show Smart Cube shortcut",
                            subtitle = "Show the Bluetooth Smart Cube AR button on the Timer toolbar.",
                            checked = arTimerEnabled,
                            onCheckedChange = onToggleArTimer,
                            testTag = "settings_auto_track_switch",
                        )
                    }
                    SettingsActionRow(
                        title = "Open Smart Cube AR",
                        subtitle = "Pair GAN, GoCube, Giiker, QiYi or MoYu BLE cubes. The 3D cube stays hidden until connected.",
                        trailing = "Bluetooth",
                        onClick = { onNavigate(PlatformModules.ROUTE_SMART_CUBE) },
                        testTag = "settings_open_smart_cube",
                        showDivider = false,
                    )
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
                        trailing = "V1.0.0 setup",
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
                        title = "Learning Book",
                        subtitle = "Bottom-bar hub with 3D/2D Trainer, Roux, CFOP, Beginner, and Notations.",
                        trailing = "V1.0.2 Beta",
                        onClick = { onNavigate(PlatformModules.ROUTE_LEARNING_BOOK) },
                        testTag = "settings_open_learning_book",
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

            // 11. Notifications & Privacy (local-only)
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                SectionHeader(title = "Preferences & Privacy")
                HairlinePanel {
                    SettingsSwitchRow(
                        title = "Notifications preference",
                        subtitle = "Saved locally on this device.",
                        checked = uiState.notificationsEnabled,
                        onCheckedChange = onToggleNotifications,
                        testTag = "settings_notifications_switch",
                    )
                    Text(
                        text = "Privacy: All solves, sessions, personalization themes, and music tracks are stored strictly locally on this device. No account, password, or cloud database is required.",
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
                        title = "Export / Import Archive & Config",
                        subtitle = "Download your full or selective .json backup before reinstalling.",
                        trailing = "Archive",
                        onClick = { onNavigate(PlatformModules.ROUTE_CONFIG_ARCHIVE) },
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
                    KeyValueRow(label = "Beta channel", value = AppVersion.BETA_VERSION, monoValue = false)
                    KeyValueRow(label = "Gradle version", value = "${AppVersion.versionName} (${AppVersion.versionCode})")
                    KeyValueRow(label = stringResource(R.string.settings_package_id), value = AppVersion.applicationId)
                    KeyValueRow(label = "Publisher", value = AppVersion.PUBLISHER, monoValue = false)
                    KeyValueRow(label = "Team", value = AppVersion.TEAM, monoValue = false)
                    KeyValueRow(label = stringResource(R.string.settings_phase), value = AppVersion.CURRENT_PHASE, monoValue = false)
                    SettingsActionRow(
                        title = "What's New (Changelog)",
                        trailing = AppVersion.BETA_VERSION,
                        onClick = { onNavigate(PlatformModules.ROUTE_CHANGELOG) },
                        testTag = "settings_open_changelog_about",
                        showDivider = true,
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.action_view_roadmap),
                        trailing = "14 modules",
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
