package com.sandeshkosh.app.domain.model

import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.domain.parser.OtpParser
import com.sandeshkosh.app.domain.parser.ParsedTransaction
import com.sandeshkosh.app.domain.parser.TransactionDirection

enum class NotificationRoute {
    OTP,
    TRANSACTION,
    PERSONAL,
    PROMOTION,
}

enum class TransactionTone {
    DEBIT,
    CREDIT,
}

data class MinimalNotificationContent(
    val route: NotificationRoute,
    val senderName: String,
    val collapsedHeadline: String,
    val expandedBody: String,
    val otpCode: String? = null,
    val transactionTone: TransactionTone? = null,
    val hasCopyOtpAction: Boolean = false,
    val hasMarkReadAction: Boolean = true,
    val hasDeleteAction: Boolean = false,
    val hasInlineReplyAction: Boolean = false,
)

/**
 * Classifies and formats incoming SMS into minimal, glanceable notification payloads
 * using strict precedence: OTP -> TRANSACTION -> PERSONAL -> PROMOTION.
 */
object NotificationFormatter {

    fun format(
        address: String,
        displayName: String,
        body: String,
        category: SmsCategory = SmsCategory.PERSONAL,
        preExtractedOtp: String? = null,
        preParsedTransaction: ParsedTransaction? = null,
        otpParser: OtpParser? = null,
        financeParser: FinanceParser? = null,
    ): MinimalNotificationContent {
        // 1. OTP (Highest Priority)
        val otp = preExtractedOtp?.takeIf { it.isNotBlank() } ?: otpParser?.extractOtp(body)
        if (!otp.isNullOrBlank()) {
            return MinimalNotificationContent(
                route = NotificationRoute.OTP,
                senderName = resolveSenderName(displayName, address, null),
                collapsedHeadline = otp,
                expandedBody = body,
                otpCode = otp,
                transactionTone = null,
                hasCopyOtpAction = true,
                hasMarkReadAction = true,
                hasDeleteAction = true,
                hasInlineReplyAction = false,
            )
        }

        // 2. TRANSACTION (Debit, Credit, or Refund)
        val tx = preParsedTransaction ?: financeParser?.parse(address, body)
        if (tx != null) {
            val isDebit = tx.direction == TransactionDirection.DEBIT
            val formattedAmount = formatInrFromPaise(
                paise = tx.amountPaise,
                includePlusSign = !isDebit,
                isDebit = isDebit,
            )
            return MinimalNotificationContent(
                route = NotificationRoute.TRANSACTION,
                senderName = resolveSenderName(displayName, address, tx),
                collapsedHeadline = formattedAmount,
                expandedBody = body,
                otpCode = null,
                transactionTone = if (isDebit) TransactionTone.DEBIT else TransactionTone.CREDIT,
                hasCopyOtpAction = false,
                hasMarkReadAction = true,
                hasDeleteAction = true,
                hasInlineReplyAction = false,
            )
        }

        // 3. PERSONAL / OTHER vs 4. PROMOTION
        val resolvedSender = resolveSenderName(displayName, address, null)
        return if (category == SmsCategory.PROMOTIONS) {
            MinimalNotificationContent(
                route = NotificationRoute.PROMOTION,
                senderName = resolvedSender,
                collapsedHeadline = body,
                expandedBody = body,
                hasCopyOtpAction = false,
                hasMarkReadAction = true,
                hasDeleteAction = false,
                hasInlineReplyAction = false,
            )
        } else {
            MinimalNotificationContent(
                route = NotificationRoute.PERSONAL,
                senderName = resolvedSender,
                collapsedHeadline = body,
                expandedBody = body,
                hasCopyOtpAction = false,
                hasMarkReadAction = true,
                hasDeleteAction = false,
                hasInlineReplyAction = category == SmsCategory.PERSONAL,
            )
        }
    }

    private fun resolveSenderName(
        displayName: String,
        address: String,
        tx: ParsedTransaction?,
    ): String {
        val cleanDisplay = displayName.trim()
        if (cleanDisplay.isNotBlank() && !cleanDisplay.equals(address.trim(), ignoreCase = true)) {
            return cleanDisplay
        }
        val txBank = tx?.bankName?.trim().orEmpty()
        if (txBank.isNotBlank() && !txBank.equals(address.trim(), ignoreCase = true)) {
            return txBank
        }
        return cleanDisplay.ifBlank { address.ifBlank { "SandeshKosh" } }
    }
}
