package com.sandeshkosh.app.ui.screens.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.ui.components.brand.SandeshKoshLogo
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshRadius

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshStatusAndSyncIfReady()
        if (viewModel.uiState.value.hasSmsPermissions) {
            viewModel.completeOnboarding(onFinished)
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshStatusAndSyncIfReady()
        if (viewModel.uiState.value.isDefaultSmsApp) {
            permissionLauncher.launch(viewModel.requiredRuntimePermissions())
        }
    }

    MatteScreenContainer {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SandeshKoshLogo(size = 80.dp)
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.app_name_devanagari),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_headline),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceMuted,
                        textAlign = TextAlign.Center,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OnboardingFeatureCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.inbox_tab_personal),
                        description = stringResource(R.string.inbox_empty_subtitle),
                    )
                    OnboardingFeatureCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = stringResource(R.string.finance_title),
                        description = stringResource(R.string.finance_empty_subtitle),
                    )
                    OnboardingFeatureCard(
                        icon = Icons.Rounded.Shield,
                        title = stringResource(R.string.settings_privacy_policy),
                        description = stringResource(R.string.offline_privacy_footer),
                    )
                }

                if (uiState.isSyncing) {
                    MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.inbox_syncing_banner,
                                    uiState.syncedCount,
                                    uiState.totalCount,
                                ),
                                style = SandeshMonoType.small,
                                color = palette.onSurface,
                            )
                            LinearProgressIndicator(
                                progress = {
                                    if (uiState.totalCount > 0) {
                                        (uiState.syncedCount.toFloat() / uiState.totalCount).coerceIn(0f, 1f)
                                    } else {
                                        0.2f
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = palette.primary,
                                trackColor = palette.surfaceElevated,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val primaryLabel = when {
                    !uiState.isDefaultSmsApp -> stringResource(R.string.onboarding_set_default_sms)
                    !uiState.hasSmsPermissions -> stringResource(R.string.onboarding_grant_permissions)
                    else -> stringResource(R.string.onboarding_continue)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(palette.primary)
                        .clickable {
                            when {
                                !uiState.isDefaultSmsApp -> {
                                    val intent = viewModel.getRequestDefaultSmsIntent()
                                    if (intent != null) {
                                        roleLauncher.launch(intent)
                                    } else {
                                        permissionLauncher.launch(viewModel.requiredRuntimePermissions())
                                    }
                                }
                                !uiState.hasSmsPermissions -> {
                                    permissionLauncher.launch(viewModel.requiredRuntimePermissions())
                                }
                                else -> viewModel.completeOnboarding(onFinished)
                            }
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.isDefaultSmsApp && uiState.hasSmsPermissions) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = primaryLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimary,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.onboarding_skip),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { viewModel.completeOnboarding(onFinished) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val palette = LocalMattePalette.current
    MatteCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = SandeshRadius.card,
        contentPadding = 14.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accentContainer)
                    .border(1.dp, palette.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
            }
        }
    }
}
