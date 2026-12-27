package com.sandeshkosh.app.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import com.sandeshkosh.app.data.local.SandeshKoshDatabase
import com.sandeshkosh.app.data.local.dao.CustomRuleDao
import com.sandeshkosh.app.data.local.dao.FinancialTransactionDao
import com.sandeshkosh.app.data.local.dao.OfferDao
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SearchMessageTuple
import com.sandeshkosh.app.data.local.dao.SenderOverrideDao
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.dao.SmsThreadDao
import com.sandeshkosh.app.data.local.entity.CustomRuleEntity
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.local.entity.SenderOverrideEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.local.entity.SmsThreadEntity
import com.sandeshkosh.app.data.parser.BillReconciliationEngine
import com.sandeshkosh.app.data.parser.SmsIntent
import com.sandeshkosh.app.data.parser.SmsIntentClassifier
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.worker.ScheduledSmsWorker
import com.sandeshkosh.app.domain.model.SearchFilterChip
import com.sandeshkosh.app.domain.model.SearchMessageResult
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsMessage
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.domain.model.TraiSpamReporter
import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.domain.parser.OtpParser
import com.sandeshkosh.app.domain.parser.ReminderParser
import com.sandeshkosh.app.domain.parser.SmsClassifier
import com.sandeshkosh.app.domain.parser.bill.BillReminderPipeline
import com.sandeshkosh.app.domain.parser.bill.BillReminderState
import com.sandeshkosh.app.domain.parser.bill.BillerCategory
import com.sandeshkosh.app.domain.parser.bill.PipelineDecision
import com.sandeshkosh.app.domain.parser.bill.ReminderDeduplicator
import com.sandeshkosh.app.domain.parser.bill.ReminderStatus
import com.sandeshkosh.app.telephony.DefaultSmsRoleHelper
import com.sandeshkosh.app.telephony.IncomingSmsNotificationPayload
import com.sandeshkosh.app.telephony.SimInfoProvider
import com.sandeshkosh.app.telephony.SmsContentObserver
import com.sandeshkosh.app.telephony.SmsSentReceiver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TelephonySmsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SandeshKoshDatabase,
    private val threadDao: SmsThreadDao,
    private val messageDao: SmsMessageDao,
    private val senderOverrideDao: SenderOverrideDao,
    private val financialTransactionDao: FinancialTransactionDao,
    private val reminderDao: ReminderDao,
    private val offerDao: OfferDao,
    private val smsClassifier: SmsClassifier,
    private val otpParser: OtpParser,
    private val financeParser: FinanceParser,
    private val reminderParser: ReminderParser,
    private val billReminderPipeline: BillReminderPipeline,
    private val simInfoProvider: SimInfoProvider,
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
    private val preferences: UserPreferencesDataStore,
    private val customRuleDao: CustomRuleDao,
    private val smsContentObserver: SmsContentObserver,
) {
    fun observeTransactions(): Flow<List<FinancialTransactionEntity>> =
        financialTransactionDao.observeAll()

    fun observeUpcomingReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observeUpcoming()

    fun observePastReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observePast()

    fun observeReminderCount(): Flow<Int> = reminderDao.observeCount()

    fun observeOffers(category: String?): Flow<List<OfferEntity>> =
        offerDao.observeOffers(category)

    suspend fun setReminderCompleted(id: Long, completed: Boolean) = withContext(Dispatchers.IO) {
        val status = if (completed) ReminderStatus.PAID.name else ReminderStatus.UPCOMING.name
        val paidTs = if (completed) System.currentTimeMillis() else null
        reminderDao.setCompletedWithStatus(id, completed, status, paidTs)
    }

    suspend fun addCustomReminder(
        title: String,
        subtitle: String,
        dueDateText: String,
        dueTimestamp: Long,
    ) = withContext(Dispatchers.IO) {
        reminderDao.insertSingle(
            ReminderEntity(
                sourceMessageId = null,
                threadId = null,
                reminderType = "CUSTOM",
                title = title.trim(),
                subtitle = subtitle.trim(),
                dueDateText = dueDateText.trim(),
                dueTimestamp = dueTimestamp,
            )
        )
    }
    fun observeThreads(
        category: SmsCategory?,
        unreadOnly: Boolean,
        starredOnly: Boolean,
    ): Flow<List<SmsThread>> =
        threadDao.observeThreads(category, unreadOnly, starredOnly)
            .map { list -> list.map { it.toDomain() } }

    fun pagingThreads(
        category: SmsCategory?,
        unreadOnly: Boolean,
        starredOnly: Boolean,
    ): Flow<PagingData<SmsThread>> = Pager(
        config = PagingConfig(pageSize = 30, enablePlaceholders = false)
    ) {
        threadDao.pagingThreads(category, unreadOnly, starredOnly)
    }.flow.map { paging -> paging.map { it.toDomain() } }

    fun observeArchivedThreads(): Flow<List<SmsThread>> =
        threadDao.observeArchivedThreads().map { list -> list.map { it.toDomain() } }

    fun observeCustomRules(): Flow<List<CustomRuleEntity>> = customRuleDao.observeAll()

    suspend fun addCustomRule(
        keyword: String,
        targetCategory: SmsCategory,
        createBillReminder: Boolean,
    ): Long = withContext(Dispatchers.IO) {
        val cleanKeyword = keyword.trim()
        require(cleanKeyword.isNotBlank()) { "Keyword cannot be blank" }
        customRuleDao.insert(
            CustomRuleEntity(
                keyword = cleanKeyword,
                targetCategory = targetCategory,
                createBillReminder = createBillReminder,
            )
        )
    }

    suspend fun toggleCustomRule(id: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        customRuleDao.setEnabled(id, enabled)
    }

    suspend fun deleteCustomRule(id: Long) = withContext(Dispatchers.IO) {
        customRuleDao.deleteById(id)
    }

    fun observeUnreadCountsByCategory(): Flow<Map<SmsCategory, Int>> =
        threadDao.observeUnreadCountsByCategory()
            .map { rows -> rows.associate { it.category to it.unreadThreads } }

    fun observeThread(threadId: Long): Flow<SmsThread?> =
        threadDao.observeThread(threadId).map { it?.toDomain() }

    fun observeMessages(threadId: Long): Flow<List<SmsMessage>> =
        messageDao.observeMessagesForThread(threadId).map { list -> list.map { it.toDomain() } }

    fun observeTotalMessageCount(): Flow<Int> = messageDao.observeTotalMessageCount()

    fun observeBlockedSenders(): Flow<List<SenderOverrideEntity>> =
        senderOverrideDao.observeBlocked()

    fun searchMatchingSenders(query: String): Flow<List<SmsThread>> =
        threadDao.searchMatchingThreads(query.trim())
            .map { list -> list.map { it.toDomain() } }

    fun searchMessages(
        query: String,
        filter: SearchFilterChip,
    ): Flow<List<SearchMessageResult>> {
        val cleanQuery = query.trim()
        val hasOtpOnly = filter == SearchFilterChip.HAS_OTP
        val category = if (filter == SearchFilterChip.TRANSACTIONS) SmsCategory.TRANSACTIONS else null
        val starredOnly = filter == SearchFilterChip.STARRED
        val simSlot = when (filter) {
            SearchFilterChip.SIM_1 -> 1
            SearchFilterChip.SIM_2 -> 2
            else -> null
        }
        val ftsTokens = Regex("[\\p{L}\\p{N}]+")
            .findAll(cleanQuery)
            .map { "${it.value}*" }
            .toList()
        val resultFlow = if (ftsTokens.isNotEmpty()) {
            messageDao.searchMessagesFts(
                ftsQuery = ftsTokens.joinToString(" "),
                hasOtpOnly = hasOtpOnly,
                category = category,
                starredOnly = starredOnly,
                simSlot = simSlot,
            )
        } else {
            messageDao.searchMessages(
                query = cleanQuery,
                hasOtpOnly = hasOtpOnly,
                category = category,
                starredOnly = starredOnly,
                simSlot = simSlot,
            )
        }
        return resultFlow.map { rows -> rows.map { it.toSearchResult() } }
    }

    private fun SearchMessageTuple.toSearchResult(): SearchMessageResult = SearchMessageResult(
        messageId = id,
        threadId = threadId,
        address = address,
        displayName = displayName,
        body = body,
        timestamp = timestamp,
        simSlot = SimSlot.fromSlotNumber(simSlot),
        category = category,
        isStarred = isStarred,
    )

    suspend fun reclassifySender(
        address: String,
        displayName: String,
        newCategory: SmsCategory,
    ) = withContext(Dispatchers.IO) {
        val normalized = smsClassifier.normalizeSenderKey(address)
        val existing = senderOverrideDao.getBySender(normalized)
        database.withTransaction {
            senderOverrideDao.upsert(
                SenderOverrideEntity(
                    normalizedSender = normalized,
                    customCategory = newCategory,
                    isBlocked = existing?.isBlocked ?: false,
                    customBrandName = existing?.customBrandName ?: displayName.takeIf { it.isNotBlank() },
                    updatedAt = System.currentTimeMillis(),
                )
            )
            threadDao.updateCategoryForNormalizedSender(normalized, newCategory)
            messageDao.updateCategoryForNormalizedSender(normalized, newCategory)
        }
    }

    suspend fun blockSender(
        address: String,
        displayName: String,
    ) = withContext(Dispatchers.IO) {
        val normalized = smsClassifier.normalizeSenderKey(address)
        val existing = senderOverrideDao.getBySender(normalized)
        database.withTransaction {
            senderOverrideDao.upsert(
                SenderOverrideEntity(
                    normalizedSender = normalized,
                    customCategory = existing?.customCategory,
                    isBlocked = true,
                    customBrandName = existing?.customBrandName ?: displayName.takeIf { it.isNotBlank() },
                    updatedAt = System.currentTimeMillis(),
                )
            )
            threadDao.updateBlockedForNormalizedSender(normalized, true)
        }
    }

    suspend fun unblockSender(normalizedSender: String) = withContext(Dispatchers.IO) {
        val existing = senderOverrideDao.getBySender(normalizedSender) ?: return@withContext
        database.withTransaction {
            senderOverrideDao.upsert(
                existing.copy(
                    isBlocked = false,
                    updatedAt = System.currentTimeMillis(),
                )
            )
            threadDao.updateBlockedForNormalizedSender(normalizedSender, false)
        }
    }

    suspend fun markThreadRead(threadId: Long) = withContext(Dispatchers.IO) {
        threadDao.markThreadRead(threadId)
        messageDao.markThreadMessagesRead(threadId)
        if (defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
            runCatching {
                val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
                context.contentResolver.update(
                    Telephony.Sms.CONTENT_URI,
                    values,
                    "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                    arrayOf(threadId.toString()),
                )
            }
        }
    }

    suspend fun markThreadUnread(threadId: Long) = withContext(Dispatchers.IO) {
        threadDao.markThreadUnread(threadId)
    }

    suspend fun markMessageRead(messageId: Long) = withContext(Dispatchers.IO) {
        val msg = messageDao.getMessageById(messageId) ?: return@withContext
        messageDao.markMessageRead(messageId)
        val thread = threadDao.getThreadById(msg.threadId)
        if (thread != null && !msg.isRead && thread.unreadCount > 0) {
            threadDao.upsertThread(thread.copy(unreadCount = (thread.unreadCount - 1).coerceAtLeast(0)))
        }
    }

    suspend fun deleteMessage(messageId: Long) = withContext(Dispatchers.IO) {
        val msg = messageDao.getMessageById(messageId) ?: return@withContext
        database.withTransaction {
            messageDao.softDeleteMessage(messageId)
            val thread = threadDao.getThreadById(msg.threadId)
            if (thread != null) {
                val latest = messageDao.getLatestActiveMessageForThread(msg.threadId)
                threadDao.upsertThread(
                    thread.copy(
                        snippet = latest?.body ?: "",
                        lastMessageTimestamp = latest?.timestamp ?: thread.lastMessageTimestamp,
                        messageCount = (thread.messageCount - 1).coerceAtLeast(0),
                        unreadCount = if (!msg.isRead) (thread.unreadCount - 1).coerceAtLeast(0) else thread.unreadCount,
                        hasActiveOtp = latest?.detectedOtp != null,
                    )
                )
            }
        }
        val sysId = msg.systemSmsId
        if (sysId != null && defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
            runCatching {
                context.contentResolver.delete(
                    Telephony.Sms.CONTENT_URI,
                    "${Telephony.Sms._ID} = ?",
                    arrayOf(sysId.toString()),
                )
            }
        }
    }

    suspend fun markAllRead() = withContext(Dispatchers.IO) {
        threadDao.markAllRead()
        messageDao.markAllMessagesRead()
        if (defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
            runCatching {
                val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
                context.contentResolver.update(
                    Telephony.Sms.CONTENT_URI,
                    values,
                    "${Telephony.Sms.READ} = 0",
                    null,
                )
            }
        }
    }

    suspend fun toggleThreadStar(threadId: Long) = withContext(Dispatchers.IO) {
        threadDao.toggleStar(threadId)
    }

    suspend fun setThreadsPinned(threadIds: List<Long>, pinned: Boolean) = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext
        threadDao.setThreadsPinned(threadIds, pinned)
    }

    suspend fun setThreadsArchived(threadIds: List<Long>, archived: Boolean) = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext
        threadDao.setThreadsArchived(threadIds, archived)
    }

    suspend fun markThreadsRead(threadIds: List<Long>) = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext
        database.withTransaction {
            threadDao.markThreadsRead(threadIds)
            messageDao.markMessagesReadForThreads(threadIds)
        }
        if (defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
            threadIds.forEach { threadId ->
                runCatching {
                    val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
                    context.contentResolver.update(
                        Telephony.Sms.CONTENT_URI,
                        values,
                        "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                        arrayOf(threadId.toString()),
                    )
                }
            }
        }
    }

    suspend fun deleteThreads(threadIds: List<Long>) = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext
        val systemIds = messageDao.getSystemIdsForThreads(threadIds)
        database.withTransaction {
            messageDao.softDeleteMessagesForThreads(threadIds)
            threadDao.deleteThreadsByIds(threadIds)
        }
        if (defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
            systemIds.chunked(200).forEach { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                runCatching {
                    context.contentResolver.delete(
                        Telephony.Sms.CONTENT_URI,
                        "${Telephony.Sms._ID} IN ($placeholders)",
                        chunk.map { it.toString() }.toTypedArray(),
                    )
                }
            }
        }
    }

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

    suspend fun toggleMessageStar(messageId: Long) = withContext(Dispatchers.IO) {
        messageDao.toggleMessageStar(messageId)
    }

    suspend fun updateSentMessageStatus(localMessageId: Long, success: Boolean) = withContext(Dispatchers.IO) {
        val newType = if (success) SmsMessageEntity.TYPE_SENT else SmsMessageEntity.TYPE_FAILED
        messageDao.updateMessageStatus(localMessageId, newType, scheduledAt = null)
    }

    suspend fun scheduleSms(
        address: String,
        body: String,
        subscriptionId: Int,
        scheduledAtMillis: Long,
        existingThreadId: Long? = null,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            require(address.isNotBlank()) { "Recipient address cannot be blank" }
            require(body.isNotBlank()) { "Message body cannot be blank" }

            val threadId = existingThreadId ?: resolveOrCreateThreadId(address)
            val simSlot = simInfoProvider.resolveSimSlot(subscriptionId)
            val normalizedSender = smsClassifier.normalizeSenderKey(address)

            val localId = messageDao.insertIgnoreSingle(
                SmsMessageEntity(
                    systemSmsId = null,
                    threadId = threadId,
                    address = address,
                    body = body,
                    timestamp = scheduledAtMillis,
                    type = SmsMessageEntity.TYPE_QUEUED,
                    isRead = true,
                    subscriptionId = subscriptionId,
                    simSlot = simSlot.slotNumber,
                    category = SmsCategory.PERSONAL,
                    scheduledAt = scheduledAtMillis,
                )
            )

            val currentThread = threadDao.getThreadById(threadId)
            val displayName = currentThread?.displayName ?: lookupContactName(address) ?: address
            threadDao.upsertThread(
                SmsThreadEntity(
                    threadId = threadId,
                    address = address,
                    normalizedSender = normalizedSender,
                    displayName = displayName,
                    snippet = "Scheduled: $body",
                    lastMessageTimestamp = maxOf(currentThread?.lastMessageTimestamp ?: 0L, System.currentTimeMillis()),
                    unreadCount = currentThread?.unreadCount ?: 0,
                    messageCount = (currentThread?.messageCount ?: 0) + 1,
                    category = currentThread?.category ?: SmsCategory.PERSONAL,
                    lastSimSlot = simSlot.slotNumber,
                    isPinned = currentThread?.isPinned ?: false,
                    isStarred = currentThread?.isStarred ?: false,
                    isBlocked = currentThread?.isBlocked ?: false,
                )
            )

            ScheduledSmsWorker.schedule(context, localId, scheduledAtMillis)
            localId
        }
    }

    suspend fun cancelScheduledSms(messageId: Long) = withContext(Dispatchers.IO) {
        ScheduledSmsWorker.cancel(context, messageId)
        val msg = messageDao.getMessageById(messageId) ?: return@withContext
        messageDao.deleteScheduledMessage(messageId)
        val thread = threadDao.getThreadById(msg.threadId) ?: return@withContext
        val latest = messageDao.getLatestActiveMessageForThread(msg.threadId)
        threadDao.upsertThread(
            thread.copy(
                snippet = latest?.body ?: "",
                lastMessageTimestamp = latest?.timestamp ?: thread.lastMessageTimestamp,
                messageCount = (thread.messageCount - 1).coerceAtLeast(0),
            )
        )
    }

    suspend fun sendScheduledSmsNow(messageId: Long): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val msg = messageDao.getMessageById(messageId)
                ?: throw IllegalStateException("Scheduled message $messageId not found")
            if (msg.type != SmsMessageEntity.TYPE_QUEUED) return@runCatching messageId

            val now = System.currentTimeMillis()
            var systemSmsId: Long? = null
            if (defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, msg.address)
                    put(Telephony.Sms.BODY, msg.body)
                    put(Telephony.Sms.DATE, now)
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                    if (msg.subscriptionId > 0) {
                        put(Telephony.Sms.SUBSCRIPTION_ID, msg.subscriptionId)
                    }
                }
                val insertedUri = context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
                systemSmsId = insertedUri?.lastPathSegment?.toLongOrNull()
            }

            messageDao.updateMessageStatus(
                localId = msg.id,
                newType = SmsMessageEntity.TYPE_OUTBOX,
                systemSmsId = systemSmsId,
                scheduledAt = null,
            )

            dispatchSmsViaManager(
                address = msg.address,
                body = msg.body,
                subscriptionId = msg.subscriptionId,
                localMessageId = msg.id,
            )
            msg.id
        }
    }

    suspend fun sendSms(
        address: String,
        body: String,
        subscriptionId: Int,
        existingThreadId: Long? = null,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            require(address.isNotBlank()) { "Recipient address cannot be blank" }
            require(body.isNotBlank()) { "Message body cannot be blank" }

            val now = System.currentTimeMillis()
            val threadId = existingThreadId ?: resolveOrCreateThreadId(address)
            val simSlot = simInfoProvider.resolveSimSlot(subscriptionId)
            val normalizedSender = smsClassifier.normalizeSenderKey(address)

            var systemSmsId: Long? = null
            if (defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, now)
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                    if (subscriptionId > 0) {
                        put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
                    }
                }
                val insertedUri = context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
                systemSmsId = insertedUri?.lastPathSegment?.toLongOrNull()
            }

            val localId = messageDao.insertIgnoreSingle(
                SmsMessageEntity(
                    systemSmsId = systemSmsId,
                    threadId = threadId,
                    address = address,
                    body = body,
                    timestamp = now,
                    type = SmsMessageEntity.TYPE_OUTBOX,
                    isRead = true,
                    subscriptionId = subscriptionId,
                    simSlot = simSlot.slotNumber,
                    category = SmsCategory.PERSONAL,
                )
            )

            val currentThread = threadDao.getThreadById(threadId)
            val displayName = currentThread?.displayName ?: lookupContactName(address) ?: address
            threadDao.upsertThread(
                SmsThreadEntity(
                    threadId = threadId,
                    address = address,
                    normalizedSender = normalizedSender,
                    displayName = displayName,
                    snippet = body,
                    lastMessageTimestamp = now,
                    unreadCount = 0,
                    messageCount = (currentThread?.messageCount ?: 0) + 1,
                    category = currentThread?.category ?: SmsCategory.PERSONAL,
                    lastSimSlot = simSlot.slotNumber,
                    isPinned = currentThread?.isPinned ?: false,
                    isStarred = currentThread?.isStarred ?: false,
                    isBlocked = currentThread?.isBlocked ?: false,
                )
            )

            dispatchSmsViaManager(address, body, subscriptionId, localId)
            localId
        }
    }

    private fun dispatchSmsViaManager(
        address: String,
        body: String,
        subscriptionId: Int,
        localMessageId: Long,
    ) {
        val smsManager = resolveSmsManager(subscriptionId)
        val sentIntent = PendingIntent.getBroadcast(
            context,
            localMessageId.toInt(),
            Intent(context, SmsSentReceiver::class.java).apply {
                action = SmsSentReceiver.ACTION_SMS_SENT
                putExtra(SmsSentReceiver.EXTRA_LOCAL_MESSAGE_ID, localMessageId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val parts = smsManager.divideMessage(body)
        if (parts.size > 1) {
            val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                repeat(parts.size) { add(sentIntent) }
            }
            smsManager.sendMultipartTextMessage(address, null, parts, sentIntents, null)
        } else {
            smsManager.sendTextMessage(address, null, body, sentIntent, null)
        }
    }

    suspend fun upsertIncomingSms(
        address: String,
        body: String,
        timestamp: Long,
        subscriptionId: Int,
    ): IncomingSmsNotificationPayload? = withContext(Dispatchers.IO) {
        val simSlot = simInfoProvider.resolveSimSlot(subscriptionId)
        val threadId = resolveOrCreateThreadId(address)
        val normalizedKey = smsClassifier.normalizeSenderKey(address)
        val override = senderOverrideDao.getBySender(normalizedKey)

        var systemSmsId: Long? = null
        if (defaultSmsRoleHelper.isDefaultSmsApp() && hasSmsPermissions()) {
            runCatching {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, timestamp)
                    put(Telephony.Sms.READ, 0)
                    put(Telephony.Sms.SEEN, 0)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                    if (subscriptionId > 0) {
                        put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
                    }
                }
                val uri = context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
                systemSmsId = uri?.lastPathSegment?.toLongOrNull()
            }
        }

        val enabledRules = customRuleDao.getEnabledOnce()
        val matchedRule = matchCustomRule(body, address, enabledRules)
        val classification = smsClassifier.classify(
            address = address,
            body = body,
            overrideCategory = override?.customCategory ?: matchedRule?.targetCategory,
            overrideBrandName = override?.customBrandName,
        )
        val detectedOtp = otpParser.extractOtp(body)
        val otpExpiresAt = if (detectedOtp != null) timestamp + OTP_EXPIRY_MS else null
        val contactName = lookupContactName(address)
        val displayName = override?.customBrandName
            ?: contactName
            ?: classification.brandName
            ?: address

        var insertedMessageId = 0L
        val isBlocked = override?.isBlocked ?: false

        database.withTransaction {
            insertedMessageId = messageDao.insertIgnoreSingle(
                SmsMessageEntity(
                    systemSmsId = systemSmsId,
                    threadId = threadId,
                    address = address,
                    body = body,
                    timestamp = timestamp,
                    type = SmsMessageEntity.TYPE_INBOX,
                    isRead = false,
                    subscriptionId = subscriptionId,
                    simSlot = simSlot.slotNumber,
                    category = classification.category,
                    detectedOtp = detectedOtp,
                    otpExpiresAt = otpExpiresAt,
                )
            )
            val existing = threadDao.getThreadById(threadId)
            val threadCategory = override?.customCategory
                ?: matchedRule?.targetCategory
                ?: existing?.category
                ?: classification.category
            threadDao.upsertThread(
                SmsThreadEntity(
                    threadId = threadId,
                    address = address,
                    normalizedSender = classification.normalizedSenderKey,
                    displayName = existing?.displayName ?: displayName,
                    snippet = body,
                    lastMessageTimestamp = maxOf(existing?.lastMessageTimestamp ?: 0L, timestamp),
                    unreadCount = (existing?.unreadCount ?: 0) + 1,
                    messageCount = (existing?.messageCount ?: 0) + 1,
                    category = threadCategory,
                    lastSimSlot = simSlot.slotNumber,
                    isPinned = existing?.isPinned ?: false,
                    isStarred = existing?.isStarred ?: false,
                    isArchived = existing?.isArchived ?: false,
                    isBlocked = isBlocked,
                    hasActiveOtp = detectedOtp != null || (existing?.hasActiveOtp == true),
                )
            )
            if (insertedMessageId > 0L) {
                extractStructuredEntities(
                    messagesWithIds = listOf(
                        Triple(insertedMessageId, displayName, SmsMessageEntity(
                            id = insertedMessageId,
                            systemSmsId = systemSmsId,
                            threadId = threadId,
                            address = address,
                            body = body,
                            timestamp = timestamp,
                            type = SmsMessageEntity.TYPE_INBOX,
                            isRead = false,
                            subscriptionId = subscriptionId,
                            simSlot = simSlot.slotNumber,
                            category = classification.category,
                            detectedOtp = detectedOtp,
                            otpExpiresAt = otpExpiresAt,
                        ))
                    ),
                    customRules = enabledRules,
                )
            }
        }

        if (isBlocked) {
            null
        } else {
            val parsedTx = if (detectedOtp == null) financeParser.parse(address, body) else null
            IncomingSmsNotificationPayload(
                messageId = insertedMessageId,
                threadId = threadId,
                address = address,
                displayName = displayName,
                body = body,
                category = classification.category,
                detectedOtp = detectedOtp,
                subscriptionId = subscriptionId,
                parsedTransaction = parsedTx,
            )
        }
    }

    suspend fun shouldRunFullInitialSync(forceFullResync: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val completed = preferences.initialSyncCompleted.first()
        val existingThreads = threadDao.getThreadCount()
        com.sandeshkosh.app.domain.model.SmsSyncPlanner.decideStartupSyncMode(
            initialSyncCompleted = completed,
            existingThreadCount = existingThreads,
            forceFullResync = forceFullResync,
        ) == com.sandeshkosh.app.domain.model.StartupSyncMode.FULL_INITIAL_OR_RESUME
    }

    @SuppressLint("Range")
    suspend fun syncFromContentProvider(
        forceFull: Boolean = false,
        onProgress: suspend (synced: Int, total: Int) -> Unit = { _, _ -> },
    ): Int {
        val checkpointId = if (forceFull) {
            preferences.setInitialSyncCompleted(false)
            preferences.setLastSyncedSmsId(0L)
            0L
        } else {
            preferences.lastSyncedSmsId.first()
        }
        val synced = syncCursorInternal(
            startAfterSmsId = checkpointId,
            isDelta = false,
            onProgress = onProgress,
        )
        preferences.setInitialSyncCompleted(true)
        return synced
    }

    @SuppressLint("Range")
    suspend fun syncDeltaFromContentProvider(): Int {
        val storedId = preferences.lastSyncedSmsId.first()
        val dbMaxId = withContext(Dispatchers.IO) { messageDao.getMaxSystemSmsId() ?: 0L }
        val checkpointId = maxOf(storedId, dbMaxId)
        val synced = syncCursorInternal(
            startAfterSmsId = checkpointId,
            isDelta = true,
        )
        if (checkpointId > 0L || synced > 0) {
            preferences.setInitialSyncCompleted(true)
        }
        return synced
    }

    @SuppressLint("Range")
    private suspend fun syncCursorInternal(
        startAfterSmsId: Long,
        isDelta: Boolean,
        onProgress: suspend (synced: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        if (!hasSmsPermissions()) return@withContext 0
        smsContentObserver.registerIfPermitted(true)

        val simMap = simInfoProvider.getSimSlotMap()
        val overridesByKey = senderOverrideDao.getAllOnce().associateBy { it.normalizedSender }
        val existingThreadsById = threadDao.getAllOnce().associateBy { it.threadId }
        val enabledRules = customRuleDao.getEnabledOnce()
        val contactCache = mutableMapOf<String, String?>()
        val resolver = context.contentResolver

        val selection = "${Telephony.Sms._ID} > ?"
        var currentCheckpointId = startAfterSmsId.coerceAtLeast(0L)

        val totalCount = resolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms._ID),
            selection,
            arrayOf(currentCheckpointId.toString()),
            null,
        )?.use { it.count } ?: 0

        if (totalCount == 0) {
            onProgress(0, 0)
            return@withContext 0
        }

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ,
            Telephony.Sms.SUBSCRIPTION_ID,
        )

        val threadAggregates = linkedMapOf<Long, SmsThreadEntity>()
        if (isDelta || currentCheckpointId > 0L) {
            threadAggregates.putAll(existingThreadsById)
        }
        val batchSize = 500
        var syncedCount = 0
        var maxTimestamp = 0L

        while (true) {
            val batchMessages = mutableListOf<SmsMessageEntity>()
            val cursor = resolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                selection,
                arrayOf(currentCheckpointId.toString()),
                "${Telephony.Sms._ID} ASC LIMIT $batchSize",
            ) ?: break

            val touchedThreadIds = linkedSetOf<Long>()
            var batchMaxSmsId = currentCheckpointId
            cursor.use { c ->
                val idxId = c.getColumnIndex(Telephony.Sms._ID)
                val idxThread = c.getColumnIndex(Telephony.Sms.THREAD_ID)
                val idxAddress = c.getColumnIndex(Telephony.Sms.ADDRESS)
                val idxBody = c.getColumnIndex(Telephony.Sms.BODY)
                val idxDate = c.getColumnIndex(Telephony.Sms.DATE)
                val idxType = c.getColumnIndex(Telephony.Sms.TYPE)
                val idxRead = c.getColumnIndex(Telephony.Sms.READ)
                val idxSubId = c.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)

                while (c.moveToNext()) {
                    val smsId = if (idxId >= 0) c.getLong(idxId) else continue
                    if (smsId > batchMaxSmsId) batchMaxSmsId = smsId
                    val address = (if (idxAddress >= 0) c.getString(idxAddress) else null).orEmpty().ifBlank { "Unknown" }
                    val threadId = if (idxThread >= 0) c.getLong(idxThread) else address.hashCode().toLong()
                    val body = (if (idxBody >= 0) c.getString(idxBody) else null).orEmpty()
                    val date = if (idxDate >= 0) c.getLong(idxDate) else 0L
                    val type = if (idxType >= 0) c.getInt(idxType) else SmsMessageEntity.TYPE_INBOX
                    val isRead = if (idxRead >= 0) c.getInt(idxRead) == 1 else true
                    val subId = if (idxSubId >= 0) c.getInt(idxSubId) else -1
                    val simSlot = simInfoProvider.resolveSimSlot(subId, simMap)

                    val normalizedKey = smsClassifier.normalizeSenderKey(address)
                    val override = overridesByKey[normalizedKey]
                    val matchedRule = matchCustomRule(body, address, enabledRules)
                    val classification = smsClassifier.classify(
                        address = address,
                        body = body,
                        overrideCategory = override?.customCategory ?: matchedRule?.targetCategory,
                        overrideBrandName = override?.customBrandName,
                    )
                    val detectedOtp = if (type == SmsMessageEntity.TYPE_INBOX) otpParser.extractOtp(body) else null
                    val otpExpiresAt = if (detectedOtp != null) date + OTP_EXPIRY_MS else null

                    if (date > maxTimestamp) maxTimestamp = date

                    batchMessages.add(
                        SmsMessageEntity(
                            systemSmsId = smsId,
                            threadId = threadId,
                            address = address,
                            body = body,
                            timestamp = date,
                            type = type,
                            isRead = isRead,
                            subscriptionId = subId,
                            simSlot = simSlot.slotNumber,
                            category = classification.category,
                            detectedOtp = detectedOtp,
                            otpExpiresAt = otpExpiresAt,
                        )
                    )

                    val contactName = contactCache.getOrPut(address) { lookupContactName(address) }
                    val displayName = override?.customBrandName
                        ?: contactName
                        ?: classification.brandName
                        ?: address

                    val preservedDb = existingThreadsById[threadId]
                    val existing = threadAggregates[threadId]
                    if (existing == null) {
                        threadAggregates[threadId] = SmsThreadEntity(
                            threadId = threadId,
                            address = address,
                            normalizedSender = classification.normalizedSenderKey,
                            displayName = displayName,
                            snippet = body,
                            lastMessageTimestamp = date,
                            unreadCount = if (!isRead && type == SmsMessageEntity.TYPE_INBOX) 1 else 0,
                            messageCount = 1,
                            category = override?.customCategory ?: matchedRule?.targetCategory ?: classification.category,
                            lastSimSlot = simSlot.slotNumber,
                            isPinned = preservedDb?.isPinned ?: false,
                            isStarred = preservedDb?.isStarred ?: false,
                            isArchived = preservedDb?.isArchived ?: false,
                            isBlocked = override?.isBlocked ?: false,
                            hasActiveOtp = detectedOtp != null,
                        )
                    } else {
                        val isNewer = date > existing.lastMessageTimestamp
                        threadAggregates[threadId] = existing.copy(
                            snippet = if (isNewer) body else existing.snippet,
                            lastMessageTimestamp = maxOf(existing.lastMessageTimestamp, date),
                            unreadCount = existing.unreadCount + if (!isRead && type == SmsMessageEntity.TYPE_INBOX) 1 else 0,
                            messageCount = existing.messageCount + 1,
                            lastSimSlot = if (isNewer && simSlot != SimSlot.UNKNOWN) simSlot.slotNumber else existing.lastSimSlot,
                            category = if (isNewer) (override?.customCategory ?: matchedRule?.targetCategory ?: classification.category) else existing.category,
                            hasActiveOtp = existing.hasActiveOtp || (isNewer && detectedOtp != null),
                        )
                    }
                    touchedThreadIds.add(threadId)
                }
            }

            if (batchMessages.isEmpty()) break

            val threadsToUpsert = if (isDelta) {
                touchedThreadIds.mapNotNull { threadAggregates[it] }
            } else {
                threadAggregates.values.toList()
            }

            database.withTransaction {
                val insertedIds = messageDao.insertIgnore(batchMessages)
                if (threadsToUpsert.isNotEmpty()) {
                    threadDao.upsertThreads(threadsToUpsert)
                }
                val newlyInserted = batchMessages.mapIndexedNotNull { idx, msg ->
                    val id = insertedIds.getOrNull(idx) ?: -1L
                    if (id > 0L && msg.type == SmsMessageEntity.TYPE_INBOX) {
                        val brand = threadAggregates[msg.threadId]?.displayName ?: msg.address
                        Triple(id, brand, msg)
                    } else null
                }
                if (newlyInserted.isNotEmpty()) {
                    extractStructuredEntities(newlyInserted, enabledRules)
                }
            }

            syncedCount += batchMessages.size
            if (batchMaxSmsId > currentCheckpointId) {
                currentCheckpointId = batchMaxSmsId
                preferences.setLastSyncedSmsId(currentCheckpointId)
            }
            onProgress(syncedCount.coerceAtMost(totalCount), totalCount)

            if (batchMessages.size < batchSize) break
        }

        if (maxTimestamp > 0L) {
            preferences.setLastSyncTimestamp(maxTimestamp)
        }
        Log.d(TAG, "Synced $syncedCount/$totalCount SMS messages (delta=$isDelta) into sandeshkosh_db")
        syncedCount
    }

    suspend fun getThreadCount(): Int = withContext(Dispatchers.IO) {
        threadDao.getThreadCount()
    }

    suspend fun getMessageById(messageId: Long): SmsMessageEntity? = withContext(Dispatchers.IO) {
        messageDao.getMessageById(messageId)
    }

    fun hasSmsPermissions(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    private fun resolveSmsManager(subscriptionId: Int): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val defaultMgr = context.getSystemService(SmsManager::class.java)
            if (subscriptionId > 0) defaultMgr.createForSubscriptionId(subscriptionId) else defaultMgr
        } else {
            @Suppress("DEPRECATION")
            if (subscriptionId > 0) SmsManager.getSmsManagerForSubscriptionId(subscriptionId) else SmsManager.getDefault()
        }
    }

    private fun resolveOrCreateThreadId(address: String): Long {
        return runCatching {
            Telephony.Threads.getOrCreateThreadId(context, address)
        }.getOrElse {
            address.hashCode().toLong()
        }
    }

    private fun lookupContactName(address: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        if (address.any { it.isLetter() }) return null
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(address)
        )
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun matchCustomRule(
        body: String,
        address: String,
        rules: List<CustomRuleEntity>,
    ): CustomRuleEntity? {
        if (rules.isEmpty()) return null
        return rules.firstOrNull { rule ->
            rule.isEnabled &&
                rule.keyword.isNotBlank() &&
                (body.contains(rule.keyword, ignoreCase = true) ||
                    address.contains(rule.keyword, ignoreCase = true))
        }
    }

    private suspend fun extractStructuredEntities(
        messagesWithIds: List<Triple<Long, String, SmsMessageEntity>>,
        customRules: List<CustomRuleEntity> = emptyList(),
    ) {
        val transactions = mutableListOf<FinancialTransactionEntity>()
        val reminders = mutableListOf<ReminderEntity>()
        val offers = mutableListOf<OfferEntity>()

        for ((msgId, brandName, msg) in messagesWithIds) {
            financeParser.parse(msg.address, msg.body)?.let { tx ->
                transactions.add(
                    FinancialTransactionEntity(
                        sourceMessageId = msgId,
                        threadId = msg.threadId,
                        bankName = tx.bankName,
                        accountMask = tx.accountMask,
                        accountType = tx.accountType.name,
                        amountPaise = tx.amountPaise,
                        direction = tx.direction.name,
                        merchantOrCounterparty = tx.merchantOrCounterparty,
                        paymentChannel = tx.paymentChannel,
                        availableBalancePaise = tx.availableBalancePaise,
                        referenceId = tx.referenceId,
                        dedupKey = tx.dedupKey() ?: "MSG:$msgId",
                        spendCategory = tx.spendCategory,
                        timestamp = msg.timestamp,
                        isBillSettlement = tx.isBillSettlement,
                        isInternalTransfer = tx.isInternalTransfer,
                    )
                )
            }

            if (msg.category == SmsCategory.PROMOTIONS) {
                reminderParser.parseOffer(msg.address, brandName, msg.body)?.let { offer ->
                    offers.add(
                        OfferEntity(
                            sourceMessageId = msgId,
                            threadId = msg.threadId,
                            brand = offer.brand,
                            category = offer.category,
                            headline = offer.headline,
                            couponCode = offer.couponCode,
                            timestamp = msg.timestamp,
                        )
                    )
                }
            }
        }

        if (transactions.isNotEmpty()) financialTransactionDao.insertIgnore(transactions)
        if (offers.isNotEmpty()) offerDao.insertIgnore(offers)
        processRemindersForMessages(messagesWithIds, customRules)
    }

    suspend fun reindexAllRemindersFromInbox(): Int = withContext(Dispatchers.IO) {
        val allActive = messageDao.getAllActiveOnce()
            .filter { it.type == SmsMessageEntity.TYPE_INBOX }
            .sortedBy { it.timestamp }
        val rules = customRuleDao.getEnabledOnce()
        val threads = threadDao.getAllOnce().associateBy { it.threadId }
        val triples = allActive.map { msg ->
            Triple(msg.id, threads[msg.threadId]?.displayName ?: msg.address, msg)
        }
        val rebuiltTxns = allActive.mapNotNull { msg ->
            financeParser.parse(msg.address, msg.body)?.let { tx ->
                FinancialTransactionEntity(
                    sourceMessageId = msg.id,
                    threadId = msg.threadId,
                    bankName = tx.bankName,
                    accountMask = tx.accountMask,
                    accountType = tx.accountType.name,
                    amountPaise = tx.amountPaise,
                    direction = tx.direction.name,
                    merchantOrCounterparty = tx.merchantOrCounterparty,
                    paymentChannel = tx.paymentChannel,
                    availableBalancePaise = tx.availableBalancePaise,
                    referenceId = tx.referenceId,
                    dedupKey = tx.dedupKey() ?: "MSG:${msg.id}",
                    spendCategory = tx.spendCategory,
                    timestamp = msg.timestamp,
                    isBillSettlement = tx.isBillSettlement,
                    isInternalTransfer = tx.isInternalTransfer,
                )
            }
        }
        database.withTransaction {
            financialTransactionDao.deleteAll()
            if (rebuiltTxns.isNotEmpty()) {
                financialTransactionDao.insertIgnore(rebuiltTxns)
            }
            reminderDao.deleteAutoExtractedReminders()
            processRemindersForMessages(triples, rules)
        }
        preferences.setReminderEngineVersion(CURRENT_REMINDER_ENGINE_VERSION)
        triples.size
    }

    private suspend fun processRemindersForMessages(
        messagesWithIds: List<Triple<Long, String, SmsMessageEntity>>,
        customRules: List<CustomRuleEntity>,
    ) {
        if (messagesWithIds.isEmpty()) return
        val openReminderEntities = reminderDao.getUpcomingBillRemindersOnce().toMutableList()
        val upcomingStates = openReminderEntities
            .map { it.toBillState() }
            .toMutableList()
        val sortedMessages = messagesWithIds.sortedBy { it.third.timestamp }

        for ((msgId, brandName, msg) in sortedMessages) {
            val intentResult = SmsIntentClassifier.classify(msg.address, msg.body)
            if (intentResult.intent == SmsIntent.PRE_DEBIT_REMINDER) {
                val billerName = intentResult.canonicalBiller ?: intentResult.senderInfo.canonicalName
                val dateLabel = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(msg.timestamp))
                val preDebitEntity = ReminderEntity(
                    sourceMessageId = msgId,
                    threadId = msg.threadId,
                    reminderType = "BILL",
                    title = "$billerName Auto-Debit",
                    subtitle = msg.body.take(140),
                    dueDateText = dateLabel,
                    dueTimestamp = msg.timestamp,
                    amountPaise = intentResult.amountPaise,
                    canonicalKey = "PRE_DEBIT:${billerName.uppercase()}:${msg.timestamp / (24L * 3600L * 1000L)}:${intentResult.amountPaise ?: 0L}",
                    actualBillerName = billerName,
                    accountIdentifier = intentResult.accountMask,
                    dueDateMillis = msg.timestamp,
                    status = "UPCOMING",
                    sourceSmsIds = msgId.toString(),
                )
                val insertedId = reminderDao.insertIgnoreSingle(preDebitEntity)
                if (insertedId > 0L) {
                    val saved = preDebitEntity.copy(id = insertedId)
                    openReminderEntities.add(saved)
                    upcomingStates.add(saved.toBillState())
                }
                continue
            }

            if (intentResult.intent == SmsIntent.BILL_PAYMENT_CONFIRMATION ||
                (intentResult.intent == SmsIntent.LEDGER_DEBIT && intentResult.isBillSettlement)
            ) {
                val outcome = BillReconciliationEngine.reconcile(
                    openReminders = openReminderEntities,
                    canonicalBiller = intentResult.canonicalBiller ?: intentResult.senderInfo.canonicalName,
                    incomingAmountPaise = intentResult.amountPaise,
                    accountMask = intentResult.accountMask,
                    paymentSmsId = msgId,
                    paymentTimestampMillis = msg.timestamp,
                )
                if (outcome != null) {
                    reminderDao.updateReminder(outcome.updatedReminder)
                    val idx = openReminderEntities.indexOfFirst { it.id == outcome.updatedReminder.id }
                    if (idx >= 0) {
                        if (outcome.updatedReminder.status == "PAID") {
                            openReminderEntities.removeAt(idx)
                            upcomingStates.removeAt(idx)
                            cancelReminderNotification(outcome.updatedReminder.id)
                        } else {
                            openReminderEntities[idx] = outcome.updatedReminder
                            upcomingStates[idx] = outcome.updatedReminder.toBillState()
                        }
                    }
                    continue
                }
            }

            when (val decision = billReminderPipeline.evaluate(
                smsId = msgId,
                threadId = msg.threadId,
                sender = msg.address,
                body = msg.body,
                messageTimestampMillis = msg.timestamp,
            )) {
                is PipelineDecision.CreateOrMergeBill -> {
                    val matchIdx = ReminderDeduplicator.findMatchingIndex(decision.candidate, upcomingStates)
                    if (matchIdx != null) {
                        val merged = ReminderDeduplicator.mergeCandidate(upcomingStates[matchIdx], decision.candidate)
                        upcomingStates[matchIdx] = merged
                        val entity = merged.toEntity()
                        openReminderEntities[matchIdx] = entity
                        reminderDao.updateReminder(entity)
                    } else {
                        val newState = ReminderDeduplicator.fromNewCandidate(decision.candidate)
                        val entityToInsert = newState.toEntity(primarySourceMsgId = msgId)
                        val insertedId = reminderDao.insertIgnoreSingle(entityToInsert)
                        if (insertedId > 0L) {
                            val savedState = newState.copy(id = insertedId)
                            upcomingStates.add(savedState)
                            openReminderEntities.add(entityToInsert.copy(id = insertedId))
                        }
                    }
                }

                is PipelineDecision.ReconcilePayment -> {
                    val outcome = BillReconciliationEngine.reconcile(
                        openReminders = openReminderEntities,
                        canonicalBiller = decision.biller?.actualBillerName ?: decision.biller?.canonicalBillerCode,
                        incomingAmountPaise = decision.amountPaise,
                        accountMask = decision.accountIdentifier,
                        paymentSmsId = decision.paymentSmsId,
                        paymentTimestampMillis = decision.paymentTimestampMillis,
                    )
                    if (outcome != null) {
                        reminderDao.updateReminder(outcome.updatedReminder)
                        val idx = openReminderEntities.indexOfFirst { it.id == outcome.updatedReminder.id }
                        if (idx >= 0) {
                            if (outcome.updatedReminder.status == "PAID") {
                                openReminderEntities.removeAt(idx)
                                upcomingStates.removeAt(idx)
                                cancelReminderNotification(outcome.updatedReminder.id)
                            } else {
                                openReminderEntities[idx] = outcome.updatedReminder
                                upcomingStates[idx] = outcome.updatedReminder.toBillState()
                            }
                        }
                    }
                }

                is PipelineDecision.DelegateTravelOrDelivery -> {
                    reminderParser.parseReminder(msg.address, msg.body, msg.detectedOtp, msg.timestamp)?.let { rem ->
                        if (rem.type != com.sandeshkosh.app.domain.parser.ReminderType.BILL) {
                            reminderDao.insertIgnoreSingle(
                                ReminderEntity(
                                    sourceMessageId = msgId,
                                    threadId = msg.threadId,
                                    reminderType = rem.type.name,
                                    title = rem.title,
                                    subtitle = rem.subtitle,
                                    dueDateText = rem.dueDateText,
                                    dueTimestamp = msg.timestamp,
                                    amountPaise = rem.amountPaise,
                                    pnrOrTrackingCode = rem.pnrOrTrackingCode,
                                    deliveryOtp = rem.deliveryOtp,
                                    canonicalKey = rem.dedupKey ?: "MSG:$msgId",
                                    sourceSmsIds = msgId.toString(),
                                )
                            )
                        }
                    }
                }

                is PipelineDecision.Ignored -> {
                    val matchedBillRule = matchCustomRule(msg.body, msg.address, customRules)
                        ?.takeIf { it.createBillReminder }
                    if (matchedBillRule != null) {
                        val dateLabel = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(msg.timestamp))
                        reminderDao.insertIgnoreSingle(
                            ReminderEntity(
                                sourceMessageId = msgId,
                                threadId = msg.threadId,
                                reminderType = "BILL",
                                title = "$brandName (${matchedBillRule.keyword})",
                                subtitle = msg.body.take(120),
                                dueDateText = dateLabel,
                                dueTimestamp = msg.timestamp,
                                canonicalKey = "CUSTOM_RULE:${matchedBillRule.id}:$msgId",
                                sourceSmsIds = msgId.toString(),
                            )
                        )
                    }
                }
            }
        }
    }

    private fun ReminderEntity.toBillState(): BillReminderState {
        val cat = billerCategory?.let { raw ->
            runCatching { BillerCategory.valueOf(raw) }.getOrNull()
        } ?: BillerCategory.OTHER_BILL
        val st = runCatching { ReminderStatus.valueOf(status) }
            .getOrDefault(if (isCompleted) ReminderStatus.PAID else ReminderStatus.UPCOMING)
        return BillReminderState(
            id = id,
            canonicalKey = canonicalKey ?: "LEGACY:$id",
            billerCategory = cat,
            canonicalBillerCode = actualBillerName ?: title,
            actualBillerName = actualBillerName ?: title,
            subtitle = subtitle,
            accountIdentifier = accountIdentifier,
            amountDuePaise = amountPaise,
            minimumDuePaise = minimumDuePaise,
            dueDateMillis = dueDateMillis,
            dueDateText = dueDateText,
            primaryTimestampMillis = dueTimestamp,
            threadId = threadId,
            status = st,
            sourceSmsIds = sourceSmsIds.split(",").mapNotNull { it.toLongOrNull() }
                .ifEmpty { listOfNotNull(sourceMessageId) },
            viaAggregators = viaAggregators.split(",").map { it.trim() }.filter { it.isNotBlank() },
            isDirectBillerSource = isDirectBillerSource,
            paidTimestampMillis = paidTimestampMillis,
            paymentConfirmationSmsId = paymentConfirmationSmsId,
        )
    }

    private fun BillReminderState.toEntity(primarySourceMsgId: Long? = null): ReminderEntity = ReminderEntity(
        id = id,
        sourceMessageId = primarySourceMsgId ?: sourceSmsIds.firstOrNull(),
        threadId = threadId,
        reminderType = "BILL",
        title = actualBillerName,
        subtitle = subtitle,
        dueDateText = dueDateText,
        dueTimestamp = dueDateMillis ?: primaryTimestampMillis,
        amountPaise = amountDuePaise,
        isCompleted = status == ReminderStatus.PAID || status == ReminderStatus.DISMISSED,
        canonicalKey = canonicalKey,
        billerCategory = billerCategory.name,
        actualBillerName = actualBillerName,
        accountIdentifier = accountIdentifier,
        minimumDuePaise = minimumDuePaise,
        dueDateMillis = dueDateMillis,
        status = status.name,
        sourceSmsIds = sourceSmsIds.joinToString(","),
        viaAggregators = viaAggregators.joinToString(", "),
        isDirectBillerSource = isDirectBillerSource,
        paidTimestampMillis = paidTimestampMillis,
        paymentConfirmationSmsId = paymentConfirmationSmsId,
    )

    private fun cancelReminderNotification(reminderId: Long) {
        val manager = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        manager.cancel((reminderId % Int.MAX_VALUE).toInt())
    }

    companion object {
        private const val TAG = "TelephonySmsRepository"
        private const val OTP_EXPIRY_MS = 10 * 60 * 1000L
        const val CURRENT_REMINDER_ENGINE_VERSION = 3
    }
}
