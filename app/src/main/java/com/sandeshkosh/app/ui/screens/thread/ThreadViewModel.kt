package com.sandeshkosh.app.ui.screens.thread

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.ml.OnDeviceTranslator
import com.sandeshkosh.app.data.ml.SupportedTargetLanguage
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.domain.model.ActiveSimInfo
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsMessage
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.telephony.SimInfoProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MessageTranslationState {
    data object Loading : MessageTranslationState
    data class Translated(val text: String, val language: SupportedTargetLanguage) : MessageTranslationState
    data class Error(val message: String) : MessageTranslationState
}

data class ThreadUiState(
    val thread: SmsThread? = null,
    val recipientAddress: String = "",
    val messages: List<SmsMessage> = emptyList(),
    val pinnedOtpMessage: SmsMessage? = null,
    val quickReplies: List<String> = emptyList(),
    val translations: Map<Long, MessageTranslationState> = emptyMap(),
    val targetLanguage: SupportedTargetLanguage = SupportedTargetLanguage.MARATHI,
    val draftText: String = "",
    val activeSims: List<ActiveSimInfo> = emptyList(),
    val selectedSubscriptionId: Int = -1,
    val isSending: Boolean = false,
    val statusBanner: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class ThreadViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val smsRepository: TelephonySmsRepository,
    private val simInfoProvider: SimInfoProvider,
    private val preferences: UserPreferencesDataStore,
    private val translator: OnDeviceTranslator,
) : ViewModel() {

    private val threadId: Long = savedStateHandle.get<Long>("threadId") ?: -1L
    private val initialRecipient: String = savedStateHandle.get<String>("recipientAddress").orEmpty()
    private val initialBody: String = savedStateHandle.get<String>("initialBody").orEmpty()

    private val draftText = MutableStateFlow(initialBody)
    private val recipientAddress = MutableStateFlow(initialRecipient)
    private val selectedSubId = MutableStateFlow(-1)
    private val isSending = MutableStateFlow(false)
    private val statusBanner = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val activeSims = MutableStateFlow(simInfoProvider.getActiveSims())
    private val translations = MutableStateFlow<Map<Long, MessageTranslationState>>(emptyMap())
    private val targetLanguage = MutableStateFlow(SupportedTargetLanguage.MARATHI)

    init {
        viewModelScope.launch {
            preferences.appLanguageTag.collect { tag ->
                val aligned = when (tag.lowercase().take(2)) {
                    "hi" -> SupportedTargetLanguage.HINDI
                    "mr" -> SupportedTargetLanguage.MARATHI
                    "gu" -> SupportedTargetLanguage.GUJARATI
                    "ta" -> SupportedTargetLanguage.TAMIL
                    "kn" -> SupportedTargetLanguage.KANNADA
                    else -> null
                }
                if (aligned != null) {
                    targetLanguage.value = aligned
                }
            }
        }
    }

    val uiState: StateFlow<ThreadUiState> = combine(
        smsRepository.observeThread(threadId),
        smsRepository.observeMessages(threadId),
        draftText,
        recipientAddress,
        selectedSubId,
        activeSims,
        isSending,
        errorMessage,
        translations,
        targetLanguage,
        statusBanner,
    ) { values ->
        val thread = values[0] as SmsThread?
        @Suppress("UNCHECKED_CAST")
        val messages = values[1] as List<SmsMessage>
        val draft = values[2] as String
        val recipient = (values[3] as String).ifBlank { thread?.address.orEmpty() }
        val subId = values[4] as Int
        @Suppress("UNCHECKED_CAST")
        val sims = values[5] as List<ActiveSimInfo>
        val sending = values[6] as Boolean
        val error = values[7] as String?
        @Suppress("UNCHECKED_CAST")
        val translationMap = values[8] as Map<Long, MessageTranslationState>
        val lang = values[9] as SupportedTargetLanguage
        val banner = values[10] as String?

        val latestOtp = messages.lastOrNull { it.isIncoming && !it.detectedOtp.isNullOrBlank() }
        val quickReplies = computeQuickReplies(thread, latestOtp != null)

        ThreadUiState(
            thread = thread,
            recipientAddress = recipient,
            messages = messages,
            pinnedOtpMessage = latestOtp,
            quickReplies = quickReplies,
            translations = translationMap,
            targetLanguage = lang,
            draftText = draft,
            activeSims = sims,
            selectedSubscriptionId = subId,
            isSending = sending,
            statusBanner = banner,
            errorMessage = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThreadUiState(
            recipientAddress = initialRecipient,
            draftText = initialBody,
            activeSims = activeSims.value,
        ),
    )

    init {
        viewModelScope.launch {
            if (threadId > 0L) {
                smsRepository.markThreadRead(threadId)
            }
            val sims = simInfoProvider.getActiveSims()
            activeSims.value = sims
            val preferred = preferences.preferredSimSubId.first()
            selectedSubId.value = when {
                preferred > 0 && sims.any { it.subscriptionId == preferred } -> preferred
                sims.isNotEmpty() -> sims.first().subscriptionId
                else -> -1
            }
        }
    }

    fun updateDraft(value: String) {
        draftText.value = value
    }

    fun appendVoiceInput(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isBlank()) return
        val current = draftText.value
        draftText.value = if (current.isBlank()) clean else "$current $clean"
    }

    fun applyQuickReply(reply: String) {
        draftText.value = reply
    }

    fun updateRecipient(address: String) {
        recipientAddress.value = address
    }

    fun selectSim(subscriptionId: Int) {
        selectedSubId.value = subscriptionId
        viewModelScope.launch {
            preferences.setPreferredSimSubId(subscriptionId)
        }
    }

    fun selectTargetLanguage(language: SupportedTargetLanguage) {
        targetLanguage.value = language
    }

    fun translateMessage(message: SmsMessage) {
        val lang = targetLanguage.value
        translations.update { it + (message.id to MessageTranslationState.Loading) }
        viewModelScope.launch {
            val result = translator.translateFromEnglish(message.body, lang)
            translations.update { current ->
                current + (message.id to result.fold(
                    onSuccess = { MessageTranslationState.Translated(it, lang) },
                    onFailure = {
                        val msg = "Unable to translate to ${lang.displayName}. Connect to internet once to download the ${lang.displayName} language pack."
                        statusBanner.value = msg
                        MessageTranslationState.Error(msg)
                    },
                ))
            }
        }
    }

    fun deleteOtpMessage(messageId: Long) {
        viewModelScope.launch {
            smsRepository.deleteMessage(messageId)
            statusBanner.value = "OTP message deleted"
        }
    }

    fun markMessageRead(messageId: Long) {
        viewModelScope.launch {
            smsRepository.markMessageRead(messageId)
        }
    }

    fun toggleThreadStar() {
        if (threadId <= 0L) return
        viewModelScope.launch {
            smsRepository.toggleThreadStar(threadId)
        }
    }

    fun reclassifySender(newCategory: SmsCategory) {
        val thread = uiState.value.thread ?: return
        viewModelScope.launch {
            smsRepository.reclassifySender(
                address = thread.address,
                displayName = thread.displayName,
                newCategory = newCategory,
            )
            statusBanner.value = "Moved ${thread.displayName} to ${newCategory.label}"
        }
    }

    fun blockSender(onBlocked: () -> Unit) {
        val thread = uiState.value.thread ?: return
        viewModelScope.launch {
            smsRepository.blockSender(
                address = thread.address,
                displayName = thread.displayName,
            )
            onBlocked()
        }
    }

    fun reportSpam1909() {
        val thread = uiState.value.thread ?: return
        val latestMsg = uiState.value.messages.lastOrNull()
        viewModelScope.launch {
            val result = smsRepository.reportSpamTo1909(
                address = thread.address,
                snippet = latestMsg?.body ?: thread.snippet,
                timestamp = latestMsg?.timestamp ?: thread.lastMessageTimestamp,
                subscriptionId = selectedSubId.value,
            )
            statusBanner.value = result.fold(
                onSuccess = { "Spam complaint sent to TRAI 1909" },
                onFailure = { it.message ?: "Failed to report spam to 1909" },
            )
        }
    }

    fun archiveConversation(onArchived: () -> Unit) {
        if (threadId <= 0L) return
        viewModelScope.launch {
            smsRepository.setThreadsArchived(listOf(threadId), archived = true)
            onArchived()
        }
    }

    fun deleteConversation(onDeleted: () -> Unit) {
        if (threadId <= 0L) return
        viewModelScope.launch {
            smsRepository.deleteThreads(listOf(threadId))
            onDeleted()
        }
    }

    fun sendMessage(onSentNewThread: ((Long) -> Unit)? = null) {
        val targetAddress = recipientAddress.value.ifBlank { uiState.value.thread?.address.orEmpty() }.trim()
        val body = draftText.value.trim()
        if (targetAddress.isBlank() || body.isBlank() || isSending.value) return

        viewModelScope.launch {
            isSending.value = true
            errorMessage.value = null
            val result = smsRepository.sendSms(
                address = targetAddress,
                body = body,
                subscriptionId = selectedSubId.value,
                existingThreadId = threadId.takeIf { it > 0L },
            )
            isSending.value = false
            result.onSuccess {
                draftText.value = ""
                if (threadId <= 0L) {
                    onSentNewThread?.invoke(it)
                }
            }.onFailure { err ->
                errorMessage.value = err.message ?: "Failed to send SMS"
            }
        }
    }

    fun scheduleMessage(delayMinutes: Long, onScheduledNewThread: (() -> Unit)? = null) {
        val targetAddress = recipientAddress.value.ifBlank { uiState.value.thread?.address.orEmpty() }.trim()
        val body = draftText.value.trim()
        if (targetAddress.isBlank() || body.isBlank() || isSending.value) return

        val scheduledAt = System.currentTimeMillis() + delayMinutes * 60_000L
        viewModelScope.launch {
            isSending.value = true
            errorMessage.value = null
            val result = smsRepository.scheduleSms(
                address = targetAddress,
                body = body,
                subscriptionId = selectedSubId.value,
                scheduledAtMillis = scheduledAt,
                existingThreadId = threadId.takeIf { it > 0L },
            )
            isSending.value = false
            result.onSuccess {
                draftText.value = ""
                statusBanner.value = "Scheduled SMS in $delayMinutes min"
                if (threadId <= 0L) onScheduledNewThread?.invoke()
            }.onFailure { err ->
                errorMessage.value = err.message ?: "Failed to schedule SMS"
            }
        }
    }

    fun cancelScheduledMessage(messageId: Long) {
        viewModelScope.launch {
            smsRepository.cancelScheduledSms(messageId)
            statusBanner.value = "Scheduled SMS cancelled"
        }
    }

    private fun computeQuickReplies(thread: SmsThread?, hasOtp: Boolean): List<String> {
        if (thread == null) return listOf("Hi", "On my way", "Call you back")
        return when {
            hasOtp || thread.snippet.contains("delivery", ignoreCase = true) -> listOf(
                "Leave at security",
                "Coming down",
                "Call on arrival",
            )
            thread.category == SmsCategory.PERSONAL -> listOf(
                "Ok, thanks!",
                "On my way",
                "Call you back",
                "Reached safely",
            )
            else -> emptyList()
        }
    }
}
