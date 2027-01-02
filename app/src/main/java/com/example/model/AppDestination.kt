package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.ModelTraining
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.ui.graphics.vector.ImageVector

enum class ModuleGroup(val label: String) {
    CORE("Core"),
    PLAY("Play & Tools"),
    LEARN("Learn & Train"),
    SOCIAL("Profile & Social"),
    SYSTEM("System"),
}

data class ModuleSpec(
    val id: String,
    val title: String,
    val shortDescription: String,
    val targetPhase: String,
    val isImplemented: Boolean,
    val group: ModuleGroup,
    val icon: ImageVector,
    val route: String,
    val plannedCapabilities: List<String>,
)

object PlatformModules {
    const val ROUTE_HOME = "home"
    const val ROUTE_TIMER = "timer"
    const val ROUTE_PLAY = "play"
    const val ROUTE_COMMUNITY = "community"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_ACCOUNT = "account"
    const val ROUTE_SOCIAL = "social"
    const val ROUTE_ROADMAP = "roadmap"
    const val ROUTE_TIMER_HISTORY = "timer/history"
    const val ROUTE_TIMER_STATS = "timer/stats"
    const val ROUTE_TIMER_CUSTOMIZE = "timer/customize"
    const val ROUTE_TIMER_SETTINGS = "timer/settings"
    const val ROUTE_TIMER_CAMERA = "timer/camera"
    const val ROUTE_SMART_CUBE = "smart_cube"
    const val ROUTE_AUTO_TRACK_SETTINGS = "timer/auto_track_settings"
    const val ROUTE_TIMER_EXTERNAL = "timer/external"
    const val ROUTE_THEME_EDITOR = "personalization/theme_editor"
    const val ROUTE_ASSISTANT = "assistant"
    const val ROUTE_PLAYGROUND = "playground"
    const val ROUTE_PLAYGROUND_APPEARANCE = "playground/appearance"
    const val ROUTE_SOLVER = "solver"
    const val ROUTE_TRAINING = "training"
    const val ROUTE_LEARNING_BOOK = "learning_book"
    const val ROUTE_MUSIC_PLAYER = "music_player"
    const val ROUTE_CHANGELOG = "changelog"
    const val ROUTE_CONFIG_ARCHIVE = "config_archive"
    const val ROUTE_MODULE_PREFIX = "module/"

    fun moduleRoute(moduleId: String): String = "$ROUTE_MODULE_PREFIX$moduleId"

