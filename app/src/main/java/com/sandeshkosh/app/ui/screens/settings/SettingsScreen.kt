package com.sandeshkosh.app.ui.screens.settings

import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.AppFontSize
import com.sandeshkosh.app.domain.model.AppLanguage
import com.sandeshkosh.app.domain.model.AppThemeMode
import com.sandeshkosh.app.domain.model.SwipeAction
import com.sandeshkosh.app.ui.components.brand.SandeshKoshAboutFooter
import com.sandeshkosh.app.ui.components.matte.MatteBackTopBar
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MatteDivider
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.components.matte.SandeshKoshSwitch
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType

private enum class SettingsSheet {
    LANGUAGE,
    FONT_SIZE,
    SWIPE_RIGHT,
    SWIPE_LEFT,
    OTP_RETENTION,
    PROMO_RETENTION,
    DEFAULT_SIM,
    NOTIFICATIONS,
}

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenBlockedSenders: () -> Unit,
    onOpenCustomRules: () -> Unit,
    onOpenOfflineModels: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    SettingsScreenContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onOpenBackupRestore = onOpenBackupRestore,
        onOpenBlockedSenders = onOpenBlockedSenders,
        onOpenCustomRules = onOpenCustomRules,
        onOpenOfflineModels = onOpenOfflineModels,
        onSetThemeMode = viewModel::setThemeMode,
        onSetShowOffersTab = viewModel::setShowOffersTab,
        onSetProtectStarredMessages = viewModel::setProtectStarredMessages,
        onRunAutoCleanupNow = {
            viewModel.runAutoCleanupNow()
            Toast.makeText(context, context.getString(R.string.settings_cleanup_scheduled), Toast.LENGTH_SHORT).show()
        },
        onRescanAndCleanReminders = {
            viewModel.rescanAndCleanReminders()
            Toast.makeText(context, context.getString(R.string.settings_rescan_started), Toast.LENGTH_SHORT).show()
        },
        onSetBiometricFinanceLock = viewModel::setBiometricFinanceLock,
        onSetAppLanguage = { lang ->
            viewModel.setAppLanguage(lang)
            val locales = if (lang == AppLanguage.SYSTEM) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(lang.tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        },
        onSetFontSize = viewModel::setFontSize,
        onSetSwipeRightAction = viewModel::setSwipeRightAction,
        onSetSwipeLeftAction = viewModel::setSwipeLeftAction,
        onSetOtpRetentionDays = viewModel::setOtpRetentionDays,
        onSetPromoRetentionDays = viewModel::setPromoRetentionDays,
        onSetPreferredSimSubId = viewModel::setPreferredSimSubId,
        onSetNotifPersonalEnabled = viewModel::setNotifPersonalEnabled,
        onSetNotifTxEnabled = viewModel::setNotifTxEnabled,
        onSetNotifPromoEnabled = viewModel::setNotifPromoEnabled,
    )
}

