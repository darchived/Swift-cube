package com.example.trainer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean static 2D top-view diagram for an algorithm case (matching the reference screenshots).
 * Renders U face stickers in the center and the top-row side stickers of B/R/F/L around the border.
 * When [highlightTopYellowOnly] is true (for OLL), non-yellow stickers render muted gray so the
 * orientation pattern pops immediately.
 */
@Composable
fun TrainerStaticCaseDiagram2D(
    state: TrainerCubeState,
    highlightTopYellowOnly: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val n = state.size
    Canvas(modifier = modifier.aspectRatio(1f)) {
        val w = size.width
        val h = size.height
        val pad = w * 0.04f
        val barThickness = w * 0.10f
        val innerSize = w - 2f * (pad + barThickness)
        val cell = innerSize / n
        val gap = (cell * 0.08f).coerceAtLeast(1.5f)
        val startX = pad + barThickness
        val startY = pad + barThickness

        fun resolveColor(c: TrainerStickerColor): Color {
            return if (highlightTopYellowOnly && c != TrainerStickerColor.YELLOW) {
                Color(0xFF7B7B8AL)
            } else {
                Color(c.argb.toInt())
            }
        }

        // Background plate
        drawRoundRect(
            color = Color(0xFF1F1E30L),
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )

        // U face (center grid)
        for (r in 0 until n) {
            for (c in 0 until n) {
                val color = resolveColor(state.sticker(TrainerFace.U, r, c))
                drawRoundRect(
                    color = color,
                    topLeft = Offset(startX + c * cell + gap, startY + r * cell + gap),
                    size = Size(cell - gap * 2f, cell - gap * 2f),
                    cornerRadius = CornerRadius(cell * 0.12f, cell * 0.12f),
                )
            }
        }

        // Side sticker bars (top row of B, F, L, R)
        val sideGap = gap * 1.1f
        val barH = barThickness - sideGap * 2f

        for (i in 0 until n) {
            // Back (top edge) -> B row 0 reads right-to-left looking from back, so reversed matches left-to-right from U
            val bColor = resolveColor(state.sticker(TrainerFace.B, 0, n - 1 - i))
            drawRoundRect(
                color = bColor,
                topLeft = Offset(startX + i * cell + gap, pad + sideGap),
                size = Size(cell - gap * 2f, barH),
                cornerRadius = CornerRadius(3f, 3f),
            )
            // Front (bottom edge)
            val fColor = resolveColor(state.sticker(TrainerFace.F, 0, i))
            drawRoundRect(
                color = fColor,
                topLeft = Offset(startX + i * cell + gap, startY + innerSize + sideGap),
                size = Size(cell - gap * 2f, barH),
                cornerRadius = CornerRadius(3f, 3f),
            )
            // Left edge -> L row 0 reads back-to-front along col 0..n-1
            val lColor = resolveColor(state.sticker(TrainerFace.L, 0, i))
            drawRoundRect(
                color = lColor,
                topLeft = Offset(pad + sideGap, startY + i * cell + gap),
                size = Size(barH, cell - gap * 2f),
                cornerRadius = CornerRadius(3f, 3f),
            )
            // Right edge -> R row 0 reads front-to-back, so reversed matches top-to-bottom from U
            val rColor = resolveColor(state.sticker(TrainerFace.R, 0, n - 1 - i))
            drawRoundRect(
                color = rColor,
                topLeft = Offset(startX + innerSize + sideGap, startY + i * cell + gap),
                size = Size(barH, cell - gap * 2f),
                cornerRadius = CornerRadius(3f, 3f),
            )
        }
    }
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class RenderedQuad(
    val points: List<Offset>,
    val depth: Float,
    val fill: Color,
)

/**
 * Genuine interactive 3D Rubik's Cube viewer rendered directly from [TrainerCubeState].
 * Supports free drag-to-orbit inspection completely independent of algorithm move playback.
 */
@Composable
fun TrainerCube3DView(
    state: TrainerCubeState,
    modifier: Modifier = Modifier,
    initialYawDeg: Float = -36f,
    initialPitchDeg: Float = 28f,
) {
    var yawDeg by remember { mutableFloatStateOf(initialYawDeg) }
    var pitchDeg by remember { mutableFloatStateOf(initialPitchDeg) }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    yawDeg += dragAmount.x * 0.45f
                    pitchDeg = (pitchDeg - dragAmount.y * 0.45f).coerceIn(-78f, 78f)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val scale = minOf(w, h) * 0.27f
            val cx = w / 2f
            val cy = h / 2f
            val yaw = Math.toRadians(yawDeg.toDouble()).toFloat()
            val pitch = Math.toRadians(pitchDeg.toDouble()).toFloat()
            val cosY = cos(yaw)
            val sinY = sin(yaw)
            val cosP = cos(pitch)
            val sinP = sin(pitch)

            fun rotateAndProject(v: Vec3): Pair<Offset, Float> {
                val x1 = v.x * cosY + v.z * sinY
                val z1 = -v.x * sinY + v.z * cosY
                val y2 = v.y * cosP - z1 * sinP
                val z2 = v.y * sinP + z1 * cosP
                val dist = 5.4f
                val persp = dist / (dist - z2)
                return Offset(cx + x1 * scale * persp, cy - y2 * scale * persp) to z2
            }

            val n = state.size
            val step = 2f / n
            val gap = step * 0.08f
            val quads = ArrayList<RenderedQuad>(6 * n * n * 2)

            fun addQuad(
                corners: List<Vec3>,
                normal: Vec3,
                fill: Color,
            ) {
                // Backface cull in view space
                val nx1 = normal.x * cosY + normal.z * sinY
                val nz1 = -normal.x * sinY + normal.z * cosY
                val nz2 = normal.y * sinP + nz1 * cosP
                if (nz2 <= 0.02f) return

                var depthSum = 0f
                val projected = corners.map { pt ->
                    val (off, z) = rotateAndProject(pt)
                    depthSum += z
                    off
                }
                quads.add(RenderedQuad(projected, depthSum / 4f, fill))
            }

            fun buildFace(face: TrainerFace, normal: Vec3, origin: (u: Float, v: Float) -> Vec3) {
                for (r in 0 until n) {
                    for (c in 0 until n) {
                        val u0 = -1f + c * step
                        val u1 = -1f + (c + 1) * step
                        val v0 = 1f - r * step
                        val v1 = 1f - (r + 1) * step

                        // Black plastic tile body
                        addQuad(
                            corners = listOf(origin(u0, v0), origin(u1, v0), origin(u1, v1), origin(u0, v1)),
                            normal = normal,
                            fill = Color(0xFF121218L),
                        )

                        // Colored sticker inset slightly outward
                        val stickerColor = state.sticker(face, r, c)
                        val eps = 0.008f
                        val su0 = u0 + gap
                        val su1 = u1 - gap
                        val sv0 = v0 - gap
                        val sv1 = v1 + gap
                        val shift = Vec3(normal.x * eps, normal.y * eps, normal.z * eps)
                        fun out(u: Float, v: Float): Vec3 {
                            val p = origin(u, v)
                            return Vec3(p.x + shift.x, p.y + shift.y, p.z + shift.z)
                        }
                        addQuad(
                            corners = listOf(out(su0, sv0), out(su1, sv0), out(su1, sv1), out(su0, sv1)),
                            normal = normal,
                            fill = Color(stickerColor.argb.toInt()),
                        )
                    }
                }
            }

            // Coordinate frame matches TrainerCubeEngine exactly:
            // +Y = U, +X = R, +Z = F
            buildFace(TrainerFace.U, Vec3(0f, 1f, 0f)) { u, v -> Vec3(u, 1f, -v) }
            buildFace(TrainerFace.D, Vec3(0f, -1f, 0f)) { u, v -> Vec3(u, -1f, v) }
            buildFace(TrainerFace.F, Vec3(0f, 0f, 1f)) { u, v -> Vec3(u, v, 1f) }
            buildFace(TrainerFace.B, Vec3(0f, 0f, -1f)) { u, v -> Vec3(-u, v, -1f) }
            buildFace(TrainerFace.R, Vec3(1f, 0f, 0f)) { u, v -> Vec3(1f, v, -u) }
            buildFace(TrainerFace.L, Vec3(-1f, 0f, 0f)) { u, v -> Vec3(-1f, v, u) }

            quads.sortBy { it.depth }
            val stroke = Stroke(width = 1.2f)
            val path = Path()
            for (q in quads) {
                path.reset()
                path.moveTo(q.points[0].x, q.points[0].y)
                path.lineTo(q.points[1].x, q.points[1].y)
                path.lineTo(q.points[2].x, q.points[2].y)
                path.lineTo(q.points[3].x, q.points[3].y)
                path.close()
                drawPath(path, color = q.fill)
                drawPath(path, color = Color(0xFF0A0A10L), style = stroke)
            }
        }
    }
}
