package com.sandeshkosh.app.domain.parser.bill

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern
import kotlin.math.roundToLong

data class ExtractedBillFields(
    val amountDuePaise: Long?,
    val minimumDuePaise: Long?,
    val dueDateMillis: Long?,
    val dueDateText: String?,
    val accountIdentifier: String?,
)

/**
 * Stage 3 — High-precision field extractor.
 * Prefers Total Due over Min Due, resolves relative Indian dates against the SMS arrival timestamp,
 * and normalizes consumer/card/phone identifiers cleanly.
 */
object BillFieldExtractor {

    private val totalDuePattern = Pattern.compile(
        "(?i)(?:total\\s+(?:amount\\s+)?due|bill\\s+(?:amount|of)|amount\\s+(?:due|payable)|payable\\s+(?:amount|by)?|payment\\s+of)\\s*(?:is|of|:|-)?\\s*(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.\\d{1,2})?)"
    )

    private val minDuePattern = Pattern.compile(
        "(?i)min(?:imum)?\\s+(?:amount\\s+)?due\\s*(?:is|of|:|-)?\\s*(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.\\d{1,2})?)"
    )

    private val genericCurrencyPattern = Pattern.compile(
        "(?i)(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.\\d{1,2})?)"
    )

    private val excludedCurrencyPrefix = Pattern.compile(
        "(?i)(?:min(?:imum)?\\s+(?:amount\\s+)?due|cashback|late\\s+fee|penalty|save|discount|reward)\\s*[:\\-]?\\s*$"
    )

    private val dueDateKeywordPattern = Pattern.compile(
        "(?i)(?:due\\s+(?:on|by|date)|pay\\s+(?:by|before)|last\\s+date|payable\\s+(?:by|on)|due\\s+|by\\s+)\\s*[:\\-]?\\s*(today|tomorrow|\\d{1,2}[-/\\.\\s](?:\\d{1,2}|[A-Za-z]{3,9})(?:[-/\\.\\s]\\d{2,4})?)"
    )

    private val cardMaskPattern = Pattern.compile(
        "(?i)(?:credit\\s+card|card|a/c|acct|account)\\s*(?:ending\\s*(?:with|in)?|no\\.?|number)?\\s*[xX*•\\-]+(\\d{4})\\b"
    )

    private val consumerOrMobilePattern = Pattern.compile(
        "(?i)(?:consumer\\s*(?:no\\.?|number|id)?|ca\\s*(?:no\\.?|number)?|relationship\\s*id|mobile\\s*(?:no\\.?|number)?|number|no\\.?|for\\s+(?:your\\s+)?(?:airtel|jio|mobile|number)?\\s*)\\s*[:\\-#]?\\s*(\\d{8,14})\\b"
    )

    private val standaloneParenthesizedMobile = Pattern.compile("\\((\\d{10})\\)")

    fun extract(
        body: String,
        messageTimestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): ExtractedBillFields {
        val minDue = minDuePattern.matcher(body).let { m ->
            if (m.find()) parseAmountToPaise(m.group(1)) else null
        }

        val amountDue = extractPrimaryAmount(body)

        val (dueMillis, dueText) = extractDueDate(body, messageTimestampMillis, timeZone)
        val accountId = extractAccountIdentifier(body)

        return ExtractedBillFields(
            amountDuePaise = amountDue,
            minimumDuePaise = minDue,
            dueDateMillis = dueMillis,
            dueDateText = dueText,
            accountIdentifier = accountId,
        )
    }

    private fun extractPrimaryAmount(body: String): Long? {
        val explicitMatcher = totalDuePattern.matcher(body)
        if (explicitMatcher.find()) {
            val parsed = parseAmountToPaise(explicitMatcher.group(1))
            if (parsed != null && parsed > 0L) return parsed
        }

        val genericMatcher = genericCurrencyPattern.matcher(body)
        while (genericMatcher.find()) {
            val startIdx = genericMatcher.start()
            val prefixWindow = body.substring((startIdx - 28).coerceAtLeast(0), startIdx)
            if (excludedCurrencyPrefix.matcher(prefixWindow).find()) {
                continue
            }
            val parsed = parseAmountToPaise(genericMatcher.group(1))
            if (parsed != null && parsed > 0L) return parsed
        }
        return null
    }

    private fun extractDueDate(
        body: String,
        messageTimestampMillis: Long,
        timeZone: TimeZone,
    ): Pair<Long?, String?> {
        val matcher = dueDateKeywordPattern.matcher(body)
        if (!matcher.find()) return null to null
        val raw = matcher.group(1)?.trim() ?: return null to null
        val cal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
            timeInMillis = messageTimestampMillis
        }

        if (raw.equals("today", ignoreCase = true)) {
            val normalized = toLocalNoon(cal)
            return normalized to formatDisplayDate(normalized, timeZone)
        }
        if (raw.equals("tomorrow", ignoreCase = true)) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val normalized = toLocalNoon(cal)
            return normalized to formatDisplayDate(normalized, timeZone)
        }

        val tokens = raw.split('-', '/', '.', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (tokens.size < 2) return null to raw

        val day = tokens[0].toIntOrNull() ?: return null to raw
        val month = tokens[1].toIntOrNull() ?: parseMonthNumber(tokens[1]) ?: return null to raw
        if (day !in 1..31 || month !in 1..12) return null to raw

        val refYear = cal.get(Calendar.YEAR)
        val refMonth = cal.get(Calendar.MONTH) + 1
        val explicitYear = tokens.getOrNull(2)?.toIntOrNull()?.let { y ->
            if (y < 100) 2000 + y else y
        }
        val resolvedYear = explicitYear ?: if (refMonth >= 10 && month <= 3) refYear + 1 else refYear

        val targetCal = Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
            clear()
            set(resolvedYear, month - 1, day, 12, 0, 0)
        }
        val dueMillis = targetCal.timeInMillis
        return dueMillis to formatDisplayDate(dueMillis, timeZone)
    }

    private fun extractAccountIdentifier(body: String): String? {
        cardMaskPattern.matcher(body).let { m ->
            if (m.find()) return m.group(1)
        }
        consumerOrMobilePattern.matcher(body).let { m ->
            if (m.find()) return m.group(1)
        }
        standaloneParenthesizedMobile.matcher(body).let { m ->
            if (m.find()) return m.group(1)
        }
        return null
    }

    private fun toLocalNoon(cal: Calendar): Long = Calendar.getInstance(cal.timeZone, Locale.ENGLISH).apply {
        clear()
        set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH), 12, 0, 0)
    }.timeInMillis

    private fun formatDisplayDate(millis: Long, timeZone: TimeZone): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
            this.timeZone = timeZone
        }
        return sdf.format(Date(millis))
    }

    private fun parseMonthNumber(token: String): Int? = when (token.lowercase(Locale.ENGLISH).take(3)) {
        "jan" -> 1
        "feb" -> 2
        "mar" -> 3
        "apr" -> 4
        "may" -> 5
        "jun" -> 6
        "jul" -> 7
        "aug" -> 8
        "sep" -> 9
        "oct" -> 10
        "nov" -> 11
        "dec" -> 12
        else -> null
    }

    private fun parseAmountToPaise(raw: String?): Long? {
        val cleaned = raw?.replace(",", "")?.trim() ?: return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return (value * 100.0).roundToLong()
    }
}
