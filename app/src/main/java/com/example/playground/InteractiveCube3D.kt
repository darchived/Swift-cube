package com.example.playground

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.ParsedCubeMove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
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
    val progress: Float = 0f,
    val durationMs: Long = 0L,
)

data class CameraState(
    val yawDeg: Float = -36f,
    val pitchDeg: Float = 28f,
    val zoom: Float = 1.0f,
)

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
    showFaceLabels: Boolean = false,
    guideMove: ParsedCubeMove? = null,
    unrelatedPiecesMode: UnrelatedPiecesMode = UnrelatedPiecesMode.NORMAL,
    focusKind: CubeFocusKind = CubeFocusKind.NONE,
    onGestureMove: ((ParsedCubeMove) -> Unit)? = null,
) {
    // Local vsync-driven Animatable eliminates ViewModel 16ms StateFlow frame-loop recompositions.
    val localAnimProgress = remember { Animatable(1f) }
    LaunchedEffect(activeAnimation?.id, activeAnimation?.durationMs) {
        val anim = activeAnimation
        if (anim != null && anim.durationMs > 0L) {
            localAnimProgress.snapTo(0f)
            localAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = anim.durationMs.toInt().coerceIn(40, 1200),
                    easing = FastOutSlowInEasing,
                ),
            )
        } else {
            localAnimProgress.snapTo(1f)
        }
    }

    // Local draw-phase camera state avoids full-screen recompositions while dragging or pinching.
    var liveYawDeg by remember { mutableFloatStateOf(cameraState.yawDeg) }
    var livePitchDeg by remember { mutableFloatStateOf(cameraState.pitchDeg) }
    var liveZoom by remember { mutableFloatStateOf(cameraState.zoom) }

    LaunchedEffect(cameraState.yawDeg, cameraState.pitchDeg, cameraState.zoom) {
        if (abs(liveYawDeg - cameraState.yawDeg) > 0.01f) liveYawDeg = cameraState.yawDeg
        if (abs(livePitchDeg - cameraState.pitchDeg) > 0.01f) livePitchDeg = cameraState.pitchDeg
        if (abs(liveZoom - cameraState.zoom) > 0.002f) liveZoom = cameraState.zoom
    }

    val frameBuffer = remember { CubeRenderFrameBuffer() }
    val appearanceCache = remember(appearance) { CubeAppearanceCache(appearance) }

    val gapForSize = remember(cubeState.size, appearance.stickerStyle, appearance.stickerSpacing) {
        (appearance.effectiveStickerSpacing() * (2f / cubeState.size)).coerceAtLeast(0.008f)
    }
    val meshTemplate = remember(cubeState.size, gapForSize) {
        CubeMeshTemplate(cubeState.size, gapForSize)
    }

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

    val backgroundModifier = remember(
        appearance.backgroundMode,
        appearance.backgroundColorHex,
        appearance.gradientStartHex,
        appearance.gradientEndHex,
    ) {
        when (appearance.backgroundMode) {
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
    }

    val currentMode by rememberUpdatedState(interactionMode)
    val currentTurnEnabled by rememberUpdatedState(appearance.turnGesturesEnabled)
    val currentOnGestureMove by rememberUpdatedState(onGestureMove)
    val currentOnCameraChanged by rememberUpdatedState(onCameraChanged)
    val currentCubeSize by rememberUpdatedState(cubeState.size)
    val currentAnim by rememberUpdatedState(activeAnimation)

    val density = LocalDensity.current
    val n = cubeState.size
    val borderPx = remember(appearance.effectiveBorderWidth(), n, density) {
        if (appearance.effectiveBorderWidth() > 0f) {
            with(density) { (appearance.effectiveBorderWidth() * (1f / n.coerceAtLeast(2) + 0.45f)).dp.toPx() }
        } else {
            0f
        }
    }
    val highlightOuterPx = remember(density) { with(density) { 3.2.dp.toPx() } }
    val highlightInnerPx = remember(density) { with(density) { 1.6.dp.toPx() } }
    val overlayColor = remember(appearance.backgroundOverlayAlpha) {
        Color.Black.copy(alpha = appearance.backgroundOverlayAlpha)
    }
    val guidePath = remember { Path() }
    val arrowStrokeOuter = remember(density) {
        Stroke(width = with(density) { 5.2.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val arrowStrokeInner = remember(density) {
        Stroke(width = with(density) { 2.8.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val badgeRadiusPx = remember(density) { with(density) { 11.5.dp.toPx() } }
    val badgeRingStroke = remember(density) { Stroke(width = with(density) { 1.2.dp.toPx() }) }
    val textMeasurer = rememberTextMeasurer()
    val accentColor = MaterialTheme.colorScheme.primary
    val badgeSurfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val badgeContentColor = MaterialTheme.colorScheme.onSurface
    val badgeAccentTextColor = MaterialTheme.colorScheme.onPrimary
    val faceLabelStyle = remember {
        TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
    val measuredFaceLayouts = remember(textMeasurer, faceLabelStyle) {
        CubeFace.entries.map { face ->
            textMeasurer.measure(text = face.notationChar.toString(), style = faceLabelStyle)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(backgroundModifier)
            // Keyed on Unit so rapid consecutive turns never cancel/drop an active pointer stream!
            .pointerInput(Unit) {
                val turnThresholdPx = 22.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var accumulatedDrag = Offset.Zero
                    var gestureFired = false
                    var hitSticker: PooledStickerHit? = null
                    var cameraMutated = false

                    val animNow = currentAnim
                    val animActive = animNow != null && (
                        (animNow.durationMs > 0L && localAnimProgress.value < 0.999f) ||
                            (animNow.durationMs <= 0L)
                        )
                    if (currentMode == CubeInteractionMode.TURN &&
                        currentTurnEnabled &&
                        currentOnGestureMove != null &&
                        !animActive
                    ) {
                        hitSticker = frameBuffer.findHit(startPos.x, startPos.y)
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) {
                            if (cameraMutated) {
                                currentOnCameraChanged(
                                    CameraState(
                                        yawDeg = liveYawDeg,
                                        pitchDeg = livePitchDeg,
                                        zoom = liveZoom,
                                    ),
                                )
                            }
                            break
                        }

                        if (pressedCount >= 2) {
                            val zoomFactor = event.calculateZoom()
                            if (abs(zoomFactor - 1f) > 0.004f) {
                                liveZoom = (liveZoom * zoomFactor).coerceIn(0.65f, 1.65f)
                                cameraMutated = true
                                event.changes.forEach { it.consume() }
                            }
                            hitSticker = null
                        } else {
                            val change = event.changes.first()
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                if (hitSticker != null && !gestureFired) {
                                    accumulatedDrag += delta
                                    val dist = sqrt(accumulatedDrag.x * accumulatedDrag.x + accumulatedDrag.y * accumulatedDrag.y)
                                    if (dist >= turnThresholdPx) {
                                        val move = resolvePooledFaceTurnMove(
                                            hit = hitSticker,
                                            dragX = accumulatedDrag.x,
                                            dragY = accumulatedDrag.y,
                                            cubeSize = currentCubeSize,
                                        )
                                        if (move != null) {
                                            gestureFired = true
                                            currentOnGestureMove?.invoke(move)
                                        }
                                    }
                                    change.consume()
                                } else if (hitSticker == null) {
                                    liveYawDeg += delta.x * 0.48f
                                    livePitchDeg = (livePitchDeg + delta.y * 0.42f).coerceIn(-85f, 85f)
                                    cameraMutated = true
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
                    .background(overlayColor),
            )
        }

        val activeStateForMask = if (activeAnimation != null && activeAnimation.durationMs > 0L) activeAnimation.baseState else cubeState
        val focusMask = remember(activeStateForMask, unrelatedPiecesMode, focusKind) {
            CubeFocusMask.computeVisibleMask(activeStateForMask, unrelatedPiecesMode, focusKind)
        }
        val focusMaskCurrent = remember(cubeState, unrelatedPiecesMode, focusKind) {
            CubeFocusMask.computeVisibleMask(cubeState, unrelatedPiecesMode, focusKind)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val anim = activeAnimation
            val animProgress = when {
                anim == null -> 1f
                anim.durationMs > 0L -> localAnimProgress.value
                else -> anim.progress
            }
            val animatingNow = anim != null && animProgress < 0.999f
            val stateToDraw = if (animatingNow) anim!!.baseState else cubeState
            val moveToDraw = if (animatingNow) anim!!.move else null

            val drawMesh = if (stateToDraw.size == meshTemplate.cubeSize) {
                meshTemplate
            } else {
                CubeMeshTemplate(
                    stateToDraw.size,
                    (appearance.effectiveStickerSpacing() * (2f / stateToDraw.size)).coerceAtLeast(0.008f),
                )
            }

            val activeMask = if (animatingNow) focusMask else focusMaskCurrent
            frameBuffer.ensureStrokes(borderPx, highlightOuterPx, highlightInnerPx)
            frameBuffer.populateFrame(
                mesh = drawMesh,
                cubeState = stateToDraw,
                appearanceCache = appearanceCache,
                yawDeg = liveYawDeg,
                pitchDeg = livePitchDeg,
                zoom = liveZoom,
                viewportWidth = size.width,
                viewportHeight = size.height,
                animMove = moveToDraw,
                animProgress = animProgress,
                recordHits = currentOnGestureMove != null && !animatingNow,
                stickerVisibleMask = activeMask,
            )
            frameBuffer.drawToScope(
                scope = this,
                appearanceCache = appearanceCache,
                highlightedFaceIdx = highlightedFace?.index ?: -1,
                showShadow = appearance.showShadow,
                zoom = liveZoom,
            )

            if (guideMove != null) {
                val samples = 14
                var prevX = 0f
                var prevY = 0f
                var tipX = 0f
                var tipY = 0f
                guidePath.reset()
                for (i in 0..samples) {
                    val frac = i / samples.toFloat()
                    val (wx, wy, wz) = Cube3DOverlayMath.guideArcWorldPoint(
                        move = guideMove,
                        cubeSize = stateToDraw.size,
                        fraction = frac,
                    )
                    val pt = Cube3DOverlayMath.projectPoint(
                        wx = wx,
                        wy = wy,
                        wz = wz,
                        yawDeg = liveYawDeg,
                        pitchDeg = livePitchDeg,
                        zoom = liveZoom,
                        viewportWidth = size.width,
                        viewportHeight = size.height,
                    )
                    if (i == 0) {
                        guidePath.moveTo(pt.screenX, pt.screenY)
                    } else {
                        guidePath.lineTo(pt.screenX, pt.screenY)
                    }
                    if (i == samples - 1) {
                        prevX = pt.screenX
                        prevY = pt.screenY
                    } else if (i == samples) {
                        tipX = pt.screenX
                        tipY = pt.screenY
                    }
                }
                drawPath(guidePath, color = Color.Black.copy(alpha = 0.72f), style = arrowStrokeOuter)
                drawPath(guidePath, color = accentColor, style = arrowStrokeInner)

                val angleRad = atan2((tipY - prevY).toDouble(), (tipX - prevX).toDouble())
                val headLen = 11.dp.toPx()
                val wingAngle = 0.52
                val leftX = tipX - (headLen * cos(angleRad - wingAngle)).toFloat()
                val leftY = tipY - (headLen * sin(angleRad - wingAngle)).toFloat()
                val rightX = tipX - (headLen * cos(angleRad + wingAngle)).toFloat()
                val rightY = tipY - (headLen * sin(angleRad + wingAngle)).toFloat()
                guidePath.reset()
                guidePath.moveTo(leftX, leftY)
                guidePath.lineTo(tipX, tipY)
                guidePath.lineTo(rightX, rightY)
                drawPath(guidePath, color = Color.Black.copy(alpha = 0.72f), style = arrowStrokeOuter)
                drawPath(guidePath, color = accentColor, style = arrowStrokeInner)
            }

            if (showFaceLabels) {
                val faces = CubeFace.entries
                for (fIdx in faces.indices) {
                    val face = faces[fIdx]
                    val (wx, wy, wz) = Cube3DOverlayMath.faceAnchorWorldCoords(face)
                    val pt = Cube3DOverlayMath.projectPoint(
                        wx = wx,
                        wy = wy,
                        wz = wz,
                        yawDeg = liveYawDeg,
                        pitchDeg = livePitchDeg,
                        zoom = liveZoom,
                        viewportWidth = size.width,
                        viewportHeight = size.height,
                    )
                    val isFront = pt.cameraZ > -0.15f
                    val isEmphasized = highlightedFace == face || guideMove?.axis == face.notationChar
                    val alpha = when {
                        isEmphasized -> 0.98f
                        isFront -> 0.90f
                        else -> 0.38f
                    }
                    val fillColor = if (isEmphasized) accentColor else badgeSurfaceColor
                    val labelColor = if (isEmphasized) badgeAccentTextColor else badgeContentColor
                    val center = Offset(pt.screenX, pt.screenY)
                    drawCircle(
                        color = fillColor.copy(alpha = alpha),
                        radius = badgeRadiusPx,
                        center = center,
                    )
                    drawCircle(
                        color = labelColor.copy(alpha = alpha * 0.55f),
                        radius = badgeRadiusPx,
                        center = center,
                        style = badgeRingStroke,
                    )
                    val layout = measuredFaceLayouts[fIdx]
                    drawText(
                        textLayoutResult = layout,
                        color = labelColor.copy(alpha = alpha),
                        topLeft = Offset(
                            pt.screenX - layout.size.width * 0.5f,
                            pt.screenY - layout.size.height * 0.5f,
                        ),
                    )
                }
            }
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
    unrelatedPiecesMode: UnrelatedPiecesMode = UnrelatedPiecesMode.NORMAL,
    focusKind: CubeFocusKind = CubeFocusKind.NONE,
) {
    val appearanceCache = remember(appearance) { CubeAppearanceCache(appearance) }
    val focusMask = remember(cubeState, unrelatedPiecesMode, focusKind) {
        CubeFocusMask.computeVisibleMask(cubeState, unrelatedPiecesMode, focusKind)
    }
    val maskedBlackColor = remember { Color(CubeFocusMask.MASKED_BLACK_COLOR_ARGB) }
    val density = LocalDensity.current
    val borderStroke = remember(appearance.effectiveBorderWidth(), density) {
        if (appearance.effectiveBorderWidth() > 0f) {
            Stroke(width = with(density) { (appearance.effectiveBorderWidth() * 0.6f).dp.toPx() })
        } else {
            null
        }
    }
    val hlOuter = remember(density) { Stroke(width = with(density) { 3.dp.toPx() }) }
    val hlInner = remember(density) { Stroke(width = with(density) { 1.4.dp.toPx() }) }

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
        val cornerRad = CornerRadius(corner, corner)
        val stickerDrawSize = Size(
            (stickerSize - inset * 2f).coerceAtLeast(1f),
            (stickerSize - inset * 2f).coerceAtLeast(1f),
        )

        val gxByFace = intArrayOf(1, 2, 1, 1, 0, 3) // U, R, F, D, L, B
        val gyByFace = intArrayOf(0, 1, 1, 2, 1, 1)

        for (face in CubeFace.entries) {
            val fx = originX + gxByFace[face.index] * (faceSize + gap)
            val fy = originY + gyByFace[face.index] * (faceSize + gap)
            drawRoundRect(
                color = appearanceCache.bodyColor,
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
                    style = hlOuter,
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(fx - 4f, fy - 4f),
                    size = Size(faceSize + 8f, faceSize + 8f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = hlInner,
                )
            }
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val isVisible = focusMask == null || focusMask[face.index * (n * n) + r * n + c]
                    val color = if (isVisible) {
                        appearanceCache.stickerColors[cubeState.getSticker(face, r, c).ordinal]
                    } else {
                        maskedBlackColor
                    }
                    val tl = Offset(fx + c * stickerSize + inset, fy + r * stickerSize + inset)
                    drawRoundRect(
                        color = color,
                        topLeft = tl,
                        size = stickerDrawSize,
                        cornerRadius = cornerRad,
                    )
                    if (borderStroke != null) {
                        drawRoundRect(
                            color = appearanceCache.borderColor,
                            topLeft = tl,
                            size = stickerDrawSize,
                            cornerRadius = cornerRad,
                            style = borderStroke,
                        )
                    }
                }
            }
        }
    }
}
