package com.sandeshkosh.app.ui.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sandeshkosh.app.ui.theme.LocalMattePalette

/**
 * Compact 26dp pure-Compose circular credit utilization ring for Credit Card rows.
 */
@Composable
fun CreditUtilizationRing(
    utilization: Float,
    isRevealed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val palette = LocalMattePalette.current
    val clamped = if (isRevealed) utilization.coerceIn(0.05f, 1f) else 0.25f

    Canvas(modifier = modifier.size(size)) {
        val strokePx = 3.2.dp.toPx()
        val inset = strokePx / 2f
        val diameter = this.size.minDimension - strokePx
        val arcSize = Size(diameter, diameter)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = palette.chartTrack,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )

        val progressBrush = when {
            !isRevealed -> Brush.linearGradient(
                listOf(
                    palette.onSurfaceMuted.copy(alpha = 0.30f),
                    palette.onSurfaceMuted.copy(alpha = 0.30f),
                ),
            )
            clamped >= 0.80f -> Brush.linearGradient(listOf(palette.danger, palette.danger))
            else -> Brush.linearGradient(listOf(palette.accentGradientStart, palette.accentGradientEnd))
        }

        drawArc(
            brush = progressBrush,
            startAngle = -90f,
            sweepAngle = 360f * clamped,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}
