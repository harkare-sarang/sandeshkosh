package com.sandeshkosh.app.domain.model

import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.domain.parser.AccountType
import com.sandeshkosh.app.domain.parser.TransactionDirection
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val latestTransactionDirection: TransactionDirection? = null,
    val creditLimitPaise: Long? = null,
    val latestAvailableLimitPaise: Long? = null,
    val latestAvailableLimitTimestampMillis: Long? = null,
    val creditUtilization: Float? = null,
) {
    val labelWithMask: String
        get() = if (accountMask.isBlank() || accountMask == "••0000") {
            displayName
        } else {
            val cleanMask = accountMask.replace("••", "XX")
            "$displayName $cleanMask"
        }

    val labelWithFourDots: String
        get() = if (accountMask.isBlank() || accountMask == "••0000") {
            displayName
        } else {
            val digits = accountMask.takeLast(4)
            "$displayName ••••$digits"
        }
}

data class FinanceHeroSummary(
    val netAvailableFundsPaise: Long = 0L,
    val hasAvailableBalance: Boolean = false,
    val currentMonthSpendPaise: Long = 0L,
    val monthlyBaselinePaise: Long = 0L,
    val spendProgress: Float = 0f,
    val safePercent: Int = 100,
    val weeklyDailySpendsPaise: List<Long> = List(7) { 0L },
    val upcomingBillsCount: Int = 0,
    val upcomingBillsTotalPaise: Long = 0L,
)

data class CreditCardLimitSummary(
    val effectiveTotalLimitPaise: Long?,
    val latestAvailableLimitPaise: Long?,
    val remainingLimitPaise: Long?,
    val usedLimitPaise: Long?,
    val utilizationFraction: Float?,
    val utilizationPercent: Int?,
)

enum class LedgerDuration {
    ALL_TIME,
    THIS_MONTH,
    LAST_MONTH,
    LAST_7_DAYS,
    LAST_30_DAYS,
    LAST_3_MONTHS,
    LAST_6_MONTHS,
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
    IMPS_NEFT,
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

    const val THIRD_PARTY_DISBURSEMENT_CATEGORY = "Third-Party Disbursement"
    const val INACTIVE_ACCOUNT_THRESHOLD_DAYS = 180L
    private const val REFUND_DEDUP_WINDOW_MILLIS = 48L * 3600L * 1000L

    fun sectionForAccountType(type: AccountType): FinanceSection = when (type) {
        AccountType.SAVINGS, AccountType.EPFO -> FinanceSection.ACCOUNTS
        AccountType.CREDIT_CARD -> FinanceSection.CREDIT_CARDS
        AccountType.DEBIT_CARD -> FinanceSection.DEBIT_CARDS
        AccountType.WALLET -> FinanceSection.WALLETS
    }

    /**
     * Unified instrument grouping key strictly by `(normalizedBank, last4)` so a single
     * `(bank, last4)` can never split simultaneously across `ACCOUNTS` and `CREDIT_CARDS` / `DEBIT_CARDS`.
     */
    fun accountKeyFor(tx: FinancialTransactionEntity): String {
        val normBank = tx.bankName.trim().uppercase(Locale.ENGLISH)
        val normMask = if (tx.accountMask.isBlank() || tx.accountMask == "••0000") "" else tx.accountMask
        return "$normBank|$normMask"
    }

    /**
     * Cross-message type precedence for a unified `(normalizedBank, last4)` transaction group:
     * 1. EPFO
     * 2. CREDIT_CARD (any explicit credit card message promotes the entire entity)
     * 3. DEBIT_CARD (any explicit debit card message promotes the entire entity)
     * 4. WALLET (only if all transactions in the group are wallet)
     * 5. SAVINGS (default bank account)
     */
    fun resolveCanonicalAccountType(group: List<FinancialTransactionEntity>): AccountType {
        val types = group.map {
            runCatching { AccountType.valueOf(it.accountType) }.getOrDefault(AccountType.SAVINGS)
        }
        return when {
            AccountType.EPFO in types -> AccountType.EPFO
            AccountType.CREDIT_CARD in types -> AccountType.CREDIT_CARD
            AccountType.DEBIT_CARD in types -> AccountType.DEBIT_CARD
            types.all { it == AccountType.WALLET } -> AccountType.WALLET
            else -> AccountType.SAVINGS
        }
    }

