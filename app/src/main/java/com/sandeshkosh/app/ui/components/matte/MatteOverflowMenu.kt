package com.sandeshkosh.app.ui.components.matte

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType

data class MatteMenuItem(
    val label: String,
    val icon: ImageVector,
    val countBadge: Int? = null,
    val statusDotColor: Color? = null,
    val isHighlighted: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun MatteOverflowMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    groups: List<List<MatteMenuItem>>,
) {
    if (!expanded) return
    val palette = LocalMattePalette.current
    val density = LocalDensity.current
    val yOffsetPx = with(density) { 56.dp.roundToPx() }
    val xOffsetPx = with(density) { (-16).dp.roundToPx() }

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(x = xOffsetPx, y = yOffsetPx),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + scaleIn(transformOrigin = TransformOrigin(1f, 0f)),
            exit = fadeOut() + scaleOut(transformOrigin = TransformOrigin(1f, 0f)),
        ) {
            val shape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .width(248.dp)
                    .shadow(
                        elevation = if (palette.isAmoled) 0.dp else 16.dp,
                        shape = shape,
                        ambientColor = palette.glassShadowColor,
                        spotColor = palette.glassShadowColor,
                    )
                    .clip(shape)
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.glassBorderStart, shape)
                    .padding(vertical = 6.dp),
            ) {
                groups.forEachIndexed { groupIdx, items ->
                    items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismissRequest()
                                    item.onClick()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (item.isHighlighted) palette.primary else palette.onSurfaceMuted,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (item.isHighlighted) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (item.isHighlighted) palette.primary else palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            item.statusDotColor?.let { dotColor ->
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                            if (item.countBadge != null && item.countBadge > 0) {
                                MatteBadge(
                                    text = item.countBadge.toString(),
                                    containerColor = palette.surface,
                                    contentColor = palette.onSurfaceMuted,
                                    borderColor = palette.border,
                                )
                            }
                        }
                    }
                    if (groupIdx < groups.lastIndex) {
                        MatteDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            }
        }
    }
}
