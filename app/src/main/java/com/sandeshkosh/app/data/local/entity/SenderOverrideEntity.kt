package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sandeshkosh.app.domain.model.SmsCategory

@Entity(tableName = "sender_overrides")
data class SenderOverrideEntity(
    @PrimaryKey
    val normalizedSender: String,
    val customCategory: SmsCategory? = null,
    val isBlocked: Boolean = false,
    val customBrandName: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
