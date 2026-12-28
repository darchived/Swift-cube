package com.example.cameratimer

import android.content.Context
import kotlin.math.abs

/**
 * Contract for invisible hand-activity & occlusion estimation.
 * Implementations MUST never draw skeletons, dots, lines, or numbers onto the camera preview.
 */
interface HandMotionTracker {
    val trackerModeLabel: String
    val isMediaPipeAssetLoaded: Boolean

    fun analyzeFrame(
        lumaGrid: FloatArray,
        skinRatioGrid: FloatArray,
        gridWidth: Int,
        gridHeight: Int,
        timestampMs: Long,
    ): HandMotionSnapshot

    fun reset()
}

/**
 * Reports whether an optional offline MediaPipe Hand Landmarker task asset is bundled.
 * We intentionally do NOT download models at runtime or fabricate landmark coordinates.
 */
object MediaPipeAssetStatus {
    const val TASK_ASSET_FILENAME = "hand_landmarker.task"

    fun isTaskAssetPresent(context: Context): Boolean = runCatching {
        context.assets.list("")?.contains(TASK_ASSET_FILENAME) == true
    }.getOrDefault(false)
}

/**
 * Pure-Kotlin, zero-allocation, offline-first hand motion and occlusion tracker.
 *
 * Uses downsampled frame-to-frame luminance delta and skin-tone occupancy ratios across
 * three spatial zones: left hand margin, center cube ROI, and right hand margin.
 * This reliably provides:
 * - left/right hand motion energy
 * - cube-region occlusion ratio (detects hands temporarily blocking stickers)
 * - global background shift (distinguishes camera shake from hand/cube turning)
 * - holding-only detection (hands present near cube with minimal motion)
 */
class NativeOpticalHandMotionTracker : HandMotionTracker {
    override val trackerModeLabel: String = "Native optical motion (offline CPU)"
    override val isMediaPipeAssetLoaded: Boolean = false

    private var prevLuma: FloatArray? = null
    private var prevWidth: Int = 0
    private var prevHeight: Int = 0

    override fun analyzeFrame(
        lumaGrid: FloatArray,
        skinRatioGrid: FloatArray,
        gridWidth: Int,
        gridHeight: Int,
        timestampMs: Long,
    ): HandMotionSnapshot {
        val total = gridWidth * gridHeight
        if (total <= 0 || lumaGrid.size < total || skinRatioGrid.size < total) {
            return HandMotionSnapshot(sourceLabel = trackerModeLabel, timestampMs = timestampMs)
        }

        val previous = prevLuma
        val hasPrev = previous != null && prevWidth == gridWidth && prevHeight == gridHeight

        var leftDiffSum = 0f
        var leftCount = 0
        var rightDiffSum = 0f
        var rightCount = 0
        var borderDiffSum = 0f
        var borderCount = 0

        var leftSkinSum = 0f
        var rightSkinSum = 0f
        var centerSkinSum = 0f
        var centerCount = 0

        val leftEnd = (gridWidth * 0.30f).toInt().coerceAtLeast(1)
        val rightStart = (gridWidth * 0.70f).toInt().coerceAtMost(gridWidth - 1)
        val roiTop = (gridHeight * 0.25f).toInt()
        val roiBottom = (gridHeight * 0.75f).toInt().coerceAtLeast(roiTop + 1)

        for (y in 0 until gridHeight) {
            val rowOffset = y * gridWidth
            for (x in 0 until gridWidth) {
                val idx = rowOffset + x
                val diff = if (hasPrev) abs(lumaGrid[idx] - previous!![idx]) else 0f
                val skin = skinRatioGrid[idx].coerceIn(0f, 1f)

                val isBorder = y == 0 || y == gridHeight - 1 || x == 0 || x == gridWidth - 1
                if (isBorder) {
                    borderDiffSum += diff
                    borderCount++
                }

                when {
                    x < leftEnd -> {
                        leftDiffSum += diff
                        leftSkinSum += skin
                        leftCount++
                    }
                    x >= rightStart -> {
                        rightDiffSum += diff
                        rightSkinSum += skin
                        rightCount++
                    }
                }

                if (x in leftEnd until rightStart && y in roiTop until roiBottom) {
                    centerSkinSum += skin
                    centerCount++
                }
            }
        }

        // Reuse buffer to keep steady-state allocations at zero.
        val dest = if (hasPrev) previous!! else FloatArray(total).also { prevLuma = it }
        System.arraycopy(lumaGrid, 0, dest, 0, total)
        prevWidth = gridWidth
        prevHeight = gridHeight

        // Normalize average luma delta (typical quiet noise ~0.015, brisk turn ~0.12+).
        val leftMotion = if (leftCount > 0) ((leftDiffSum / leftCount) * 6.5f).coerceIn(0f, 1f) else 0f
        val rightMotion = if (rightCount > 0) ((rightDiffSum / rightCount) * 6.5f).coerceIn(0f, 1f) else 0f
        val globalShake = if (borderCount > 0) ((borderDiffSum / borderCount) * 6.0f).coerceIn(0f, 1f) else 0f

        val leftSkinAvg = if (leftCount > 0) leftSkinSum / leftCount else 0f
        val rightSkinAvg = if (rightCount > 0) rightSkinSum / rightCount else 0f
        val centerSkinAvg = if (centerCount > 0) centerSkinSum / centerCount else 0f

        val handsCount = (if (leftSkinAvg >= 0.14f || leftMotion >= 0.20f) 1 else 0) +
            (if (rightSkinAvg >= 0.14f || rightMotion >= 0.20f) 1 else 0)

        // On front-facing selfie cameras, skin behind the cube is common — only report high
        // occlusion when skin dominates the center ROI (>= ~45% coverage).
        val occlusionRatio = ((centerSkinAvg - 0.18f).coerceAtLeast(0f) * 1.35f).coerceIn(0f, 1f)
        val isHolding = handsCount >= 1 && leftMotion < 0.14f && rightMotion < 0.14f && occlusionRatio < 0.36f

        return HandMotionSnapshot(
            handsDetectedEstimate = handsCount,
            leftMotionEnergy = leftMotion,
            rightMotionEnergy = rightMotion,
            cubeRegionOcclusion = occlusionRatio,
            isHoldingOnly = isHolding,
            globalCameraShake = globalShake,
            sourceLabel = trackerModeLabel,
            timestampMs = timestampMs,
        )
    }

    override fun reset() {
        prevLuma = null
        prevWidth = 0
        prevHeight = 0
    }
}
