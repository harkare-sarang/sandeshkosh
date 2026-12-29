package com.sandeshkosh.app.domain.model

import java.util.Locale

/**
 * Pure-Kotlin display-only merchant name formatter.
 * Raw SMS text and Room transaction strings stay unmodified; this formats shouting ALL-CAPS
 * strings into readable Title Case while preserving known acronyms/abbreviations.
 */
object MerchantNameFormatter {

    private val PRESERVED_ACRONYMS = setOf(
        "UPI", "IMPS", "NEFT", "RTGS", "ATM", "EMI", "POS", "BBPS", "IRCTC",
        "HDFC", "ICICI", "SBI", "BOI", "KFC", "PVT", "LTD", "LLP", "PNB",
        "IDBI", "IDFC", "RBL", "LIC", "NSE", "BSE", "SIP", "GST", "PAN",
        "ITR", "CPC", "EV", "HPCL", "BPCL", "IOCL", "DTH", "TV", "BSNL",
        "VI", "CRED", "MSEDCL", "BESCOM", "MNGL", "IGL",
    )

    private val LEADING_NOISE_REGEX = Regex(
        "^(?:(?:upi|imps|neft|rtgs|vpa|info|pos|ecom|bil|mmt|pay)[/\\-_:\\s]+)+",
        RegexOption.IGNORE_CASE,
    )

    private val TRAILING_NOISE_REGEX = Regex("[\\s.,;:/\\-_#]+$")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun format(rawMerchant: String): String {
        val trimmed = rawMerchant.trim()
        if (trimmed.isBlank()) return ""

        var cleaned = trimmed
        if (cleaned.contains("@")) {
            cleaned = cleaned.substringBefore("@")
        }
        cleaned = LEADING_NOISE_REGEX.replace(cleaned, "")
        cleaned = TRAILING_NOISE_REGEX.replace(cleaned, "")
        cleaned = cleaned.replace('_', ' ').replace(MULTI_SPACE_REGEX, " ").trim()
        if (cleaned.isBlank()) return trimmed

        return cleaned.split(" ").joinToString(" ") { token ->
            formatToken(token)
        }
    }

    private fun formatToken(token: String): String {
        if (token.isBlank()) return ""
        val cleanLetters = token.trim('.', ',', '-', '&')
        val upper = cleanLetters.uppercase(Locale.ENGLISH)
        if (upper in PRESERVED_ACRONYMS) {
            return token.uppercase(Locale.ENGLISH)
        }
        // Preserve already-clean mixed case (e.g. "PhonePe", "iPhone", "McDonald's")
        val hasUpper = cleanLetters.any { it.isUpperCase() }
        val hasLower = cleanLetters.any { it.isLowerCase() }
        if (hasUpper && hasLower) {
            return token
        }
        // Convert ALL-CAPS or all-lowercase tokens to clean Title Case
        val lower = token.lowercase(Locale.ENGLISH)
        return lower.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ENGLISH) else ch.toString()
        }
    }

    fun initials(formattedName: String): String {
        val words = formattedName
            .split(Regex("[\\s\\-/&]+"))
            .map { it.filter(Char::isLetterOrDigit) }
            .filter { it.isNotBlank() }
        return when {
            words.isEmpty() -> "?"
            words.size == 1 -> words[0].take(2).uppercase(Locale.ENGLISH)
            else -> "${words[0].first()}${words[1].first()}".uppercase(Locale.ENGLISH)
        }
    }
}

/**
 * Pure-Kotlin privacy mask formatter guaranteeing zero monetary leakage when masked.
 */
object FinanceMaskFormatter {
    const val MASKED_AMOUNT = "••••••"
    const val MASKED_PERCENT = "••%"

    fun formatCurrency(
        paise: Long,
        isMasked: Boolean,
        includePlusSign: Boolean = false,
        isDebit: Boolean = false,
        alwaysShowDecimals: Boolean = false,
    ): String {
        if (isMasked) return MASKED_AMOUNT
        return formatInrFromPaise(
            paise = paise,
            includePlusSign = includePlusSign,
            isDebit = isDebit,
            alwaysShowDecimals = alwaysShowDecimals,
        )
    }

    fun formatPercent(percent: Int, isMasked: Boolean): String {
        if (isMasked) return MASKED_PERCENT
        return "$percent%"
    }
}
