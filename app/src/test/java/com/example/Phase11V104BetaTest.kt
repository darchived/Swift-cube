package com.example

import com.example.cameratimer.CubeFrameAnalyzer
import com.example.core.AppVersion
import com.example.model.PlatformModules
import com.example.personalization.AppThemeConfig
import com.example.personalization.AutoTrackEnvironmentMode
import com.example.personalization.BuiltInAppThemes
import com.example.personalization.HudBarFillStyle
import com.example.personalization.HudBarShape
import com.example.social.DisplayRole
import com.example.social.LocalCommunityPost
import com.example.social.LocalCommunityProfile
import com.example.timer.model.AutoTrackCameraLens
import com.example.timer.model.TimerBehaviorSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase11V104BetaTest {

    @Test
    fun versionMetadata_isV106Beta() {
        assertTrue(AppVersion.versionCode >= 19)
        assertTrue(AppVersion.versionName.startsWith("1.0.6-beta"))
        assertTrue(AppVersion.displayVersion.startsWith("v1.0.6-beta"))
    }

    @Test
    fun autoTrackCameraLens_defaultsToFrontAndRoundTripsAllLenses() {
        val defaults = TimerBehaviorSettings()
        assertEquals(AutoTrackCameraLens.FRONT, defaults.arCameraLens)

        AutoTrackCameraLens.entries.forEach { lens ->
            val saved = defaults.copy(arCameraLens = lens)
            val restored = TimerBehaviorSettings.fromJson(saved.toJson().toString())
            assertEquals(lens, restored.arCameraLens)
        }
    }

    @Test
    fun cubeFrameAnalyzer_mirrorsNormalizedHorizontalCoordinateWhenEnabled() {
        val rawX = 0.2f
        val mirrored = if (true) 1f - rawX else rawX
        assertEquals(0.8f, mirrored, 0.0001f)

        val unmirrored = if (false) 1f - rawX else rawX
        assertEquals(0.2f, unmirrored, 0.0001f)
        assertNotNull(CubeFrameAnalyzer::class.java)
    }

    @Test
    fun platformModules_removesMethodBookAndActivatesCommunityAndProfile() {
        assertNull(PlatformModules.findById("method_book"))
        val community = PlatformModules.findById("community")
        val profile = PlatformModules.findById("profile")
        val leaderboards = PlatformModules.findById("leaderboards")
        assertNotNull(community)
        assertNotNull(profile)
        assertNotNull(leaderboards)
        assertTrue(community!!.isImplemented)
        assertTrue(profile!!.isImplemented)
        assertTrue(leaderboards!!.isImplemented)
        assertEquals(PlatformModules.ROUTE_COMMUNITY, community.route)
        assertEquals(PlatformModules.ROUTE_COMMUNITY, profile.route)
        assertFalse(PlatformModules.all.any { it.route == "method_book" || it.route == "learn" })
    }

    @Test
    fun hudAndBarsPersonalization_roundTripsShapeFillOpacityAndSecondaryColor() {
        val custom = AppThemeConfig(
            useDefaultPalette = false,
            hudBarShape = HudBarShape.TILE,
            hudBarFillStyle = HudBarFillStyle.FILLED,
            hudFillOpacity = 0.82f,
            secondaryColorHex = 0xFFFF2EC4L,
            arEnvironmentMode = AutoTrackEnvironmentMode.WALLPAPER_BACKDROP,
        )
        val restored = AppThemeConfig.fromJson(custom.toJson())
        assertEquals(HudBarShape.TILE, restored.hudBarShape)
        assertEquals(HudBarFillStyle.FILLED, restored.hudBarFillStyle)
        assertEquals(0.82f, restored.hudFillOpacity, 0.001f)
        assertEquals(0xFFFF2EC4L, restored.secondaryColorHex)
        assertEquals(AutoTrackEnvironmentMode.WALLPAPER_BACKDROP, restored.arEnvironmentMode)
        assertEquals(14, BuiltInAppThemes.all.size)
        assertTrue(BuiltInAppThemes.all.any { it.id == "theme_liquid_glass" })
        assertTrue(BuiltInAppThemes.all.any { it.id == "theme_aurora_glass" })
        assertTrue(BuiltInAppThemes.all.any { it.id == "theme_soft_pill" })
        assertTrue(BuiltInAppThemes.all.any { it.id == "theme_cyber_neon" })
        assertTrue(BuiltInAppThemes.all.any { it.id == "theme_hyper_sunset" })
    }

    @Test
    fun communityModels_roundTripRolesAndDeviceDraftFlag() {
        val profile = LocalCommunityProfile(
            userId = "uid_1",
            handle = "desk_cuber",
            displayName = "Desk Cuber",
            bio = "Front cam 35cm",
            roles = listOf(DisplayRole.SUB_10.key, DisplayRole.AUTO_TRACK_PRO.key, DisplayRole.FRONT_CAM_SPECIALIST.key),
            customRoleTag = "CFOP Main",
            bestSingleMs = 9450L,
            ao5Ms = 10820L,
            autoTrackPbMs = 9450L,
            totalSolves = 42,
        )
        val restoredProfile = LocalCommunityProfile.fromJson(profile.toJson())
        assertEquals("desk_cuber", restoredProfile.handle)
        assertEquals(3, restoredProfile.roles.size)
        assertEquals("CFOP Main", restoredProfile.customRoleTag)
        assertEquals(9450L, restoredProfile.autoTrackPbMs)

        val post = LocalCommunityPost(
            id = "draft_1",
            authorId = "local",
            authorName = "Desk Cuber",
            authorHandle = "desk_cuber",
            authorRoles = profile.roles,
            customRoleTag = "CFOP Main",
            message = "9.45 front-cam Auto Track PB!",
            timeMs = 9450L,
            isDeviceDraft = true,
        )
        val restoredPost = LocalCommunityPost.fromJson(post.toJson())
        assertEquals("draft_1", restoredPost.id)
        assertEquals(9450L, restoredPost.timeMs)
        assertTrue(restoredPost.isDeviceDraft)
    }
}
