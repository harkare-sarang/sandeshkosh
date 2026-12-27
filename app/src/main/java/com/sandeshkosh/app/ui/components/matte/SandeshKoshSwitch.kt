package com.sandeshkosh.app.ui.components.matte

import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.sandeshkosh.app.ui.theme.LocalMattePalette

@Composable
fun SandeshKoshSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalMattePalette.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = palette.primary,
            checkedBorderColor = palette.primary,
            uncheckedThumbColor = palette.onSurfaceMuted,
            uncheckedTrackColor = palette.surfaceElevated,
            uncheckedBorderColor = palette.border,
            disabledCheckedThumbColor = Color.White.copy(alpha = 0.85f),
            disabledCheckedTrackColor = palette.primary.copy(alpha = 0.55f),
        ),
    )
}
