package com.sandeshkosh.app.data.parser

import kotlin.math.roundToLong

enum class SmsIntent {
    OTP_AUTH,
    PROMOTIONAL_OFFER,
    TRANSACTION_FAILED,
    PRE_DEBIT_REMINDER,
    BILL_PAYMENT_CONFIRMATION,
    BILL_GENERATED_OR_DUE,
    REFUND_REVERSAL,
    WALLET_RECHARGE_CONFIRMATION,
    LEDGER_DEBIT,
    LEDGER_CREDIT,
    OTHER,
}

data class SmsIntentResult(
    val intent: SmsIntent,
    val senderInfo: SenderEntity,
    val amountPaise: Long?,
    val isBillSettlement: Boolean = false,
    val isInternalTransfer: Boolean = false,
    val accountMask: String? = null,
    val canonicalBiller: String? = null,
)

/**
 * Prioritized intent-first classifier evaluated BEFORE assigning `+` or `-` signs.
 * Guarantees biller payment confirmations (e.g. `AD-AIRBIL-S` "payment of Rs. 824.82 received")
 * are never misclassified as bank income credits.
 */
object SmsIntentClassifier {

    private val AMOUNT_REGEX = Regex(
        "(?:rs\\.?|inr|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        RegexOption.IGNORE_CASE,
    )
    private val ACCOUNT_MASK_REGEX = Regex(
        "(?:a/c|acct|account|card|ending|no\\.?)\\s*(?:no\\.?\\s*)?(?:xx+|\\*+|x+)?([0-9]{4})\\b",
        RegexOption.IGNORE_CASE,
    )
    private val OTP_CODE_REGEX = Regex("\\b[0-9]{4,8}\\b")

    private val OTP_PHRASES = listOf(
        "one time password",
        "verification code",
        "do not share",
        "never share",
        "valid for",
        "use otp",
        "is your otp",
        "otp is",
        "otp for",
    )

    private val PROMO_PHRASES = listOf(
        "pre-approved",
        "preapproved",
        "up to rs",
        "upto rs",
        "apply now",
        "avail now",
        "win rs",
        "eligible for",
        "instant loan",
        "personal loan",
        "credit limit increase",
    )

    private val FAILED_PHRASES = listOf(
        "failed",
        "declined",
        "unsuccessful",
        "rejected",
        "could not be processed",
        "cancelled",
        "canceled",
        "timed out",
    )

    private val PRE_DEBIT_PHRASES = listOf(
        "will be debited",
        "scheduled to be debited",
        "upcoming auto-debit",
        "pre-debit",
        "standing instruction",
        "nach mandate",
        "e-mandate",
        "auto-debit scheduled",
        "will be auto-debited",
    )

    private val BILL_PAYMENT_CONFIRMATION_REGEXES = listOf(
        Regex("thank\\s*you\\s+for\\s+(?:your\\s+)?payment", RegexOption.IGNORE_CASE),
        Regex("thanks\\s+for\\s+(?:your\\s+)?payment", RegexOption.IGNORE_CASE),
        Regex("we\\s+have\\s+received\\s+(?:your\\s+)?payment", RegexOption.IGNORE_CASE),
        Regex("payment\\s+of\\s+.*?(?:has\\s+been\\s+)?received", RegexOption.IGNORE_CASE),
        Regex("received\\s+(?:your\\s+)?payment\\s+of", RegexOption.IGNORE_CASE),
        Regex("bill\\s+payment\\s+.*?(?:successful|completed|received)", RegexOption.IGNORE_CASE),
        Regex("payment\\s+.*?credited\\s+to\\s+your\\s+(?:airtel|jio|vi|card|credit\\s+card|account|consumer|broadband|dth|electricity|gas|postpaid)", RegexOption.IGNORE_CASE),
        Regex("received\\s+towards\\s+your\\s+.*?(?:card|bill|postpaid|account)", RegexOption.IGNORE_CASE),
    )

    private val BILL_DUE_PHRASES = listOf(
        "bill generated",
        "bill is ready",
        "bill due",
        "total due",
        "min due",
        "minimum due",
        "due date",
        "pay by",
        "pay before",
        "overdue",
        "statement generated",
        "amount due",
        "payable by",
    )

    private val REFUND_PHRASES = listOf(
        "refund",
        "refunded",
        "reversed",
        "reversal",
        "cashback credited",
        "credited back",
    )

    private val WALLET_RECHARGE_PHRASES = listOf(
        "fastag",
        "wallet recharged",
        "added to your wallet",
        "recharge successful",
        "prepaid recharge",
        "top-up successful",
        "toll deducted",
        "nhai fastag",
    )

    private val BANK_ACCOUNT_MARKER_REGEX = Regex(
        "(?:a/c\\s*(?:no\\.?\\s*)?(?:xx+|\\*+)?[0-9]{3,4}|acct\\s*\\*?[0-9]{3,4}|bank\\s+a/c|savings\\s+a/c)",
        RegexOption.IGNORE_CASE,
    )

