package com.sandeshkosh.app.ui.screens.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.ai.AgentSessionSecurityState
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.AccountRepository
import com.sandeshkosh.app.domain.model.DiscoveredFinanceAccount
import com.sandeshkosh.app.domain.model.FinanceHeroSummary
import com.sandeshkosh.app.domain.model.FinanceSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FinanceOverviewUiState(
    val isBalanceRevealed: Boolean = false,
    val requireFingerprintForBalances: Boolean = true,
    val sections: Map<FinanceSection, List<DiscoveredFinanceAccount>> = emptyMap(),
    val heroSummary: FinanceHeroSummary = FinanceHeroSummary(),
    val hiddenAccounts: List<DiscoveredFinanceAccount> = emptyList(),
    val isRescanning: Boolean = false,
    val statusMessage: String? = null,
) {
    val hasAnyAccounts: Boolean
        get() = sections.values.any { it.isNotEmpty() }
}

@HiltViewModel
class FinanceViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val preferences: UserPreferencesDataStore,
    private val sessionSecurityState: AgentSessionSecurityState,
) : ViewModel() {

    private val isRescanning = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            if (!isRescanning.value) {
                isRescanning.value = true
                runCatching { accountRepository.ensureFinanceCacheUpToDate() }
                isRescanning.value = false
            }
        }
    }

    val uiState: StateFlow<FinanceOverviewUiState> = combine(
        accountRepository.observeDiscoveredSections(),
        accountRepository.observeHeroSummary(),
        accountRepository.observeHiddenAccountCards(),
        preferences.biometricFinanceLock,
        sessionSecurityState.isBalanceRevealed,
        isRescanning,
        statusMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val sections = values[0] as Map<FinanceSection, List<DiscoveredFinanceAccount>>
        val hero = values[1] as FinanceHeroSummary
        @Suppress("UNCHECKED_CAST")
        val hidden = values[2] as List<DiscoveredFinanceAccount>
        val requireBio = values[3] as Boolean
        val revealed = values[4] as Boolean
        val rescanning = values[5] as Boolean
        val status = values[6] as String?

        FinanceOverviewUiState(
            isBalanceRevealed = revealed,
            requireFingerprintForBalances = requireBio,
            sections = sections,
            heroSummary = hero,
            hiddenAccounts = hidden,
            isRescanning = rescanning,
            statusMessage = status,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FinanceOverviewUiState(),
    )

    fun setBalanceRevealed(revealed: Boolean) {
        sessionSecurityState.setBalanceRevealed(revealed)
    }

    fun hideBalancesOnStop() {
        sessionSecurityState.setBalanceRevealed(false)
    }

    fun hideAccount(accountKey: String) {
        viewModelScope.launch {
            accountRepository.hideAccount(accountKey)
        }
    }

    fun unhideAccount(accountKey: String) {
        viewModelScope.launch {
            accountRepository.unhideAccount(accountKey)
        }
    }

    fun rescanFinancialSms() {
        if (isRescanning.value) return
        viewModelScope.launch {
            isRescanning.value = true
            val count = accountRepository.rescanFinancialSms()
            isRescanning.value = false
            statusMessage.value = "Synced $count financial transactions"
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