    /**
     * Reconciles third-party disbursement / refund banker messages (e.g. SBI ITR refunds):
     * - Never registers a phantom bank account under the disbursing sender.
     * - Links to an existing verified first-party account matching the last-4 mask if present,
     *   deduplicating against the receiving bank's own credit SMS (same amount + mask within ±48h).
     * - Drops unmatched disbursements from the Finance passbook (they remain in Inbox Transactions).
     */
    fun reconcileTransactions(
        transactions: List<FinancialTransactionEntity>,
    ): List<FinancialTransactionEntity> {
        if (transactions.isEmpty()) return emptyList()
        val (disbursements, firstParty) = transactions.partition {
            it.spendCategory == THIRD_PARTY_DISBURSEMENT_CATEGORY
        }
        if (disbursements.isEmpty()) return firstParty

        val maskToBank = firstParty
            .filter { it.accountMask.isNotBlank() && it.accountMask != "••0000" }
            .sortedByDescending { it.timestamp }
            .associate { it.accountMask to it.bankName }

        val resolvedDisbursements = disbursements.mapNotNull { tx ->
            val mask = tx.accountMask
            if (mask.isBlank() || mask == "••0000") return@mapNotNull null
            val targetBank = maskToBank[mask] ?: return@mapNotNull null

            val isDuplicateOfReceivingBankCredit = firstParty.any { other ->
                other.accountMask == mask &&
                    other.direction == TransactionDirection.CREDIT.name &&
                    other.amountPaise == tx.amountPaise &&
                    abs(other.timestamp - tx.timestamp) <= REFUND_DEDUP_WINDOW_MILLIS
            }
            if (isDuplicateOfReceivingBankCredit) return@mapNotNull null

            tx.copy(
                bankName = targetBank,
                spendCategory = "Refund",
            )
        }

        return firstParty + resolvedDisbursements
    }

