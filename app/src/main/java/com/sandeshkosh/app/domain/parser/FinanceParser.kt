package com.sandeshkosh.app.domain.parser

import com.sandeshkosh.app.data.parser.EntityRole
import com.sandeshkosh.app.data.parser.SenderEntity
import com.sandeshkosh.app.data.parser.SenderRegistry
import com.sandeshkosh.app.data.parser.SmsIntent
import com.sandeshkosh.app.data.parser.SmsIntentClassifier
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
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
    val isThirdPartyDisbursement: Boolean = false,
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
        val senderInfo = SenderRegistry.resolve(sender)
        val lowerBody = body.lowercase()

        val isEpfo = senderInfo.role == EntityRole.EPFO ||
            senderInfo.coreSender.contains("EPFO") ||
            lowerBody.contains("epfo") ||
            lowerBody.contains("provident fund") ||
            lowerBody.contains("pf balance")

        // Strict allowlist: only RBI-regulated banks, verified wallets/PPIs, card issuers, and EPFO
        if (!isEpfo && !isAllowlistedFinanceSender(senderInfo, lowerBody)) {
            return null
        }

        val intentResult = SmsIntentClassifier.classify(sender, body)
        if (intentResult.intent !in setOf(
                SmsIntent.LEDGER_DEBIT,
                SmsIntent.LEDGER_CREDIT,
                SmsIntent.REFUND_REVERSAL,
            )
        ) {
            return null
        }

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

        val isThirdPartyDisbursement = isThirdPartyDisbursementMessage(lowerBody)
        val instrumentBindings = extractInstrumentBindings(body, direction)
        val accountMask = extractFirstPartyAccountMask(body, direction) ?: "••0000"
        val boundTypeForMask = instrumentBindings[accountMask]

        val hasExplicitCreditCardSignal = EXPLICIT_CREDIT_CARD_REGEX.containsMatchIn(body)
        val hasExplicitDebitCardSignal = EXPLICIT_DEBIT_CARD_REGEX.containsMatchIn(body)
        val hasExplicitBankAccountSignal = EXPLICIT_BANK_ACCOUNT_REGEX.containsMatchIn(body)
        val hasGenericCardSignal = GENERIC_CARD_SIGNAL_REGEX.containsMatchIn(body)

        val accountType = when {
            isEpfo -> AccountType.EPFO
            // Proximity binding takes precedence when SMS mentions both an A/c and a Card
            boundTypeForMask != null -> {
                if (boundTypeForMask == AccountType.SAVINGS && hasExplicitCreditCardSignal && !hasExplicitBankAccountSignal) {
                    AccountType.CREDIT_CARD
                } else {
                    boundTypeForMask
                }
            }
            hasExplicitCreditCardSignal -> AccountType.CREDIT_CARD
            hasExplicitDebitCardSignal -> AccountType.DEBIT_CARD
            hasGenericCardSignal && !hasExplicitBankAccountSignal -> AccountType.CREDIT_CARD
            senderInfo.role == EntityRole.WALLET_OR_FASTAG ||
                lowerBody.contains("wallet") || lowerBody.contains("amazon pay") ||
                (accountMask == "••0000" && !hasExplicitBankAccountSignal) ->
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

        val bankName = if (accountType == AccountType.EPFO) "EPFO" else resolveBankName(senderInfo, body)
        val merchant = resolveMerchant(body, bankName, channel)
        val spendCategory = if (isThirdPartyDisbursement) {
            FinanceLedgerEngine.THIRD_PARTY_DISBURSEMENT_CATEGORY
        } else {
            resolveSpendCategory(lowerBody, merchant.lowercase(), direction)
        }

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
            isThirdPartyDisbursement = isThirdPartyDisbursement,
        )
    }

    private fun isAllowlistedFinanceSender(senderInfo: SenderEntity, lowerBody: String): Boolean {
        if (SenderRegistry.isAllowedFinanceRole(senderInfo.role)) return true
        // Explicitly reject non-financial entity roles
        if (senderInfo.role in setOf(
                EntityRole.INSURER,
                EntityRole.TELECOM_BILLER,
                EntityRole.UTILITY_BILLER,
                EntityRole.MERCHANT,
            )
        ) {
            return false
        }
        // Allow Amazon Pay wallet messages explicitly
        if (senderInfo.coreSender == "AMZPAY" || senderInfo.coreSender == "AZPAY") {
            return lowerBody.contains("wallet") || lowerBody.contains("amazon pay balance")
        }
        // Fallback: check normalized DLT coreSender against configured bank/wallet prefixes
        val core = senderInfo.coreSender.uppercase()
        if (core.isBlank()) return false
        return config.bankSenderPrefixes.keys.any { prefix ->
            prefix.length >= 3 && (core == prefix || core.contains(prefix))
        }
    }

    private fun isThirdPartyDisbursementMessage(lowerBody: String): Boolean =
        THIRD_PARTY_DISBURSEMENT_REGEXES.any { it.containsMatchIn(lowerBody) }

    /**
     * Proximity-bound extraction of every masked `last4` in [body] to its closest preceding
     * instrument keyword (`SAVINGS`, `CREDIT_CARD`, or `DEBIT_CARD`).
     */
    fun extractInstrumentBindings(
        body: String,
        direction: TransactionDirection = TransactionDirection.DEBIT,
    ): Map<String, AccountType> {
        val sanitized = sanitizeBeneficiaryClauses(body, direction)
        val result = linkedMapOf<String, AccountType>()
        for (match in INSTRUMENT_MASK_REGEX.findAll(sanitized)) {
            val digits = match.groupValues.getOrNull(1) ?: continue
            val mask = "••$digits"
            val windowStart = (match.range.first - 28).coerceAtLeast(0)
            val prefixWindow = sanitized.substring(windowStart, match.range.last + 1)
            val boundType = when {
                PROXIMITY_CREDIT_CARD_REGEX.containsMatchIn(prefixWindow) -> AccountType.CREDIT_CARD
                PROXIMITY_DEBIT_CARD_REGEX.containsMatchIn(prefixWindow) -> AccountType.DEBIT_CARD
                PROXIMITY_BANK_ACCOUNT_REGEX.containsMatchIn(prefixWindow) -> AccountType.SAVINGS
                PROXIMITY_GENERIC_CARD_REGEX.containsMatchIn(prefixWindow) -> AccountType.CREDIT_CARD
                else -> null
            }
            if (boundType != null && mask !in result) {
                result[mask] = boundType
            }
        }
        return result
    }

    private fun sanitizeBeneficiaryClauses(body: String, direction: TransactionDirection): String {
        var sanitized = BENEFICIARY_ACCOUNT_REGEX.replace(body, " ")
        if (direction == TransactionDirection.DEBIT) {
            sanitized = DEBIT_DESTINATION_ACCOUNT_REGEX.replace(sanitized, " ")
        }
        return sanitized
    }

    private fun extractFirstPartyAccountMask(body: String, direction: TransactionDirection): String? {
        // 1. Strip beneficiary / destination account phrases so counterparty accounts never leak
        val sanitized = sanitizeBeneficiaryClauses(body, direction)

        // 2. Prefer explicit first-party account bindings first
        for (pattern in FIRST_PARTY_ACCOUNT_PATTERNS) {
            val m = pattern.matcher(sanitized)
            if (m.find()) {
                val digits = m.group(1)
                if (!digits.isNullOrBlank()) return "••$digits"
            }
        }

        // 3. Fallback to generic account mask on the beneficiary-stripped body
        val fallback = accountMaskPattern.matcher(sanitized)
        if (fallback.find()) return "••${fallback.group(1)}"

        // 4. Fallback to standalone masked last-4 token (e.g. "HDFC Bank XX4411" or "**4411")
        val standalone = STANDALONE_MASKED_LAST4_REGEX.find(sanitized)
        return standalone?.groupValues?.getOrNull(1)?.let { "••$it" }
    }

    private fun resolveBankName(senderInfo: SenderEntity, body: String): String {
        if (senderInfo.role != EntityRole.UNKNOWN) {
            return senderInfo.canonicalName
        }
        val core = senderInfo.coreSender.uppercase()
        for ((prefix, name) in config.bankSenderPrefixes) {
            if (core == prefix || (prefix.length >= 3 && core.contains(prefix))) {
                return name
            }
        }
        val upperBody = body.uppercase()
        for ((prefix, name) in config.bankSenderPrefixes) {
            if (prefix.length >= 4 && upperBody.contains(prefix)) {
                return name
            }
        }
        return senderInfo.canonicalName
    }

    private fun resolveMerchant(body: String, bankName: String, channel: String): String {
        // Strip fraud-block / helpline suffix ("If not you, call 1800... / SMS BLKCC ... to 9840909000")
        val cleanedBody = FRAUD_HELPLINE_TAIL_REGEX.replace(body, " ")
        for (pattern in merchantPatterns) {
            val m = pattern.matcher(cleanedBody)
            while (m.find()) {
                val raw = m.group(1)?.trim()?.trimEnd('.', ',', ';').orEmpty()
                if (raw.isBlank()) continue
                if (raw.equals(bankName, ignoreCase = true)) continue
                if (NON_MERCHANT_ACCOUNT_FRAGMENT.containsMatchIn(raw)) continue
                if (NON_MERCHANT_HELPLINE_FRAGMENT.containsMatchIn(raw)) continue
                if (raw.contains("@")) {
                    return raw.substringBefore("@").replaceFirstChar { it.uppercase() }
                }
                return raw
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

        private val THIRD_PARTY_DISBURSEMENT_REGEXES = listOf(
            Regex("\\bincome\\s+tax\\s+refund\\b", RegexOption.IGNORE_CASE),
            Regex("\\bitr\\b", RegexOption.IGNORE_CASE),
            Regex("\\bcpc\\b", RegexOption.IGNORE_CASE),
            Regex("\\brefund\\s+banker\\b", RegexOption.IGNORE_CASE),
            Regex("\\bitd\\b", RegexOption.IGNORE_CASE),
            Regex("\\bcentralized\\s+processing\\b", RegexOption.IGNORE_CASE),
            Regex("\\bdividend\\b", RegexOption.IGNORE_CASE),
            Regex("\\bclaim\\s+settled\\b", RegexOption.IGNORE_CASE),
            Regex("\\bdirect\\s+benefit\\s+transfer\\b", RegexOption.IGNORE_CASE),
            Regex("\\bremittance\\s+advice\\b", RegexOption.IGNORE_CASE),
        )

        private val BENEFICIARY_ACCOUNT_REGEX = Regex(
            "(?i)(?:transferred\\s+to|transfer\\s+to|credited\\s+to\\s+beneficiary|beneficiary|receiver|recipient|payee|destination)\\s+(?:the\\s+)?(?:a/c|acct|account)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*|x+|\\*+|••|\\d{4,10})?\\s*\\d{4}\\b"
        )

        private val DEBIT_DESTINATION_ACCOUNT_REGEX = Regex(
            "(?i)\\bto\\s+(?:beneficiary\\s+)?(?:a/c|acct|account)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*|x+|\\*+|••|\\d{4,10})?\\s*\\d{4}\\b"
        )

        private val FIRST_PARTY_ACCOUNT_PATTERNS = listOf(
            Pattern.compile("(?i)\\bfrom\\s+(?:your\\s+)?(?:[A-Za-z]+\\s+){0,3}?(?:a/c|acct|account)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*|x+|\\*+|••|\\d{4,10})?\\s*(\\d{4})\\b"),
            Pattern.compile("(?i)\\b(?:in|to)\\s+your\\s+(?:[A-Za-z]+\\s+){0,3}?(?:a/c|acct|account)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*|x+|\\*+|••|\\d{4,10})?\\s*(\\d{4})\\b"),
            Pattern.compile("(?i)\\b(?:a/c|acct|account)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*|x+|\\*+|••|\\d{4,10})?\\s*(\\d{4})\\s+(?:is\\s+|has\\s+been\\s+)?(?:debited|credited)\\b"),
            Pattern.compile("(?i)\\b(?:credit|debit|atm)\\s+card\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*|x+|\\*+|••|\\d{4,10})?\\s*(\\d{4})\\b"),
            Pattern.compile("(?i)\\b(?:cc|dc|card)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*|x+|\\*+|••)\\s*(\\d{4})\\b"),
        )

        private val INSTRUMENT_MASK_REGEX = Regex(
            "(?i)(?:(?:a/c|acct|account|savings|current|credit\\s+card|debit\\s+card|atm\\s+card|rupay\\s+credit(?:\\s+card)?|\\bcc\\b|\\bdc\\b|\\bcard\\b)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with|in)?\\s*)?(?:x+|\\*+|••|\\d{4,10})?\\s*|(?:x{2,}|\\*{2,}|••))(\\d{4})\\b"
        )

        private val STANDALONE_MASKED_LAST4_REGEX = Regex(
            "(?i)(?:x{2,}|\\*{2,}|••)(\\d{4})\\b"
        )

        private val EXPLICIT_CREDIT_CARD_REGEX = Regex(
            "(?i)\\b(?:credit\\s+card|cc\\b|rupay\\s+credit|avl\\.?\\s*l(?:imi)?t|available\\s+credit\\s+limit|credit\\s+limit|total\\s+(?:amount\\s+)?due|min(?:imum)?\\s+(?:amount\\s+)?due|credit\\s+card\\s+(?:bill|statement))"
        )

        private val EXPLICIT_DEBIT_CARD_REGEX = Regex(
            "(?i)\\b(?:debit\\s+card|atm\\s+card|dc\\b)"
        )

        private val EXPLICIT_BANK_ACCOUNT_REGEX = Regex(
            "(?i)\\b(?:a/c|acct|account|savings|current\\s+a/c|avbl\\.?\\s*bal|avl\\.?\\s*bal|available\\s+balance)"
        )

        private val GENERIC_CARD_SIGNAL_REGEX = Regex(
            "(?i)(?:\\bcard\\s*(?:ending|xx|\\*+|••|\\d{4})|\\bspent\\s+on\\s+.*\\bcard\\b|\\bon\\s+.*\\bcard\\s+(?:xx|\\*+|••)?\\d{4}\\b)"
        )

        private val PROXIMITY_CREDIT_CARD_REGEX = Regex("(?i)\\b(?:credit\\s+card|rupay\\s+credit|cc)\\b")
        private val PROXIMITY_DEBIT_CARD_REGEX = Regex("(?i)\\b(?:debit\\s+card|atm\\s+card|dc)\\b")
        private val PROXIMITY_BANK_ACCOUNT_REGEX = Regex("(?i)\\b(?:a/c|acct|account|savings|current)\\b")
        private val PROXIMITY_GENERIC_CARD_REGEX = Regex("(?i)\\bcard\\b")
        private val NON_MERCHANT_ACCOUNT_FRAGMENT = Regex(
            "(?i)(?:\\ba/c\\b|\\bacct\\b|\\baccount\\b|\\byour\\s+(?:bank|card|a/c)\\b|(?:xx+|\\*\\*)\\d{4})"
        )
        private val FRAUD_HELPLINE_TAIL_REGEX = Regex(
            "(?i)(?:\\bif\\s+not\\s+you\\b|\\bnot\\s+you\\b|\\bsms\\s+(?:blk|block)\\b|\\bto\\s+block\\b|\\bcall\\s+1800\\b).*$"
        )
        private val NON_MERCHANT_HELPLINE_FRAGMENT = Regex(
            "(?i)(?:^\\+?[\\d\\s\\-]{7,}$|\\bif\\s+not\\s+you\\b|\\bsms\\s+blk|\\bblock\\b|\\bcall\\s+\\d)"
        )

        fun fromJson(rawJson: String): FinanceParser =
            FinanceParser(json.decodeFromString(rawJson))

        fun fromStream(inputStream: InputStream): FinanceParser =
            fromJson(inputStream.bufferedReader().use { it.readText() })
    }
}
