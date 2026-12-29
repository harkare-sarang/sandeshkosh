package com.sandeshkosh.app.ui.screens.finance

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.ai.AgentSessionSecurityState
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.AccountRepository
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.domain.model.CreditCardLimitSummary
import com.sandeshkosh.app.domain.model.DiscoveredFinanceAccount
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.LedgerDuration
import com.sandeshkosh.app.domain.model.LedgerSortOrder
import com.sandeshkosh.app.domain.model.LedgerTypeFilter
import com.sandeshkosh.app.domain.model.MonthlyLedgerGroup
import com.sandeshkosh.app.domain.parser.AccountType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToLong

data class AccountTransactionsUiState(
    val isCrossAccountMode: Boolean = true,
    val accountInfo: DiscoveredFinanceAccount? = null,
    val allAccounts: List<DiscoveredFinanceAccount> = emptyList(),
    val selectedCrossAccounts: Set<String> = emptySet(),
    val isBalanceRevealed: Boolean = false,
    val requireFingerprintForBalances: Boolean = true,
    val duration: LedgerDuration = LedgerDuration.ALL_TIME,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val sortOrder: LedgerSortOrder = LedgerSortOrder.DATE_NEWEST,
    val typeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val searchQuery: String = "",
    val totalDebitedPaise: Long = 0L,
    val totalCreditedPaise: Long = 0L,
    val transactionCount: Int = 0,
    val monthlyGroups: List<MonthlyLedgerGroup> = emptyList(),
    val creditCardLimitSummary: CreditCardLimitSummary? = null,
    val hasManualCreditLimit: Boolean = false,
    val activeStatementDueBill: ReminderEntity? = null,
    val inspectedTx: FinancialTransactionEntity? = null,
    val inspectedSourceSms: SmsMessageEntity? = null,
) {
    val isCreditCard: Boolean
        get() = !isCrossAccountMode && accountInfo?.accountType == AccountType.CREDIT_CARD

    val isMasked: Boolean
        get() = !isBalanceRevealed

    val defaultDuration: LedgerDuration
        get() = if (isCreditCard) LedgerDuration.THIS_MONTH else LedgerDuration.ALL_TIME

    val hasActiveFilters: Boolean
        get() = duration != defaultDuration ||
            typeFilter != LedgerTypeFilter.ALL ||
            searchQuery.isNotBlank() ||
            selectedCrossAccounts.isNotEmpty()

    val hasNonDefaultSheetFilters: Boolean
        get() = duration != defaultDuration ||
            sortOrder != LedgerSortOrder.DATE_NEWEST ||
            typeFilter in setOf(
                LedgerTypeFilter.UPI,
                LedgerTypeFilter.IMPS_NEFT,
                LedgerTypeFilter.CARD,
                LedgerTypeFilter.ATM,
            )
}

private data class LedgerQueryParams(
    val userSelectedDuration: LedgerDuration? = null,
    val customRange: Pair<Long?, Long?> = null to null,
    val sortOrder: LedgerSortOrder = LedgerSortOrder.DATE_NEWEST,
    val typeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val searchQuery: String = "",
    val crossAccounts: Set<String> = emptySet(),
)

private data class AccountAuxData(
    val manualLimits: Map<String, Long> = emptyMap(),
    val upcomingReminders: List<ReminderEntity> = emptyList(),
    val requireBio: Boolean = true,
    val revealed: Boolean = false,
    val inspected: Pair<FinancialTransactionEntity, SmsMessageEntity?>? = null,
)

