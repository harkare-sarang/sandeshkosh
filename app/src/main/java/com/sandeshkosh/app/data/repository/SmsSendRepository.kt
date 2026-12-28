package com.sandeshkosh.app.data.repository

import android.Manifest
import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.dao.SmsThreadDao
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.local.entity.SmsThreadEntity
import com.sandeshkosh.app.data.worker.ScheduledSmsWorker
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.parser.SmsClassifier
import com.sandeshkosh.app.telephony.DefaultSmsRoleHelper
import com.sandeshkosh.app.telephony.SimInfoProvider
import com.sandeshkosh.app.telephony.SmsSentReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class OutgoingPartState(
    val currentType: Int,
    val partsTotal: Int,
    val partsSucceeded: Int,
    val partsFailed: Int,
    val sendErrorCode: Int?,
)

/**
 * Pure-JVM state machine for single-part and multipart SMS delivery callbacks.
 * Guarantees:
 * - Transitions to TYPE_SENT ONLY when `partsSucceeded == partsTotal` and `partsFailed == 0`.
 * - Any failed part transitions immediately to TYPE_FAILED.
 * - Subsequent `RESULT_OK` callbacks NEVER overwrite an already-FAILED message.
 */
object OutgoingMultipartTracker {

    fun applyPartResult(
        current: OutgoingPartState,
        partSucceeded: Boolean,
        errorCode: Int?,
        totalPartsFromIntent: Int,
    ): OutgoingPartState {
        val total = maxOf(current.partsTotal, totalPartsFromIntent).coerceAtLeast(1)
        val newSucceeded = if (partSucceeded) current.partsSucceeded + 1 else current.partsSucceeded
        val newFailed = if (!partSucceeded) current.partsFailed + 1 else current.partsFailed
        val resolvedError = if (!partSucceeded) (current.sendErrorCode ?: errorCode ?: -1) else current.sendErrorCode

        val nextType = when {
            current.currentType == SmsMessageEntity.TYPE_FAILED || newFailed > 0 -> SmsMessageEntity.TYPE_FAILED
            newSucceeded >= total -> SmsMessageEntity.TYPE_SENT
            else -> SmsMessageEntity.TYPE_OUTBOX
        }

        return OutgoingPartState(
            currentType = nextType,
            partsTotal = total,
            partsSucceeded = newSucceeded,
            partsFailed = newFailed,
            sendErrorCode = resolvedError,
        )
    }
}

