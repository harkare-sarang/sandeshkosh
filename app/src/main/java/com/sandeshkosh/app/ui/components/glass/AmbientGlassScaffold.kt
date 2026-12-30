package com.sandeshkosh.app.ui.components.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sandeshkosh.app.ui.theme.LocalMattePalette

/**
 * Full-screen canvas wrapper with a subtle, zero-dependency top-center radial ambient glow
 * for Light (Soft Peach) and Dark (Warm Tangerine 14% alpha) themes, and true #000000 on AMOLED.
 */
@Composable
fun AmbientGlassScaffold(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalMattePalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .drawBehind {
                if (!palette.isAmoled && palette.ambientGlowCenter != Color.Transparent) {
                    val glowRadius = size.width * 0.95f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.ambientGlowCenter,
                                palette.ambientGlowCenter.copy(alpha = palette.ambientGlowCenter.alpha * 0.45f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.03f),
                            radius = glowRadius,
                        ),
                    )
                }
            },
        content = content,
    )
}
