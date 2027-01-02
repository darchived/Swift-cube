package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.SessionMode
import com.example.changelog.ChangelogCatalog
import com.example.core.AppVersion
import com.example.core.PreferencesRepository
import com.example.core.UserPreferences
import com.example.methodbook.MethodBookPreferencesRepository
import com.example.methodbook.MethodBookProgressState
import com.example.model.PlatformModules
import com.example.model.ThemeMode
import com.example.personalization.AppBackgroundType
import com.example.personalization.AppThemeConfig
import com.example.personalization.AppThemePreferencesRepository
import com.example.personalization.AppThemePreset
import com.example.personalization.ThemeViewModel
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeAppearancePreset
import com.example.playground.PlaygroundPreferencesRepository
import com.example.playground.SavedAlgorithm
import com.example.timer.data.SolveRepository
import com.example.timer.data.SwiftCubeDatabase
import com.example.timer.scramble.ScrambleService
import com.example.training.TrainingPreferencesRepository
import com.example.training.TrainingProgressState
import com.example.training.TrainingViewModel
import com.example.training.trainer.TrainerProgressState
import com.example.ui.AppUiState
import com.example.ui.navigation.SwiftCubeAppShell
import com.example.ui.theme.SwiftCubeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class NavTestTrainingRepo : TrainingPreferencesRepository {
    private val prog = MutableStateFlow(TrainingProgressState())
    private val trainerProg = MutableStateFlow(TrainerProgressState(onboardingCompleted = true))
    override val progressState: Flow<TrainingProgressState> = prog.asStateFlow()
    override val trainerProgressState: Flow<TrainerProgressState> = trainerProg.asStateFlow()
    override suspend fun saveProgressState(state: TrainingProgressState) { prog.value = state }
    override suspend fun saveTrainerProgressState(state: TrainerProgressState) { trainerProg.value = state }
}

private class NavTestPrefsRepo : PreferencesRepository {
    private val state = MutableStateFlow(UserPreferences(preferredMethod = "CFOP"))
    override val preferences: Flow<UserPreferences> = state.asStateFlow()
    override suspend fun setThemeMode(themeMode: ThemeMode) {}
    override suspend fun setOnboardingCompleted(completed: Boolean) {}
    override suspend fun setSessionMode(sessionMode: SessionMode) {}
    override suspend fun setPreferredLanguage(languageCode: String) {}
    override suspend fun setPreferredEvent(event: String) {}
    override suspend fun setPreferredMethod(method: String) {}
    override suspend fun completeOnboarding(themeMode: ThemeMode, preferredEvent: String, preferredMethod: String) {}
}

private class NavTestMethodBookRepo : MethodBookPreferencesRepository {
    private val state = MutableStateFlow(MethodBookProgressState())
    override val progressState: Flow<MethodBookProgressState> = state.asStateFlow()
    override suspend fun saveProgressState(state: MethodBookProgressState) {}
}

private class NavTestPlaygroundRepo : PlaygroundPreferencesRepository {
    private val size = MutableStateFlow(3)
    private val speed = MutableStateFlow(380)
    private val appearance = MutableStateFlow(CubeAppearanceConfig())
    private val presetId = MutableStateFlow("swift_standard")
    private val customPresetsFlow = MutableStateFlow<List<CubeAppearancePreset>>(emptyList())
    private val savedAlgs = MutableStateFlow<List<SavedAlgorithm>>(emptyList())
    override val selectedCubeSize: Flow<Int> = size.asStateFlow()
    override val playbackSpeedMs: Flow<Int> = speed.asStateFlow()
    override val activeAppearance: Flow<CubeAppearanceConfig> = appearance.asStateFlow()
    override val activePresetId: Flow<String> = presetId.asStateFlow()
    override val customPresets: Flow<List<CubeAppearancePreset>> = customPresetsFlow.asStateFlow()
    override val savedAlgorithms: Flow<List<SavedAlgorithm>> = savedAlgs.asStateFlow()
    override suspend fun saveSelectedCubeSize(size: Int) {}
    override suspend fun savePlaybackSpeedMs(speedMs: Int) {}
    override suspend fun saveActiveAppearance(config: CubeAppearanceConfig, presetId: String) {}
    override suspend fun saveCustomPresets(presets: List<CubeAppearancePreset>) {}
    override suspend fun saveAlgorithms(algorithms: List<SavedAlgorithm>) {}
    override suspend fun copyBackgroundImage(uri: Uri): String? = null
    override suspend fun deleteBackgroundImage(path: String?) {}
}

