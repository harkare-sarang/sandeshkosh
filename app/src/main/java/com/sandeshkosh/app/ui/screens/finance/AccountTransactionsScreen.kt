package com.sandeshkosh.app.ui.screens.finance

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.domain.model.AccountStatusLabel
import com.sandeshkosh.app.domain.model.CreditCardLimitSummary
import com.sandeshkosh.app.domain.model.DiscoveredFinanceAccount
import com.sandeshkosh.app.domain.model.FinanceMaskFormatter
import com.sandeshkosh.app.domain.model.LedgerDuration
import com.sandeshkosh.app.domain.model.LedgerSortOrder
import com.sandeshkosh.app.domain.model.LedgerTypeFilter
import com.sandeshkosh.app.domain.model.MerchantNameFormatter
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.domain.parser.AccountType
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.glass.GlassInputField
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.SimBadgePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshSpacing
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountTransactionsScreen(
    onBackClick: () -> Unit,
    onOpenThread: (threadId: Long) -> Unit,
    onOpenAskAi: (scopedPrompt: String) -> Unit = {},
    onOpenReminders: () -> Unit = {},
    viewModel: AccountTransactionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val bioTitle = stringResource(R.string.finance_biometric_title)
    val bioSubtitle = stringResource(R.string.finance_biometric_subtitle)

    fun toggleBalanceVisibility() {
        if (uiState.isBalanceRevealed) {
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
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        Toast.makeText(activity, errString, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
        runCatching {
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(bioTitle)
                    .setSubtitle(bioSubtitle)
                    .setAllowedAuthenticators(authenticators)
                    .build()
            )
        }.onFailure { viewModel.setBalanceRevealed(true) }
    }

    AccountTransactionsScreenContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onOpenThread = onOpenThread,
        onOpenAskAi = onOpenAskAi,
        onOpenReminders = onOpenReminders,
        onToggleBalanceVisibility = ::toggleBalanceVisibility,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onToggleCrossAccountFilter = viewModel::toggleCrossAccountFilter,
        onSetDuration = viewModel::setDuration,
        onClearCustomDateRange = viewModel::clearCustomDateRange,
        onSetTypeFilter = viewModel::setTypeFilter,
        onClearAllFilters = viewModel::clearAllFilters,
        onInspectTransaction = viewModel::inspectTransaction,
        onSetSortOrder = viewModel::setSortOrder,
        onSetCustomDateRange = viewModel::setCustomDateRange,
        onSaveManualCreditLimit = viewModel::saveManualCreditLimit,
        onClearManualCreditLimit = viewModel::clearManualCreditLimit,
        onDismissInspection = viewModel::dismissInspection,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AccountTransactionsScreenContent(
    uiState: AccountTransactionsUiState,
    initialSearchExpanded: Boolean = false,
    onBackClick: () -> Unit = {},
    onOpenThread: (threadId: Long) -> Unit = {},
    onOpenAskAi: (scopedPrompt: String) -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onToggleBalanceVisibility: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onToggleCrossAccountFilter: (String) -> Unit = {},
    onSetDuration: (LedgerDuration) -> Unit = {},
    onClearCustomDateRange: () -> Unit = {},
    onSetTypeFilter: (LedgerTypeFilter) -> Unit = {},
    onClearAllFilters: () -> Unit = {},
    onInspectTransaction: (FinancialTransactionEntity) -> Unit = {},
    onSetSortOrder: (LedgerSortOrder) -> Unit = {},
    onSetCustomDateRange: (Long, Long) -> Unit = { _, _ -> },
    onSaveManualCreditLimit: (Double) -> Unit = {},
    onClearManualCreditLimit: () -> Unit = {},
    onDismissInspection: () -> Unit = {},
) {
    val palette = LocalMattePalette.current
    var isSearchExpanded by remember(initialSearchExpanded) {
        mutableStateOf(initialSearchExpanded || uiState.searchQuery.isNotBlank())
    }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var showLimitDialog by remember { mutableStateOf(false) }
    var showPeriodMenu by remember { mutableStateOf(false) }

    val isMasked = uiState.isMasked
    val account = uiState.accountInfo
    val last4 = account?.accountMask?.takeLast(4).orEmpty()

    val topTitle = if (uiState.isCrossAccountMode) {
        stringResource(R.string.finance_all_transactions)
    } else {
        account?.displayName ?: stringResource(R.string.finance_all_transactions)
    }

    val topSubtitle = when {
        uiState.isCrossAccountMode -> stringResource(R.string.finance_tx_count, uiState.transactionCount)
        account == null -> stringResource(R.string.finance_tx_count, uiState.transactionCount)
        account.accountType == AccountType.CREDIT_CARD && last4.isNotBlank() ->
            stringResource(R.string.detail_card_subtitle, last4, uiState.transactionCount)
        account.accountType == AccountType.DEBIT_CARD && last4.isNotBlank() ->
            stringResource(R.string.detail_debit_card_subtitle, last4, uiState.transactionCount)
        last4.isNotBlank() ->
            stringResource(R.string.detail_ac_subtitle, last4, uiState.transactionCount)
        else -> stringResource(R.string.finance_tx_count, uiState.transactionCount)
    }

    val periodLabel = durationShortLabel(uiState.duration, uiState.isCreditCard)

    val askAiCtaLabel = if (uiState.isCreditCard) {
        stringResource(R.string.detail_ask_ai_card)
    } else {
        stringResource(R.string.detail_ask_ai_account)
    }

    val askAiScopedPrompt = remember(account, uiState.isCreditCard) {
        when {
            account == null -> "Summarize my recent spending across all accounts"
            uiState.isCreditCard && last4.isNotBlank() ->
                "Summarize my ${account.displayName} credit card ending $last4 spends this month"
            last4.isNotBlank() ->
                "Summarize transactions on my ${account.displayName} account ending $last4"
            else -> "Summarize my ${account.displayName} transactions"
        }
    }

    AmbientGlassScaffold {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // 1. Minimal Top App Bar (Back + 2-line title stack + Search & Privacy Mask icons)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SandeshSpacing.sm, vertical = SandeshSpacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = palette.onSurface,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = SandeshSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                            ),
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = topSubtitle,
                            style = SandeshMonoType.small.copy(fontSize = 12.sp),
                            color = palette.onSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = {
                            if (isSearchExpanded) {
                                onSearchQueryChange("")
                                isSearchExpanded = false
                            } else {
                                isSearchExpanded = true
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.finance_search_merchant_hint),
                            tint = if (isSearchExpanded) palette.primary else palette.onSurface,
                        )
                    }

                    IconButton(onClick = onToggleBalanceVisibility) {
                        Icon(
                            imageVector = if (uiState.isBalanceRevealed) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = stringResource(R.string.finance_show_balance),
                            tint = if (uiState.isBalanceRevealed) palette.primary else palette.onSurfaceMuted,
                        )
                    }
                }

                // Inline animated frosted search bar when toggled ON
                AnimatedVisibility(
                    visible = isSearchExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SandeshSpacing.sm, vertical = SandeshSpacing.xs)
                            .clip(RoundedCornerShape(SandeshCorner.fullPill))
                            .background(palette.glassSurface)
                            .border(1.dp, palette.glassBorderStart, RoundedCornerShape(SandeshCorner.fullPill))
                            .padding(horizontal = SandeshSpacing.md, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.onSurfaceMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = uiState.searchQuery,
                                onValueChange = onSearchQueryChange,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                                cursorBrush = SolidColor(palette.primary),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (uiState.searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.finance_search_merchant_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.onSurfaceMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                        if (uiState.searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = palette.onSurfaceMuted,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onSearchQueryChange("") },
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SandeshSpacing.lg,
                    end = SandeshSpacing.lg,
                    top = SandeshSpacing.sm,
                    bottom = 128.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.lg),
            ) {
                // 2. Dedicated Hero Card: Option 3 (Credit Card) OR Option 1 (Bank / Debit Account)
                item(key = "detail_hero_card") {
                    if (uiState.isCreditCard && uiState.creditCardLimitSummary != null) {
                        CreditCardHeroGlassCard(
                            cycleSpendPaise = uiState.totalDebitedPaise,
                            duration = uiState.duration,
                            limitSummary = uiState.creditCardLimitSummary,
                            hasManualLimit = uiState.hasManualCreditLimit,
                            statementDueBill = uiState.activeStatementDueBill,
                            isMasked = isMasked,
                            onEditLimitClick = { showLimitDialog = true },
                            onOpenReminders = onOpenReminders,
                        )
                    } else {
                        BankAccountHeroGlassCard(
                            account = account,
                            totalDebitedPaise = uiState.totalDebitedPaise,
                            totalCreditedPaise = uiState.totalCreditedPaise,
                            periodLabel = periodLabel,
                            isMasked = isMasked,
                            showPeriodMenu = showPeriodMenu,
                            onTogglePeriodMenu = { showPeriodMenu = it },
                            onSelectDuration = { dur ->
                                showPeriodMenu = false
                                if (dur == LedgerDuration.CUSTOM) {
                                    showDateRangeDialog = true
                                } else {
                                    onSetDuration(dur)
                                }
                            },
                        )
                    }
                }

                // Multi-account selector when in Cross-Account mode
                if (uiState.isCrossAccountMode && uiState.allAccounts.isNotEmpty()) {
                    item(key = "cross_accounts_row") {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        ) {
                            uiState.allAccounts.forEach { acc ->
                                val isSel = acc.accountKey in uiState.selectedCrossAccounts
                                FrostedFilterPill(
                                    label = acc.labelWithFourDots,
                                    selected = isSel,
                                    onClick = { onToggleCrossAccountFilter(acc.accountKey) },
                                )
                            }
                        }
                    }
                }

                // 3. Single Slim Filter Row + Circular Filter & Sort Button
                item(key = "slim_filter_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (uiState.isCreditCard) {
                                Box {
                                    FrostedFilterPill(
                                        label = periodLabel,
                                        selected = uiState.duration != LedgerDuration.ALL_TIME,
                                        showDot = false,
                                        trailingChevron = true,
                                        onClick = { showPeriodMenu = true },
                                    )
                                    PeriodDropdownMenu(
                                        expanded = showPeriodMenu,
                                        isCreditCard = true,
                                        onDismiss = { showPeriodMenu = false },
                                        onSelect = { dur ->
                                            showPeriodMenu = false
                                            if (dur == LedgerDuration.CUSTOM) {
                                                showDateRangeDialog = true
                                            } else {
                                                onSetDuration(dur)
                                            }
                                        },
                                    )
                                }
                                listOf(
                                    LedgerTypeFilter.ALL to stringResource(R.string.finance_filter_all),
                                    LedgerTypeFilter.DEBITS to stringResource(R.string.detail_spends),
                                    LedgerTypeFilter.REFUNDS to stringResource(R.string.finance_filter_refunds),
                                ).forEach { (filter, label) ->
                                    FrostedFilterPill(
                                        label = label,
                                        selected = uiState.typeFilter == filter,
                                        onClick = { onSetTypeFilter(filter) },
                                    )
                                }
                            } else {
                                listOf(
                                    LedgerTypeFilter.ALL to stringResource(R.string.finance_filter_all),
                                    LedgerTypeFilter.DEBITS to stringResource(R.string.finance_filter_debits),
                                    LedgerTypeFilter.CREDITS to stringResource(R.string.finance_filter_credits),
                                    LedgerTypeFilter.UPI to stringResource(R.string.finance_filter_upi),
                                ).forEach { (filter, label) ->
                                    FrostedFilterPill(
                                        label = label,
                                        selected = uiState.typeFilter == filter,
                                        onClick = { onSetTypeFilter(filter) },
                                    )
                                }
                            }
                        }

                        // Circular frosted Filter & Sort button with subtle burnt-tangerine active dot
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.glassSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (uiState.hasNonDefaultSheetFilters) palette.primary else palette.glassBorderStart,
                                    shape = CircleShape,
                                )
                                .clickable { showFilterSheet = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.detail_filter_sort_title),
                                tint = if (uiState.hasNonDefaultSheetFilters) palette.primary else palette.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            if (uiState.hasNonDefaultSheetFilters) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(palette.primary),
                                )
                            }
                        }
                    }
                }

                // 4. Unified Monthly GlassCard Transaction Ledger
                if (uiState.monthlyGroups.isEmpty()) {
                    item(key = "empty_ledger") {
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
                                if (uiState.hasActiveFilters) {
                                    MattePill(
                                        text = stringResource(R.string.action_clear_filters),
                                        selected = true,
                                        onClick = onClearAllFilters,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    uiState.monthlyGroups.forEach { group ->
                        item(key = "month_group_${group.monthYearKey}") {
                            Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
                                // Borderless uppercase month header + tabular net/total right
                                val netPaise = group.totalCreditedPaise - group.totalDebitedPaise
                                val headerTotalText = when {
                                    uiState.isCreditCard -> FinanceMaskFormatter.formatCurrency(
                                        paise = group.totalDebitedPaise,
                                        isMasked = isMasked,
                                        isDebit = group.totalDebitedPaise > 0L,
                                    )
                                    group.totalDebitedPaise > 0L && group.totalCreditedPaise == 0L ->
                                        FinanceMaskFormatter.formatCurrency(
                                            paise = group.totalDebitedPaise,
                                            isMasked = isMasked,
                                            isDebit = true,
                                        )
                                    group.totalCreditedPaise > 0L && group.totalDebitedPaise == 0L ->
                                        FinanceMaskFormatter.formatCurrency(
                                            paise = group.totalCreditedPaise,
                                            isMasked = isMasked,
                                            includePlusSign = true,
                                        )
                                    else -> FinanceMaskFormatter.formatCurrency(
                                        paise = netPaise,
                                        isMasked = isMasked,
                                        includePlusSign = netPaise > 0L,
                                        isDebit = netPaise < 0L,
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = SandeshSpacing.xs),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = group.headerLabel.uppercase(Locale.ENGLISH),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.7.sp,
                                        ),
                                        color = palette.onSurfaceMuted,
                                    )
                                    Text(
                                        text = headerTotalText,
                                        style = SandeshMonoType.small.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                        ),
                                        color = palette.onSurfaceMuted,
                                    )
                                }

                                // One grouped GlassCard per month with 0.5dp hairline dividers
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = SandeshCorner.card,
                                    contentPadding = 0.dp,
                                    elevation = 8.dp,
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        group.transactions.forEachIndexed { idx, tx ->
                                            CleanLedgerTransactionRow(
                                                tx = tx,
                                                isCreditCard = uiState.isCreditCard,
                                                isMasked = isMasked,
                                                showAccountTag = uiState.isCrossAccountMode,
                                                onClick = { onInspectTransaction(tx) },
                                            )
                                            if (idx < group.transactions.lastIndex) {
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
                    }
                }
            }
        }

        // Thumb-Zone Floating Primary CTA (Scoped Ask AI)
        AccentGradientPillButton(
            text = askAiCtaLabel,
            leadingIcon = Icons.Rounded.AutoAwesome,
            onClick = { onOpenAskAi(askAiScopedPrompt) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = SandeshSpacing.lg),
        )
    }

    // Unified Filter & Sort Modal Bottom Sheet
    if (showFilterSheet) {
        MatteBottomSheet(
            onDismissRequest = { showFilterSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SandeshSpacing.xl, vertical = SandeshSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.lg),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.detail_filter_sort_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.onSurface,
                    )
                    if (uiState.hasActiveFilters || uiState.sortOrder != LedgerSortOrder.DATE_NEWEST) {
                        TextButton(
                            onClick = {
                                onClearAllFilters()
                                showFilterSheet = false
                            },
                        ) {
                            Text(stringResource(R.string.action_clear_filters), color = palette.primary)
                        }
                    }
                }

                // Date Range
                Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
                    Text(
                        text = stringResource(R.string.detail_date_range),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onSurfaceMuted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                    ) {
                        listOf(
                            LedgerDuration.THIS_MONTH to if (uiState.isCreditCard) {
                                stringResource(R.string.detail_this_cycle)
                            } else {
                                stringResource(R.string.finance_duration_this_month)
                            },
                            LedgerDuration.LAST_MONTH to stringResource(R.string.finance_duration_last_month),
                            LedgerDuration.LAST_3_MONTHS to stringResource(R.string.finance_duration_3m),
                            LedgerDuration.LAST_6_MONTHS to stringResource(R.string.detail_duration_6m),
                            LedgerDuration.ALL_TIME to stringResource(R.string.finance_duration_all_time),
                            LedgerDuration.CUSTOM to stringResource(R.string.finance_duration_custom),
                        ).forEach { (dur, label) ->
                            FrostedFilterPill(
                                label = label,
                                selected = uiState.duration == dur,
                                onClick = {
                                    if (dur == LedgerDuration.CUSTOM) {
                                        showFilterSheet = false
                                        showDateRangeDialog = true
                                    } else {
                                        onSetDuration(dur)
                                    }
                                },
                            )
                        }
                    }
                }

                // Payment Mode
                Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
                    Text(
                        text = stringResource(R.string.detail_payment_mode),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onSurfaceMuted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                    ) {
                        listOf(
                            LedgerTypeFilter.ALL to stringResource(R.string.finance_filter_all),
                            LedgerTypeFilter.UPI to stringResource(R.string.finance_filter_upi),
                            LedgerTypeFilter.IMPS_NEFT to stringResource(R.string.detail_filter_imps_neft),
                            LedgerTypeFilter.CARD to stringResource(R.string.detail_filter_card_pos),
                            LedgerTypeFilter.ATM to stringResource(R.string.detail_filter_atm_autopay),
                        ).forEach { (mode, label) ->
                            FrostedFilterPill(
                                label = label,
                                selected = uiState.typeFilter == mode,
                                onClick = { onSetTypeFilter(mode) },
                            )
                        }
                    }
                }

                // Sort Order
                Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.xs)) {
                    Text(
                        text = stringResource(R.string.detail_sort_order),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onSurfaceMuted,
                    )
                    listOf(
                        LedgerSortOrder.DATE_NEWEST to stringResource(R.string.finance_sort_newest),
                        LedgerSortOrder.DATE_OLDEST to stringResource(R.string.finance_sort_oldest),
                        LedgerSortOrder.AMOUNT_HIGH_LOW to stringResource(R.string.finance_sort_high_low),
                        LedgerSortOrder.AMOUNT_LOW_HIGH to stringResource(R.string.finance_sort_low_high),
                    ).forEach { (order, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSetSortOrder(order)
                                    showFilterSheet = false
                                }
                                .padding(horizontal = SandeshSpacing.xs, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        ) {
                            RadioButton(
                                selected = uiState.sortOrder == order,
                                onClick = {
                                    onSetSortOrder(order)
                                    showFilterSheet = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = palette.primary),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurface,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(SandeshSpacing.md))
            }
        }
    }

    // Custom Date Range Picker Dialog
    if (showDateRangeDialog) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = uiState.customStartMillis,
            initialSelectedEndDateMillis = uiState.customEndMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            onSetCustomDateRange(s, e)
                        }
                        showDateRangeDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_apply), color = palette.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.onSurfaceMuted)
                }
            },
        ) {
            DateRangePicker(state = pickerState)
        }
    }

    // Set / Edit Manual Credit Limit Frosted Bottom Sheet (100% On-Device Room Storage)
    if (showLimitDialog) {
        val initialLimitRupees = uiState.creditCardLimitSummary?.effectiveTotalLimitPaise
            ?.let { (it / 100L).toString() }
            .orEmpty()
        var limitInput by remember(showLimitDialog) { mutableStateOf(initialLimitRupees) }

        MatteBottomSheet(
            onDismissRequest = { showLimitDialog = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = SandeshSpacing.xl, vertical = SandeshSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                Text(
                    text = stringResource(R.string.detail_set_limit_dialog_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurface,
                )
                GlassInputField(
                    value = limitInput,
                    onValueChange = { raw -> limitInput = raw.filter { it.isDigit() || it == '.' } },
                    placeholder = stringResource(R.string.detail_set_limit_dialog_hint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(
                    text = stringResource(R.string.detail_set_limit_on_device_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = SandeshSpacing.xs, bottom = SandeshSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (uiState.hasManualCreditLimit) {
                        TextButton(
                            onClick = {
                                onClearManualCreditLimit()
                                showLimitDialog = false
                            },
                        ) {
                            Text(stringResource(R.string.detail_clear_limit), color = palette.danger)
                        }
                    } else {
                        Spacer(modifier = Modifier.size(1.dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { showLimitDialog = false }) {
                            Text(stringResource(R.string.action_cancel), color = palette.onSurfaceMuted)
                        }
                        AccentGradientPillButton(
                            text = stringResource(R.string.detail_save_limit),
                            onClick = {
                                val parsed = limitInput.toDoubleOrNull()
                                if (parsed != null && parsed > 0.0) {
                                    onSaveManualCreditLimit(parsed)
                                }
                                showLimitDialog = false
                            },
                        )
                    }
                }
            }
        }
    }

    // Raw SMS Inspection Bottom Sheet
    uiState.inspectedTx?.let { tx ->
        MatteBottomSheet(
            onDismissRequest = onDismissInspection,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SandeshSpacing.xl, vertical = SandeshSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                Text(
                    text = stringResource(R.string.finance_source_sms_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.inspectedSourceSms?.address ?: tx.bankName,
                        style = SandeshMonoType.medium,
                        color = palette.primary,
                    )
                    SimBadgePill(
                        simSlot = SimSlot.fromSlotNumber(uiState.inspectedSourceSms?.simSlot ?: 0)
                    )
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = SandeshCorner.innerPill,
                    contentPadding = SandeshSpacing.md,
                    elevation = 0.dp,
                ) {
                    Text(
                        text = uiState.inspectedSourceSms?.body ?: "${MerchantNameFormatter.format(tx.merchantOrCounterparty)} • ${
                            MessageDateTimeFormatter.formatFinanceTimestamp(tx.timestamp)
                        }",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = SandeshSpacing.lg),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MattePill(
                        text = stringResource(R.string.finance_view_in_thread),
                        selected = true,
                        onClick = {
                            val tid = tx.threadId
                            onDismissInspection()
                            onOpenThread(tid)
                        },
                    )
                }
            }
        }
    }
}

// ============================================================================
// Option 1: Bank & Debit Account Hero Card (Clean Compact Ledger)
// ============================================================================
@Composable
private fun BankAccountHeroGlassCard(
    account: DiscoveredFinanceAccount?,
    totalDebitedPaise: Long,
    totalCreditedPaise: Long,
    periodLabel: String,
    isMasked: Boolean,
    showPeriodMenu: Boolean,
    onTogglePeriodMenu: (Boolean) -> Unit,
    onSelectDuration: (LedgerDuration) -> Unit,
) {
    val palette = LocalMattePalette.current
    val hasTrueBalance = account?.statusLabel == AccountStatusLabel.AVBL_BAL_ON
    val caption = if (hasTrueBalance && account != null) {
        val balDate = MessageDateTimeFormatter.formatShortDate(account.statusDateMillis)
            .uppercase(Locale.ENGLISH)
        stringResource(R.string.detail_available_balance_on, balDate)
    } else if (hasTrueBalance) {
        stringResource(R.string.detail_available_balance)
    } else {
        stringResource(R.string.detail_latest_activity)
    }
    val primaryAmountPaise = account?.latestBalanceOrSpentPaise
        ?: (totalCreditedPaise - totalDebitedPaise)
    val heroText = FinanceMaskFormatter.formatCurrency(
        paise = primaryAmountPaise,
        isMasked = isMasked,
        alwaysShowDecimals = true,
    )

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = SandeshCorner.hero,
        contentPadding = SandeshSpacing.xl,
        elevation = 12.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SandeshSpacing.xs),
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = palette.onSurfaceMuted,
                    )
                    Text(
                        text = heroText,
                        style = SandeshMonoType.heroAmount,
                        color = if (!isMasked) palette.onSurface else palette.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    FrostedFilterPill(
                        label = periodLabel,
                        selected = false,
                        showDot = false,
                        trailingChevron = true,
                        onClick = { onTogglePeriodMenu(true) },
                    )
                    PeriodDropdownMenu(
                        expanded = showPeriodMenu,
                        isCreditCard = false,
                        onDismiss = { onTogglePeriodMenu(false) },
                        onSelect = onSelectDuration,
                    )
                }
            }

            // Middle 8dp horizontal two-tone proportion bar (Debited vs Credited)
            DebitCreditProportionBar(
                debitedPaise = totalDebitedPaise,
                creditedPaise = totalCreditedPaise,
                isMasked = isMasked,
            )

            // Bottom 2-Column Summary: Debited (left) & Credited (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.detail_debited),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceMuted,
                    )
                    Text(
                        text = FinanceMaskFormatter.formatCurrency(
                            paise = totalDebitedPaise,
                            isMasked = isMasked,
                            isDebit = totalDebitedPaise > 0L,
                        ),
                        style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                        color = if (isMasked) palette.onSurfaceMuted else palette.danger,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail_credited),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceMuted,
                    )
                    Text(
                        text = FinanceMaskFormatter.formatCurrency(
                            paise = totalCreditedPaise,
                            isMasked = isMasked,
                            includePlusSign = totalCreditedPaise > 0L,
                        ),
                        style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                        color = if (isMasked) palette.onSurfaceMuted else palette.success,
                    )
                }
            }
        }
    }
}

