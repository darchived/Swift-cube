package com.example

import com.example.cameratimer.CameraSolveReport
import com.example.cameratimer.LiveSolveAnalyzer
import com.example.cameratimer.SolvingStyle
import com.example.social.CommunityCooldowns
import com.example.social.CommunityTab
import com.example.social.DisplayRole
import com.example.social.FounderRegistry
import com.example.social.LocalCommunityProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase12AutoConnectAndCommunityTest {

    @Test
    fun founderRegistry_locksAllowlistAndBlocksSpoofedRoles() {
        assertTrue(FounderRegistry.isMainFounder("goiled112@gmail.com"))
        assertTrue(FounderRegistry.isFounderEmail("GOILED112@GMAIL.COM"))
        assertTrue(FounderRegistry.isSubFounder("flidestar5@gmail.com"))
        assertTrue(FounderRegistry.isSubFounder("phaethon5090@gmail.com"))
        assertFalse(FounderRegistry.isFounderEmail("random@gmail.com"))
        assertFalse(FounderRegistry.isMainFounder("flidestar5@gmail.com"))

        // Non-founder requesting privileged roles gets completely stripped
        val spoofed = FounderRegistry.sanitizeRolesForUser(
            requestedKeys = listOf("founder", "admin", "mod", "staff", "owner", "swift_ai", "sub_12"),
            verifiedEmail = "random@gmail.com",
        )
        assertEquals(listOf("sub_12"), spoofed)

        // Verified founder always receives founder role
        val founderRoles = FounderRegistry.sanitizeRolesForUser(
            requestedKeys = listOf("sub_10"),
            verifiedEmail = "goiled112@gmail.com",
        )
        assertTrue(founderRoles.contains("founder"))
        assertTrue(founderRoles.contains("sub_10"))
    }

    @Test
    fun subDrawerRoles_excludePrivilegedBadgesAndExposeSubTiers() {
        val publicRoles = DisplayRole.publicSubDrawerRoles
        assertFalse(publicRoles.any { it.key == "founder" || it.isPrivileged })
        assertTrue(publicRoles.contains(DisplayRole.SUB_8))
        assertTrue(publicRoles.contains(DisplayRole.SUB_15))
        assertTrue(publicRoles.contains(DisplayRole.SUB_60))
        assertTrue(publicRoles.contains(DisplayRole.AUTO_TRACK_PRO))
        assertTrue(publicRoles.contains(DisplayRole.FRONT_CAM_SPECIALIST))
        assertTrue(CommunityTab.entries.contains(CommunityTab.WORLD_CHAT))
    }

    @Test
    fun communityCooldowns_enforce30DayUsername7DayDisplayNameAndPermanentHeader() {
        val now = 100L * 86_400_000L
        val profile = LocalCommunityProfile(
            userId = "u1",
            handle = "speedy",
            displayName = "Speedy",
            headerTag = "SUB-12 · CFOP",
            usernameChangedAtMs = now - (5L * 86_400_000L), // 5d ago -> 25d left
            displayNameChangedAtMs = now - (2L * 86_400_000L), // 2d ago -> 5d left
        )
        assertEquals(25, profile.usernameCooldownDaysLeft(now))
        assertEquals(5, profile.displayNameCooldownDaysLeft(now))
        assertTrue(profile.isHeaderLocked)

        val expired = profile.copy(
            usernameChangedAtMs = now - CommunityCooldowns.USERNAME_COOLDOWN_MS,
            displayNameChangedAtMs = now - CommunityCooldowns.DISPLAY_NAME_COOLDOWN_MS,
        )
        assertEquals(0, expired.usernameCooldownDaysLeft(now))
        assertEquals(0, expired.displayNameCooldownDaysLeft(now))

        val restored = LocalCommunityProfile.fromJson(profile.toJson())
        assertEquals("SUB-12 · CFOP", restored.headerTag)
        assertEquals(profile.usernameChangedAtMs, restored.usernameChangedAtMs)
        assertEquals(profile.displayNameChangedAtMs, restored.displayNameChangedAtMs)
    }

    @Test
    fun liveSolveAnalyzer_classifiesAllTpsAndLookaheadStyles() {
        val analyzer = LiveSolveAnalyzer()
        val aggressive = analyzer.classifySolvingStyle(
            faceTurnCount = 45,
            avgTps = 6.2f,
            peakRollingTps = 8.4f,
            totalPauseMs = 1_800L,
            elapsedMs = 7_200L,
        )
        assertEquals(SolvingStyle.AGGRESSIVE, aggressive)

        val highTps = analyzer.classifySolvingStyle(
            faceTurnCount = 50,
            avgTps = 5.2f,
            peakRollingTps = 6.5f,
            totalPauseMs = 1_200L,
            elapsedMs = 9_600L,
        )
        assertEquals(SolvingStyle.HIGH_TPS_BURST, highTps)

        val lookahead = analyzer.classifySolvingStyle(
            faceTurnCount = 48,
            avgTps = 3.9f,
            peakRollingTps = 4.6f,
            totalPauseMs = 1_500L,
            elapsedMs = 12_300L,
        )
        assertEquals(SolvingStyle.LOOKAHEAD_SMOOTH, lookahead)

        val chill = analyzer.classifySolvingStyle(
            faceTurnCount = 42,
            avgTps = 1.9f,
            peakRollingTps = 2.6f,
            totalPauseMs = 4_000L,
            elapsedMs = 22_000L,
        )
        assertEquals(SolvingStyle.CHILL_RELAXED, chill)

        val tooShort = analyzer.classifySolvingStyle(
            faceTurnCount = 2,
            avgTps = 5.0f,
            peakRollingTps = 5.0f,
            totalPauseMs = 0L,
            elapsedMs = 400L,
        )
        assertEquals(SolvingStyle.BALANCED, tooShort)

        // Ensure enum values round-trip cleanly via CameraSolveReport JSON
        val report = CameraSolveReport(
            isVerifiedSolved = true,
            startingStateValid = true,
            finalTimeMs = 8_200L,
            totalRecognizedEvents = 45,
            faceTurnCount = 45,
            rotationCount = 0,
            averageTps = 5.5f,
            peakRollingTps = 8.1f,
            meanRecognitionConfidence = 0.92f,
            correctionCount = 0,
            skippedUncertainCount = 0,
            trackingInterruptions = 0,
            totalPauseMs = 900L,
            longestPauseMs = 450L,
            stageSplits = emptyList(),
            pauses = emptyList(),
            moveTimeline = emptyList(),
            efficiencyNote = "Clean burst",
            trainingSuggestions = emptyList(),
            scramble = "R U R' U'",
            turningStyle = SolvingStyle.HIGH_TPS_BURST,
        )
        val restored = CameraSolveReport.fromJson(report.toJson())
        assertEquals(SolvingStyle.HIGH_TPS_BURST, restored?.turningStyle)
    }
}
