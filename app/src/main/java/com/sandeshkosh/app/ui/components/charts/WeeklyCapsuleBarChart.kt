package com.sandeshkosh.app.ui.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshSpacing

private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")
private val MASKED_PLACEHOLDER_FRACTIONS = listOf(0.28f, 0.36f, 0.32f, 0.38f, 0.30f, 0.34f, 0.26f)

/**
 * Pure-Compose 7-day slim vertical rounded capsule bar chart (M T W T F S S)
 * scaled to daily Room transaction spend, with graceful masked placeholder state.
 */
@Composable
fun WeeklyCapsuleBarChart(
    dailySpendsPaise: List<Long>,
    isRevealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    val normalized = List(7) { idx -> dailySpendsPaise.getOrElse(idx) { 0L }.coerceAtLeast(0L) }
    val maxSpend = normalized.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val hasAnySpend = normalized.any { it > 0L }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SandeshSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            normalized.forEachIndexed { idx, spend ->
                val fillFraction = when {
                    !isRevealed -> MASKED_PLACEHOLDER_FRACTIONS[idx]
                    !hasAnySpend -> 0.14f
                    spend <= 0L -> 0.12f
                    else -> (spend.toFloat() / maxSpend.toFloat()).coerceIn(0.18f, 1f)
                }

                Canvas(
                    modifier = Modifier
                        .width(9.dp)
                        .height(74.dp),
                ) {
                    val radius = CornerRadius(size.width / 2f, size.width / 2f)
                    // Background track capsule
                    val trackColor = if (palette.isDark) {
                        palette.chartTrack
                    } else {
                        palette.accentGradientEnd.copy(alpha = 0.16f)
                    }
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = radius,
                    )

                    // Filled spend capsule aligned to bottom
                    val barHeight = (size.height * fillFraction).coerceAtLeast(size.width)
                    val topY = size.height - barHeight
                    val fillBrush = if (isRevealed) {
                        Brush.verticalGradient(
                            colors = listOf(palette.accentGradientStart, palette.accentGradientEnd),
                            startY = topY,
                            endY = size.height,
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.onSurfaceMuted.copy(alpha = 0.24f),
                                palette.onSurfaceMuted.copy(alpha = 0.34f),
                            ),
                            startY = topY,
                            endY = size.height,
                        )
                    }
                    drawRoundRect(
                        brush = fillBrush,
                        topLeft = Offset(0f, topY),
                        size = Size(size.width, barHeight),
                        cornerRadius = radius,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            DAY_LABELS.forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.onSurfaceMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
