package com.example.playground

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cached static 3D geometry mesh for an N×N cube with a given sticker spacing gap.
 * Allocated once per (cubeSize, gap) pair instead of rebuilding hundreds of Vec3s every frame.
 *
 * Face layout matches [CubeFace.entries] order: U(0), R(1), F(2), D(3), L(4), B(5).
 */
internal class CubeMeshTemplate(
    val cubeSize: Int,
    val gap: Float,
) {
    // 6 faces * n * n * 2 (body quad + sticker quad), plus up to 8 dynamic cut-plane quads
    val staticQuadCount: Int = 12 * cubeSize * cubeSize
    val maxQuadCount: Int = staticQuadCount + 8

    // Face-level unit normals for fast batch culling during static/orbit frames
    val faceNormalX = FloatArray(6)
    val faceNormalY = FloatArray(6)
    val faceNormalZ = FloatArray(6)

    // Per-static-quad immutable attributes
    val nx = FloatArray(staticQuadCount)
    val ny = FloatArray(staticQuadCount)
    val nz = FloatArray(staticQuadCount)

    val p0x = FloatArray(staticQuadCount)
    val p0y = FloatArray(staticQuadCount)
    val p0z = FloatArray(staticQuadCount)
    val p1x = FloatArray(staticQuadCount)
    val p1y = FloatArray(staticQuadCount)
    val p1z = FloatArray(staticQuadCount)
    val p2x = FloatArray(staticQuadCount)
    val p2y = FloatArray(staticQuadCount)
    val p2z = FloatArray(staticQuadCount)
    val p3x = FloatArray(staticQuadCount)
    val p3y = FloatArray(staticQuadCount)
    val p3z = FloatArray(staticQuadCount)

    val isSticker = BooleanArray(staticQuadCount)
    val faceIndex = IntArray(staticQuadCount)
    val row = IntArray(staticQuadCount)
    val col = IntArray(staticQuadCount)

    // Cubie grid coordinates (0..n-1) for fast move-slice membership checks
    val cubieX = IntArray(staticQuadCount)
    val cubieY = IntArray(staticQuadCount)
    val cubieZ = IntArray(staticQuadCount)

    // Local 3D sticker tangent vectors (row = +row dir, col = +col dir)
    val rowDirX = FloatArray(staticQuadCount)
    val rowDirY = FloatArray(staticQuadCount)
    val rowDirZ = FloatArray(staticQuadCount)
    val colDirX = FloatArray(staticQuadCount)
    val colDirY = FloatArray(staticQuadCount)
    val colDirZ = FloatArray(staticQuadCount)

    // Index ranges per face for batch culling
    val faceQuadStart = IntArray(6)
    val faceQuadEnd = IntArray(6)

    init {
        faceNormalX[CubeFace.U.index] = 0f; faceNormalY[CubeFace.U.index] = 1f; faceNormalZ[CubeFace.U.index] = 0f
        faceNormalX[CubeFace.R.index] = 1f; faceNormalY[CubeFace.R.index] = 0f; faceNormalZ[CubeFace.R.index] = 0f
        faceNormalX[CubeFace.F.index] = 0f; faceNormalY[CubeFace.F.index] = 0f; faceNormalZ[CubeFace.F.index] = 1f
        faceNormalX[CubeFace.D.index] = 0f; faceNormalY[CubeFace.D.index] = -1f; faceNormalZ[CubeFace.D.index] = 0f
        faceNormalX[CubeFace.L.index] = -1f; faceNormalY[CubeFace.L.index] = 0f; faceNormalZ[CubeFace.L.index] = 0f
        faceNormalX[CubeFace.B.index] = 0f; faceNormalY[CubeFace.B.index] = 0f; faceNormalZ[CubeFace.B.index] = -1f

        val n = cubeSize
        val step = 2f / n
        var q = 0

        fun writeQuad(
            fIdx: Int, r: Int, c: Int, sticker: Boolean,
            cx: Int, cy: Int, cz: Int,
            fnx: Float, fny: Float, fnz: Float,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            rdx: Float, rdy: Float, rdz: Float,
            cdx: Float, cdy: Float, cdz: Float,
        ) {
            faceIndex[q] = fIdx
            row[q] = r
            col[q] = c
            isSticker[q] = sticker
            cubieX[q] = cx
            cubieY[q] = cy
            cubieZ[q] = cz
            nx[q] = fnx; ny[q] = fny; nz[q] = fnz
            p0x[q] = x0; p0y[q] = y0; p0z[q] = z0
            p1x[q] = x1; p1y[q] = y1; p1z[q] = z1
            p2x[q] = x2; p2y[q] = y2; p2z[q] = z2
            p3x[q] = x3; p3y[q] = y3; p3z[q] = z3
            rowDirX[q] = rdx; rowDirY[q] = rdy; rowDirZ[q] = rdz
            colDirX[q] = cdx; colDirY[q] = cdy; colDirZ[q] = cdz
            q++
        }

        // Order by face so non-animated frames can backface-cull an entire face with 1 dot product
        for (face in CubeFace.entries) {
            val fIdx = face.index
            faceQuadStart[fIdx] = q
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val u0 = -1f + c * step
                    val u1 = -1f + (c + 1) * step
                    val v0 = 1f - r * step
                    val v1 = 1f - (r + 1) * step
                    val su0 = u0 + gap
                    val su1 = u1 - gap
                    val sv0 = v0 - gap
                    val sv1 = v1 + gap

                    when (face) {
                        CubeFace.F -> {
                            val cx = c; val cy = n - 1 - r; val cz = n - 1
                            writeQuad(
                                fIdx, r, c, false, cx, cy, cz, 0f, 0f, 1f,
                                u0, v0, 0.996f, u1, v0, 0.996f, u1, v1, 0.996f, u0, v1, 0.996f,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            writeQuad(
                                fIdx, r, c, true, cx, cy, cz, 0f, 0f, 1f,
                                su0, sv0, 1.002f, su1, sv0, 1.002f, su1, sv1, 1.002f, su0, sv1, 1.002f,
                                0f, -1f, 0f, 1f, 0f, 0f,
                            )
                        }
                        CubeFace.B -> {
                            val cx = n - 1 - c; val cy = n - 1 - r; val cz = 0
                            writeQuad(
                                fIdx, r, c, false, cx, cy, cz, 0f, 0f, -1f,
                                -u0, v0, -0.996f, -u1, v0, -0.996f, -u1, v1, -0.996f, -u0, v1, -0.996f,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            writeQuad(
                                fIdx, r, c, true, cx, cy, cz, 0f, 0f, -1f,
                                -su0, sv0, -1.002f, -su1, sv0, -1.002f, -su1, sv1, -1.002f, -su0, sv1, -1.002f,
                                0f, -1f, 0f, -1f, 0f, 0f,
                            )
                        }
                        CubeFace.U -> {
                            val cx = c; val cy = n - 1; val cz = r
                            val uz0 = -1f + r * step
                            val uz1 = -1f + (r + 1) * step
                            val suz0 = uz0 + gap
                            val suz1 = uz1 - gap
                            writeQuad(
                                fIdx, r, c, false, cx, cy, cz, 0f, 1f, 0f,
                                u0, 0.996f, uz0, u1, 0.996f, uz0, u1, 0.996f, uz1, u0, 0.996f, uz1,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            writeQuad(
                                fIdx, r, c, true, cx, cy, cz, 0f, 1f, 0f,
                                su0, 1.002f, suz0, su1, 1.002f, suz0, su1, 1.002f, suz1, su0, 1.002f, suz1,
                                0f, 0f, 1f, 1f, 0f, 0f,
                            )
                        }
                        CubeFace.D -> {
                            val cx = c; val cy = 0; val cz = n - 1 - r
                            val dz0 = 1f - r * step
                            val dz1 = 1f - (r + 1) * step
                            val sdz0 = dz0 - gap
                            val sdz1 = dz1 + gap
                            writeQuad(
                                fIdx, r, c, false, cx, cy, cz, 0f, -1f, 0f,
                                u0, -0.996f, dz0, u1, -0.996f, dz0, u1, -0.996f, dz1, u0, -0.996f, dz1,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            writeQuad(
                                fIdx, r, c, true, cx, cy, cz, 0f, -1f, 0f,
                                su0, -1.002f, sdz0, su1, -1.002f, sdz0, su1, -1.002f, sdz1, su0, -1.002f, sdz1,
                                0f, 0f, -1f, 1f, 0f, 0f,
                            )
                        }
                        CubeFace.R -> {
                            val cx = n - 1; val cy = n - 1 - r; val cz = n - 1 - c
                            val rz0 = 1f - c * step
                            val rz1 = 1f - (c + 1) * step
                            val srz0 = rz0 - gap
                            val srz1 = rz1 + gap
                            writeQuad(
                                fIdx, r, c, false, cx, cy, cz, 1f, 0f, 0f,
                                0.996f, v0, rz0, 0.996f, v0, rz1, 0.996f, v1, rz1, 0.996f, v1, rz0,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            writeQuad(
                                fIdx, r, c, true, cx, cy, cz, 1f, 0f, 0f,
                                1.002f, sv0, srz0, 1.002f, sv0, srz1, 1.002f, sv1, srz1, 1.002f, sv1, srz0,
                                0f, -1f, 0f, 0f, 0f, -1f,
                            )
                        }
                        CubeFace.L -> {
                            val cx = 0; val cy = n - 1 - r; val cz = c
                            val lz0 = -1f + c * step
                            val lz1 = -1f + (c + 1) * step
                            val slz0 = lz0 + gap
                            val slz1 = lz1 - gap
                            writeQuad(
                                fIdx, r, c, false, cx, cy, cz, -1f, 0f, 0f,
                                -0.996f, v0, lz0, -0.996f, v0, lz1, -0.996f, v1, lz1, -0.996f, v1, lz0,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            writeQuad(
                                fIdx, r, c, true, cx, cy, cz, -1f, 0f, 0f,
                                -1.002f, sv0, slz0, -1.002f, sv0, slz1, -1.002f, sv1, slz1, -1.002f, sv1, slz0,
                                0f, -1f, 0f, 0f, 0f, 1f,
                            )
                        }
                    }
                }
            }
            faceQuadEnd[fIdx] = q
        }
    }
}

/**
 * Pre-resolved colors & lighting constants for a [CubeAppearanceConfig] so per-frame draw loops
 * perform zero hex-to-Color conversions or light-vector normalizations.
 */
internal class CubeAppearanceCache(
    val appearance: CubeAppearanceConfig,
) {
    val stickerColors: Array<Color> = Array(CubeColor.entries.size) { idx ->
        Color(appearance.colorFor(CubeColor.entries[idx]).toInt())
    }
    val bodyColor: Color = Color(appearance.bodyColorHex.toInt())
    val capColor: Color = Color(
        red = (bodyColor.red * 0.85f).coerceIn(0f, 1f),
        green = (bodyColor.green * 0.85f).coerceIn(0f, 1f),
        blue = (bodyColor.blue * 0.85f).coerceIn(0f, 1f),
    )
    val hasBorder: Boolean = appearance.effectiveBorderWidth() > 0f
    val borderColor: Color = Color(appearance.borderColorHex.toInt())
    val cornerFraction: Float = appearance.effectiveStickerRounding()
    val lightingEnabled: Boolean =
        appearance.lightingPreset != CubeLightingPreset.FLAT && appearance.lightingIntensity > 0.01f
    val shadeStrength: Float = when (appearance.lightingPreset) {
        CubeLightingPreset.HIGH_CONTRAST -> 0.42f * appearance.lightingIntensity
        CubeLightingPreset.SOFT -> 0.18f * appearance.lightingIntensity
        else -> 0.28f * appearance.lightingIntensity
    }
    val keyX: Float
    val keyY: Float
    val keyZ: Float

    init {
        val rawX: Float
        val rawY: Float
        val rawZ: Float
        when (appearance.lightingPreset) {
            CubeLightingPreset.HIGH_CONTRAST -> { rawX = 0.45f; rawY = 0.72f; rawZ = 0.53f }
            CubeLightingPreset.SOFT -> { rawX = -0.35f; rawY = 0.55f; rawZ = 0.75f }
            else -> { rawX = 0.32f; rawY = 0.58f; rawZ = 0.75f }
        }
        val len = sqrt(rawX * rawX + rawY * rawY + rawZ * rawZ)
        keyX = rawX / len
        keyY = rawY / len
        keyZ = rawZ / len
    }

    fun faceBrightness(rnx: Float, rny: Float, rnz: Float): Float {
        if (!lightingEnabled) return 1f
        val ndl = (rnx * keyX + rny * keyY + rnz * keyZ).coerceIn(0f, 1f)
        val effStrength = shadeStrength * 0.72f
        return (1f - effStrength) + effStrength * (0.42f + 0.58f * ndl)
    }

    fun litColorPacked(base: Color, brightness: Float): Long {
        if (!lightingEnabled || brightness >= 0.9999f) return base.value.toLong()
        val argb = (base.value.toLong() ushr 32).toInt()
        val a = (argb ushr 24) and 0xFF
        val baseR = (argb ushr 16) and 0xFF
        val baseG = (argb ushr 8) and 0xFF
        val baseB = argb and 0xFF
        // Preserve vivid yellow/light luminance so shaded oblique faces never turn muddy olive
        val effectiveBrightness = if (baseR >= 195 && baseG >= 180 && baseB <= 85) {
            (0.90f + 0.10f * ((brightness - 0.65f) / 0.35f).coerceIn(0f, 1f)).coerceIn(brightness, 1f)
        } else {
            brightness
        }
        val r = (baseR * effectiveBrightness + 0.5f).toInt().coerceIn(0, 255)
        val g = (baseG * effectiveBrightness + 0.5f).toInt().coerceIn(0, 255)
        val b = (baseB * effectiveBrightness + 0.5f).toInt().coerceIn(0, 255)
        val packedArgb = (a shl 24) or (r shl 16) or (g shl 8) or b
        return (packedArgb.toLong() and 0xFFFFFFFFL) shl 32
    }

    fun litColorPacked(base: Color, rnx: Float, rny: Float, rnz: Float): Long {
        if (!lightingEnabled) return base.value.toLong()
        return litColorPacked(base, faceBrightness(rnx, rny, rnz))
    }
}

/**
 * Pooled mutable hit entry reused across frames so touch hit-testing allocates 0 objects per frame.
 */
internal class PooledStickerHit {
    var face: CubeFace = CubeFace.F
    var row: Int = 0
    var col: Int = 0
    var x0: Float = 0f; var y0: Float = 0f
    var x1: Float = 0f; var y1: Float = 0f
    var x2: Float = 0f; var y2: Float = 0f
    var x3: Float = 0f; var y3: Float = 0f
    var rowAxisX: Float = 0f
    var rowAxisY: Float = 0f
    var colAxisX: Float = 0f
    var colAxisY: Float = 0f
    var depth: Float = 0f

    fun containsPoint(px: Float, py: Float): Boolean {
        var hasPos = false
        var hasNeg = false
        val c0 = (x1 - x0) * (py - y0) - (y1 - y0) * (px - x0)
        if (c0 > 0.5f) hasPos = true else if (c0 < -0.5f) hasNeg = true
        val c1 = (x2 - x1) * (py - y1) - (y2 - y1) * (px - x1)
        if (c1 > 0.5f) hasPos = true else if (c1 < -0.5f) hasNeg = true
        if (hasPos && hasNeg) return false
        val c2 = (x3 - x2) * (py - y2) - (y3 - y2) * (px - x2)
        if (c2 > 0.5f) hasPos = true else if (c2 < -0.5f) hasNeg = true
        if (hasPos && hasNeg) return false
        val c3 = (x0 - x3) * (py - y3) - (y0 - y3) * (px - x3)
        if (c3 > 0.5f) hasPos = true else if (c3 < -0.5f) hasNeg = true
        return !(hasPos && hasNeg)
    }
}

/**
 * Preallocated primitive frame buffer (capacity sufficient for up to 7×7 = 596 quads).
 * Eliminates all per-frame `Vec3`, `RenderQuad`, `List<Offset>`, and `sortBy` allocations.
 */
internal class CubeRenderFrameBuffer(
    private val maxQuads: Int = 12 * 7 * 7 + 8,
    private val maxHits: Int = 6 * 7 * 7,
) {
    val sx0 = FloatArray(maxQuads)
    val sy0 = FloatArray(maxQuads)
    val sx1 = FloatArray(maxQuads)
    val sy1 = FloatArray(maxQuads)
    val sx2 = FloatArray(maxQuads)
    val sy2 = FloatArray(maxQuads)
    val sx3 = FloatArray(maxQuads)
    val sy3 = FloatArray(maxQuads)
    val depth = FloatArray(maxQuads)
    val isSticker = BooleanArray(maxQuads)
    val quadFaceIdx = IntArray(maxQuads)
    val quadRow = IntArray(maxQuads)
    val quadCol = IntArray(maxQuads)
    val litColorPacked = LongArray(maxQuads)
    val tempFaceLitColors = LongArray(CubeColor.entries.size)
    val hitRowDx = FloatArray(maxQuads)
    val hitRowDy = FloatArray(maxQuads)
    val hitColDx = FloatArray(maxQuads)
    val hitColDy = FloatArray(maxQuads)
    val visibleIndices = IntArray(maxQuads)
    var visibleCount: Int = 0

    // Preallocated sticker hit pool (accessed strictly on main thread during down-event / draw)
    val hits = Array(maxHits) { PooledStickerHit() }
    var hitCount: Int = 0

    val path = Path()

    // Cached Stroke & Shadow objects to avoid per-frame allocations
    private var lastBorderPx = -1f
    var borderStroke: Stroke? = null
        private set
    private var lastDensityScale = -1f
    var highlightOuterStroke: Stroke? = null
        private set
    var highlightInnerStroke: Stroke? = null
        private set

    private var lastShadowCx = Float.NaN
    private var lastShadowCy = Float.NaN
    private var lastShadowRadius = Float.NaN
    var shadowBrush: Brush? = null
        private set

    fun ensureStrokes(borderPx: Float, highlightOuterPx: Float, highlightInnerPx: Float) {
        if (borderPx != lastBorderPx) {
            lastBorderPx = borderPx
            borderStroke = if (borderPx > 0f) Stroke(width = borderPx, join = StrokeJoin.Round) else null
        }
        if (highlightOuterPx != lastDensityScale) {
            lastDensityScale = highlightOuterPx
            highlightOuterStroke = Stroke(width = highlightOuterPx, join = StrokeJoin.Round)
            highlightInnerStroke = Stroke(width = highlightInnerPx, join = StrokeJoin.Round)
        }
    }

    fun ensureShadowBrush(cx: Float, centerY: Float, radius: Float): Brush {
        if (cx != lastShadowCx || centerY != lastShadowCy || radius != lastShadowRadius || shadowBrush == null) {
            lastShadowCx = cx
            lastShadowCy = centerY
            lastShadowRadius = radius
            shadowBrush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, centerY),
                radius = radius.coerceAtLeast(1f),
            )
        }
        return shadowBrush!!
    }

    private var fCosY = 1f
    private var fSinY = 0f
    private var fCosP = 1f
    private var fSinP = 0f
    private var fHasActiveTurn = false
    private var fCosA = 1f
    private var fSinA = 0f
    private var fWorldAxis = 'Y'
    private var fCx = 0f
    private var fCy = 0f
    private var fBaseScale = 1f
    private var fRecordHits = true
    private var fOutSlot = 0
    private var fVis = 0
    private var fAppCache: CubeAppearanceCache? = null

    private fun appendTransformedQuad(
        qFaceIdx: Int,
        qRow: Int,
        qCol: Int,
        qIsSticker: Boolean,
        rawColor: Color,
        moving: Boolean,
        lnx: Float, lny: Float, lnz: Float,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        rdx: Float, rdy: Float, rdz: Float,
        cdx: Float, cdy: Float, cdz: Float,
    ) {
        val cosY = fCosY; val sinY = fSinY
        val cosP = fCosP; val sinP = fSinP
        val hasActiveTurn = fHasActiveTurn
        val cosA = fCosA; val sinA = fSinA
        val worldAxis = fWorldAxis
        val cx = fCx; val cy = fCy
        val baseScale = fBaseScale
        val cameraDist = 5.6f

        // Rotate normal (slice then camera)
        var tnx = lnx; var tny = lny; var tnz = lnz
        if (moving && hasActiveTurn) {
            when (worldAxis) {
                'X' -> { val ny = tny * cosA - tnz * sinA; val nz = tny * sinA + tnz * cosA; tny = ny; tnz = nz }
                'Y' -> { val nx = tnx * cosA + tnz * sinA; val nz = -tnx * sinA + tnz * cosA; tnx = nx; tnz = nz }
                'Z' -> { val nx = tnx * cosA - tny * sinA; val ny = tnx * sinA + tny * cosA; tnx = nx; tny = ny }
            }
        }
        val cnx1 = tnx * cosY + tnz * sinY
        val cnz1 = -tnx * sinY + tnz * cosY
        val cny2 = tny * cosP - cnz1 * sinP
        val cnz2 = tny * sinP + cnz1 * cosP
        if (cnz2 <= 0f) return

        // Transform & project all 4 vertices inline (no Vec3 or Offset allocations!)
        var vx0 = x0; var vy0 = y0; var vz0 = z0
        var vx1 = x1; var vy1 = y1; var vz1 = z1
        var vx2 = x2; var vy2 = y2; var vz2 = z2
        var vx3 = x3; var vy3 = y3; var vz3 = z3
        if (moving && hasActiveTurn) {
            when (worldAxis) {
                'X' -> {
                    val ny0 = vy0 * cosA - vz0 * sinA; val nz0 = vy0 * sinA + vz0 * cosA; vy0 = ny0; vz0 = nz0
                    val ny1 = vy1 * cosA - vz1 * sinA; val nz1 = vy1 * sinA + vz1 * cosA; vy1 = ny1; vz1 = nz1
                    val ny2 = vy2 * cosA - vz2 * sinA; val nz2 = vy2 * sinA + vz2 * cosA; vy2 = ny2; vz2 = nz2
                    val ny3 = vy3 * cosA - vz3 * sinA; val nz3 = vy3 * sinA + vz3 * cosA; vy3 = ny3; vz3 = nz3
                }
                'Y' -> {
                    val nx0 = vx0 * cosA + vz0 * sinA; val nz0 = -vx0 * sinA + vz0 * cosA; vx0 = nx0; vz0 = nz0
                    val nx1 = vx1 * cosA + vz1 * sinA; val nz1 = -vx1 * sinA + vz1 * cosA; vx1 = nx1; vz1 = nz1
                    val nx2 = vx2 * cosA + vz2 * sinA; val nz2 = -vx2 * sinA + vz2 * cosA; vx2 = nx2; vz2 = nz2
                    val nx3 = vx3 * cosA + vz3 * sinA; val nz3 = -vx3 * sinA + vz3 * cosA; vx3 = nx3; vz3 = nz3
                }
                'Z' -> {
                    val nx0 = vx0 * cosA - vy0 * sinA; val ny0 = vx0 * sinA + vy0 * cosA; vx0 = nx0; vy0 = ny0
                    val nx1 = vx1 * cosA - vy1 * sinA; val ny1 = vx1 * sinA + vy1 * cosA; vx1 = nx1; vy1 = ny1
                    val nx2 = vx2 * cosA - vy2 * sinA; val ny2 = vx2 * sinA + vy2 * cosA; vx2 = nx2; vy2 = ny2
                    val nx3 = vx3 * cosA - vy3 * sinA; val ny3 = vx3 * sinA + vy3 * cosA; vx3 = nx3; vy3 = ny3
                }
            }
        }

        // Camera rotation + perspective projection
        val r0x = vx0 * cosY + vz0 * sinY; val r0z1 = -vx0 * sinY + vz0 * cosY
        val r0y = vy0 * cosP - r0z1 * sinP; val r0z = vy0 * sinP + r0z1 * cosP
        val f0 = cameraDist / (cameraDist - r0z).coerceAtLeast(0.8f)

        val r1x = vx1 * cosY + vz1 * sinY; val r1z1 = -vx1 * sinY + vz1 * cosY
        val r1y = vy1 * cosP - r1z1 * sinP; val r1z = vy1 * sinP + r1z1 * cosP
        val f1 = cameraDist / (cameraDist - r1z).coerceAtLeast(0.8f)

        val r2x = vx2 * cosY + vz2 * sinY; val r2z1 = -vx2 * sinY + vz2 * cosY
        val r2y = vy2 * cosP - r2z1 * sinP; val r2z = vy2 * sinP + r2z1 * cosP
        val f2 = cameraDist / (cameraDist - r2z).coerceAtLeast(0.8f)

        val r3x = vx3 * cosY + vz3 * sinY; val r3z1 = -vx3 * sinY + vz3 * cosY
        val r3y = vy3 * cosP - r3z1 * sinP; val r3z = vy3 * sinP + r3z1 * cosP
        val f3 = cameraDist / (cameraDist - r3z).coerceAtLeast(0.8f)

        val slot = fOutSlot++
        sx0[slot] = cx + r0x * baseScale * f0; sy0[slot] = cy - r0y * baseScale * f0
        sx1[slot] = cx + r1x * baseScale * f1; sy1[slot] = cy - r1y * baseScale * f1
        sx2[slot] = cx + r2x * baseScale * f2; sy2[slot] = cy - r2y * baseScale * f2
        sx3[slot] = cx + r3x * baseScale * f3; sy3[slot] = cy - r3y * baseScale * f3

        depth[slot] = (r0z + r1z + r2z + r3z) * 0.25f
        isSticker[slot] = qIsSticker
        quadFaceIdx[slot] = qFaceIdx
        quadRow[slot] = qRow
        quadCol[slot] = qCol
        litColorPacked[slot] = fAppCache!!.litColorPacked(rawColor, cnx1, cny2, cnz2)

        if (qIsSticker && fRecordHits) {
            var trdx = rdx; var trdy = rdy; var trdz = rdz
            var tcdx = cdx; var tcdy = cdy; var tcdz = cdz
            if (moving && hasActiveTurn) {
                when (worldAxis) {
                    'X' -> {
                        val ny1 = trdy * cosA - trdz * sinA; val nz1 = trdy * sinA + trdz * cosA; trdy = ny1; trdz = nz1
                        val ny2 = tcdy * cosA - tcdz * sinA; val nz2 = tcdy * sinA + tcdz * cosA; tcdy = ny2; tcdz = nz2
                    }
                    'Y' -> {
                        val nx1 = trdx * cosA + trdz * sinA; val nz1 = -trdx * sinA + trdz * cosA; trdx = nx1; trdz = nz1
                        val nx2 = tcdx * cosA + tcdz * sinA; val nz2 = -tcdx * sinA + tcdz * cosA; tcdx = nx2; tcdz = nz2
                    }
                    'Z' -> {
                        val nx1 = trdx * cosA - trdy * sinA; val ny1 = trdx * sinA + trdy * cosA; trdx = nx1; trdy = ny1
                        val nx2 = tcdx * cosA - tcdy * sinA; val ny2 = tcdx * sinA + tcdy * cosA; tcdx = nx2; tcdy = ny2
                    }
                }
            }
            val rCamX = trdx * cosY + trdz * sinY
            val rCamZ1 = -trdx * sinY + trdz * cosY
            val rCamY = trdy * cosP - rCamZ1 * sinP

            val cCamX = tcdx * cosY + tcdz * sinY
            val cCamZ1 = -tcdx * sinY + tcdz * cosY
            val cCamY = tcdy * cosP - cCamZ1 * sinP

            hitRowDx[slot] = rCamX
            hitRowDy[slot] = -rCamY
            hitColDx[slot] = cCamX
            hitColDy[slot] = -cCamY
        }

        visibleIndices[fVis++] = slot
    }

    fun populateFrame(
        mesh: CubeMeshTemplate,
        cubeState: CubeState,
        appearanceCache: CubeAppearanceCache,
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        animMove: ParsedCubeMove?,
        animProgress: Float,
        recordHits: Boolean,
        stickerVisibleMask: BooleanArray? = null,
    ) {
        val n = cubeState.size
        val perFace = n * n
        val maskedBlackColor = Color(CubeFocusMask.MASKED_BLACK_COLOR_ARGB)
        val radYaw = Math.toRadians(yawDeg.toDouble()).toFloat()
        val radPitch = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val cosY = cos(radYaw)
        val sinY = sin(radYaw)
        val cosP = cos(radPitch)
        val sinP = sin(radPitch)

        val hasActiveTurn = animMove != null && animProgress > 0.001f && animProgress < 0.999f
        val animAngleRad = if (hasActiveTurn) {
            Math.toRadians((animMove!!.animationAngleDegrees() * animProgress).toDouble()).toFloat()
        } else {
            0f
        }
        val cosA = if (hasActiveTurn) cos(animAngleRad) else 1f
        val sinA = if (hasActiveTurn) sin(animAngleRad) else 0f
        val worldAxis = animMove?.worldAxisChar ?: 'Y'

        val cx = viewportWidth * 0.5f
        val cy = viewportHeight * 0.5f
        val baseScale = minOf(viewportWidth, viewportHeight) * 0.255f * zoom.coerceIn(0.65f, 1.65f)
        val cameraDist = 5.6f

        fCosY = cosY; fSinY = sinY
        fCosP = cosP; fSinP = sinP
        fHasActiveTurn = hasActiveTurn
        fCosA = cosA; fSinA = sinA
        fWorldAxis = worldAxis
        fCx = cx; fCy = cy
        fBaseScale = baseScale
        fRecordHits = recordHits
        fAppCache = appearanceCache
        fVis = 0
        fOutSlot = 0

        // Static / Animated facelets (with face-level early culling & pre-lit palette when stationary!)
        val faces = CubeFace.entries
        val mNx = mesh.nx; val mNy = mesh.ny; val mNz = mesh.nz
        val mP0x = mesh.p0x; val mP0y = mesh.p0y; val mP0z = mesh.p0z
        val mP1x = mesh.p1x; val mP1y = mesh.p1y; val mP1z = mesh.p1z
        val mP2x = mesh.p2x; val mP2y = mesh.p2y; val mP2z = mesh.p2z
        val mP3x = mesh.p3x; val mP3y = mesh.p3y; val mP3z = mesh.p3z
        val mIsSticker = mesh.isSticker
        val mRow = mesh.row
        val mCol = mesh.col
        val mRdx = mesh.rowDirX; val mRdy = mesh.rowDirY; val mRdz = mesh.rowDirZ
        val mCdx = mesh.colDirX; val mCdy = mesh.colDirY; val mCdz = mesh.colDirZ
        val stickerPalette = appearanceCache.stickerColors

        for (fIdx in 0 until 6) {
            val face = faces[fIdx]
            val startQ = mesh.faceQuadStart[fIdx]
            val endQ = mesh.faceQuadEnd[fIdx]
            if (!hasActiveTurn) {
                val fnx = mesh.faceNormalX[fIdx]
                val fny = mesh.faceNormalY[fIdx]
                val fnz = mesh.faceNormalZ[fIdx]
                val cnx1 = fnx * cosY + fnz * sinY
                val z1 = -fnx * sinY + fnz * cosY
                val cny2 = fny * cosP - z1 * sinP
                val camZ = fny * sinP + z1 * cosP
                if (camZ <= 0f) continue

                // Precompute lighting + hit basis ONCE per visible stationary face!
                val bright = appearanceCache.faceBrightness(cnx1, cny2, camZ)
                val litBody = appearanceCache.litColorPacked(appearanceCache.bodyColor, bright)
                val litMaskedBlack = appearanceCache.litColorPacked(maskedBlackColor, bright)
                for (ci in stickerPalette.indices) {
                    tempFaceLitColors[ci] = appearanceCache.litColorPacked(stickerPalette[ci], bright)
                }

                // Stationary face hit axes are identical for every sticker on this face
                var fRdx = 0f; var fRdy = 0f; var fCdx = 0f; var fCdy = 0f
                if (recordHits && startQ + 1 < endQ) {
                    val sq = startQ + 1
                    val trdx = mRdx[sq]; val trdy = mRdy[sq]; val trdz = mRdz[sq]
                    val tcdx = mCdx[sq]; val tcdy = mCdy[sq]; val tcdz = mCdz[sq]
                    val rCamZ1 = -trdx * sinY + trdz * cosY
                    fRdx = trdx * cosY + trdz * sinY
                    fRdy = -(trdy * cosP - rCamZ1 * sinP)
                    val cCamZ1 = -tcdx * sinY + tcdz * cosY
                    fCdx = tcdx * cosY + tcdz * sinY
                    fCdy = -(tcdy * cosP - cCamZ1 * sinP)
                }

                for (q in startQ until endQ) {
                    val vx0 = mP0x[q]; val vy0 = mP0y[q]; val vz0 = mP0z[q]
                    val vx1 = mP1x[q]; val vy1 = mP1y[q]; val vz1 = mP1z[q]
                    val vx2 = mP2x[q]; val vy2 = mP2y[q]; val vz2 = mP2z[q]
                    val vx3 = mP3x[q]; val vy3 = mP3y[q]; val vz3 = mP3z[q]

                    val r0x = vx0 * cosY + vz0 * sinY; val r0z1 = -vx0 * sinY + vz0 * cosY
                    val r0y = vy0 * cosP - r0z1 * sinP; val r0z = vy0 * sinP + r0z1 * cosP
                    val f0 = cameraDist / (cameraDist - r0z).coerceAtLeast(0.8f)

                    val r1x = vx1 * cosY + vz1 * sinY; val r1z1 = -vx1 * sinY + vz1 * cosY
                    val r1y = vy1 * cosP - r1z1 * sinP; val r1z = vy1 * sinP + r1z1 * cosP
                    val f1 = cameraDist / (cameraDist - r1z).coerceAtLeast(0.8f)

                    val r2x = vx2 * cosY + vz2 * sinY; val r2z1 = -vx2 * sinY + vz2 * cosY
                    val r2y = vy2 * cosP - r2z1 * sinP; val r2z = vy2 * sinP + r2z1 * cosP
                    val f2 = cameraDist / (cameraDist - r2z).coerceAtLeast(0.8f)

                    val r3x = vx3 * cosY + vz3 * sinY; val r3z1 = -vx3 * sinY + vz3 * cosY
                    val r3y = vy3 * cosP - r3z1 * sinP; val r3z = vy3 * sinP + r3z1 * cosP
                    val f3 = cameraDist / (cameraDist - r3z).coerceAtLeast(0.8f)

                    val slot = fOutSlot++
                    sx0[slot] = cx + r0x * baseScale * f0; sy0[slot] = cy - r0y * baseScale * f0
                    sx1[slot] = cx + r1x * baseScale * f1; sy1[slot] = cy - r1y * baseScale * f1
                    sx2[slot] = cx + r2x * baseScale * f2; sy2[slot] = cy - r2y * baseScale * f2
                    sx3[slot] = cx + r3x * baseScale * f3; sy3[slot] = cy - r3y * baseScale * f3
                    depth[slot] = (r0z + r1z + r2z + r3z) * 0.25f

                    val sticker = mIsSticker[q]
                    val r = mRow[q]
                    val c = mCol[q]
                    isSticker[slot] = sticker
                    quadFaceIdx[slot] = fIdx
                    quadRow[slot] = r
                    quadCol[slot] = c
                    litColorPacked[slot] = if (sticker) {
                        val visible = stickerVisibleMask == null ||
                            stickerVisibleMask[fIdx * perFace + r * n + c]
                        if (visible) {
                            tempFaceLitColors[cubeState.getSticker(face, r, c).ordinal]
                        } else {
                            litMaskedBlack
                        }
                    } else {
                        litBody
                    }
                    if (sticker && recordHits) {
                        hitRowDx[slot] = fRdx
                        hitRowDy[slot] = fRdy
                        hitColDx[slot] = fCdx
                        hitColDy[slot] = fCdy
                    }
                    visibleIndices[fVis++] = slot
                }
                continue
            }

            for (q in startQ until endQ) {
                val moving = animMove!!.affectsCubieCoord(
                    mesh.cubieX[q],
                    mesh.cubieY[q],
                    mesh.cubieZ[q],
                    n,
                )
                val sticker = mIsSticker[q]
                val r = mRow[q]
                val c = mCol[q]
                val rawColor = if (sticker) {
                    val visible = stickerVisibleMask == null ||
                        stickerVisibleMask[fIdx * perFace + r * n + c]
                    if (visible) {
                        stickerPalette[cubeState.getSticker(face, r, c).ordinal]
                    } else {
                        maskedBlackColor
                    }
                } else {
                    appearanceCache.bodyColor
                }
                appendTransformedQuad(
                    qFaceIdx = fIdx,
                    qRow = r,
                    qCol = c,
                    qIsSticker = sticker,
                    rawColor = rawColor,
                    moving = moving,
                    lnx = mNx[q], lny = mNy[q], lnz = mNz[q],
                    x0 = mP0x[q], y0 = mP0y[q], z0 = mP0z[q],
                    x1 = mP1x[q], y1 = mP1y[q], z1 = mP1z[q],
                    x2 = mP2x[q], y2 = mP2y[q], z2 = mP2z[q],
                    x3 = mP3x[q], y3 = mP3y[q], z3 = mP3z[q],
                    rdx = mRdx[q], rdy = mRdy[q], rdz = mRdz[q],
                    cdx = mCdx[q], cdy = mCdy[q], cdz = mCdz[q],
                )
            }
        }

        // Internal dark cut-plane caps during non-rotation slice turns (zero Set/List allocations)
        if (hasActiveTurn && !animMove!!.isRotation && animProgress > 0.01f && animProgress < 0.99f) {
            val capColor = appearanceCache.capColor
            val step = 2f / n
            val rangeFirst = animMove.startLayer
            val rangeLast = animMove.startLayer + animMove.layerCount - 1
            val lo = when (animMove.axis) {
                'R', 'U', 'F' -> n - rangeLast - 1
                else -> rangeFirst
            }
            val hi = when (animMove.axis) {
                'R', 'U', 'F' -> n - rangeFirst
                else -> rangeLast + 1
            }
            val c0 = -0.995f
            val c1 = 0.995f

            for (planePass in 0 until 2) {
                val planeIdx = if (planePass == 0) lo else hi
                if (planePass == 1 && hi == lo) continue
                if (planeIdx <= 0 || planeIdx >= n) continue
                val coord = -1f + planeIdx * step
                for (movingFlag in 0 until 2) {
                    val isMoving = movingFlag == 1
                    when (worldAxis) {
                        'X' -> {
                            appendTransformedQuad(
                                -1, -1, -1, false, capColor, isMoving, 1f, 0f, 0f,
                                coord, c1, c1, coord, c1, c0, coord, c0, c0, coord, c0, c1,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            appendTransformedQuad(
                                -1, -1, -1, false, capColor, isMoving, -1f, 0f, 0f,
                                coord, c1, c0, coord, c1, c1, coord, c0, c1, coord, c0, c0,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                        }
                        'Y' -> {
                            appendTransformedQuad(
                                -1, -1, -1, false, capColor, isMoving, 0f, 1f, 0f,
                                c0, coord, c0, c1, coord, c0, c1, coord, c1, c0, coord, c1,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            appendTransformedQuad(
                                -1, -1, -1, false, capColor, isMoving, 0f, -1f, 0f,
                                c0, coord, c1, c1, coord, c1, c1, coord, c0, c0, coord, c0,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                        }
                        'Z' -> {
                            appendTransformedQuad(
                                -1, -1, -1, false, capColor, isMoving, 0f, 0f, 1f,
                                c0, c1, coord, c1, c1, coord, c1, c0, coord, c0, c0, coord,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                            appendTransformedQuad(
                                -1, -1, -1, false, capColor, isMoving, 0f, 0f, -1f,
                                c1, c1, coord, c0, c1, coord, c0, c0, coord, c1, c0, coord,
                                0f, 0f, 0f, 0f, 0f, 0f,
                            )
                        }
                    }
                }
            }
        }

        val vis = fVis
        visibleCount = vis
        // Zero-allocation primitive quicksort with insertion-sort cutoff (fast across 2×2–7×7)
        if (vis > 1) {
            sortVisibleByDepth(0, vis - 1)
        }

        if (recordHits) {
            var h = 0
            val facesArr = CubeFace.entries
            for (i in 0 until vis) {
                val slot = visibleIndices[i]
                if (!isSticker[slot]) continue
                val fIdx = quadFaceIdx[slot]
                if (fIdx !in 0 until 6) continue
                val target = hits[h++]
                target.face = facesArr[fIdx]
                target.row = quadRow[slot]
                target.col = quadCol[slot]
                target.x0 = sx0[slot]; target.y0 = sy0[slot]
                target.x1 = sx1[slot]; target.y1 = sy1[slot]
                target.x2 = sx2[slot]; target.y2 = sy2[slot]
                target.x3 = sx3[slot]; target.y3 = sy3[slot]
                target.rowAxisX = hitRowDx[slot]
                target.rowAxisY = hitRowDy[slot]
                target.colAxisX = hitColDx[slot]
                target.colAxisY = hitColDy[slot]
                target.depth = depth[slot]
            }
            hitCount = h
        }
    }

    private fun sortVisibleByDepth(lo: Int, hi: Int) {
        if (hi - lo < 24) {
            for (i in (lo + 1)..hi) {
                val keyIdx = visibleIndices[i]
                val keyDepth = depth[keyIdx]
                var j = i - 1
                while (j >= lo && depth[visibleIndices[j]] > keyDepth) {
                    visibleIndices[j + 1] = visibleIndices[j]
                    j--
                }
                visibleIndices[j + 1] = keyIdx
            }
            return
        }
        val mid = (lo + hi) ushr 1
        val pivot = depth[visibleIndices[mid]]
        var i = lo
        var j = hi
        while (i <= j) {
            while (depth[visibleIndices[i]] < pivot) i++
            while (depth[visibleIndices[j]] > pivot) j--
            if (i <= j) {
                val tmp = visibleIndices[i]
                visibleIndices[i] = visibleIndices[j]
                visibleIndices[j] = tmp
                i++
                j--
            }
        }
        if (lo < j) sortVisibleByDepth(lo, j)
        if (i < hi) sortVisibleByDepth(i, hi)
    }

    fun drawToScope(
        scope: DrawScope,
        appearanceCache: CubeAppearanceCache,
        highlightedFaceIdx: Int,
        showShadow: Boolean,
        zoom: Float,
    ) {
        val w = scope.size.width
        val h = scope.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val baseScale = minOf(w, h) * 0.255f * zoom.coerceIn(0.65f, 1.65f)

        if (showShadow) {
            val shadowW = baseScale * 2.15f
            val shadowH = baseScale * 0.42f
            val shadowTop = cy + baseScale * 1.48f
            if (shadowTop < h) {
                val brush = ensureShadowBrush(cx, shadowTop + shadowH * 0.5f, shadowW * 0.55f)
                scope.drawOval(
                    brush = brush,
                    topLeft = Offset(cx - shadowW * 0.5f, shadowTop),
                    size = androidx.compose.ui.geometry.Size(shadowW, shadowH),
                )
            }
        }

        val f = appearanceCache.cornerFraction.coerceIn(0f, 0.42f)
        val sharpOnly = f <= 0.01f
        val borderStrokeVal = borderStroke
        val hasBorder = appearanceCache.hasBorder && borderStrokeVal != null
        val borderCol = appearanceCache.borderColor
        val outStroke = highlightOuterStroke
        val inStroke = highlightInnerStroke

        for (i in 0 until visibleCount) {
            val slot = visibleIndices[i]
            val x0 = sx0[slot]; val y0 = sy0[slot]
            val x1 = sx1[slot]; val y1 = sy1[slot]
            val x2 = sx2[slot]; val y2 = sy2[slot]
            val x3 = sx3[slot]; val y3 = sy3[slot]

            path.reset()
            if (sharpOnly || !isSticker[slot]) {
                path.moveTo(x0, y0)
                path.lineTo(x1, y1)
                path.lineTo(x2, y2)
                path.lineTo(x3, y3)
                path.close()
            } else {
                buildRoundedQuadPath(path, f, x0, y0, x1, y1, x2, y2, x3, y3)
            }

            scope.drawPath(path, color = Color(litColorPacked[slot].toULong()))
            if (hasBorder && isSticker[slot]) {
                scope.drawPath(path, color = borderCol, style = borderStrokeVal!!)
            }
            if (highlightedFaceIdx >= 0 && isSticker[slot] && quadFaceIdx[slot] == highlightedFaceIdx && outStroke != null && inStroke != null) {
                scope.drawPath(path, color = HIGHLIGHT_OUTER, style = outStroke)
                scope.drawPath(path, color = HIGHLIGHT_INNER, style = inStroke)
            }
        }
    }

    fun findHit(px: Float, py: Float): PooledStickerHit? {
        for (i in hitCount - 1 downTo 0) {
            val candidate = hits[i]
            if (candidate.containsPoint(px, py)) return candidate
        }
        return null
    }

    companion object {
        private val HIGHLIGHT_OUTER = Color.Black.copy(alpha = 0.85f)
        private val HIGHLIGHT_INNER = Color.White.copy(alpha = 0.95f)

        private fun buildRoundedQuadPath(
            path: Path,
            f: Float,
            x0: Float, y0: Float,
            x1: Float, y1: Float,
            x2: Float, y2: Float,
            x3: Float, y3: Float,
        ) {
            // Corner 0 (prev=3, curr=0, next=1)
            path.moveTo(x0 + (x3 - x0) * f, y0 + (y3 - y0) * f)
            path.quadraticTo(x0, y0, x0 + (x1 - x0) * f, y0 + (y1 - y0) * f)
            // Corner 1 (prev=0, curr=1, next=2)
            path.lineTo(x1 + (x0 - x1) * f, y1 + (y0 - y1) * f)
            path.quadraticTo(x1, y1, x1 + (x2 - x1) * f, y1 + (y2 - y1) * f)
            // Corner 2 (prev=1, curr=2, next=3)
            path.lineTo(x2 + (x1 - x2) * f, y2 + (y1 - y2) * f)
            path.quadraticTo(x2, y2, x2 + (x3 - x2) * f, y2 + (y3 - y2) * f)
            // Corner 3 (prev=2, curr=3, next=0)
            path.lineTo(x3 + (x2 - x3) * f, y3 + (y2 - y3) * f)
            path.quadraticTo(x3, y3, x3 + (x0 - x3) * f, y3 + (y0 - y3) * f)
            path.close()
        }
    }
}

/**
 * Resolves a deliberate drag across a pooled sticker hit into an authentic WCA cube move.
 */
internal fun resolvePooledFaceTurnMove(
    hit: PooledStickerHit,
    dragX: Float,
    dragY: Float,
    cubeSize: Int,
): ParsedCubeMove? {
    val len = sqrt(dragX * dragX + dragY * dragY)
    if (len < 1f) return null
    val ux = dragX / len
    val uy = dragY / len

    val rowLen = sqrt(hit.rowAxisX * hit.rowAxisX + hit.rowAxisY * hit.rowAxisY).coerceAtLeast(1e-4f)
    val colLen = sqrt(hit.colAxisX * hit.colAxisX + hit.colAxisY * hit.colAxisY).coerceAtLeast(1e-4f)
    val rUnitX = hit.rowAxisX / rowLen
    val rUnitY = hit.rowAxisY / rowLen
    val cUnitX = hit.colAxisX / colLen
    val cUnitY = hit.colAxisY / colLen

    val dotRow = ux * rUnitX + uy * rUnitY
    val dotCol = ux * cUnitX + uy * cUnitY
    val moveAlongRow = abs(dotRow) > abs(dotCol)

    val (axis, layerFromPos, clockwise) = when (hit.face) {
        CubeFace.F -> if (moveAlongRow) {
            val dirDown = dotRow > 0f
            val distFromR = cubeSize - 1 - hit.col
            if (distFromR == 0) Triple('R', 0, !dirDown)
            else if (hit.col == 0) Triple('L', 0, dirDown)
            else Triple('L', hit.col, dirDown)
        } else {
            val dirRight = dotCol > 0f
            val distFromD = cubeSize - 1 - hit.row
            if (hit.row == 0) Triple('U', 0, !dirRight)
            else if (distFromD == 0) Triple('D', 0, dirRight)
            else Triple('U', hit.row, !dirRight)
        }
        CubeFace.B -> if (moveAlongRow) {
            val dirDown = dotRow > 0f
            if (hit.col == 0) Triple('R', 0, dirDown)
            else if (hit.col == cubeSize - 1) Triple('L', 0, !dirDown)
            else Triple('R', hit.col, dirDown)
        } else {
            val dirRight = dotCol > 0f
            if (hit.row == 0) Triple('U', 0, !dirRight)
            else if (hit.row == cubeSize - 1) Triple('D', 0, dirRight)
            else Triple('U', hit.row, !dirRight)
        }
        CubeFace.R -> if (moveAlongRow) {
            val dirDown = dotRow > 0f
            if (hit.col == 0) Triple('F', 0, dirDown)
            else if (hit.col == cubeSize - 1) Triple('B', 0, !dirDown)
            else Triple('F', hit.col, dirDown)
        } else {
            val dirRight = dotCol > 0f
            if (hit.row == 0) Triple('U', 0, !dirRight)
            else if (hit.row == cubeSize - 1) Triple('D', 0, dirRight)
            else Triple('U', hit.row, !dirRight)
        }
        CubeFace.L -> if (moveAlongRow) {
            val dirDown = dotRow > 0f
            if (hit.col == 0) Triple('B', 0, dirDown)
            else if (hit.col == cubeSize - 1) Triple('F', 0, !dirDown)
            else Triple('B', hit.col, dirDown)
        } else {
            val dirRight = dotCol > 0f
            if (hit.row == 0) Triple('U', 0, !dirRight)
            else if (hit.row == cubeSize - 1) Triple('D', 0, dirRight)
            else Triple('U', hit.row, !dirRight)
        }
        CubeFace.U -> if (moveAlongRow) {
            val dirTowardF = dotRow > 0f
            if (hit.col == cubeSize - 1) Triple('R', 0, !dirTowardF)
            else if (hit.col == 0) Triple('L', 0, dirTowardF)
            else Triple('L', hit.col, dirTowardF)
        } else {
            val dirTowardR = dotCol > 0f
            if (hit.row == 0) Triple('B', 0, !dirTowardR)
            else if (hit.row == cubeSize - 1) Triple('F', 0, dirTowardR)
            else Triple('F', cubeSize - 1 - hit.row, dirTowardR)
        }
        CubeFace.D -> if (moveAlongRow) {
            val dirTowardB = dotRow > 0f
            if (hit.col == cubeSize - 1) Triple('R', 0, !dirTowardB)
            else if (hit.col == 0) Triple('L', 0, dirTowardB)
            else Triple('L', hit.col, dirTowardB)
        } else {
            val dirTowardR = dotCol > 0f
            if (hit.row == 0) Triple('F', 0, !dirTowardR)
            else if (hit.row == cubeSize - 1) Triple('B', 0, dirTowardR)
            else Triple('B', cubeSize - 1 - hit.row, dirTowardR)
        }
    }

    val isInnerSlice = layerFromPos in 1 until (cubeSize - 1)
    return if (isInnerSlice) {
        val raw = when (axis) {
            'L' -> if (cubeSize == 3) if (clockwise) "M" else "M'" else null
            'D' -> if (cubeSize == 3) if (clockwise) "E" else "E'" else null
            'F' -> if (cubeSize == 3) if (clockwise) "S" else "S'" else null
            else -> null
        }
        if (raw != null) {
            CubeState.parseSingleMove(raw, cubeSize)
        } else {
            val turns = if (clockwise) 1 else 3
            ParsedCubeMove(
                raw = if (clockwise) "${layerFromPos + 1}${axis}w" else "${layerFromPos + 1}${axis}w'",
                axis = axis,
                startLayer = layerFromPos,
                layerCount = 1,
                turns = turns,
            )
        }
    } else {
        val token = if (clockwise) axis.toString() else "$axis'"
        CubeState.parseSingleMove(token, cubeSize)
    }
}

internal data class ProjectedPoint3D(
    val screenX: Float,
    val screenY: Float,
    val cameraZ: Float,
)

/**
 * Pure 3D overlay projection & rotation-arc math synchronized strictly with
 * [CubeRenderFrameBuffer] camera transform and [ParsedCubeMove.animationAngleDegrees].
 */
internal object Cube3DOverlayMath {
    fun projectPoint(
        wx: Float,
        wy: Float,
        wz: Float,
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ): ProjectedPoint3D {
        val radYaw = Math.toRadians(yawDeg.toDouble()).toFloat()
        val radPitch = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val cosY = cos(radYaw)
        val sinY = sin(radYaw)
        val cosP = cos(radPitch)
        val sinP = sin(radPitch)

        val rx = wx * cosY + wz * sinY
        val rz1 = -wx * sinY + wz * cosY
        val ry = wy * cosP - rz1 * sinP
        val rz = wy * sinP + rz1 * cosP

        val cx = viewportWidth * 0.5f
        val cy = viewportHeight * 0.5f
        val baseScale = minOf(viewportWidth, viewportHeight) * 0.255f * zoom.coerceIn(0.65f, 1.65f)
        val cameraDist = 5.6f
        val f = cameraDist / (cameraDist - rz).coerceAtLeast(0.8f)
        return ProjectedPoint3D(
            screenX = cx + rx * baseScale * f,
            screenY = cy - ry * baseScale * f,
            cameraZ = rz,
        )
    }

    /**
     * Generates a 3D world-space sample along the directional rotation arc for [move]
     * at normalized parameter [fraction] in 0f..1f, guaranteed to match
     * [ParsedCubeMove.animationAngleDegrees] sweep direction.
     */
    fun guideArcWorldPoint(
        move: ParsedCubeMove,
        cubeSize: Int,
        fraction: Float,
    ): Triple<Float, Float, Float> {
        val targetDeg = move.animationAngleDegrees()
        val totalSweepDeg = if (abs(targetDeg) > 120f) {
            if (targetDeg >= 0f) 128f else -128f
        } else {
            if (targetDeg >= 0f) 68f else -68f
        }
        val startDeg = -totalSweepDeg * 0.5f
        val theta = Math.toRadians((startDeg + totalSweepDeg * fraction).toDouble()).toFloat()
        val cosT = cos(theta)
        val sinT = sin(theta)

        val axialOffset = when {
            move.isRotation -> 0f
            move.isSlice -> 0f
            else -> {
                val sign = when (move.axis) {
                    'R', 'U', 'F' -> 1f
                    else -> -1f
                }
                val step = 2f / cubeSize.coerceAtLeast(2)
                val centerDepth = 1f - (move.startLayer + move.layerCount * 0.5f) * step
                (centerDepth * sign).coerceIn(-0.98f, 0.98f)
            }
        }
        val radius = 1.24f
        return when (move.worldAxisChar) {
            'X' -> {
                val y0 = 0.7071f * radius
                val z0 = 0.7071f * radius
                Triple(axialOffset, y0 * cosT - z0 * sinT, y0 * sinT + z0 * cosT)
            }
            'Y' -> {
                val z0 = radius
                Triple(z0 * sinT, axialOffset, z0 * cosT)
            }
            else -> {
                val x0 = 0.7071f * radius
                val y0 = 0.7071f * radius
                Triple(x0 * cosT - y0 * sinT, x0 * sinT + y0 * cosT, axialOffset)
            }
        }
    }

    fun faceAnchorWorldCoords(face: CubeFace): Triple<Float, Float, Float> = when (face) {
        CubeFace.U -> Triple(0f, 1.36f, 0f)
        CubeFace.D -> Triple(0f, -1.36f, 0f)
        CubeFace.F -> Triple(0f, 0f, 1.36f)
        CubeFace.B -> Triple(0f, 0f, -1.36f)
        CubeFace.R -> Triple(1.36f, 0f, 0f)
        CubeFace.L -> Triple(-1.36f, 0f, 0f)
    }
}
