package com.sandeshkosh.app.ui.components.matte

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner

@Composable
fun MatteScreenContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    AmbientGlassScaffold(
        modifier = modifier,
        content = content,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MatteCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = SandeshCorner.card,
    containerColor: Color = LocalMattePalette.current.glassSurface,
    borderColor: Color = Color.Unspecified,
    contentPadding: Dp = 16.dp,
    elevation: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalMattePalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedFill = if (containerColor == palette.surface) palette.glassSurface else containerColor
    val useGradientBorder = borderColor == Color.Unspecified || borderColor == palette.border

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

    val borderModifier = if (useGradientBorder) {
        Modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(palette.glassBorderStart, palette.glassBorderEnd),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
            ),
            shape = shape,
        )
    } else {
        Modifier.border(width = 1.dp, color = borderColor, shape = shape)
    }

    val interactive = if (onClick != null || onLongClick != null) {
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
            .background(resolvedFill)
            .drawBehind {
                if (!palette.isAmoled && palette.glassSheenStart != Color.Transparent) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(palette.glassSheenStart, Color.Transparent),
                            start = Offset.Zero,
                            end = Offset(size.width * 0.65f, size.height * 0.65f),
                        ),
                    )
                }
            }
            .then(borderModifier)
            .then(interactive)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun MatteDivider(
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(palette.glassHairline),
    )
}
