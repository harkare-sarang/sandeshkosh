package com.sandeshkosh.app.data.repository

import androidx.paging.PagingData
import com.sandeshkosh.app.data.local.entity.CustomRuleEntity
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.local.entity.SenderOverrideEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.domain.model.SearchFilterChip
import com.sandeshkosh.app.domain.model.SearchMessageResult
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsMessage
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.domain.model.TraiSpamReporter
import com.sandeshkosh.app.telephony.IncomingSmsNotificationPayload
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin delegation facade preserving compatibility with existing ViewModels, Workers, and Receivers
 * while delegating to [SmsSendRepository], [SmsSyncRepository], and [ReminderSyncRepository].
 */
@Singleton
class TelephonySmsRepository @Inject constructor(
    private val sendRepository: SmsSendRepository,
    private val syncRepository: SmsSyncRepository,
    private val reminderRepository: ReminderSyncRepository,
) {
    fun observeTransactions(): Flow<List<FinancialTransactionEntity>> =
        reminderRepository.observeTransactions()

    fun observeUpcomingReminders(): Flow<List<ReminderEntity>> =
        reminderRepository.observeUpcomingReminders()

    fun observePastReminders(): Flow<List<ReminderEntity>> =
        reminderRepository.observePastReminders()

    fun observeReminderCount(): Flow<Int> =
        reminderRepository.observeReminderCount()

    fun observeOffers(category: String?): Flow<List<OfferEntity>> =
        reminderRepository.observeOffers(category)

    suspend fun setReminderCompleted(id: Long, completed: Boolean) =
        reminderRepository.setReminderCompleted(id, completed)

    suspend fun addCustomReminder(
        title: String,
        subtitle: String,
        dueDateText: String,
        dueTimestamp: Long,
    ) = reminderRepository.addCustomReminder(title, subtitle, dueDateText, dueTimestamp)

    suspend fun reindexAllRemindersFromInbox(): Int =
        reminderRepository.reindexAllRemindersFromInbox()

    fun observeThreads(
        category: SmsCategory?,
        unreadOnly: Boolean,
        starredOnly: Boolean,
    ): Flow<List<SmsThread>> = syncRepository.observeThreads(category, unreadOnly, starredOnly)

    fun pagingThreads(
        category: SmsCategory?,
        unreadOnly: Boolean,
        starredOnly: Boolean,
    ): Flow<PagingData<SmsThread>> = syncRepository.pagingThreads(category, unreadOnly, starredOnly)

    fun observeArchivedThreads(): Flow<List<SmsThread>> =
        syncRepository.observeArchivedThreads()

    fun observeCustomRules(): Flow<List<CustomRuleEntity>> =
        syncRepository.observeCustomRules()

    suspend fun addCustomRule(
        keyword: String,
        targetCategory: SmsCategory,
        createBillReminder: Boolean,
    ): Long = syncRepository.addCustomRule(keyword, targetCategory, createBillReminder)

    suspend fun toggleCustomRule(id: Long, enabled: Boolean) =
        syncRepository.toggleCustomRule(id, enabled)

    suspend fun deleteCustomRule(id: Long) =
        syncRepository.deleteCustomRule(id)

    fun observeUnreadCountsByCategory(): Flow<Map<SmsCategory, Int>> =
        syncRepository.observeUnreadCountsByCategory()

    fun observeThread(threadId: Long): Flow<SmsThread?> =
        syncRepository.observeThread(threadId)

    fun observeMessages(threadId: Long): Flow<List<SmsMessage>> =
        syncRepository.observeMessages(threadId)

    fun observeTotalMessageCount(): Flow<Int> =
        syncRepository.observeTotalMessageCount()

    fun observeBlockedSenders(): Flow<List<SenderOverrideEntity>> =
        syncRepository.observeBlockedSenders()

    fun searchMatchingSenders(query: String): Flow<List<SmsThread>> =
        syncRepository.searchMatchingSenders(query)

    fun searchMessages(
        query: String,
        filter: SearchFilterChip,
    ): Flow<List<SearchMessageResult>> = syncRepository.searchMessages(query, filter)

    suspend fun reclassifySender(
        address: String,
        displayName: String,
        newCategory: SmsCategory,
    ) = syncRepository.reclassifySender(address, displayName, newCategory)

    suspend fun blockSender(address: String, displayName: String) =
        syncRepository.blockSender(address, displayName)

    suspend fun unblockSender(normalizedSender: String) =
        syncRepository.unblockSender(normalizedSender)

    suspend fun markThreadRead(threadId: Long) =
        syncRepository.markThreadRead(threadId)

    suspend fun markThreadUnread(threadId: Long) =
        syncRepository.markThreadUnread(threadId)

    suspend fun markMessageRead(messageId: Long) =
        syncRepository.markMessageRead(messageId)

    suspend fun deleteMessage(messageId: Long) =
        syncRepository.deleteMessage(messageId)

    suspend fun markAllRead() =
        syncRepository.markAllRead()

    suspend fun toggleThreadStar(threadId: Long) =
        syncRepository.toggleThreadStar(threadId)

    suspend fun setThreadsPinned(threadIds: List<Long>, pinned: Boolean) =
        syncRepository.setThreadsPinned(threadIds, pinned)

    suspend fun setThreadsArchived(threadIds: List<Long>, archived: Boolean) =
        syncRepository.setThreadsArchived(threadIds, archived)

    suspend fun markThreadsRead(threadIds: List<Long>) =
        syncRepository.markThreadsRead(threadIds)

    suspend fun deleteThreads(threadIds: List<Long>) =
        syncRepository.deleteThreads(threadIds)

    suspend fun toggleMessageStar(messageId: Long) =
        syncRepository.toggleMessageStar(messageId)

    suspend fun upsertIncomingSms(
        address: String,
        body: String,
        timestamp: Long,
        subscriptionId: Int,
        existingSystemSmsId: Long? = null,
    ): IncomingSmsNotificationPayload? =
        syncRepository.upsertIncomingSms(address, body, timestamp, subscriptionId, existingSystemSmsId)

    suspend fun shouldRunFullInitialSync(forceFullResync: Boolean = false): Boolean =
        syncRepository.shouldRunFullInitialSync(forceFullResync)

    suspend fun syncFromContentProvider(
        forceFull: Boolean = false,
        onProgress: suspend (synced: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = syncRepository.syncFromContentProvider(forceFull, onProgress)

    suspend fun syncDeltaFromContentProvider(): Int =
        syncRepository.syncDeltaFromContentProvider()

    suspend fun getThreadCount(): Int =
        syncRepository.getThreadCount()

    suspend fun getMessageById(messageId: Long): SmsMessageEntity? =
        syncRepository.getMessageById(messageId)

    fun hasSmsPermissions(): Boolean =
        syncRepository.hasSmsPermissions()

    suspend fun reportSpamTo1909(
        address: String,
        snippet: String,
        timestamp: Long,
        subscriptionId: Int = -1,
    ): Result<Long> {
        val complaintBody = TraiSpamReporter.buildComplaintSmsBody(
            senderAddress = address,
            messageSnippet = snippet,
            timestampMillis = timestamp,
        )
        return sendSms(
            address = TraiSpamReporter.SHORTCODE_1909,
            body = complaintBody,
            subscriptionId = subscriptionId,
        )
    }

    suspend fun updateSentMessageStatus(
        localMessageId: Long,
        success: Boolean,
        errorCode: Int? = null,
        partIndex: Int = 0,
        totalParts: Int = 1,
    ) = sendRepository.updateSentMessageStatus(localMessageId, success, errorCode, partIndex, totalParts)

    suspend fun scheduleSms(
        address: String,
        body: String,
        subscriptionId: Int,
        scheduledAtMillis: Long,
        existingThreadId: Long? = null,
    ): Result<Long> = sendRepository.scheduleSms(address, body, subscriptionId, scheduledAtMillis, existingThreadId)

    suspend fun cancelScheduledSms(messageId: Long) =
        sendRepository.cancelScheduledSms(messageId)

    suspend fun sendScheduledSmsNow(messageId: Long, isFinalAttempt: Boolean = false): Result<Long> =
        sendRepository.sendScheduledSmsNow(messageId, isFinalAttempt)

    suspend fun sendSms(
        address: String,
        body: String,
        subscriptionId: Int,
        existingThreadId: Long? = null,
    ): Result<Long> = sendRepository.sendSms(address, body, subscriptionId, existingThreadId)

    companion object {
        const val CURRENT_REMINDER_ENGINE_VERSION = 3
    }
}