@Composable
private fun DebitCreditProportionBar(
    debitedPaise: Long,
    creditedPaise: Long,
    isMasked: Boolean,
) {
    val palette = LocalMattePalette.current
    val total = debitedPaise + creditedPaise

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = palette.chartTrack,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radius,
        )
        if (isMasked || total <= 0L) return@Canvas

        val gapPx = if (debitedPaise > 0L && creditedPaise > 0L) 3.dp.toPx() else 0f
        val usableWidth = (size.width - gapPx).coerceAtLeast(0f)
        val debitRatio = (debitedPaise.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
        val debitWidth = usableWidth * debitRatio
        val creditWidth = usableWidth - debitWidth

        if (debitWidth > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(palette.danger, palette.accentGradientEnd),
                    startX = 0f,
                    endX = debitWidth,
                ),
                topLeft = Offset.Zero,
                size = Size(debitWidth, size.height),
                cornerRadius = radius,
            )
        }
        if (creditWidth > 0f) {
            drawRoundRect(
                color = palette.success,
                topLeft = Offset(debitWidth + gapPx, 0f),
                size = Size(creditWidth, size.height),
                cornerRadius = radius,
            )
        }
    }
}

// ============================================================================
// Option 3: Credit Card Hero Card (Limit & Cycle Focused)
// ============================================================================
@Composable
private fun CreditCardHeroGlassCard(
    cycleSpendPaise: Long,
    duration: LedgerDuration,
    limitSummary: CreditCardLimitSummary,
    hasManualLimit: Boolean,
    statementDueBill: ReminderEntity?,
    isMasked: Boolean,
    onEditLimitClick: () -> Unit,
    onOpenReminders: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val spendCaption = when (duration) {
        LedgerDuration.THIS_MONTH -> stringResource(R.string.detail_current_cycle_spend)
        LedgerDuration.LAST_MONTH -> stringResource(R.string.detail_last_month_spend)
        LedgerDuration.ALL_TIME -> stringResource(R.string.detail_all_time_spend)
        else -> stringResource(R.string.detail_period_spend)
    }

    val limitBtnLabel = if (hasManualLimit || limitSummary.effectiveTotalLimitPaise != null) {
        stringResource(R.string.detail_edit_limit)
    } else {
        stringResource(R.string.detail_set_limit)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = SandeshCorner.hero,
        contentPadding = SandeshSpacing.xl,
        elevation = 12.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md)) {
            // Top Row: CURRENT CYCLE SPEND + Edit/Set Limit button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SandeshSpacing.xs),
                ) {
                    Text(
                        text = spendCaption,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = palette.onSurfaceMuted,
                    )
                    Text(
                        text = FinanceMaskFormatter.formatCurrency(
                            paise = cycleSpendPaise,
                            isMasked = isMasked,
                            alwaysShowDecimals = true,
                        ),
                        style = SandeshMonoType.heroAmount,
                        color = if (!isMasked) palette.onSurface else palette.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(SandeshCorner.fullPill))
                        .background(palette.glassInnerPillBg)
                        .border(1.dp, palette.glassInnerPillBorder, RoundedCornerShape(SandeshCorner.fullPill))
                        .clickable(onClick = onEditLimitClick)
                        .padding(horizontal = SandeshSpacing.md, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.xs),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = limitBtnLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onSurface,
                    )
                }
            }

            // Middle: Utilization Bar + 3-column breakdown OR Graceful Fallback
            val effectiveTotal = limitSummary.effectiveTotalLimitPaise
            if (effectiveTotal != null && limitSummary.usedLimitPaise != null && limitSummary.remainingLimitPaise != null) {
                CreditLimitUtilizationBar(
                    fraction = limitSummary.utilizationFraction ?: 0f,
                    isMasked = isMasked,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.detail_used),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = palette.onSurfaceMuted,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.xs),
                        ) {
                            Text(
                                text = FinanceMaskFormatter.formatCurrency(
                                    paise = limitSummary.usedLimitPaise,
                                    isMasked = isMasked,
                                ),
                                style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                                color = if (isMasked) palette.onSurfaceMuted else palette.onSurface,
                            )
                            Text(
                                text = FinanceMaskFormatter.formatPercent(
                                    percent = limitSummary.utilizationPercent ?: 0,
                                    isMasked = isMasked,
                                ),
                                style = SandeshMonoType.small,
                                color = palette.onSurfaceMuted,
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_remaining),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = palette.onSurfaceMuted,
                        )
                        Text(
                            text = FinanceMaskFormatter.formatCurrency(
                                paise = limitSummary.remainingLimitPaise,
                                isMasked = isMasked,
                            ),
                            style = SandeshMonoType.medium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isMasked) palette.onSurfaceMuted else palette.success,
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_total_limit),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = palette.onSurfaceMuted,
                        )
                        Text(
                            text = FinanceMaskFormatter.formatCurrency(
                                paise = effectiveTotal,
                                isMasked = isMasked,
                            ),
                            style = SandeshMonoType.medium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.onSurfaceMuted,
                        )
                    }
                }
            } else {
                // Graceful fallback when no explicit Total Limit is known (never fabricate Spend + AvlLimit)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (limitSummary.latestAvailableLimitPaise != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.detail_available_limit),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = palette.onSurfaceMuted,
                            )
                            Text(
                                text = FinanceMaskFormatter.formatCurrency(
                                    paise = limitSummary.latestAvailableLimitPaise,
                                    isMasked = isMasked,
                                ),
                                style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                                color = if (isMasked) palette.onSurfaceMuted else palette.onSurface,
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.detail_tap_set_limit),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                        modifier = Modifier.clickable(onClick = onEditLimitClick),
                    )
                }
            }

            // Conditional Statement Due Sub-Pill
            statementDueBill?.let { bill ->
                val dueDateStr = bill.dueDateText?.takeIf { it.isNotBlank() }
                    ?: MessageDateTimeFormatter.formatShortDate(bill.dueDateMillis ?: bill.dueTimestamp)
                val billText = if (isMasked || bill.amountPaise == null) {
                    stringResource(R.string.detail_statement_due_masked, dueDateStr)
                } else {
                    stringResource(
                        R.string.detail_statement_due,
                        formatInrFromPaise(bill.amountPaise),
                        dueDateStr,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(SandeshCorner.innerPill))
                        .background(palette.glassInnerPillBg)
                        .border(1.dp, palette.glassInnerPillBorder, RoundedCornerShape(SandeshCorner.innerPill))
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
                            text = billText,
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
private fun CreditLimitUtilizationBar(
    fraction: Float,
    isMasked: Boolean,
) {
    val palette = LocalMattePalette.current
    val clamped = fraction.coerceIn(0f, 1f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = palette.chartTrack,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radius,
        )
        if (isMasked || clamped <= 0f) return@Canvas

        val fillWidth = (size.width * clamped).coerceAtLeast(size.height)
        val brush = if (clamped >= 0.80f) {
            Brush.horizontalGradient(listOf(palette.danger, palette.danger))
        } else {
            Brush.horizontalGradient(
                colors = listOf(palette.accentGradientStart, palette.accentGradientEnd),
                startX = 0f,
                endX = fillWidth,
            )
        }
        drawRoundRect(
            brush = brush,
            topLeft = Offset.Zero,
            size = Size(fillWidth, size.height),
            cornerRadius = radius,
        )
    }
}

// ============================================================================
// Ultra-Clean 2-Line Transaction Row inside Monthly GlassCard
// ============================================================================
@Composable
private fun CleanLedgerTransactionRow(
    tx: FinancialTransactionEntity,
    isCreditCard: Boolean,
    isMasked: Boolean,
    showAccountTag: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val isDebit = tx.direction == "DEBIT"
    val displayMerchant = remember(tx.merchantOrCounterparty) {
        MerchantNameFormatter.format(tx.merchantOrCounterparty)
    }
    val datePart = MessageDateTimeFormatter.formatShortDate(tx.timestamp)
    val timePart = MessageDateTimeFormatter.formatExplicitDateTime(tx.timestamp).substringAfter(", ", "")
    val metaLine = buildString {
        append(datePart)
        if (timePart.isNotBlank()) {
            append(" • ")
            append(timePart)
        }
        if (tx.paymentChannel.isNotBlank()) {
            append(" • ")
            append(tx.paymentChannel)
        }
        if (showAccountTag && tx.accountMask.isNotBlank() && tx.accountMask != "••0000") {
            append(" • ")
            append(tx.bankName)
            append(" ")
            append(tx.accountMask.takeLast(4))
        }
    }

    val amountText = FinanceMaskFormatter.formatCurrency(
        paise = tx.amountPaise,
        isMasked = isMasked,
        includePlusSign = !isDebit,
        isDebit = isDebit,
    )
    val amountColor = when {
        isMasked -> palette.onSurfaceMuted
        isDebit -> palette.danger
        else -> palette.success
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SandeshSpacing.lg, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
    ) {
        // Left: Monogram avatar for Bank Accounts OR neutral category icon for Credit Cards
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.iconBadgeBg),
            contentAlignment = Alignment.Center,
        ) {
            if (isCreditCard) {
                Icon(
                    imageVector = categoryIconFor(tx.spendCategory),
                    contentDescription = null,
                    tint = palette.onSurfaceMuted,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Text(
                    text = MerchantNameFormatter.initials(displayMerchant),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurfaceMuted,
                )
            }
        }

        // Center: 2-line stack (Title-Cased Merchant + compact inline metadata)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = displayMerchant,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = metaLine,
                style = SandeshMonoType.small,
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Right: Bold tabular amount
        Text(
            text = amountText,
            style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
            color = amountColor,
            maxLines = 1,
        )
    }
}