    private val BANK_CREDIT_PHRASES = listOf(
        "credited to your a/c",
        "credited to a/c",
        "credited in your a/c",
        "credited to your account",
        "credited to your bank",
        "deposited in",
        "received in your a/c",
        "received in a/c",
        "salary credited",
        "credited via neft",
        "credited via imps",
        "credited via upi",
        "credited by",
    )

    private val FIRST_PARTY_DEBIT_REGEXES = listOf(
        Regex("\\b(?:debited|deducted|withdrawn|paid|sent|transferred)\\s+(?:from|for|by|on)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:rs\\.?|inr|₹)\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?\\s+(?:has\\s+been\\s+|is\\s+)?(?:debited|deducted|spent|paid|withdrawn)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:a/c|acct|account)\\s*(?:no\\.?\\s*)?(?:xx+|\\*+|x+)?[0-9]{3,4}\\s+(?:is\\s+|has\\s+been\\s+)?debited\\b", RegexOption.IGNORE_CASE),
        Regex("\\bspent\\s+on\\b", RegexOption.IGNORE_CASE),
        Regex("\\bcard\\s*(?:ending|xx+|\\*+)?\\s*[0-9]{4}.*?(?:used|spent|debited)\\b", RegexOption.IGNORE_CASE),
    )

    private val FIRST_PARTY_CREDIT_REGEXES = listOf(
        Regex("\\bcredited\\s+(?:to|in|towards)\\s+(?:your\\s+)?(?:[A-Za-z]+\\s+){0,2}?(?:a/c|acct|account|bank|epf|pf)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:your\\s+)?(?:[A-Za-z]+\\s+){0,2}?(?:a/c|acct|account)\\s*(?:no\\.?\\s*)?(?:xx+|\\*+|x+)?[0-9]{3,4}\\s+(?:is\\s+|has\\s+been\\s+)?credited\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:deposited|received)\\s+in\\s+(?:your\\s+)?(?:a/c|acct|account)\\b", RegexOption.IGNORE_CASE),
        Regex("\\bsalary\\s+credited\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:rs\\.?|inr|₹)\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?\\s+(?:has\\s+been\\s+|is\\s+)?credited\\s+(?:to\\s+your|in\\s+your|via|by)\\b", RegexOption.IGNORE_CASE),
    )

    private val DEBIT_PHRASES = listOf(
        "debited",
        "spent",
        "withdrawn",
        "paid",
        "deducted",
        "charged",
        "sent",
        "transferred",
        "txn of",
        "transaction of",
        "used for",
    )

    private val CARD_BILL_SETTLEMENT_PHRASES = listOf(
        "cred",
        "card bill",
        "credit card payment",
        "cc bill",
        "billdesk cc",
        "towards credit card",
        "payment towards your card",
    )

