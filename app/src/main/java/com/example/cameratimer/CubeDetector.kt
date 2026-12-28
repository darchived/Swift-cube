package com.example.cameratimer

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Normalized upright (0..1) bounding box of the detected physical Rubik's Cube
 * inside the camera preview frame.
 */
data class DetectedCubeRegion(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val detectionScore: Float, // 0f..1f
    val isDetected: Boolean,
    val cellHits: Int = 0,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    val spanFraction: Float get() = max(width, height).coerceIn(0f, 1f)
}

/**
 * Pure-Kotlin, zero-allocation full-frame Rubik's Cube region detector.
 *
 * Scans a downsampled grid (default 18x12) of the entire camera frame for coherent
 * clusters of high-chroma sticker colors (Red/Orange/Yellow/Green/Blue) and crisp white
 * sticker contrast, while suppressing uniform walls and human skin-tone backgrounds.
 *
 * Outputs a temporally smoothed square-ish bounding box `(left, top, right, bottom)` in
 * normalized upright display coordinates so:
 * 1. The 3x3 sticker sampler tracks the physical cube anywhere in frame (not stuck at 0.5, 0.5).
 * 2. Distance changes scale the floating 3D AR cube naturally.
 * 3. Live AR tracking brackets follow the physical cube smoothly in camera/PIP mode.
 */
