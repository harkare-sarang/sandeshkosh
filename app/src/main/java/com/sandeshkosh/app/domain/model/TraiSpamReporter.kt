package com.sandeshkosh.app.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats official TRAI DND spam complaints to shortcode 1909:
 * "<Brief description>, <Sender header/number>, <dd/MM/yy>"
 */
object TraiSpamReporter {
    const val SHORTCODE_1909 = "1909"

    fun buildComplaintSmsBody(
        senderAddress: String,
        messageSnippet: String,
        timestampMillis: Long,
    ): String {
        val dateStr = SimpleDateFormat("dd/MM/yy", Locale.ENGLISH).format(Date(timestampMillis))
        val cleanSnippet = messageSnippet
            .replace(",", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(50)
            .ifBlank { "Unsolicited commercial spam SMS" }
        val cleanSender = senderAddress.trim().ifBlank { "UNKNOWN" }
        return "$cleanSnippet, $cleanSender, $dateStr"
    }
}
