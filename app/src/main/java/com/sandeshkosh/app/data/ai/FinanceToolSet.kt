package com.sandeshkosh.app.data.ai

import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import com.sandeshkosh.app.data.local.dao.FinancialTransactionDao
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.AgentCardPayload
import com.sandeshkosh.app.domain.model.BalanceCardItem
import com.sandeshkosh.app.domain.model.BillCardItem
import com.sandeshkosh.app.domain.model.BreakdownRowItem
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.SmsSearchCardItem
import com.sandeshkosh.app.domain.model.TxCardItem
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import kotlin.math.roundToLong

/**
 * Room-SQLite backed ToolSet for both LiteRT-LM tool calling and the deterministic fast-path.
 * Performs 100% of INR arithmetic in integer paise inside Kotlin/SQLite—never in the LLM.
 */
class FinanceToolSet(
    private val transactionDao: FinancialTransactionDao,
    private val reminderDao: ReminderDao,
    private val messageDao: SmsMessageDao,
    private val securityState: AgentSessionSecurityState,
    private val isBiometricLockRequired: suspend () -> Boolean,
) : ToolSet {

    @Inject
    constructor(
        transactionDao: FinancialTransactionDao,
        reminderDao: ReminderDao,
        messageDao: SmsMessageDao,
        preferences: UserPreferencesDataStore,
        securityState: AgentSessionSecurityState,
    ) : this(
        transactionDao = transactionDao,
        reminderDao = reminderDao,
        messageDao = messageDao,
        securityState = securityState,
        isBiometricLockRequired = { preferences.isBiometricLockRequired() },
    )

    private val collectedCards = mutableListOf<AgentCardPayload>()
    private var currentTurnQuery: String = ""

    fun beginTurn(userQuery: String) {
        synchronized(collectedCards) {
            collectedCards.clear()
            currentTurnQuery = userQuery
        }
    }

    fun drainCards(): List<AgentCardPayload> = synchronized(collectedCards) {
        val copy = collectedCards.toList()
        collectedCards.clear()
        copy
    }

    private fun recordCard(card: AgentCardPayload) {
        synchronized(collectedCards) {
            collectedCards.add(card)
        }
    }

    @Tool(description = "Query financial transactions from local SQLite with optional date range (YYYY-MM-DD), merchant, account mask/name, account type, transaction direction (DEBIT/CREDIT), payment mode (UPI/CARD/ATM), amount bounds in INR, sort order, and limit.")
    fun queryTransactions(
        @ToolParam(description = "Start date inclusive in YYYY-MM-DD format, optional") startDate: String? = null,
        @ToolParam(description = "End date inclusive in YYYY-MM-DD format, optional") endDate: String? = null,
        @ToolParam(description = "Merchant or payee name substring, optional") merchant: String? = null,
        @ToolParam(description = "Bank name or last 4 digits mask (e.g. HDFC or 6651), optional") accountMask: String? = null,
        @ToolParam(description = "Account type: SAVINGS, CREDIT_CARD, DEBIT_CARD, WALLET, EPFO, optional") accountType: String? = null,
        @ToolParam(description = "Transaction direction: DEBIT or CREDIT, optional") txnType: String? = null,
        @ToolParam(description = "Payment mode: UPI, CARD, ATM, NEFT, IMPS, optional") paymentMode: String? = null,
        @ToolParam(description = "Minimum amount in INR, optional") minAmount: Double? = null,
        @ToolParam(description = "Maximum amount in INR, optional") maxAmount: Double? = null,
        @ToolParam(description = "Sort order: DATE_DESC, DATE_ASC, AMOUNT_DESC, AMOUNT_ASC") sortBy: String? = null,
        @ToolParam(description = "Maximum rows to return in JSON (default 25)") limit: Int? = null,
    ): String = runBlocking {
        val allTx = transactionDao.getAllOnce()
        val startMs = parseIsoDateStart(startDate)
        val endMs = parseIsoDateEnd(endDate)
        val minPaise = minAmount?.let { (it * 100.0).roundToLong() }
        val maxPaise = maxAmount?.let { (it * 100.0).roundToLong() }

        var filtered = allTx.asSequence()
        if (startMs != null) filtered = filtered.filter { it.timestamp >= startMs }
        if (endMs != null) filtered = filtered.filter { it.timestamp <= endMs }
        if (!merchant.isNullOrBlank()) {
            val q = merchant.trim()
            filtered = filtered.filter {
                it.merchantOrCounterparty.contains(q, ignoreCase = true) ||
                    it.spendCategory.contains(q, ignoreCase = true)
            }
        }
        if (!accountMask.isNullOrBlank()) {
            val m = accountMask.trim()
            filtered = filtered.filter {
                it.accountMask.contains(m, ignoreCase = true) ||
                    it.bankName.contains(m, ignoreCase = true)
            }
        }
        if (!accountType.isNullOrBlank()) {
            filtered = filtered.filter { it.accountType.equals(accountType.trim(), ignoreCase = true) }
        }
        if (!txnType.isNullOrBlank()) {
            filtered = filtered.filter { it.direction.equals(txnType.trim(), ignoreCase = true) }
        }
        if (!paymentMode.isNullOrBlank()) {
            filtered = filtered.filter { it.paymentChannel.equals(paymentMode.trim(), ignoreCase = true) }
        }
        if (minPaise != null) filtered = filtered.filter { it.amountPaise >= minPaise }
        if (maxPaise != null) filtered = filtered.filter { it.amountPaise <= maxPaise }

        val sorted = when (sortBy?.uppercase(Locale.ENGLISH)) {
            "DATE_ASC" -> filtered.sortedBy { it.timestamp }
            "AMOUNT_DESC" -> filtered.sortedByDescending { it.amountPaise }
            "AMOUNT_ASC" -> filtered.sortedBy { it.amountPaise }
            else -> filtered.sortedByDescending { it.timestamp }
        }.toList()

        val totalDebitPaise = sorted.filter { it.direction == "DEBIT" }.sumOf { it.amountPaise }
        val totalCreditPaise = sorted.filter { it.direction == "CREDIT" }.sumOf { it.amountPaise }
        val avgPaise = if (sorted.isNotEmpty()) sorted.sumOf { it.amountPaise } / sorted.size else 0L
        val rowLimit = (limit ?: 25).coerceIn(1, 100)

        val cardTitle = merchant?.takeIf { it.isNotBlank() }
            ?: txnType?.uppercase(Locale.ENGLISH)?.takeIf { it.isNotBlank() }
            ?: "Transactions"
        val accountLabel = accountMask?.takeIf { it.isNotBlank() } ?: "All Accounts"
        val rangeLabel = formatRangeLabel(startDate, endDate)

        recordCard(
            AgentCardPayload.TransactionsCard(
                title = cardTitle,
                accountLabel = accountLabel,
                rangeLabel = rangeLabel,
                totalDebitPaise = totalDebitPaise,
                totalCreditPaise = totalCreditPaise,
                averagePaise = avgPaise,
                count = sorted.size,
                transactions = sorted.map { it.toCardItem() },
            )
        )

        buildJsonObject {
            put("currency", "INR")
            put("transactionCount", sorted.size)
            put("totalDebit", formatInrFromPaise(totalDebitPaise))
            put("totalCredit", formatInrFromPaise(totalCreditPaise))
            put("averageAmount", formatInrFromPaise(avgPaise))
            put("transactions", buildJsonArray {
                sorted.take(rowLimit).forEach { tx ->
                    add(buildJsonObject {
                        put("id", tx.id)
                        put("sourceSmsId", tx.sourceMessageId)
                        put("merchant", tx.merchantOrCounterparty)
                        put("amount", formatInrFromPaise(tx.amountPaise))
                        put("type", tx.direction)
                        put("accountName", tx.bankName)
                        put("accountMask", tx.accountMask)
                        put("dateTime", MessageDateTimeFormatter.formatFinanceTimestamp(tx.timestamp))
                        put("paymentMode", tx.paymentChannel)
                    })
                }
            })
        }.toString()
    }

    @Tool(description = "Aggregate spending or credit totals grouped by MERCHANT, ACCOUNT, MONTH, or PAYMENT_MODE over an optional YYYY-MM-DD date range.")
    fun getSpendingSummary(
        @ToolParam(description = "Start date YYYY-MM-DD, optional") startDate: String? = null,
        @ToolParam(description = "End date YYYY-MM-DD, optional") endDate: String? = null,
        @ToolParam(description = "Grouping key: MERCHANT, ACCOUNT, MONTH, or PAYMENT_MODE") groupBy: String? = "MERCHANT",
        @ToolParam(description = "Filter direction: DEBIT or CREDIT (default DEBIT)") txnType: String? = "DEBIT",
    ): String = runBlocking {
        val allTx = transactionDao.getAllOnce()
        val startMs = parseIsoDateStart(startDate)
        val endMs = parseIsoDateEnd(endDate)
        val targetDir = txnType?.takeIf { it.isNotBlank() }?.uppercase(Locale.ENGLISH) ?: "DEBIT"
        val normalizedGroup = groupBy?.trim()?.uppercase(Locale.ENGLISH) ?: "MERCHANT"

        val filtered = allTx.filter { tx ->
            (startMs == null || tx.timestamp >= startMs) &&
                (endMs == null || tx.timestamp <= endMs) &&
                tx.direction.equals(targetDir, ignoreCase = true)
        }

        val grouped = filtered.groupBy { tx ->
            when (normalizedGroup) {
                "ACCOUNT" -> "${tx.bankName} ${tx.accountMask}".trim()
                "MONTH" -> MessageDateTimeFormatter.formatMonthYearHeader(tx.timestamp)
                "PAYMENT_MODE" -> tx.paymentChannel.ifBlank { "OTHER" }
                else -> tx.merchantOrCounterparty.ifBlank { tx.spendCategory }
            }
        }

        val rows = grouped.map { (label, list) ->
            BreakdownRowItem(
                label = label,
                totalPaise = list.sumOf { it.amountPaise },
                count = list.size,
            )
        }.sortedByDescending { it.totalPaise }

        val grandTotalPaise = rows.sumOf { it.totalPaise }
        val rangeLabel = formatRangeLabel(startDate, endDate)

        recordCard(
            AgentCardPayload.SpendingBreakdownCard(
                title = "Top $normalizedGroup ($targetDir)",
                rangeLabel = rangeLabel,
                grandTotalPaise = grandTotalPaise,
                groupBy = normalizedGroup,
                rows = rows.take(10),
            )
        )

        buildJsonObject {
            put("currency", "INR")
            put("groupBy", normalizedGroup)
            put("txnType", targetDir)
            put("grandTotal", formatInrFromPaise(grandTotalPaise))
            put("groups", buildJsonArray {
                rows.take(15).forEach { row ->
                    add(buildJsonObject {
                        put("label", row.label)
                        put("total", formatInrFromPaise(row.totalPaise))
                        put("count", row.count)
                    })
                }
            })
        }.toString()
    }

    @Tool(description = "Query deduplicated bill reminders (electricity, mobile, broadband, credit card, etc.) with optional date range and status (ALL, UPCOMING, PAID, OVERDUE).")
    fun queryBills(
        @ToolParam(description = "Start date YYYY-MM-DD, optional") startDate: String? = null,
        @ToolParam(description = "End date YYYY-MM-DD, optional") endDate: String? = null,
        @ToolParam(description = "Biller name or category substring (e.g. electricity, airtel, credit card), optional") billerOrCategory: String? = null,
        @ToolParam(description = "Status filter: ALL, UPCOMING, PAID, OVERDUE") status: String? = "ALL",
    ): String = runBlocking {
        val allReminders = reminderDao.getAllOnce().filter { it.reminderType == "BILL" }
        val startMs = parseIsoDateStart(startDate)
        val endMs = parseIsoDateEnd(endDate)
        val statusFilter = status?.trim()?.uppercase(Locale.ENGLISH)?.takeIf { it.isNotBlank() } ?: "ALL"
        val billerQuery = billerOrCategory?.trim().orEmpty()

        val matched = allReminders.filter { r ->
            val effectiveTs = r.dueTimestamp
            val inRange = (startMs == null || effectiveTs >= startMs) && (endMs == null || effectiveTs <= endMs)
            val matchesBiller = billerQuery.isBlank() ||
                r.title.contains(billerQuery, ignoreCase = true) ||
                r.actualBillerName.orEmpty().contains(billerQuery, ignoreCase = true) ||
                r.billerCategory.orEmpty().contains(billerQuery, ignoreCase = true) ||
                r.subtitle.contains(billerQuery, ignoreCase = true)
            val matchesStatus = when (statusFilter) {
                "ALL" -> true
                "PAID" -> r.status == "PAID" || r.isCompleted
                "UPCOMING" -> !r.isCompleted && r.status != "PAID"
                "OVERDUE" -> r.status == "OVERDUE" && !r.isCompleted
                else -> r.status.equals(statusFilter, ignoreCase = true)
            }
            inRange && matchesBiller && matchesStatus
        }.sortedByDescending { it.dueTimestamp }

        val paidBills = matched.filter { it.status == "PAID" || it.isCompleted }
        val dueBills = matched.filter { it.status != "PAID" && !it.isCompleted }
        val totalPaise = matched.sumOf { it.amountPaise ?: 0L }
        val paidPaise = paidBills.sumOf { it.amountPaise ?: 0L }
        val duePaise = dueBills.sumOf { it.amountPaise ?: 0L }
        val rangeLabel = formatRangeLabel(startDate, endDate)

        recordCard(
            AgentCardPayload.BillsSummaryCard(
                rangeLabel = rangeLabel,
                billCount = matched.size,
                totalAmountPaise = totalPaise,
                paidAmountPaise = paidPaise,
                dueAmountPaise = duePaise,
                bills = matched.map { it.toBillCardItem() },
            )
        )

        buildJsonObject {
            put("currency", "INR")
            put("billCount", matched.size)
            put("totalAmount", formatInrFromPaise(totalPaise))
            put("paidAmount", formatInrFromPaise(paidPaise))
            put("dueAmount", formatInrFromPaise(duePaise))
            put("bills", buildJsonArray {
                matched.take(25).forEach { r ->
                    add(buildJsonObject {
                        put("biller", r.actualBillerName.orEmpty().ifBlank { r.title })
                        put("accountMask", r.accountIdentifier ?: "")
                        put("amount", r.amountPaise?.let { formatInrFromPaise(it) } ?: "N/A")
                        put("dueDate", r.dueDateText ?: MessageDateTimeFormatter.formatShortDate(r.dueTimestamp))
                        put("status", if (r.isCompleted || r.status == "PAID") "PAID" else r.status)
                        put("sourceSmsId", r.sourceMessageId ?: 0L)
                    })
                }
            })
        }.toString()
    }

    @Tool(description = "Get bill payment history by cross-referencing paid bills and matching debit ledger transactions for a biller or utility category (e.g. electricity, airtel, credit card) over a date range.")
    fun getBillPaymentHistory(
        @ToolParam(description = "Biller or category substring (e.g. electricity, broadband, credit card), optional") billerOrCategory: String? = null,
        @ToolParam(description = "Start date YYYY-MM-DD, optional") startDate: String? = null,
        @ToolParam(description = "End date YYYY-MM-DD, optional") endDate: String? = null,
    ): String = runBlocking {
        val startMs = parseIsoDateStart(startDate)
        val endMs = parseIsoDateEnd(endDate)
        val query = billerOrCategory?.trim().orEmpty()

        val paidBills = reminderDao.getAllOnce().filter { r ->
            r.reminderType == "BILL" && (r.status == "PAID" || r.isCompleted) &&
                (startMs == null || (r.paidTimestampMillis ?: r.dueTimestamp) >= startMs) &&
                (endMs == null || (r.paidTimestampMillis ?: r.dueTimestamp) <= endMs) &&
                (query.isBlank() ||
                    r.title.contains(query, ignoreCase = true) ||
                    r.actualBillerName.orEmpty().contains(query, ignoreCase = true) ||
                    r.billerCategory.orEmpty().contains(query, ignoreCase = true))
        }

        val matchingTxns = transactionDao.getAllOnce().filter { tx ->
            tx.direction == "DEBIT" &&
                (startMs == null || tx.timestamp >= startMs) &&
                (endMs == null || tx.timestamp <= endMs) &&
                (if (query.isBlank()) {
                    tx.spendCategory.equals("Utilities", ignoreCase = true) ||
                        tx.spendCategory.equals("Bills", ignoreCase = true) ||
                        tx.merchantOrCounterparty.contains("bill", ignoreCase = true) ||
                        tx.merchantOrCounterparty.contains("electric", ignoreCase = true) ||
                        tx.merchantOrCounterparty.contains("airtel", ignoreCase = true) ||
                        tx.merchantOrCounterparty.contains("jio", ignoreCase = true)
                } else {
                    tx.merchantOrCounterparty.contains(query, ignoreCase = true) ||
                        tx.spendCategory.contains(query, ignoreCase = true) ||
                        tx.bankName.contains(query, ignoreCase = true)
                })
        }.sortedByDescending { it.timestamp }

        val paidFromBills = paidBills.sumOf { it.amountPaise ?: 0L }
        val paidFromTxns = matchingTxns.sumOf { it.amountPaise }
        val totalPaise = if (matchingTxns.isNotEmpty()) paidFromTxns else paidFromBills
        val rangeLabel = formatRangeLabel(startDate, endDate)

        if (paidBills.isNotEmpty()) {
            recordCard(
                AgentCardPayload.BillsSummaryCard(
                    rangeLabel = rangeLabel,
                    billCount = paidBills.size,
                    totalAmountPaise = paidFromBills,
                    paidAmountPaise = paidFromBills,
                    dueAmountPaise = 0L,
                    bills = paidBills.map { it.toBillCardItem() },
                )
            )
        }
        if (matchingTxns.isNotEmpty()) {
            recordCard(
                AgentCardPayload.TransactionsCard(
                    title = if (query.isBlank()) "Bill Payments" else "$query Payments",
                    accountLabel = "All Accounts",
                    rangeLabel = rangeLabel,
                    totalDebitPaise = paidFromTxns,
                    totalCreditPaise = 0L,
                    averagePaise = paidFromTxns / matchingTxns.size,
                    count = matchingTxns.size,
                    transactions = matchingTxns.map { it.toCardItem() },
                )
            )
        }

        buildJsonObject {
            put("currency", "INR")
            put("paidBillCount", paidBills.size)
            put("ledgerPaymentCount", matchingTxns.size)
            put("totalPaid", formatInrFromPaise(totalPaise))
        }.toString()
    }

    @Tool(description = "Compare spending totals between two date ranges (Period A vs Period B in YYYY-MM-DD), optionally filtered by merchant or category.")
    fun comparePeriods(
        @ToolParam(description = "Period A start date YYYY-MM-DD") periodAStart: String,
        @ToolParam(description = "Period A end date YYYY-MM-DD") periodAEnd: String,
        @ToolParam(description = "Period B start date YYYY-MM-DD") periodBStart: String,
        @ToolParam(description = "Period B end date YYYY-MM-DD") periodBEnd: String,
        @ToolParam(description = "Optional merchant or category substring") merchantOrCategory: String? = null,
    ): String = runBlocking {
        val allTx = transactionDao.getAllOnce().filter { it.direction == "DEBIT" }
        val q = merchantOrCategory?.trim().orEmpty()
        val aStart = parseIsoDateStart(periodAStart) ?: 0L
        val aEnd = parseIsoDateEnd(periodAEnd) ?: Long.MAX_VALUE
        val bStart = parseIsoDateStart(periodBStart) ?: 0L
        val bEnd = parseIsoDateEnd(periodBEnd) ?: Long.MAX_VALUE

        fun matchSubject(tx: FinancialTransactionEntity): Boolean =
            q.isBlank() ||
                tx.merchantOrCounterparty.contains(q, ignoreCase = true) ||
                tx.spendCategory.contains(q, ignoreCase = true)

        val totalA = allTx.filter { it.timestamp in aStart..aEnd && matchSubject(it) }.sumOf { it.amountPaise }
        val totalB = allTx.filter { it.timestamp in bStart..bEnd && matchSubject(it) }.sumOf { it.amountPaise }
        val delta = totalB - totalA
        val pct = if (totalA > 0L) (delta.toDouble() / totalA.toDouble()) * 100.0 else 0.0

        val labelA = formatRangeLabel(periodAStart, periodAEnd)
        val labelB = formatRangeLabel(periodBStart, periodBEnd)

        recordCard(
            AgentCardPayload.PeriodComparisonCard(
                labelA = labelA,
                labelB = labelB,
                totalAPaise = totalA,
                totalBPaise = totalB,
                deltaPaise = delta,
                percentChange = pct,
                subject = q.ifBlank { "All Spending" },
            )
        )

        buildJsonObject {
            put("currency", "INR")
            put("periodA", labelA)
            put("periodATotal", formatInrFromPaise(totalA))
            put("periodB", labelB)
            put("periodBTotal", formatInrFromPaise(totalB))
            put("delta", formatInrFromPaise(kotlin.math.abs(delta)))
            put("direction", if (delta >= 0) "INCREASED" else "DECREASED")
            put("percentChange", String.format(Locale.ENGLISH, "%.1f%%", pct))
        }.toString()
    }

    @Tool(description = "Get latest SMS-derived account or card balances. Enforces biometric privacy lock if balances are hidden.")
    fun getAccountBalances(
        @ToolParam(description = "Optional bank name or last 4 digits mask") accountMask: String? = null,
    ): String = runBlocking {
        val bioRequired = isBiometricLockRequired()
        if (bioRequired && !securityState.isBalanceRevealed.value) {
            recordCard(AgentCardPayload.BiometricLockCard(pendingQuery = currentTurnQuery))
            return@runBlocking buildJsonObject {
                put("status", "LOCKED_BIOMETRIC_REQUIRED")
            }.toString()
        }

        val allTx = transactionDao.getAllOnce()
        val sections = FinanceLedgerEngine.discoverAccounts(allTx)
        val accounts = sections.values.flatten().filter { acc ->
            accountMask.isNullOrBlank() ||
                acc.labelWithMask.contains(accountMask.trim(), ignoreCase = true)
        }

        val items = accounts.map { acc ->
            BalanceCardItem(
                accountKey = acc.accountKey,
                accountLabel = acc.labelWithMask,
                balancePaise = acc.latestBalanceOrSpentPaise,
                asOfTimestamp = acc.statusDateMillis,
            )
        }

        recordCard(AgentCardPayload.BalancesCard(accounts = items))

        buildJsonObject {
            put("status", "UNLOCKED")
            put("accounts", buildJsonArray {
                items.forEach { item ->
                    add(buildJsonObject {
                        put("account", item.accountLabel)
                        put("balance", formatInrFromPaise(item.balancePaise))
                    })
                }
            })
        }.toString()
    }

    @Tool(description = "Search raw SMS messages for non-financial details like IRCTC PNR, delivery OTPs, flight bookings, or tracking numbers.")
    fun searchMessages(
        @ToolParam(description = "Keyword to search in SMS body/sender, optional") keyword: String? = null,
        @ToolParam(description = "Sender address or display name filter, optional") sender: String? = null,
        @ToolParam(description = "Start date YYYY-MM-DD, optional") startDate: String? = null,
        @ToolParam(description = "End date YYYY-MM-DD, optional") endDate: String? = null,
        @ToolParam(description = "Maximum rows to return (default 10)") limit: Int? = null,
    ): String = runBlocking {
        val kw = keyword?.trim().orEmpty()
        val snd = sender?.trim().orEmpty()
        val startMs = parseIsoDateStart(startDate) ?: 0L
        val endMs = parseIsoDateEnd(endDate) ?: 0L
        val maxRows = (limit ?: 10).coerceIn(1, 25)

        val tuples = messageDao.searchMessagesOnce(kw, snd, startMs, endMs, maxRows)
        val items = tuples.map { t ->
            SmsSearchCardItem(
                messageId = t.id,
                threadId = t.threadId,
                sender = t.displayName.ifBlank { t.address },
                snippet = t.body,
                timestamp = t.timestamp,
            )
        }

        recordCard(AgentCardPayload.MessagesSearchCard(keyword = kw.ifBlank { snd }, items = items))

        buildJsonObject {
            put("count", items.size)
            put("messages", buildJsonArray {
                items.forEach { m ->
                    add(buildJsonObject {
                        put("sender", m.sender)
                        put("body", m.snippet.take(180))
                        put("dateTime", MessageDateTimeFormatter.formatExplicitDateTime(m.timestamp))
                    })
                }
            })
        }.toString()
    }

    private fun FinancialTransactionEntity.toCardItem() = TxCardItem(
        id = id,
        sourceSmsId = sourceMessageId,
        threadId = threadId,
        merchant = merchantOrCounterparty,
        amountPaise = amountPaise,
        direction = direction,
        accountName = bankName,
        accountMask = accountMask,
        timestamp = timestamp,
        paymentMode = paymentChannel,
    )

    private fun ReminderEntity.toBillCardItem() = BillCardItem(
        reminderId = id,
        biller = actualBillerName.orEmpty().ifBlank { title },
        accountMask = accountIdentifier,
        amountPaise = amountPaise,
        dueDateText = dueDateText ?: MessageDateTimeFormatter.formatShortDate(dueTimestamp),
        status = if (isCompleted || status == "PAID") "PAID" else status,
        sourceSmsId = sourceMessageId,
        threadId = threadId,
    )

    companion object {
        private val isoFormat = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply {
                isLenient = false
            }
        }

        fun parseIsoDateStart(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            val parsed = runCatching { isoFormat.get()?.parse(raw.trim()) }.getOrNull() ?: return null
            return Calendar.getInstance(TimeZone.getDefault(), Locale.ENGLISH).apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun parseIsoDateEnd(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            val parsed = runCatching { isoFormat.get()?.parse(raw.trim()) }.getOrNull() ?: return null
            return Calendar.getInstance(TimeZone.getDefault(), Locale.ENGLISH).apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        fun formatRangeLabel(startDate: String?, endDate: String?): String = when {
            !startDate.isNullOrBlank() && !endDate.isNullOrBlank() -> "$startDate – $endDate"
            !startDate.isNullOrBlank() -> "From $startDate"
            !endDate.isNullOrBlank() -> "Until $endDate"
            else -> "All Time"
        }
    }
}
