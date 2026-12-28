package com.sandeshkosh.app.ui.screens.finance

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.domain.model.LedgerDuration
import com.sandeshkosh.app.domain.model.LedgerSortOrder
import com.sandeshkosh.app.domain.model.LedgerTypeFilter
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.ui.components.matte.MatteBackTopBar
import com.sandeshkosh.app.ui.components.matte.MatteBadge
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.components.matte.SimBadgePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AccountTransactionsScreen(
    onBackClick: () -> Unit,
    onOpenThread: (threadId: Long) -> Unit,
    viewModel: AccountTransactionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showSortSheet by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.hideBalancesOnStop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
        onDismissInspection = viewModel::dismissInspection,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun AccountTransactionsScreenContent(
    uiState: AccountTransactionsUiState,
    onBackClick: () -> Unit = {},
    onOpenThread: (threadId: Long) -> Unit = {},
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
    onDismissInspection: () -> Unit = {},
) {
    val palette = LocalMattePalette.current
    var showSortSheet by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }
    val toggleBalanceVisibility = onToggleBalanceVisibility

    val headerTitle = if (uiState.isCrossAccountMode) {
        stringResource(R.string.finance_all_transactions)
    } else {
        uiState.accountInfo?.labelWithMask ?: stringResource(R.string.finance_all_transactions)
    }

    MatteScreenContainer {
        Column(modifier = Modifier.fillMaxSize()) {
            MatteBackTopBar(
                title = headerTitle,
                subtitle = stringResource(R.string.finance_tx_count, uiState.transactionCount),
                onBackClick = onBackClick,
                actions = {
                    if (!uiState.isCrossAccountMode && uiState.accountInfo != null) {
                        val balText = if (uiState.isBalanceRevealed) {
                            formatInrFromPaise(uiState.accountInfo!!.latestBalanceOrSpentPaise)
                        } else {
                            stringResource(R.string.finance_masked_balance)
                        }
                        Row(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clip(CircleShape)
                                .background(palette.accentContainer)
                                .border(1.dp, palette.primary, CircleShape)
                                .clickable { toggleBalanceVisibility() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = balText,
                                style = SandeshMonoType.small.copy(fontWeight = FontWeight.Bold),
                                color = palette.onAccentContainer,
                            )
                            Icon(
                                imageVector = if (uiState.isBalanceRevealed) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = stringResource(R.string.finance_show_balance),
                                tint = palette.onAccentContainer,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                // Summary Totals + Inline Search + Filters
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Totals Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MatteCard(
                                modifier = Modifier.weight(1f),
                                contentPadding = 12.dp,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.finance_total_debited),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.onSurfaceMuted,
                                    )
                                    Text(
                                        text = formatInrFromPaise(uiState.totalDebitedPaise, isDebit = true),
                                        style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.danger,
                                    )
                                }
                            }
                            MatteCard(
                                modifier = Modifier.weight(1f),
                                contentPadding = 12.dp,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.finance_total_credited),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.onSurfaceMuted,
                                    )
                                    Text(
                                        text = formatInrFromPaise(uiState.totalCreditedPaise, includePlusSign = true),
                                        style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.success,
                                    )
                                }
                            }
                        }

                        // Inline Search + Sort Pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(palette.surface)
                                    .border(1.dp, palette.border, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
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

                            MattePill(
                                text = sortShortLabel(uiState.sortOrder),
                                selected = true,
                                onClick = { showSortSheet = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Sort,
                                        contentDescription = null,
                                        tint = palette.onAccentContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }

                        // Multi-account selector when in Cross-Account mode
                        if (uiState.isCrossAccountMode && uiState.allAccounts.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                uiState.allAccounts.forEach { acc ->
                                    val isSel = acc.accountKey in uiState.selectedCrossAccounts
                                    MattePill(
                                        text = acc.labelWithMask,
                                        selected = isSel,
                                        onClick = { onToggleCrossAccountFilter(acc.accountKey) },
                                    )
                                }
                            }
                        }

                        // Duration chips
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                LedgerDuration.ALL_TIME to stringResource(R.string.finance_duration_all_time),
                                LedgerDuration.THIS_MONTH to stringResource(R.string.finance_duration_this_month),
                                LedgerDuration.LAST_MONTH to stringResource(R.string.finance_duration_last_month),
                                LedgerDuration.LAST_7_DAYS to stringResource(R.string.finance_duration_7d),
                                LedgerDuration.LAST_30_DAYS to stringResource(R.string.finance_duration_30d),
                                LedgerDuration.LAST_3_MONTHS to stringResource(R.string.finance_duration_3m),
                            ).forEach { (dur, label) ->
                                MattePill(
                                    text = label,
                                    selected = uiState.duration == dur,
                                    onClick = { onSetDuration(dur) },
                                )
                            }

                            val customRangeText = if (uiState.duration == LedgerDuration.CUSTOM &&
                                uiState.customStartMillis != null &&
                                uiState.customEndMillis != null
                            ) {
                                "${MessageDateTimeFormatter.formatShortDate(uiState.customStartMillis!!)} – ${
                                    MessageDateTimeFormatter.formatShortDate(uiState.customEndMillis!!)
                                } ×"
                            } else {
                                stringResource(R.string.finance_duration_custom)
                            }
                            MattePill(
                                text = customRangeText,
                                selected = uiState.duration == LedgerDuration.CUSTOM,
                                onClick = {
                                    if (uiState.duration == LedgerDuration.CUSTOM) {
                                        onClearCustomDateRange()
                                    } else {
                                        showDateRangeDialog = true
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = if (uiState.duration == LedgerDuration.CUSTOM) palette.onAccentContainer else palette.onSurfaceMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }

                        // Type filter chips + Clear Filters
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                LedgerTypeFilter.ALL to stringResource(R.string.finance_filter_all),
                                LedgerTypeFilter.DEBITS to stringResource(R.string.finance_filter_debits),
                                LedgerTypeFilter.CREDITS to stringResource(R.string.finance_filter_credits),
                                LedgerTypeFilter.REFUNDS to stringResource(R.string.finance_filter_refunds),
                                LedgerTypeFilter.UPI to stringResource(R.string.finance_filter_upi),
                                LedgerTypeFilter.CARD to stringResource(R.string.finance_filter_card),
                                LedgerTypeFilter.ATM to stringResource(R.string.finance_filter_atm),
                            ).forEach { (filter, label) ->
                                MattePill(
                                    text = label,
                                    selected = uiState.typeFilter == filter,
                                    onClick = { onSetTypeFilter(filter) },
                                )
                            }
                            if (uiState.hasActiveFilters) {
                                MattePill(
                                    text = stringResource(R.string.action_clear_filters),
                                    selected = false,
                                    onClick = onClearAllFilters,
                                )
                            }
                        }
                    }
                }

                if (uiState.monthlyGroups.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                            MatteCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = stringResource(R.string.finance_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSurface,
                                )
                            }
                        }
                    }
                } else {
                    uiState.monthlyGroups.forEach { group ->
                        stickyHeader(key = "header_${group.monthYearKey}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.canvas)
                                    .border(0.5.dp, palette.border)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = group.headerLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.onSurface,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (group.totalDebitedPaise > 0L) {
                                        Text(
                                            text = formatInrFromPaise(group.totalDebitedPaise, isDebit = true),
                                            style = SandeshMonoType.small.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.danger,
                                        )
                                    }
                                    if (group.totalCreditedPaise > 0L) {
                                        Text(
                                            text = formatInrFromPaise(group.totalCreditedPaise, includePlusSign = true),
                                            style = SandeshMonoType.small.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.success,
                                        )
                                    }
                                }
                            }
                        }

                        items(
                            items = group.transactions,
                            key = { it.id },
                        ) { tx ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                                LedgerTransactionRow(
                                    tx = tx,
                                    showAccountTag = uiState.isCrossAccountMode,
                                    onClick = { onInspectTransaction(tx) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        MatteBottomSheet(
            onDismissRequest = { showSortSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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
                                showSortSheet = false
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(
                            selected = uiState.sortOrder == order,
                            onClick = {
                                onSetSortOrder(order)
                                showSortSheet = false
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
                Box(modifier = Modifier.padding(bottom = 12.dp))
            }
        }
    }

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
                    }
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

    uiState.inspectedTx?.let { tx ->
        MatteBottomSheet(
            onDismissRequest = onDismissInspection,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                MatteCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = palette.surface,
                    contentPadding = 12.dp,
                ) {
                    Text(
                        text = uiState.inspectedSourceSms?.body ?: "${tx.merchantOrCounterparty} • ${
                            MessageDateTimeFormatter.formatFinanceTimestamp(tx.timestamp)
                        }",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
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

@Composable
private fun LedgerTransactionRow(
    tx: FinancialTransactionEntity,
    showAccountTag: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val isDebit = tx.direction == "DEBIT"
    val amountColor = if (isDebit) palette.danger else palette.success

    MatteCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = tx.merchantOrCounterparty,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    MatteBadge(
                        text = tx.paymentChannel,
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.onSurfaceMuted,
                    )
                }
                if (showAccountTag) {
                    Text(
                        text = "${tx.bankName} ${tx.accountMask}",
                        style = SandeshMonoType.small,
                        color = palette.onSurfaceMuted,
                    )
                }
                Text(
                    text = MessageDateTimeFormatter.formatFinanceTimestamp(tx.timestamp),
                    style = SandeshMonoType.small,
                    color = palette.onSurfaceMuted,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatInrFromPaise(
                        paise = tx.amountPaise,
                        includePlusSign = !isDebit,
                        isDebit = isDebit,
                    ),
                    style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                    color = amountColor,
                )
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

@Composable
private fun sortShortLabel(order: LedgerSortOrder): String = when (order) {
    LedgerSortOrder.DATE_NEWEST -> stringResource(R.string.finance_sort_short_newest)
    LedgerSortOrder.DATE_OLDEST -> stringResource(R.string.finance_sort_short_oldest)
    LedgerSortOrder.AMOUNT_HIGH_LOW -> stringResource(R.string.finance_sort_short_high)
    LedgerSortOrder.AMOUNT_LOW_HIGH -> stringResource(R.string.finance_sort_short_low)
}
