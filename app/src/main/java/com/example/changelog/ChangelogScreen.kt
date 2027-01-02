package com.example.changelog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PlatformModules
import com.example.personalization.AppBackgroundType
import com.example.personalization.applyUiStyleBlend
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.SwiftCubeSpacing

data class ChangelogItem(
    val text: String,
    val targetRoute: String,
    val checkLabel: String = "Check it out",
)

data class ChangelogRelease(
    val version: String,
    val subtitle: String = "",
    val description: String,
    val additions: List<ChangelogItem>,
    val fixes: List<ChangelogItem>,
)

object ChangelogCatalog {
    val releases: List<ChangelogRelease> = listOf(
        ChangelogRelease(
            version = "Version 1.0.2",
            subtitle = "Beta Testing (Signed)",
            description = "Desc: Bottom-bar Learning Book hub and fresh interactive 3D/2D SWIFT CUBE Trainer — with Cross, F2L, 2-Look & Full OLL/PLL, Roux (CMLL 42 cases + LSE), Method Tracks, Notations, and an 8-step animated onboarding tour.",
            additions = listOf(
                ChangelogItem(
                    text = "Learning Book tab directly next to Settings on the bottom navigation bar and tablet rail — instant access while preserving your live/custom wallpaper and Personalization styles.",
                    targetRoute = PlatformModules.ROUTE_LEARNING_BOOK,
                ),
                ChangelogItem(
                    text = "Fresh 3D & 2D Trainer Simulator — real interactive NxN cube rotations & slice moves (M, Rw, y, etc.), 6-stage learning lessons (Overview, See Case, Step-by-Step, Try on Cube, Quiz, Summary), and top-layer 2D diagrams.",
                    targetRoute = PlatformModules.ROUTE_LEARNING_BOOK,
                ),
                ChangelogItem(
                    text = "Expanded Algorithm & Method Library — 10 Cross, 41 F2L, 10 2-Look OLL, 57 OLL, 6 2-Look PLL, 21 PLL, 42 verified Roux CMLL cases across all 8 groups, plus 5 guided tracks (Beginner BM, Adv. Beginner, CFOP, Adv. CFOP, Roux).",
                    targetRoute = PlatformModules.ROUTE_LEARNING_BOOK,
                ),
            ),
            fixes = listOf(
                ChangelogItem(
                    text = "Rebuilt cube state & rotation evaluation so 3D and 2D previews actually turn accurately in sync with every step chip, gesture swipe, and move pad press.",
                    targetRoute = PlatformModules.ROUTE_LEARNING_BOOK,
                ),
                ChangelogItem(
                    text = "Preserved wallpaper transparency across Learning Book panels, headers, tab pills, and 3D/2D viewports.",
                    targetRoute = PlatformModules.ROUTE_THEME_EDITOR,
                ),
            ),
        ),
        ChangelogRelease(
            version = "Version 1.0.1",
            subtitle = "First update",
            description = "Desc: Major visual polish & usability update — live-wallpaper text outlines with Color Wheel customization, clean borderless +2 / DNF / Trashcan actions, 0.5s delete notices, Hide/Unhide Eye mode, speedcubing Sub-X & Ao5/Ao12 stats, and an always-awake screen while cubing.",
            additions = listOf(
                ChangelogItem(
                    text = "Text & Timer Outline + Color Wheel — customizable crisp black (#000000) stroke around the scrambler, timer digits, stats, and quick actions so everything stays readable over bright live wallpapers, with a toggle switch and full Color Wheel.",
                    targetRoute = PlatformModules.ROUTE_THEME_EDITOR,
                ),
                ChangelogItem(
                    text = "Hide / Unhide Eye toggle on both Timer and Smart Cube AR — hides extra bars and shows only the scrambler, small 2D preview, Average & Best (plus the live 3D Magic Cube when connected).",
                    targetRoute = PlatformModules.ROUTE_TIMER,
                ),
                ChangelogItem(
                    text = "Speedcubing Sub-X Average (10+ solves), Best Solve Lock, Ao5 & Ao12 stats on both Timer and Smart Cube AR, plus Clear (type yes) and Select-to-Delete in History.",
                    targetRoute = PlatformModules.ROUTE_TIMER_HISTORY,
                ),
                ChangelogItem(
                    text = "Keep Screen Awake — keeps your screen active while Swift Cube is open so short device screen timeouts never interrupt inspection or long sessions.",
                    targetRoute = PlatformModules.ROUTE_TIMER,
                ),
            ),
            fixes = listOf(
                ChangelogItem(
                    text = "Redesigned +2, DNF, and Trashcan buttons with no bulky borders, backgrounds, or shadows, and gated them to appear only right after finishing and saving a solve on both Timer and Smart Cube AR.",
                    targetRoute = PlatformModules.ROUTE_SMART_CUBE,
                ),
                ChangelogItem(
                    text = "Delete confirmation notices now auto-dismiss cleanly in 0.5 seconds, and Smart Cube AR preserves its clean monochrome look while letting your wallpaper shine through.",
                    targetRoute = PlatformModules.ROUTE_SMART_CUBE,
                ),
                ChangelogItem(
                    text = "Removed heavy shadows and shrunk oversized toolbars & bottom previews on both Timer and Smart Cube AR.",
                    targetRoute = PlatformModules.ROUTE_TIMER,
                ),
            ),
        ),
        ChangelogRelease(
            version = "V1.0.0",
            description = "Full local-first release. Accounts, passwords, cloud profiles, and Google Sign-In are gone so everything stays fast and private on your device. SWIFT AI Assistant stays built in.",
            additions = listOf(
                ChangelogItem(
                    text = "Continue Anyway mode in Smart Cube AR — use a clean timer, scrambler, small 2D preview, and 3-dots menu without a cube connected (no 3D cube shown).",
                    targetRoute = PlatformModules.ROUTE_SMART_CUBE,
                ),
                ChangelogItem(
                    text = "Local MP3 Music Player — upload MP3 files saved on your device with independent in-app − / + volume separate from phone volume.",
                    targetRoute = PlatformModules.ROUTE_MUSIC_PLAYER,
                ),
                ChangelogItem(
                    text = "Config & Archive — select All or individual sections (Design, Times, Timer, Music) to download, reload after reinstalling, or share with friends.",
                    targetRoute = PlatformModules.ROUTE_CONFIG_ARCHIVE,
                ),
                ChangelogItem(
                    text = "What's New Changelog — every addition and fix now lets you tap Check it out to jump straight there.",
                    targetRoute = PlatformModules.ROUTE_CHANGELOG,
                ),
            ),
            fixes = listOf(
                ChangelogItem(
                    text = "Fixed Timer frosted glass theme sync so top bar, scramble box, stats strip, recent strip, and bottom toolbar match your style.",
                    targetRoute = PlatformModules.ROUTE_TIMER,
                ),
                ChangelogItem(
                    text = "Fixed blank white OK penalty button on the Timer toolbar by restoring crisp high-contrast text.",
                    targetRoute = PlatformModules.ROUTE_TIMER,
                ),
                ChangelogItem(
                    text = "Fixed crowded Timer top bar on phones by keeping essential actions visible and moving secondary links into the vertical 3-dots menu.",
                    targetRoute = PlatformModules.ROUTE_TIMER,
                ),
                ChangelogItem(
                    text = "Removed account setup banner, login gate, and Community tab for direct local-first access while keeping SWIFT AI Assistant.",
                    targetRoute = PlatformModules.ROUTE_ASSISTANT,
                ),
            ),
        ),
        ChangelogRelease(
            version = "V1.0.7-beta",
            description = "Smart Cube AR Bluetooth foundation and unlimited personalization studio.",
            additions = listOf(
                ChangelogItem(
                    text = "Bluetooth Smart Cube AR support for GAN, GoCube, Giiker, QiYi, and MoYu cubes.",
                    targetRoute = PlatformModules.ROUTE_SMART_CUBE,
                ),
                ChangelogItem(
                    text = "Global Theme Editor with glass, gradient, borders, custom wallpapers, and live presets.",
                    targetRoute = PlatformModules.ROUTE_THEME_EDITOR,
                ),
            ),
            fixes = listOf(
                ChangelogItem(
                    text = "Fixed Timer hold-to-ready gesture cancellation during inspection.",
                    targetRoute = PlatformModules.ROUTE_TIMER,
                ),
            ),
        ),
    )
}

