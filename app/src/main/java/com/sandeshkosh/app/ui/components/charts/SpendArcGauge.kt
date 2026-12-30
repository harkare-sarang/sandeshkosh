package com.sandeshkosh.app.ui.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType

/**
 * Pure-Compose 180-degree semi-circular spend arc gauge showing current month spend
 * against a trailing monthly average / soft baseline with a Warm Amber -> Burnt Tangerine sweep.
 */
@Composable
fun SpendArcGauge(
    progress: Float,
    primaryLabel: String,
    captionLabel: String,
    isRevealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    val clampedProgress = if (isRevealed) progress.coerceIn(0.06f, 1f) else 0.35f

    Box(
        modifier = modifier
            .width(164.dp)
            .height(102.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 11.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcDiameter = (size.width - inset * 2f).coerceAtMost((size.height - inset) * 2f)
            val left = (size.width - arcDiameter) / 2f
            val top = inset
            val arcSize = Size(arcDiameter, arcDiameter)

            // Soft translucent track
            drawArc(
                color = palette.chartTrack,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(left, top),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active spend gradient arc (muted neutral when masked)
            val activeBrush = if (isRevealed) {
                Brush.horizontalGradient(
                    colors = listOf(palette.accentGradientStart, palette.accentGradientEnd),
                    startX = left,
                    endX = left + arcDiameter,
                )
            } else {
                Brush.horizontalGradient(
                    colors = listOf(
                        palette.onSurfaceMuted.copy(alpha = 0.25f),
                        palette.onSurfaceMuted.copy(alpha = 0.35f),
                    ),
                    startX = left,
                    endX = left + arcDiameter,
                )
            }

            drawArc(
                brush = activeBrush,
                startAngle = 180f,
                sweepAngle = 180f * clampedProgress,
                useCenter = false,
                topLeft = Offset(left, top),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }

        Column(
            modifier = Modifier.padding(bottom = 2.dp, start = 2.dp, end = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = primaryLabel,
                style = SandeshMonoType.gaugeAmount,
                color = if (isRevealed) palette.onSurface else palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = captionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
