package com.example.playground

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class CubeInteractionMode(val label: String) {
    ORBIT("Orbit"),
    TURN("Turn"),
}

data class ActiveTurnAnimation(
    val id: Long,
    val baseState: CubeState,
    val move: ParsedCubeMove,
    val progress: Float, // 0f -> 1f
)

data class CameraState(
    val yawDeg: Float = -36f,
    val pitchDeg: Float = 28f,
    val zoom: Float = 1.0f,
)

private data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(s: Float): Vec3 = Vec3(x * s, y * s, z * s)
    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z
    fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x,
    )
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z)
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
    }
}

private data class ProjectedStickerHit(
    val face: CubeFace,
    val row: Int,
    val col: Int,
    val points2D: List<Offset>,
    val rowAxis2D: Offset,
    val colAxis2D: Offset,
    val depth: Float,
)

private data class RenderQuad(
    val points: List<Vec3>,
    val color: Color,
    val borderColor: Color?,
    val borderStrokeWidth: Float,
    val cornerFraction: Float,
    val depth: Float,
    val hitFace: CubeFace? = null,
    val hitRow: Int = -1,
    val hitCol: Int = -1,
    val hitRowDir3D: Vec3? = null,
    val hitColDir3D: Vec3? = null,
)

private fun rotateAroundWorldAxis(v: Vec3, axis: Char, rad: Float): Vec3 {
    val c = cos(rad)
    val s = sin(rad)
    return when (axis) {
        'X' -> Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c)
        'Y' -> Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c)
        'Z' -> Vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z)
        else -> v
    }
}

private fun rotateCamera(v: Vec3, cosY: Float, sinY: Float, cosP: Float, sinP: Float): Vec3 {
    val x1 = v.x * cosY + v.z * sinY
    val z1 = -v.x * sinY + v.z * cosY
    val y2 = v.y * cosP - z1 * sinP
    val z2 = v.y * sinP + z1 * cosP
    return Vec3(x1, y2, z2)
}

private fun applyLighting(base: Color, rotatedNormal: Vec3, preset: CubeLightingPreset, intensity: Float): Color {
    if (preset == CubeLightingPreset.FLAT || intensity <= 0.01f) return base
    val keyDir = when (preset) {
        CubeLightingPreset.HIGH_CONTRAST -> Vec3(0.45f, 0.72f, 0.53f).normalized()
        CubeLightingPreset.SOFT -> Vec3(-0.35f, 0.55f, 0.75f).normalized()
        else -> Vec3(0.32f, 0.58f, 0.75f).normalized()
    }
    val ndl = rotatedNormal.normalized().dot(keyDir).coerceIn(0f, 1f)
    val shadeStrength = when (preset) {
        CubeLightingPreset.HIGH_CONTRAST -> 0.42f * intensity
        CubeLightingPreset.SOFT -> 0.18f * intensity
        else -> 0.28f * intensity
    }
    val brightness = (1f - shadeStrength) + shadeStrength * (0.28f + 0.72f * ndl)
    return Color(
        red = (base.red * brightness).coerceIn(0f, 1f),
        green = (base.green * brightness).coerceIn(0f, 1f),
        blue = (base.blue * brightness).coerceIn(0f, 1f),
        alpha = base.alpha,
    )
}

private fun pointInConvexQuad(p: Offset, quad: List<Offset>): Boolean {
    if (quad.size != 4) return false
    var hasPos = false
    var hasNeg = false
    for (i in 0 until 4) {
        val a = quad[i]
        val b = quad[(i + 1) % 4]
        val cross = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)
        if (cross > 0.5f) hasPos = true
        if (cross < -0.5f) hasNeg = true
        if (hasPos && hasNeg) return false
    }
    return true
}

/**
 * Resolves a deliberate drag across a cube facelet into an authentic WCA cube move.
 * Uses right-handed geometry: if drag aligns with tangent `d`, rotation axis is `normal × d`.
 */
