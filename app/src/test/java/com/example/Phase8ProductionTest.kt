package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.AssistantHistoryRepository
import com.example.assistant.AssistantMessage
import com.example.assistant.AssistantRole
import com.example.assistant.AssistantViewModel
import com.example.core.AppVersion
import com.example.model.ThemeMode
import com.example.ui.AppUiState
import com.example.ui.auth.DeleteAccountConfirmationDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SwiftCubeTheme
import com.example.ui.tour.HomeTourCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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

private class FakeAssistantHistoryRepository : AssistantHistoryRepository {
    private val backing = MutableStateFlow<List<AssistantMessage>>(emptyList())
    override val messages: Flow<List<AssistantMessage>> = backing.asStateFlow()

    override suspend fun saveMessages(messages: List<AssistantMessage>) {
        backing.value = messages
    }

    override suspend fun clear() {
        backing.value = emptyList()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8ProductionTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun appVersion_matchesV1ProductionIdentityAndSkips09And010() {
        assertEquals("com.stardevs.swiftcube", AppVersion.applicationId)
        assertEquals("ST3RLIGHT", AppVersion.PUBLISHER)
        assertEquals("STARDEVS", AppVersion.TEAM)
        assertTrue(AppVersion.versionCode >= 17)
        assertTrue(AppVersion.versionName.startsWith("1.0.4-beta"))
        assertFalse(AppVersion.versionName.contains("0.9"))
        assertFalse(AppVersion.versionName.contains("0.10"))
        assertTrue(AppVersion.displayVersion.startsWith("v1.0.4-beta"))
    }

    @Test
    fun homeGuidedTour_promptYesStepForwardBackFinishCallsComplete() {
        var completed = false
        var declined = false

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = AppUiState(
                        isLoaded = true,
                        onboardingCompleted = true,
                        homeTourPrompted = false,
                        homeTourCompleted = false,
                    ),
                    onNavigate = {},
                    onCompleteHomeTour = { completed = true },
                    onDeclineHomeTour = { declined = true },
                )
            }
        }
        composeRule.waitForIdle()

        // First-time prompt
        composeRule.onNodeWithText("Want a tour?").assertIsDisplayed()
        composeRule.onNodeWithTag("tour_prompt_yes_button").performClick()
        composeRule.waitForIdle()

        val totalSteps = HomeTourCatalog.steps.size
        assertEquals(5, totalSteps)

        // Step 1 -> Step 2 -> Previous -> Step 1
        composeRule.onNodeWithText("STEP 1 OF $totalSteps").assertIsDisplayed()
        composeRule.onNodeWithTag("tour_previous_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("tour_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("STEP 2 OF $totalSteps").assertIsDisplayed()
        composeRule.onNodeWithTag("tour_previous_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("STEP 1 OF $totalSteps").assertIsDisplayed()

        // Walk all steps through Finish -> Tour Complete -> Done
        repeat(totalSteps) {
            composeRule.onNodeWithTag("tour_next_button").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("tour_complete_title").assertIsDisplayed()
        composeRule.onNodeWithTag("tour_done_button").performClick()
        composeRule.waitForIdle()

        assertTrue(completed)
        assertFalse(declined)
    }

    @Test
    fun homeGuidedTour_promptNoDeclinesTour() {
        var completed = false
        var declined = false

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.DARK) {
                HomeScreen(
                    uiState = AppUiState(
                        isLoaded = true,
                        onboardingCompleted = true,
                        homeTourPrompted = false,
                        homeTourCompleted = false,
                    ),
                    onNavigate = {},
                    onCompleteHomeTour = { completed = true },
                    onDeclineHomeTour = { declined = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tour_prompt_no_button").performClick()
        composeRule.waitForIdle()

        assertTrue(declined)
        assertFalse(completed)
        composeRule.onNodeWithText("SWIFT CUBE").assertIsDisplayed()
    }

    @Test
    fun deleteAccountDialog_requiresExactNameOrUsernameMatch() {
        var confirmed = false

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                DeleteAccountConfirmationDialog(
                    expectedDisplayName = "Swift Master",
                    expectedUsername = "swift01",
                    onConfirmDelete = { confirmed = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("account_confirm_delete_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("account_delete_name_input").performTextReplacement("wrong")
        composeRule.onNodeWithTag("account_confirm_delete_button").assertIsNotEnabled()

        // Case-insensitive trimmed display name matches
        composeRule.onNodeWithTag("account_delete_name_input").performTextReplacement("  swift master  ")
        composeRule.onNodeWithTag("account_confirm_delete_button").assertIsEnabled()

        // Username also matches
        composeRule.onNodeWithTag("account_delete_name_input").performTextReplacement("SWIFT01")
        composeRule.onNodeWithTag("account_confirm_delete_button").assertIsEnabled().performClick()
        assertTrue(confirmed)
    }

    @Test
    fun settingsScreen_rendersSectionsAndFiresPhase8Callbacks() {
        var replayTourClicked = false
        var offlineAiToggled: Boolean? = null
        var cloudSyncToggled: Boolean? = null
        var reducedMotionToggled: Boolean? = null
        var clearCacheClicked = false

        composeRule.setContent {
            SwiftCubeTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    uiState = AppUiState(
                        isLoaded = true,
                        onboardingCompleted = true,
                        homeTourPrompted = true,
                        cloudSyncEnabled = true,
                        offlineOnlyAssistant = false,
                    ),
                    onSelectThemeMode = {},
                    onSelectPreferredEvent = {},
                    onSelectPreferredMethod = {},
                    onReplayOnboarding = {},
                    onNavigate = {},
                    onReplayHomeTour = { replayTourClicked = true },
                    onToggleCloudSync = { cloudSyncToggled = it },
                    onToggleOfflineOnlyAi = { offlineAiToggled = it },
                    reducedMotion = false,
                    onToggleReducedMotion = { reducedMotionToggled = it },
                    onClearAssistantCache = { clearCacheClicked = true },
                    assistantMessageCount = 4,
                    solveCount = 12,
                    sessionCount = 2,
                )
            }
        }

        // Core section headers (SectionHeader renders uppercase)
        composeRule.onNodeWithText("ACCOUNT").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("GENERAL").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_replay_home_tour").performScrollTo().performClick()
        composeRule.onNodeWithText("TIMER, INSPECTION & SCRAMBLE").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("CUBE").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("APPEARANCE & PERSONALIZATION").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("AI ASSISTANT · ONLINE / OFFLINE").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_offline_ai_switch").performScrollTo().performClick()
        composeRule.onNodeWithText("NOTIFICATIONS, CLOUD SYNC & PRIVACY").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cloud_sync_switch").performScrollTo().performClick()
        composeRule.onNodeWithText("ACCESSIBILITY").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_reduced_motion_switch").performScrollTo().performClick()
        composeRule.onNodeWithText("STORAGE AND CACHE").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_clear_ai_cache").performScrollTo().performClick()
        composeRule.onNodeWithText("ABOUT").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("ST3RLIGHT").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("STARDEVS").performScrollTo().assertIsDisplayed()
        composeRule.waitForIdle()

        assertTrue(replayTourClicked)
        assertEquals(true, offlineAiToggled)
        assertEquals(false, cloudSyncToggled)
        assertEquals(true, reducedMotionToggled)
        assertTrue(clearCacheClicked)
    }

    @Test
    fun assistantViewModel_offlineOnlyModeUsesLocalCoach() = runTest {
        val repo = FakeAssistantHistoryRepository()
        val vm = AssistantViewModel(historyRepository = repo)
        advanceUntilIdle()

        vm.setOfflineOnlyMode(true)
        assertEquals("offline", vm.uiState.value.activeModelTag)
        assertTrue(vm.uiState.value.providerModeLabel.contains("Offline-Only", ignoreCase = true))

        vm.sendMessage("How do I build a better cross?", AssistantContextSnapshot(eventLabel = "3×3"))
        advanceUntilIdle()

        val lastReply = vm.uiState.value.messages.lastOrNull()
        assertEquals(AssistantRole.ASSISTANT, lastReply?.role)
        assertEquals(true, lastReply?.isOfflineReply)
        assertEquals("offline", vm.uiState.value.activeModelTag)
    }

    @Test
    fun manifest_hasNoBroadStoragePermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(perms.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_VIDEO"))
    }
}
