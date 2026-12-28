package com.sandeshkosh.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.domain.model.SmsCategory
import kotlinx.coroutines.flow.Flow

data class SearchMessageTuple(
    val id: Long,
    val threadId: Long,
    val address: String,
    val displayName: String,
    val body: String,
    val timestamp: Long,
    val simSlot: Int,
    val category: SmsCategory,
    val isStarred: Boolean,
)

@Dao
interface SmsMessageDao {

    @Query(
        """
        SELECT * FROM sms_messages
        WHERE threadId = :threadId AND isDeletedLocally = 0
        ORDER BY timestamp ASC, id ASC
        """
    )
    fun observeMessagesForThread(threadId: Long): Flow<List<SmsMessageEntity>>

    @Query("SELECT MAX(systemSmsId) FROM sms_messages WHERE systemSmsId IS NOT NULL")
    suspend fun getMaxSystemSmsId(): Long?

    @Query("SELECT MAX(timestamp) FROM sms_messages")
    suspend fun getMaxTimestamp(): Long?

    @Query("SELECT COUNT(*) FROM sms_messages WHERE isDeletedLocally = 0")
    fun observeTotalMessageCount(): Flow<Int>

    @Query("SELECT * FROM sms_messages WHERE isDeletedLocally = 0")
    suspend fun getAllActiveOnce(): List<SmsMessageEntity>

    @Query(
        """
        SELECT m.systemSmsId FROM sms_messages AS m
        INNER JOIN sms_threads AS t ON m.threadId = t.threadId
        WHERE m.isDeletedLocally = 0 AND m.isStarred = 0 AND t.isStarred = 0
          AND m.detectedOtp IS NOT NULL AND m.timestamp < :cutoffMs
          AND m.systemSmsId IS NOT NULL
        """
    )
    suspend fun getOldOtpSystemIdsBefore(cutoffMs: Long): List<Long>

    @Query(
        """
        UPDATE sms_messages SET isDeletedLocally = 1
        WHERE isDeletedLocally = 0 AND isStarred = 0
          AND detectedOtp IS NOT NULL AND timestamp < :cutoffMs
          AND threadId NOT IN (SELECT threadId FROM sms_threads WHERE isStarred = 1)
        """
    )
    suspend fun softDeleteOldOtpsBefore(cutoffMs: Long): Int

    @Query(
        """
        SELECT m.systemSmsId FROM sms_messages AS m
        INNER JOIN sms_threads AS t ON m.threadId = t.threadId
        WHERE m.isDeletedLocally = 0 AND m.isStarred = 0 AND t.isStarred = 0
          AND m.category = 'PROMOTIONS' AND m.timestamp < :cutoffMs
          AND m.systemSmsId IS NOT NULL
        """
    )
    suspend fun getOldPromoSystemIdsBefore(cutoffMs: Long): List<Long>

