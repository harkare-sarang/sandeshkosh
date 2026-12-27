package com.sandeshkosh.app.ui.components.matte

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType

@Composable
fun MattePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val palette = LocalMattePalette.current
    val fill = if (selected) palette.accentContainer else palette.surface
    val borderColor = if (selected) palette.primary else palette.border
    val textColor = if (selected) palette.onAccentContainer else palette.onSurfaceMuted

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.primary)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeCount.toString(),
                    style = SandeshMonoType.small.copy(fontWeight = FontWeight.Bold),
                    color = palette.onPrimary,
                )
            }
        }
    }
}

@Composable
fun MatteBadge(
    text: String,
    containerColor: Color = LocalMattePalette.current.accentContainer,
    contentColor: Color = LocalMattePalette.current.onAccentContainer,
    borderColor: Color = LocalMattePalette.current.border,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = SandeshMonoType.small.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
fun SimBadgePill(
    simSlot: SimSlot,
    modifier: Modifier = Modifier,
) {
    if (simSlot == SimSlot.UNKNOWN) return
    val palette = LocalMattePalette.current
    MatteBadge(
        text = simSlot.label,
        containerColor = palette.surfaceElevated,
        contentColor = palette.onSurfaceMuted,
        borderColor = palette.border,
        modifier = modifier,
    )
}

@Composable
fun MatteOtpCard(
    otpCode: String,
    senderLabel: String,
    simSlot: SimSlot,
    onCopyOtp: (String) -> Unit,
    onDeleteOtp: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    MatteCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = palette.surfaceElevated,
        borderColor = palette.primary,
        contentPadding = 16.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MatteBadge(
                        text = "OTP",
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                        borderColor = palette.primary,
                    )
                    Text(
                        text = senderLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onSurface,
                        maxLines = 1,
                    )
                }
                SimBadgePill(simSlot = simSlot)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = otpCode,
                    style = SandeshMonoType.otp,
                    color = palette.onSurface,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.primary)
                            .clickable { onCopyOtp(otpCode) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = palette.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.thread_copy_otp),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onPrimary,
                        )
                    }

                    if (onDeleteOtp != null) {
                        IconButton(
                            onClick = onDeleteOtp,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surface)
                                .border(1.dp, palette.border, CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.thread_delete_otp),
                                tint = palette.danger,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
