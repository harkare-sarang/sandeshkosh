package com.sandeshkosh.app.data.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory biometric session gate shared by FinanceToolSet and AskAiViewModel.
 * Always defaults to false and is reset on ON_STOP.
 */
@Singleton
class AgentSessionSecurityState @Inject constructor() {
    private val _isBalanceRevealed = MutableStateFlow(false)
    val isBalanceRevealed: StateFlow<Boolean> = _isBalanceRevealed.asStateFlow()

    fun setBalanceRevealed(revealed: Boolean) {
        _isBalanceRevealed.value = revealed
    }
}
