package com.example.training.trainer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.cubingdata.VerifiedCubeMath
import com.example.playground.CubeAppearanceCache
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class LastLayerDiagramMode {
    /** Highlights only U-center stickers (e.g. Yellow) and mutes non-U side stickers for OLL recognition. */
    OLL_MASK,
    /** Shows all 9 U stickers + 12 side stickers + corner & edge permutation arrows for PLL. */
    PLL_ARROWS,
    /** Shows all 9 U stickers + 8 corner side stickers + corner-only arrows (M-slice edges muted) for CMLL. */
    CMLL_ARROWS,
}

data class LastLayerArrow(
    val fromGridX: Float, // 0f..3f relative to 3x3 U grid
    val fromGridY: Float,
    val toGridX: Float,
    val toGridY: Float,
    val isCorner: Boolean,
    val bidirectional: Boolean = false,
)

object LastLayerArrowSolver {

    private data class PieceDef(
        val r: Int,
        val c: Int,
        val gridX: Float,
        val gridY: Float,
        val colors: (CubeState) -> Set<CubeColor>,
    )

    private val cornerDefs = listOf(
        PieceDef(0, 0, 0.5f, 0.5f) { s -> setOf(s.getSticker(CubeFace.U, 0, 0), s.getSticker(CubeFace.B, 0, 2), s.getSticker(CubeFace.L, 0, 0)) }, // UBL
        PieceDef(0, 2, 2.5f, 0.5f) { s -> setOf(s.getSticker(CubeFace.U, 0, 2), s.getSticker(CubeFace.B, 0, 0), s.getSticker(CubeFace.R, 0, 2)) }, // UBR
        PieceDef(2, 2, 2.5f, 2.5f) { s -> setOf(s.getSticker(CubeFace.U, 2, 2), s.getSticker(CubeFace.F, 0, 2), s.getSticker(CubeFace.R, 0, 0)) }, // UFR
        PieceDef(2, 0, 0.5f, 2.5f) { s -> setOf(s.getSticker(CubeFace.U, 2, 0), s.getSticker(CubeFace.F, 0, 0), s.getSticker(CubeFace.L, 0, 2)) }, // UFL
    )

    private val edgeDefs = listOf(
        PieceDef(0, 1, 1.5f, 0.5f) { s -> setOf(s.getSticker(CubeFace.U, 0, 1), s.getSticker(CubeFace.B, 0, 1)) }, // UB
        PieceDef(1, 2, 2.5f, 1.5f) { s -> setOf(s.getSticker(CubeFace.U, 1, 2), s.getSticker(CubeFace.R, 0, 1)) }, // UR
        PieceDef(2, 1, 1.5f, 2.5f) { s -> setOf(s.getSticker(CubeFace.U, 2, 1), s.getSticker(CubeFace.F, 0, 1)) }, // UF
        PieceDef(1, 0, 0.5f, 1.5f) { s -> setOf(s.getSticker(CubeFace.U, 1, 0), s.getSticker(CubeFace.L, 0, 1)) }, // UL
    )

    fun computeArrows(
        cubeState: CubeState,
        includeEdges: Boolean,
    ): List<LastLayerArrow> {
        if (cubeState.size < 3) return emptyList()
        val centerIdx = cubeState.size / 2
        val baseRef = CubeState.solvedWithFaceColors(
            size = cubeState.size,
            faceColors = Array(6) { f -> cubeState.getSticker(CubeFace.entries[f], centerIdx, centerIdx) },
        )
        val aufCandidates = listOf("", "U", "U2", "U'").map { tok ->
            if (tok.isEmpty()) baseRef else baseRef.applyScramble(tok)
        }

        // Pick the AUF alignment that fixes the most U-layer pieces so arrows show the canonical cycle
        var bestCornerMap: IntArray = intArrayOf(0, 1, 2, 3)
        var bestEdgeMap: IntArray = intArrayOf(0, 1, 2, 3)
        var bestFixedScore = -1

        for (ref in aufCandidates) {
            val cGoals = cornerDefs.map { it.colors(ref) }
            val cMap = IntArray(4) { i ->
                val target = cornerDefs[i].colors(cubeState)
                cGoals.indexOfFirst { it == target }.let { if (it >= 0) it else i }
            }
            val eGoals = edgeDefs.map { it.colors(ref) }
            val eMap = IntArray(4) { i ->
                val target = edgeDefs[i].colors(cubeState)
                eGoals.indexOfFirst { it == target }.let { if (it >= 0) it else i }
            }
            val fixed = (0..3).count { cMap[it] == it } * 2 +
                if (includeEdges) (0..3).count { eMap[it] == it } else 0
            if (fixed > bestFixedScore) {
                bestFixedScore = fixed
                bestCornerMap = cMap
                bestEdgeMap = eMap
            }
        }

        val arrows = mutableListOf<LastLayerArrow>()
        appendCycleArrows(cornerDefs, bestCornerMap, isCorner = true, arrows = arrows)
        if (includeEdges) {
            appendCycleArrows(edgeDefs, bestEdgeMap, isCorner = false, arrows = arrows)
        }
        return arrows
    }