private fun resolveFaceTurnMove(
    hit: ProjectedStickerHit,
    drag: Offset,
    cubeSize: Int,
): ParsedCubeMove? {
    val len = sqrt(drag.x * drag.x + drag.y * drag.y)
    if (len < 1f) return null
    val unitDrag = Offset(drag.x / len, drag.y / len)

    val rowLen = sqrt(hit.rowAxis2D.x * hit.rowAxis2D.x + hit.rowAxis2D.y * hit.rowAxis2D.y).coerceAtLeast(1e-4f)
    val colLen = sqrt(hit.colAxis2D.x * hit.colAxis2D.x + hit.colAxis2D.y * hit.colAxis2D.y).coerceAtLeast(1e-4f)
    val rUnit = Offset(hit.rowAxis2D.x / rowLen, hit.rowAxis2D.y / rowLen)
    val cUnit = Offset(hit.colAxis2D.x / colLen, hit.colAxis2D.y / colLen)

    val dotRow = unitDrag.x * rUnit.x + unitDrag.y * rUnit.y
    val dotCol = unitDrag.x * cUnit.x + unitDrag.y * cUnit.y
    val moveAlongRow = abs(dotRow) > abs(dotCol)

    // For each face, dragging along +col (left->right) or +row (top->bottom) turns a specific layer.
    val (axis, layerFromPos, clockwise) = when (hit.face) {
        CubeFace.F -> if (moveAlongRow) {
            // Dragging down (+row) on F col c turns right/left column
            val dirDown = dotRow > 0f
            val distFromR = cubeSize - 1 - hit.col
            if (distFromR == 0) Triple('R', 0, !dirDown)
            else if (hit.col == 0) Triple('L', 0, dirDown)
            else Triple('L', hit.col, dirDown)
        } else {
            // Dragging right (+col) on F row r turns U/D row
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
            // Dragging down (+row = toward F) turns R/L
            val dirTowardF = dotRow > 0f
            if (hit.col == cubeSize - 1) Triple('R', 0, !dirTowardF)
            else if (hit.col == 0) Triple('L', 0, dirTowardF)
            else Triple('L', hit.col, dirTowardF)
        } else {
            // Dragging right (+col = toward R) turns B/F
            val dirTowardR = dotCol > 0f
            if (hit.row == 0) Triple('B', 0, !dirTowardR)
            else if (hit.row == cubeSize - 1) Triple('F', 0, dirTowardR)
            else Triple('F', cubeSize - 1 - hit.row, dirTowardR)
        }
        CubeFace.D -> if (moveAlongRow) {
            // Dragging down (+row = toward B) turns R/L
            val dirTowardB = dotRow > 0f
            if (hit.col == cubeSize - 1) Triple('R', 0, !dirTowardB)
            else if (hit.col == 0) Triple('L', 0, dirTowardB)
            else Triple('L', hit.col, dirTowardB)
        } else {
            // Dragging right (+col = toward R) turns F/B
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

private fun buildRoundedPolygonPath(path: Path, pts: List<Offset>, fraction: Float) {
    path.reset()
    val f = fraction.coerceIn(0f, 0.42f)
    if (f <= 0.01f) {
        path.moveTo(pts[0].x, pts[0].y)
        path.lineTo(pts[1].x, pts[1].y)
        path.lineTo(pts[2].x, pts[2].y)
        path.lineTo(pts[3].x, pts[3].y)
        path.close()
        return
    }
    for (i in 0 until 4) {
        val prev = pts[(i + 3) % 4]
        val curr = pts[i]
        val next = pts[(i + 1) % 4]
        val start = Offset(curr.x + (prev.x - curr.x) * f, curr.y + (prev.y - curr.y) * f)
        val end = Offset(curr.x + (next.x - curr.x) * f, curr.y + (next.y - curr.y) * f)
        if (i == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
        path.quadraticTo(curr.x, curr.y, end.x, end.y)
    }
    path.close()
}

@Composable
fun InteractiveCube3D(
    cubeState: CubeState,
    appearance: CubeAppearanceConfig,
    cameraState: CameraState,
    onCameraChanged: (CameraState) -> Unit,
    modifier: Modifier = Modifier,
    interactionMode: CubeInteractionMode = CubeInteractionMode.ORBIT,
    activeAnimation: ActiveTurnAnimation? = null,
    highlightedFace: CubeFace? = null,
    onGestureMove: ((ParsedCubeMove) -> Unit)? = null,
) {
    val renderState = activeAnimation?.baseState ?: cubeState
    val hitsRef = remember { mutableStateOf<List<ProjectedStickerHit>>(emptyList()) }
    var bgBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(appearance.backgroundMode, appearance.backgroundImagePath) {
        bgBitmap = if (appearance.backgroundMode == CubeBackgroundMode.IMAGE &&
            !appearance.backgroundImagePath.isNullOrBlank()
        ) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(appearance.backgroundImagePath)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                }.getOrNull()
            }
        } else {
            null
        }
    }

    val backgroundModifier = when (appearance.backgroundMode) {
        CubeBackgroundMode.SOLID -> Modifier.background(Color(appearance.backgroundColorHex.toInt()))
        CubeBackgroundMode.GRADIENT -> Modifier.background(
            Brush.verticalGradient(
                listOf(
                    Color(appearance.gradientStartHex.toInt()),
                    Color(appearance.gradientEndHex.toInt()),
                ),
            ),
        )
        CubeBackgroundMode.IMAGE,
        CubeBackgroundMode.THEME,
        -> Modifier
    }

    val currentCamera by androidx.compose.runtime.rememberUpdatedState(cameraState)
    val currentMode by androidx.compose.runtime.rememberUpdatedState(interactionMode)
    val currentTurnEnabled by androidx.compose.runtime.rememberUpdatedState(appearance.turnGesturesEnabled)
    val currentOnGestureMove by androidx.compose.runtime.rememberUpdatedState(onGestureMove)
    val currentOnCameraChanged by androidx.compose.runtime.rememberUpdatedState(onCameraChanged)
    val currentCubeSize by androidx.compose.runtime.rememberUpdatedState(renderState.size)
    val isAnimating = activeAnimation != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(backgroundModifier)
            .pointerInput(isAnimating) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var accumulatedDrag = Offset.Zero
                    var gestureFired = false
                    var hitSticker: ProjectedStickerHit? = null

                    if (currentMode == CubeInteractionMode.TURN &&
                        currentTurnEnabled &&
                        currentOnGestureMove != null &&
                        !isAnimating
                    ) {
                        hitSticker = hitsRef.value
                            .asReversed()
                            .firstOrNull { pointInConvexQuad(startPos, it.points2D) }
                    }

                    val turnThresholdPx = 22.dp.toPx()

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) break

                        if (pressedCount >= 2) {
                            val zoomFactor = event.calculateZoom()
                            if (abs(zoomFactor - 1f) > 0.004f) {
                                val nextZoom = (currentCamera.zoom * zoomFactor).coerceIn(0.65f, 1.65f)
                                currentOnCameraChanged(currentCamera.copy(zoom = nextZoom))
                                event.changes.forEach { it.consume() }
                            }
                            hitSticker = null // Pinch switches safely to camera zoom.
                        } else {
                            val change = event.changes.first()
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                if (hitSticker != null && !gestureFired) {
                                    accumulatedDrag += delta
                                    val dist = sqrt(accumulatedDrag.x * accumulatedDrag.x + accumulatedDrag.y * accumulatedDrag.y)
                                    if (dist >= turnThresholdPx) {
                                        val move = resolveFaceTurnMove(hitSticker, accumulatedDrag, currentCubeSize)
                                        if (move != null) {
                                            gestureFired = true
                                            currentOnGestureMove?.invoke(move)
                                        }
                                    }
                                    change.consume()
                                } else if (hitSticker == null) {
                                    val nextYaw = currentCamera.yawDeg + delta.x * 0.48f
                                    val nextPitch = (currentCamera.pitchDeg + delta.y * 0.42f).coerceIn(-85f, 85f)
                                    currentOnCameraChanged(currentCamera.copy(yawDeg = nextYaw, pitchDeg = nextPitch))
                                    change.consume()
                                } else {
                                    change.consume()
                                }
                            }
                        }
                    }
                }
            }
            .testTag("interactive_cube_3d"),
    ) {
        if (appearance.backgroundMode == CubeBackgroundMode.IMAGE && bgBitmap != null) {
            Image(
                bitmap = bgBitmap!!.asImageBitmap(),
                contentDescription = "Cube viewport background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = appearance.backgroundOverlayAlpha)),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val n = renderState.size
            val radYaw = Math.toRadians(cameraState.yawDeg.toDouble()).toFloat()
            val radPitch = Math.toRadians(cameraState.pitchDeg.toDouble()).toFloat()
            val cosY = cos(radYaw)
            val sinY = sin(radYaw)
            val cosP = cos(radPitch)
            val sinP = sin(radPitch)

            val anim = activeAnimation
            val animAngleRad = if (anim != null) {
                Math.toRadians((anim.move.animationAngleDegrees() * anim.progress).toDouble()).toFloat()
            } else {
                0f
            }

            fun transformPoint(p: Vec3, inMovingSlice: Boolean): Vec3 {
                val slicePt = if (inMovingSlice && anim != null) {
                    rotateAroundWorldAxis(p, anim.move.worldAxisChar, animAngleRad)
                } else {
                    p
                }
                return rotateCamera(slicePt, cosY, sinY, cosP, sinP)
            }

            fun transformNormal(normal: Vec3, inMovingSlice: Boolean): Vec3 =
                transformPoint(normal, inMovingSlice)

            val step = 2f / n
            val gap = (appearance.effectiveStickerSpacing() * step).coerceAtLeast(0.008f)
            val bodyColor = Color(appearance.bodyColorHex.toInt())
            val borderColor = if (appearance.effectiveBorderWidth() > 0f) {
                Color(appearance.borderColorHex.toInt())
            } else null
            val borderPx = (appearance.effectiveBorderWidth() * (1f / n.coerceAtLeast(2) + 0.45f)).dp.toPx()
            val rounding = appearance.effectiveStickerRounding()

            val quads = ArrayList<RenderQuad>(12 * n * n + 12)

            fun addQuadIfVisible(
                normal: Vec3,
                p0: Vec3,
                p1: Vec3,
                p2: Vec3,
                p3: Vec3,
                inMovingSlice: Boolean,
                rawColor: Color,
                qBorderColor: Color?,
                qBorderWidth: Float,
                cornerFraction: Float,
                hitFace: CubeFace? = null,
                hitRow: Int = -1,
                hitCol: Int = -1,
                hitRowDir: Vec3? = null,
                hitColDir: Vec3? = null,
            ) {
                val rn = transformNormal(normal, inMovingSlice)
                if (rn.z <= 0.0f) return
                val rp0 = transformPoint(p0, inMovingSlice)
                val rp1 = transformPoint(p1, inMovingSlice)
                val rp2 = transformPoint(p2, inMovingSlice)
                val rp3 = transformPoint(p3, inMovingSlice)
                val avgZ = (rp0.z + rp1.z + rp2.z + rp3.z) * 0.25f
                val litColor = applyLighting(rawColor, rn, appearance.lightingPreset, appearance.lightingIntensity)
                quads.add(
                    RenderQuad(
                        points = listOf(rp0, rp1, rp2, rp3),
                        color = litColor,
                        borderColor = qBorderColor,
                        borderStrokeWidth = qBorderWidth,
                        cornerFraction = cornerFraction,
                        depth = avgZ,
                        hitFace = hitFace,
                        hitRow = hitRow,
                        hitCol = hitCol,
                        hitRowDir3D = if (hitRowDir != null) transformNormal(hitRowDir, inMovingSlice) else null,
                        hitColDir3D = if (hitColDir != null) transformNormal(hitColDir, inMovingSlice) else null,
                    ),
                )
            }

            // Build solid body + sticker quads for every facelet on the cube surface.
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

                    // F (+Z): ix = c, iy = n-1-r, iz = n-1
                    run {
                        val moving = anim?.move?.affectsCubieCoord(c, n - 1 - r, n - 1, n) == true
                        val normal = Vec3(0f, 0f, 1f)
                        val bodyOffset = 0.996f
                        addQuadIfVisible(
                            normal,
                            Vec3(u0, v0, bodyOffset), Vec3(u1, v0, bodyOffset),
                            Vec3(u1, v1, bodyOffset), Vec3(u0, v1, bodyOffset),
                            moving, bodyColor, null, 0f, 0f,
                        )
                        val stickerColor = Color(appearance.colorFor(renderState.getSticker(CubeFace.F, r, c)).toInt())
                        addQuadIfVisible(
                            normal,
                            Vec3(su0, sv0, 1.002f), Vec3(su1, sv0, 1.002f),
                            Vec3(su1, sv1, 1.002f), Vec3(su0, sv1, 1.002f),
                            moving, stickerColor, borderColor, borderPx, rounding,
                            CubeFace.F, r, c, Vec3(0f, -1f, 0f), Vec3(1f, 0f, 0f),
                        )
                    }

                    // B (-Z): ix = n-1-c, iy = n-1-r, iz = 0
                    run {
                        val moving = anim?.move?.affectsCubieCoord(n - 1 - c, n - 1 - r, 0, n) == true
                        val normal = Vec3(0f, 0f, -1f)
                        val bodyOffset = -0.996f
                        addQuadIfVisible(
                            normal,
                            Vec3(-u0, v0, bodyOffset), Vec3(-u1, v0, bodyOffset),
                            Vec3(-u1, v1, bodyOffset), Vec3(-u0, v1, bodyOffset),
                            moving, bodyColor, null, 0f, 0f,
                        )
                        val stickerColor = Color(appearance.colorFor(renderState.getSticker(CubeFace.B, r, c)).toInt())
                        addQuadIfVisible(
                            normal,
                            Vec3(-su0, sv0, -1.002f), Vec3(-su1, sv0, -1.002f),
                            Vec3(-su1, sv1, -1.002f), Vec3(-su0, sv1, -1.002f),
                            moving, stickerColor, borderColor, borderPx, rounding,
                            CubeFace.B, r, c, Vec3(0f, -1f, 0f), Vec3(-1f, 0f, 0f),
                        )
                    }

                    // U (+Y): ix = c, iy = n-1, iz = r
                    run {
                        val moving = anim?.move?.affectsCubieCoord(c, n - 1, r, n) == true
                        val normal = Vec3(0f, 1f, 0f)
                        val uz0 = -1f + r * step
                        val uz1 = -1f + (r + 1) * step
                        val suz0 = uz0 + gap
                        val suz1 = uz1 - gap
                        addQuadIfVisible(
                            normal,
                            Vec3(u0, 0.996f, uz0), Vec3(u1, 0.996f, uz0),
                            Vec3(u1, 0.996f, uz1), Vec3(u0, 0.996f, uz1),
                            moving, bodyColor, null, 0f, 0f,
                        )
                        val stickerColor = Color(appearance.colorFor(renderState.getSticker(CubeFace.U, r, c)).toInt())
                        addQuadIfVisible(
                            normal,
                            Vec3(su0, 1.002f, suz0), Vec3(su1, 1.002f, suz0),
                            Vec3(su1, 1.002f, suz1), Vec3(su0, 1.002f, suz1),
                            moving, stickerColor, borderColor, borderPx, rounding,
                            CubeFace.U, r, c, Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f),
                        )
                    }

                    // D (-Y): ix = c, iy = 0, iz = n-1-r
                    run {
                        val moving = anim?.move?.affectsCubieCoord(c, 0, n - 1 - r, n) == true
                        val normal = Vec3(0f, -1f, 0f)
                        val dz0 = 1f - r * step
                        val dz1 = 1f - (r + 1) * step
                        val sdz0 = dz0 - gap
                        val sdz1 = dz1 + gap
                        addQuadIfVisible(
                            normal,
                            Vec3(u0, -0.996f, dz0), Vec3(u1, -0.996f, dz0),
                            Vec3(u1, -0.996f, dz1), Vec3(u0, -0.996f, dz1),
                            moving, bodyColor, null, 0f, 0f,
                        )
                        val stickerColor = Color(appearance.colorFor(renderState.getSticker(CubeFace.D, r, c)).toInt())
                        addQuadIfVisible(
                            normal,
                            Vec3(su0, -1.002f, sdz0), Vec3(su1, -1.002f, sdz0),
                            Vec3(su1, -1.002f, sdz1), Vec3(su0, -1.002f, sdz1),
                            moving, stickerColor, borderColor, borderPx, rounding,
                            CubeFace.D, r, c, Vec3(0f, 0f, -1f), Vec3(1f, 0f, 0f),
                        )
                    }

                    // R (+X): ix = n-1, iy = n-1-r, iz = n-1-c
                    run {
                        val moving = anim?.move?.affectsCubieCoord(n - 1, n - 1 - r, n - 1 - c, n) == true
                        val normal = Vec3(1f, 0f, 0f)
                        val rz0 = 1f - c * step
                        val rz1 = 1f - (c + 1) * step
                        val srz0 = rz0 - gap
                        val srz1 = rz1 + gap
                        addQuadIfVisible(
                            normal,
                            Vec3(0.996f, v0, rz0), Vec3(0.996f, v0, rz1),
                            Vec3(0.996f, v1, rz1), Vec3(0.996f, v1, rz0),
                            moving, bodyColor, null, 0f, 0f,
                        )
                        val stickerColor = Color(appearance.colorFor(renderState.getSticker(CubeFace.R, r, c)).toInt())
                        addQuadIfVisible(
                            normal,
                            Vec3(1.002f, sv0, srz0), Vec3(1.002f, sv0, srz1),
                            Vec3(1.002f, sv1, srz1), Vec3(1.002f, sv1, srz0),
                            moving, stickerColor, borderColor, borderPx, rounding,
                            CubeFace.R, r, c, Vec3(0f, -1f, 0f), Vec3(0f, 0f, -1f),
                        )
                    }

                    // L (-X): ix = 0, iy = n-1-r, iz = c
                    run {
                        val moving = anim?.move?.affectsCubieCoord(0, n - 1 - r, c, n) == true
                        val normal = Vec3(-1f, 0f, 0f)
                        val lz0 = -1f + c * step
                        val lz1 = -1f + (c + 1) * step
                        val slz0 = lz0 + gap
                        val slz1 = lz1 - gap
                        addQuadIfVisible(
                            normal,
                            Vec3(-0.996f, v0, lz0), Vec3(-0.996f, v0, lz1),
                            Vec3(-0.996f, v1, lz1), Vec3(-0.996f, v1, lz0),
                            moving, bodyColor, null, 0f, 0f,
                        )
                        val stickerColor = Color(appearance.colorFor(renderState.getSticker(CubeFace.L, r, c)).toInt())
                        addQuadIfVisible(
                            normal,
                            Vec3(-1.002f, sv0, slz0), Vec3(-1.002f, sv0, slz1),
                            Vec3(-1.002f, sv1, slz1), Vec3(-1.002f, sv1, slz0),
                            moving, stickerColor, borderColor, borderPx, rounding,
                            CubeFace.L, r, c, Vec3(0f, -1f, 0f), Vec3(0f, 0f, 1f),
                        )
                    }
                }
            }

            // Internal dark cut-plane caps when a layer rotates mid-animation so no hollow gap shows.
            if (anim != null && !anim.move.isRotation && anim.progress > 0.01f && anim.progress < 0.99f) {
                val capColor = Color(
                    red = (bodyColor.red * 0.85f).coerceIn(0f, 1f),
                    green = (bodyColor.green * 0.85f).coerceIn(0f, 1f),
                    blue = (bodyColor.blue * 0.85f).coerceIn(0f, 1f),
                )
                val axisChar = anim.move.worldAxisChar
                val cutPlanes = buildSet {
                    val range = anim.move.startLayer until (anim.move.startLayer + anim.move.layerCount)
                    val lo = when (anim.move.axis) {
                        'R', 'U', 'F' -> n - range.last - 1
                        else -> range.first
                    }
                    val hi = when (anim.move.axis) {
                        'R', 'U', 'F' -> n - range.first
                        else -> range.last + 1
                    }
                    if (lo > 0) add(lo)
                    if (hi < n) add(hi)
                }
                cutPlanes.forEach { planeIdx ->
                    val coord = -1f + planeIdx * step
                    val c0 = -0.995f
                    val c1 = 0.995f
                    for (isMoving in listOf(false, true)) {
                        when (axisChar) {
                            'X' -> {
                                addQuadIfVisible(
                                    Vec3(1f, 0f, 0f),
                                    Vec3(coord, c1, c1), Vec3(coord, c1, c0),
                                    Vec3(coord, c0, c0), Vec3(coord, c0, c1),
                                    isMoving, capColor, null, 0f, 0f,
                                )
                                addQuadIfVisible(
                                    Vec3(-1f, 0f, 0f),
                                    Vec3(coord, c1, c0), Vec3(coord, c1, c1),
                                    Vec3(coord, c0, c1), Vec3(coord, c0, c0),
                                    isMoving, capColor, null, 0f, 0f,
                                )
                            }
                            'Y' -> {
                                addQuadIfVisible(
                                    Vec3(0f, 1f, 0f),
                                    Vec3(c0, coord, c0), Vec3(c1, coord, c0),
                                    Vec3(c1, coord, c1), Vec3(c0, coord, c1),
                                    isMoving, capColor, null, 0f, 0f,
                                )
                                addQuadIfVisible(
                                    Vec3(0f, -1f, 0f),
                                    Vec3(c0, coord, c1), Vec3(c1, coord, c1),
                                    Vec3(c1, coord, c0), Vec3(c0, coord, c0),
                                    isMoving, capColor, null, 0f, 0f,
                                )
                            }
                            'Z' -> {
                                addQuadIfVisible(
                                    Vec3(0f, 0f, 1f),
                                    Vec3(c0, c1, coord), Vec3(c1, c1, coord),
                                    Vec3(c1, c0, coord), Vec3(c0, c0, coord),
                                    isMoving, capColor, null, 0f, 0f,
                                )
                                addQuadIfVisible(
                                    Vec3(0f, 0f, -1f),
                                    Vec3(c1, c1, coord), Vec3(c0, c1, coord),
                                    Vec3(c0, c0, coord), Vec3(c1, c0, coord),
                                    isMoving, capColor, null, 0f, 0f,
                                )
                            }
                        }
                    }
                }
            }

            quads.sortBy { it.depth }

            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseScale = minOf(size.width, size.height) * 0.255f * cameraState.zoom.coerceIn(0.65f, 1.65f)
            val cameraDist = 5.6f

            // Grounded contact shadow ellipse beneath the cube (subtle, zero neon/glow).
            if (appearance.showShadow) {
                val shadowW = baseScale * 2.15f
                val shadowH = baseScale * 0.42f
                val shadowTop = cy + baseScale * 1.48f
                if (shadowTop < size.height) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(cx, shadowTop + shadowH * 0.5f),
                            radius = (shadowW * 0.55f).coerceAtLeast(1f),
                        ),
                        topLeft = Offset(cx - shadowW / 2f, shadowTop),
                        size = Size(shadowW, shadowH),
                    )
                }
            }

            fun project(v: Vec3): Offset {
                val factor = cameraDist / (cameraDist - v.z).coerceAtLeast(0.8f)
                return Offset(cx + v.x * baseScale * factor, cy - v.y * baseScale * factor)
            }

            val path = Path()
            val newHits = ArrayList<ProjectedStickerHit>(3 * n * n)

            quads.forEach { q ->
                val pts = q.points.map(::project)
                buildRoundedPolygonPath(path, pts, q.cornerFraction)
                drawPath(path, color = q.color)
                if (q.borderColor != null && q.borderStrokeWidth > 0f) {
                    drawPath(
                        path,
                        color = q.borderColor,
                        style = Stroke(width = q.borderStrokeWidth, join = StrokeJoin.Round),
                    )
                }
                if (q.hitFace != null && highlightedFace == q.hitFace) {
                    val outerStroke = 3.2.dp.toPx()
                    val innerStroke = 1.6.dp.toPx()
                    drawPath(
                        path,
                        color = Color.Black.copy(alpha = 0.85f),
                        style = Stroke(width = outerStroke, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path,
                        color = Color.White.copy(alpha = 0.95f),
                        style = Stroke(width = innerStroke, join = StrokeJoin.Round),
                    )
                }
                if (q.hitFace != null && q.hitRowDir3D != null && q.hitColDir3D != null) {
                    val r2d = Offset(q.hitRowDir3D.x, -q.hitRowDir3D.y)
                    val c2d = Offset(q.hitColDir3D.x, -q.hitColDir3D.y)
                    newHits.add(
                        ProjectedStickerHit(
                            face = q.hitFace,
                            row = q.hitRow,
                            col = q.hitCol,
                            points2D = pts,
                            rowAxis2D = r2d,
                            colAxis2D = c2d,
                            depth = q.depth,
                        ),
                    )
                }
            }
            hitsRef.value = newHits
        }
    }
}

