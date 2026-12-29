package com.sandeshkosh.app.ui.screens.finance

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.AccountStatusLabel
import com.sandeshkosh.app.domain.model.DiscoveredFinanceAccount
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.FinanceSection
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.domain.parser.TransactionDirection
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MatteDivider
import com.sandeshkosh.app.ui.components.matte.MatteMenuItem
import com.sandeshkosh.app.ui.components.matte.MatteOverflowMenu
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.components.matte.SandeshKoshSwitch
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter

@Composable
fun FinanceScreen(
    onOpenAccountLedger: (accountKey: String) -> Unit,
    onOpenAllTransactions: () -> Unit,
    onOpenAskAi: () -> Unit = {},
    viewModel: FinanceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showHiddenSheet by remember { mutableStateOf(false) }
    var showInactiveAccounts by remember { mutableStateOf(false) }
    var hideCandidate by remember { mutableStateOf<DiscoveredFinanceAccount?>(null) }

    // Always re-mask balances when app backgrounds
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.hideBalancesOnStop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val bioTitle = stringResource(R.string.finance_biometric_title)
    val bioSubtitle = stringResource(R.string.finance_biometric_subtitle)

    fun requestBalanceReveal(shouldReveal: Boolean) {
        if (!shouldReveal) {
            viewModel.setBalanceRevealed(false)
            return
        }
        if (!uiState.requireFingerprintForBalances) {
            viewModel.setBalanceRevealed(true)
            return
        }
        val activity = context as? FragmentActivity ?: run {
            viewModel.setBalanceRevealed(true)
            return
        }
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(activity).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            viewModel.setBalanceRevealed(true)
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.setBalanceRevealed(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    viewModel.setBalanceRevealed(false)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        Toast.makeText(activity, errString, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(bioTitle)
            .setSubtitle(bioSubtitle)
            .setAllowedAuthenticators(authenticators)
            .build()
        runCatching { prompt.authenticate(info) }
            .onFailure { viewModel.setBalanceRevealed(true) }
    }

    FinanceScreenContent(
        uiState = uiState,
        onOpenAccountLedger = onOpenAccountLedger,
        onOpenAllTransactions = onOpenAllTransactions,
        onOpenAskAi = onOpenAskAi,
        onRequestBalanceReveal = ::requestBalanceReveal,
        onRescan = viewModel::rescanFinancialSms,
        onClearStatus = viewModel::clearStatusMessage,
        onHideAccount = viewModel::hideAccount,
        onUnhideAccount = viewModel::unhideAccount,
    )
}

@Composable
internal fun FinanceScreenContent(
    uiState: FinanceOverviewUiState,
    onOpenAccountLedger: (accountKey: String) -> Unit = {},
    onOpenAllTransactions: () -> Unit = {},
    onOpenAskAi: () -> Unit = {},
    onRequestBalanceReveal: (Boolean) -> Unit = {},
    onRescan: () -> Unit = {},
    onClearStatus: () -> Unit = {},
    onHideAccount: (String) -> Unit = {},
    onUnhideAccount: (String) -> Unit = {},
) {
    val palette = LocalMattePalette.current
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showHiddenSheet by remember { mutableStateOf(false) }
    var showInactiveAccounts by remember { mutableStateOf(false) }
    var hideCandidate by remember { mutableStateOf<DiscoveredFinanceAccount?>(null) }
    val requestBalanceReveal = onRequestBalanceReveal

    val accountsTitle = stringResource(R.string.finance_section_accounts)
    val creditCardsTitle = stringResource(R.string.finance_section_credit_cards)
    val debitCardsTitle = stringResource(R.string.finance_section_debit_cards)
    val walletsTitle = stringResource(R.string.finance_section_wallets)
    val allBankAccounts = uiState.sections[FinanceSection.ACCOUNTS].orEmpty()
    val (activeBankAccounts, inactiveBankAccounts) = remember(allBankAccounts) {
        FinanceLedgerEngine.partitionByActivity(allBankAccounts)
    }

    MatteScreenContainer {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 136.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.finance_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = palette.onSurface,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MattePill(
                                    text = stringResource(R.string.ai_ask_pill),
                                    selected = true,
                                    onClick = onOpenAskAi,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = palette.onAccentContainer,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                )
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.action_more_options),
                                        tint = palette.onSurface,
                                    )
                                }
                            }
                        }

                        MatteOverflowMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            groups = listOf(
                                listOf(
                                    MatteMenuItem(
                                        label = stringResource(R.string.finance_menu_all_tx),
                                        icon = Icons.Rounded.ListAlt,
                                        isHighlighted = true,
                                        onClick = onOpenAllTransactions,
                                    ),
                                    MatteMenuItem(
                                        label = stringResource(R.string.finance_menu_rescan),
                                        icon = Icons.Rounded.Refresh,
                                        onClick = onRescan,
                                    ),
                                    MatteMenuItem(
                                        label = stringResource(R.string.finance_menu_hidden_accounts),
                                        icon = Icons.Rounded.VisibilityOff,
                                        countBadge = uiState.hiddenAccounts.size,
                                        onClick = { showHiddenSheet = true },
                                    ),
                                ),
                            ),
                        )
                    }
                }

                if (uiState.isRescanning) {
                    item {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape),
                            color = palette.primary,
                            trackColor = palette.border,
                        )
                    }
                }

                uiState.statusMessage?.let { msg ->
                    item {
                        MatteCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = palette.accentContainer,
                            borderColor = palette.primary,
                            contentPadding = 12.dp,
                            onClick = onClearStatus,
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onAccentContainer,
                            )
                        }
                    }
                }

                // SMS Organizer-style "Show balance" Card
                item {
                    MatteCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 16.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.finance_show_balance),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.onSurface,
                                )
                                SandeshKoshSwitch(
                                    checked = uiState.isBalanceRevealed,
                                    onCheckedChange = { wantShow -> requestBalanceReveal(wantShow) },
                                )
                            }
                            Text(
                                text = stringResource(R.string.finance_balance_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceMuted,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.success,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.finance_recently_updated),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.success,
                                )
                            }
                        }
                    }
                }

                if (!uiState.hasAnyAccounts) {
                    item {
                        MatteCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.finance_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.finance_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceMuted,
                                )
                            }
                        }
                    }
                } else {
                    if (activeBankAccounts.isNotEmpty()) {
                        item(key = "section_$accountsTitle") {
                            FinanceSectionCard(
                                sectionTitle = accountsTitle,
                                sectionIcon = Icons.Rounded.AccountBalance,
                                accounts = activeBankAccounts,
                                isBalanceRevealed = uiState.isBalanceRevealed,
                                onAccountClick = { acc -> onOpenAccountLedger(acc.accountKey) },
                                onAccountLongClick = { acc -> hideCandidate = acc },
                            )
                        }
                    }

                    if (inactiveBankAccounts.isNotEmpty()) {
                        item(key = "section_inactive_accounts") {
                            CollapsibleInactiveAccountsCard(
                                accounts = inactiveBankAccounts,
                                expanded = showInactiveAccounts,
                                onToggleExpand = { showInactiveAccounts = !showInactiveAccounts },
                                isBalanceRevealed = uiState.isBalanceRevealed,
                                onAccountClick = { acc -> onOpenAccountLedger(acc.accountKey) },
                                onAccountLongClick = { acc -> hideCandidate = acc },
                            )
                        }
                    }

                    val otherSections = listOf(
                        FinanceSection.CREDIT_CARDS to Triple(
                            creditCardsTitle,
                            Icons.Rounded.CreditCard,
                            uiState.sections[FinanceSection.CREDIT_CARDS].orEmpty(),
                        ),
                        FinanceSection.DEBIT_CARDS to Triple(
                            debitCardsTitle,
                            Icons.Rounded.CreditCard,
                            uiState.sections[FinanceSection.DEBIT_CARDS].orEmpty(),
                        ),
                        FinanceSection.WALLETS to Triple(
                            walletsTitle,
                            Icons.Rounded.AccountBalanceWallet,
                            uiState.sections[FinanceSection.WALLETS].orEmpty(),
                        ),
                    )

                    otherSections.forEach { (_, meta) ->
                        val (title, icon, accounts) = meta
                        if (accounts.isNotEmpty()) {
                            item(key = "section_$title") {
                                FinanceSectionCard(
                                    sectionTitle = title,
                                    sectionIcon = icon,
                                    accounts = accounts,
                                    isBalanceRevealed = uiState.isBalanceRevealed,
                                    onAccountClick = { acc -> onOpenAccountLedger(acc.accountKey) },
                                    onAccountLongClick = { acc -> hideCandidate = acc },
                                )
                            }
                        }
                    }
                }

                // Offline Privacy Footer
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = palette.onSurfaceMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.offline_privacy_footer),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceMuted,
                        )
                    }
                }
            }
        }
    }

    // Long-press quick hide sheet
    hideCandidate?.let { target ->
        MatteBottomSheet(
            onDismissRequest = { hideCandidate = null },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = target.labelWithMask,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MattePill(
                        text = stringResource(R.string.finance_menu_all_tx),
                        selected = true,
                        onClick = {
                            hideCandidate = null
                            onOpenAccountLedger(target.accountKey)
                        },
                    )
                    MattePill(
                        text = stringResource(R.string.finance_hide_account),
                        selected = false,
                        onClick = {
                            onHideAccount(target.accountKey)
                            hideCandidate = null
                        },
                    )
                }
            }
        }
    }

    if (showHiddenSheet) {
        MatteBottomSheet(
            onDismissRequest = { showHiddenSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.finance_hidden_accounts_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                if (uiState.hiddenAccounts.isEmpty()) {
                    Text(
                        text = stringResource(R.string.finance_no_hidden_accounts),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                        modifier = Modifier.padding(bottom = 20.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 20.dp),
                    ) {
                        items(uiState.hiddenAccounts, key = { it.accountKey }) { acc ->
                            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = acc.labelWithMask,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.onSurface,
                                    )
                                    MattePill(
                                        text = stringResource(R.string.finance_unhide),
                                        selected = true,
                                        onClick = { onUnhideAccount(acc.accountKey) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceSectionCard(
    sectionTitle: String,
    sectionIcon: ImageVector,
    accounts: List<DiscoveredFinanceAccount>,
    isBalanceRevealed: Boolean,
    onAccountClick: (DiscoveredFinanceAccount) -> Unit,
    onAccountLongClick: (DiscoveredFinanceAccount) -> Unit,
) {
    val palette = LocalMattePalette.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = sectionIcon,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.onSurfaceMuted,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(16.dp)),
        ) {
            accounts.forEachIndexed { index, account ->
                FinanceAccountRow(
                    account = account,
                    isBalanceRevealed = isBalanceRevealed,
                    onClick = { onAccountClick(account) },
                    onLongClick = { onAccountLongClick(account) },
                )
                if (index < accounts.lastIndex) {
                    MatteDivider()
                }
            }
        }
    }
}

@Composable
private fun CollapsibleInactiveAccountsCard(
    accounts: List<DiscoveredFinanceAccount>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    isBalanceRevealed: Boolean,
    onAccountClick: (DiscoveredFinanceAccount) -> Unit,
    onAccountLongClick: (DiscoveredFinanceAccount) -> Unit,
) {
    val palette = LocalMattePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.finance_inactive_accounts, accounts.size),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.onSurfaceMuted,
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = palette.onSurfaceMuted,
                modifier = Modifier.size(20.dp),
            )
        }
        if (expanded) {
            MatteDivider()
            accounts.forEachIndexed { index, account ->
                FinanceAccountRow(
                    account = account,
                    isBalanceRevealed = isBalanceRevealed,
                    onClick = { onAccountClick(account) },
                    onLongClick = { onAccountLongClick(account) },
                )
                if (index < accounts.lastIndex) {
                    MatteDivider()
                }
            }
        }
    }
}

