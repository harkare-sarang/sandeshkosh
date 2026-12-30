package com.sandeshkosh.app.ui.components.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshSpacing

/**
 * Luminous Warm Amber (#F79B2E) -> Burnt Tangerine (#F25C2A) gradient full-pill CTA
 * with soft warm diffused shadow for thumb-zone primary actions.
 */
@Composable
fun AccentGradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val palette = LocalMattePalette.current
    val shape = RoundedCornerShape(SandeshCorner.fullPill)
    val gradientBrush = Brush.horizontalGradient(
        colors = listOf(palette.accentGradientStart, palette.accentGradientEnd),
    )

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .shadow(
                elevation = if (palette.isAmoled) 0.dp else 14.dp,
                shape = shape,
                ambientColor = palette.accentGradientEnd.copy(alpha = 0.45f),
                spotColor = palette.accentGradientEnd.copy(alpha = 0.48f),
            )
            .clip(shape)
            .background(brush = gradientBrush)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.45f),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = SandeshSpacing.xl, vertical = SandeshSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
        )
    }
}