@Composable
fun ChangelogScreen(
    onBack: () -> Unit,
    onCheckItOut: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.backgroundType != AppBackgroundType.THEME_DEFAULT

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasActiveWallpaper) Color.Transparent else MaterialTheme.colorScheme.background),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Sm)
                .applyUiStyleBlend(
                    config = themeCfg,
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    maxCornerDp = 24f,
                )
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("changelog_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "What's New",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tap Check it out to jump straight to any feature",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Base)
                .testTag("changelog_list"),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            items(ChangelogCatalog.releases, key = { it.version }) { release ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .applyUiStyleBlend(
                            config = themeCfg,
                            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            maxCornerDp = 24f,
                        )
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    // Version + optional update subtitle
                    Text(
                        text = release.version,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (release.subtitle.isNotBlank()) {
                        Text(
                            text = release.subtitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    // Description
                    Text(
                        text = release.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Additions
                    if (release.additions.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Additions",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        release.additions.forEachIndexed { idx, item ->
                            ChangelogActionRow(
                                item = item,
                                testTag = "changelog_${release.version}_add_$idx",
                                onCheckItOut = onCheckItOut,
                            )
                        }
                    }

                    // Fixes
                    if (release.fixes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Fixes",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        release.fixes.forEachIndexed { idx, item ->
                            ChangelogActionRow(
                                item = item,
                                testTag = "changelog_${release.version}_fix_$idx",
                                onCheckItOut = onCheckItOut,
                            )
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ChangelogActionRow(
    item: ChangelogItem,
    testTag: String,
    onCheckItOut: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "• ${item.text}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedButton(
            onClick = { onCheckItOut(item.targetRoute) },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag),
        ) {
            Text(item.checkLabel)
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