    fun classify(sender: String, body: String): SmsIntentResult {
        val senderInfo = SenderRegistry.resolve(sender)
        val lower = body.lowercase()
        val amountPaise = extractAmountPaise(body)
        val accountMask = extractAccountMask(body)
        val canonicalBiller = SenderRegistry.resolveCanonicalBiller(senderInfo, body)

        // 1. OTP_AUTH
        if (isOtpMessage(lower, body)) {
            return SmsIntentResult(
                intent = SmsIntent.OTP_AUTH,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller,
            )
        }

        // 2. PROMOTIONAL_OFFER
        if (senderInfo.isPromotionalDlt || PROMO_PHRASES.any { lower.contains(it) }) {
            return SmsIntentResult(
                intent = SmsIntent.PROMOTIONAL_OFFER,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller,
            )
        }

        // 3. TRANSACTION_FAILED
        if (FAILED_PHRASES.any { lower.contains(it) }) {
            return SmsIntentResult(
                intent = SmsIntent.TRANSACTION_FAILED,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller,
            )
        }

        // 4. PRE_DEBIT_REMINDER
        if (PRE_DEBIT_PHRASES.any { lower.contains(it) }) {
            return SmsIntentResult(
                intent = SmsIntent.PRE_DEBIT_REMINDER,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller,
            )
        }

        // 5. BILL_PAYMENT_CONFIRMATION (before LEDGER_CREDIT!)
        val isBillerOrAggregatorOrCard = senderInfo.role in setOf(
            EntityRole.TELECOM_BILLER,
            EntityRole.UTILITY_BILLER,
            EntityRole.PAYMENT_AGGREGATOR,
            EntityRole.BANK_OR_CARD_ISSUER,
        ) || canonicalBiller != null
        val matchesBillPaymentReceipt = BILL_PAYMENT_CONFIRMATION_REGEXES.any { it.containsMatchIn(body) }
        val isUtilityOrTelecomReceived = (senderInfo.role == EntityRole.TELECOM_BILLER || senderInfo.role == EntityRole.UTILITY_BILLER) &&
            (lower.contains("payment") && lower.contains("received"))

        if (isBillerOrAggregatorOrCard && (matchesBillPaymentReceipt || isUtilityOrTelecomReceived)) {
            return SmsIntentResult(
                intent = SmsIntent.BILL_PAYMENT_CONFIRMATION,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller ?: senderInfo.canonicalName,
            )
        }

        // 6. BILL_GENERATED_OR_DUE
        if (BILL_DUE_PHRASES.any { lower.contains(it) } && !REFUND_PHRASES.any { lower.contains(it) }) {
            return SmsIntentResult(
                intent = SmsIntent.BILL_GENERATED_OR_DUE,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller ?: senderInfo.canonicalName,
            )
        }

        // 7. REFUND_REVERSAL
        if (REFUND_PHRASES.any { lower.contains(it) }) {
            return SmsIntentResult(
                intent = SmsIntent.REFUND_REVERSAL,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller,
            )
        }

        // 8. WALLET_RECHARGE_CONFIRMATION
        val hasBankAccountMarker = BANK_ACCOUNT_MARKER_REGEX.containsMatchIn(body)
        val isWalletRechargeBody = WALLET_RECHARGE_PHRASES.any { lower.contains(it) }
        val isUpiDebitPayment = lower.contains("upi") && DEBIT_PHRASES.any { lower.contains(it) }
        if ((isWalletRechargeBody || (senderInfo.role == EntityRole.WALLET_OR_FASTAG && !isUpiDebitPayment)) &&
            !hasBankAccountMarker
        ) {
            return SmsIntentResult(
                intent = SmsIntent.WALLET_RECHARGE_CONFIRMATION,
                senderInfo = senderInfo,
                amountPaise = amountPaise,
                accountMask = accountMask,
                canonicalBiller = canonicalBiller,
            )
        }

        // 9. LEDGER_DEBIT / LEDGER_CREDIT
        // Evaluate polarity strictly on the user's own account clause so UPI debits containing
        // "debited from A/c XX1122 ... credited to <Merchant>" are NEVER misclassified as CREDIT.
        if (amountPaise != null && amountPaise > 0L) {
            val isBankOrAccount = senderInfo.role == EntityRole.BANK_OR_CARD_ISSUER ||
                senderInfo.role == EntityRole.EPFO ||
                hasBankAccountMarker
            val hasFirstPartyDebit = FIRST_PARTY_DEBIT_REGEXES.any { it.containsMatchIn(body) }
            val hasFirstPartyCredit = !lower.contains("credited to your card") && (
                FIRST_PARTY_CREDIT_REGEXES.any { it.containsMatchIn(body) } ||
                    BANK_CREDIT_PHRASES.any { lower.contains(it) }
                )

            if (hasFirstPartyDebit) {
                val isSettlement = CARD_BILL_SETTLEMENT_PHRASES.any { lower.contains(it) }
                return SmsIntentResult(
                    intent = SmsIntent.LEDGER_DEBIT,
                    senderInfo = senderInfo,
                    amountPaise = amountPaise,
                    isBillSettlement = isSettlement,
                    isInternalTransfer = isSettlement,
                    accountMask = accountMask,
                    canonicalBiller = canonicalBiller,
                )
            }

            if (isBankOrAccount && hasFirstPartyCredit) {
                return SmsIntentResult(
                    intent = SmsIntent.LEDGER_CREDIT,
                    senderInfo = senderInfo,
                    amountPaise = amountPaise,
                    accountMask = accountMask,
                    canonicalBiller = canonicalBiller,
                )
            }

            if (DEBIT_PHRASES.any { lower.contains(it) }) {
                val isSettlement = CARD_BILL_SETTLEMENT_PHRASES.any { lower.contains(it) }
                return SmsIntentResult(
                    intent = SmsIntent.LEDGER_DEBIT,
                    senderInfo = senderInfo,
                    amountPaise = amountPaise,
                    isBillSettlement = isSettlement,
                    isInternalTransfer = isSettlement,
                    accountMask = accountMask,
                    canonicalBiller = canonicalBiller,
                )
            }
        }

        return SmsIntentResult(
            intent = SmsIntent.OTHER,
            senderInfo = senderInfo,
            amountPaise = amountPaise,
            accountMask = accountMask,
            canonicalBiller = canonicalBiller,
        )
    }

    private fun isOtpMessage(lower: String, rawBody: String): Boolean {
        val hasOtpKeyword = Regex("\\botp\\b").containsMatchIn(lower) ||
            OTP_PHRASES.any { lower.contains(it) }
        return hasOtpKeyword && OTP_CODE_REGEX.containsMatchIn(rawBody)
    }

    fun extractAmountPaise(body: String): Long? {
        val raw = AMOUNT_REGEX.find(body)?.groupValues?.getOrNull(1) ?: return null
        val cleaned = raw.replace(",", "").trim()
        val value = cleaned.toDoubleOrNull() ?: return null
        return (value * 100.0).roundToLong()
    }

    fun extractAccountMask(body: String): String? =
        ACCOUNT_MASK_REGEX.find(body)?.groupValues?.getOrNull(1)
}