    private fun appendCycleArrows(
        defs: List<PieceDef>,
        destOf: IntArray,
        isCorner: Boolean,
        arrows: MutableList<LastLayerArrow>,
    ) {
        val handledPairs = HashSet<Pair<Int, Int>>()
        for (i in 0..3) {
            val j = destOf[i]
            if (j == i) continue
            if (destOf[j] == i) {
                val lo = minOf(i, j)
                val hi = maxOf(i, j)
                if (handledPairs.add(lo to hi)) {
                    arrows += LastLayerArrow(
                        fromGridX = defs[lo].gridX,
                        fromGridY = defs[lo].gridY,
                        toGridX = defs[hi].gridX,
                        toGridY = defs[hi].gridY,
                        isCorner = isCorner,
                        bidirectional = true,
                    )
                }
            } else {
                arrows += LastLayerArrow(
                    fromGridX = defs[i].gridX,
                    fromGridY = defs[i].gridY,
                    toGridX = defs[j].gridX,
                    toGridY = defs[j].gridY,
                    isCorner = isCorner,
                    bidirectional = false,
                )
            }
        }
    }
}

/**
 * Crisp top-down 2D last-layer diagram (3×3 U face + 12 adjacent side bars + OLL mask or PLL/CMLL swap arrows),
 * matching the SWIFT CUBE 3×3 color system (`CubeAppearanceConfig`) and sticker geometry in [CubeState].
 */
