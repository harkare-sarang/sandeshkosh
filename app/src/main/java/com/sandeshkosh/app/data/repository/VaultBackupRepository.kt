package com.sandeshkosh.app.data.repository

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import androidx.room.withTransaction
import com.sandeshkosh.app.data.local.SandeshKoshDatabase
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SenderOverrideDao
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.dao.SmsThreadDao
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.local.entity.SenderOverrideEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.local.entity.SmsThreadEntity
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.security.VaultCrypto
import com.sandeshkosh.app.telephony.DefaultSmsRoleHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class VaultThreadRecord(
    val threadId: Long,
    val address: String,
    val normalizedSender: String,
    val displayName: String,
    val snippet: String,
    val lastMessageTimestamp: Long,
    val unreadCount: Int,
    val messageCount: Int,
    val category: String,
    val lastSimSlot: Int,
    val isPinned: Boolean,
    val isStarred: Boolean,
    val isArchived: Boolean,
    val isBlocked: Boolean,
)

@Serializable
data class VaultMessageRecord(
    val systemSmsId: Long?,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestamp: Long,
    val type: Int,
    val isRead: Boolean,
    val isStarred: Boolean,
    val subscriptionId: Int,
    val simSlot: Int,
    val category: String,
    val detectedOtp: String?,
)

@Serializable
data class VaultOverrideRecord(
    val normalizedSender: String,
    val customCategory: String?,
    val isBlocked: Boolean,
    val customBrandName: String?,
    val updatedAt: Long,
)

@Serializable
data class VaultReminderRecord(
    val reminderType: String,
    val title: String,
    val subtitle: String,
    val dueDateText: String?,
    val dueTimestamp: Long,
    val amountPaise: Long?,
    val pnrOrTrackingCode: String?,
    val isCompleted: Boolean,
    val canonicalKey: String? = null,
    val status: String? = null,
)

@Serializable
data class SkVaultPayload(
    val version: Int = 2,
    val exportedAt: Long,
    val threads: List<VaultThreadRecord>,
    val messages: List<VaultMessageRecord>,
    val overrides: List<VaultOverrideRecord>,
    val reminders: List<VaultReminderRecord>,
)

data class VaultRestoreSummary(
    val restoredCount: Int,
    val skippedDuplicatesCount: Int,
    val failedCount: Int,
    val threadsRestored: Int = 0,
    val messagesRestored: Int = restoredCount,
    val overridesRestored: Int = 0,
)

data class MessageIdentityKey(
    val normalizedSenderAddress: String,
    val timestampMillis: Long,
    val messageType: Int,
    val body: String,
)

data class RestorePlanResult(
    val threadsToUpsert: List<SmsThreadEntity>,
    val messagesToInsert: List<SmsMessageEntity>,
    val skippedDuplicatesCount: Int,
    val failedCount: Int,
)

/**
 * Pure-JVM cross-device restore planner that remaps `threadId` by normalized sender
 * and deduplicates messages by `(normalizedSenderAddress, timestampMillis, messageType, body)`,
 * never reusing colliding `systemSmsId` or `threadId` values from another device.
 */
object CrossDeviceRestorePlanner {

    fun normalizeSenderAddress(rawAddress: String): String {
        val trimmed = rawAddress.trim()
        val digits = trimmed.filter { it.isDigit() }
        return if (digits.length >= 10 && trimmed.all { it.isDigit() || it in setOf('+', '-', ' ', '(', ')') }) {
            digits.takeLast(10)
        } else {
            trimmed.uppercase()
        }
    }

    fun identityOf(address: String, timestamp: Long, type: Int, body: String): MessageIdentityKey =
        MessageIdentityKey(
            normalizedSenderAddress = normalizeSenderAddress(address),
            timestampMillis = timestamp,
            messageType = type,
            body = body,
        )

