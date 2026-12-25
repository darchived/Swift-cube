package com.example.methodbook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cubingdata.NotationGlossaryCatalog
import com.example.cubingdata.NotationGuideToken
import com.example.playground.ActiveTurnAnimation
import com.example.playground.CameraState
import com.example.playground.CubeAppearanceConfig
import com.example.playground.CubeInteractionMode
import com.example.playground.InteractiveCube3D
import com.example.timer.cube.CubeFace
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult
import com.example.timer.cube.ParsedCubeMove
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SwiftCubeSpacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotationGuideDialog(
    appearance: CubeAppearanceConfig,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler { onDismiss() }

        val scope = rememberCoroutineScope()
        var selectedToken by remember { mutableStateOf(NotationGlossaryCatalog.entries.first()) }
        var cubeState by remember { mutableStateOf(CubeState.solved(3)) }
        var cameraState by remember {
            mutableStateOf(
                CameraState(
                    yawDeg = appearance.defaultYawDeg,
                    pitchDeg = appearance.defaultPitchDeg,
                    zoom = appearance.defaultZoom,
                ),
            )
        }
        var activeAnim by remember { mutableStateOf<ActiveTurnAnimation?>(null) }
        var animCounter by remember { mutableLongStateOf(1L) }
        var playJob by remember { mutableStateOf<Job?>(null) }
        var currentGuideMove by remember {
            mutableStateOf(CubeState.parseSingleMove(NotationGlossaryCatalog.entries.first().token, 3))
        }

        fun playToken(entry: NotationGuideToken, resetToSolvedFirst: Boolean = false) {
            playJob?.cancel()
            selectedToken = entry
            val parsedList = when (val res = CubeState.parseMoveSequence(entry.token, 3)) {
                is MoveParseResult.Valid -> res.moves
                is MoveParseResult.Invalid -> emptyList()
            }
            if (resetToSolvedFirst) {
                cubeState = CubeState.solved(3)
            }
            currentGuideMove = parsedList.firstOrNull()
            if (parsedList.isEmpty()) return

            playJob = scope.launch {
                for (move in parsedList) {
                    currentGuideMove = move
                    val base = cubeState
                    val nextId = animCounter++
                    activeAnim = ActiveTurnAnimation(
                        id = nextId,
                        baseState = base,
                        move = move,
                        durationMs = 340L,
                    )
                    cubeState = base.applyParsedMoveImmutable(move)
                    delay(380L)
                }
                currentGuideMove = parsedList.firstOrNull()
                activeAnim = null
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = SwiftCubeSpacing.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = "3D Notation & Direction Guide",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Tap any symbol to see its face, clockwise rule & 3D arrow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            cameraState = CameraState(
                                yawDeg = appearance.defaultYawDeg,
                                pitchDeg = appearance.defaultPitchDeg,
                                zoom = appearance.defaultZoom,
                            )
                        },
                        modifier = Modifier.testTag("notation_guide_reset_camera"),
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset camera view")
                    }
                    IconButton(
                        onClick = {
                            playJob?.cancel()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("notation_guide_close"),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close notation guide")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium),
                    ) {
                        val highlightedFace = currentGuideMove?.let { mv ->
                            if (!mv.isSlice && !mv.isRotation) CubeFace.fromChar(mv.axis) else null
                        }
                        InteractiveCube3D(
                            cubeState = cubeState,
                            appearance = appearance,
                            cameraState = cameraState,
                            onCameraChanged = { cameraState = it },
                            interactionMode = CubeInteractionMode.ORBIT,
                            activeAnimation = activeAnim,
                            highlightedFace = highlightedFace,
                            showFaceLabels = true,
                            guideMove = currentGuideMove,
                        )
                    }

                    Text(
                        text = "Tip: Dragging the cube orbits your view only — face definitions (U/D/F/B/R/L) stay fixed to their stickers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${selectedToken.token} — ${selectedToken.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = selectedToken.category,
                                    style = MonoMetricStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = selectedToken.directionRule,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Affects: ${selectedToken.piecesAffected}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Button(
                                    onClick = { playToken(selectedToken, resetToSolvedFirst = false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("notation_guide_replay"),
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Play ${selectedToken.token}")
                                }
                                OutlinedButton(
                                    onClick = {
                                        playJob?.cancel()
                                        activeAnim = null
                                        cubeState = CubeState.solved(3)
                                    },
                                    modifier = Modifier
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("notation_guide_reset_cube"),
                                ) {
                                    Text("Reset Cube")
                                }
                            }
                        }
                    }

                    Text(
                        text = "INTERACTIVE SYMBOLS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                    ) {
                        NotationGlossaryCatalog.entries.forEach { entry ->
                            val isSelected = entry.token == selectedToken.token
                            Surface(
                                onClick = { playToken(entry, resetToSolvedFirst = true) },
                                shape = MaterialTheme.shapes.small,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .widthIn(min = 52.dp)
                                    .testTag("notation_token_${entry.token}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                ) {
                                    Text(
                                        text = entry.token,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(SwiftCubeSpacing.Lg))
                }
            }
        }
    }
}
