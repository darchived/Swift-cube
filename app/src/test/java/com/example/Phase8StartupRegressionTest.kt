package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.OfflineSpeedcubingAssistantProvider
import com.example.assistant.configureAppCheck
import com.example.auth.UnconfiguredAuthRepository
import com.example.core.DefaultAppContainer
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8StartupRegressionTest {
    @Test
    fun appCheckWithoutFirebaseConfigurationDoesNotAbortStartup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(FirebaseApp.getApps(context).none { it.name == FirebaseApp.DEFAULT_APP_NAME })
        configureAppCheck(context, Intent())
    }

    @Test
    fun containerWithoutFirebaseUsesLocalServices() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = DefaultAppContainer(context)

        assertTrue(container.authRepository is UnconfiguredAuthRepository)
        assertNull(container.cloudRepository)
        assertNull(container.connectivityObserver)
        assertNull(container.guestDataMigrationManager)
        assertTrue(container.assistantProvider is OfflineSpeedcubingAssistantProvider)
        assertTrue(container.preferencesRepository != null)
        assertTrue(container.assistantHistoryRepository != null)
    }

    @Test
    fun launcherActivityCanBeCreatedInLocalOnlyMode() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            assertFalse(controller.get().isFinishing)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
