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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.ui.components.brand.SandeshKoshVaultHeader
import com.sandeshkosh.app.ui.components.matte.MatteBackTopBar
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.components.matte.SandeshKoshSwitch
import com.sandeshkosh.app.ui.theme.LocalMattePalette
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

    MatteScreenContainer {
        Column(modifier = Modifier.fillMaxSize()) {
            MatteBackTopBar(
                title = stringResource(R.string.backup_title),
                onBackClick = onBackClick,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    MatteCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = palette.surface,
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

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(palette.primary)
                                    .clickable(enabled = !uiState.isBusy) {
                                        pendingAction = VaultActionMode.DRIVE_SHARE
                                    }
                                    .padding(vertical = 13.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (uiState.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.onPrimary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Backup,
                                        contentDescription = null,
                                        tint = palette.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "  ${stringResource(R.string.backup_now_btn)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onPrimary,
                                    )
                                }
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
        AlertDialog(
            onDismissRequest = {
                pendingAction = null
                passphraseInput = ""
            },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = stringResource(R.string.backup_enter_passphrase),
                    color = palette.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.backup_encryption_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        BasicTextField(
                            value = passphraseInput,
                            onValueChange = { passphraseInput = it },
                            visualTransformation = PasswordVisualTransformation(),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                            cursorBrush = SolidColor(palette.primary),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (passphraseInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.backup_enter_passphrase),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onSurfaceMuted,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = passphraseInput.length >= 4,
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
                ) {
                    Text(
                        text = stringResource(R.string.action_save),
                        color = palette.primary,
                    )
                }
            },
            dismissButton = {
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
            },
        )
    }
}

@Composable
private fun StatBadge(label: String, modifier: Modifier = Modifier) {
    val palette = LocalMattePalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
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
