package com.sandeshkosh.app.ui.screens.backup

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.ui.components.brand.SandeshKoshVaultHeader
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.glass.GlassDetailTopBar
import com.sandeshkosh.app.ui.components.glass.GlassInputField
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.SandeshKoshSwitch
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter

private enum class VaultActionMode {
    DRIVE_SHARE,
    EXPORT_LOCAL,
    RESTORE_LOCAL,
}

@Composable
fun BackupRestoreScreen(
    onBackClick: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current
    val context = LocalContext.current

    var pendingAction by remember { mutableStateOf<VaultActionMode?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var passphraseInput by remember { mutableStateOf("") }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            pendingAction = VaultActionMode.EXPORT_LOCAL
        }
    }

    val restoreDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            pendingAction = VaultActionMode.RESTORE_LOCAL
        }
    }

    AmbientGlassScaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassDetailTopBar(
                title = stringResource(R.string.backup_title),
                onBackClick = onBackClick,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = SandeshCorner.hero,
                        elevation = 14.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SandeshKoshVaultHeader(
                                subtitle = stringResource(R.string.backup_encryption_label),
                            )

                            val lastBackupLabel = if (uiState.lastBackupTimestamp > 0L) {
                                MessageDateTimeFormatter.formatExplicitDateTime(uiState.lastBackupTimestamp)
                            } else {
                                stringResource(R.string.backup_encryption_label)
                            }
                            Text(
                                text = lastBackupLabel,
                                style = SandeshMonoType.small,
                                color = palette.onSurfaceMuted,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StatBadge(
                                    label = "${uiState.messageCount} SMS",
                                    modifier = Modifier.weight(1f),
                                )
                                StatBadge(
                                    label = "${uiState.reminderCount}",
                                    modifier = Modifier.weight(1f),
                                )
                                StatBadge(
                                    label = ".skvault",
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            if (uiState.isBusy) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp,
                                        color = palette.primary,
                                    )
                                }
                            } else {
                                AccentGradientPillButton(
                                    text = stringResource(R.string.backup_now_btn),
                                    leadingIcon = Icons.Rounded.Backup,
                                    onClick = { pendingAction = VaultActionMode.DRIVE_SHARE },
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                )
                            }
                        }
                    }
                }

                if (!uiState.statusMessage.isNullOrBlank()) {
                    item {
                        MatteCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = uiState.statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primary,
                            )
                        }
                    }
                }

                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Daily", "Weekly", "Off").forEach { freq ->
                                    MattePill(
                                        text = freq,
                                        selected = uiState.frequency == freq,
                                        onClick = { viewModel.setFrequency(freq) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Wifi,
                                        contentDescription = null,
                                        tint = palette.primary,
                                    )
                                    Text(
                                        text = "Wi-Fi Only",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.onSurface,
                                    )
                                }
                                SandeshKoshSwitch(
                                    checked = uiState.wifiOnly,
                                    onCheckedChange = viewModel::setWifiOnly,
                                )
                            }
                        }
                    }
                }

                item {
                    MatteCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { exportDocLauncher.launch("sandeshkosh_backup.skvault") },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = palette.primary,
                                )
                                Text(
                                    text = stringResource(R.string.backup_export_local),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.onSurface,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = palette.onSurfaceMuted,
                            )
                        }
                    }
                }

                item {
                    MatteCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { restoreDocLauncher.launch(arrayOf("*/*")) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = palette.primary,
                                )
                                Text(
                                    text = stringResource(R.string.backup_restore_local),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.onSurface,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = palette.onSurfaceMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    pendingAction?.let { mode ->
        MatteBottomSheet(
            onDismissRequest = {
                pendingAction = null
                passphraseInput = ""
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.backup_enter_passphrase),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurface,
                )
                Text(
                    text = stringResource(R.string.backup_encryption_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
                GlassInputField(
                    value = passphraseInput,
                    onValueChange = { passphraseInput = it },
                    placeholder = stringResource(R.string.backup_enter_passphrase),
                    visualTransformation = PasswordVisualTransformation(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            pendingAction = null
                            passphraseInput = ""
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = palette.onSurfaceMuted,
                        )
                    }
                    if (passphraseInput.length >= 4) {
                        AccentGradientPillButton(
                            text = stringResource(R.string.action_save),
                            onClick = {
                                val pass = passphraseInput
                                passphraseInput = ""
                                pendingAction = null
                                when (mode) {
                                    VaultActionMode.DRIVE_SHARE -> {
                                        viewModel.createShareFile(pass) { file ->
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file,
                                            )
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/octet-stream"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                putExtra(Intent.EXTRA_SUBJECT, "SandeshKosh Encrypted Backup (.skvault)")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "SandeshKosh (.skvault)"))
                                        }
                                    }
                                    VaultActionMode.EXPORT_LOCAL -> {
                                        pendingUri?.let { viewModel.exportToUri(it, pass) }
                                    }
                                    VaultActionMode.RESTORE_LOCAL -> {
                                        pendingUri?.let { viewModel.restoreFromUri(it, pass) }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, modifier: Modifier = Modifier) {
    val palette = LocalMattePalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.glassInnerPillBg)
            .border(1.dp, palette.glassInnerPillBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = SandeshMonoType.small,
            color = palette.onSurface,
        )
    }
}
