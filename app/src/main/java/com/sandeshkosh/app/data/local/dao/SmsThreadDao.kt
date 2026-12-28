package com.sandeshkosh.app.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sandeshkosh.app.data.local.entity.SmsThreadEntity
import com.sandeshkosh.app.domain.model.SmsCategory
import kotlinx.coroutines.flow.Flow

data class CategoryUnreadTuple(
    val category: SmsCategory,
    val unreadThreads: Int,
)

@Dao
interface SmsThreadDao {

    @Query(
        """
        SELECT * FROM sms_threads
        WHERE isArchived = 0 AND isBlocked = 0
          AND (:category IS NULL OR category = :category)
          AND (:unreadOnly = 0 OR unreadCount > 0)
          AND (:starredOnly = 0 OR isStarred = 1)
        ORDER BY isPinned DESC, lastMessageTimestamp DESC
        """
    )
    fun observeThreads(
        category: SmsCategory?,
        unreadOnly: Boolean,
        starredOnly: Boolean,
    ): Flow<List<SmsThreadEntity>>

    @Query(
        """
        SELECT * FROM sms_threads
        WHERE isArchived = 0 AND isBlocked = 0
          AND (:category IS NULL OR category = :category)
          AND (:unreadOnly = 0 OR unreadCount > 0)
          AND (:starredOnly = 0 OR isStarred = 1)
        ORDER BY isPinned DESC, lastMessageTimestamp DESC
        """
    )
    fun pagingThreads(
        category: SmsCategory?,
        unreadOnly: Boolean,
        starredOnly: Boolean,
    ): PagingSource<Int, SmsThreadEntity>

    @Query(
        """
        SELECT * FROM sms_threads
        WHERE isArchived = 1 AND isBlocked = 0
        ORDER BY lastMessageTimestamp DESC
        """
    )
    fun observeArchivedThreads(): Flow<List<SmsThreadEntity>>

    @Query("SELECT * FROM sms_threads WHERE threadId = :threadId LIMIT 1")
    fun observeThread(threadId: Long): Flow<SmsThreadEntity?>

    @Query("SELECT * FROM sms_threads WHERE threadId = :threadId LIMIT 1")
    suspend fun getThreadById(threadId: Long): SmsThreadEntity?

    @Query(
        """
        SELECT category, COUNT(*) AS unreadThreads
        FROM sms_threads
        WHERE isArchived = 0 AND isBlocked = 0 AND unreadCount > 0
        GROUP BY category
        """
    )
    fun observeUnreadCountsByCategory(): Flow<List<CategoryUnreadTuple>>

    @Query("SELECT COUNT(*) FROM sms_threads")
    suspend fun getThreadCount(): Int

    @Query("SELECT * FROM sms_threads")
    suspend fun getAllOnce(): List<SmsThreadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreads(threads: List<SmsThreadEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: SmsThreadEntity)

    @Query("UPDATE sms_threads SET unreadCount = 0 WHERE threadId = :threadId")
    suspend fun markThreadRead(threadId: Long)

    @Query("UPDATE sms_threads SET unreadCount = 1 WHERE threadId = :threadId")
    suspend fun markThreadUnread(threadId: Long)

    @Query("UPDATE sms_threads SET unreadCount = 0 WHERE threadId IN (:threadIds)")
    suspend fun markThreadsRead(threadIds: List<Long>)

    @Query("UPDATE sms_threads SET unreadCount = 0 WHERE unreadCount > 0")
    suspend fun markAllRead()

    @Query(
        """
        UPDATE sms_threads
        SET unreadCount = (
            SELECT COUNT(*) FROM sms_messages
            WHERE sms_messages.threadId = sms_threads.threadId
              AND sms_messages.isRead = 0
              AND sms_messages.isDeletedLocally = 0
        )
        WHERE threadId = :threadId
        """
    )
    suspend fun recomputeUnreadCount(threadId: Long)

    @Query("UPDATE sms_threads SET isStarred = NOT isStarred WHERE threadId = :threadId")
    suspend fun toggleStar(threadId: Long)

    @Query("UPDATE sms_threads SET isPinned = :pinned WHERE threadId IN (:threadIds)")
    suspend fun setThreadsPinned(threadIds: List<Long>, pinned: Boolean)

    @Query("UPDATE sms_threads SET isArchived = :archived WHERE threadId IN (:threadIds)")
    suspend fun setThreadsArchived(threadIds: List<Long>, archived: Boolean)

    @Query("DELETE FROM sms_threads WHERE threadId IN (:threadIds)")
    suspend fun deleteThreadsByIds(threadIds: List<Long>)

    @Query("UPDATE sms_threads SET category = :category WHERE normalizedSender = :normalizedSender")
    suspend fun updateCategoryForNormalizedSender(normalizedSender: String, category: SmsCategory)

    @Query("UPDATE sms_threads SET isBlocked = :isBlocked WHERE normalizedSender = :normalizedSender")
    suspend fun updateBlockedForNormalizedSender(normalizedSender: String, isBlocked: Boolean)

    @Query(
        """
        SELECT * FROM sms_threads
        WHERE isArchived = 0 AND isBlocked = 0
          AND (:query = '' OR displayName LIKE '%' || :query || '%' OR address LIKE '%' || :query || '%')
        ORDER BY lastMessageTimestamp DESC
        LIMIT 12
        """
    )
    fun searchMatchingThreads(query: String): Flow<List<SmsThreadEntity>>
}
