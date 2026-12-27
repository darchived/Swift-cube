package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.model.ModuleSpec
import com.example.personalization.HudBarFillStyle
import com.example.personalization.HudBarShape
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing
import kotlin.math.cos
import kotlin.math.sin

/**
 * Architectural isometric 3x3 cube mark rendered with pure Canvas geometry
 * so it remains sharp at every DPI and adapts cleanly to light and dark themes.
 */
@Composable
fun SwiftCubeBrandMark(
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = MaterialTheme.colorScheme.onBackground,
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { this.contentDescription = contentDescription },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = minOf(this.size.width, this.size.height) * 0.44f
        val strokeWidth = maxOf(1.2f, r * 0.095f)

        val cos30 = cos(Math.toRadians(30.0)).toFloat()
        val sin30 = sin(Math.toRadians(30.0)).toFloat()

        // Isometric basis vectors for the 3 faces meeting at the center vertex.
        val topLeft = Offset(cx - r * cos30, cy - r * sin30)
        val topRight = Offset(cx + r * cos30, cy - r * sin30)
        val top = Offset(cx, cy - r)
        val bottom = Offset(cx, cy + r)
        val bottomLeft = Offset(cx - r * cos30, cy + r * sin30)
        val bottomRight = Offset(cx + r * cos30, cy + r * sin30)
        val center = Offset(cx, cy)

        fun lerp(a: Offset, b: Offset, t: Float): Offset =
            Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

        // Draw outer hexagon perimeter.
        val outer = listOf(top, topRight, bottomRight, bottom, bottomLeft, topLeft)
        for (i in outer.indices) {
            drawLine(
                color = tint,
                start = outer[i],
                end = outer[(i + 1) % outer.size],
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }

        // Draw main face axes meeting at center.
        listOf(topLeft, topRight, bottom).forEach { corner ->
            drawLine(
                color = tint,
                start = center,
                end = corner,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }

        // Draw crisp 3x3 internal subdivisions.
        val gridStroke = strokeWidth * 0.62f
        val gridColor = tint.copy(alpha = 0.72f)
        for (step in listOf(1f / 3f, 2f / 3f)) {
            // Top face
            drawLine(gridColor, lerp(topLeft, top, step), lerp(center, topRight, step), gridStroke)
            drawLine(gridColor, lerp(topLeft, center, step), lerp(top, topRight, step), gridStroke)
            // Left face
            drawLine(gridColor, lerp(topLeft, center, step), lerp(bottomLeft, bottom, step), gridStroke)
            drawLine(gridColor, lerp(topLeft, bottomLeft, step), lerp(center, bottom, step), gridStroke)
            // Right face
            drawLine(gridColor, lerp(center, topRight, step), lerp(bottom, bottomRight, step), gridStroke)
            drawLine(gridColor, lerp(topRight, bottomRight, step), lerp(center, bottom, step), gridStroke)
        }
    }
}

@Composable
fun HairlinePanel(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cfg = LocalAppThemeConfig.current
    val panelShape = if (cfg.useDefaultPalette) {
        MaterialTheme.shapes.medium
    } else {
        when (cfg.hudBarShape) {
            HudBarShape.TILE -> RoundedCornerShape(4.dp)
            HudBarShape.ROUNDED -> RoundedCornerShape(14.dp)
            HudBarShape.BUBBLE -> RoundedCornerShape(22.dp)
        }
    }
    val resolvedFill = if (cfg.useDefaultPalette) {
        containerColor
    } else {
        when (cfg.hudBarFillStyle) {
            HudBarFillStyle.TRANSPARENT -> Color.Transparent
            HudBarFillStyle.GLASS -> containerColor.copy(alpha = cfg.hudFillOpacity.coerceIn(0.14f, 0.94f))
            HudBarFillStyle.FILLED -> containerColor.copy(alpha = 0.96f)
        }
    }
    val resolvedBorder = if (!cfg.useDefaultPalette && cfg.hudBarFillStyle == HudBarFillStyle.FILLED && borderColor == MaterialTheme.colorScheme.outlineVariant) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
    } else {
        borderColor
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = panelShape,
        color = resolvedFill,
        border = BorderStroke(cfg.borderWidthDp.coerceIn(0.75f, 2f).dp, resolvedBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun StatusTag(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .background(bg, shape = MaterialTheme.shapes.small)
            .border(1.dp, borderColor, shape = MaterialTheme.shapes.small)
            .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ModuleDirectoryRow(
    module: ModuleSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(onClick = onClick)
                .testTag("module_row_${module.id}")
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.small,
                    )
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = module.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(SwiftCubeSpacing.Md))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = module.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (module.isImplemented) {
                        Text(
                            text = "ACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = module.shortDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(SwiftCubeSpacing.Sm))
            Text(
                text = module.targetPhase.removePrefix("Phase ").substringBefore(" "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(start = 64.dp),
            )
        }
    }
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    monoValue: Boolean = true,
    showDivider: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = SwiftCubeSpacing.Base),
            )
            Text(
                text = value,
                style = if (monoValue) MonoCodeStyle else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showDivider) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun EmptyStateBlock(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(SwiftCubeSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Subtle geometric grid canvas for empty timer/playground frames.
 */
@Composable
fun ArchitecturalWireframe(
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.outlineVariant,
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.dp.toPx())
        val step = 24.dp.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke.width)
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke.width)
            y += step
        }
    }
}
