package com.sandeshkosh.app.domain.model

import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.domain.parser.AccountType
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class FinanceSection {
    ACCOUNTS,
    CREDIT_CARDS,
    DEBIT_CARDS,
    WALLETS,
}

enum class AccountStatusLabel {
    AVBL_BAL_ON,
    LAST_TXN_ON,
}

data class DiscoveredFinanceAccount(
    val accountKey: String,
    val displayName: String,
    val accountMask: String,
    val section: FinanceSection,
    val accountType: AccountType,
    val latestBalanceOrSpentPaise: Long,
    val statusLabel: AccountStatusLabel,
    val statusDateMillis: Long,
    val hasUnreadActivity: Boolean,
    val transactionCount: Int,
) {
    val labelWithMask: String
        get() = if (accountMask.isBlank() || accountMask == "••0000") {
            displayName
        } else {
            val cleanMask = accountMask.replace("••", "XX")
            "$displayName $cleanMask"
        }
}

enum class LedgerDuration {
    ALL_TIME,
    THIS_MONTH,
    LAST_MONTH,
    LAST_7_DAYS,
    LAST_30_DAYS,
    LAST_3_MONTHS,
    CUSTOM,
}

enum class LedgerSortOrder {
    DATE_NEWEST,
    DATE_OLDEST,
    AMOUNT_HIGH_LOW,
    AMOUNT_LOW_HIGH,
}

enum class LedgerTypeFilter {
    ALL,
    DEBITS,
    CREDITS,
    REFUNDS,
    UPI,
    CARD,
    ATM,
}

data class MonthlyLedgerGroup(
    val monthYearKey: Long,
    val headerLabel: String,
    val totalDebitedPaise: Long,
    val totalCreditedPaise: Long,
    val transactions: List<FinancialTransactionEntity>,
)

/**
 * Pure JVM discovery, filtering, sorting, and Month-Year grouping engine for the Finance Passbook.
 */
object FinanceLedgerEngine {

    fun sectionForAccountType(type: AccountType): FinanceSection = when (type) {
        AccountType.SAVINGS, AccountType.EPFO -> FinanceSection.ACCOUNTS
        AccountType.CREDIT_CARD -> FinanceSection.CREDIT_CARDS
        AccountType.DEBIT_CARD -> FinanceSection.DEBIT_CARDS
        AccountType.WALLET -> FinanceSection.WALLETS
    }

    fun accountKeyFor(tx: FinancialTransactionEntity): String {
        val type = runCatching { AccountType.valueOf(tx.accountType) }.getOrDefault(AccountType.SAVINGS)
        val section = sectionForAccountType(type)
        val normBank = tx.bankName.trim().uppercase(Locale.ENGLISH)
        val normMask = if (section == FinanceSection.WALLETS && tx.accountMask == "••0000") "" else tx.accountMask
        return "${section.name}|$normBank|$normMask"
    }

    fun discoverAccounts(
        transactions: List<FinancialTransactionEntity>,
        hiddenKeys: Set<String> = emptySet(),
        unreadThreadIds: Set<Long> = emptySet(),
    ): Map<FinanceSection, List<DiscoveredFinanceAccount>> {
        if (transactions.isEmpty()) return emptyMap()
        val sorted = transactions.sortedByDescending { it.timestamp }
        val grouped = sorted.groupBy { accountKeyFor(it) }

        val discovered = grouped.mapNotNull { (key, group) ->
            if (key in hiddenKeys) return@mapNotNull null
            val latest = group.first()
            val type = runCatching { AccountType.valueOf(latest.accountType) }.getOrDefault(AccountType.SAVINGS)
            val section = sectionForAccountType(type)
            val balTx = group.firstOrNull { it.availableBalancePaise != null }
            val hasBalance = balTx?.availableBalancePaise != null
            val amount = if (type == AccountType.CREDIT_CARD) {
                balTx?.availableBalancePaise ?: group.filter { it.direction == "DEBIT" }.sumOf { it.amountPaise }
            } else {
                balTx?.availableBalancePaise ?: latest.amountPaise
            }
            val displayMask = if (latest.accountMask == "••0000") "" else latest.accountMask
            val statusLabel = if (hasBalance && type != AccountType.CREDIT_CARD) {
                AccountStatusLabel.AVBL_BAL_ON
            } else {
                AccountStatusLabel.LAST_TXN_ON
            }

            DiscoveredFinanceAccount(
                accountKey = key,
                displayName = latest.bankName,
                accountMask = displayMask,
                section = section,
                accountType = type,
                latestBalanceOrSpentPaise = amount,
                statusLabel = statusLabel,
                statusDateMillis = balTx?.timestamp ?: latest.timestamp,
                hasUnreadActivity = group.any { it.threadId in unreadThreadIds },
                transactionCount = group.size,
            )
        }.sortedByDescending { it.statusDateMillis }

        return discovered.groupBy { it.section }
    }

