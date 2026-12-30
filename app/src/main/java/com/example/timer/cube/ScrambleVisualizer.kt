package com.example.timer.cube

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.personalization.applyUiStyleBlend
import com.example.timer.model.CubeEvent
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.cos
import kotlin.math.sin

enum class ScramblePreviewMode(val storageKey: String, val label: String) {
    TWO_D("2d", "2D"),
    THREE_D("3d", "3D"),
    ;

    companion object {
        fun fromKey(key: String?): ScramblePreviewMode =
            entries.firstOrNull { it.storageKey == key } ?: TWO_D
    }
}

/**
 * Unfolded 2D cross net (U top, L F R B middle, D bottom) rendered directly from [CubeState].
 */
@Composable
fun ScrambleDiagram2D(
    cubeState: CubeState,
    modifier: Modifier = Modifier,
) {
    val gridBorder = Color(0xFF1A1A1A)
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("scramble_diagram_2d"),
    ) {
        val n = cubeState.size
        val padding = 6.dp.toPx()
        val gap = 4.dp.toPx()
        val availW = (size.width - padding * 2 - gap * 3).coerceAtLeast(1f)
        val availH = (size.height - padding * 2 - gap * 2).coerceAtLeast(1f)
        val faceSize = minOf(availW / 4f, availH / 3f)
        val totalW = faceSize * 4f + gap * 3f
        val totalH = faceSize * 3f + gap * 2f
        val originX = (size.width - totalW) / 2f
        val originY = (size.height - totalH) / 2f
        val stickerSize = faceSize / n
        val inset = (stickerSize * 0.08f).coerceAtLeast(0.6f)
        val corner = (stickerSize * 0.14f).coerceAtLeast(1f)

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
            drawRect(
                color = gridBorder,
                topLeft = Offset(fx - 1f, fy - 1f),
                size = Size(faceSize + 2f, faceSize + 2f),
            )
            for (r in 0 until n) {
                for (c in 0 until n) {
                    val argb = cubeState.getSticker(face, r, c).argb
                    drawRoundRect(
                        color = Color(argb),
                        topLeft = Offset(fx + c * stickerSize + inset, fy + r * stickerSize + inset),
                        size = Size(
                            (stickerSize - inset * 2f).coerceAtLeast(1f),
                            (stickerSize - inset * 2f).coerceAtLeast(1f),
                        ),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
            }
        }
    }
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class Quad3D(
    val points: List<Vec3>,
    val color: Color,
    val depth: Float,
)

/**
 * Lightweight 3D cube preview projected from the real [CubeState] with back-face culling
 * and basic touch-drag view rotation. Full interactive cube manipulation arrives in Phase 3.
 */
@Composable
fun ScramblePreview3D(
    cubeState: CubeState,
    modifier: Modifier = Modifier,
    allowRotation: Boolean = true,
    showResetButton: Boolean = true,
) {
    var yawDeg by remember { mutableFloatStateOf(-36f) }
    var pitchDeg by remember { mutableFloatStateOf(28f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (allowRotation) {
                    Modifier.pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            yawDeg += dragAmount.x * 0.55f
                            pitchDeg = (pitchDeg + dragAmount.y * 0.45f).coerceIn(-80f, 80f)
                        }
                    }
                } else {
                    Modifier
                },
            )
            .testTag("scramble_preview_3d"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val n = cubeState.size
            val radYaw = Math.toRadians(yawDeg.toDouble()).toFloat()
            val radPitch = Math.toRadians(pitchDeg.toDouble()).toFloat()
            val cosY = cos(radYaw)
            val sinY = sin(radYaw)
            val cosP = cos(radPitch)
            val sinP = sin(radPitch)

            fun rotate(v: Vec3): Vec3 {
                // Rotate around Y (yaw)
                val x1 = v.x * cosY + v.z * sinY
                val z1 = -v.x * sinY + v.z * cosY
                // Rotate around X (pitch)
                val y2 = v.y * cosP - z1 * sinP
                val z2 = v.y * sinP + z1 * cosP
                return Vec3(x1, y2, z2)
            }

            // Right-handed coords: +X = R, +Y = U, +Z = F
            val quads = ArrayList<Quad3D>(6 * n * n)
            val gap = 0.06f / n.coerceAtLeast(1)
            val step = 2f / n

            fun addSticker(
                normal: Vec3,
                p0: Vec3,
                p1: Vec3,
                p2: Vec3,
                p3: Vec3,
                color: Color,
            ) {
                val rn = rotate(normal)
                if (rn.z <= 0f) return // back-face cull
                val rp0 = rotate(p0)
                val rp1 = rotate(p1)
                val rp2 = rotate(p2)
                val rp3 = rotate(p3)
                val avgZ = (rp0.z + rp1.z + rp2.z + rp3.z) * 0.25f
                quads.add(Quad3D(listOf(rp0, rp1, rp2, rp3), color, avgZ))
            }

            for (r in 0 until n) {
                for (c in 0 until n) {
                    val u0 = -1f + c * step + gap
                    val u1 = -1f + (c + 1) * step - gap
                    val v0 = 1f - r * step - gap
                    val v1 = 1f - (r + 1) * step + gap

                    // F (+Z): row down (-Y), col right (+X)
                    addSticker(
                        Vec3(0f, 0f, 1f),
                        Vec3(u0, v0, 1f),
                        Vec3(u1, v0, 1f),
                        Vec3(u1, v1, 1f),
                        Vec3(u0, v1, 1f),
                        Color(cubeState.getSticker(CubeFace.F, r, c).argb),
                    )
                    // B (-Z): row down (-Y), col right is -X
                    addSticker(
                        Vec3(0f, 0f, -1f),
                        Vec3(-u0, v0, -1f),
                        Vec3(-u1, v0, -1f),
                        Vec3(-u1, v1, -1f),
                        Vec3(-u0, v1, -1f),
                        Color(cubeState.getSticker(CubeFace.B, r, c).argb),
                    )
                    // U (+Y): row down is +Z, col right is +X
                    val uz0 = -1f + r * step + gap
                    val uz1 = -1f + (r + 1) * step - gap
                    addSticker(
                        Vec3(0f, 1f, 0f),
                        Vec3(u0, 1f, uz0),
                        Vec3(u1, 1f, uz0),
                        Vec3(u1, 1f, uz1),
                        Vec3(u0, 1f, uz1),
                        Color(cubeState.getSticker(CubeFace.U, r, c).argb),
                    )
                    // D (-Y): row down is -Z, col right is +X
                    val dz0 = 1f - r * step - gap
                    val dz1 = 1f - (r + 1) * step + gap
                    addSticker(
                        Vec3(0f, -1f, 0f),
                        Vec3(u0, -1f, dz0),
                        Vec3(u1, -1f, dz0),
                        Vec3(u1, -1f, dz1),
                        Vec3(u0, -1f, dz1),
                        Color(cubeState.getSticker(CubeFace.D, r, c).argb),
                    )
                    // R (+X): row down is -Y, col right is -Z
                    val rz0 = 1f - c * step - gap
                    val rz1 = 1f - (c + 1) * step + gap
                    addSticker(
                        Vec3(1f, 0f, 0f),
                        Vec3(1f, v0, rz0),
                        Vec3(1f, v0, rz1),
                        Vec3(1f, v1, rz1),
                        Vec3(1f, v1, rz0),
                        Color(cubeState.getSticker(CubeFace.R, r, c).argb),
                    )
                    // L (-X): row down is -Y, col right is +Z
                    val lz0 = -1f + c * step + gap
                    val lz1 = -1f + (c + 1) * step - gap
                    addSticker(
                        Vec3(-1f, 0f, 0f),
                        Vec3(-1f, v0, lz0),
                        Vec3(-1f, v0, lz1),
                        Vec3(-1f, v1, lz1),
                        Vec3(-1f, v1, lz0),
                        Color(cubeState.getSticker(CubeFace.L, r, c).argb),
                    )
                }
            }

            quads.sortBy { it.depth }

            val cx = size.width / 2f
            val cy = size.height / 2f
            val scale = minOf(size.width, size.height) * 0.29f
            val cameraDist = 5.6f
            val outlineColor = Color(0xFF121212)
            val stroke = Stroke(width = (1.6f / n.coerceAtLeast(2) + 0.9f).dp.toPx())

            fun project(v: Vec3): Offset {
                val factor = cameraDist / (cameraDist - v.z)
                return Offset(cx + v.x * scale * factor, cy - v.y * scale * factor)
            }

            val path = Path()
            quads.forEach { q ->
                val pts = q.points.map(::project)
                path.reset()
                path.moveTo(pts[0].x, pts[0].y)
                path.lineTo(pts[1].x, pts[1].y)
                path.lineTo(pts[2].x, pts[2].y)
                path.lineTo(pts[3].x, pts[3].y)
                path.close()
                drawPath(path, color = q.color)
                drawPath(path, color = outlineColor, style = stroke)
            }
        }

        if (showResetButton && allowRotation) {
            IconButton(
                onClick = {
                    yawDeg = -36f
                    pitchDeg = 28f
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .heightIn(min = 48.dp)
                    .testTag("scramble_3d_reset_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = "Reset 3D view",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Combined 2D/3D scramble visualizer card with honest unsupported-event reporting.
 */
@Composable
fun ScramblePreviewPanel(
    event: CubeEvent,
    scramble: String,
    mode: ScramblePreviewMode,
    modifier: Modifier = Modifier,
    height: Dp = 156.dp,
    onModeChanged: ((ScramblePreviewMode) -> Unit)? = null,
    compactClean: Boolean = false,
) {
    val cubeState = remember(event, scramble) {
        if (scramble.isBlank()) {
            CubeState.cubeSizeForEvent(event)?.let { CubeState.solved(it) }
        } else {
            CubeState.fromScramble(event, scramble)
        }
    }

    val themeCfg = LocalAppThemeConfig.current
    val hasActiveWallpaper = themeCfg.isUsingCustomWallpaper ||
        themeCfg.isUsingLiveWallpaper ||
        themeCfg.hasBuiltInWallpaperOverride ||
        themeCfg.backgroundType != com.example.personalization.AppBackgroundType.THEME_DEFAULT

    if (compactClean) {
        Column(
            modifier = modifier
                .then(
                    if (hasActiveWallpaper) {
                        Modifier
                    } else {
                        Modifier
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small,
                            )
                    },
                )
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (cubeState == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height.coerceAtMost(84.dp))
                        .testTag("scramble_preview_unsupported"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = CubeState.unsupportedReason(event),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height),
                    contentAlignment = Alignment.Center,
                ) {
                    if (mode == ScramblePreviewMode.THREE_D) {
                        ScramblePreview3D(cubeState = cubeState, showResetButton = false)
                    } else {
                        ScrambleDiagram2D(cubeState = cubeState)
                    }
                }
                if (onModeChanged != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ScramblePreviewMode.entries.forEach { option ->
                            Surface(
                                onClick = { onModeChanged(option) },
                                shape = MaterialTheme.shapes.small,
                                color = if (mode == option) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                } else {
                                    Color.Transparent
                                },
                                border = if (mode == option) null else androidx.compose.foundation.BorderStroke(
                                    0.75.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                ),
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("preview_mode_${option.storageKey}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mode == option) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val scrambleCardMod = if (themeCfg.useDefaultPalette) {
        modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium,
            )
    } else {
        modifier
            .fillMaxWidth()
            .applyUiStyleBlend(
                config = themeCfg,
                baseColor = Color(themeCfg.surfaceColorHex.toInt()),
                primaryColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                borderColor = Color(themeCfg.borderColorHex.toInt()),
                maxCornerDp = 24f,
                suppressShadow = hasActiveWallpaper,
            )
    }
    Column(
        modifier = scrambleCardMod.padding(SwiftCubeSpacing.Sm),
    ) {
        if (cubeState == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height.coerceAtMost(96.dp))
                    .padding(SwiftCubeSpacing.Sm)
                    .testTag("scramble_preview_unsupported"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = CubeState.unsupportedReason(event),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (mode == ScramblePreviewMode.THREE_D) {
                        "3D SCRAMBLE PREVIEW · DRAG TO ROTATE"
                    } else {
                        "2D SCRAMBLE NET · ${event.shortLabel}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onModeChanged != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ScramblePreviewMode.entries.forEach { option ->
                            Surface(
                                onClick = { onModeChanged(option) },
                                shape = MaterialTheme.shapes.small,
                                color = if (mode == option) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("preview_mode_${option.storageKey}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mode == option) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height),
            ) {
                if (mode == ScramblePreviewMode.THREE_D) {
                    ScramblePreview3D(cubeState = cubeState, showResetButton = true)
                } else {
                    ScrambleDiagram2D(cubeState = cubeState)
                }
            }
            if (mode == ScramblePreviewMode.THREE_D) {
                Text(
                    text = "Preview reflects current scramble. Open 3D Playground for turns, playback & customization.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
