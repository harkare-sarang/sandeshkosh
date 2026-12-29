package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stores user-entered total credit limits for Credit Cards strictly on-device in Room.
 * Preserved across Finance SMS re-indexing.
 */
@Entity(tableName = "credit_card_limits")
data class CreditCardLimitEntity(
    @PrimaryKey
    val accountKey: String,
    val manualTotalLimitPaise: Long,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)