@Singleton
class SmsSendRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val threadDao: SmsThreadDao,
    private val messageDao: SmsMessageDao,
    private val smsClassifier: SmsClassifier,
    private val simInfoProvider: SimInfoProvider,
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
) {
    private val sendStatusMutex = Mutex()

    suspend fun updateSentMessageStatus(
        localMessageId: Long,
        success: Boolean,
        errorCode: Int? = null,
        partIndex: Int = 0,
        totalParts: Int = 1,
    ) = withContext(Dispatchers.IO) {
        sendStatusMutex.withLock {
            val msg = messageDao.getMessageById(localMessageId) ?: return@withLock
            val updated = OutgoingMultipartTracker.applyPartResult(
                current = OutgoingPartState(
                    currentType = msg.type,
                    partsTotal = msg.partsTotal,
                    partsSucceeded = msg.partsSucceeded,
                    partsFailed = msg.partsFailed,
                    sendErrorCode = msg.sendErrorCode,
                ),
                partSucceeded = success,
                errorCode = errorCode,
                totalPartsFromIntent = totalParts,
            )

            messageDao.updateOutgoingPartProgress(
                localId = localMessageId,
                newType = updated.currentType,
                partsTotal = updated.partsTotal,
                partsSucceeded = updated.partsSucceeded,
                partsFailed = updated.partsFailed,
                sendErrorCode = updated.sendErrorCode,
            )

            if (updated.currentType == SmsMessageEntity.TYPE_SENT || updated.currentType == SmsMessageEntity.TYPE_FAILED) {
                val providerType = if (updated.currentType == SmsMessageEntity.TYPE_SENT) {
                    Telephony.Sms.MESSAGE_TYPE_SENT
                } else {
                    Telephony.Sms.MESSAGE_TYPE_FAILED
                }
                updateSystemSmsType(msg.systemSmsId, providerType)
            }
        }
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

    suspend fun sendScheduledSmsNow(
        messageId: Long,
        isFinalAttempt: Boolean = false,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val msg = messageDao.getMessageById(messageId)
                ?: throw IllegalStateException("Scheduled message $messageId not found")
            if (msg.type != SmsMessageEntity.TYPE_QUEUED) return@runCatching messageId

            val now = System.currentTimeMillis()
            val smsManager = resolveSmsManager(msg.subscriptionId)
            val parts = smsManager.divideMessage(msg.body)
            val partsTotal = parts.size.coerceAtLeast(1)

            val systemSmsId = msg.systemSmsId ?: insertIntoSystemOutbox(
                address = msg.address,
                body = msg.body,
                timestamp = now,
                subscriptionId = msg.subscriptionId,
            )

            messageDao.updateMessageStatus(
                localId = msg.id,
                newType = SmsMessageEntity.TYPE_OUTBOX,
                systemSmsId = systemSmsId,
                scheduledAt = null,
            )
            messageDao.updateOutgoingPartProgress(
                localId = msg.id,
                newType = SmsMessageEntity.TYPE_OUTBOX,
                partsTotal = partsTotal,
                partsSucceeded = 0,
                partsFailed = 0,
                sendErrorCode = null,
            )

            try {
                dispatchSmsViaManager(
                    smsManager = smsManager,
                    address = msg.address,
                    body = msg.body,
                    parts = parts,
                    localMessageId = msg.id,
                )
            } catch (t: Throwable) {
                if (isFinalAttempt) {
                    messageDao.updateOutgoingPartProgress(
                        localId = msg.id,
                        newType = SmsMessageEntity.TYPE_FAILED,
                        partsTotal = partsTotal,
                        partsSucceeded = 0,
                        partsFailed = 1,
                        sendErrorCode = -1,
                    )
                    updateSystemSmsType(systemSmsId, Telephony.Sms.MESSAGE_TYPE_FAILED)
                } else {
                    // Revert to TYPE_QUEUED so ScheduledSmsWorker retry can re-attempt cleanly
                    messageDao.updateMessageStatus(
                        localId = msg.id,
                        newType = SmsMessageEntity.TYPE_QUEUED,
                        systemSmsId = systemSmsId,
                        scheduledAt = msg.scheduledAt ?: now,
                    )
                }
                throw t
            }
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

            val smsManager = resolveSmsManager(subscriptionId)
            val parts = smsManager.divideMessage(body)
            val partsTotal = parts.size.coerceAtLeast(1)

            // Outbox-first: insert into Telephony.Sms.Outbox BEFORE calling SmsManager
            val systemSmsId = insertIntoSystemOutbox(
                address = address,
                body = body,
                timestamp = now,
                subscriptionId = subscriptionId,
            )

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
                    partsTotal = partsTotal,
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
                    unreadCount = currentThread?.unreadCount ?: 0,
                    messageCount = (currentThread?.messageCount ?: 0) + 1,
                    category = currentThread?.category ?: SmsCategory.PERSONAL,
                    lastSimSlot = simSlot.slotNumber,
                    isPinned = currentThread?.isPinned ?: false,
                    isStarred = currentThread?.isStarred ?: false,
                    isBlocked = currentThread?.isBlocked ?: false,
                )
            )

            try {
                dispatchSmsViaManager(
                    smsManager = smsManager,
                    address = address,
                    body = body,
                    parts = parts,
                    localMessageId = localId,
                )
            } catch (t: Throwable) {
                messageDao.updateOutgoingPartProgress(
                    localId = localId,
                    newType = SmsMessageEntity.TYPE_FAILED,
                    partsTotal = partsTotal,
                    partsSucceeded = 0,
                    partsFailed = 1,
                    sendErrorCode = -1,
                )
                updateSystemSmsType(systemSmsId, Telephony.Sms.MESSAGE_TYPE_FAILED)
                throw t
            }
            localId
        }
    }

    private fun insertIntoSystemOutbox(
        address: String,
        body: String,
        timestamp: Long,
        subscriptionId: Int,
    ): Long? {
        if (!defaultSmsRoleHelper.isDefaultSmsApp() || !hasSmsPermissions()) return null
        return runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestamp)
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX)
                if (subscriptionId > 0) {
                    put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
                }
            }
            val insertedUri = context.contentResolver.insert(Telephony.Sms.Outbox.CONTENT_URI, values)
            insertedUri?.lastPathSegment?.toLongOrNull()
        }.getOrNull()
    }

    private fun updateSystemSmsType(systemSmsId: Long?, newProviderType: Int) {
        if (systemSmsId == null || systemSmsId <= 0L) return
        if (!defaultSmsRoleHelper.isDefaultSmsApp() || !hasSmsPermissions()) return
        runCatching {
            val uri = ContentUris.withAppendedId(Telephony.Sms.CONTENT_URI, systemSmsId)
            val values = ContentValues().apply {
                put(Telephony.Sms.TYPE, newProviderType)
            }
            context.contentResolver.update(uri, values, null, null)
        }
    }

    private fun dispatchSmsViaManager(
        smsManager: SmsManager,
        address: String,
        body: String,
        parts: ArrayList<String>,
        localMessageId: Long,
    ) {
        if (parts.size > 1) {
            val sentIntents = ArrayList<PendingIntent>(parts.size)
            for (partIndex in parts.indices) {
                sentIntents.add(createPartPendingIntent(localMessageId, partIndex, parts.size))
            }
            smsManager.sendMultipartTextMessage(address, null, parts, sentIntents, null)
        } else {
            val sentIntent = createPartPendingIntent(localMessageId, 0, 1)
            smsManager.sendTextMessage(address, null, body, sentIntent, null)
        }
    }

    private fun createPartPendingIntent(
        localMessageId: Long,
        partIndex: Int,
        totalParts: Int,
    ): PendingIntent {
        val requestCode = ((localMessageId * 31L) + partIndex).toInt()
        val intent = Intent(context, SmsSentReceiver::class.java).apply {
            action = SmsSentReceiver.ACTION_SMS_SENT
            data = Uri.parse("sandeshkosh://sms/$localMessageId/part/$partIndex")
            putExtra(SmsSentReceiver.EXTRA_LOCAL_MESSAGE_ID, localMessageId)
            putExtra(SmsSentReceiver.EXTRA_PART_INDEX, partIndex)
            putExtra(SmsSentReceiver.EXTRA_TOTAL_PARTS, totalParts)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun hasSmsPermissions(): Boolean =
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
}
