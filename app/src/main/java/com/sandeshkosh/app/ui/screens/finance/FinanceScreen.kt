package com.sandeshkosh.app.ui.screens.finance

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.sandeshkosh.app.domain.model.FinanceHeroSummary
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.FinanceSection
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.domain.parser.AccountType
import com.sandeshkosh.app.domain.parser.TransactionDirection
import com.sandeshkosh.app.ui.components.charts.CreditUtilizationRing
import com.sandeshkosh.app.ui.components.charts.SpendArcGauge
import com.sandeshkosh.app.ui.components.charts.WeeklyCapsuleBarChart
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteMenuItem
import com.sandeshkosh.app.ui.components.matte.MatteOverflowMenu
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.SandeshKoshSwitch
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshSpacing
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter

@Composable
fun FinanceScreen(
    onOpenAccountLedger: (accountKey: String, isBalanceRevealed: Boolean) -> Unit,
    onOpenAllTransactions: (isBalanceRevealed: Boolean) -> Unit,
    onOpenAskAi: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    viewModel: FinanceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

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
        onOpenAccountLedger = { key -> onOpenAccountLedger(key, uiState.isBalanceRevealed) },
        onOpenAllTransactions = { onOpenAllTransactions(uiState.isBalanceRevealed) },
        onOpenAskAi = onOpenAskAi,
        onOpenReminders = onOpenReminders,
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
    onOpenReminders: () -> Unit = {},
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

    val bankAccountsTitle = stringResource(R.string.finance_section_bank_accounts)
    val creditCardsTitle = stringResource(R.string.finance_section_credit_cards)
    val debitCardsTitle = stringResource(R.string.finance_section_debit_cards)
    val walletsTitle = stringResource(R.string.finance_section_wallets)

    val allBankAccounts = uiState.sections[FinanceSection.ACCOUNTS].orEmpty()
    val (activeBankAccounts, inactiveBankAccounts) = remember(allBankAccounts) {
        FinanceLedgerEngine.partitionByActivity(allBankAccounts)
    }

    AmbientGlassScaffold {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = SandeshSpacing.lg,
                end = SandeshSpacing.lg,
                top = SandeshSpacing.md,
                bottom = 184.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(SandeshSpacing.lg),
        ) {
            // Header: Clean left-aligned Finance + offline/biometric subtitle + overflow menu
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.finance_title),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.finance_subtitle_offline),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceMuted,
                            )
                        }
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more_options),
                                tint = palette.onSurface,
                            )
                        }
                    }

                    MatteOverflowMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        groups = listOf(
                            listOf(
                                MatteMenuItem(
                                    label = stringResource(R.string.finance_menu_all_tx),
                                    icon = Icons.AutoMirrored.Rounded.ListAlt,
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
                        trackColor = palette.chartTrack,
                    )
                }
            }

            uiState.statusMessage?.let { msg ->
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = SandeshCorner.innerPill,
                        containerColor = palette.glassInnerPillBg,
                        contentPadding = SandeshSpacing.md,
                        elevation = 0.dp,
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

            // Hero Summary GlassCard
            item(key = "finance_hero_summary") {
                FinanceHeroGlassCard(
                    summary = uiState.heroSummary,
                    isBalanceRevealed = uiState.isBalanceRevealed,
                    onToggleBalance = onRequestBalanceReveal,
                    onOpenReminders = onOpenReminders,
                )
            }

            if (!uiState.hasAnyAccounts) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = SandeshCorner.card,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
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
                    item(key = "section_$bankAccountsTitle") {
                        FinanceGlassSection(
                            sectionTitle = bankAccountsTitle,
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
                        CollapsibleInactiveAccountsGlassCard(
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
                            FinanceGlassSection(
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
                        .padding(horizontal = SandeshSpacing.xs, vertical = SandeshSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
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

        // Thumb-zone Floating Gradient Pill CTA docked cleanly above FloatingPillBottomBar
        AccentGradientPillButton(
            text = stringResource(R.string.finance_ask_ai_cta),
            leadingIcon = Icons.Rounded.AutoAwesome,
            onClick = onOpenAskAi,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 88.dp),
        )
    }

    // Long-press quick hide sheet
    hideCandidate?.let { target ->
        MatteBottomSheet(
            onDismissRequest = { hideCandidate = null },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SandeshSpacing.xl, vertical = SandeshSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                Text(
                    text = target.labelWithFourDots,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = SandeshSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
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
                    .padding(horizontal = SandeshSpacing.xl, vertical = SandeshSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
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
                        modifier = Modifier.padding(bottom = SandeshSpacing.xl),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        modifier = Modifier.padding(bottom = SandeshSpacing.xl),
                    ) {
                        items(uiState.hiddenAccounts, key = { it.accountKey }) { acc ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = SandeshCorner.innerPill,
                                contentPadding = SandeshSpacing.md,
                                elevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = acc.labelWithFourDots,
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
private fun FinanceHeroGlassCard(
    summary: FinanceHeroSummary,
    isBalanceRevealed: Boolean,
    onToggleBalance: (Boolean) -> Unit,
    onOpenReminders: () -> Unit,
) {
    val palette = LocalMattePalette.current

    val heroAmountText = if (isBalanceRevealed) {
        formatInrFromPaise(summary.netAvailableFundsPaise, alwaysShowDecimals = true)
    } else {
        stringResource(R.string.finance_masked_hero)
    }

    val gaugePrimaryLabel = if (isBalanceRevealed) {
        formatInrFromPaise(summary.currentMonthSpendPaise)
    } else {
        stringResource(R.string.finance_masked_balance)
    }

    val gaugeCaption = if (isBalanceRevealed) {
        stringResource(R.string.finance_spent_this_month_safe, summary.safePercent)
    } else {
        stringResource(R.string.finance_spend_hidden)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = SandeshCorner.hero,
        contentPadding = SandeshSpacing.xl,
        elevation = 14.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.lg)) {
            // Top Row: NET AVAILABLE FUNDS + compact frosted Show balance toggle pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.finance_net_available_funds),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                    ),
                    color = palette.onSurfaceMuted,
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(SandeshCorner.fullPill))
                        .background(palette.glassInnerPillBg)
                        .border(
                            width = 1.dp,
                            color = palette.glassInnerPillBorder,
                            shape = RoundedCornerShape(SandeshCorner.fullPill),
                        )
                        .clickable { onToggleBalance(!isBalanceRevealed) }
                        .padding(start = SandeshSpacing.md, end = SandeshSpacing.xs, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.finance_show_balance),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                        ),
                        color = palette.onSurface,
                    )
                    SandeshKoshSwitch(
                        checked = isBalanceRevealed,
                        onCheckedChange = onToggleBalance,
                        modifier = Modifier.scale(0.76f),
                    )
                }
            }

            // Primary Hero Figure
            Text(
                text = heroAmountText,
                style = SandeshMonoType.heroAmount,
                color = if (isBalanceRevealed) palette.onSurface else palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Middle Split Row: SpendArcGauge (left) + hairline divider + WeeklyCapsuleBarChart (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                Box(
                    modifier = Modifier.weight(1.1f),
                    contentAlignment = Alignment.Center,
                ) {
                    SpendArcGauge(
                        progress = summary.spendProgress,
                        primaryLabel = gaugePrimaryLabel,
                        captionLabel = gaugeCaption,
                        isRevealed = isBalanceRevealed,
                    )
                }

                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(76.dp)
                        .background(palette.glassHairline),
                )

                WeeklyCapsuleBarChart(
                    dailySpendsPaise = summary.weeklyDailySpendsPaise,
                    isRevealed = isBalanceRevealed,
                    modifier = Modifier.weight(0.95f),
                )
            }

            // Footer Strip inside Hero Card: Upcoming Bills pill -> Reminders tab
            if (summary.upcomingBillsCount > 0) {
                val billsLabel = if (isBalanceRevealed && summary.upcomingBillsTotalPaise > 0L) {
                    stringResource(
                        R.string.finance_upcoming_bills_due,
                        summary.upcomingBillsCount,
                        formatInrFromPaise(summary.upcomingBillsTotalPaise),
                    )
                } else {
                    stringResource(
                        R.string.finance_upcoming_bills_masked,
                        summary.upcomingBillsCount,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(SandeshCorner.innerPill))
                        .background(palette.glassInnerPillBg)
                        .border(
                            width = 1.dp,
                            color = palette.glassInnerPillBorder,
                            shape = RoundedCornerShape(SandeshCorner.innerPill),
                        )
                        .clickable(onClick = onOpenReminders)
                        .padding(horizontal = SandeshSpacing.md, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = billsLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                            color = palette.onAccentContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = palette.onAccentContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceGlassSection(
    sectionTitle: String,
    sectionIcon: ImageVector,
    accounts: List<DiscoveredFinanceAccount>,
    isBalanceRevealed: Boolean,
    onAccountClick: (DiscoveredFinanceAccount) -> Unit,
    onAccountLongClick: (DiscoveredFinanceAccount) -> Unit,
) {
    val palette = LocalMattePalette.current

    Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
        Row(
            modifier = Modifier.padding(horizontal = SandeshSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
        ) {
            Icon(
                imageVector = sectionIcon,
                contentDescription = null,
                tint = palette.onSurfaceMuted,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
                color = palette.onSurfaceMuted,
            )
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = SandeshCorner.card,
            contentPadding = 0.dp,
            elevation = 8.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                accounts.forEachIndexed { index, account ->
                    FinanceGlassAccountRow(
                        account = account,
                        sectionIcon = sectionIcon,
                        isBalanceRevealed = isBalanceRevealed,
                        onClick = { onAccountClick(account) },
                        onLongClick = { onAccountLongClick(account) },
                    )
                    if (index < accounts.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = SandeshSpacing.lg),
                            thickness = 0.5.dp,
                            color = palette.glassHairline,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleInactiveAccountsGlassCard(
    accounts: List<DiscoveredFinanceAccount>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    isBalanceRevealed: Boolean,
    onAccountClick: (DiscoveredFinanceAccount) -> Unit,
    onAccountLongClick: (DiscoveredFinanceAccount) -> Unit,
) {
    val palette = LocalMattePalette.current

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = SandeshCorner.card,
        contentPadding = 0.dp,
        elevation = 4.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = SandeshSpacing.lg, vertical = SandeshSpacing.md),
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
                HorizontalDivider(thickness = 0.5.dp, color = palette.glassHairline)
                accounts.forEachIndexed { index, account ->
                    FinanceGlassAccountRow(
                        account = account,
                        sectionIcon = Icons.Rounded.AccountBalance,
                        isBalanceRevealed = isBalanceRevealed,
                        onClick = { onAccountClick(account) },
                        onLongClick = { onAccountLongClick(account) },
                    )
                    if (index < accounts.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = SandeshSpacing.lg),
                            thickness = 0.5.dp,
                            color = palette.glassHairline,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FinanceGlassAccountRow(
    account: DiscoveredFinanceAccount,
    sectionIcon: ImageVector,
    isBalanceRevealed: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val dateLabel = MessageDateTimeFormatter.formatShortDate(account.statusDateMillis)
    val isLastTxnOnly = account.statusLabel == AccountStatusLabel.LAST_TXN_ON
    val isCreditCardWithLimit = account.accountType == AccountType.CREDIT_CARD && account.creditLimitPaise != null

    val valueText = if (!isBalanceRevealed) {
        stringResource(R.string.finance_masked_balance)
    } else if (isLastTxnOnly && account.accountType != AccountType.CREDIT_CARD && account.latestTransactionDirection != null) {
        formatInrFromPaise(
            paise = account.latestBalanceOrSpentPaise,
            includePlusSign = true,
            isDebit = account.latestTransactionDirection == TransactionDirection.DEBIT,
        )
    } else {
        formatInrFromPaise(account.latestBalanceOrSpentPaise)
    }

    val subLineText = when {
        isCreditCardWithLimit -> {
            val limitStr = if (isBalanceRevealed) {
                formatInrFromPaise(account.creditLimitPaise)
            } else {
                stringResource(R.string.finance_masked_balance)
            }
            stringResource(R.string.finance_credit_limit, limitStr)
        }
        account.statusLabel == AccountStatusLabel.AVBL_BAL_ON ->
            stringResource(R.string.finance_avbl_bal_bullet, dateLabel)
        else ->
            stringResource(R.string.finance_last_txn_bullet, dateLabel)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = SandeshSpacing.lg, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
    ) {
        // Monochrome neutral bank/card icon badge with subtle unread dot
        Box(modifier = Modifier.size(36.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.iconBadgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = sectionIcon,
                    contentDescription = null,
                    tint = palette.onSurfaceMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (account.hasUnreadActivity) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(palette.primary),
                )
            }
        }

        // Account Name + Clean 4-dot mask
        Text(
            text = account.labelWithFourDots,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        // Right-aligned tabular figure + Avbl bal / Last txn / Limit sub-label + optional Utilization Ring
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = valueText,
                    style = if (isBalanceRevealed && (!isLastTxnOnly || account.accountType == AccountType.CREDIT_CARD)) {
                        SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold)
                    } else {
                        SandeshMonoType.medium.copy(fontWeight = FontWeight.Medium)
                    },
                    color = if (isBalanceRevealed && (!isLastTxnOnly || account.accountType == AccountType.CREDIT_CARD)) {
                        palette.onSurface
                    } else {
                        palette.onSurfaceMuted
                    },
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subLineText,
                    style = SandeshMonoType.small,
                    color = palette.onSurfaceMuted,
                    maxLines = 1,
                )
            }

            if (account.accountType == AccountType.CREDIT_CARD && account.creditUtilization != null) {
                CreditUtilizationRing(
                    utilization = account.creditUtilization,
                    isRevealed = isBalanceRevealed,
                    size = 24.dp,
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.onSurfaceMuted.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
