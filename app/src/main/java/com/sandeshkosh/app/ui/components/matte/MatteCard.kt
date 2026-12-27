package com.sandeshkosh.app.ui.components.matte

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sandeshkosh.app.ui.theme.LocalMattePalette

@Composable
fun MatteScreenContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalMattePalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas),
        content = content,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MatteCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    containerColor: Color = LocalMattePalette.current.surface,
    borderColor: Color = LocalMattePalette.current.border,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val base = modifier
        .clip(shape)
        .background(containerColor)
        .border(1.dp, borderColor, shape)

    val interactive = if (onClick != null || onLongClick != null) {
        base.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
    } else {
        base
    }

    Box(
        modifier = interactive.padding(contentPadding),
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
            .height(1.dp)
            .background(palette.border),
    )
}
