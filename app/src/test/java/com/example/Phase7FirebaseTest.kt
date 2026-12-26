package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.auth.UnconfiguredAuthRepository
import com.example.core.DefaultAppContainer
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.AssistantScreen
import com.example.assistant.AssistantUiState
import com.example.assistant.isTransientAiFailure
import com.example.assistant.isTransientServerErrorMessage
import com.example.auth.AccountProfile
import com.example.auth.AppFlowState
import com.example.auth.AuthProviderType
import com.example.cloud.CloudAssistantMessage
import com.example.cloud.CloudSyncKeys
import com.example.cloud.CloudTimerSession
import com.example.cloud.CloudTimerSolve
import com.example.cloud.CloudUserProfile
import com.example.cloud.GuestDataSummary
import com.example.ui.AppUiState
import com.example.ui.auth.AccountManagementScreen
import com.example.ui.auth.AuthEntryScreen
import com.example.ui.theme.SwiftCubeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase7FirebaseTest {

    @get:Rule
    val composeRule = createComposeRule()



    @Test
    fun mainActivity_launchesWithoutFirebaseConfiguration() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            assertNotNull(controller.get())
            assertFalse("MainActivity must remain open in local-only mode", controller.get().isFinishing)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun appContainer_withoutFirebaseConfiguration_usesLocalOnlyServices() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Robolectric test resources intentionally do not include google-services.json values.
        // This must remain a valid launch configuration for debug/testing builds.
        val container = DefaultAppContainer(context)

        assertTrue(container.authRepository is UnconfiguredAuthRepository)
        assertNull(container.cloudRepository)
        assertNull(container.connectivityObserver)
        assertNull(container.guestDataMigrationManager)
        assertTrue(container.assistantProvider is OfflineSpeedcubingAssistantProvider)
        // Accessing local repositories must not require Firebase initialization.
        assertTrue(container.preferencesRepository != null)
        assertTrue(container.assistantHistoryRepository != null)
    }

    @Test
    fun cloudUserProfile_createMap_matchesRulesAndOmitsIdAndNulls() {
        val profile = CloudUserProfile(
            id = "uid_should_never_be_in_map",
            userId = "uid_123",
            username = "SwiftPro",
            displayName = "Swift Cuber",
            email = null,
            emailVerified = true,
            provider = "GOOGLE",
        )
        val map = profile.toCreateMap()
        assertFalse("Must never include @DocumentId id", map.containsKey("id"))
        assertFalse("Must omit null optional email", map.containsKey("email"))
        assertEquals("uid_123", map["userId"])
        assertEquals("swiftpro", map["usernameLower"])
        assertEquals("GOOGLE", map["provider"])
        assertEquals(true, map["emailVerified"])
        assertTrue(map.containsKey("createdAt"))
        assertTrue(map.containsKey("updatedAt"))
    }

    @Test
    fun cloudTimerSessionAndSolve_maps_omitDocumentIdAndNormalizeFields() {
        val session = CloudTimerSession(
            id = "sess_doc_id",
            name = "3x3 Practice",
            eventId = "333",
            createdAtMs = 1_700_000_000_000L,
            defaultSession = true,
            deleted = false,
            clientUpdatedAtMs = 1_700_000_000_100L,
        )
        val sMap = session.toCreateMap()
        assertFalse(sMap.containsKey("id"))
        assertFalse("Must avoid isDefault key", sMap.containsKey("isDefault"))
        assertEquals(true, sMap["defaultSession"])
        assertEquals(false, sMap["deleted"])

        val solve = CloudTimerSolve(
            id = "slv_doc_id",
            eventId = "333",
            sessionKey = "sess_abc",
            rawTimeMs = -5L, // clamped to >= 1
            penalty = "INVALID_PENALTY",
            scramble = "R U R' U'",
            timestampMs = 1_700_000_001_000L,
            note = "   ", // omitted when blank
            deleted = false,
            clientUpdatedAtMs = 1_700_000_001_000L,
        )
        val createMap = solve.toCreateMap()
        assertFalse(createMap.containsKey("id"))
        assertEquals(1L, createMap["rawTimeMs"])
        assertEquals("ok", createMap["penalty"])
        assertNull(createMap["note"])

        val updateMap = solve.toUpdateMap()
        assertFalse("Update map must not overwrite createdAt", updateMap.containsKey("createdAt"))
        assertFalse("Update map must not mutate eventId", updateMap.containsKey("eventId"))
    }

    @Test
    fun cloudAssistantMessage_omitsIdAndOfflineFlagUsesCleanName() {
        val msg = CloudAssistantMessage(
            id = "msg_doc_id",
            role = "assistant",
            text = "Keep White on Down.",
            timestampMs = 1_700_000_005_000L,
            offlineReply = false,
            modelTag = "gemini-4-hydrogen",
        )
        val map = msg.toCreateMap()
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("isOfflineReply"))
        assertEquals(false, map["offlineReply"])
        assertEquals("gemini-4-hydrogen", map["modelTag"])
    }

    @Test
    fun cloudSyncKeys_deterministicDedupConflictAndCoercion() {
        val k1 = CloudSyncKeys.solveKey("333", 1000L, 12345L, "R U R' U'")
        val k2 = CloudSyncKeys.solveKey("333", 1000L, 12345L, " R U R' U' ")
        val k3 = CloudSyncKeys.solveKey("333", 1000L, 12346L, "R U R' U'")
        assertEquals(k1, k2)
        assertNotEquals(k1, k3)

        assertTrue(CloudSyncKeys.shouldOverwrite(existingUpdatedAtMs = 100L, incomingUpdatedAtMs = 200L))
        assertFalse(CloudSyncKeys.shouldOverwrite(existingUpdatedAtMs = 200L, incomingUpdatedAtMs = 200L))
        assertFalse(CloudSyncKeys.shouldOverwrite(existingUpdatedAtMs = 300L, incomingUpdatedAtMs = 200L))

        val rawMap = mapOf<String, Any?>("long" to 42L, "double" to 9.8, "int" to 7, "bad" to "nope")
        assertEquals(42L, CloudSyncKeys.readLong(rawMap, "long"))
        assertEquals(9L, CloudSyncKeys.readLong(rawMap, "double"))
        assertEquals(7, CloudSyncKeys.readInt(rawMap, "int"))
        assertEquals(0L, CloudSyncKeys.readLong(rawMap, "bad"))

        assertTrue(CloudSyncKeys.utcDateKey(0L).matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")))
    }

    @Test
    fun isTransientAiFailure_onlyFailsOverOnTransientErrors() {
        assertTrue(isTransientServerErrorMessage("HTTP 429 too many requests"))
        assertTrue(isTransientServerErrorMessage("503 Service Unavailable"))
        assertTrue(isTransientServerErrorMessage("504 Deadline Exceeded"))
        assertTrue(isTransientServerErrorMessage("Model overloaded due to high demand"))

        assertFalse(isTransientServerErrorMessage("HTTP 400 invalid argument"))
        assertFalse(isTransientServerErrorMessage("HTTP 401 unauthorized"))
        assertFalse(isTransientServerErrorMessage("HTTP 403 App Check attestation failed"))
        assertFalse(isTransientAiFailure(IllegalArgumentException("bad local input")))
    }

    @Test
    fun guestDataSummary_hasAnyDataChecksRealCounts() {
        assertFalse(GuestDataSummary().hasAnyData)
        assertTrue(GuestDataSummary(sessionCount = 1).hasAnyData)
        assertTrue(GuestDataSummary(solveCount = 2).hasAnyData)
        assertTrue(GuestDataSummary(assistantMessageCount = 1).hasAnyData)
    }

    @Test
    fun authEntryScreen_whenBackendConfigured_showsGoogleButton() {
        composeRule.setContent {
            SwiftCubeTheme {
                AuthEntryScreen(
                    isBackendConfigured = true,
                    backendNotice = "Google Sign-In live",
                    onSignIn = {},
                    onCreateAccount = {},
                    onContinueAsGuest = {},
                )
            }
        }
        composeRule.onNodeWithTag("auth_entry_google_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_entry_guest_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun accountManagementScreen_rendersSyncMigrateAndDeleteDialog() {
        val profile = AccountProfile(
            uid = "uid_1",
            email = "cuber@example.com",
            username = "Cuber01",
            languageCode = "en",
            emailVerified = true,
            provider = AuthProviderType.GOOGLE,
        )
        val state = AppUiState(
            isLoaded = true,
            isAuthBackendConfigured = true,
            accountProfile = profile,
            flowState = AppFlowState.Authenticated(profile),
        )
        composeRule.setContent {
            SwiftCubeTheme {
                AccountManagementScreen(
                    uiState = state,
                    displayName = "Cuber Pro",
                    notificationsEnabled = true,
                    guestDataSummary = GuestDataSummary(sessionCount = 2, solveCount = 15, assistantMessageCount = 4),
                    isCloudOnline = true,
                    isSyncing = false,
                    syncStatusMessage = "Ready to sync",
                    onRefreshSummary = {},
                    onSaveDisplayName = {},
                    onChangeUsername = {},
                    onToggleNotifications = {},
                    onSyncNow = {},
                    onMigrateGuestData = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onClearMessages = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("account_sync_now_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_migrate_guest_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_delete_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("account_confirm_delete_button").assertIsDisplayed()
    }

    @Test
    fun assistantScreen_showsOnlineStatusQuotaAndRetryOnline() {
        composeRule.setContent {
            SwiftCubeTheme {
                AssistantScreen(
                    uiState = AssistantUiState(
                        isCloudConnected = true,
                        providerModeLabel = "Online AI (Gemini) + Offline Help fallback",
                        fallbackNotice = "You appear to be offline.",
                        lastUserPrompt = "How do I plan a cross?",
                        dailyUsed = 3L,
                        dailyLimit = 30L,
                        suggestedTopics = listOf("What if this edge is flipped?"),
                    ),
                    contextSnapshot = AssistantContextSnapshot(eventLabel = "3×3"),
                    onSendMessage = { _, _ -> },
                    onClearConversation = {},
                    onNavigate = {},
                    onUpdateAssistantPrefs = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("assistant_quota_label").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_retry_online_button").assertIsDisplayed()
    }

    @Test
    fun cloudSyncKeys_sessionKeyPreservedWithOriginalCreatedAtMs() {
        val originalCreatedAt = 1_700_000_123_456L
        val remoteKey = CloudSyncKeys.sessionKey("333", "Evening Drill", originalCreatedAt)
        val reSyncedSameTime = CloudSyncKeys.sessionKey("333", " evening drill ", originalCreatedAt)
        val driftedTime = CloudSyncKeys.sessionKey("333", "Evening Drill", originalCreatedAt + 5000L)
        assertEquals(remoteKey, reSyncedSameTime)
        assertNotEquals("New createdAtMs would cause duplicate cloud sessions", remoteKey, driftedTime)
    }
}