@Composable
internal fun SettingsScreenContent(
    uiState: SettingsUiState,
    onBackClick: () -> Unit = {},
    onOpenBackupRestore: () -> Unit = {},
    onOpenBlockedSenders: () -> Unit = {},
    onOpenCustomRules: () -> Unit = {},
    onOpenOfflineModels: () -> Unit = {},
    onSetThemeMode: (AppThemeMode) -> Unit = {},
    onSetShowOffersTab: (Boolean) -> Unit = {},
    onSetProtectStarredMessages: (Boolean) -> Unit = {},
    onRunAutoCleanupNow: () -> Unit = {},
    onRescanAndCleanReminders: () -> Unit = {},
    onSetBiometricFinanceLock: (Boolean) -> Unit = {},
    onSetAppLanguage: (AppLanguage) -> Unit = {},
    onSetFontSize: (AppFontSize) -> Unit = {},
    onSetSwipeRightAction: (SwipeAction) -> Unit = {},
    onSetSwipeLeftAction: (SwipeAction) -> Unit = {},
    onSetOtpRetentionDays: (Int) -> Unit = {},
    onSetPromoRetentionDays: (Int) -> Unit = {},
    onSetPreferredSimSubId: (Int) -> Unit = {},
    onSetNotifPersonalEnabled: (Boolean) -> Unit = {},
    onSetNotifTxEnabled: (Boolean) -> Unit = {},
    onSetNotifPromoEnabled: (Boolean) -> Unit = {},
) {
    val palette = LocalMattePalette.current
    var activeSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }

    MatteScreenContainer {
        Column(modifier = Modifier.fillMaxSize()) {
            MatteBackTopBar(
                title = stringResource(R.string.settings_title),
                onBackClick = onBackClick,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. APPEARANCE & LANGUAGE
                item {
                    SectionLabel(stringResource(R.string.settings_section_appearance_language))
                }

                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // 4-Option Segmented Theme Selector
                            ThemeSegmentedSelector(
                                selected = uiState.themeMode,
                                onSelect = onSetThemeMode,
                            )

                            if (uiState.themeMode == AppThemeMode.SYSTEM) {
                                Text(
                                    text = stringResource(R.string.settings_theme_system_caption),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceMuted,
                                )
                            }

                            MatteDivider()

                            // App Language Row
                            SettingsPillPickerRow(
                                icon = Icons.Rounded.Language,
                                title = stringResource(R.string.settings_app_language),
                                pillText = uiState.appLanguage.nativeLabel,
                                onClick = { activeSheet = SettingsSheet.LANGUAGE },
                            )

                            MatteDivider()

                            // Show Offers Tab Toggle
                            SettingsSwitchRow(
                                icon = Icons.Rounded.LocalOffer,
                                title = stringResource(R.string.settings_show_offers_tab),
                                subtitle = stringResource(R.string.settings_show_offers_sub),
                                checked = uiState.showOffersTab,
                                onCheckedChange = onSetShowOffersTab,
                            )

                            MatteDivider()

                            // Font Size Row
                            SettingsPillPickerRow(
                                icon = Icons.Rounded.FormatSize,
                                title = stringResource(R.string.settings_font_size),
                                pillText = fontSizeLabel(uiState.fontSize),
                                onClick = { activeSheet = SettingsSheet.FONT_SIZE },
                            )
                        }
                    }
                }

                // 2. SWIPE GESTURES
                item {
                    SectionLabel(stringResource(R.string.settings_section_swipe))
                }

                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsPillPickerRow(
                                icon = Icons.Rounded.SwipeRight,
                                title = stringResource(R.string.settings_swipe_right),
                                pillText = swipeActionLabel(uiState.swipeRightAction),
                                onClick = { activeSheet = SettingsSheet.SWIPE_RIGHT },
                            )
                            MatteDivider()
                            SettingsPillPickerRow(
                                icon = Icons.Rounded.SwipeLeft,
                                title = stringResource(R.string.settings_swipe_left),
                                pillText = swipeActionLabel(uiState.swipeLeftAction),
                                onClick = { activeSheet = SettingsSheet.SWIPE_LEFT },
                            )
                        }
                    }
                }

                // 3. INBOX AUTOMATION
                item {
                    SectionLabel(stringResource(R.string.settings_section_automation))
                }

                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsPillPickerRow(
                                icon = Icons.Rounded.AutoDelete,
                                title = stringResource(R.string.settings_auto_delete_otp),
                                pillText = retentionLabel(uiState.otpRetentionDays),
                                onClick = { activeSheet = SettingsSheet.OTP_RETENTION },
                            )
                            MatteDivider()
                            SettingsPillPickerRow(
                                icon = Icons.Rounded.AutoDelete,
                                title = stringResource(R.string.settings_auto_delete_promo),
                                pillText = retentionLabel(uiState.promoRetentionDays),
                                onClick = { activeSheet = SettingsSheet.PROMO_RETENTION },
                            )
                            MatteDivider()
                            SettingsSwitchRow(
                                icon = Icons.Rounded.Star,
                                title = stringResource(R.string.settings_protect_starred),
                                subtitle = stringResource(R.string.settings_protect_starred_sub),
                                checked = uiState.protectStarred,
                                onCheckedChange = onSetProtectStarredMessages,
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.CleaningServices,
                                title = stringResource(R.string.settings_run_cleanup_now),
                                onClick = onRunAutoCleanupNow,
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Refresh,
                                title = stringResource(R.string.settings_rescan_reminders),
                                onClick = onRescanAndCleanReminders,
                            )
                        }
                    }
                }

                // 4. PRIVACY & BACKUP
                item {
                    SectionLabel(stringResource(R.string.settings_section_privacy_backup))
                }

                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsSwitchRow(
                                icon = Icons.Rounded.Fingerprint,
                                title = stringResource(R.string.settings_require_fingerprint),
                                subtitle = stringResource(R.string.settings_require_fingerprint_sub),
                                checked = uiState.biometricFinanceLock,
                                onCheckedChange = onSetBiometricFinanceLock,
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.AutoAwesome,
                                title = stringResource(R.string.ai_models_title),
                                subtitle = stringResource(R.string.ai_models_sub),
                                onClick = onOpenOfflineModels,
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Backup,
                                title = stringResource(R.string.settings_backup_restore),
                                subtitle = stringResource(R.string.settings_backup_restore_sub),
                                onClick = onOpenBackupRestore,
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Rule,
                                title = stringResource(R.string.settings_custom_rules),
                                subtitle = stringResource(R.string.settings_custom_rules_sub),
                                onClick = onOpenCustomRules,
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Block,
                                title = stringResource(R.string.menu_blocked_senders),
                                subtitle = stringResource(R.string.settings_blocked_senders_count, uiState.blockedCount),
                                onClick = onOpenBlockedSenders,
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Policy,
                                title = stringResource(R.string.settings_privacy_policy),
                                subtitle = stringResource(R.string.settings_privacy_policy_sub),
                                onClick = { showPrivacyPolicyDialog = true },
                            )
                        }
                    }
                }

                // 5. MESSAGING
                item {
                    SectionLabel(stringResource(R.string.settings_section_messaging))
                }

                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val selectedSim = uiState.activeSims.firstOrNull {
                                it.subscriptionId == uiState.preferredSimSubId
                            }
                            SettingsPillPickerRow(
                                icon = Icons.Rounded.SimCard,
                                title = stringResource(R.string.settings_default_sim),
                                pillText = selectedSim?.simSlot?.label
                                    ?: stringResource(R.string.settings_sim_always_ask),
                                onClick = { activeSheet = SettingsSheet.DEFAULT_SIM },
                            )
                            MatteDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Notifications,
                                title = stringResource(R.string.settings_per_cat_notif),
                                subtitle = stringResource(R.string.settings_per_cat_notif_sub),
                                onClick = { activeSheet = SettingsSheet.NOTIFICATIONS },
                            )
                        }
                    }
                }

                // 6. About Footer Card
                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        SandeshKoshAboutFooter()
                    }
                }
            }
        }
    }

    if (showPrivacyPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicyDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = stringResource(R.string.settings_privacy_policy),
                    color = palette.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_privacy_dialog_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPolicyDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = palette.primary,
                    )
                }
            },
        )
    }

    activeSheet?.let { sheet ->
        MatteBottomSheet(
            onDismissRequest = { activeSheet = null },
        ) {
            when (sheet) {
                SettingsSheet.LANGUAGE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_language_picker_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AppLanguage.entries.forEach { lang ->
                            val selected = uiState.appLanguage == lang
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accentContainer else palette.surface)
                                    .border(
                                        1.dp,
                                        if (selected) palette.primary.copy(alpha = 0.50f) else palette.border,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        onSetAppLanguage(lang)
                                        activeSheet = null
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) palette.onAccentContainer else palette.onSurface,
                                    )
                                    if (lang.englishName != lang.nativeLabel) {
                                        Text(
                                            text = lang.englishName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.onSurfaceMuted,
                                        )
                                    }
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                SettingsSheet.FONT_SIZE -> {
                    RadioSheetList(
                        title = stringResource(R.string.settings_font_picker_title),
                        options = AppFontSize.entries.map { it to fontSizeLabel(it) },
                        selected = uiState.fontSize,
                        onSelect = {
                            onSetFontSize(it)
                            activeSheet = null
                        },
                    )
                }

                SettingsSheet.SWIPE_RIGHT -> {
                    RadioSheetList(
                        title = stringResource(R.string.settings_swipe_picker_title),
                        options = SwipeAction.entries.map { it to swipeActionFullLabel(it) },
                        selected = uiState.swipeRightAction,
                        onSelect = {
                            onSetSwipeRightAction(it)
                            activeSheet = null
                        },
                    )
                }

                SettingsSheet.SWIPE_LEFT -> {
                    RadioSheetList(
                        title = stringResource(R.string.settings_swipe_picker_title),
                        options = SwipeAction.entries.map { it to swipeActionFullLabel(it) },
                        selected = uiState.swipeLeftAction,
                        onSelect = {
                            onSetSwipeLeftAction(it)
                            activeSheet = null
                        },
                    )
                }

                SettingsSheet.OTP_RETENTION -> {
                    val dayOptions = listOf(0, 1, 3, 7, 15, 30)
                    RadioSheetList(
                        title = stringResource(R.string.settings_auto_delete_otp),
                        options = dayOptions.map { it to retentionLabel(it) },
                        selected = uiState.otpRetentionDays,
                        onSelect = {
                            onSetOtpRetentionDays(it)
                            activeSheet = null
                        },
                    )
                }

                SettingsSheet.PROMO_RETENTION -> {
                    val dayOptions = listOf(0, 3, 7, 15, 30, 60)
                    RadioSheetList(
                        title = stringResource(R.string.settings_auto_delete_promo),
                        options = dayOptions.map { it to retentionLabel(it) },
                        selected = uiState.promoRetentionDays,
                        onSelect = {
                            onSetPromoRetentionDays(it)
                            activeSheet = null
                        },
                    )
                }

                SettingsSheet.DEFAULT_SIM -> {
                    val simOptions = buildList {
                        add(-1 to stringResource(R.string.settings_sim_always_ask))
                        uiState.activeSims.forEach { sim ->
                            add(sim.subscriptionId to "${sim.simSlot.label} • ${sim.carrierName}")
                        }
                    }
                    RadioSheetList(
                        title = stringResource(R.string.settings_default_sim),
                        options = simOptions,
                        selected = uiState.preferredSimSubId,
                        onSelect = {
                            onSetPreferredSimSubId(it)
                            activeSheet = null
                        },
                    )
                }

                SettingsSheet.NOTIFICATIONS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_per_cat_notif),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onSurface,
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Notifications,
                            title = stringResource(R.string.settings_notif_personal),
                            subtitle = null,
                            checked = uiState.notifPersonalEnabled,
                            onCheckedChange = onSetNotifPersonalEnabled,
                        )
                        MatteDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Notifications,
                            title = stringResource(R.string.settings_notif_tx),
                            subtitle = null,
                            checked = uiState.notifTxEnabled,
                            onCheckedChange = onSetNotifTxEnabled,
                        )
                        MatteDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Notifications,
                            title = stringResource(R.string.settings_notif_promo),
                            subtitle = null,
                            checked = uiState.notifPromoEnabled,
                            onCheckedChange = onSetNotifPromoEnabled,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    val palette = LocalMattePalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = palette.primary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun ThemeSegmentedSelector(
    selected: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
) {
    val palette = LocalMattePalette.current
    val items = listOf(
        AppThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
        AppThemeMode.MATTE_DARK to stringResource(R.string.settings_theme_dark),
        AppThemeMode.MATTE_LIGHT to stringResource(R.string.settings_theme_light),
        AppThemeMode.AMOLED to stringResource(R.string.settings_theme_amoled),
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
        items.forEach { (mode, label) ->
            val isSelected = selected == mode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (isSelected) palette.primary else palette.surfaceElevated)
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) palette.onPrimary else palette.onSurfaceMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalMattePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
            }
        }
        SandeshKoshSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.onSurfaceMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsPillPickerRow(
    icon: ImageVector,
    title: String,
    pillText: String,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.onSurface,
            modifier = Modifier.weight(1f),
        )
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = pillText,
                style = SandeshMonoType.small,
                color = palette.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.onSurfaceMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun <T> RadioSheetList(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val palette = LocalMattePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onSurface,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        options.forEach { (value, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RadioButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    colors = RadioButtonDefaults.colors(selectedColor = palette.primary),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurface,
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun fontSizeLabel(size: AppFontSize): String = when (size) {
    AppFontSize.SMALL -> stringResource(R.string.settings_font_small)
    AppFontSize.DEFAULT -> stringResource(R.string.settings_font_default)
    AppFontSize.LARGE -> stringResource(R.string.settings_font_large)
}

@Composable
private fun retentionLabel(days: Int): String = if (days <= 0) {
    stringResource(R.string.settings_days_off)
} else {
    stringResource(R.string.settings_after_days, days)
}

@Composable
private fun swipeActionLabel(action: SwipeAction): String = when (action) {
    SwipeAction.MARK_READ_UNREAD -> stringResource(R.string.swipe_mark_read)
    SwipeAction.DELETE -> stringResource(R.string.action_delete)
    SwipeAction.ARCHIVE -> stringResource(R.string.inbox_archive)
    SwipeAction.STAR_UNSTAR -> stringResource(R.string.inbox_star)
    SwipeAction.PIN_UNPIN -> stringResource(R.string.inbox_pin)
    SwipeAction.BLOCK_SENDER -> stringResource(R.string.inbox_block)
    SwipeAction.NONE -> stringResource(R.string.swipe_none)
}

@Composable
private fun swipeActionFullLabel(action: SwipeAction): String = when (action) {
    SwipeAction.MARK_READ_UNREAD -> stringResource(R.string.swipe_mark_read_unread)
    SwipeAction.DELETE -> stringResource(R.string.action_delete)
    SwipeAction.ARCHIVE -> stringResource(R.string.inbox_archive)
    SwipeAction.STAR_UNSTAR -> stringResource(R.string.swipe_star_unstar)
    SwipeAction.PIN_UNPIN -> stringResource(R.string.swipe_pin_unpin)
    SwipeAction.BLOCK_SENDER -> stringResource(R.string.inbox_block)
    SwipeAction.NONE -> stringResource(R.string.swipe_none)
}