    fun discoverAccounts(
        transactions: List<FinancialTransactionEntity>,
        hiddenKeys: Set<String> = emptySet(),
        unreadThreadIds: Set<Long> = emptySet(),
        manualLimitsByAccountKey: Map<String, Long> = emptyMap(),
    ): Map<FinanceSection, List<DiscoveredFinanceAccount>> {
        val reconciled = reconcileTransactions(transactions)
        if (reconciled.isEmpty()) return emptyMap()

        // Reconcile or drop numberless (••0000) bank alerts per normalized bank
        val byBank = reconciled.groupBy { it.bankName.trim().uppercase(Locale.ENGLISH) }

        val normalizedTransactions = mutableListOf<FinancialTransactionEntity>()
        for ((_, group) in byBank) {
            val isPureWallet = group.all {
                runCatching { AccountType.valueOf(it.accountType) }.getOrDefault(AccountType.SAVINGS) == AccountType.WALLET
            }
            if (isPureWallet) {
                normalizedTransactions.addAll(group)
                continue
            }
            val (numberless, numbered) = group.partition {
                it.accountMask.isBlank() || it.accountMask == "••0000"
            }
            normalizedTransactions.addAll(numbered)
            if (numberless.isEmpty()) continue

            val distinctMasks = numbered.map { it.accountMask }.distinct()
            when {
                distinctMasks.size == 1 -> {
                    val singleMask = distinctMasks.first()
                    normalizedTransactions.addAll(numberless.map { it.copy(accountMask = singleMask) })
                }
                distinctMasks.size >= 2 -> {
                    // Drop orphan numberless alerts when multiple numbered accounts exist for the bank
                }
                else -> {
                    // No numbered accounts: keep only if EPFO or an explicit available balance exists
                    val hasTrueBalance = numberless.any {
                        it.availableBalancePaise != null || it.accountType == AccountType.EPFO.name
                    }
                    if (hasTrueBalance) {
                        normalizedTransactions.addAll(numberless)
                    }
                }
            }
        }

        if (normalizedTransactions.isEmpty()) return emptyMap()
        val sorted = normalizedTransactions.sortedByDescending { it.timestamp }
        val grouped = sorted.groupBy { accountKeyFor(it) }

        val discovered = grouped.mapNotNull { (key, group) ->
            if (key in hiddenKeys) return@mapNotNull null
            val latest = group.first()
            val type = resolveCanonicalAccountType(group)
            val section = sectionForAccountType(type)
            val balTx = group.firstOrNull { it.availableBalancePaise != null }
            val hasBalance = balTx?.availableBalancePaise != null
            val totalCardDebits = if (type == AccountType.CREDIT_CARD) {
                group.filter { it.direction == "DEBIT" }.sumOf { it.amountPaise }
            } else {
                0L
            }
            val latestAvlLimit = if (type == AccountType.CREDIT_CARD) {
                balTx?.availableBalancePaise?.takeIf { it > 0L }
            } else {
                null
            }
            val manualLimit = if (type == AccountType.CREDIT_CARD) {
                manualLimitsByAccountKey[key]?.takeIf { it > 0L }
            } else {
                null
            }
            // Never fabricate Spend + AvlLimit when no explicit total limit is set
            val limitSummary = if (type == AccountType.CREDIT_CARD) {
                computeCreditCardLimitSummary(
                    manualTotalLimitPaise = manualLimit,
                    parsedTotalLimitPaise = null,
                    latestAvailableLimitPaise = latestAvlLimit,
                    currentCycleSpendPaise = totalCardDebits,
                )
            } else {
                null
            }
            val amount = if (type == AccountType.CREDIT_CARD) {
                totalCardDebits.takeIf { it > 0L } ?: latest.amountPaise
            } else {
                balTx?.availableBalancePaise ?: latest.amountPaise
            }
            val displayMask = if (latest.accountMask == "••0000") "" else latest.accountMask
            val statusLabel = if (hasBalance && type != AccountType.CREDIT_CARD) {
                AccountStatusLabel.AVBL_BAL_ON
            } else {
                AccountStatusLabel.LAST_TXN_ON
            }
            val latestDirection = runCatching { TransactionDirection.valueOf(latest.direction) }.getOrNull()

            DiscoveredFinanceAccount(
                accountKey = key,
                displayName = latest.bankName,
                accountMask = displayMask,
                section = section,
                accountType = type,
                latestBalanceOrSpentPaise = amount,
                statusLabel = statusLabel,
                statusDateMillis = if (type == AccountType.CREDIT_CARD) latest.timestamp else (balTx?.timestamp ?: latest.timestamp),
                hasUnreadActivity = group.any { it.threadId in unreadThreadIds },
                transactionCount = group.size,
                latestTransactionDirection = latestDirection,
                creditLimitPaise = limitSummary?.effectiveTotalLimitPaise,
                latestAvailableLimitPaise = latestAvlLimit,
                latestAvailableLimitTimestampMillis = if (latestAvlLimit != null) balTx?.timestamp else null,
                creditUtilization = limitSummary?.utilizationFraction,
            )
        }.sortedByDescending { it.statusDateMillis }

        return discovered.groupBy { it.section }
    }

    /**
     * Splits accounts into (active, inactive) based on whether they had activity
     * within the last [inactiveDays] days (default 180 days / ~6 months).
     */
    fun partitionByActivity(
        accounts: List<DiscoveredFinanceAccount>,
        nowMillis: Long = System.currentTimeMillis(),
        inactiveDays: Long = INACTIVE_ACCOUNT_THRESHOLD_DAYS,
    ): Pair<List<DiscoveredFinanceAccount>, List<DiscoveredFinanceAccount>> {
        val cutoffMillis = nowMillis - inactiveDays * 24L * 60L * 60L * 1000L
        return accounts.partition { it.statusDateMillis >= cutoffMillis }
    }

    private const val ACTIVE_BILL_PAST_DAYS = 15L
    private const val ACTIVE_BILL_FUTURE_DAYS = 45L