class CubeDetector(
    val gridCols: Int = 18,
    val gridRows: Int = 12,
    private val minScoreToDetect: Float = 0.24f,
    private val minClusterCells: Int = 4,
) {
    private val stickerScore = FloatArray(gridCols * gridRows)
    private val activeMask = BooleanArray(gridCols * gridRows)
    private val visited = BooleanArray(gridCols * gridRows)
    private val bfsQueue = IntArray(gridCols * gridRows)

    private var smoothedLeft: Float = 0.25f
    private var smoothedTop: Float = 0.22f
    private var smoothedRight: Float = 0.75f
    private var smoothedBottom: Float = 0.78f
    private var hasLock: Boolean = false
    private var missedFrames: Int = 0
    private var smoothedScore: Float = 0f

    fun reset() {
        hasLock = false
        missedFrames = 0
        smoothedScore = 0f
    }

    /**
     * Detects the physical cube cluster from pre-sampled RGB grids.
     *
     * @param rGrid, gGrid, bGrid Arrays of size `gridCols * gridRows` (0..255).
     * @param logicalAspect Upright frame width / height (e.g. ~1.78 on landscape 16:9).
     */
    fun detectFromRgbGrid(
        rGrid: IntArray,
        gGrid: IntArray,
        bGrid: IntArray,
        logicalAspect: Float = 16f / 9f,
    ): DetectedCubeRegion {
        val total = gridCols * gridRows
        if (rGrid.size < total || gGrid.size < total || bGrid.size < total) {
            return noDetection()
        }

        // 1) Score each cell for "looks like a Rubik's cube sticker" (vivid chroma or crisp high-contrast white).
        for (y in 0 until gridRows) {
            val rowOff = y * gridCols
            for (x in 0 until gridCols) {
                val idx = rowOff + x
                val r = rGrid[idx]
                val g = gGrid[idx]
                val b = bGrid[idx]
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = if (maxC <= 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f

                // Compute local contrast against 4-neighbors (cube sticker edges pop strongly vs blank walls).
                var neighborDelta = 0f
                var nCount = 0
                if (x > 0) {
                    neighborDelta += abs(r - rGrid[idx - 1]) + abs(g - gGrid[idx - 1]) + abs(b - bGrid[idx - 1])
                    nCount++
                }
                if (x + 1 < gridCols) {
                    neighborDelta += abs(r - rGrid[idx + 1]) + abs(g - gGrid[idx + 1]) + abs(b - bGrid[idx + 1])
                    nCount++
                }
                if (y > 0) {
                    neighborDelta += abs(r - rGrid[idx - gridCols]) + abs(g - gGrid[idx - gridCols]) + abs(b - bGrid[idx - gridCols])
                    nCount++
                }
                if (y + 1 < gridRows) {
                    neighborDelta += abs(r - rGrid[idx + gridCols]) + abs(g - gGrid[idx + gridCols]) + abs(b - bGrid[idx + gridCols])
                    nCount++
                }
                val edgeContrast = if (nCount > 0) (neighborDelta / (nCount * 765f)).coerceIn(0f, 1f) else 0f

                // Suppress low-saturation human skin-tone background cells while keeping vivid red/orange stickers!
                val isBackgroundSkin = sat < 0.50f && isWarmSkinTone(r, g, b) && edgeContrast < 0.14f

                val chromaScore = when {
                    maxC < 38 -> 0f // very dark plastic/shadows
                    isBackgroundSkin -> 0f
                    sat >= 0.40f && maxC >= 58 -> (0.58f + (sat - 0.40f) * 0.88f + edgeContrast * 0.5f).coerceIn(0f, 1f)
                    sat >= 0.28f && maxC >= 55 && edgeContrast >= 0.05f -> (0.44f + (sat - 0.28f) * 0.95f + edgeContrast * 1.1f).coerceIn(0f, 0.92f)
                    lum >= 0.62f && sat < 0.20f && edgeContrast >= 0.09f -> (0.40f + edgeContrast * 1.4f).coerceIn(0f, 0.9f)
                    else -> (sat * 0.45f + edgeContrast * 0.85f - 0.22f).coerceIn(0f, 0.65f)
                }

                stickerScore[idx] = chromaScore
                activeMask[idx] = chromaScore >= 0.40f
                visited[idx] = false
            }
        }

        // 2) Connected-component BFS over active cells to find the strongest cube-shaped cluster.
        var bestClusterWeight = 0f
        var bestMinX = 0
        var bestMaxX = 0
        var bestMinY = 0
        var bestMaxY = 0
        var bestCount = 0

        for (start in 0 until total) {
            if (!activeMask[start] || visited[start]) continue
            var head = 0
            var tail = 0
            bfsQueue[tail++] = start
            visited[start] = true

            var cMinX = start % gridCols
            var cMaxX = cMinX
            var cMinY = start / gridCols
            var cMaxY = cMinY
            var count = 0
            var weight = 0f
            var edgeSum = 0f

            while (head < tail) {
                val cur = bfsQueue[head++]
                val cx = cur % gridCols
                val cy = cur / gridCols
                count++
                weight += stickerScore[cur]
                if (cx < cMinX) cMinX = cx
                if (cx > cMaxX) cMaxX = cx
                if (cy < cMinY) cMinY = cy
                if (cy > cMaxY) cMaxY = cy
                // Mild center-prior bonus so background clutter along far corners doesn't beat the cube.
                val normDx = abs((cx + 0.5f) / gridCols - 0.5f)
                val normDy = abs((cy + 0.5f) / gridRows - 0.5f)
                edgeSum += (1f - (normDx + normDy) * 0.45f)

                for (dy in -1..1) {
                    val ny = cy + dy
                    if (ny !in 0 until gridRows) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = cx + dx
                        if (nx !in 0 until gridCols) continue
                        val nIdx = ny * gridCols + nx
                        if (activeMask[nIdx] && !visited[nIdx]) {
                            visited[nIdx] = true
                            bfsQueue[tail++] = nIdx
                        }
                    }
                }
            }

            if (count < minClusterCells) continue
            val wCells = (cMaxX - cMinX + 1)
            val hCells = (cMaxY - cMinY + 1)
            val normW = wCells.toFloat() / gridCols
            val normH = hCells.toFloat() / gridRows
            // Ignore clusters covering nearly the entire frame (e.g., colored wall/bedsheet)
            if (normW > 0.88f && normH > 0.88f) continue

            val physicalW = normW * logicalAspect
            val physicalH = normH
            val boxAspect = if (physicalH > 0f) physicalW / physicalH else 1f
            // Rubik's cube faces appear roughly square (even under steep tilt, aspect ~0.45..2.2).
            val aspectPenalty = when {
                boxAspect in 0.55f..1.85f -> 1.0f
                boxAspect in 0.35f..2.60f -> 0.72f
                else -> 0.35f
            }
            val fillDensity = count.toFloat() / (wCells * hCells).toFloat()
            val avgPrior = edgeSum / count
            val clusterScore = weight * aspectPenalty * (0.60f + 0.40f * fillDensity) * avgPrior

            if (clusterScore > bestClusterWeight) {
                bestClusterWeight = clusterScore
                bestMinX = cMinX
                bestMaxX = cMaxX
                bestMinY = cMinY
                bestMaxY = cMaxY
                bestCount = count
            }
        }

        if (bestCount < minClusterCells) {
            return handleMissedFrame()
        }

        val rawLeft = bestMinX.toFloat() / gridCols
        val rawTop = bestMinY.toFloat() / gridRows
        val rawRight = (bestMaxX + 1).toFloat() / gridCols
        val rawBottom = (bestMaxY + 1).toFloat() / gridRows

        // Normalize into a clean square box centered on the detected cube cluster using the logical short axis.
        val cx = (rawLeft + rawRight) * 0.5f
        val cy = (rawTop + rawBottom) * 0.5f
        val physSpan = max((rawRight - rawLeft) * logicalAspect, rawBottom - rawTop).coerceIn(0.24f, 0.80f)
        val halfX = ((physSpan / logicalAspect) * 0.5f).coerceIn(0.08f, 0.44f)
        val halfY = (physSpan * 0.5f).coerceIn(0.12f, 0.44f)
        val sqLeft = (cx - halfX).coerceIn(0.02f, 0.98f - halfX * 2f)
        val sqTop = (cy - halfY).coerceIn(0.02f, 0.98f - halfY * 2f)
        val sqRight = (sqLeft + halfX * 2f).coerceIn(0.04f, 0.98f)
        val sqBottom = (sqTop + halfY * 2f).coerceIn(0.04f, 0.98f)

        val conf = (bestClusterWeight / 8.5f).coerceIn(0f, 0.98f)
        if (conf < minScoreToDetect) {
            return handleMissedFrame()
        }

        missedFrames = 0
        if (!hasLock) {
            smoothedLeft = sqLeft
            smoothedTop = sqTop
            smoothedRight = sqRight
            smoothedBottom = sqBottom
            smoothedScore = conf
            hasLock = true
        } else {
            val alpha = 0.42f
            smoothedLeft += (sqLeft - smoothedLeft) * alpha
            smoothedTop += (sqTop - smoothedTop) * alpha
            smoothedRight += (sqRight - smoothedRight) * alpha
            smoothedBottom += (sqBottom - smoothedBottom) * alpha
            smoothedScore = smoothedScore * 0.58f + conf * 0.42f
        }

        return DetectedCubeRegion(
            left = smoothedLeft,
            top = smoothedTop,
            right = smoothedRight,
            bottom = smoothedBottom,
            detectionScore = smoothedScore.coerceIn(0f, 1f),
            isDetected = true,
            cellHits = bestCount,
        )
    }

    private fun handleMissedFrame(): DetectedCubeRegion {
        missedFrames++
        smoothedScore *= 0.65f
        if (missedFrames >= 5 || !hasLock) {
            hasLock = false
            return noDetection()
        }
        return DetectedCubeRegion(
            left = smoothedLeft,
            top = smoothedTop,
            right = smoothedRight,
            bottom = smoothedBottom,
            detectionScore = smoothedScore.coerceIn(0f, 1f),
            isDetected = true,
            cellHits = 0,
        )
    }

    private fun noDetection(): DetectedCubeRegion = DetectedCubeRegion(
        left = 0.25f,
        top = 0.22f,
        right = 0.75f,
        bottom = 0.78f,
        detectionScore = 0f,
        isDetected = false,
        cellHits = 0,
    )

    private fun isWarmSkinTone(r: Int, g: Int, b: Int): Boolean {
        if (r < 85 || g < 45 || b < 30) return false
        if (r < g || g < b) return false
        val cb = 128 - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128 + 0.5f * r - 0.418688f * g - 0.081312f * b
        return cb in 85f..125f && cr in 135f..168f
    }
}
