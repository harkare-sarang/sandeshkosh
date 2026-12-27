package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsThread

@Entity(
    tableName = "sms_threads",
    indices = [
        Index(value = ["lastMessageTimestamp"]),
        Index(value = ["category", "lastMessageTimestamp"]),
        Index(value = ["normalizedSender"]),
    ]
)
data class SmsThreadEntity(
    @PrimaryKey
    val threadId: Long,
    val address: String,
    val normalizedSender: String = "",
    val displayName: String,
    val snippet: String,
    val lastMessageTimestamp: Long,
    val unreadCount: Int,
    val messageCount: Int,
    val category: SmsCategory = SmsCategory.PERSONAL,
    val lastSimSlot: Int = 0,
    val isPinned: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val isBlocked: Boolean = false,
    val hasActiveOtp: Boolean = false,
) {
    fun toDomain(): SmsThread = SmsThread(
        threadId = threadId,
        address = address,
        normalizedSender = normalizedSender.ifBlank { address },
        displayName = displayName,
        snippet = snippet,
        lastMessageTimestamp = lastMessageTimestamp,
        unreadCount = unreadCount,
        messageCount = messageCount,
        category = category,
        lastSimSlot = SimSlot.fromSlotNumber(lastSimSlot),
        isPinned = isPinned,
        isStarred = isStarred,
        isArchived = isArchived,
        isBlocked = isBlocked,
        hasActiveOtp = hasActiveOtp,
    )
}
