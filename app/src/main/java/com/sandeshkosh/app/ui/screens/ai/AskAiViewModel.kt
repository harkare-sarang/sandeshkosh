package com.sandeshkosh.app.ui.screens.ai

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.ai.AgentSessionSecurityState
import com.sandeshkosh.app.data.ai.AgentStreamEvent
import com.sandeshkosh.app.data.ai.OfflineFinanceAgent
import com.sandeshkosh.app.data.ai.OfflineModelManager
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.domain.model.AgentCardPayload
import com.sandeshkosh.app.domain.model.TxCardItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AskAiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val cards: List<AgentCardPayload> = emptyList(),
    val isStreaming: Boolean = false,
)

data class AskAiUiState(
    val messages: List<AskAiChatMessage> = emptyList(),
    val inputText: String = "",
    val isGenerating: Boolean = false,
    val activeModelName: String? = null,
    val requireFingerprintForBalances: Boolean = true,
    val isBalanceRevealed: Boolean = false,
    val inspectedTx: TxCardItem? = null,
    val inspectedSourceSms: SmsMessageEntity? = null,
)

@HiltViewModel
class AskAiViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val agent: OfflineFinanceAgent,
    modelManager: OfflineModelManager,
    private val smsRepository: TelephonySmsRepository,
    private val securityState: AgentSessionSecurityState,
    preferences: UserPreferencesDataStore,
) : ViewModel() {

    private val initialPrompt: String = savedStateHandle.get<String>("initialPrompt").orEmpty()
    private val chatMessages = MutableStateFlow<List<AskAiChatMessage>>(emptyList())
    private val inputText = MutableStateFlow(initialPrompt)
    private val isGenerating = MutableStateFlow(false)
    private val inspectedPair = MutableStateFlow<Pair<TxCardItem, SmsMessageEntity?>?>(null)
    private var generationJob: Job? = null
    private var nextMsgId = 1L

    val uiState: StateFlow<AskAiUiState> = combine(
        chatMessages,
        inputText,
        isGenerating,
        modelManager.observeModels(),
        preferences.biometricFinanceLock,
        securityState.isBalanceRevealed,
        inspectedPair,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val msgs = values[0] as List<AskAiChatMessage>
        val draft = values[1] as String
        val generating = values[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val models = values[3] as List<com.sandeshkosh.app.domain.model.OfflineModelStatus>
        val bioRequired = values[4] as Boolean
        val revealed = values[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val inspected = values[6] as Pair<TxCardItem, SmsMessageEntity?>?

        AskAiUiState(
            messages = msgs,
            inputText = draft,
            isGenerating = generating,
            activeModelName = models.firstOrNull { it.isActive }?.spec?.displayName,
            requireFingerprintForBalances = bioRequired,
            isBalanceRevealed = revealed,
            inspectedTx = inspected?.first,
            inspectedSourceSms = inspected?.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AskAiUiState(),
    )

    fun updateInput(text: String) {
        inputText.value = text
    }

    fun sendQuery(overrideQuery: String? = null) {
        val query = (overrideQuery ?: inputText.value).trim()
        if (query.isBlank() || isGenerating.value) return
        if (overrideQuery == null) {
            inputText.value = ""
        }

        val userMsg = AskAiChatMessage(id = nextMsgId++, isUser = true, text = query)
        val assistantId = nextMsgId++
        val placeholder = AskAiChatMessage(
            id = assistantId,
            isUser = false,
            text = "",
            isStreaming = true,
        )
        chatMessages.update { it + userMsg + placeholder }
        isGenerating.value = true

        generationJob = viewModelScope.launch {
            agent.ask(query).collect { event ->
                when (event) {
                    is AgentStreamEvent.Token -> {
                        chatMessages.update { list ->
                            list.map { m ->
                                if (m.id == assistantId) m.copy(text = event.accumulatedText) else m
                            }
                        }
                    }
                    is AgentStreamEvent.Completed -> {
                        chatMessages.update { list ->
                            list.map { m ->
                                if (m.id == assistantId) {
                                    m.copy(
                                        text = event.finalText,
                                        cards = event.cards,
                                        isStreaming = false,
                                    )
                                } else {
                                    m
                                }
                            }
                        }
                        isGenerating.value = false
                    }
                }
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        viewModelScope.launch {
            agent.cancelActiveGeneration()
        }
        isGenerating.value = false
        chatMessages.update { list ->
            list.map { m -> if (m.isStreaming) m.copy(isStreaming = false) else m }
        }
    }

    fun clearChat() {
        stopGeneration()
        chatMessages.value = emptyList()
    }

    fun onBiometricUnlocked(pendingQuery: String) {
        securityState.setBalanceRevealed(true)
        if (pendingQuery.isNotBlank()) {
            sendQuery(pendingQuery)
        }
    }

    fun hideBalancesOnStop() {
        securityState.setBalanceRevealed(false)
    }

    fun inspectTransaction(item: TxCardItem) {
        viewModelScope.launch {
            val sms = smsRepository.getMessageById(item.sourceSmsId)
            inspectedPair.value = item to sms
        }
    }

    fun dismissInspection() {
        inspectedPair.value = null
    }
}