    fun plan(
        payload: SkVaultPayload,
        existingThreads: List<SmsThreadEntity>,
        existingMessages: List<SmsMessageEntity>,
        resolveLocalThreadId: (address: String, normalizedSender: String) -> Long,
        insertIntoSystemProvider: ((SmsMessageEntity) -> Pair<Long?, Long?>)? = null,
    ): RestorePlanResult {
        val existingIdentities = existingMessages
            .map { identityOf(it.address, it.timestamp, it.type, it.body) }
            .toMutableSet()

        val threadsBySender = existingThreads
            .associateBy { normalizeSenderAddress(it.address).ifBlank { it.normalizedSender.uppercase() } }
            .toMutableMap()

        var nextSyntheticThreadId = (existingThreads.maxOfOrNull { it.threadId } ?: 0L) + 1L
        val backupThreadIdToLocal = mutableMapOf<Long, Long>()
        val backupThreadBySender = payload.threads.associateBy {
            normalizeSenderAddress(it.address).ifBlank { it.normalizedSender.uppercase() }
        }

        fun getOrAllocateThreadId(address: String, normalizedSender: String): Long {
            threadsBySender[normalizedSender]?.let { return it.threadId }
            val resolved = resolveLocalThreadId(address, normalizedSender)
            val finalId = if (resolved > 0L) resolved else nextSyntheticThreadId++
            return finalId
        }

        payload.threads.forEach { t ->
            val normSender = normalizeSenderAddress(t.address).ifBlank { t.normalizedSender.uppercase() }
            val localThreadId = getOrAllocateThreadId(t.address, normSender)
            backupThreadIdToLocal[t.threadId] = localThreadId
            if (!threadsBySender.containsKey(normSender)) {
                threadsBySender[normSender] = SmsThreadEntity(
                    threadId = localThreadId,
                    address = t.address,
                    normalizedSender = t.normalizedSender.ifBlank { normSender },
                    displayName = t.displayName,
                    snippet = t.snippet,
                    lastMessageTimestamp = t.lastMessageTimestamp,
                    unreadCount = t.unreadCount,
                    messageCount = t.messageCount,
                    category = runCatching { SmsCategory.valueOf(t.category) }.getOrDefault(SmsCategory.PERSONAL),
                    lastSimSlot = t.lastSimSlot,
                    isPinned = t.isPinned,
                    isStarred = t.isStarred,
                    isArchived = t.isArchived,
                    isBlocked = t.isBlocked,
                )
            }
        }

        val messagesToInsert = mutableListOf<SmsMessageEntity>()
        val touchedThreadIds = mutableSetOf<Long>()
        var skippedDuplicates = 0
        var failedCount = 0

        for (m in payload.messages) {
            val normSender = normalizeSenderAddress(m.address)
            val idKey = identityOf(m.address, m.timestamp, m.type, m.body)
            if (idKey in existingIdentities) {
                skippedDuplicates++
                continue
            }

            var targetThreadId = backupThreadIdToLocal[m.threadId]
                ?: threadsBySender[normSender]?.threadId
                ?: getOrAllocateThreadId(m.address, normSender)

            val draftEntity = SmsMessageEntity(
                systemSmsId = null, // Never reuse backup systemSmsId on target device
                threadId = targetThreadId,
                address = m.address,
                body = m.body,
                timestamp = m.timestamp,
                type = m.type,
                isRead = m.isRead,
                isStarred = m.isStarred,
                subscriptionId = m.subscriptionId,
                simSlot = m.simSlot,
                category = runCatching { SmsCategory.valueOf(m.category) }.getOrDefault(SmsCategory.PERSONAL),
                detectedOtp = m.detectedOtp,
            )

            val finalEntity = if (insertIntoSystemProvider != null) {
                runCatching {
                    val (assignedSysId, assignedThreadId) = insertIntoSystemProvider(draftEntity)
                    if (assignedThreadId != null && assignedThreadId > 0L) {
                        targetThreadId = assignedThreadId
                    }
                    draftEntity.copy(
                        systemSmsId = assignedSysId,
                        threadId = targetThreadId,
                    )
                }.getOrElse {
                    failedCount++
                    null
                }
            } else {
                draftEntity
            }

            if (finalEntity != null) {
                existingIdentities.add(idKey)
                messagesToInsert.add(finalEntity)
                touchedThreadIds.add(finalEntity.threadId)

                val existingThread = threadsBySender[normSender]
                val backupMeta = backupThreadBySender[normSender]
                if (existingThread == null) {
                    threadsBySender[normSender] = SmsThreadEntity(
                        threadId = finalEntity.threadId,
                        address = m.address,
                        normalizedSender = normSender,
                        displayName = backupMeta?.displayName ?: m.address,
                        snippet = m.body,
                        lastMessageTimestamp = m.timestamp,
                        unreadCount = if (m.isRead) 0 else 1,
                        messageCount = 1,
                        category = finalEntity.category,
                        lastSimSlot = m.simSlot,
                        isPinned = backupMeta?.isPinned ?: false,
                        isStarred = backupMeta?.isStarred ?: m.isStarred,
                        isArchived = backupMeta?.isArchived ?: false,
                        isBlocked = backupMeta?.isBlocked ?: false,
                    )
                } else {
                    val isNewer = m.timestamp >= existingThread.lastMessageTimestamp
                    threadsBySender[normSender] = existingThread.copy(
                        threadId = finalEntity.threadId,
                        snippet = if (isNewer) m.body else existingThread.snippet,
                        lastMessageTimestamp = maxOf(existingThread.lastMessageTimestamp, m.timestamp),
                        unreadCount = existingThread.unreadCount + if (m.isRead) 0 else 1,
                        messageCount = existingThread.messageCount + 1,
                    )
                }
            }
        }

        val threadsToUpsert = threadsBySender.values.filter {
            it.threadId in touchedThreadIds || existingThreads.none { ex -> ex.threadId == it.threadId }
        }

        return RestorePlanResult(
            threadsToUpsert = threadsToUpsert,
            messagesToInsert = messagesToInsert,
            skippedDuplicatesCount = skippedDuplicates,
            failedCount = failedCount,
        )
    }
}