    fun filterAndSortTransactions(
        transactions: List<FinancialTransactionEntity>,
        accountKey: String? = null,
        selectedFilterAccounts: Set<String> = emptySet(),
        duration: LedgerDuration = LedgerDuration.ALL_TIME,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        typeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
        searchQuery: String = "",
        sortOrder: LedgerSortOrder = LedgerSortOrder.DATE_NEWEST,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<FinancialTransactionEntity> {
        var result = transactions.asSequence()

        if (!accountKey.isNullOrBlank()) {
            result = result.filter { accountKeyFor(it) == accountKey }
        } else if (selectedFilterAccounts.isNotEmpty()) {
            result = result.filter { accountKeyFor(it) in selectedFilterAccounts }
        }

        val range = resolveDurationRange(duration, customStartMillis, customEndMillis, nowMillis, timeZone)
        if (range != null) {
            result = result.filter { it.timestamp in range.first..range.second }
        }

        result = when (typeFilter) {
            LedgerTypeFilter.ALL -> result
            LedgerTypeFilter.DEBITS -> result.filter { it.direction == "DEBIT" }
            LedgerTypeFilter.CREDITS -> result.filter { it.direction == "CREDIT" }
            LedgerTypeFilter.REFUNDS -> result.filter {
                it.direction == "CREDIT" &&
                    (it.spendCategory.equals("Refund", ignoreCase = true) ||
                        it.merchantOrCounterparty.contains("refund", ignoreCase = true))
            }
            LedgerTypeFilter.UPI -> result.filter { it.paymentChannel.equals("UPI", ignoreCase = true) }
            LedgerTypeFilter.CARD -> result.filter { it.paymentChannel.equals("CARD", ignoreCase = true) }
            LedgerTypeFilter.ATM -> result.filter { it.paymentChannel.equals("ATM", ignoreCase = true) }
        }

        val cleanQuery = searchQuery.trim()
        if (cleanQuery.isNotEmpty()) {
            result = result.filter {
                it.merchantOrCounterparty.contains(cleanQuery, ignoreCase = true) ||
                    it.bankName.contains(cleanQuery, ignoreCase = true) ||
                    it.paymentChannel.contains(cleanQuery, ignoreCase = true) ||
                    it.spendCategory.contains(cleanQuery, ignoreCase = true) ||
                    (it.referenceId?.contains(cleanQuery, ignoreCase = true) == true)
            }
        }

        val comparator = when (sortOrder) {
            LedgerSortOrder.DATE_NEWEST -> compareByDescending<FinancialTransactionEntity> { it.timestamp }
            LedgerSortOrder.DATE_OLDEST -> compareBy<FinancialTransactionEntity> { it.timestamp }
            LedgerSortOrder.AMOUNT_HIGH_LOW -> compareByDescending<FinancialTransactionEntity> { it.amountPaise }
                .thenByDescending { it.timestamp }
            LedgerSortOrder.AMOUNT_LOW_HIGH -> compareBy<FinancialTransactionEntity> { it.amountPaise }
                .thenByDescending { it.timestamp }
        }
        return result.sortedWith(comparator).toList()
    }

    fun groupByMonthYear(
        transactions: List<FinancialTransactionEntity>,
        sortOrder: LedgerSortOrder = LedgerSortOrder.DATE_NEWEST,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): List<MonthlyLedgerGroup> {
        if (transactions.isEmpty()) return emptyList()
        val grouped = linkedMapOf<Long, MutableList<FinancialTransactionEntity>>()
        transactions.forEach { tx ->
            val key = MessageDateTimeFormatter.monthYearKey(tx.timestamp, timeZone)
            grouped.getOrPut(key) { mutableListOf() }.add(tx)
        }
        val entries = when (sortOrder) {
            LedgerSortOrder.DATE_OLDEST -> grouped.entries.sortedBy { it.key }
            else -> grouped.entries.sortedByDescending { it.key }
        }
        return entries.map { (monthKey, items) ->
            val firstTs = items.first().timestamp
            MonthlyLedgerGroup(
                monthYearKey = monthKey,
                headerLabel = MessageDateTimeFormatter.formatMonthYearHeader(firstTs, timeZone, locale),
                totalDebitedPaise = items.filter { it.direction == "DEBIT" && !it.isBillSettlement && !it.isInternalTransfer }.sumOf { it.amountPaise },
                totalCreditedPaise = items.filter { it.direction == "CREDIT" && !it.isInternalTransfer }.sumOf { it.amountPaise },
                transactions = items,
            )
        }
    }

    fun resolveDurationRange(
        duration: LedgerDuration,
        customStartMillis: Long?,
        customEndMillis: Long?,
        nowMillis: Long,
        timeZone: TimeZone,
    ): Pair<Long, Long>? {
        val cal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply { timeInMillis = nowMillis }
        val nowEnd = endOfDay(nowMillis, timeZone)
        return when (duration) {
            LedgerDuration.ALL_TIME -> null
            LedgerDuration.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                startOfDay(cal.timeInMillis, timeZone) to nowEnd
            }
            LedgerDuration.LAST_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, -1)
                val start = startOfDay(cal.timeInMillis, timeZone)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val end = endOfDay(cal.timeInMillis, timeZone)
                start to end
            }
            LedgerDuration.LAST_7_DAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                startOfDay(cal.timeInMillis, timeZone) to nowEnd
            }
            LedgerDuration.LAST_30_DAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, -29)
                startOfDay(cal.timeInMillis, timeZone) to nowEnd
            }
            LedgerDuration.LAST_3_MONTHS -> {
                cal.add(Calendar.MONTH, -3)
                startOfDay(cal.timeInMillis, timeZone) to nowEnd
            }
            LedgerDuration.CUSTOM -> {
                if (customStartMillis != null && customEndMillis != null) {
                    val lo = minOf(customStartMillis, customEndMillis)
                    val hi = maxOf(customStartMillis, customEndMillis)
                    startOfDay(lo, timeZone) to endOfDay(hi, timeZone)
                } else null
            }
        }
    }

    fun startOfDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun endOfDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
}