    private val NON_STATEMENT_MANDATE_REGEX = Regex(
        "(?i)\\b(?:azure|microsoft|netflix|spotify|apple|google\\s+(?:play|one|cloud)|amazon\\s+prime|hotstar|youtube|swiggy|zomato|standing\\s+instruction|e[-\\s]?mandate|si\\s+hub|auto[-\\s]?debit|pre[-\\s]?debit|subscription|recurring)\\b"
    )

    /**
     * Checks whether a bill reminder falls within the active rolling window
     * (overdue up to 15 days ago through upcoming 45 days ahead) so stale months-old
     * reminders never clutter Finance or Credit Card Statement Due banners.
     */
    fun isWithinActiveBillWindow(
        reminder: ReminderEntity,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val due = reminder.dueDateMillis ?: reminder.dueTimestamp
        if (due <= 0L) return false
        val minMillis = nowMillis - ACTIVE_BILL_PAST_DAYS * 86_400_000L
        val maxMillis = nowMillis + ACTIVE_BILL_FUTURE_DAYS * 86_400_000L
        return due in minMillis..maxMillis
    }

    /**
     * Ensures merchant recurring e-mandates (e.g. Microsoft Azure ₹116.34) are never
     * misattributed as a bank's Credit Card Statement Bill.
     */
    fun isTrueCreditCardStatementBill(reminder: ReminderEntity): Boolean {
        val hay = "${reminder.title} ${reminder.subtitle} ${reminder.actualBillerName.orEmpty()}"
        if (NON_STATEMENT_MANDATE_REGEX.containsMatchIn(hay)) return false
        val isCcCategory = reminder.billerCategory.equals("CREDIT_CARD", ignoreCase = true)
        val hasCcStatementCue = hay.contains("credit card", ignoreCase = true) ||
            hay.contains("statement", ignoreCase = true) ||
            hay.contains("total due", ignoreCase = true) ||
            hay.contains("min due", ignoreCase = true)
        return isCcCategory || hasCcStatementCue
    }

    /**
     * Computes Hero Summary aggregates (net available funds, monthly spend gauge vs trailing
     * average baseline, 7-day capsule spend series, and upcoming unpaid bills) purely from
     * local Room entities.
     */
    fun computeHeroSummary(
        transactions: List<FinancialTransactionEntity>,
        sections: Map<FinanceSection, List<DiscoveredFinanceAccount>>,
        upcomingReminders: List<ReminderEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): FinanceHeroSummary {
        val bankAccounts = sections[FinanceSection.ACCOUNTS].orEmpty()
        val (activeAccounts, _) = partitionByActivity(bankAccounts, nowMillis = nowMillis)
        val balanceAccounts = activeAccounts.filter { it.statusLabel == AccountStatusLabel.AVBL_BAL_ON }
        val netFunds = balanceAccounts.sumOf { it.latestBalanceOrSpentPaise }

        val spendDebits = reconcileTransactions(transactions).filter {
            it.direction == TransactionDirection.DEBIT.name && !it.isInternalTransfer && !it.isBillSettlement
        }

        val currentMonthKey = MessageDateTimeFormatter.monthYearKey(nowMillis, timeZone)
        val byMonth = spendDebits.groupBy { MessageDateTimeFormatter.monthYearKey(it.timestamp, timeZone) }
        val currentMonthSpend = byMonth[currentMonthKey].orEmpty().sumOf { it.amountPaise }

        val priorMonthTotals = byMonth
            .filterKeys { it < currentMonthKey }
            .entries
            .sortedByDescending { it.key }
            .take(3)
            .map { entry -> entry.value.sumOf { it.amountPaise } }
            .filter { it > 0L }

        val baseline = when {
            priorMonthTotals.isNotEmpty() -> priorMonthTotals.sum() / priorMonthTotals.size
            currentMonthSpend > 0L -> (currentMonthSpend * 1.25).toLong()
            else -> 100_000L
        }.coerceAtLeast(1L)

        val spendProgress = (currentMonthSpend.toFloat() / baseline.toFloat()).coerceIn(0f, 1f)
        val safePercent = ((1f - spendProgress) * 100f).roundToInt().coerceIn(0, 100)

        // 7-day rolling spend bucketed by Monday (0) .. Sunday (6)
        val sevenDaysAgo = nowMillis - 7L * 24L * 60L * 60L * 1000L
        val dailyBuckets = LongArray(7)
        val cal = Calendar.getInstance(timeZone, Locale.ENGLISH)
        for (tx in spendDebits) {
            if (tx.timestamp in sevenDaysAgo..nowMillis) {
                cal.timeInMillis = tx.timestamp
                val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2 .. Sat=7
                val monBasedIndex = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
                if (monBasedIndex in 0..6) {
                    dailyBuckets[monBasedIndex] += tx.amountPaise
                }
            }
        }

        val upcomingBills = upcomingReminders.filter {
            !it.isCompleted &&
                !it.status.equals("PAID", ignoreCase = true) &&
                (it.reminderType.equals("BILL", ignoreCase = true) || !it.billerCategory.isNullOrBlank()) &&
                isWithinActiveBillWindow(it, nowMillis)
        }
        val billsTotalPaise = upcomingBills.sumOf { it.amountPaise ?: 0L }

        return FinanceHeroSummary(
            netAvailableFundsPaise = netFunds,
            hasAvailableBalance = balanceAccounts.isNotEmpty(),
            currentMonthSpendPaise = currentMonthSpend,
            monthlyBaselinePaise = baseline,
            spendProgress = spendProgress,
            safePercent = safePercent,
            weeklyDailySpendsPaise = dailyBuckets.toList(),
            upcomingBillsCount = upcomingBills.size,
            upcomingBillsTotalPaise = billsTotalPaise,
        )
    }

