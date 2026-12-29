package com.sandeshkosh.app.ui.components.matte

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandeshkosh.app.R
import com.sandeshkosh.app.ui.navigation.SandeshRoute
import com.sandeshkosh.app.ui.theme.LocalMattePalette

enum class BottomNavTab(
    @StringRes val labelRes: Int,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val route: SandeshRoute,
) {
    MESSAGES(
        labelRes = R.string.tab_messages,
        outlinedIcon = Icons.Outlined.ChatBubbleOutline,
        filledIcon = Icons.Rounded.ChatBubble,
        route = SandeshRoute.Messages,
    ),
    REMINDERS(
        labelRes = R.string.tab_reminders,
        outlinedIcon = Icons.Outlined.Notifications,
        filledIcon = Icons.Rounded.Notifications,
        route = SandeshRoute.Reminders,
    ),
    FINANCE(
        labelRes = R.string.tab_finance,
        outlinedIcon = Icons.Outlined.AccountBalanceWallet,
        filledIcon = Icons.Rounded.AccountBalanceWallet,
        route = SandeshRoute.Finance,
    ),
    OFFERS(
        labelRes = R.string.tab_offers,
        outlinedIcon = Icons.Outlined.LocalOffer,
        filledIcon = Icons.Rounded.LocalOffer,
        route = SandeshRoute.Offers,
    ),
}

/**
 * One UI-style floating translucent pill bottom bar with animated inner active capsule
 * enclosing both filled icon and bold label.
 */
@Composable
fun FloatingPillBottomBar(
    selectedTab: BottomNavTab,
    showOffersTab: Boolean,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    val visibleTabs = remember(showOffersTab) {
        if (showOffersTab) BottomNavTab.entries
        else BottomNavTab.entries.filter { it != BottomNavTab.OFFERS }
    }
    val selectedIndex = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
    ) {
        val borderBrush = Brush.linearGradient(
            colors = listOf(palette.glassBorderStart, palette.glassBorderEnd),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .then(
                    if (!palette.isAmoled) {
                        Modifier.shadow(
                            elevation = if (palette.isDark) 14.dp else 12.dp,
                            shape = CircleShape,
                            ambientColor = palette.glassShadowColor,
                            spotColor = palette.glassShadowColor,
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(palette.navBg)
                .drawBehind {
                    if (!palette.isAmoled && palette.glassSheenStart != Color.Transparent) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(palette.glassSheenStart, Color.Transparent),
                            ),
                        )
                    }
                }
                .border(1.dp, borderBrush, CircleShape)
                .padding(4.dp),
        ) {
            val tabWidth = maxWidth / visibleTabs.size.coerceAtLeast(1)
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "nav_pill_offset",
            )

            // Animated inner capsule highlight
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(palette.navActivePillBg)
                    .then(
                        if (palette.navActiveBorder != Color.Transparent) {
                            Modifier.border(1.dp, palette.navActiveBorder, CircleShape)
                        } else {
                            Modifier
                        }
                    ),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                visibleTabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val label = stringResource(tab.labelRes)
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) palette.navActiveIcon else palette.onSurfaceMuted,
                        label = "nav_icon_tint",
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) palette.navActiveText else palette.onSurfaceMuted,
                        label = "nav_label_color",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelectTab(tab) }
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.filledIcon else tab.outlinedIcon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            text = label,
                            color = labelColor,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
