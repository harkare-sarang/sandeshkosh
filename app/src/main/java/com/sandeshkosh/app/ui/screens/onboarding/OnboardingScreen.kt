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
import androidx.compose.material3.HorizontalDivider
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
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.glass.GlassGroupedListCard
import com.sandeshkosh.app.ui.components.glass.GlassIconBadge
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshSpacing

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

    AmbientGlassScaffold {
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

                GlassGroupedListCard {
                    OnboardingFeatureRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.inbox_tab_personal),
                        description = stringResource(R.string.inbox_empty_subtitle),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = SandeshSpacing.lg),
                        thickness = 0.5.dp,
                        color = palette.glassHairline,
                    )
                    OnboardingFeatureRow(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = stringResource(R.string.finance_title),
                        description = stringResource(R.string.finance_empty_subtitle),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = SandeshSpacing.lg),
                        thickness = 0.5.dp,
                        color = palette.glassHairline,
                    )
                    OnboardingFeatureRow(
                        icon = Icons.Rounded.Shield,
                        title = stringResource(R.string.settings_privacy_policy),
                        description = stringResource(R.string.offline_privacy_footer),
                    )
                }

                if (uiState.isSyncing) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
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

                AccentGradientPillButton(
                    text = primaryLabel,
                    leadingIcon = if (uiState.isDefaultSmsApp && uiState.hasSmsPermissions) Icons.Rounded.CheckCircle else null,
                    onClick = {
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
                    },
                )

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
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val palette = LocalMattePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SandeshSpacing.lg, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlassIconBadge(
            icon = icon,
            size = 40.dp,
            cornerRadius = 12.dp,
            iconSize = 20.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
