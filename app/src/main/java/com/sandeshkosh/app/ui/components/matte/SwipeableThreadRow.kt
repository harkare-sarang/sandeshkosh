package com.sandeshkosh.app.ui.components.matte

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.domain.model.SwipeAction
import com.sandeshkosh.app.ui.theme.LocalMattePalette

private data class SwipeVisual(
    val color: Color,
    val icon: ImageVector,
    val label: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableThreadRow(
    thread: SmsThread,
    swipeRightAction: SwipeAction,
    swipeLeftAction: SwipeAction,
    onExecuteSwipeAction: (SwipeAction, SmsThread) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var wasThresholdCrossed by remember { mutableStateOf(false) }

    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (swipeRightAction != SwipeAction.NONE) {
                        onExecuteSwipeAction(swipeRightAction, thread)
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (swipeLeftAction != SwipeAction.NONE) {
                        onExecuteSwipeAction(swipeLeftAction, thread)
                    }
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.35f },
    )

    LaunchedEffect(state.targetValue) {
        val crossed = state.targetValue != SwipeToDismissBoxValue.Settled
        if (crossed && !wasThresholdCrossed) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasThresholdCrossed = crossed
    }

    val rightVisual = resolveSwipeVisual(swipeRightAction, thread)
    val leftVisual = resolveSwipeVisual(swipeLeftAction, thread)

    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = swipeRightAction != SwipeAction.NONE,
        enableDismissFromEndToStart = swipeLeftAction != SwipeAction.NONE,
        backgroundContent = {
            val dir = state.dismissDirection
            val visual = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> rightVisual
                SwipeToDismissBoxValue.EndToStart -> leftVisual
                SwipeToDismissBoxValue.Settled -> null
            }
            if (visual == null) {
                Box(modifier = Modifier.fillMaxSize())
            } else {
                val align = if (dir == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(visual.color)
                        .padding(horizontal = 20.dp),
                    contentAlignment = align,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (dir == SwipeToDismissBoxValue.StartToEnd) {
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = visual.label,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = visual.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        } else {
                            Text(
                                text = visual.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = visual.label,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        },
        content = {
            val palette = LocalMattePalette.current
            val isDragging = state.dismissDirection != SwipeToDismissBoxValue.Settled
            Box(
                modifier = Modifier.background(if (isDragging) palette.canvas else Color.Transparent)
            ) {
                content()
            }
        },
    )
}

@Composable
private fun resolveSwipeVisual(action: SwipeAction, thread: SmsThread): SwipeVisual? {
    val isUnread = thread.unreadCount > 0
    return when (action) {
        SwipeAction.MARK_READ_UNREAD -> SwipeVisual(
            color = Color(0xFF0D9488),
            icon = if (isUnread) Icons.Rounded.MarkEmailRead else Icons.Rounded.MarkEmailUnread,
            label = if (isUnread) stringResource(R.string.swipe_mark_read) else stringResource(R.string.swipe_mark_unread),
        )
        SwipeAction.DELETE -> SwipeVisual(
            color = Color(0xFFDC2626),
            icon = Icons.Rounded.Delete,
            label = stringResource(R.string.action_delete),
        )
        SwipeAction.ARCHIVE -> SwipeVisual(
            color = Color(0xFF4F46E5),
            icon = Icons.Rounded.Archive,
            label = stringResource(R.string.inbox_archive),
        )
        SwipeAction.STAR_UNSTAR -> SwipeVisual(
            color = Color(0xFFD97706),
            icon = if (thread.isStarred) Icons.Rounded.StarOutline else Icons.Rounded.Star,
            label = if (thread.isStarred) stringResource(R.string.inbox_unstar) else stringResource(R.string.inbox_star),
        )
        SwipeAction.PIN_UNPIN -> SwipeVisual(
            color = Color(0xFFEA580C),
            icon = Icons.Rounded.PushPin,
            label = if (thread.isPinned) stringResource(R.string.inbox_unpin) else stringResource(R.string.inbox_pin),
        )
        SwipeAction.BLOCK_SENDER -> SwipeVisual(
            color = Color(0xFF991B1B),
            icon = Icons.Rounded.Block,
            label = stringResource(R.string.inbox_block),
        )
        SwipeAction.NONE -> null
    }
}