private fun categoryIconFor(spendCategory: String): ImageVector = when (spendCategory.lowercase(Locale.ENGLISH)) {
    "food" -> Icons.Rounded.Restaurant
    "shopping" -> Icons.Rounded.ShoppingBag
    "travel", "fuel" -> Icons.Rounded.LocalGasStation
    "utilities", "bills" -> Icons.Rounded.ReceiptLong
    "transfers", "cash" -> Icons.Rounded.SwapHoriz
    else -> Icons.Rounded.CreditCard
}

// ============================================================================
// Frosted Filter Pill & Period Dropdown Helper
// ============================================================================
@Composable
private fun FrostedFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    showDot: Boolean = true,
    trailingChevron: Boolean = false,
) {
    val palette = LocalMattePalette.current
    val shape = RoundedCornerShape(SandeshCorner.fullPill)
    val bg = if (selected) palette.glassInnerPillBg else palette.glassSurface
    val borderColor = if (selected) palette.primary.copy(alpha = 0.55f) else palette.glassBorderStart
    val textColor = if (selected) palette.primary else palette.onSurface

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = SandeshSpacing.md, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected && showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.primary),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
        if (trailingChevron) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun PeriodDropdownMenu(
    expanded: Boolean,
    isCreditCard: Boolean,
    onDismiss: () -> Unit,
    onSelect: (LedgerDuration) -> Unit,
) {
    val palette = LocalMattePalette.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
    ) {
        listOf(
            LedgerDuration.THIS_MONTH to if (isCreditCard) {
                stringResource(R.string.detail_this_cycle)
            } else {
                stringResource(R.string.finance_duration_this_month)
            },
            LedgerDuration.LAST_MONTH to stringResource(R.string.finance_duration_last_month),
            LedgerDuration.LAST_3_MONTHS to stringResource(R.string.finance_duration_3m),
            LedgerDuration.LAST_6_MONTHS to stringResource(R.string.detail_duration_6m),
            LedgerDuration.ALL_TIME to stringResource(R.string.finance_duration_all_time),
            LedgerDuration.CUSTOM to stringResource(R.string.finance_duration_custom),
        ).forEach { (dur, label) ->
            DropdownMenuItem(
                text = { Text(label, color = palette.onSurface) },
                onClick = { onSelect(dur) },
            )
        }
    }
}

@Composable
private fun durationShortLabel(duration: LedgerDuration, isCreditCard: Boolean): String = when (duration) {
    LedgerDuration.THIS_MONTH -> if (isCreditCard) {
        stringResource(R.string.detail_this_cycle)
    } else {
        stringResource(R.string.finance_duration_this_month)
    }
    LedgerDuration.LAST_MONTH -> stringResource(R.string.finance_duration_last_month)
    LedgerDuration.LAST_7_DAYS -> stringResource(R.string.finance_duration_7d)
    LedgerDuration.LAST_30_DAYS -> stringResource(R.string.finance_duration_30d)
    LedgerDuration.LAST_3_MONTHS -> stringResource(R.string.finance_duration_3m)
    LedgerDuration.LAST_6_MONTHS -> stringResource(R.string.detail_duration_6m)
    LedgerDuration.ALL_TIME -> stringResource(R.string.finance_duration_all_time)
    LedgerDuration.CUSTOM -> stringResource(R.string.finance_duration_custom)
}
