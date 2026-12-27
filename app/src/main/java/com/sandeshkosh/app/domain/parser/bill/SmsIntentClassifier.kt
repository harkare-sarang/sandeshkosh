package com.sandeshkosh.app.domain.parser.bill

import java.util.regex.Pattern

enum class SmsBillIntent {
    REFUND_OR_REVERSAL,
    PAYMENT_COMPLETED,
    PROMO_OR_EMI_OFFER,
    BILL_DUE,
    TRAVEL_OR_DELIVERY,
    NONE,
}

/**
 * Stage 1 — Mutually exclusive intent gatekeeper.
 * Prevents refunds, completed payments, and promotional/EMI upsells from ever generating reminders.
 */
object SmsIntentClassifier {

    private val refundPatterns = listOf(
        Pattern.compile("(?i)\\brefund(ed|s)?\\b"),
        Pattern.compile("(?i)\\bcredited\\s+back\\b"),
        Pattern.compile("(?i)\\brevers(al|ed)\\b"),
        Pattern.compile("(?i)\\bcashback\\s+credited\\b"),
        Pattern.compile("(?i)\\breturned\\s+to\\s+your\\b"),
    )

    private val paymentCompletedPatterns = listOf(
        Pattern.compile("(?i)\\bwe\\s+have\\s+received\\s+your\\s+payment\\b"),
        Pattern.compile("(?i)\\bthank\\s+you\\s+for\\s+(?:your\\s+)?payment\\b"),
        Pattern.compile("(?i)\\bthank\\s+you\\s+for\\s+paying\\b"),
        Pattern.compile("(?i)\\bpayment\\s+received\\b"),
        Pattern.compile("(?i)\\bsuccessfully\\s+paid\\b"),
        Pattern.compile("(?i)\\bbill\\s+paid\\b"),
        Pattern.compile("(?i)\\bauto[-\\s]?debited\\b"),
        Pattern.compile("(?i)\\bautopay\\s+(?:is\\s+)?successful\\b"),
        Pattern.compile("(?i)\\bcredited\\s+to(?:wards)?\\s+your\\s+(?:credit\\s+)?card\\b"),
        Pattern.compile("(?i)\\b(?:payment|bill\\s+payment)\\b.{0,75}\\b(?:is\\s+|was\\s+|has\\s+been\\s+)?(?:completed|successful|successfully|received|processed|credited|paid)\\b"),
        Pattern.compile("(?i)\\b(?:bill|statement|amount)\\b.{0,30}\\b(?:has\\s+been\\s+paid|is\\s+paid|paid\\s+successfully)\\b"),
    )

    private val promoOrEmiPatterns = listOf(
        Pattern.compile("(?i)\\bpre[-\\s]?approved\\b"),
        Pattern.compile("(?i)\\bapply\\s+now\\b"),
        Pattern.compile("(?i)\\bconvert\\b.{0,35}\\b(?:to|into)\\b.{0,20}\\bemi\\b"),
        Pattern.compile("(?i)\\bavail\\s+now\\b"),
        Pattern.compile("(?i)\\bflat\\s+\\d+%\\s+off\\b"),
        Pattern.compile("(?i)\\beligible\\s+for\\b"),
        Pattern.compile("(?i)\\boffer\\s+valid\\b"),
        Pattern.compile("(?i)\\b(?:get|win|enjoy)\\s+(?:up\\s*to\\s+)?(?:rs\\.?|inr|₹)\\s*\\d+\\s+cashback\\b"),
        Pattern.compile("(?i)\\bupgrade\\s+(?:your|now)\\b"),
    )

    private val billDueObligationPatterns = listOf(
        Pattern.compile("(?i)\\bis\\s+due\\b"),
        Pattern.compile("(?i)\\bdue\\s+(?:on|by|date)\\b"),
        Pattern.compile("(?i)\\bdue\\s+\\d{1,2}[-/\\.\\s](?:\\d{1,2}|[A-Za-z]{3,9})\\b"),
        Pattern.compile("(?i)\\bpay\\s+(?:by|before)\\b"),
        Pattern.compile("(?i)\\blast\\s+date\\b"),
        Pattern.compile("(?i)\\bpayable\\s+(?:by|on)\\b"),
        Pattern.compile("(?i)\\b(?:bill|statement)\\s+generated\\b"),
        Pattern.compile("(?i)\\btotal\\s+(?:amount\\s+)?due\\b"),
        Pattern.compile("(?i)\\bmin(?:imum)?\\s+(?:amount\\s+)?due\\b"),
        Pattern.compile("(?i)\\bamount\\s+due\\b"),
        Pattern.compile("(?i)\\boverdue\\b"),
        Pattern.compile("(?i)\\bavoid\\s+(?:late\\s+fee|disconnection)\\b"),
    )

    private val trainPnrPattern = Pattern.compile("(?i)(?:pnr\\s*[:\\-#]?\\s*)(\\d{10})\\b")
    private val flightCodePattern = Pattern.compile("\\b(6E|AI|UK|QP|SG|IX)[-\\s]?(\\d{3,4})\\b")
    private val deliveryKeywords = listOf(
        "out for delivery",
        "arriving today",
        "delivery otp",
        "will be delivered",
        "dispatched",
        "awb",
    )

    fun classify(body: String): SmsBillIntent {
        if (body.isBlank()) return SmsBillIntent.NONE
        val lower = body.lowercase()

        // 1. Hard-block refunds & reversals first
        if (refundPatterns.any { it.matcher(body).find() }) {
            return SmsBillIntent.REFUND_OR_REVERSAL
        }

        // 2. Payment completions route to auto-reconciliation (never create a new reminder)
        if (paymentCompletedPatterns.any { it.matcher(body).find() }) {
            return SmsBillIntent.PAYMENT_COMPLETED
        }

        // 3. Hard-block promotional & EMI conversion offers
        if (promoOrEmiPatterns.any { it.matcher(body).find() }) {
            return SmsBillIntent.PROMO_OR_EMI_OFFER
        }

        // 4. Separate travel & delivery path
        if (trainPnrPattern.matcher(body).find() ||
            lower.contains("irctc") ||
            flightCodePattern.matcher(body).find() ||
            deliveryKeywords.any { lower.contains(it) }
        ) {
            return SmsBillIntent.TRAVEL_OR_DELIVERY
        }

        // 5. Strict unpaid / future obligation check for bill due reminders
        if (billDueObligationPatterns.any { it.matcher(body).find() }) {
            return SmsBillIntent.BILL_DUE
        }

        return SmsBillIntent.NONE
    }
}