@Composable
fun LastLayerDiagram2D(
    cubeState: CubeState,
    appearance: CubeAppearanceConfig,
    mode: LastLayerDiagramMode,
    modifier: Modifier = Modifier,
    showArrows: Boolean = mode != LastLayerDiagramMode.OLL_MASK,
) {
    val appearanceCache = remember(appearance) { CubeAppearanceCache(appearance) }
    val arrows = remember(cubeState, mode, showArrows) {
        if (!showArrows || mode == LastLayerDiagramMode.OLL_MASK) {
            emptyList()
        } else {
            LastLayerArrowSolver.computeArrows(
                cubeState = cubeState,
                includeEdges = mode == LastLayerDiagramMode.PLL_ARROWS,
            )
        }
    }
    val maskedColor = remember { Color(0xFF424754) }
    val mEdgeMutedColor = remember { Color(0xFF565C6B) }

    Canvas(
        modifier = modifier
            .aspectRatio(1f, matchHeightConstraintsFirst = false)
            .fillMaxSize()
            .testTag("trainer_last_layer_2d"),
    ) {
        if (cubeState.size < 3) return@Canvas
        val sidePad = size.minDimension * 0.08f
        val barThickness = size.minDimension * 0.095f
        val barGap = size.minDimension * 0.025f
        val innerSize = (size.minDimension - (sidePad + barThickness + barGap) * 2f).coerceAtLeast(12f)
        val cell = innerSize / 3f
        val originX = (size.width - innerSize) / 2f
        val originY = (size.height - innerSize) / 2f
        val inset = (cell * 0.06f).coerceAtLeast(1.2f)
        val uColor = cubeState.getSticker(CubeFace.U, 1, 1)
        val borderColor = appearanceCache.borderColor
        val strokeThin = Stroke(width = (cell * 0.045f).coerceIn(1f, 2.5f))
        val cornerRad = CornerRadius(cell * 0.14f, cell * 0.14f)
        val barRad = CornerRadius(barThickness * 0.35f, barThickness * 0.35f)

        fun resolveStickerColor(color: CubeColor, isMOrEdgeInCmll: Boolean = false): Color {
            return when (mode) {
                LastLayerDiagramMode.OLL_MASK -> if (color == uColor) {
                    appearanceCache.stickerColors[color.ordinal]
                } else {
                    maskedColor
                }
                LastLayerDiagramMode.CMLL_ARROWS -> if (isMOrEdgeInCmll) {
                    mEdgeMutedColor
                } else {
                    appearanceCache.stickerColors[color.ordinal]
                }
                LastLayerDiagramMode.PLL_ARROWS -> appearanceCache.stickerColors[color.ordinal]
            }
        }

        // Backing plate behind U face
        drawRoundRect(
            color = appearanceCache.bodyColor,
            topLeft = Offset(originX - inset * 1.4f, originY - inset * 1.4f),
            size = Size(innerSize + inset * 2.8f, innerSize + inset * 2.8f),
            cornerRadius = CornerRadius(cell * 0.22f, cell * 0.22f),
        )

        // Draw 3x3 U face
        for (r in 0..2) {
            for (c in 0..2) {
                val isEdge = (r == 1) xor (c == 1)
                val stickerColor = cubeState.getSticker(CubeFace.U, r, c)
                val fill = resolveStickerColor(stickerColor, isMOrEdgeInCmll = isEdge)
                val tl = Offset(originX + c * cell + inset, originY + r * cell + inset)
                val sz = Size(cell - inset * 2f, cell - inset * 2f)
                drawRoundRect(color = fill, topLeft = tl, size = sz, cornerRadius = cornerRad)
                drawRoundRect(color = borderColor, topLeft = tl, size = sz, cornerRadius = cornerRad, style = strokeThin)
            }
        }

        // Draw 12 outer ring side stickers:
        // Top (Back): B(0,2), B(0,1), B(0,0) left -> right
        val backCols = intArrayOf(2, 1, 0)
        for (i in 0..2) {
            val isEdge = i == 1
            val fill = resolveStickerColor(cubeState.getSticker(CubeFace.B, 0, backCols[i]), isMOrEdgeInCmll = isEdge)
            val tl = Offset(originX + i * cell + inset, originY - barGap - barThickness)
            val sz = Size(cell - inset * 2f, barThickness)
            drawRoundRect(color = fill, topLeft = tl, size = sz, cornerRadius = barRad)
            drawRoundRect(color = borderColor, topLeft = tl, size = sz, cornerRadius = barRad, style = strokeThin)
        }
        // Bottom (Front): F(0,0), F(0,1), F(0,2) left -> right
        for (i in 0..2) {
            val isEdge = i == 1
            val fill = resolveStickerColor(cubeState.getSticker(CubeFace.F, 0, i), isMOrEdgeInCmll = isEdge)
            val tl = Offset(originX + i * cell + inset, originY + innerSize + barGap)
            val sz = Size(cell - inset * 2f, barThickness)
            drawRoundRect(color = fill, topLeft = tl, size = sz, cornerRadius = barRad)
            drawRoundRect(color = borderColor, topLeft = tl, size = sz, cornerRadius = barRad, style = strokeThin)
        }
        // Left: L(0,0), L(0,1), L(0,2) top -> bottom
        for (i in 0..2) {
            val isEdge = i == 1
            val fill = resolveStickerColor(cubeState.getSticker(CubeFace.L, 0, i), isMOrEdgeInCmll = isEdge)
            val tl = Offset(originX - barGap - barThickness, originY + i * cell + inset)
            val sz = Size(barThickness, cell - inset * 2f)
            drawRoundRect(color = fill, topLeft = tl, size = sz, cornerRadius = barRad)
            drawRoundRect(color = borderColor, topLeft = tl, size = sz, cornerRadius = barRad, style = strokeThin)
        }
        // Right: R(0,2), R(0,1), R(0,0) top -> bottom
        val rightCols = intArrayOf(2, 1, 0)
        for (i in 0..2) {
            val isEdge = i == 1
            val fill = resolveStickerColor(cubeState.getSticker(CubeFace.R, 0, rightCols[i]), isMOrEdgeInCmll = isEdge)
            val tl = Offset(originX + innerSize + barGap, originY + i * cell + inset)
            val sz = Size(barThickness, cell - inset * 2f)
            drawRoundRect(color = fill, topLeft = tl, size = sz, cornerRadius = barRad)
            drawRoundRect(color = borderColor, topLeft = tl, size = sz, cornerRadius = barRad, style = strokeThin)
        }

        // Permutation arrows (PLL / CMLL)
        if (arrows.isNotEmpty()) {
            val haloWidth = (cell * 0.11f).coerceIn(3f, 6.5f)
            val lineWidth = (cell * 0.06f).coerceIn(1.8f, 3.8f)
            val headLen = (cell * 0.22f).coerceIn(5f, 12f)
            val arrowColor = Color(0xFF0E1117)
            val arrowHalo = Color.White.copy(alpha = 0.88f)

            fun drawHead(tip: Offset, angleRad: Double) {
                val spread = 0.48
                val p1 = Offset(
                    tip.x - (headLen * cos(angleRad - spread)).toFloat(),
                    tip.y - (headLen * sin(angleRad - spread)).toFloat(),
                )
                val p2 = Offset(
                    tip.x - (headLen * cos(angleRad + spread)).toFloat(),
                    tip.y - (headLen * sin(angleRad + spread)).toFloat(),
                )
                val path = Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(tip.x, tip.y)
                    lineTo(p2.x, p2.y)
                }
                drawPath(path, arrowHalo, style = Stroke(width = haloWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, arrowColor, style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            arrows.forEach { arrow ->
                val rawStart = Offset(originX + arrow.fromGridX * cell, originY + arrow.fromGridY * cell)
                val rawEnd = Offset(originX + arrow.toGridX * cell, originY + arrow.toGridY * cell)
                val dx = rawEnd.x - rawStart.x
                val dy = rawEnd.y - rawStart.y
                val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                val ux = dx / len
                val uy = dy / len
                val trim = cell * 0.12f
                val perpShift = if (arrow.isCorner) 0f else cell * 0.03f
                val start = Offset(rawStart.x + ux * trim - uy * perpShift, rawStart.y + uy * trim + ux * perpShift)
                val end = Offset(rawEnd.x - ux * trim - uy * perpShift, rawEnd.y - uy * trim + ux * perpShift)

                drawLine(arrowHalo, start, end, strokeWidth = haloWidth, cap = StrokeCap.Round)
                drawLine(arrowColor, start, end, strokeWidth = lineWidth, cap = StrokeCap.Round)

                val angleFwd = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                drawHead(end, angleFwd)
                if (arrow.bidirectional) {
                    drawHead(start, angleFwd + Math.PI)
                }
            }
        }
    }
}
