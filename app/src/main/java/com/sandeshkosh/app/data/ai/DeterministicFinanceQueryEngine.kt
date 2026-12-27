package com.sandeshkosh.app.data.ai

import com.sandeshkosh.app.domain.model.AgentCardPayload
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

data class DeterministicAgentResult(
    val summary: String,
    val cards: List<AgentCardPayload>,
)

/**
 * Tier 1: Zero-MB, <10ms deterministic Kotlin fast-path backed by FinanceToolSet.
 * Works immediately out of the box with no LLM installed.
 */
@Singleton
class DeterministicFinanceQueryEngine @Inject constructor(
    private val toolSet: FinanceToolSet,
) {

    fun execute(
        query: String,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): DeterministicAgentResult {
        val clean = query.trim()
        val lower = clean.lowercase(Locale.ENGLISH)
        toolSet.beginTurn(clean)

        val (startIso, endIso) = extractDateRange(lower, nowMillis, timeZone)
        val accountMask = extractAccountOrBankHint(clean, lower)
        val billerHint = extractBillerHint(lower)

        val summary = when {
            isBalanceQuery(lower) -> {
                val raw = toolSet.getAccountBalances(accountMask)
                val obj = Json.parseToJsonElement(raw).jsonObject
                if (obj["status"]?.jsonPrimitive?.contentOrNull == "LOCKED_BIOMETRIC_REQUIRED") {
                    "Balances are hidden for privacy. Verify your fingerprint to view them."
                } else {
                    val count = obj["accounts"]?.jsonArray?.size ?: 0
                    if (count == 0) "No SMS-tracked account balances found yet."
                    else "Here are your latest SMS-derived balances across $count account(s)."
                }
            }

            isCompareQuery(lower) -> {
                val (aStart, aEnd, bStart, bEnd) = resolveTwoMonthComparison(nowMillis, timeZone)
                val subject = extractMerchantHint(clean, lower)
                val raw = toolSet.comparePeriods(aStart, aEnd, bStart, bEnd, subject)
                val obj = Json.parseToJsonElement(raw).jsonObject
                val dir = if (obj["direction"]?.jsonPrimitive?.contentOrNull == "INCREASED") "more" else "less"
                "You spent ${obj["delta"]?.jsonPrimitive?.contentOrNull} (${obj["percentChange"]?.jsonPrimitive?.contentOrNull}) $dir in ${obj["periodB"]?.jsonPrimitive?.contentOrNull} (${obj["periodBTotal"]?.jsonPrimitive?.contentOrNull}) compared to ${obj["periodA"]?.jsonPrimitive?.contentOrNull} (${obj["periodATotal"]?.jsonPrimitive?.contentOrNull})."
            }

            isBillPaymentHistoryQuery(lower) -> {
                val raw = toolSet.getBillPaymentHistory(billerHint, startIso, endIso)
                val obj = Json.parseToJsonElement(raw).jsonObject
                val count = (obj["ledgerPaymentCount"]?.jsonPrimitive?.intOrNull ?: 0) +
                    (obj["paidBillCount"]?.jsonPrimitive?.intOrNull ?: 0)
                if (count == 0) {
                    "No matching bill payments found${rangeSuffix(startIso, endIso)}."
                } else {
                    "Found ${obj["totalPaid"]?.jsonPrimitive?.contentOrNull} in bill payments${rangeSuffix(startIso, endIso)}."
                }
            }

            isBillsQuery(lower) -> {
                val status = when {
                    lower.contains("overdue") -> "OVERDUE"
                    lower.contains("paid") -> "PAID"
                    lower.contains("due") || lower.contains("upcoming") || lower.contains("pending") -> "UPCOMING"
                    else -> "ALL"
                }
                val raw = toolSet.queryBills(startIso, endIso, billerHint, status)
                val obj = Json.parseToJsonElement(raw).jsonObject
                val count = obj["billCount"]?.jsonPrimitive?.intOrNull ?: 0
                if (count == 0) {
                    "No ${status.lowercase(Locale.ENGLISH)} bills found${rangeSuffix(startIso, endIso)}."
                } else {
                    "Found $count bill(s) totaling ${obj["totalAmount"]?.jsonPrimitive?.contentOrNull} (Due: ${obj["dueAmount"]?.jsonPrimitive?.contentOrNull}, Paid: ${obj["paidAmount"]?.jsonPrimitive?.contentOrNull})."
                }
            }

            isTopBreakdownQuery(lower) -> {
                val groupBy = when {
                    lower.contains("account") || lower.contains("bank") || lower.contains("card") -> "ACCOUNT"
                    lower.contains("month") -> "MONTH"
                    lower.contains("mode") || lower.contains("upi") || lower.contains("channel") -> "PAYMENT_MODE"
                    else -> "MERCHANT"
                }
                val txnType = if (lower.contains("credit") || lower.contains("income")) "CREDIT" else "DEBIT"
                val raw = toolSet.getSpendingSummary(startIso, endIso, groupBy, txnType)
                val obj = Json.parseToJsonElement(raw).jsonObject
                "Total $txnType${rangeSuffix(startIso, endIso)} is ${obj["grandTotal"]?.jsonPrimitive?.contentOrNull} grouped by ${groupBy.lowercase(Locale.ENGLISH)}."
            }

            isNonFinancialSearchQuery(lower) -> {
                val kw = when {
                    lower.contains("pnr") -> "PNR"
                    lower.contains("irctc") -> "IRCTC"
                    lower.contains("otp") -> "OTP"
                    lower.contains("flight") -> "flight"
                    else -> clean
                }
                val raw = toolSet.searchMessages(keyword = kw, startDate = startIso, endDate = endIso, limit = 10)
                val count = Json.parseToJsonElement(raw).jsonObject["count"]?.jsonPrimitive?.intOrNull ?: 0
                if (count == 0) "No matching SMS found for \"$kw\"."
                else "Found $count matching SMS message(s) for \"$kw\"."
            }

            else -> {
                val merchant = extractMerchantHint(clean, lower)
                val txnType = when {
                    lower.contains("credit") || lower.contains("salary") || lower.contains("received") || lower.contains("refund") -> "CREDIT"
                    lower.contains("spend") || lower.contains("spent") || lower.contains("debit") || lower.contains("paid") || lower.contains("expense") -> "DEBIT"
                    else -> null
                }
                val paymentMode = when {
                    lower.contains("upi") -> "UPI"
                    lower.contains("atm") -> "ATM"
                    lower.contains("card") && !lower.contains("credit card") -> "CARD"
                    else -> null
                }
                val raw = toolSet.queryTransactions(
                    startDate = startIso,
                    endDate = endIso,
                    merchant = merchant,
                    accountMask = accountMask,
                    txnType = txnType,
                    paymentMode = paymentMode,
                    limit = 25,
                )
                val obj = Json.parseToJsonElement(raw).jsonObject
                val count = obj["transactionCount"]?.jsonPrimitive?.intOrNull ?: 0
                if (count == 0) {
                    "No matching transactions found${rangeSuffix(startIso, endIso)}."
                } else {
                    val primaryTotal = if (txnType == "CREDIT") {
                        obj["totalCredit"]?.jsonPrimitive?.contentOrNull
                    } else {
                        obj["totalDebit"]?.jsonPrimitive?.contentOrNull
                    }
                    "Found $count transaction(s)${rangeSuffix(startIso, endIso)} • Total: $primaryTotal (Avg: ${obj["averageAmount"]?.jsonPrimitive?.contentOrNull})."
                }
            }
        }

        return DeterministicAgentResult(
            summary = summary,
            cards = toolSet.drainCards(),
        )
    }

    private fun isBalanceQuery(lower: String): Boolean =
        lower.contains("balance") || lower.contains("bal ") || lower.endsWith("bal")

    private fun isCompareQuery(lower: String): Boolean =
        lower.contains("compare") || lower.contains("vs ") || lower.contains("versus")

    private fun isBillPaymentHistoryQuery(lower: String): Boolean =
        (lower.contains("bill") || extractBillerHint(lower) != null) &&
            (lower.contains("paid") || lower.contains("payment") || lower.contains("history"))

    private fun isBillsQuery(lower: String): Boolean =
        lower.contains("bill") || lower.contains("due") || lower.contains("overdue")

    private fun isTopBreakdownQuery(lower: String): Boolean =
        lower.contains("top ") || lower.contains("breakdown") || lower.contains("by merchant") ||
            lower.contains("by account") || lower.contains("by month")

    private fun isNonFinancialSearchQuery(lower: String): Boolean =
        lower.contains("pnr") || lower.contains("irctc") || lower.contains("train") ||
            lower.contains("flight") || lower.contains("delivery") || lower.contains("otp")

    private fun extractBillerHint(lower: String): String? = listOf(
        "electricity", "msedcl", "bescom", "airtel", "jio", "broadband",
        "credit card", "water", "gas", "postpaid", "dth", "insurance",
    ).firstOrNull { lower.contains(it) }

    private fun extractAccountOrBankHint(raw: String, lower: String): String? {
        Regex("\\b(\\d{4})\\b").find(raw)?.groupValues?.getOrNull(1)?.let { digits ->
            if (!digits.startsWith("202")) return digits
        }
        return listOf("hdfc", "icici", "sbi", "axis", "kotak", "idbi", "epfo", "amex", "idfc", "indusind")
            .firstOrNull { lower.contains(it) }
            ?.uppercase(Locale.ENGLISH)
    }

    private fun extractMerchantHint(raw: String, lower: String): String? {
        val known = listOf(
            "swiggy", "zomato", "amazon", "flipkart", "uber", "ola", "dmart",
            "blinkit", "zepto", "bigbasket", "myntra", "netflix", "spotify",
            "starbucks", "irctc", "airtel", "jio", "bookmyshow", "nykaa",
        )
        known.firstOrNull { lower.contains(it) }?.let { return it }

        val match = Regex("(?:on|at|to|for)\\s+([A-Za-z][A-Za-z0-9]{2,20})", RegexOption.IGNORE_CASE).find(raw)
        val candidate = match?.groupValues?.getOrNull(1)
        val stopWords = setOf(
            "this", "last", "today", "yesterday", "week", "month", "year",
            "hdfc", "icici", "sbi", "axis", "kotak", "upi", "card", "bills", "bill",
        )
        return candidate?.takeIf { it.lowercase(Locale.ENGLISH) !in stopWords }
    }

    private fun extractDateRange(
        lower: String,
        nowMillis: Long,
        timeZone: TimeZone,
    ): Pair<String?, String?> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { this.timeZone = timeZone }
        val cal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply { timeInMillis = nowMillis }
        val todayStr = isoFmt.format(cal.time)

        return when {
            lower.contains("today") -> todayStr to todayStr
            lower.contains("yesterday") -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val y = isoFmt.format(cal.time)
                y to y
            }
            lower.contains("this week") -> {
                cal.add(Calendar.DAY_OF_YEAR, 6)
                todayStr to isoFmt.format(cal.time)
            }
            lower.contains("last 7 days") -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                isoFmt.format(cal.time) to todayStr
            }
            lower.contains("last 30 days") -> {
                cal.add(Calendar.DAY_OF_YEAR, -29)
                isoFmt.format(cal.time) to todayStr
            }
            lower.contains("this month") -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                isoFmt.format(cal.time) to todayStr
            }
            lower.contains("last month") -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, -1)
                val start = isoFmt.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                start to isoFmt.format(cal.time)
            }
            else -> extractExplicitMonthRange(lower, cal.get(Calendar.YEAR), timeZone, isoFmt)
        }
    }

    private fun extractExplicitMonthRange(
        lower: String,
        currentYear: Int,
        timeZone: TimeZone,
        isoFmt: SimpleDateFormat,
    ): Pair<String?, String?> {
        val months = mapOf(
            "jan" to Calendar.JANUARY, "january" to Calendar.JANUARY,
            "feb" to Calendar.FEBRUARY, "february" to Calendar.FEBRUARY,
            "mar" to Calendar.MARCH, "march" to Calendar.MARCH,
            "apr" to Calendar.APRIL, "april" to Calendar.APRIL,
            "may" to Calendar.MAY,
            "jun" to Calendar.JUNE, "june" to Calendar.JUNE,
            "jul" to Calendar.JULY, "july" to Calendar.JULY,
            "aug" to Calendar.AUGUST, "august" to Calendar.AUGUST,
            "sep" to Calendar.SEPTEMBER, "september" to Calendar.SEPTEMBER,
            "oct" to Calendar.OCTOBER, "october" to Calendar.OCTOBER,
            "nov" to Calendar.NOVEMBER, "november" to Calendar.NOVEMBER,
            "dec" to Calendar.DECEMBER, "december" to Calendar.DECEMBER,
        )
        val found = months.entries
            .filter { Regex("\\b${it.key}\\b").containsMatchIn(lower) }
            .map { it.value }
            .distinct()
            .sorted()
        if (found.isEmpty()) return null to null

        val startCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
            set(currentYear, found.first(), 1, 0, 0, 0)
        }
        val endCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
            set(currentYear, found.last(), 1, 0, 0, 0)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return isoFmt.format(startCal.time) to isoFmt.format(endCal.time)
    }

    private fun resolveTwoMonthComparison(nowMillis: Long, timeZone: TimeZone): List<String> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { this.timeZone = timeZone }
        val cal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply { timeInMillis = nowMillis }
        val bStartCal = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val aStartCal = (bStartCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val aEndCal = (aStartCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return listOf(
            isoFmt.format(aStartCal.time),
            isoFmt.format(aEndCal.time),
            isoFmt.format(bStartCal.time),
            isoFmt.format(cal.time),
        )
    }

    private fun rangeSuffix(start: String?, end: String?): String = when {
        start != null && end != null -> " ($start to $end)"
        start != null -> " (from $start)"
        else -> ""
    }
}
