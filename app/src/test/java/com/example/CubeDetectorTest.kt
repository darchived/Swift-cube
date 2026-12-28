package com.example

import com.example.cameratimer.CubeDetector
import com.example.cameratimer.CubePoseTracker
import com.example.cameratimer.DetectedCubeRegion
import com.example.cameratimer.HandMotionSnapshot
import com.example.cameratimer.ObservedFaceSnapshot
import com.example.playground.CameraState
import com.example.solver.ClassifiedSticker
import com.example.solver.StickerColorClassifier
import com.example.timer.cube.CubeColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeDetectorTest {

    private fun filledGrid(cols: Int, rows: Int, r: Int, g: Int, b: Int): Triple<IntArray, IntArray, IntArray> {
        val total = cols * rows
        return Triple(IntArray(total) { r }, IntArray(total) { g }, IntArray(total) { b })
    }

    private fun paintCubeCluster(
        rGrid: IntArray,
        gGrid: IntArray,
        bGrid: IntArray,
        cols: Int,
        startX: Int,
        startY: Int,
    ) {
        val palette = arrayOf(
            intArrayOf(220, 30, 30),   // Red
            intArrayOf(35, 190, 75),   // Green
            intArrayOf(30, 95, 225),   // Blue
            intArrayOf(240, 215, 35),  // Yellow
            intArrayOf(235, 118, 24),  // Orange
            intArrayOf(242, 242, 240), // White
            intArrayOf(35, 190, 75),   // Green
            intArrayOf(220, 30, 30),   // Red
            intArrayOf(30, 95, 225),   // Blue
        )
        var i = 0
        for (dy in 0..2) {
            for (dx in 0..2) {
                val idx = (startY + dy) * cols + (startX + dx)
                val rgb = palette[i++]
                rGrid[idx] = rgb[0]
                gGrid[idx] = rgb[1]
                bGrid[idx] = rgb[2]
            }
        }
    }

    @Test
    fun cubeDetector_detectsOffCenterCubeOnLeftAndRight() {
        val detector = CubeDetector()
        val (rLeft, gLeft, bLeft) = filledGrid(detector.gridCols, detector.gridRows, 195, 196, 198)
        paintCubeCluster(rLeft, gLeft, bLeft, detector.gridCols, startX = 2, startY = 4)

        val leftResult = detector.detectFromRgbGrid(rLeft, gLeft, bLeft, logicalAspect = 16f / 9f)
        assertTrue("Expected cube lock on left side", leftResult.isDetected)
        assertTrue("Expected centerX < 0.35, got ${leftResult.centerX}", leftResult.centerX < 0.35f)
        assertTrue("Expected centerY near middle, got ${leftResult.centerY}", leftResult.centerY in 0.32f..0.62f)
        assertTrue("Expected at least 6 sticker hits, got ${leftResult.cellHits}", leftResult.cellHits >= 6)

        // Reset and verify right side tracking
        detector.reset()
        val (rRight, gRight, bRight) = filledGrid(detector.gridCols, detector.gridRows, 195, 196, 198)
        paintCubeCluster(rRight, gRight, bRight, detector.gridCols, startX = 13, startY = 5)

        val rightResult = detector.detectFromRgbGrid(rRight, gRight, bRight, logicalAspect = 16f / 9f)
        assertTrue("Expected cube lock on right side", rightResult.isDetected)
        assertTrue("Expected centerX > 0.65, got ${rightResult.centerX}", rightResult.centerX > 0.65f)
    }

    @Test
    fun cubeDetector_ignoresUniformWallAndSkinBackground() {
        val detector = CubeDetector()

        // Uniform beige wall
        val (rWall, gWall, bWall) = filledGrid(detector.gridCols, detector.gridRows, 210, 206, 198)
        val wallResult = detector.detectFromRgbGrid(rWall, gWall, bWall)
        assertFalse("Uniform wall must not be detected as a cube", wallResult.isDetected)

        // Warm skin-toned selfie background (low-to-mid saturation, warm YCbCr)
        val (rSkin, gSkin, bSkin) = filledGrid(detector.gridCols, detector.gridRows, 198, 152, 126)
        val skinResult = detector.detectFromRgbGrid(rSkin, gSkin, bSkin)
        assertFalse("Uniform skin background must not be detected as a cube", skinResult.isDetected)
    }

    @Test
    fun cubeDetector_tracksMovementSmoothlyAndDropsLockAfterFiveMissedFrames() {
        val detector = CubeDetector()
        val (r1, g1, b1) = filledGrid(detector.gridCols, detector.gridRows, 180, 180, 180)
        paintCubeCluster(r1, g1, b1, detector.gridCols, startX = 3, startY = 4)
        val first = detector.detectFromRgbGrid(r1, g1, b1)
        assertTrue(first.isDetected)

        val (r2, g2, b2) = filledGrid(detector.gridCols, detector.gridRows, 180, 180, 180)
        paintCubeCluster(r2, g2, b2, detector.gridCols, startX = 11, startY = 4)
        val moving = detector.detectFromRgbGrid(r2, g2, b2)
        assertTrue(moving.isDetected)
        // Smoothed step should move right without instantly snapping all the way to the raw edge
        assertTrue("Expected centerX to move right, was ${first.centerX} -> ${moving.centerX}", moving.centerX > first.centerX + 0.05f)
        assertTrue("Expected smoothed transition, got ${moving.centerX}", moving.centerX < 0.65f)

        // Feed empty frames: holds briefly for frames 1..4, drops on 5th missed frame
        val (rEmpty, gEmpty, bEmpty) = filledGrid(detector.gridCols, detector.gridRows, 180, 180, 180)
        var last = moving
        repeat(4) {
            last = detector.detectFromRgbGrid(rEmpty, gEmpty, bEmpty)
            assertTrue("Expected brief occlusion hold on missed frame ${it + 1}", last.isDetected)
        }
        val dropped = detector.detectFromRgbGrid(rEmpty, gEmpty, bEmpty)
        assertFalse("Expected lock release after 5 consecutive missed frames", dropped.isDetected)
    }

    @Test
    fun stickerColorClassifier_separatesVividRedAndWarmOrange() {
        val red = StickerColorClassifier.classifyRgb(220, 28, 28)
        val orange = StickerColorClassifier.classifyRgb(235, 118, 24)
        assertEquals("Expected vivid red to classify as RED", CubeColor.RED, red.color)
        assertEquals("Expected warm orange to classify as ORANGE", CubeColor.ORANGE, orange.color)
    }

    @Test
    fun cubePoseTracker_scalesZoomFromDetectedBoundsAndFreezesDuringManualOrbit() {
        val tracker = CubePoseTracker()
        val steadyHand = HandMotionSnapshot()

        fun snap(span: Float, tsMs: Long): ObservedFaceSnapshot {
            val half = span * 0.5f
            return ObservedFaceSnapshot(
                stickers = List(9) {
                    ClassifiedSticker(CubeColor.GREEN, 0.88f, CubeColor.GREEN.argb.toInt(), false)
                },
                meanBrightness = 0.6f,
                meanConfidence = 0.88f,
                centroidX = 0.5f,
                centroidY = 0.5f,
                cubePresent = true,
                faceSharpness = 0.9f,
                timestampMs = tsMs,
                detectedBounds = DetectedCubeRegion(
                    left = (0.5f - half).coerceIn(0f, 1f),
                    top = (0.5f - half).coerceIn(0f, 1f),
                    right = (0.5f + half).coerceIn(0f, 1f),
                    bottom = (0.5f + half).coerceIn(0f, 1f),
                    detectionScore = 0.85f,
                    isDetected = true,
                    cellHits = 9,
                ),
            )
        }

        val far = tracker.update(snap(span = 0.26f, tsMs = 100L), steadyHand)
        val close = tracker.update(snap(span = 0.68f, tsMs = 200L), steadyHand)
        assertTrue(
            "Expected zoom to increase when cube gets closer (${far.cameraState.zoom} -> ${close.cameraState.zoom})",
            close.cameraState.zoom > far.cameraState.zoom,
        )

        // Manual orbit locks zoom during cooldown even if span shrinks sharply
        tracker.notifyManualOrbit(CameraState(yawDeg = 0f, pitchDeg = 15f, zoom = 1.15f), nowMs = 300L)
        val duringManual = tracker.update(snap(span = 0.24f, tsMs = 450L), steadyHand)
        assertEquals(1.15f, duringManual.cameraState.zoom, 0.01f)
    }

    @Test
    fun scanFaceStep_matchesColorOrderWhiteGreenRedOrangeBlueYellow() {
        val expectedColors = listOf(
            CubeColor.WHITE,
            CubeColor.GREEN,
            CubeColor.RED,
            CubeColor.ORANGE,
            CubeColor.BLUE,
            CubeColor.YELLOW,
        )
        assertEquals(expectedColors, com.example.cameratimer.ScanFaceStep.entries.map { it.expectedCenterColor })
        assertEquals(
            com.example.cameratimer.ScanFaceStep.entries.map { it.face },
            com.example.solver.SolverUiState.scanOrder,
        )
    }

    @Test
    fun stickerColorClassifier_doesNotCollapseWashedOutYellowIntoWhite() {
        val indoorYellow = StickerColorClassifier.classifyRgb(245, 232, 165)
        assertEquals("Washed-out indoor yellow must not turn into WHITE", CubeColor.YELLOW, indoorYellow.color)
        val cleanWhite = StickerColorClassifier.classifyRgb(235, 236, 238)
        assertEquals("Neutral bright white must stay WHITE", CubeColor.WHITE, cleanWhite.color)
    }

    @Test
    fun cubePoseTracker_whiteIsTopAndYellowIsBottom() {
        assertTrue(CubePoseTracker.canonicalAnglesForCenter(CubeColor.WHITE).second > 0f)
        assertTrue(CubePoseTracker.canonicalAnglesForCenter(CubeColor.YELLOW).second < 0f)
    }

    @Test
    fun mapFillCenterCoord_cropsCorrectlyOnWideAndTallScreens() {
        // 20:9 phone (2000x900) viewing 4:3 frame (aspect 1.333): scales to height? No, viewAspect (2.22) > frameAspect (1.33) -> scales to width (2000x1500), crops top/bottom by -300px
        val center = com.example.cameratimer.mapFillCenterCoord(0.5f, 0.5f, 4f / 3f, 2000f, 900f)
        assertEquals(1000f, center.x, 0.5f)
        assertEquals(450f, center.y, 0.5f)

        val topEdge = com.example.cameratimer.mapFillCenterCoord(0.5f, 0f, 4f / 3f, 2000f, 900f)
        assertEquals(-300f, topEdge.y, 1f)
    }
}
