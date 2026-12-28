package com.example.cameratimer

import android.graphics.ImageFormat
import androidx.camera.core.ImageProxy
import com.example.solver.ClassifiedSticker
import com.example.solver.StickerColorClassifier
import com.example.timer.cube.CubeColor
import kotlin.math.max
import kotlin.math.min

/**
 * Result of analyzing a single downsampled camera frame.
 */
data class AnalyzedFrameBundle(
    val faceSnapshot: ObservedFaceSnapshot,
    val handMotion: HandMotionSnapshot,
    val processingTimeMs: Float,
    val customCalibrationActive: Boolean = false,
)

/**
 * Reusable zero-allocation YUV_420_888 frame analyzer that produces:
 * 1) A centered 3x3 block-averaged front-face sticker observation with specular glare outlier
 *    rejection and adaptive neutral white-balance gain normalization (reusing StickerColorClassifier)
 * 2) A 12x12 luminance & skin-ratio grid for invisible hand-motion & occlusion estimation
 *
 * Never copies or saves raw video frames to disk.
 */
class CubeFrameAnalyzer(
    private val handTracker: HandMotionTracker = NativeOpticalHandMotionTracker(),
    private val cubeDetector: CubeDetector = CubeDetector(gridCols = 18, gridRows = 12),
    private val physicalTracker: PhysicalCubeTracker = PhysicalCubeTracker(cols = 72, rows = 48, blockCols = 18, blockRows = 12),
    private val gridCols: Int = 18,
    private val gridRows: Int = 12,
) {
    private val lumaGrid = FloatArray(gridCols * gridRows)
    private val skinGrid = FloatArray(gridCols * gridRows)
    private val rGrid = IntArray(gridCols * gridRows)
    private val gGrid = IntArray(gridCols * gridRows)
    private val bGrid = IntArray(gridCols * gridRows)
    private val chromaHint = FloatArray(gridCols * gridRows)
    private val layerALuma = FloatArray(physicalTracker.cols * physicalTracker.rows)
    private val cellSampleR = IntArray(9)
    private val cellSampleG = IntArray(9)
    private val cellSampleB = IntArray(9)
    private val cellSampleLum = FloatArray(9)
    private val cellSampleSat = FloatArray(9)
    private val stickerAvgR = IntArray(9)
    private val stickerAvgG = IntArray(9)
    private val stickerAvgB = IntArray(9)
    private val stickerVarLuma = FloatArray(9)
    private val stickerMeanLuma = FloatArray(9)

    // Adaptive white-balance gains learned from neutral high-luminance sticker samples
    @Volatile private var gainR: Float = 1f
    @Volatile private var gainG: Float = 1f
    @Volatile private var gainB: Float = 1f
    @Volatile var isCustomCalibrated: Boolean = false
        private set

    fun calibrateFromWhiteSample(r: Int, g: Int, b: Int) {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val sat = if (maxC <= 0) 1f else (maxC - minC).toFloat() / maxC.toFloat()
        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        if (lum < 0.55f || sat > 0.26f) return
        val avg = (r + g + b) / 3f
        val targetR = (avg / max(1f, r.toFloat())).coerceIn(0.84f, 1.18f)
        val targetG = (avg / max(1f, g.toFloat())).coerceIn(0.84f, 1.18f)
        val targetB = (avg / max(1f, b.toFloat())).coerceIn(0.84f, 1.18f)
        gainR = gainR * 0.55f + targetR * 0.45f
        gainG = gainG * 0.55f + targetG * 0.45f
        gainB = gainB * 0.55f + targetB * 0.45f
        isCustomCalibrated = true
    }

    fun resetCalibration() {
        gainR = 1f
        gainG = 1f
        gainB = 1f
        isCustomCalibrated = false
    }

    fun analyzeImageProxy(
        image: ImageProxy,
        timestampMs: Long,
        mirrorHorizontal: Boolean = false,
        useFixedCenterRoi: Boolean = false,
    ): AnalyzedFrameBundle {
        val startNs = System.nanoTime()
        if (image.format != ImageFormat.YUV_420_888 || image.planes.size < 3) {
            return AnalyzedFrameBundle(
                faceSnapshot = ObservedFaceSnapshot(
                    stickers = emptyList(),
                    meanBrightness = 0f,
                    meanConfidence = 0f,
                    cubePresent = false,
                    faceSharpness = 0f,
                    timestampMs = timestampMs,
                ),
                handMotion = HandMotionSnapshot(sourceLabel = handTracker.trackerModeLabel, timestampMs = timestampMs),
                processingTimeMs = (System.nanoTime() - startNs) / 1_000_000f,
                customCalibrationActive = isCustomCalibrated,
            )
        }

        val width = image.width
        val height = image.height
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride
        val rotation = ((image.imageInfo.rotationDegrees % 360) + 360) % 360

        fun sampleRgb(normX: Float, normY: Float): Int {
            // Front camera preview is mirrored horizontally for natural movement; mirror sample coordinates to match.
            val effectiveX = if (mirrorHorizontal) 1f - normX else normX
            // Map logical upright preview coordinates (0..1) into raw sensor buffer coordinates.
            val (sx, sy) = when (rotation) {
                90 -> normY to (1f - effectiveX)
                180 -> (1f - effectiveX) to (1f - normY)
                270 -> (1f - normY) to effectiveX
                else -> effectiveX to normY
            }
            val px = (sx * (width - 1)).toInt().coerceIn(0, width - 1)
            val py = (sy * (height - 1)).toInt().coerceIn(0, height - 1)
            val yIdx = py * yRowStride + px * yPixelStride
            val uvx = px / 2
            val uvy = py / 2
            val uIdx = uvy * uRowStride + uvx * uPixelStride
            val vIdx = uvy * vRowStride + uvx * vPixelStride
            val yVal = (yBuf.get(yIdx).toInt() and 0xFF)
            val uVal = (uBuf.get(uIdx).toInt() and 0xFF) - 128
            val vVal = (vBuf.get(vIdx).toInt() and 0xFF) - 128

            val r = (yVal + (1.370705f * vVal)).toInt().coerceIn(0, 255)
            val g = (yVal - (0.337633f * uVal) - (0.698001f * vVal)).toInt().coerceIn(0, 255)
            val b = (yVal + (1.732446f * uVal)).toInt().coerceIn(0, 255)
            return (r shl 16) or (g shl 8) or b
        }

        // 1) Populate downsampled RGB, luma, weak chroma hint & skin-ratio grid across the ENTIRE frame.
        fun sampleY(normX: Float, normY: Float): Float {
            val effectiveX = if (mirrorHorizontal) 1f - normX else normX
            val (sx, sy) = when (rotation) {
                90 -> normY to (1f - effectiveX)
                180 -> (1f - effectiveX) to (1f - normY)
                270 -> (1f - normY) to effectiveX
                else -> effectiveX to normY
            }
            val px = (sx * (width - 1)).toInt().coerceIn(0, width - 1)
            val py = (sy * (height - 1)).toInt().coerceIn(0, height - 1)
            val yIdx = py * yRowStride + px * yPixelStride
            return (yBuf.get(yIdx).toInt() and 0xFF) / 255f
        }

        val pCols = physicalTracker.cols
        val pRows = physicalTracker.rows
        for (py in 0 until pRows) {
            val ny = (py + 0.5f) / pRows
            val off = py * pCols
            for (px in 0 until pCols) {
                val nx = (px + 0.5f) / pCols
                layerALuma[off + px] = sampleY(nx, ny)
            }
        }

        for (gy in 0 until gridRows) {
            val ny = (gy + 0.5f) / gridRows
            for (gx in 0 until gridCols) {
                val nx = (gx + 0.5f) / gridCols
                val rgb = sampleRgb(nx, ny)
                val r = (rgb ushr 16) and 0xFF
                val g = (rgb ushr 8) and 0xFF
                val b = rgb and 0xFF
                val wbR = (r * gainR).toInt().coerceIn(0, 255)
                val wbG = (g * gainG).toInt().coerceIn(0, 255)
                val wbB = (b * gainB).toInt().coerceIn(0, 255)
                val luma = (0.299f * wbR + 0.587f * wbG + 0.114f * wbB) / 255f
                val maxC = max(wbR, max(wbG, wbB))
                val minC = min(wbR, min(wbG, wbB))
                val sat = if (maxC <= 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
                val idx = gy * gridCols + gx
                rGrid[idx] = wbR
                gGrid[idx] = wbG
                bGrid[idx] = wbB
                lumaGrid[idx] = luma
                val isSkin = isLikelySkinPixel(wbR, wbG, wbB)
                skinGrid[idx] = if (isSkin) 1f else 0f
                // Optional weak chroma tiebreaker for Layer A (suppressed on skin; Layer A works identically if zero!).
                chromaHint[idx] = if (!isSkin && sat >= 0.34f && maxC >= 60) sat else 0f
            }
        }

        val isRotated = rotation == 90 || rotation == 270
        val logicalW = (if (isRotated) height else width).toFloat().coerceAtLeast(1f)
        val logicalH = (if (isRotated) width else height).toFloat().coerceAtLeast(1f)
        val logicalAspect = (logicalW / logicalH).coerceIn(0.4f, 3.0f)

        val detectedBounds = cubeDetector.detectFromRgbGrid(
            rGrid = rGrid,
            gGrid = gGrid,
            bGrid = bGrid,
            logicalAspect = logicalAspect,
        )

        val rawHandMotion = handTracker.analyzeFrame(
            lumaGrid = lumaGrid,
            skinRatioGrid = skinGrid,
            gridWidth = gridCols,
            gridHeight = gridRows,
            timestampMs = timestampMs,
        )

        // Layer A: Color-independent continuous physical cube tracker (Sobel + corners + NCC template + motion).
        val rawPhysicalTrack = if (!useFixedCenterRoi) {
            physicalTracker.update(
                luma = layerALuma,
                logicalAspect = logicalAspect,
                timestampMs = timestampMs,
                optionalChromaHint = chromaHint,
                optionalOcclusionHint = if (detectedBounds.isDetected && detectedBounds.detectionScore >= 0.36f) {
                    rawHandMotion.cubeRegionOcclusion.coerceAtMost(0.24f)
                } else {
                    rawHandMotion.cubeRegionOcclusion
                },
            )
        } else {
            null
        }

        // Fuse bounding region: prefer Layer A continuous track when locked, else chromatic detector fallback.
        val activeBounds = when {
            rawPhysicalTrack != null && rawPhysicalTrack.isActiveLock -> rawPhysicalTrack.bounds
            detectedBounds.isDetected -> detectedBounds
            else -> detectedBounds
        }

        // On a front selfie camera, the user's face sits behind the cube — never falsely lock out
        // occlusion when Layer A or CubeDetector holds a real physical cube lock!
        val handMotion = if (
            (rawPhysicalTrack != null && rawPhysicalTrack.isVisibleNow && rawPhysicalTrack.trackingConfidence >= 0.38f) ||
            (detectedBounds.isDetected && detectedBounds.detectionScore >= 0.36f)
        ) {
            rawHandMotion.copy(cubeRegionOcclusion = rawHandMotion.cubeRegionOcclusion.coerceAtMost(0.24f))
        } else {
            rawHandMotion
        }

        // 2) Sample 3x3 facelet grid (Layer B):
        //    - During manual 6-face scanner (useFixedCenterRoi = true): match the visible square reticle 1:1.
        //    - During live AR tracking: dynamically follow Layer A's tracked physical cube anywhere inside frame!
        val shortSide = min(logicalW, logicalH)
        val fixedHalfX = (shortSide * ROI_HALF_OF_SHORT_SIDE) / logicalW
        val fixedHalfY = (shortSide * ROI_HALF_OF_SHORT_SIDE) / logicalH

        val roiLeft: Float
        val roiTop: Float
        val roiWidth: Float
        val roiHeight: Float
        if (!useFixedCenterRoi && activeBounds.isDetected) {
            // Slight 8% inset so we sample cleanly inside stickers rather than black edge bevels.
            val insetX = activeBounds.width * 0.08f
            val insetY = activeBounds.height * 0.08f
            roiLeft = (activeBounds.left + insetX).coerceIn(0.01f, 0.90f)
            roiTop = (activeBounds.top + insetY).coerceIn(0.01f, 0.90f)
            roiWidth = (activeBounds.width - insetX * 2f).coerceIn(0.08f, 0.96f)
            roiHeight = (activeBounds.height - insetY * 2f).coerceIn(0.08f, 0.96f)
        } else {
            roiLeft = 0.5f - fixedHalfX
            roiTop = 0.5f - fixedHalfY
            roiWidth = fixedHalfX * 2f
            roiHeight = fixedHalfY * 2f
        }
        val cellSizeX = roiWidth / 3f
        val cellSizeY = roiHeight / 3f

        var weightedX = 0f
        var weightedY = 0f
        var weightTotal = 0f

        for (sr in 0 until 3) {
            for (sc in 0 until 3) {
                val cellIdx = sr * 3 + sc
                val cellStartX = roiLeft + sc * cellSizeX
                val cellStartY = roiTop + sr * cellSizeY
                var subIdx = 0
                var chromaticCount = 0

                for (sy in 0 until 3) {
                    for (sx in 0 until 3) {
                        val nx = cellStartX + cellSizeX * (0.25f + sx * 0.25f)
                        val ny = cellStartY + cellSizeY * (0.25f + sy * 0.25f)
                        val rgb = sampleRgb(nx, ny)
                        val r = (((rgb ushr 16) and 0xFF) * gainR).toInt().coerceIn(0, 255)
                        val g = (((rgb ushr 8) and 0xFF) * gainG).toInt().coerceIn(0, 255)
                        val b = ((rgb and 0xFF) * gainB).toInt().coerceIn(0, 255)
                        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                        val sat = computeSaturation(r, g, b)

                        cellSampleR[subIdx] = r
                        cellSampleG[subIdx] = g
                        cellSampleB[subIdx] = b
                        cellSampleLum[subIdx] = lum
                        cellSampleSat[subIdx] = sat
                        if (sat >= 0.24f) chromaticCount++
                        subIdx++

                        val w = if (sat > 0.20f || lum > 0.52f) 1f else 0.15f
                        weightedX += nx * w
                        weightedY += ny * w
                        weightTotal += w
                    }
                }

                // Specular glare rejection: if cell has >=3 chromatic samples, reject blown-out glare spots
                var sumR = 0
                var sumG = 0
                var sumB = 0
                var sumL = 0f
                var sumL2 = 0f
                var kept = 0
                for (k in 0 until 9) {
                    val isGlare = chromaticCount >= 3 && cellSampleLum[k] >= 0.88f && cellSampleSat[k] <= 0.18f
                    if (!isGlare) {
                        sumR += cellSampleR[k]
                        sumG += cellSampleG[k]
                        sumB += cellSampleB[k]
                        sumL += cellSampleLum[k]
                        sumL2 += cellSampleLum[k] * cellSampleLum[k]
                        kept++
                    }
                }
                if (kept == 0) {
                    for (k in 0 until 9) {
                        sumR += cellSampleR[k]
                        sumG += cellSampleG[k]
                        sumB += cellSampleB[k]
                        sumL += cellSampleLum[k]
                        sumL2 += cellSampleLum[k] * cellSampleLum[k]
                    }
                    kept = 9
                }
                stickerAvgR[cellIdx] = sumR / kept
                stickerAvgG[cellIdx] = sumG / kept
                stickerAvgB[cellIdx] = sumB / kept
                val meanL = sumL / kept
                stickerMeanLuma[cellIdx] = meanL
                stickerVarLuma[cellIdx] = (sumL2 / kept - meanL * meanL).coerceAtLeast(0f)
            }
        }

        val stickers = ArrayList<ClassifiedSticker>(9)
        var brightnessTotal = 0f
        var confidenceTotal = 0f
        var varianceAccum = 0f
        var nonDarkCells = 0

        for (i in 0 until 9) {
            val classified = StickerColorClassifier.classifyRgb(stickerAvgR[i], stickerAvgG[i], stickerAvgB[i])
            stickers.add(classified)
            brightnessTotal += stickerMeanLuma[i]
            confidenceTotal += classified.confidence
            varianceAccum += stickerVarLuma[i]
            if (stickerMeanLuma[i] > 0.14f) nonDarkCells++
        }

        val meanBrightness = brightnessTotal / 9f
        val meanConfidence = confidenceTotal / 9f
        val distinctColors = stickers.map { it.color }.toSet().size
        // Compute real spatial contrast across the 3x3 cells so flat blank walls/ceilings never masquerade as a White cube face.
        var lumaSpread = 0f
        var colorSpreadSum = 0f
        var pairs = 0
        for (i in 0 until 9) {
            val dL = kotlin.math.abs(stickerMeanLuma[i] - meanBrightness)
            if (dL > lumaSpread) lumaSpread = dL
            for (j in i + 1 until 9) {
                colorSpreadSum += kotlin.math.abs(stickerAvgR[i] - stickerAvgR[j]) +
                    kotlin.math.abs(stickerAvgG[i] - stickerAvgG[j]) +
                    kotlin.math.abs(stickerAvgB[i] - stickerAvgB[j])
                pairs++
            }
        }
        val avgColorDiff = if (pairs > 0) (colorSpreadSum / (pairs * 765f)) else 0f
        val avgIntraCellVar = (varianceAccum / 9f)
        val hasGridContrast = distinctColors >= 2 ||
            avgColorDiff >= 0.055f ||
            lumaSpread >= 0.11f ||
            avgIntraCellVar >= 0.0045f

        val uncertainStickers = stickers.count { it.isUncertain }
        val colorsReadable = nonDarkCells >= 6 &&
            meanBrightness > 0.16f &&
            meanConfidence >= 0.52f &&
            uncertainStickers <= 3

        val finalPhysicalTrack = rawPhysicalTrack?.copy(colorsReadable = colorsReadable)
        val layerALocked = finalPhysicalTrack?.isActiveLock == true

        val cubePresent = if (useFixedCenterRoi) {
            nonDarkCells >= 6 &&
                meanBrightness > 0.15f &&
                meanConfidence >= 0.36f &&
                (hasGridContrast || distinctColors >= 2)
        } else {
            // Layer A keeps cubePresent = true even when sticker colors are unreadable!
            layerALocked ||
                (detectedBounds.isDetected && nonDarkCells >= 5 && meanBrightness > 0.14f) ||
                (nonDarkCells >= 6 && meanBrightness > 0.18f && meanConfidence >= 0.52f && distinctColors >= 2 && !handMotion.isOccluded)
        }

        val centroidX = if (!useFixedCenterRoi && layerALocked && finalPhysicalTrack != null) {
            finalPhysicalTrack.centerX
        } else if (!useFixedCenterRoi && detectedBounds.isDetected) {
            detectedBounds.centerX
        } else if (weightTotal > 0f) {
            weightedX / weightTotal
        } else {
            0.5f
        }
        val centroidY = if (!useFixedCenterRoi && layerALocked && finalPhysicalTrack != null) {
            finalPhysicalTrack.centerY
        } else if (!useFixedCenterRoi && detectedBounds.isDetected) {
            detectedBounds.centerY
        } else if (weightTotal > 0f) {
            weightedY / weightTotal
        } else {
            0.5f
        }
        val sharpness = (1f - (varianceAccum / 9f) * 4f).coerceIn(0.1f, 1f)

        val processingMs = (System.nanoTime() - startNs) / 1_000_000f
        return AnalyzedFrameBundle(
            faceSnapshot = ObservedFaceSnapshot(
                stickers = stickers,
                meanBrightness = meanBrightness,
                meanConfidence = meanConfidence,
                centroidX = centroidX,
                centroidY = centroidY,
                cubePresent = cubePresent,
                faceSharpness = sharpness,
                timestampMs = timestampMs,
                detectedBounds = if (useFixedCenterRoi) null else activeBounds,
                frameAspect = logicalAspect,
                hasGridContrast = hasGridContrast,
                physicalTrack = finalPhysicalTrack,
            ),
            handMotion = handMotion,
            processingTimeMs = processingMs,
            customCalibrationActive = isCustomCalibrated,
        )
    }

    /**
     * Gentle auto-calibration pass using clean neutral white cells from a verified frame.
     */
    fun autoTuneWhiteBalance(snapshot: ObservedFaceSnapshot) {
        if (snapshot.stickers.size != 9 || !snapshot.cubePresent) return
        val whiteSticker = snapshot.stickers.firstOrNull {
            it.color == CubeColor.WHITE && it.confidence >= 0.78f && !it.isUncertain
        } ?: return
        val rgb = whiteSticker.sampledRgb
        val r = (rgb ushr 16) and 0xFF
        val g = (rgb ushr 8) and 0xFF
        val b = rgb and 0xFF
        calibrateFromWhiteSample(r, g, b)
    }

    fun reset() {
        handTracker.reset()
        cubeDetector.reset()
        physicalTracker.reset()
    }

    companion object {
        /** Half-width of the centered square 3x3 scan grid relative to the frame's short side. */
        const val ROI_HALF_OF_SHORT_SIDE = 0.28f
        const val ROI_FRACTION_OF_SHORT_SIDE = ROI_HALF_OF_SHORT_SIDE * 2f
    }

    private fun computeSaturation(r: Int, g: Int, b: Int): Float {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        return if (maxC <= 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
    }

    /** Tightened YCbCr skin heuristic that avoids misclassifying vivid red/orange cube stickers as hands. */
    private fun isLikelySkinPixel(r: Int, g: Int, b: Int): Boolean {
        if (r < 85 || g < 45 || b < 30 || r < g || g < b) return false
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val sat = if (maxC <= 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
        if (sat < 0.16f || sat > 0.56f) return false
        val cb = 128 - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128 + 0.5f * r - 0.418688f * g - 0.081312f * b
        return cb in 85f..125f && cr in 135f..168f
    }
}

/**
 * Rolling majority-vote temporal smoother over N consecutive sticker observations.
 * Prevents single noisy/glare frames from generating false cube-state transitions.
 */
class TemporalStickerSmoother(
    private val windowSize: Int = 4,
) {
    private val history = ArrayDeque<ObservedFaceSnapshot>()

    fun pushAndSmooth(obs: ObservedFaceSnapshot): ObservedFaceSnapshot {
        if (obs.stickers.size != 9) return obs
        history.addLast(obs)
        while (history.size > windowSize) {
            history.removeFirst()
        }
        val smoothed = ArrayList<ClassifiedSticker>(9)
        var confSum = 0f
        var stableVotes = 0

        for (cell in 0 until 9) {
            val counts = HashMap<CubeColor, Int>(6)
            var bestColor = obs.stickers[cell].color
            var bestCount = 0
            var bestConfSum = 0f
            for (h in history) {
                val s = h.stickers[cell]
                val nextCount = (counts[s.color] ?: 0) + 1
                counts[s.color] = nextCount
                if (nextCount > bestCount) {
                    bestCount = nextCount
                    bestColor = s.color
                }
            }
            for (h in history) {
                if (h.stickers[cell].color == bestColor) bestConfSum += h.stickers[cell].confidence
            }
            val consensusRatio = bestCount.toFloat() / history.size.toFloat()
            val avgConf = (bestConfSum / max(1, bestCount)) * (0.65f + 0.35f * consensusRatio)
            val isUncertain = avgConf < StickerColorClassifier.UNCERTAIN_THRESHOLD || consensusRatio < 0.5f
            if (consensusRatio >= 0.75f) stableVotes++
            confSum += avgConf
            smoothed.add(
                ClassifiedSticker(
                    color = bestColor,
                    confidence = avgConf.coerceIn(0f, 0.99f),
                    sampledRgb = obs.stickers[cell].sampledRgb,
                    isUncertain = isUncertain,
                ),
            )
        }

        val allPresent = history.count { it.cubePresent } >= (history.size + 1) / 2
        val meanBright = history.map { it.meanBrightness }.average().toFloat()
        val meanCX = history.map { it.centroidX }.average().toFloat()
        val meanCY = history.map { it.centroidY }.average().toFloat()

        return ObservedFaceSnapshot(
            stickers = smoothed,
            meanBrightness = meanBright,
            meanConfidence = (confSum / 9f).coerceIn(0f, 0.99f),
            centroidX = meanCX,
            centroidY = meanCY,
            cubePresent = allPresent,
            faceSharpness = (stableVotes / 9f).coerceIn(0f, 1f),
            timestampMs = obs.timestampMs,
        )
    }

    fun isTemporallyStable(): Boolean {
        if (history.size < min(2, windowSize)) return false
        val first = history.first().colors
        val last = history.last().colors
        if (first.size != 9 || last.size != 9) return false
        var matches = 0
        for (i in 0 until 9) if (first[i] == last[i]) matches++
        return matches >= 8
    }

    fun clear() {
        history.clear()
    }
}