    val all: List<ModuleSpec> = listOf(
        ModuleSpec(
            id = "home",
            title = "Home",
            shortDescription = "Workspace overview, quick entry points, and platform status.",
            targetPhase = "Phase 1 · Active",
            isImplemented = true,
            group = ModuleGroup.CORE,
            icon = Icons.Outlined.Home,
            route = ROUTE_HOME,
            plannedCapabilities = listOf(
                "Monochrome brand identity and adaptive layout",
                "Quick navigation to every platform area",
                "Honest empty states when no solves are recorded yet",
            ),
        ),
        ModuleSpec(
            id = "timer",
            title = "Timer",
            shortDescription = "Precision solve timing, inspection, penalties, and sessions.",
            targetPhase = "Phase 2 · Active",
            isImplemented = true,
            group = ModuleGroup.CORE,
            icon = Icons.Outlined.Timer,
            route = ROUTE_TIMER,
            plannedCapabilities = listOf(
                "Monotonic clock engine (SystemClock.elapsedRealtimeNanos)",
                "Touch hold-to-start and hardware keyboard support (spacebar)",
                "Configurable WCA inspection with +2 and DNF penalties",
                "Room-backed sessions, solve history, and JSON backup/restore",
                "Full appearance customization with live 1:1 preview and presets",
            ),
        ),
        ModuleSpec(
            id = "scramble_generator",
            title = "Scramble Generator",
            shortDescription = "Authentic random-state and random-move event scrambles.",
            targetPhase = "Phase 2 · Active",
            isImplemented = true,
            group = ModuleGroup.PLAY,
            icon = Icons.Outlined.Shuffle,
            route = ROUTE_TIMER,
            plannedCapabilities = listOf(
                "Official WCA TNoodle lib-scrambles 0.19.2 (GPL-3.0)",
                "Copy, regenerate, and previous-scramble navigation",
                "Runtime availability check with honest unavailable reporting",
            ),
        ),
        ModuleSpec(
            id = "playground_3d",
            title = "3D Playground",
            shortDescription = "Interactive 3D cube with manual turns, undo/redo, and playback.",
            targetPhase = "Phase 3 · Active",
            isImplemented = true,
            group = ModuleGroup.PLAY,
            icon = Icons.Outlined.ViewInAr,
            route = ROUTE_PLAYGROUND,
            plannedCapabilities = listOf(
                "Real NxN cube-state engine (2×2–7×7) with wide, slice, and rotation moves",
                "Orbit/Turn separation, pinch zoom, and reset camera controls",
                "Scramble playback, algorithm workspace, validation, and undo/redo history",
                "Cube appearance editor, presets, lighting, shadows, and JSON import/export",
            ),
        ),
        ModuleSpec(
            id = "solver",
            title = "Solver",
            shortDescription = "2×2 & 3×3 cube solver with manual input, CameraX scanning, verification, and 3D playback.",
            targetPhase = "Phase 4 · Active",
            isImplemented = true,
            group = ModuleGroup.PLAY,
            icon = Icons.Outlined.Extension,
            route = ROUTE_SOLVER,
            plannedCapabilities = listOf(
                "Optimal 2×2 BFS solver (≤ 11 HTM) and Kociemba Two-Phase 3×3 solver (min2phase · GPL-3.0)",
                "Manual 6-face sticker editor, Playground import, and CameraX live scanning with correction",
                "Mathematical validation (color counts, pieces, twist, flip, parity) and mandatory verification",
                "Step-by-step 3D playback with face highlighting and Beginner/Concise explanations",
            ),
        ),
        ModuleSpec(
            id = "training",
            title = "Training",
            shortDescription = "Cross, F2L, OLL/PLL, execution rhythm, inspection lab, and adaptive training plans.",
            targetPhase = "Phase 6 · Active",
            isImplemented = true,
            group = ModuleGroup.LEARN,
            icon = Icons.Outlined.ModelTraining,
            route = ROUTE_TRAINING,
            plannedCapabilities = listOf(
                "Cross trainer with TNoodle scrambles, optimal move targets, and 3D hints",
                "F2L, OLL & PLL recognition quizzes, 3D demos, and independent solve challenges",
                "Timed algorithm execution rounds & isolated 15s inspection planning lab",
                "Personalized offline training plan, consistency analytics & SWIFT Training Coach",
            ),
        ),
        ModuleSpec(
            id = "statistics",
            title = "Statistics",
            shortDescription = "Singles, Mo3, Ao5, Ao12, PBs, graphs, and penalty breakdown.",
            targetPhase = "Phase 2 · Active",
            isImplemented = true,
            group = ModuleGroup.CORE,
            icon = Icons.Outlined.BarChart,
            route = ROUTE_TIMER_STATS,
            plannedCapabilities = listOf(
                "Accurate calculations directly from stored Room solves",
                "Singles, Mean of 3, Ao5, Ao12, and session averages",
                "Personal best tracking and penalty distribution",
                "Progress charts and time distribution histogram",
            ),
        ),
        ModuleSpec(
            id = "profile",
            title = "Profile",
            shortDescription = "Cuber identity, display roles, PBs, and recent solves with delete.",
            targetPhase = "v1.0.4 · Active",
            isImplemented = true,
            group = ModuleGroup.SOCIAL,
            icon = Icons.Outlined.Person,
            route = ROUTE_COMMUNITY,
            plannedCapabilities = listOf(
                "Google Sign-In and local guest mode profiles",
                "Editable display name, handle, bio, and custom role tags",
                "Real PB stats and recent solve management",
            ),
        ),
        ModuleSpec(
            id = "friends",
            title = "Friends",
            shortDescription = "Friend requests, list, messaging, challenges, and blocking.",
            targetPhase = "Phase 9",
            isImplemented = false,
            group = ModuleGroup.SOCIAL,
            icon = Icons.Outlined.Group,
            route = moduleRoute("friends"),
            plannedCapabilities = listOf(
                "Friend requests and privacy-controlled online status",
                "Direct messaging and solve challenges",
                "Blocking and abuse reporting controls",
            ),
        ),
        ModuleSpec(
            id = "multiplayer",
            title = "Multiplayer",
            shortDescription = "Single, Bo3, Bo5, Bo12 battles with shared scrambles.",
            targetPhase = "Phase 9",
            isImplemented = false,
            group = ModuleGroup.SOCIAL,
            icon = Icons.Outlined.SportsEsports,
            route = moduleRoute("multiplayer"),
            plannedCapabilities = listOf(
                "Single, Bo3, Bo5, Bo12, and custom battle formats",
                "Shared scrambles and synchronized match rounds",
                "Rematches and persistent battle history",
            ),
        ),
        ModuleSpec(
            id = "community",
            title = "Community",
            shortDescription = "Live PB flex feed, display roles, and cuber discussions.",
            targetPhase = "v1.0.4 · Active",
            isImplemented = true,
            group = ModuleGroup.SOCIAL,
            icon = Icons.Outlined.Forum,
            route = ROUTE_COMMUNITY,
            plannedCapabilities = listOf(
                "Share real PB solves and progress updates with role badges",
                "Cloud Firestore live feed when signed in with Google",
                "Honest device drafts when offline or in guest mode",
            ),
        ),
        ModuleSpec(
            id = "leaderboards",
            title = "Leaderboards",
            shortDescription = "Community rankings across 3×3×3, Auto Track AR, and 2×2×2.",
            targetPhase = "v1.0.4 · Active",
            isImplemented = true,
            group = ModuleGroup.SOCIAL,
            icon = Icons.Outlined.Leaderboard,
            route = ROUTE_COMMUNITY,
            plannedCapabilities = listOf(
                "Event-filtered rankings backed by real Firestore profiles",
                "Zero fake cubers or simulated times",
                "Self highlight with equipped display roles",
            ),
        ),
        ModuleSpec(
            id = "achievements",
            title = "Achievements",
            shortDescription = "Verifiable milestones across solves, learning, and consistency.",
            targetPhase = "Phase 9",
            isImplemented = false,
            group = ModuleGroup.SOCIAL,
            icon = Icons.Outlined.EmojiEvents,
            route = moduleRoute("achievements"),
            plannedCapabilities = listOf(
                "Solve-count, PB, and consistency milestones",
                "Method Book and trainer completion badges",
                "Synced progress across devices",
            ),
        ),
        ModuleSpec(
            id = "smart_cube",
            title = "Smart Cube AR",
            shortDescription = "Connect GAN, GoCube, Giiker, QiYi or MoYu BLE cubes, or continue without a cube.",
            targetPhase = "V1.0.0 · Active",
            isImplemented = true,
            group = ModuleGroup.PLAY,
            icon = Icons.Outlined.Bluetooth,
            route = ROUTE_SMART_CUBE,
            plannedCapabilities = listOf(
                "Real BLE GATT scanning and connection for major smart cubes",
                "3D virtual cube stays hidden until a real cube connects",
                "Continue Anyway mode with timer, scrambler, 2D preview, and 3-dots menu",
            ),
        ),
        ModuleSpec(
            id = "music_player",
            title = "Music Player",
            shortDescription = "Play local MP3 files with an independent in-app volume control.",
            targetPhase = "V1.0.0 · Active",
            isImplemented = true,
            group = ModuleGroup.SYSTEM,
            icon = Icons.Outlined.MusicNote,
            route = ROUTE_MUSIC_PLAYER,
            plannedCapabilities = listOf(
                "Import local MP3 audio via zero-permission Android document picker",
                "Independent in-app − / + volume controls separate from phone volume",
                "Tracks and preferences saved locally on device",
            ),
        ),
        ModuleSpec(
            id = "changelog",
            title = "Changelog",
            shortDescription = "See what is new and jump directly to each feature.",
            targetPhase = "V1.0.0 · Active",
            isImplemented = true,
            group = ModuleGroup.SYSTEM,
            icon = Icons.Outlined.History,
            route = ROUTE_CHANGELOG,
            plannedCapabilities = listOf(
                "Version, description, additions, and fixes for each release",
                "Check it out buttons teleport straight to every updated feature",
            ),
        ),
        ModuleSpec(
            id = "config_archive",
            title = "Config & Archive",
            shortDescription = "Selectively export, download, share, or import your local data and configs.",
            targetPhase = "V1.0.0 · Active",
            isImplemented = true,
            group = ModuleGroup.SYSTEM,
            icon = Icons.Outlined.Archive,
            route = ROUTE_CONFIG_ARCHIVE,
            plannedCapabilities = listOf(
                "Selective checkboxes for All, Personalization, Times, Timer Settings, and Music",
                "Download .json archive and reload after reinstalling",
                "Share config files with other cubers",
            ),
        ),
        ModuleSpec(
            id = "settings",
            title = "Settings",
            shortDescription = "Appearance, cubing defaults, local archive, music, changelog, and timer controls.",
            targetPhase = "V1.0.0 · Active",
            isImplemented = true,
            group = ModuleGroup.SYSTEM,
            icon = Icons.Outlined.Settings,
            route = ROUTE_SETTINGS,
            plannedCapabilities = listOf(
                "Light, Dark, System themes and global personalization editor",
                "Preferred event and method defaults saved locally",
                "Selective Config & Archive export, import, and sharing",
                "Changelog with clickable feature links and local Music Player",
            ),
        ),
    )

    val playModules: List<ModuleSpec> = all.filter { it.group == ModuleGroup.PLAY }
    val learnModules: List<ModuleSpec> = all.filter { it.group == ModuleGroup.LEARN }
    val socialModules: List<ModuleSpec> = all.filter { it.group == ModuleGroup.SOCIAL }

    fun findById(id: String?): ModuleSpec? = all.firstOrNull { it.id == id }

    val quickIconPlay: ImageVector = Icons.Outlined.PlayArrow
}