/**
 * Styled 2D unfolded net that respects the user's real [CubeAppearanceConfig].
 */
@Composable
fun StyledCubeDiagram2D(
    cubeState: CubeState,
    appearance: CubeAppearanceConfig,
    modifier: Modifier = Modifier,
    highlightedFace: CubeFace? = null,
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("playground_diagram_2d"),
    ) {
        val n = cubeState.size
        val padding = 10.dp.toPx()
        val gap = 6.dp.toPx()
        val availW = (size.width - padding * 2 - gap * 3).coerceAtLeast(1f)
        val availH = (size.height - padding * 2 - gap * 2).coerceAtLeast(1f)
        val faceSize = minOf(availW / 4f, availH / 3f)
        val totalW = faceSize * 4f + gap * 3f
        val totalH = faceSize * 3f + gap * 2f
        val originX = (size.width - totalW) / 2f
        val originY = (size.height - totalH) / 2f
        val stickerSize = faceSize / n
        val inset = (stickerSize * appearance.effectiveStickerSpacing()).coerceAtLeast(0.5f)
        val corner = stickerSize * appearance.effectiveStickerRounding()
        val bodyColor = Color(appearance.bodyColorHex.toInt())
        val borderColor = Color(appearance.borderColorHex.toInt())
        val borderStroke = if (appearance.effectiveBorderWidth() > 0f) {
            Stroke(width = (appearance.effectiveBorderWidth() * 0.6f).dp.toPx())
        } else null

        val placements = listOf(
            Triple(CubeFace.U, 1, 0),
            Triple(CubeFace.L, 0, 1),
            Triple(CubeFace.F, 1, 1),
            Triple(CubeFace.R, 2, 1),
            Triple(CubeFace.B, 3, 1),
            Triple(CubeFace.D, 1, 2),
        )

        placements.forEach { (face, gx, gy) ->
            val fx = originX + gx * (faceSize + gap)
            val fy = originY + gy * (faceSize + gap)
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(fx - 1.5f, fy - 1.5f),
                size = Size(faceSize + 3f, faceSize + 3f),
                cornerRadius = CornerRadius(4f, 4f),
            )
            if (highlightedFace == face) {
                drawRoundRect(
                    color = Color.Black,
                    topLeft = Offset(fx - 4f, fy - 4f),
                    size = Size(faceSize + 8f, faceSize + 8f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 3.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(fx - 4f, fy - 4f),
                    size = Size(faceSize + 8f, faceSize + 8f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val color = Color(appearance.colorFor(cubeState.getSticker(face, r, c)).toInt())
                    val tl = Offset(fx + c * stickerSize + inset, fy + r * stickerSize + inset)
                    val sz = Size(
                        (stickerSize - inset * 2f).coerceAtLeast(1f),
                        (stickerSize - inset * 2f).coerceAtLeast(1f),
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = tl,
                        size = sz,
                        cornerRadius = CornerRadius(corner, corner),
                    )
                    if (borderStroke != null) {
                        drawRoundRect(
                            color = borderColor,
                            topLeft = tl,
                            size = sz,
                            cornerRadius = CornerRadius(corner, corner),
                            style = borderStroke,
                        )
                    }
                }
            }
        }
    }
}
