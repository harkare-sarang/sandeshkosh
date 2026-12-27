package com.sandeshkosh.app.ui.components.brand

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sandeshkosh.app.BuildConfig
import com.sandeshkosh.app.R
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType

/**
 * Reusable in-app SandeshKosh matte emblem badge.
 */
@Composable
fun SandeshKoshLogo(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    @Suppress("UNUSED_PARAMETER") showGlow: Boolean = false,
) {
    val palette = LocalMattePalette.current
    val shape = RoundedCornerShape(size * 0.24f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(width = 1.dp, color = palette.border, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.sandeshkosh_logo),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun SandeshKoshVaultHeader(
    subtitle: String = "AES-256-GCM",
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SandeshKoshLogo(size = 44.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "SandeshKosh Vault",
                style = MaterialTheme.typography.titleMedium,
                color = palette.onSurface,
            )
            Text(
                text = subtitle,
                style = SandeshMonoType.small,
                color = palette.onSurfaceMuted,
            )
        }
    }
}

@Composable
fun SandeshKoshAboutFooter(
    versionName: String = BuildConfig.VERSION_NAME,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SandeshKoshLogo(size = 42.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "${stringResource(R.string.app_name)} • v$versionName",
                style = MaterialTheme.typography.titleSmall,
                color = palette.onSurface,
            )
            Text(
                text = stringResource(R.string.offline_privacy_footer),
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceMuted,
            )
        }
    }
}
