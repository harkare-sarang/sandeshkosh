package com.sandeshkosh.app.domain.model

data class SmsThread(
    val threadId: Long,
    val address: String,
    val normalizedSender: String = address,
    val displayName: String,
    val snippet: String,
    val lastMessageTimestamp: Long,
    val unreadCount: Int,
    val messageCount: Int,
    val category: SmsCategory,
    val lastSimSlot: SimSlot,
    val isPinned: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val isBlocked: Boolean = false,
    val hasActiveOtp: Boolean = false,
)

enum class SearchFilterChip(val label: String) {
    ALL("All"),
    HAS_OTP("Has OTP"),
    TRANSACTIONS("Transactions"),
    STARRED("Starred"),
    SIM_1("SIM 1"),
    SIM_2("SIM 2"),
}

data class SearchMessageResult(
    val messageId: Long,
    val threadId: Long,
    val address: String,
    val displayName: String,
    val body: String,
    val timestamp: Long,
    val simSlot: SimSlot,
    val category: SmsCategory,
    val isStarred: Boolean,
)

data class SmsMessage(
    val id: Long,
    val systemSmsId: Long?,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestamp: Long,
    val isIncoming: Boolean,
    val status: SmsDeliveryStatus,
    val isRead: Boolean,
    val isStarred: Boolean,
    val subscriptionId: Int,
    val simSlot: SimSlot,
    val category: SmsCategory,
    val detectedOtp: String? = null,
    val otpExpiresAt: Long? = null,
    val scheduledAt: Long? = null,
)

enum class SmsDeliveryStatus {
    RECEIVED,
    SENDING,
    SCHEDULED,
    SENT,
    DELIVERED,
    FAILED,
}
