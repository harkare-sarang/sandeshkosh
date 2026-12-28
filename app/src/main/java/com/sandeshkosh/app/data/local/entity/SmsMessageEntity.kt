package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsDeliveryStatus
import com.sandeshkosh.app.domain.model.SmsMessage

@Entity(
    tableName = "sms_messages",
    indices = [
        Index(value = ["systemSmsId"], unique = true),
        Index(value = ["threadId", "timestamp"]),
        Index(value = ["timestamp"]),
    ]
)
data class SmsMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val systemSmsId: Long? = null,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestamp: Long,
    val type: Int,
    val isRead: Boolean,
    val isStarred: Boolean = false,
    val subscriptionId: Int = -1,
    val simSlot: Int = 0,
    val category: SmsCategory = SmsCategory.PERSONAL,
    val detectedOtp: String? = null,
    val otpExpiresAt: Long? = null,
    val scheduledAt: Long? = null,
    val isDeletedLocally: Boolean = false,
    val partsTotal: Int = 1,
    val partsSucceeded: Int = 0,
    val partsFailed: Int = 0,
    val sendErrorCode: Int? = null,
) {
    fun toDomain(): SmsMessage = SmsMessage(
        id = id,
        systemSmsId = systemSmsId,
        threadId = threadId,
        address = address,
        body = body,
        timestamp = timestamp,
        isIncoming = type == TYPE_INBOX,
        status = when (type) {
            TYPE_INBOX -> SmsDeliveryStatus.RECEIVED
            TYPE_SENT -> SmsDeliveryStatus.SENT
            TYPE_FAILED -> SmsDeliveryStatus.FAILED
            TYPE_QUEUED -> if (scheduledAt != null) SmsDeliveryStatus.SCHEDULED else SmsDeliveryStatus.SENDING
            TYPE_OUTBOX -> SmsDeliveryStatus.SENDING
            else -> SmsDeliveryStatus.SENT
        },
        isRead = isRead,
        isStarred = isStarred,
        subscriptionId = subscriptionId,
        simSlot = SimSlot.fromSlotNumber(simSlot),
        category = category,
        detectedOtp = detectedOtp,
        otpExpiresAt = otpExpiresAt,
        scheduledAt = scheduledAt,
    )

    companion object {
        const val TYPE_INBOX = 1
        const val TYPE_SENT = 2
        const val TYPE_DRAFT = 3
        const val TYPE_OUTBOX = 4
        const val TYPE_FAILED = 5
        const val TYPE_QUEUED = 6
    }
}
