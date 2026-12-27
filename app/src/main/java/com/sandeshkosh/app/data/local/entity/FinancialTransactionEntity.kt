package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "financial_transactions",
    indices = [
        Index(value = ["dedupKey"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["sourceMessageId"]),
    ]
)
data class FinancialTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sourceMessageId: Long,
    val threadId: Long,
    val bankName: String,
    val accountMask: String,
    val accountType: String,
    val amountPaise: Long,
    val direction: String,
    val merchantOrCounterparty: String,
    val paymentChannel: String,
    val availableBalancePaise: Long? = null,
    val referenceId: String? = null,
    val dedupKey: String,
    val spendCategory: String,
    val timestamp: Long,
    val isBillSettlement: Boolean = false,
    val isInternalTransfer: Boolean = false,
)