@HiltViewModel
class AccountTransactionsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val accountRepository: AccountRepository,
    private val smsRepository: TelephonySmsRepository,
    private val sessionSecurityState: AgentSessionSecurityState,
    preferences: UserPreferencesDataStore,
) : ViewModel() {

    private val accountKey: String = savedStateHandle.get<String>("accountKey").orEmpty()
    private val initialRevealed: Boolean = savedStateHandle.get<Boolean>("revealed") ?: false

    private val userSelectedDuration = MutableStateFlow<LedgerDuration?>(null)
    private val customRange = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    private val sortOrder = MutableStateFlow(LedgerSortOrder.DATE_NEWEST)
    private val typeFilter = MutableStateFlow(LedgerTypeFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val selectedCrossAccounts = MutableStateFlow<Set<String>>(emptySet())
    private val inspectedPair = MutableStateFlow<Pair<FinancialTransactionEntity, SmsMessageEntity?>?>(null)

    init {
        if (initialRevealed) {
            sessionSecurityState.setBalanceRevealed(true)
        }
    }

    private val queryParams = combine(
        userSelectedDuration,
        customRange,
        sortOrder,
        typeFilter,
        searchQuery,
        selectedCrossAccounts,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LedgerQueryParams(
            userSelectedDuration = values[0] as LedgerDuration?,
            customRange = values[1] as Pair<Long?, Long?>,
            sortOrder = values[2] as LedgerSortOrder,
            typeFilter = values[3] as LedgerTypeFilter,
            searchQuery = values[4] as String,
            crossAccounts = values[5] as Set<String>,
        )
    }

    private val auxData = combine(
        accountRepository.observeManualCreditLimits(),
        accountRepository.observeUpcomingReminders(),
        preferences.biometricFinanceLock,
        sessionSecurityState.isBalanceRevealed,
        inspectedPair,
    ) { manualLimits, reminders, requireBio, revealed, inspected ->
        AccountAuxData(
            manualLimits = manualLimits,
            upcomingReminders = reminders,
            requireBio = requireBio,
            revealed = revealed,
            inspected = inspected,
        )
    }

    val uiState: StateFlow<AccountTransactionsUiState> = combine(
        accountRepository.observeAllTransactions(),
        accountRepository.observeDiscoveredSections(),
        queryParams,
        auxData,
    ) { allTx, sections, params, aux ->
        val flatAccounts = sections.values.flatten()
        val matchedAccount = if (accountKey.isBlank()) null else flatAccounts.firstOrNull { it.accountKey == accountKey }
        val isCreditCard = matchedAccount?.accountType == AccountType.CREDIT_CARD
        val effectiveDuration = params.userSelectedDuration ?: if (isCreditCard) {
            LedgerDuration.THIS_MONTH
        } else {
            LedgerDuration.ALL_TIME
        }

        val filtered = FinanceLedgerEngine.filterAndSortTransactions(
            transactions = allTx,
            accountKey = accountKey.takeIf { it.isNotBlank() },
            selectedFilterAccounts = params.crossAccounts,
            duration = effectiveDuration,
            customStartMillis = params.customRange.first,
            customEndMillis = params.customRange.second,
            typeFilter = params.typeFilter,
            searchQuery = params.searchQuery,
            sortOrder = params.sortOrder,
        )

        val groups = FinanceLedgerEngine.groupByMonthYear(
            transactions = filtered,
            sortOrder = params.sortOrder,
        )

        val totalDebited = filtered
            .filter { it.direction == "DEBIT" && !it.isBillSettlement && !it.isInternalTransfer }
            .sumOf { it.amountPaise }
        val totalCredited = filtered
            .filter { it.direction == "CREDIT" && !it.isInternalTransfer }
            .sumOf { it.amountPaise }

        val manualLimit = matchedAccount?.let { aux.manualLimits[it.accountKey] }
        val cardLimitSummary = if (isCreditCard && matchedAccount != null) {
            val currentCycleSpend = if (effectiveDuration == LedgerDuration.THIS_MONTH &&
                params.typeFilter == LedgerTypeFilter.ALL &&
                params.searchQuery.isBlank()
            ) {
                totalDebited
            } else {
                FinanceLedgerEngine.filterAndSortTransactions(
                    transactions = allTx,
                    accountKey = accountKey,
                    duration = LedgerDuration.THIS_MONTH,
                    typeFilter = LedgerTypeFilter.ALL,
                ).filter { it.direction == "DEBIT" && !it.isBillSettlement && !it.isInternalTransfer }
                    .sumOf { it.amountPaise }
            }
            FinanceLedgerEngine.computeCreditCardLimitSummary(
                manualTotalLimitPaise = manualLimit,
                parsedTotalLimitPaise = null,
                latestAvailableLimitPaise = matchedAccount.latestAvailableLimitPaise,
                currentCycleSpendPaise = currentCycleSpend,
            )
        } else {
            null
        }

        val matchingStatementBill = if (isCreditCard && matchedAccount != null) {
            findActiveStatementBillForCard(matchedAccount, aux.upcomingReminders)
        } else {
            null
        }

        AccountTransactionsUiState(
            isCrossAccountMode = accountKey.isBlank(),
            accountInfo = matchedAccount,
            allAccounts = flatAccounts,
            selectedCrossAccounts = params.crossAccounts,
            isBalanceRevealed = aux.revealed,
            requireFingerprintForBalances = aux.requireBio,
            duration = effectiveDuration,
            customStartMillis = params.customRange.first,
            customEndMillis = params.customRange.second,
            sortOrder = params.sortOrder,
            typeFilter = params.typeFilter,
            searchQuery = params.searchQuery,
            totalDebitedPaise = totalDebited,
            totalCreditedPaise = totalCredited,
            transactionCount = filtered.size,
            monthlyGroups = groups,
            creditCardLimitSummary = cardLimitSummary,
            hasManualCreditLimit = manualLimit != null && manualLimit > 0L,
            activeStatementDueBill = matchingStatementBill,
            inspectedTx = aux.inspected?.first,
            inspectedSourceSms = aux.inspected?.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountTransactionsUiState(
            isCrossAccountMode = accountKey.isBlank(),
            isBalanceRevealed = sessionSecurityState.isBalanceRevealed.value || initialRevealed,
        ),
    )

    private fun findActiveStatementBillForCard(
        card: DiscoveredFinanceAccount,
        reminders: List<ReminderEntity>,
    ): ReminderEntity? {
        val last4 = card.accountMask.takeLast(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
        val bankWord = card.displayName.lowercase().substringBefore(" ").trim()
        return reminders.firstOrNull { r ->
            if (r.isCompleted || r.status.equals("PAID", ignoreCase = true)) return@firstOrNull false
            val isBill = r.reminderType.equals("BILL", ignoreCase = true) || !r.billerCategory.isNullOrBlank()
            if (!isBill) return@firstOrNull false
            if (!FinanceLedgerEngine.isWithinActiveBillWindow(r)) return@firstOrNull false
            if (!FinanceLedgerEngine.isTrueCreditCardStatementBill(r)) return@firstOrNull false
            val hay = "${r.title} ${r.subtitle} ${r.actualBillerName.orEmpty()} ${r.accountIdentifier.orEmpty()}".lowercase()
            val matchesDigits = last4 != null && hay.contains(last4)
            val matchesBankCard = bankWord.isNotBlank() && hay.contains(bankWord) && hay.contains("card")
            matchesDigits || matchesBankCard
        }
    }

    fun setDuration(newDuration: LedgerDuration) {
        userSelectedDuration.value = newDuration
        if (newDuration != LedgerDuration.CUSTOM) {
            customRange.value = null to null
        }
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        customRange.value = startMillis to endMillis
        userSelectedDuration.value = LedgerDuration.CUSTOM
    }

    fun clearCustomDateRange() {
        customRange.value = null to null
        userSelectedDuration.value = null
    }

    fun setSortOrder(order: LedgerSortOrder) {
        sortOrder.value = order
    }

    fun setTypeFilter(filter: LedgerTypeFilter) {
        typeFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleCrossAccountFilter(key: String) {
        selectedCrossAccounts.value = if (key in selectedCrossAccounts.value) {
            selectedCrossAccounts.value - key
        } else {
            selectedCrossAccounts.value + key
        }
    }

    fun clearAllFilters() {
        userSelectedDuration.value = null
        customRange.value = null to null
        sortOrder.value = LedgerSortOrder.DATE_NEWEST
        typeFilter.value = LedgerTypeFilter.ALL
        searchQuery.value = ""
        selectedCrossAccounts.value = emptySet()
    }

    fun setBalanceRevealed(revealed: Boolean) {
        sessionSecurityState.setBalanceRevealed(revealed)
    }

    fun hideBalancesOnStop() {
        sessionSecurityState.setBalanceRevealed(false)
    }

    fun saveManualCreditLimit(limitRupees: Double) {
        if (accountKey.isBlank()) return
        val paise = (limitRupees * 100.0).roundToLong()
        viewModelScope.launch {
            accountRepository.setManualCreditLimit(accountKey, paise)
        }
    }

    fun clearManualCreditLimit() {
        if (accountKey.isBlank()) return
        viewModelScope.launch {
            accountRepository.clearManualCreditLimit(accountKey)
        }
    }

    fun inspectTransaction(tx: FinancialTransactionEntity) {
        viewModelScope.launch {
            val sms = smsRepository.getMessageById(tx.sourceMessageId)
            inspectedPair.value = tx to sms
        }
    }

    fun dismissInspection() {
        inspectedPair.value = null
    }
}
