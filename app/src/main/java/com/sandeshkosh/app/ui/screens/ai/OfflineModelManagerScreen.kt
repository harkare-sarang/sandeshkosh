package com.sandeshkosh.app.ui.screens.ai

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.HardwareBackend
import com.sandeshkosh.app.domain.model.OfflineModelStatus
import com.sandeshkosh.app.ui.components.matte.MatteBackTopBar
import com.sandeshkosh.app.ui.components.matte.MatteBadge
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MatteDivider
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType

@Composable
fun OfflineModelManagerScreen(
    onBackClick: () -> Unit,
    viewModel: OfflineModelManagerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current
    val context = LocalContext.current

    var showInfoSheet by remember { mutableStateOf(false) }
    var pendingImportModelId by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importModel(uri, pendingImportModelId)
        }
        pendingImportModelId = null
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearStatus()
        }
    }

    OfflineModelManagerScreenContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onActivateFastMode = viewModel::activateFastMode,
        onSetHardwareBackend = viewModel::setHardwareBackend,
        onActivateModel = viewModel::activateModel,
        onDeleteModel = viewModel::deleteModel,
        onDownloadUrl = { url ->
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            runCatching { context.startActivity(intent) }
        },
        onPickFile = { modelId ->
            pendingImportModelId = modelId
            filePickerLauncher.launch(arrayOf("*/*"))
        },
    )
}

@Composable
internal fun OfflineModelManagerScreenContent(
    uiState: OfflineModelManagerUiState,
    onBackClick: () -> Unit = {},
    onActivateFastMode: () -> Unit = {},
    onSetHardwareBackend: (HardwareBackend) -> Unit = {},
    onActivateModel: (String) -> Unit = {},
    onDeleteModel: (String) -> Unit = {},
    onDownloadUrl: (String) -> Unit = {},
    onPickFile: (String?) -> Unit = {},
) {
    val palette = LocalMattePalette.current
    var showInfoSheet by remember { mutableStateOf(false) }

    MatteScreenContainer {
        Column(modifier = Modifier.fillMaxSize()) {
            MatteBackTopBar(
                title = stringResource(R.string.ai_models_title),
                onBackClick = onBackClick,
                actions = {
                    IconButton(onClick = { showInfoSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = palette.onSurfaceMuted,
                        )
                    }
                },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Active Engine Status Card
                item {
                    val activeLabel = uiState.activeEngineName
                        ?: stringResource(R.string.ai_fast_mode_name)
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(palette.success),
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.ai_active_engine, activeLabel),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.onSurface,
                                        )
                                        Text(
                                            text = "${uiState.activeSizeLabel} • ${stringResource(R.string.ai_privacy_pill)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.onSurfaceMuted,
                                        )
                                    }
                                }
                                if (uiState.activeEngineName != null) {
                                    MattePill(
                                        text = "Fast Mode",
                                        selected = false,
                                        onClick = onActivateFastMode,
                                    )
                                }
                            }

                            MatteDivider()

                            Text(
                                text = stringResource(R.string.ai_hw_accel),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onSurfaceMuted,
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.border, CircleShape)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    HardwareBackend.AUTO_GPU_TO_CPU to stringResource(R.string.ai_hw_auto),
                                    HardwareBackend.CPU_ONLY to stringResource(R.string.ai_hw_cpu),
                                ).forEach { (backend, label) ->
                                    val selected = uiState.hardwareBackend == backend
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(if (selected) palette.primary else palette.surfaceElevated)
                                            .clickable { onSetHardwareBackend(backend) }
                                            .padding(vertical = 8.dp, horizontal = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) palette.onPrimary else palette.onSurfaceMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // CHOOSE OFFLINE MODEL
                item {
                    Text(
                        text = stringResource(R.string.ai_section_choose),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }

                items(uiState.models, key = { it.spec.id }) { status ->
                    ModelCatalogCard(
                        status = status,
                        progressFraction = uiState.importProgress?.takeIf { it.modelId == status.spec.id }?.fraction,
                        onDownloadBrowser = {
                            onDownloadUrl(status.spec.downloadUrl)
                        },
                        onImport = {
                            onPickFile(status.spec.id)
                        },
                        onActivate = { onActivateModel(status.spec.id) },
                        onDelete = { onDeleteModel(status.spec.id) },
                    )
                }

                // CUSTOM MODEL
                item {
                    Text(
                        text = stringResource(R.string.ai_section_custom),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }

                item {
                    MatteCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onPickFile(null)
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.ai_import_custom_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.ai_import_custom_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceMuted,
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
                    Text(
                        text = stringResource(R.string.ai_fast_mode_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
            }
        }
    }

    if (showInfoSheet) {
        MatteBottomSheet(onDismissRequest = { showInfoSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.ai_models_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Text(
                    text = stringResource(R.string.ai_browser_info_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceMuted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MattePill(
                        text = stringResource(R.string.action_close),
                        selected = true,
                        onClick = { showInfoSheet = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelCatalogCard(
    status: OfflineModelStatus,
    progressFraction: Float?,
    onDownloadBrowser: () -> Unit,
    onImport: () -> Unit,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalMattePalette.current
    MatteCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (status.isActive) palette.primary else palette.border,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = status.spec.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                    )
                    Text(
                        text = "${status.spec.sizeLabel} • ${status.spec.ramGuidance} • ${status.spec.capabilityNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (status.isActive) {
                        MatteBadge(
                            text = stringResource(R.string.ai_active_badge),
                            containerColor = palette.accentContainer,
                            contentColor = palette.onAccentContainer,
                        )
                    } else if (status.isRecommended) {
                        MatteBadge(
                            text = stringResource(R.string.ai_recommended),
                            containerColor = palette.accentContainer,
                            contentColor = palette.onAccentContainer,
                        )
                    }
                }
            }

            if (progressFraction != null) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = palette.primary,
                    trackColor = palette.surfaceElevated,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (status.isInstalled) {
                    MattePill(
                        text = if (status.isActive) {
                            stringResource(R.string.ai_installed_badge)
                        } else {
                            stringResource(R.string.ai_activate)
                        },
                        selected = true,
                        onClick = { if (!status.isActive) onActivate() },
                    )
                    MattePill(
                        text = stringResource(R.string.action_delete),
                        selected = false,
                        onClick = onDelete,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                } else {
                    if (status.spec.downloadUrl.isNotBlank()) {
                        MattePill(
                            text = stringResource(R.string.ai_download_browser),
                            selected = true,
                            onClick = onDownloadBrowser,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInBrowser,
                                    contentDescription = null,
                                    tint = palette.onAccentContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                    MattePill(
                        text = stringResource(R.string.ai_import_file),
                        selected = false,
                        onClick = onImport,
                    )
                }
            }
        }
    }
}
