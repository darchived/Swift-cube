package com.example.solver

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.playground.CubeAppearanceConfig
import com.example.timer.cube.CubeColor
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing
import java.util.concurrent.Executors

@Composable
fun CameraScannerTab(
    uiState: SolverUiState,
    appearance: CubeAppearanceConfig,
    onLiveSamplesUpdated: (List<ClassifiedSticker>) -> Unit,
    onCycleSample: (Int) -> Unit,
    onConfirmFace: () -> Unit,
    onSelectScanFaceIndex: (Int) -> Unit,
    onResetScan: () -> Unit,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val n = uiState.cubeSize
    val progress = uiState.scannedFaces.size / 6f

    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
        // Honest hardware verification notice + scan progress
        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Scan Progress: ${uiState.scannedFaces.size}/6 faces",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Target: ${uiState.activeScanFace.notationChar}",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Real CameraX preview & HSV sampling. Recognition depends on lighting — tap any uncertain sticker below to correct before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Face scan sequence selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SolverUiState.scanOrder.forEachIndexed { idx, face ->
                val isCurrent = idx == uiState.scanFaceOrderIndex
                val isDone = face in uiState.scannedFaces
                val chipLetter = when (face) {
                    com.example.timer.cube.CubeFace.U -> "W"
                    com.example.timer.cube.CubeFace.F -> "G"
                    com.example.timer.cube.CubeFace.R -> "R"
                    com.example.timer.cube.CubeFace.L -> "O"
                    com.example.timer.cube.CubeFace.B -> "B"
                    com.example.timer.cube.CubeFace.D -> "Y"
                }
                val swatchColor = when (face) {
                    com.example.timer.cube.CubeFace.U -> Color(0xFFF8FAFC)
                    com.example.timer.cube.CubeFace.F -> Color(0xFF16A34A)
                    com.example.timer.cube.CubeFace.R -> Color(0xFFDC2626)
                    com.example.timer.cube.CubeFace.L -> Color(0xFFF97316)
                    com.example.timer.cube.CubeFace.B -> Color(0xFF2563EB)
                    com.example.timer.cube.CubeFace.D -> Color(0xFFFACC15)
                }
                Surface(
                    onClick = { onSelectScanFaceIndex(idx) },
                    shape = MaterialTheme.shapes.small,
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        isDone -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        if (isCurrent) 2.dp else 1.dp,
                        if (isCurrent) swatchColor else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("scan_face_${face.notationChar}"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(swatchColor, CircleShape)
                                .border(0.75.dp, Color.Black.copy(alpha = 0.55f), CircleShape),
                        )
                        Text(
                            text = if (isDone) "$chipLetter✓" else chipLetter,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (!hasCameraPermission) {
            HairlinePanel {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "Camera permission required",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "SWIFT CUBE uses the camera locally only while scanning stickers. No photos are stored or uploaded. You can also switch to Input to paint stickers manually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("solver_request_camera_permission"),
                    ) {
                        Text("Allow Camera Access")
                    }
                }
            }
        } else {
            // Live CameraX preview + NxN sticker sampling grid overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape = MaterialTheme.shapes.medium)
                    .background(Color.Black, shape = MaterialTheme.shapes.medium),
            ) {
                CameraXCubePreview(
                    cubeSize = n,
                    onSamples = onLiveSamplesUpdated,
                    onError = { cameraError = it },
                    modifier = Modifier.fillMaxSize(),
                )
                // Guide grid overlay matching exact sampling regions
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gridSide = minOf(size.width, size.height) * 0.62f
                    val ox = (size.width - gridSide) / 2f
                    val oy = (size.height - gridSide) / 2f
                    val cell = gridSide / n
                    drawRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(ox, oy),
                        size = Size(gridSide, gridSide),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    for (r in 0 until n) {
                        for (c in 0 until n) {
                            val pad = cell * 0.14f
                            drawRect(
                                color = Color.White.copy(alpha = 0.7f),
                                topLeft = Offset(ox + c * cell + pad, oy + r * cell + pad),
                                size = Size(cell - pad * 2f, cell - pad * 2f),
                                style = Stroke(width = 1.4.dp.toPx()),
                            )
                        }
                    }
                }
                if (cameraError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.8f))
                            .padding(SwiftCubeSpacing.Base),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Camera unavailable: $cameraError\nUse the Input tab to enter stickers manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                        )
                    }
                }
            }

            Text(
                text = uiState.scanLightingHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Detected sticker preview with tap-to-correct uncertain colors
            if (uiState.pendingScanSamples.size == n * n) {
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs)) {
                    Text(
                        text = "Detected ${uiState.activeScanFace.notationChar} face (tap any cell to fix color)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .align(Alignment.CenterHorizontally)
                            .aspectRatio(1f)
                            .background(Color(appearance.bodyColorHex.toInt()), shape = MaterialTheme.shapes.small)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (r in 0 until n) {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (c in 0 until n) {
                                    val idx = r * n + c
                                    val sample = uiState.pendingScanSamples[idx]
                                    val fill = Color(appearance.colorFor(sample.color).toInt())
                                    val ink = if (sample.color == CubeColor.WHITE || sample.color == CubeColor.YELLOW) {
                                        Color.Black
                                    } else Color.White
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .background(fill, shape = MaterialTheme.shapes.small)
                                            .border(
                                                width = if (sample.isUncertain) 2.5.dp else 1.dp,
                                                color = if (sample.isUncertain) MaterialTheme.colorScheme.error else Color.Black.copy(alpha = 0.5f),
                                                shape = MaterialTheme.shapes.small,
                                            )
                                            .clickable { onCycleSample(idx) }
                                            .testTag("scan_sample_${r}_$c"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (sample.isUncertain) "${sample.color.code}?" else sample.color.code.toString(),
                                            style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                                            color = ink,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                OutlinedButton(
                    onClick = onResetScan,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("scan_reset_button"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Reset Scan")
                }
                Button(
                    onClick = onConfirmFace,
                    enabled = uiState.pendingScanSamples.size == n * n,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("scan_confirm_face"),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Save ${uiState.activeScanFace.notationChar}")
                }
            }
        }
    }
}

@Composable
private fun CameraXCubePreview(
    cubeSize: Int,
    onSamples: (List<ClassifiedSticker>) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val displayRotation = LocalView.current.display?.rotation ?: Surface.ROTATION_0
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember { PreviewView(context) }

    DisposableEffect(cubeSize, lifecycleOwner, displayRotation) {
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val cameraProvider = future.get()
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            android.util.Size(640, 480),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build()
                val preview = Preview.Builder()
                    .setTargetRotation(displayRotation)
                    .build()
                    .also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setTargetRotation(displayRotation)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                var lastSampleMs = 0L
                analysis.setAnalyzer(executor) { imageProxy ->
                    val now = System.currentTimeMillis()
                    if (now - lastSampleMs >= 220L) {
                        lastSampleMs = now
                        val samples = sampleCubeFace(imageProxy, cubeSize)
                        if (samples.isNotEmpty()) {
                            previewView.post { onSamples(samples) }
                        }
                    }
                    imageProxy.close()
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            }.onFailure { err ->
                previewView.post { onError(err.localizedMessage ?: "Failed to bind camera.") }
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching { future.get().unbindAll() }
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

private fun sampleCubeFace(imageProxy: ImageProxy, n: Int): List<ClassifiedSticker> {
    return runCatching {
        val bitmap = imageProxy.toBitmap()
        val rotation = imageProxy.imageInfo.rotationDegrees
        val upright = if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                if (it !== bitmap) bitmap.recycle()
            }
        } else {
            bitmap
        }

        val side = minOf(upright.width, upright.height) * 0.62f
        val ox = (upright.width - side) / 2f
        val oy = (upright.height - side) / 2f
        val cell = side / n
        val radius = (cell * 0.16f).toInt().coerceIn(2, 12)

        val result = ArrayList<ClassifiedSticker>(n * n)
        for (r in 0 until n) {
            for (c in 0 until n) {
                val cx = (ox + (c + 0.5f) * cell).toInt()
                val cy = (oy + (r + 0.5f) * cell).toInt()
                var sumR = 0L
                var sumG = 0L
                var sumB = 0L
                var count = 0
                for (dy in -radius..radius step 2) {
                    for (dx in -radius..radius step 2) {
                        val px = (cx + dx).coerceIn(0, upright.width - 1)
                        val py = (cy + dy).coerceIn(0, upright.height - 1)
                        val pixel = upright.getPixel(px, py)
                        sumR += (pixel ushr 16) and 0xFF
                        sumG += (pixel ushr 8) and 0xFF
                        sumB += pixel and 0xFF
                        count++
                    }
                }
                if (count > 0) {
                    result.add(
                        StickerColorClassifier.classifyRgb(
                            (sumR / count).toInt(),
                            (sumG / count).toInt(),
                            (sumB / count).toInt(),
                        ),
                    )
                }
            }
        }
        upright.recycle()
        result
    }.getOrDefault(emptyList())
}
