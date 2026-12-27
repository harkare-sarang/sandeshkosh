package com.sandeshkosh.app.data.repository

import android.content.Context
import android.net.Uri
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
    val version: Int = 1,
    val exportedAt: Long,
    val threads: List<VaultThreadRecord>,
    val messages: List<VaultMessageRecord>,
    val overrides: List<VaultOverrideRecord>,
    val reminders: List<VaultReminderRecord>,
)

data class VaultRestoreSummary(
    val threadsRestored: Int,
    val messagesRestored: Int,
    val overridesRestored: Int,
)

@Singleton
class VaultBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SandeshKoshDatabase,
    private val threadDao: SmsThreadDao,
    private val messageDao: SmsMessageDao,
    private val senderOverrideDao: SenderOverrideDao,
    private val reminderDao: ReminderDao,
    private val preferences: UserPreferencesDataStore,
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

                val plainJson = VaultCrypto.decrypt(encryptedBytes, passphrase).toString(Charsets.UTF_8)
                val payload = json.decodeFromString<SkVaultPayload>(plainJson)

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

                    val threads = payload.threads.map { t ->
                        SmsThreadEntity(
                            threadId = t.threadId,
                            address = t.address,
                            normalizedSender = t.normalizedSender,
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
                    threadDao.upsertThreads(threads)

                    val messages = payload.messages.map { m ->
                        SmsMessageEntity(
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
                            category = runCatching { SmsCategory.valueOf(m.category) }.getOrDefault(SmsCategory.PERSONAL),
                            detectedOtp = m.detectedOtp,
                        )
                    }
                    messageDao.insertIgnore(messages)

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
                    threadsRestored = payload.threads.size,
                    messagesRestored = payload.messages.size,
                    overridesRestored = payload.overrides.size,
                )
            }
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
        return VaultCrypto.encrypt(jsonBytes, passphrase)
    }
}
