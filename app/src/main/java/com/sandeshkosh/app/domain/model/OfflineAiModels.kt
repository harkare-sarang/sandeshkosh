package com.sandeshkosh.app.domain.model

import kotlinx.serialization.Serializable

enum class HardwareBackend {
    AUTO_GPU_TO_CPU,
    CPU_ONLY;

    companion object {
        fun fromStored(raw: String?): HardwareBackend =
            entries.firstOrNull { it.name == raw } ?: AUTO_GPU_TO_CPU
    }
}

@Serializable
enum class OfflineModelTier {
    BALANCED,
    LIGHTWEIGHT,
    FLAGSHIP,
    CUSTOM,
}

@Serializable
data class OfflineModelSpec(
    val id: String,
    val displayName: String,
    val sizeLabel: String,
    val approxSizeBytes: Long,
    val ramGuidance: String,
    val capabilityNote: String,
    val fileName: String,
    val downloadUrl: String = "",
    val tier: OfflineModelTier = OfflineModelTier.CUSTOM,
    val isCustom: Boolean = false,
)

data class OfflineModelStatus(
    val spec: OfflineModelSpec,
    val isInstalled: Boolean,
    val isRecommended: Boolean,
    val isActive: Boolean,
    val localPath: String?,
    val actualSizeBytes: Long,
)

data class BillCardItem(
    val reminderId: Long,
    val biller: String,
    val accountMask: String?,
    val amountPaise: Long?,
    val dueDateText: String,
    val status: String,
    val sourceSmsId: Long?,
    val threadId: Long?,
)

data class TxCardItem(
    val id: Long,
    val sourceSmsId: Long,
    val threadId: Long,
    val merchant: String,
    val amountPaise: Long,
    val direction: String,
    val accountName: String,
    val accountMask: String,
    val timestamp: Long,
    val paymentMode: String,
)

data class BreakdownRowItem(
    val label: String,
    val totalPaise: Long,
    val count: Int,
)

data class BalanceCardItem(
    val accountKey: String,
    val accountLabel: String,
    val balancePaise: Long,
    val asOfTimestamp: Long,
)

data class SmsSearchCardItem(
    val messageId: Long,
    val threadId: Long,
    val sender: String,
    val snippet: String,
    val timestamp: Long,
)

sealed interface AgentCardPayload {
    data class BillsSummaryCard(
        val rangeLabel: String,
        val billCount: Int,
        val totalAmountPaise: Long,
        val paidAmountPaise: Long,
        val dueAmountPaise: Long,
        val bills: List<BillCardItem>,
    ) : AgentCardPayload

    data class TransactionsCard(
        val title: String,
        val accountLabel: String,
        val rangeLabel: String,
        val totalDebitPaise: Long,
        val totalCreditPaise: Long,
        val averagePaise: Long,
        val count: Int,
        val transactions: List<TxCardItem>,
    ) : AgentCardPayload

    data class SpendingBreakdownCard(
        val title: String,
        val rangeLabel: String,
        val grandTotalPaise: Long,
        val groupBy: String,
        val rows: List<BreakdownRowItem>,
    ) : AgentCardPayload

    data class PeriodComparisonCard(
        val labelA: String,
        val labelB: String,
        val totalAPaise: Long,
        val totalBPaise: Long,
        val deltaPaise: Long,
        val percentChange: Double,
        val subject: String,
    ) : AgentCardPayload

    data class BalancesCard(
        val accounts: List<BalanceCardItem>,
    ) : AgentCardPayload

    data class BiometricLockCard(
        val pendingQuery: String,
    ) : AgentCardPayload

    data class MessagesSearchCard(
        val keyword: String,
        val items: List<SmsSearchCardItem>,
    ) : AgentCardPayload
}
