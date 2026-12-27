package com.sandeshkosh.app.domain.parser

import com.sandeshkosh.app.data.parser.SmsIntent
import com.sandeshkosh.app.data.parser.SmsIntentClassifier
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.util.regex.Pattern
import kotlin.math.roundToLong

enum class TransactionDirection {
    DEBIT,
    CREDIT,
}

enum class AccountType {
    SAVINGS,
    CREDIT_CARD,
    DEBIT_CARD,
    WALLET,
    EPFO,
}

data class ParsedTransaction(
    val bankName: String,
    val accountMask: String,
    val accountType: AccountType,
    val amountPaise: Long,
    val direction: TransactionDirection,
    val merchantOrCounterparty: String,
    val paymentChannel: String,
    val availableBalancePaise: Long?,
    val referenceId: String?,
    val spendCategory: String,
    val isBillSettlement: Boolean = false,
    val isInternalTransfer: Boolean = false,
) {
    fun dedupKey(): String? {
        val ref = referenceId?.takeIf { it.isNotBlank() } ?: return null
        return "${ref.uppercase()}:$amountPaise:${direction.name}"
    }
}

@Serializable
data class BankRulesConfig(
    val version: Int = 1,
    val ignoredKeywords: List<String> = emptyList(),
    val debitKeywords: List<String> = emptyList(),
    val creditKeywords: List<String> = emptyList(),
    val amountRegex: String,
    val accountMaskRegex: String,
    val balanceRegex: String,
    val referenceRegex: String,
    val merchantRegexes: List<String> = emptyList(),
    val spendCategoryKeywords: Map<String, List<String>> = emptyMap(),
    val bankSenderPrefixes: Map<String, String> = emptyMap(),
)

