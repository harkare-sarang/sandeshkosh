package com.sandeshkosh.app.ui.screens.finance

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.AccountRepository
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.domain.model.DiscoveredFinanceAccount
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.LedgerDuration
import com.sandeshkosh.app.domain.model.LedgerSortOrder
import com.sandeshkosh.app.domain.model.LedgerTypeFilter
import com.sandeshkosh.app.domain.model.MonthlyLedgerGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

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
    val inspectedTx: FinancialTransactionEntity? = null,
    val inspectedSourceSms: SmsMessageEntity? = null,
) {
    val hasActiveFilters: Boolean
        get() = duration != LedgerDuration.ALL_TIME ||
            typeFilter != LedgerTypeFilter.ALL ||
            searchQuery.isNotBlank() ||
            selectedCrossAccounts.isNotEmpty()
}

private data class LedgerQueryParams(
    val duration: LedgerDuration = LedgerDuration.ALL_TIME,
    val customRange: Pair<Long?, Long?> = null to null,
    val sortOrder: LedgerSortOrder = LedgerSortOrder.DATE_NEWEST,
    val typeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val searchQuery: String = "",
    val crossAccounts: Set<String> = emptySet(),
)

@HiltViewModel
class AccountTransactionsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    accountRepository: AccountRepository,
    private val smsRepository: TelephonySmsRepository,
    preferences: UserPreferencesDataStore,
) : ViewModel() {

    private val accountKey: String = savedStateHandle.get<String>("accountKey").orEmpty()
    private val initialRevealed: Boolean = savedStateHandle.get<Boolean>("revealed") ?: false

    private val duration = MutableStateFlow(LedgerDuration.ALL_TIME)
    private val customRange = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    private val sortOrder = MutableStateFlow(LedgerSortOrder.DATE_NEWEST)
    private val typeFilter = MutableStateFlow(LedgerTypeFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val selectedCrossAccounts = MutableStateFlow<Set<String>>(emptySet())
    private val isBalanceRevealed = MutableStateFlow(initialRevealed)
    private val inspectedPair = MutableStateFlow<Pair<FinancialTransactionEntity, SmsMessageEntity?>?>(null)

    private val queryParams = combine(
        duration,
        customRange,
        sortOrder,
        typeFilter,
        searchQuery,
        selectedCrossAccounts,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LedgerQueryParams(
            duration = values[0] as LedgerDuration,
            customRange = values[1] as Pair<Long?, Long?>,
            sortOrder = values[2] as LedgerSortOrder,
            typeFilter = values[3] as LedgerTypeFilter,
            searchQuery = values[4] as String,
            crossAccounts = values[5] as Set<String>,
        )
    }

    val uiState: StateFlow<AccountTransactionsUiState> = combine(
        accountRepository.observeAllTransactions(),
        accountRepository.observeDiscoveredSections(),
        queryParams,
        preferences.biometricFinanceLock,
        isBalanceRevealed,
        inspectedPair,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allTx = values[0] as List<FinancialTransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val sections = values[1] as Map<*, List<DiscoveredFinanceAccount>>
        val params = values[2] as LedgerQueryParams
        val requireBio = values[3] as Boolean
        val revealed = values[4] as Boolean
        @Suppress("UNCHECKED_CAST")
        val inspected = values[5] as Pair<FinancialTransactionEntity, SmsMessageEntity?>?

        val flatAccounts = sections.values.flatten()
        val matchedAccount = if (accountKey.isBlank()) null else flatAccounts.firstOrNull { it.accountKey == accountKey }

        val filtered = FinanceLedgerEngine.filterAndSortTransactions(
            transactions = allTx,
            accountKey = accountKey.takeIf { it.isNotBlank() },
            selectedFilterAccounts = params.crossAccounts,
            duration = params.duration,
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

        AccountTransactionsUiState(
            isCrossAccountMode = accountKey.isBlank(),
            accountInfo = matchedAccount,
            allAccounts = flatAccounts,
            selectedCrossAccounts = params.crossAccounts,
            isBalanceRevealed = revealed,
            requireFingerprintForBalances = requireBio,
            duration = params.duration,
            customStartMillis = params.customRange.first,
            customEndMillis = params.customRange.second,
            sortOrder = params.sortOrder,
            typeFilter = params.typeFilter,
            searchQuery = params.searchQuery,
            totalDebitedPaise = filtered.filter { it.direction == "DEBIT" }.sumOf { it.amountPaise },
            totalCreditedPaise = filtered.filter { it.direction == "CREDIT" }.sumOf { it.amountPaise },
            transactionCount = filtered.size,
            monthlyGroups = groups,
            inspectedTx = inspected?.first,
            inspectedSourceSms = inspected?.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountTransactionsUiState(isCrossAccountMode = accountKey.isBlank()),
    )

    fun setDuration(newDuration: LedgerDuration) {
        duration.value = newDuration
        if (newDuration != LedgerDuration.CUSTOM) {
            customRange.value = null to null
        }
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        customRange.value = startMillis to endMillis
        duration.value = LedgerDuration.CUSTOM
    }

    fun clearCustomDateRange() {
        customRange.value = null to null
        duration.value = LedgerDuration.ALL_TIME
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
        duration.value = LedgerDuration.ALL_TIME
        customRange.value = null to null
        typeFilter.value = LedgerTypeFilter.ALL
        searchQuery.value = ""
        selectedCrossAccounts.value = emptySet()
    }

    fun setBalanceRevealed(revealed: Boolean) {
        isBalanceRevealed.value = revealed
    }

    fun hideBalancesOnStop() {
        isBalanceRevealed.value = false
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