    @Query(
        """
        UPDATE sms_messages SET isDeletedLocally = 1
        WHERE isDeletedLocally = 0 AND isStarred = 0
          AND category = 'PROMOTIONS' AND timestamp < :cutoffMs
          AND threadId NOT IN (SELECT threadId FROM sms_threads WHERE isStarred = 1)
        """
    )
    suspend fun softDeleteOldPromosBefore(cutoffMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(messages: List<SmsMessageEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreSingle(message: SmsMessageEntity): Long

    @Query("SELECT * FROM sms_messages WHERE type = 6 AND scheduledAt IS NOT NULL AND isDeletedLocally = 0")
    suspend fun getPendingScheduledMessagesOnce(): List<SmsMessageEntity>

    @Query("SELECT systemSmsId FROM sms_messages WHERE threadId IN (:threadIds) AND systemSmsId IS NOT NULL")
    suspend fun getSystemIdsForThreads(threadIds: List<Long>): List<Long>

    @Query("UPDATE sms_messages SET isDeletedLocally = 1 WHERE threadId IN (:threadIds)")
    suspend fun softDeleteMessagesForThreads(threadIds: List<Long>)

    @Query("UPDATE sms_messages SET isRead = 1 WHERE threadId IN (:threadIds) AND isRead = 0")
    suspend fun markMessagesReadForThreads(threadIds: List<Long>)

    @Query("SELECT * FROM sms_messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: Long): SmsMessageEntity?

    @Query("SELECT * FROM sms_messages WHERE systemSmsId = :systemSmsId LIMIT 1")
    suspend fun getMessageBySystemSmsId(systemSmsId: Long): SmsMessageEntity?

    @Query(
        """
        SELECT COUNT(*) FROM sms_messages
        WHERE address = :address AND body = :body AND ABS(timestamp - :timestamp) <= :windowMs
          AND isDeletedLocally = 0
        """
    )
    suspend fun countMatchingRecent(address: String, body: String, timestamp: Long, windowMs: Long = 5_000L): Int

    @Query("SELECT COUNT(*) FROM sms_messages WHERE threadId = :threadId AND isRead = 0 AND isDeletedLocally = 0")
    suspend fun countUnreadForThread(threadId: Long): Int

    @Query(
        """
        SELECT m.id, m.threadId, m.address, t.displayName, m.body, m.timestamp, m.simSlot, m.category,
               (m.isStarred OR t.isStarred) AS isStarred
        FROM sms_messages AS m
        INNER JOIN sms_threads AS t ON m.threadId = t.threadId
        WHERE m.isDeletedLocally = 0
          AND t.isBlocked = 0
          AND (:keyword = '' OR LOWER(m.body) LIKE '%' || LOWER(:keyword) || '%' OR LOWER(m.address) LIKE '%' || LOWER(:keyword) || '%' OR LOWER(t.displayName) LIKE '%' || LOWER(:keyword) || '%')
          AND (:sender = '' OR LOWER(m.address) LIKE '%' || LOWER(:sender) || '%' OR LOWER(t.displayName) LIKE '%' || LOWER(:sender) || '%')
          AND (:startMillis = 0 OR m.timestamp >= :startMillis)
          AND (:endMillis = 0 OR m.timestamp <= :endMillis)
        ORDER BY m.timestamp DESC
        LIMIT :limit
        """
    )
    suspend fun searchMessagesOnce(
        keyword: String,
        sender: String,
        startMillis: Long,
        endMillis: Long,
        limit: Int,
    ): List<SearchMessageTuple>

    @Query("SELECT * FROM sms_messages WHERE threadId = :threadId AND isDeletedLocally = 0 ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestActiveMessageForThread(threadId: Long): SmsMessageEntity?

    @Query("UPDATE sms_messages SET isRead = 1 WHERE threadId = :threadId AND isRead = 0")
    suspend fun markThreadMessagesRead(threadId: Long)

    @Query("UPDATE sms_messages SET isRead = 1 WHERE id = :messageId")
    suspend fun markMessageRead(messageId: Long)

    @Query("UPDATE sms_messages SET isDeletedLocally = 1 WHERE id = :messageId")
    suspend fun softDeleteMessage(messageId: Long)

    @Query("DELETE FROM sms_messages WHERE id = :messageId AND type = 6")
    suspend fun deleteScheduledMessage(messageId: Long)

    @Query("UPDATE sms_messages SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllMessagesRead()

    @Query("UPDATE sms_messages SET type = :newType, scheduledAt = :scheduledAt, systemSmsId = COALESCE(:systemSmsId, systemSmsId) WHERE id = :localId")
    suspend fun updateMessageStatus(localId: Long, newType: Int, systemSmsId: Long? = null, scheduledAt: Long? = null)

    @Query(
        """
        UPDATE sms_messages
        SET type = :newType,
            partsTotal = :partsTotal,
            partsSucceeded = :partsSucceeded,
            partsFailed = :partsFailed,
            sendErrorCode = :sendErrorCode,
            scheduledAt = NULL
        WHERE id = :localId
        """
    )
    suspend fun updateOutgoingPartProgress(
        localId: Long,
        newType: Int,
        partsTotal: Int,
        partsSucceeded: Int,
        partsFailed: Int,
        sendErrorCode: Int?,
    )

    @Query("UPDATE sms_messages SET isStarred = NOT isStarred WHERE id = :messageId")
    suspend fun toggleMessageStar(messageId: Long)

    @Query(
        """
        UPDATE sms_messages
        SET category = :category
        WHERE threadId IN (
            SELECT threadId FROM sms_threads WHERE normalizedSender = :normalizedSender
        )
        """
    )
    suspend fun updateCategoryForNormalizedSender(normalizedSender: String, category: SmsCategory)

    @Query(
        """
        SELECT m.id, m.threadId, m.address, t.displayName, m.body, m.timestamp, m.simSlot, m.category,
               (m.isStarred OR t.isStarred) AS isStarred
        FROM sms_messages AS m
        INNER JOIN sms_threads AS t ON m.threadId = t.threadId
        INNER JOIN sms_messages_fts AS fts ON m.id = fts.docid
        WHERE fts.sms_messages_fts MATCH :ftsQuery
          AND m.isDeletedLocally = 0
          AND t.isBlocked = 0
          AND (:hasOtpOnly = 0 OR m.detectedOtp IS NOT NULL OR LOWER(m.body) LIKE '%otp%' OR LOWER(m.body) LIKE '%verification code%')
          AND (:category IS NULL OR m.category = :category)
          AND (:starredOnly = 0 OR m.isStarred = 1 OR t.isStarred = 1)
          AND (:simSlot IS NULL OR m.simSlot = :simSlot)
        ORDER BY m.timestamp DESC
        LIMIT 100
        """
    )
    fun searchMessagesFts(
        ftsQuery: String,
        hasOtpOnly: Boolean,
        category: SmsCategory?,
        starredOnly: Boolean,
        simSlot: Int?,
    ): Flow<List<SearchMessageTuple>>

    @Query(
        """
        SELECT m.id, m.threadId, m.address, t.displayName, m.body, m.timestamp, m.simSlot, m.category,
               (m.isStarred OR t.isStarred) AS isStarred
        FROM sms_messages AS m
        INNER JOIN sms_threads AS t ON m.threadId = t.threadId
        WHERE m.isDeletedLocally = 0
          AND t.isBlocked = 0
          AND (:query = '' OR m.body LIKE '%' || :query || '%' OR m.address LIKE '%' || :query || '%' OR t.displayName LIKE '%' || :query || '%')
          AND (:hasOtpOnly = 0 OR m.detectedOtp IS NOT NULL OR LOWER(m.body) LIKE '%otp%' OR LOWER(m.body) LIKE '%verification code%')
          AND (:category IS NULL OR m.category = :category)
          AND (:starredOnly = 0 OR m.isStarred = 1 OR t.isStarred = 1)
          AND (:simSlot IS NULL OR m.simSlot = :simSlot)
        ORDER BY m.timestamp DESC
        LIMIT 100
        """
    )
    fun searchMessages(
        query: String,
        hasOtpOnly: Boolean,
        category: SmsCategory?,
        starredOnly: Boolean,
        simSlot: Int?,
    ): Flow<List<SearchMessageTuple>>
}
