package com.sandeshkosh.app.ui.components.glass

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshSpacing

/**
 * Pure-Compose Warm Frosted Glass surface container with translucent base fill,
 * subtle top-left diagonal specular sheen, crisp 1dp gradient border, and soft diffused shadow.
 * Zero blur libraries: 60fps smooth in LazyColumn across all API levels and Roborazzi tests.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = SandeshCorner.card,
    contentPadding: Dp = SandeshSpacing.lg,
    elevation: Dp = 10.dp,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalMattePalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val baseFill = containerColor ?: palette.glassSurface
    val borderBrush = Brush.linearGradient(
        colors = listOf(palette.glassBorderStart, palette.glassBorderEnd),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    val shadowModifier = if (!palette.isAmoled && elevation > 0.dp) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = palette.glassShadowColor,
            spotColor = palette.glassShadowColor,
        )
    } else {
        Modifier
    }

    val clickableModifier = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
            .background(baseFill)
            .drawBehind {
                if (!palette.isAmoled && palette.glassSheenStart != Color.Transparent) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                palette.glassSheenStart,
                                Color.Transparent,
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width * 0.65f, size.height * 0.65f),
                        ),
                    )
                }
            }
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickableModifier)
            .padding(contentPadding),
        content = content,
    )
}
