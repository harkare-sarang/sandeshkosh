package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["sourceMessageId"], unique = true),
        Index(value = ["canonicalKey"], unique = true),
        Index(value = ["isCompleted", "dueTimestamp"]),
    ]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sourceMessageId: Long? = null,
    val threadId: Long? = null,
    val reminderType: String,
    val title: String,
    val subtitle: String,
    val dueDateText: String? = null,
    val dueTimestamp: Long,
    val amountPaise: Long? = null,
    val pnrOrTrackingCode: String? = null,
    val deliveryOtp: String? = null,
    val isCompleted: Boolean = false,
    val canonicalKey: String? = null,
    val billerCategory: String? = null,
    val actualBillerName: String? = null,
    val accountIdentifier: String? = null,
    val minimumDuePaise: Long? = null,
    val dueDateMillis: Long? = null,
    val status: String = "UPCOMING",
    val sourceSmsIds: String = "",
    val viaAggregators: String = "",
    val isDirectBillerSource: Boolean = false,
    val paidTimestampMillis: Long? = null,
    val paymentConfirmationSmsId: Long? = null,
    val paidAmount: Double = 0.0,
    val paidAt: Long? = null,
) {
    fun linkedSmsCount(): Int {
        val parts = sourceSmsIds.split(",").filter { it.isNotBlank() }
        return if (parts.isNotEmpty()) parts.size else if (sourceMessageId != null) 1 else 0
    }
}
