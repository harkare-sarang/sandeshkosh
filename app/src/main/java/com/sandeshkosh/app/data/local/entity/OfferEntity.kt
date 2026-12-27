package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "offers",
    indices = [
        Index(value = ["sourceMessageId"], unique = true),
        Index(value = ["timestamp"]),
    ]
)
data class OfferEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sourceMessageId: Long,
    val threadId: Long,
    val brand: String,
    val category: String,
    val headline: String,
    val couponCode: String? = null,
    val timestamp: Long,
)