private class NavTestThemeRepo(initialConfig: AppThemeConfig) : AppThemePreferencesRepository {
    private val cfg = MutableStateFlow(initialConfig)
    private val presetId = MutableStateFlow("custom")
    private val presets = MutableStateFlow<List<AppThemePreset>>(emptyList())
    override val activeConfig: Flow<AppThemeConfig> = cfg.asStateFlow()
    override val activePresetId: Flow<String> = presetId.asStateFlow()
    override val customPresets: Flow<List<AppThemePreset>> = presets.asStateFlow()
    override suspend fun saveActiveTheme(config: AppThemeConfig, presetId: String) {
        cfg.value = config
        this.presetId.value = presetId
    }
    override suspend fun saveCustomPresets(presets: List<AppThemePreset>) { this.presets.value = presets }
    override suspend fun copyBackgroundImage(uri: Uri): String? = null
    override suspend fun deleteBackgroundImage(path: String?) {}
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LearningBookNavV102Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildTrainingViewModel(context: Context): Pair<TrainingViewModel, SwiftCubeDatabase> {
        val db = Room.inMemoryDatabaseBuilder(context, SwiftCubeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val vm = TrainingViewModel(
            trainingRepository = NavTestTrainingRepo(),
            solveRepository = SolveRepository(db.timerDao()),
            methodBookRepository = NavTestMethodBookRepo(),
            preferencesRepository = NavTestPrefsRepo(),
            playgroundRepository = NavTestPlaygroundRepo(),
            scrambleService = ScrambleService(),
            animateTurns = false,
        )
        return vm to db
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h915dp-mdpi")
    fun phoneBottomNav_placesLearningBookDirectlyNextToSettings_andOpensFunctionalTrainer() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (trainingVm, db) = buildTrainingViewModel(context)
        val wallpaperTheme = AppThemeConfig(
            useDefaultPalette = false,
            backgroundType = AppBackgroundType.GRADIENT,
        )
        val themeVm = ThemeViewModel(NavTestThemeRepo(wallpaperTheme))
        try {
            composeTestRule.setContent {
                SwiftCubeTheme(themeMode = ThemeMode.DARK, appThemeConfig = wallpaperTheme) {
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
                        trainingViewModel = trainingVm,
                        themeViewModel = themeVm,
                    )
                }
            }
            composeTestRule.waitForIdle()

            // Verify bottom bar renders Learning Book directly next to Settings.
            composeTestRule.onNodeWithTag("floating_bottom_nav_bar").assertIsDisplayed()
            val learnBounds = composeTestRule.onNodeWithTag("nav_item_learning_book").fetchSemanticsNode().boundsInRoot
            val playBounds = composeTestRule.onNodeWithTag("nav_item_play").fetchSemanticsNode().boundsInRoot
            val settingsBounds = composeTestRule.onNodeWithTag("nav_item_settings").fetchSemanticsNode().boundsInRoot
            assertTrue("Play should sit left of Learning Book", playBounds.center.x < learnBounds.center.x)
            assertTrue("Learning Book should sit immediately left of Settings", learnBounds.center.x < settingsBounds.center.x)

            // Tap Learning Book from the bottom nav bar.
            composeTestRule.onNodeWithTag("nav_item_learning_book").performClick()
            composeTestRule.waitForIdle()

            // Learning Book header & bottom nav bar stay visible cleanly.
            composeTestRule.onNodeWithTag("learning_book_screen").assertIsDisplayed()
            composeTestRule.onNodeWithText("Learning Book").assertIsDisplayed()
            composeTestRule.onNodeWithText("SWIFT CUBE Trainer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("floating_bottom_nav_bar").assertIsDisplayed()

            // Verify Methods track includes Roux Method and interactive 3D/2D lesson opens & works.
            composeTestRule.onNodeWithTag("trainer_area_methods").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_method_roux").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Open first Roux lesson and verify 3D/2D toggle + guided cube stepper work.
            composeTestRule.onNodeWithTag("trainer_method_open_m_roux_1_fb").performScrollTo().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_lesson_flow").assertIsDisplayed()
            composeTestRule.onNodeWithTag("trainer_cube_3d_view").assertIsDisplayed()
            composeTestRule.onNodeWithTag("trainer_mode_2d").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("trainer_cube_2d_view").assertIsDisplayed()
            composeTestRule.onNodeWithTag("trainer_mode_3d").performClick()
            composeTestRule.waitForIdle()

            // Switch straight to Settings via bottom nav bar.
            composeTestRule.onNodeWithTag("nav_item_settings").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("settings_open_learning_book").performScrollTo().assertIsDisplayed()
            assertTrue(
                composeTestRule.onAllNodesWithText(AppVersion.BETA_VERSION).fetchSemanticsNodes().isNotEmpty(),
            )
        } finally {
            db.close()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h768dp-mdpi")
    fun tabletNavRail_placesLearningBookDirectlyAboveSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (trainingVm, db) = buildTrainingViewModel(context)
        try {
            composeTestRule.setContent {
                SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                    SwiftCubeAppShell(
                        uiState = AppUiState(
                            isLoaded = true,
                            onboardingCompleted = true,
                            homeTourPrompted = true,
                        ),
                        onSelectThemeMode = {},
                        onSelectPreferredEvent = {},
                        onSelectPreferredMethod = {},
                        onReplayOnboarding = {},
                        trainingViewModel = trainingVm,
                    )
                }
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("nav_item_learning_book").assertIsDisplayed()
            composeTestRule.onNodeWithText("Learn").assertIsDisplayed()
            val playBounds = composeTestRule.onNodeWithTag("nav_item_play").fetchSemanticsNode().boundsInRoot
            val learnBounds = composeTestRule.onNodeWithTag("nav_item_learning_book").fetchSemanticsNode().boundsInRoot
            val settingsBounds = composeTestRule.onNodeWithTag("nav_item_settings").fetchSemanticsNode().boundsInRoot
            assertTrue(playBounds.center.y < learnBounds.center.y)
            assertTrue(learnBounds.center.y < settingsBounds.center.y)
        } finally {
            db.close()
        }
    }

    @Test
    fun version102BetaMetadataAndChangelogArePopulated() {
        assertEquals("V1.0.2 Beta Testing", AppVersion.BETA_VERSION)
        assertTrue(AppVersion.CURRENT_PHASE.contains("V1.0.2 Beta Testing"))
        val latest = ChangelogCatalog.releases.first()
        assertEquals("Version 1.0.2", latest.version)
        assertTrue(latest.subtitle.contains("Beta Testing"))
        assertTrue(latest.additions.any { it.targetRoute == PlatformModules.ROUTE_LEARNING_BOOK })
        assertTrue(latest.fixes.isNotEmpty())
    }
}