@Singleton
class VaultBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SandeshKoshDatabase,
    private val threadDao: SmsThreadDao,
    private val messageDao: SmsMessageDao,
    private val senderOverrideDao: SenderOverrideDao,
    private val reminderDao: ReminderDao,
    private val preferences: UserPreferencesDataStore,
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun exportEncryptedVault(targetUri: Uri, passphrase: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encryptedBytes = buildEncryptedBytes(passphrase)
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(encryptedBytes)
                } ?: throw IllegalStateException("Unable to open output stream")

                val now = System.currentTimeMillis()
                preferences.setLastBackupTimestamp(now)
                encryptedBytes.size
            }
        }

    suspend fun createShareableVaultFile(passphrase: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encryptedBytes = buildEncryptedBytes(passphrase)
                val backupDir = File(context.cacheDir, "vault_exports").apply { mkdirs() }
                val outFile = File(backupDir, "sandeshkosh_backup_${System.currentTimeMillis()}.skvault")
                outFile.writeBytes(encryptedBytes)
                preferences.setLastBackupTimestamp(System.currentTimeMillis())
                outFile
            }
        }

    suspend fun restoreFromEncryptedVault(sourceUri: Uri, passphrase: String): Result<VaultRestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encryptedBytes = context.contentResolver.openInputStream(sourceUri)?.use {
                    it.readBytes()
                } ?: throw IllegalStateException("Unable to read .skvault file")

                val plainJson = withContext(Dispatchers.Default) {
                    VaultCrypto.decrypt(encryptedBytes, passphrase).toString(Charsets.UTF_8)
                }
                val payload = json.decodeFromString<SkVaultPayload>(plainJson)

                val existingThreads = threadDao.getAllOnce()
                val existingMessages = messageDao.getAllActiveOnce()
                val isDefaultApp = defaultSmsRoleHelper.isDefaultSmsApp()

                val providerInsert: ((SmsMessageEntity) -> Pair<Long?, Long?>)? = if (isDefaultApp) {
                    { msg ->
                        val values = ContentValues().apply {
                            put(Telephony.Sms.ADDRESS, msg.address)
                            put(Telephony.Sms.BODY, msg.body)
                            put(Telephony.Sms.DATE, msg.timestamp)
                            put(Telephony.Sms.TYPE, msg.type)
                            put(Telephony.Sms.READ, if (msg.isRead) 1 else 0)
                            put(Telephony.Sms.THREAD_ID, msg.threadId)
                        }
                        val insertedUri = context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
                        val sysId = insertedUri?.let { runCatching { ContentUris.parseId(it) }.getOrNull() }
                        val resolvedTid = if (sysId != null && sysId > 0L) {
                            queryThreadIdForSystemSms(sysId) ?: msg.threadId
                        } else {
                            msg.threadId
                        }
                        sysId to resolvedTid
                    }
                } else {
                    null
                }

                var nextFallbackThreadId = (existingThreads.maxOfOrNull { it.threadId } ?: 0L) + 1L
                val plan = CrossDeviceRestorePlanner.plan(
                    payload = payload,
                    existingThreads = existingThreads,
                    existingMessages = existingMessages,
                    resolveLocalThreadId = { address, _ ->
                        if (isDefaultApp) {
                            runCatching { Telephony.Threads.getOrCreateThreadId(context, address) }
                                .getOrElse { nextFallbackThreadId++ }
                        } else {
                            nextFallbackThreadId++
                        }
                    },
                    insertIntoSystemProvider = providerInsert,
                )

                var insertedCount = 0
                var failedCount = plan.failedCount
                database.withTransaction {
                    payload.overrides.forEach { ov ->
                        senderOverrideDao.upsert(
                            SenderOverrideEntity(
                                normalizedSender = ov.normalizedSender,
                                customCategory = ov.customCategory?.let {
                                    runCatching { SmsCategory.valueOf(it) }.getOrNull()
                                },
                                isBlocked = ov.isBlocked,
                                customBrandName = ov.customBrandName,
                                updatedAt = ov.updatedAt,
                            )
                        )
                    }

                    if (plan.threadsToUpsert.isNotEmpty()) {
                        threadDao.upsertThreads(plan.threadsToUpsert)
                    }

                    if (plan.messagesToInsert.isNotEmpty()) {
                        val rowIds = messageDao.insertIgnore(plan.messagesToInsert)
                        rowIds.forEach { rowId ->
                            if (rowId > 0L) insertedCount++ else failedCount++
                        }
                    }

                    val reminders = payload.reminders.map { r ->
                        ReminderEntity(
                            reminderType = r.reminderType,
                            title = r.title,
                            subtitle = r.subtitle,
                            dueDateText = r.dueDateText,
                            dueTimestamp = r.dueTimestamp,
                            amountPaise = r.amountPaise,
                            pnrOrTrackingCode = r.pnrOrTrackingCode,
                            isCompleted = r.isCompleted,
                            canonicalKey = r.canonicalKey,
                            status = r.status ?: if (r.isCompleted) "PAID" else "UPCOMING",
                        )
                    }
                    reminderDao.insertIgnore(reminders)
                }

                VaultRestoreSummary(
                    restoredCount = insertedCount,
                    skippedDuplicatesCount = plan.skippedDuplicatesCount,
                    failedCount = failedCount,
                    threadsRestored = plan.threadsToUpsert.size,
                    messagesRestored = insertedCount,
                    overridesRestored = payload.overrides.size,
                )
            }
        }

    private fun queryThreadIdForSystemSms(systemSmsId: Long): Long? {
        return runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms.THREAD_ID),
                "${Telephony.Sms._ID} = ?",
                arrayOf(systemSmsId.toString()),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }.getOrNull()
    }

    private suspend fun buildEncryptedBytes(passphrase: String): ByteArray {
        val threads = threadDao.getAllOnce().map { t ->
            VaultThreadRecord(
                threadId = t.threadId,
                address = t.address,
                normalizedSender = t.normalizedSender,
                displayName = t.displayName,
                snippet = t.snippet,
                lastMessageTimestamp = t.lastMessageTimestamp,
                unreadCount = t.unreadCount,
                messageCount = t.messageCount,
                category = t.category.name,
                lastSimSlot = t.lastSimSlot,
                isPinned = t.isPinned,
                isStarred = t.isStarred,
                isArchived = t.isArchived,
                isBlocked = t.isBlocked,
            )
        }
        val messages = messageDao.getAllActiveOnce().map { m ->
            VaultMessageRecord(
                systemSmsId = m.systemSmsId,
                threadId = m.threadId,
                address = m.address,
                body = m.body,
                timestamp = m.timestamp,
                type = m.type,
                isRead = m.isRead,
                isStarred = m.isStarred,
                subscriptionId = m.subscriptionId,
                simSlot = m.simSlot,
                category = m.category.name,
                detectedOtp = m.detectedOtp,
            )
        }
        val overrides = senderOverrideDao.getAllOnce().map { o ->
            VaultOverrideRecord(
                normalizedSender = o.normalizedSender,
                customCategory = o.customCategory?.name,
                isBlocked = o.isBlocked,
                customBrandName = o.customBrandName,
                updatedAt = o.updatedAt,
            )
        }
        val reminders = reminderDao.getAllOnce().map { r ->
            VaultReminderRecord(
                reminderType = r.reminderType,
                title = r.title,
                subtitle = r.subtitle,
                dueDateText = r.dueDateText,
                dueTimestamp = r.dueTimestamp,
                amountPaise = r.amountPaise,
                pnrOrTrackingCode = r.pnrOrTrackingCode,
                isCompleted = r.isCompleted,
                canonicalKey = r.canonicalKey,
                status = r.status,
            )
        }

        val payload = SkVaultPayload(
            exportedAt = System.currentTimeMillis(),
            threads = threads,
            messages = messages,
            overrides = overrides,
            reminders = reminders,
        )
        val jsonBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        return withContext(Dispatchers.Default) {
            VaultCrypto.encrypt(jsonBytes, passphrase)
        }
    }
}