@Composable
private fun FinanceAccountRow(
    account: DiscoveredFinanceAccount,
    isBalanceRevealed: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val dateLabel = MessageDateTimeFormatter.formatShortDate(account.statusDateMillis)
    val isLastTxnOnly = account.statusLabel == AccountStatusLabel.LAST_TXN_ON
    val subtitle = when (account.statusLabel) {
        AccountStatusLabel.AVBL_BAL_ON -> stringResource(R.string.finance_avbl_bal_on, dateLabel)
        AccountStatusLabel.LAST_TXN_ON -> stringResource(R.string.finance_last_txn_on, dateLabel)
    }
    val valueText = if (!isBalanceRevealed) {
        stringResource(R.string.finance_masked_balance)
    } else if (isLastTxnOnly && account.latestTransactionDirection != null) {
        formatInrFromPaise(
            paise = account.latestBalanceOrSpentPaise,
            includePlusSign = true,
            isDebit = account.latestTransactionDirection == TransactionDirection.DEBIT,
        )
    } else {
        formatInrFromPaise(account.latestBalanceOrSpentPaise)
    }

    MatteCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 0.dp,
        borderColor = androidx.compose.ui.graphics.Color.Transparent,
        contentPadding = 14.dp,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (account.hasUnreadActivity) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(palette.primary),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = account.labelWithMask,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = SandeshMonoType.small,
                    color = palette.onSurfaceMuted,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = valueText,
                        style = if (isBalanceRevealed && !isLastTxnOnly) {
                            SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold)
                        } else {
                            SandeshMonoType.medium.copy(fontWeight = FontWeight.Medium)
                        },
                        color = if (isBalanceRevealed && !isLastTxnOnly) {
                            palette.onSurface
                        } else {
                            palette.onSurfaceMuted
                        },
                    )
                    if (isBalanceRevealed && isLastTxnOnly) {
                        Text(
                            text = stringResource(R.string.finance_last_txn_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceMuted,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = palette.onSurfaceMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
