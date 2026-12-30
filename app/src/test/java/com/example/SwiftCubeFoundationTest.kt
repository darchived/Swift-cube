package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AppFlowState
import com.example.auth.RegistrationLanguages
import com.example.auth.SessionMode
import com.example.core.AppVersion
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.model.CubingDefaults
import com.example.model.PlatformModules
import com.example.model.ThemeMode
import com.example.ui.AppUiState
import com.example.ui.AppViewModel
import com.example.ui.navigation.SwiftCubeAppShell
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakePreferencesRepository : PreferencesRepository {
    private val state = MutableStateFlow(UserPreferences())
    override val preferences: Flow<UserPreferences> = state.asStateFlow()

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        state.value = state.value.copy(themeMode = themeMode)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        state.value = state.value.copy(onboardingCompleted = completed)
    }

    override suspend fun setSessionMode(sessionMode: SessionMode) {
        val safeMode = if (sessionMode == SessionMode.AUTHENTICATED) {
            SessionMode.LOGGED_OUT
        } else {
            sessionMode
        }
        state.value = state.value.copy(sessionMode = safeMode)
    }

    override suspend fun setPreferredLanguage(languageCode: String) {
        state.value = state.value.copy(preferredLanguage = languageCode)
    }

    override suspend fun setPreferredEvent(event: String) {
        state.value = state.value.copy(preferredEvent = event)
    }

    override suspend fun setPreferredMethod(method: String) {
        state.value = state.value.copy(preferredMethod = method)
    }

    override suspend fun completeOnboarding(
        themeMode: ThemeMode,
        preferredEvent: String,
        preferredMethod: String,
    ) {
        state.value = state.value.copy(
            themeMode = themeMode,
            onboardingCompleted = true,
            preferredEvent = preferredEvent,
            preferredMethod = preferredMethod,
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwiftCubeFoundationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun appMetadata_matchesPhase1Specification() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Swift Cube", context.getString(R.string.app_name))
        assertEquals("com.stardevs.swiftcube", AppVersion.applicationId)

        val expectedVersionCode = System.getenv("CI_VERSION_CODE")?.toIntOrNull()
            ?.takeIf { it in 21..2_100_000_000 } ?: 21
        val expectedVersionName = System.getenv("CI_VERSION_NAME")?.takeIf { it.isNotBlank() }
            ?: "1.0.0"
        val expectedDisplayVersion = System.getenv("CI_DISPLAY_VERSION")?.takeIf { it.isNotBlank() }
            ?.replace("\"", "") ?: "v1.0.0"

        assertEquals(expectedVersionCode, AppVersion.versionCode)
        assertEquals(expectedVersionName, AppVersion.versionName)
        assertEquals(expectedDisplayVersion, AppVersion.displayVersion)
        assertTrue(AppVersion.versionCode >= 21)
        assertTrue(AppVersion.versionName.startsWith("1.0.0"))
        assertFalse(AppVersion.versionName.contains("0.9") || AppVersion.versionName.contains("0.10"))
        assertTrue(AppVersion.displayVersion.startsWith("v1.0.0"))
    }

    @Test
    fun platformModules_containsAll15UniqueDestinations() {
        val ids = PlatformModules.all.map { it.id }
        assertEquals(18, ids.size)
        assertEquals(18, ids.distinct().size)

        val expectedIds = setOf(
            "home",
            "timer",
            "scramble_generator",
            "playground_3d",
            "solver",
            "training",
            "statistics",
            "profile",
            "friends",
            "multiplayer",
            "community",
            "leaderboards",
            "achievements",
            "smart_cube",
            "music_player",
            "changelog",
            "config_archive",
            "settings",
        )
        assertEquals(expectedIds, ids.toSet())
        assertTrue(PlatformModules.findById("home")!!.isImplemented)
        assertTrue(PlatformModules.findById("timer")!!.isImplemented)
        assertTrue(PlatformModules.findById("scramble_generator")!!.isImplemented)
        assertTrue(PlatformModules.findById("statistics")!!.isImplemented)
        assertTrue(PlatformModules.findById("settings")!!.isImplemented)
        assertTrue(PlatformModules.findById("playground_3d")!!.isImplemented)
        assertTrue(PlatformModules.findById("solver")!!.isImplemented)
        assertTrue(PlatformModules.findById("training")!!.isImplemented)
        assertTrue(PlatformModules.findById("smart_cube")!!.isImplemented)
        assertTrue(PlatformModules.findById("music_player")!!.isImplemented)
        assertTrue(PlatformModules.findById("changelog")!!.isImplemented)
        assertTrue(PlatformModules.findById("config_archive")!!.isImplemented)
    }

    @Test
    fun themeMode_storageRoundTripAndFallback() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageKey("dark"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("system"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("unknown"))
    }

    @Test
    fun appViewModel_persistsPreferencesAndOnboardingReplay() = runTest {
        val repo = FakePreferencesRepository()
        val viewModel = AppViewModel(repo)
        val collectJob = launch { viewModel.uiState.collect {} }

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoaded)
        assertEquals(AppFlowState.FirstLaunch, viewModel.uiState.value.flowState)

        viewModel.continueFromWelcome()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.shouldShowOnboarding)

        viewModel.completeOnboarding(
            themeMode = ThemeMode.DARK,
            preferredEvent = "4×4×4",
            preferredMethod = "CFOP",
        )
        advanceUntilIdle()

        val saved = repo.preferences.first()
        assertEquals(ThemeMode.DARK, saved.themeMode)
        assertEquals("4×4×4", saved.preferredEvent)
        assertEquals("CFOP", saved.preferredMethod)
        assertTrue(saved.onboardingCompleted)
        assertFalse(viewModel.uiState.value.shouldShowOnboarding)
        assertEquals(AppFlowState.Guest, viewModel.uiState.value.flowState)

        viewModel.openOnboardingReplay()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.shouldShowOnboarding)

        viewModel.skipOnboarding()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.shouldShowOnboarding)
        assertEquals(AppFlowState.Guest, viewModel.uiState.value.flowState)

        collectJob.cancel()
    }

    @Test
    fun onboardingScreen_stepsThroughV100SectionsAndCompletesWithSelectedDefaults() {
        var capturedTheme: ThemeMode? = null
        var capturedEvent: String? = null
        var capturedMethod: String? = null

        composeTestRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                OnboardingScreen(
                    initialThemeMode = ThemeMode.SYSTEM,
                    initialEvent = CubingDefaults.DEFAULT_EVENT,
                    initialMethod = CubingDefaults.DEFAULT_METHOD,
                    onPreviewThemeMode = {},
                    onComplete = { theme, event, method ->
                        capturedTheme = theme
                        capturedEvent = event
                        capturedMethod = method
                    },
                    onSkip = {},
                )
            }
        }

        // 5 updated V1.0.0 sections: Dashboard, Timer, Play & Solve, AI & Local Tools, Settings & Setup
        composeTestRule.onNodeWithTag("onboarding_section_title_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_section_title_timer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_section_title_play").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_section_title_tools").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeTestRule.waitForIdle()

        // Step 5: Settings + Quick Preferences
        composeTestRule.onNodeWithTag("onboarding_section_title_settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_theme_dark").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("onboarding_event_2×2×2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("onboarding_method_CFOP").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("onboarding_finish_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(ThemeMode.DARK, capturedTheme)
        assertEquals("2×2×2", capturedEvent)
        assertEquals("CFOP", capturedMethod)
    }

    @Test
    fun appShell_navigatesAcrossTabsAndUpdatesTheme() {
        var selectedTheme: ThemeMode? = null
        composeTestRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                SwiftCubeAppShell(
                    uiState = AppUiState(
                        isLoaded = true,
                        themeMode = ThemeMode.LIGHT,
                        onboardingCompleted = true,
                        homeTourPrompted = true,
                        preferredEvent = "3×3×3",
                        preferredMethod = "Beginner",
                    ),
                    onSelectThemeMode = { selectedTheme = it },
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = {},
                )
            }
        }

        composeTestRule.onNodeWithText("No solves recorded yet").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_item_timer").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Precision timer active").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_item_play").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("3D Playground").assertIsDisplayed()
        composeTestRule.onNodeWithText("Solver").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_item_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_theme_dark").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(ThemeMode.DARK, selectedTheme)
        composeTestRule.onNodeWithTag("settings_open_changelog").performScrollTo().assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithText(AppVersion.displayVersion, substring = true)
                .fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun themes_lightDarkAndSystemResolveMonochromePalettes() {
        var lightBg: Color? = null
        var darkBg: Color? = null
        var systemBg: Color? = null

        composeTestRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                lightBg = MaterialTheme.colorScheme.background
            }
            SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                darkBg = MaterialTheme.colorScheme.background
            }
            SwiftCubeTheme(themeMode = ThemeMode.SYSTEM) {
                systemBg = MaterialTheme.colorScheme.background
            }
        }

        composeTestRule.waitForIdle()
        assertEquals(Color(0xFFFFFFFF), lightBg)
        assertEquals(Color(0xFF0A0A0A), darkBg)
        assertEquals(Color(0xFFFFFFFF), systemBg)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun portraitLayout_deepNavigationScrollingAndOnboardingReplay() {
        var replayClicked = false
        composeTestRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                SwiftCubeAppShell(
                    uiState = AppUiState(
                        isLoaded = true,
                        themeMode = ThemeMode.LIGHT,
                        onboardingCompleted = true,
                        homeTourPrompted = true,
                    ),
                    onSelectThemeMode = {},
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = { replayClicked = true },
                )
            }
        }

        // Open full 15-module roadmap from Home and scroll to bottom module
        composeTestRule.onNodeWithTag("home_row_roadmap").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("module_row_achievements").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Achievements").assertIsDisplayed()
        composeTestRule.onNodeWithTag("subscreen_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subscreen_back_button").performClick()
        composeTestRule.waitForIdle()

        // Navigate to Timer -> Statistics
        composeTestRule.onNodeWithTag("nav_item_timer").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("timer_open_statistics_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Statistics").assertIsDisplayed()

        // Navigate to Settings -> Replay Onboarding
        composeTestRule.onNodeWithTag("nav_item_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_replay_onboarding").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(replayClicked)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w915dp-h411dp-mdpi")
    fun landscapeLayout_navigatesAndScrollsCleanly() {
        composeTestRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                SwiftCubeAppShell(
                    uiState = AppUiState(
                        isLoaded = true,
                        themeMode = ThemeMode.DARK,
                        onboardingCompleted = true,
                        homeTourPrompted = true,
                    ),
                    onSelectThemeMode = {},
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_item_play").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("module_row_solver").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Solver").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h768dp-mdpi")
    fun appShell_rendersOnExpandedTabletWidth() {
        composeTestRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                SwiftCubeAppShell(
                    uiState = AppUiState(
                        isLoaded = true,
                        themeMode = ThemeMode.DARK,
                        onboardingCompleted = true,
                        homeTourPrompted = true,
                    ),
                    onSelectThemeMode = {},
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SWIFT CUBE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_item_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_item_settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_row_roadmap").performScrollTo().assertIsDisplayed()
    }
}
