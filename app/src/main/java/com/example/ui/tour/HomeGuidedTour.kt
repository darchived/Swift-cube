package com.example.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SwiftCubeSpacing

enum class GuidedTourStage {
    HIDDEN,
    PROMPT,
    ACTIVE,
    COMPLETE,
}

data class HomeTourStep(
    val targetId: String,
    val title: String,
    val description: String,
    val tip: String,
)

object HomeTourCatalog {
    val steps: List<HomeTourStep> = listOf(
        HomeTourStep(
            targetId = "workspace",
            title = "Workspace Overview",
            description = "Tracks your live best single, current Ao5, active event, method, and account status — always showing honest device values.",
            tip = "Sign in anytime from Settings to sync sessions across devices.",
        ),
        HomeTourStep(
            targetId = "timer",
            title = "Precision Timer",
            description = "Open the WCA-ready timer with monotonic clock timing, inspection, penalties, Camera Solve Tracking, and external BLE timers.",
            tip = "Hold directly on the timer digits to arm inspection or start.",
        ),
        HomeTourStep(
            targetId = "play",
            title = "Play & Solve",
            description = "Explore the interactive 2×2–7×7 3D Playground or solve scrambled 2×2 and 3×3 cubes step by step.",
            tip = "Send any state directly between the Playground and Solver.",
        ),
        HomeTourStep(
            targetId = "learn",
            title = "Learn & Train",
            description = "Work through the 6-stage Method Book curriculum and practice Cross, F2L, and Last Layer in the Training Lab.",
            tip = "Every lesson starts from a real scrambled cube state.",
        ),
        HomeTourStep(
            targetId = "assistant",
            title = "SWIFT AI Assistant",
            description = "Ask coaching questions about solves, recognition, or algorithms using Online Gemini with automatic Offline Help fallback.",
            tip = "Switch to Offline-only mode anytime in Settings → Privacy.",
        ),
        HomeTourStep(
            targetId = "theme",
            title = "Theme & Personalization",
            description = "Customize global themes, custom backgrounds, borders, spacing, typography, presets, and restore defaults anytime.",
            tip = "All personalization settings persist locally on restart.",
        ),
    )
}

class TourTargetRegistry {
    private val boundsMap = mutableStateMapOf<String, Rect>()

    fun record(id: String, rect: Rect) {
        if (rect.width > 1f && rect.height > 1f) {
            boundsMap[id] = rect
        }
    }

    fun get(id: String): Rect? = boundsMap[id]
}

@Composable
fun rememberTourTargetRegistry(): TourTargetRegistry = remember { TourTargetRegistry() }

fun Modifier.tourTarget(registry: TourTargetRegistry, id: String): Modifier =
    this.onGloballyPositioned { coords ->
        registry.record(id, coords.boundsInRoot())
    }

/**
 * Adaptive first-time guided tour overlay:
 * - Asks "Want a tour?" with Yes / No on first Home visit.
 * - Spotlights real measured UI bounds with cutout + hairline border.
 * - Supports Previous, Next, Skip, Back navigation, and Completion message.
 */
@Composable
fun HomeGuidedTourOverlay(
    stage: GuidedTourStage,
    stepIndex: Int,
    registry: TourTargetRegistry,
    onAcceptTour: () -> Unit,
    onDeclineTour: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (stage == GuidedTourStage.HIDDEN) return

    BackHandler {
        when (stage) {
            GuidedTourStage.PROMPT -> onDeclineTour()
            GuidedTourStage.ACTIVE -> if (stepIndex > 0) onPrevious() else onSkip()
            GuidedTourStage.COMPLETE -> onFinish()
            GuidedTourStage.HIDDEN -> Unit
        }
    }

    val steps = HomeTourCatalog.steps
    val safeIndex = stepIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[safeIndex]
    val targetRect = if (stage == GuidedTourStage.ACTIVE) registry.get(currentStep.targetId) else null
    val density = LocalDensity.current
    val spotlightPadPx = with(density) { 8.dp.toPx() }
    val cornerRadiusPx = with(density) { 12.dp.toPx() }
    val borderColor = MaterialTheme.colorScheme.onPrimary

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val rootHeightPx = with(density) { maxHeight.toPx() }
        val placeCardAtTop = targetRect != null && targetRect.center.y > rootHeightPx * 0.52f

        // Dimmed scrim with transparent cutout over the real target widget
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.72f))
            if (targetRect != null) {
                val left = (targetRect.left - spotlightPadPx).coerceAtLeast(0f)
                val top = (targetRect.top - spotlightPadPx).coerceAtLeast(0f)
                val right = (targetRect.right + spotlightPadPx).coerceAtMost(size.width)
                val bottom = (targetRect.bottom + spotlightPadPx).coerceAtMost(size.height)
                val w = (right - left).coerceAtLeast(1f)
                val h = (bottom - top).coerceAtLeast(1f)
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    blendMode = BlendMode.Clear,
                )
                drawRoundRect(
                    color = borderColor.copy(alpha = 0.9f),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    style = Stroke(width = 3f),
                )
            }
        }

        val alignment = when (stage) {
            GuidedTourStage.PROMPT, GuidedTourStage.COMPLETE -> Alignment.Center
            GuidedTourStage.ACTIVE -> if (placeCardAtTop) Alignment.TopCenter else Alignment.BottomCenter
            GuidedTourStage.HIDDEN -> Alignment.Center
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .align(alignment)
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Xl)
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
        ) {
            when (stage) {
                GuidedTourStage.PROMPT -> {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Text(
                            text = "QUICK START",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Want a tour?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("tour_prompt_title"),
                        )
                        Text(
                            text = "Take a short spotlight walkthrough of your Home workspace, Timer, 3D tools, Method Book, AI Assistant, and Theme Editor. You can skip anytime or replay it later in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            OutlinedButton(
                                onClick = onDeclineTour,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("tour_prompt_no_button"),
                            ) {
                                Text("No", color = MaterialTheme.colorScheme.onSurface)
                            }
                            Button(
                                onClick = onAcceptTour,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("tour_prompt_yes_button"),
                            ) {
                                Text("Yes")
                            }
                        }
                    }
                }

                GuidedTourStage.ACTIVE -> {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "STEP ${safeIndex + 1} OF ${steps.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("tour_step_counter"),
                            )
                            TextButton(
                                onClick = onSkip,
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("tour_skip_button"),
                            ) {
                                Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            text = currentStep.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("tour_step_title"),
                        )
                        Text(
                            text = currentStep.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = currentStep.tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = onPrevious,
                                enabled = safeIndex > 0,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("tour_previous_button"),
                            ) {
                                Text("Previous", color = MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Button(
                                onClick = onNext,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("tour_next_button"),
                            ) {
                                Text(if (safeIndex == steps.lastIndex) "Finish" else "Next")
                            }
                        }
                    }
                }

                GuidedTourStage.COMPLETE -> {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                    ) {
                        Text(
                            text = "TOUR COMPLETE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "You're all set.",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("tour_complete_title"),
                        )
                        Text(
                            text = "Start timing solves, exploring the 3D cube, or customizing your workspace. You can replay this tour anytime from Settings → General.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onFinish,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("tour_done_button"),
                        ) {
                            Text("Done")
                        }
                    }
                }

                GuidedTourStage.HIDDEN -> Unit
            }
        }
    }
}
