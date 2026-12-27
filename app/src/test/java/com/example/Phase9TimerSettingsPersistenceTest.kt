package com.example

import com.example.timer.model.TimerBehaviorSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Android-backed persistence test for timer preferences stored with org.json. */
@RunWith(RobolectricTestRunner::class)
class Phase9TimerSettingsPersistenceTest {

    @Test
    fun defaultsAndFingerActivationPreferencePersist() {
        val defaults = TimerBehaviorSettings()
        assertEquals("One-finger activation must be the default", 1, defaults.activationFingerCount)
        assertTrue("Inspection should remain enabled by default", defaults.inspectionEnabled)
        assertEquals("2D scramble preview should be the default", "2d", defaults.style.scramblePreviewMode)

        val twoFinger = defaults.copy(activationFingerCount = 2, inspectionEnabled = false)
        val restored = TimerBehaviorSettings.fromJson(twoFinger.toJson().toString())
        assertEquals("Two-finger preference did not persist", 2, restored.activationFingerCount)
        assertFalse("Inspection toggle did not persist", restored.inspectionEnabled)
        assertEquals("2D preview default was not retained", "2d", restored.style.scramblePreviewMode)
    }
}