class FinanceParser(
    private val config: BankRulesConfig,
) {
    private val ignoredKeywords = config.ignoredKeywords.map { it.lowercase() }
    private val debitKeywords = config.debitKeywords.map { it.lowercase() }
    private val creditKeywords = config.creditKeywords.map { it.lowercase() }

    private val amountPattern = Pattern.compile(config.amountRegex)
    private val accountMaskPattern = Pattern.compile(config.accountMaskRegex)
    private val balancePattern = Pattern.compile(config.balanceRegex)
    private val referencePattern = Pattern.compile(config.referenceRegex)
    private val merchantPatterns = config.merchantRegexes.map { Pattern.compile(it) }

    fun parse(sender: String, body: String): ParsedTransaction? {
        if (body.isBlank()) return null
        val intentResult = SmsIntentClassifier.classify(sender, body)
        if (intentResult.intent !in setOf(
                SmsIntent.LEDGER_DEBIT,
                SmsIntent.LEDGER_CREDIT,
                SmsIntent.REFUND_REVERSAL,
            )
        ) {
            return null
        }

        val lowerBody = body.lowercase()
        if (ignoredKeywords.any { lowerBody.contains(it) }) return null

        val direction = when (intentResult.intent) {
            SmsIntent.LEDGER_CREDIT, SmsIntent.REFUND_REVERSAL -> TransactionDirection.CREDIT
            SmsIntent.LEDGER_DEBIT -> TransactionDirection.DEBIT
            else -> return null
        }

        val amountMatcher = amountPattern.matcher(body)
        if (!amountMatcher.find()) return null
        val amountPaise = parseAmountToPaise(amountMatcher.group(1)) ?: return null
        if (amountPaise <= 0L) return null

        val accountMask = accountMaskPattern.matcher(body).let { m ->
            if (m.find()) "••${m.group(1)}" else "••0000"
        }

        val isEpfo = sender.uppercase().contains("EPFO") ||
            lowerBody.contains("epfo") ||
            lowerBody.contains("provident fund") ||
            lowerBody.contains("pf balance") ||
            lowerBody.contains("uan")

        val accountType = when {
            isEpfo -> AccountType.EPFO
            lowerBody.contains("debit card") || lowerBody.contains("atm card") || lowerBody.contains("dc xx") ->
                AccountType.DEBIT_CARD
            lowerBody.contains("credit card") || lowerBody.contains("cc xx") ||
                lowerBody.contains("card xx") || lowerBody.contains("card ending") ||
                Regex("(?i)\\bon\\s+.*card\\s+\\d{4}\\b").containsMatchIn(body) ->
                AccountType.CREDIT_CARD
            lowerBody.contains("wallet") || lowerBody.contains("amazon pay") ||
                (accountMask == "••0000" && !lowerBody.contains("a/c") && !lowerBody.contains("account")) ->
                AccountType.WALLET
            else -> AccountType.SAVINGS
        }

        val channel = when {
            lowerBody.contains("upi") || lowerBody.contains("vpa") -> "UPI"
            lowerBody.contains("atm") -> "ATM"
            lowerBody.contains("neft") -> "NEFT"
            lowerBody.contains("imps") -> "IMPS"
            lowerBody.contains("rtgs") -> "RTGS"
            accountType == AccountType.CREDIT_CARD || accountType == AccountType.DEBIT_CARD || lowerBody.contains("card") -> "CARD"
            lowerBody.contains("billpay") || lowerBody.contains("bill pay") -> "BILLPAY"
            else -> "BANK"
        }

        val availableBalancePaise = balancePattern.matcher(body).let { m ->
            if (m.find()) parseAmountToPaise(m.group(1)) else null
        }

        val referenceId = referencePattern.matcher(body).let { m ->
            if (m.find()) m.group(1)?.uppercase() else null
        }

        val bankName = if (accountType == AccountType.EPFO) "EPFO" else resolveBankName(sender, body)
        val merchant = resolveMerchant(body, bankName, channel)
        val spendCategory = resolveSpendCategory(lowerBody, merchant.lowercase(), direction)

        return ParsedTransaction(
            bankName = bankName,
            accountMask = accountMask,
            accountType = accountType,
            amountPaise = amountPaise,
            direction = direction,
            merchantOrCounterparty = merchant,
            paymentChannel = channel,
            availableBalancePaise = availableBalancePaise,
            referenceId = referenceId,
            spendCategory = spendCategory,
            isBillSettlement = intentResult.isBillSettlement,
            isInternalTransfer = intentResult.isInternalTransfer,
        )
    }

    private fun resolveBankName(sender: String, body: String): String {
        val upperSender = sender.uppercase()
        val upperBody = body.uppercase()
        for ((prefix, name) in config.bankSenderPrefixes) {
            if (upperSender.contains(prefix) || upperBody.contains(prefix)) {
                return name
            }
        }
        return sender
    }

    private fun resolveMerchant(body: String, bankName: String, channel: String): String {
        for (pattern in merchantPatterns) {
            val m = pattern.matcher(body)
            if (m.find()) {
                val raw = m.group(1)?.trim().orEmpty()
                if (raw.isNotBlank() && !raw.equals(bankName, ignoreCase = true)) {
                    if (raw.contains("@")) {
                        return raw.substringBefore("@").replaceFirstChar { it.uppercase() }
                    }
                    return raw.trimEnd('.', ',', ';')
                }
            }
        }
        return when (channel) {
            "ATM" -> "ATM Withdrawal"
            "NEFT", "IMPS" -> "$channel Transfer"
            else -> bankName
        }
    }

    private fun resolveSpendCategory(
        lowerBody: String,
        lowerMerchant: String,
        direction: TransactionDirection,
    ): String {
        if (direction == TransactionDirection.CREDIT) {
            return when {
                lowerBody.contains("refund") || lowerBody.contains("reversed") -> "Refund"
                lowerBody.contains("salary") -> "Salary"
                else -> "Income"
            }
        }
        for ((category, keywords) in config.spendCategoryKeywords) {
            if (keywords.any { kw -> lowerBody.contains(kw) || lowerMerchant.contains(kw) }) {
                return category
            }
        }
        return if (lowerBody.contains("atm")) "Cash" else "Transfers"
    }

    private fun parseAmountToPaise(raw: String?): Long? {
        val cleaned = raw?.replace(",", "")?.trim() ?: return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return (value * 100.0).roundToLong()
    }

    private fun String.indexOfFirstAny(keywords: List<String>): Int {
        var best = Int.MAX_VALUE
        for (kw in keywords) {
            val idx = this.indexOf(kw)
            if (idx in 0 until best) best = idx
        }
        return best
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(rawJson: String): FinanceParser =
            FinanceParser(json.decodeFromString(rawJson))

        fun fromStream(inputStream: InputStream): FinanceParser =
            fromJson(inputStream.bufferedReader().use { it.readText() })
    }
}