    /**
     * Computes Credit Card utilization without fabricating Total Limit from `Spend + AvlLimit`.
     */
    fun computeCreditCardLimitSummary(
        manualTotalLimitPaise: Long?,
        parsedTotalLimitPaise: Long?,
        latestAvailableLimitPaise: Long?,
        currentCycleSpendPaise: Long,
    ): CreditCardLimitSummary {
        val effectiveTotal = manualTotalLimitPaise?.takeIf { it > 0L }
            ?: parsedTotalLimitPaise?.takeIf { it > 0L }
        val cleanAvl = latestAvailableLimitPaise?.takeIf { it >= 0L }
        if (effectiveTotal == null) {
            return CreditCardLimitSummary(
                effectiveTotalLimitPaise = null,
                latestAvailableLimitPaise = cleanAvl,
                remainingLimitPaise = cleanAvl,
                usedLimitPaise = null,
                utilizationFraction = null,
                utilizationPercent = null,
            )
        }
        val remaining = cleanAvl?.coerceIn(0L, effectiveTotal)
            ?: (effectiveTotal - currentCycleSpendPaise).coerceAtLeast(0L)
        val used = (effectiveTotal - remaining).coerceAtLeast(0L)
        val fraction = (used.toDouble() / effectiveTotal.toDouble()).toFloat().coerceIn(0f, 1f)
        val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
        return CreditCardLimitSummary(
            effectiveTotalLimitPaise = effectiveTotal,
            latestAvailableLimitPaise = cleanAvl,
            remainingLimitPaise = remaining,
            usedLimitPaise = used,
            utilizationFraction = fraction,
            utilizationPercent = percent,
        )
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
            LedgerTypeFilter.IMPS_NEFT -> result.filter {
                it.paymentChannel.equals("IMPS", ignoreCase = true) ||
                    it.paymentChannel.equals("NEFT", ignoreCase = true) ||
                    it.paymentChannel.equals("RTGS", ignoreCase = true)
            }
            LedgerTypeFilter.CARD -> result.filter { it.paymentChannel.equals("CARD", ignoreCase = true) }
            LedgerTypeFilter.ATM -> result.filter {
                it.paymentChannel.equals("ATM", ignoreCase = true) ||
                    it.paymentChannel.equals("BILLPAY", ignoreCase = true) ||
                    it.isBillSettlement
            }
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
            LedgerDuration.LAST_6_MONTHS -> {
                cal.add(Calendar.MONTH, -6)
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
