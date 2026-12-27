package com.sandeshkosh.app.domain.parser

import com.sandeshkosh.app.domain.model.SmsCategory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream

@Serializable
data class DltEntityRule(
    val brand: String,
    val category: String,
    val type: String = "OTHER",
)

@Serializable
data class DltRulesConfig(
    val version: Int = 1,
    val dltHeaderRegex: String,
    val legacyHeaderRegex: String,
    val suffixDefaults: Map<String, String> = emptyMap(),
    val transactionalKeywords: List<String> = emptyList(),
    val promotionalKeywords: List<String> = emptyList(),
    val entities: Map<String, DltEntityRule> = emptyMap(),
)

data class SmsClassificationResult(
    val category: SmsCategory,
    val brandName: String?,
    val dltEntityId: String?,
    val normalizedSenderKey: String,
    val isDltCommercial: Boolean,
)

class SmsClassifier(
    private val config: DltRulesConfig,
) {
    private val dltPattern = Regex(config.dltHeaderRegex, RegexOption.IGNORE_CASE)
    private val legacyPattern = Regex(config.legacyHeaderRegex, RegexOption.IGNORE_CASE)
    private val transactionalKeywords = config.transactionalKeywords.map { it.lowercase() }
    private val promotionalKeywords = config.promotionalKeywords.map { it.lowercase() }

    fun normalizeSenderKey(address: String): String {
        val trimmed = address.trim()
        if (trimmed.isBlank()) return "UNKNOWN"

        val dltMatch = dltPattern.matchEntire(trimmed.uppercase())
        if (dltMatch != null) {
            return dltMatch.groupValues[1].uppercase()
        }
        val legacyMatch = legacyPattern.matchEntire(trimmed.uppercase())
        if (legacyMatch != null) {
            return legacyMatch.groupValues[1].uppercase()
        }

        val digitsOnly = trimmed.filter { it.isDigit() }
        val hasLetters = trimmed.any { it.isLetter() }
        if (!hasLetters && digitsOnly.length >= 10) {
            val lastTen = digitsOnly.takeLast(10)
            return if (digitsOnly.length == 10 || trimmed.startsWith("+91") || digitsOnly.startsWith("91") || digitsOnly.startsWith("0")) {
                "+91$lastTen"
            } else {
                "+$digitsOnly"
            }
        }
        return trimmed.uppercase()
    }

    fun classify(
        address: String,
        body: String,
        overrideCategory: SmsCategory? = null,
        overrideBrandName: String? = null,
    ): SmsClassificationResult {
        val normalizedKey = normalizeSenderKey(address)
        val upperAddress = address.trim().uppercase()

        val dltMatch = dltPattern.matchEntire(upperAddress)
        val legacyMatch = if (dltMatch == null) legacyPattern.matchEntire(upperAddress) else null
        val entityId = (dltMatch?.groupValues?.getOrNull(1) ?: legacyMatch?.groupValues?.getOrNull(1))
            ?.uppercase()
            ?.takeIf { it.isNotBlank() }
        val suffix = dltMatch?.groupValues?.getOrNull(2)?.uppercase()?.takeIf { it.isNotBlank() }

        val entityRule = entityId?.let { config.entities[it] }
            ?: config.entities[normalizedKey]

        val digitsOnly = address.filter { it.isDigit() }
        val hasLetters = address.any { it.isLetter() }
        val isShortCode = !hasLetters && digitsOnly.length in 3..7
        val isDltCommercial = entityId != null || hasLetters || isShortCode

        val resolvedBrand = overrideBrandName?.takeIf { it.isNotBlank() }
            ?: entityRule?.brand

        if (overrideCategory != null) {
            return SmsClassificationResult(
                category = overrideCategory,
                brandName = resolvedBrand,
                dltEntityId = entityId,
                normalizedSenderKey = normalizedKey,
                isDltCommercial = isDltCommercial,
            )
        }

        if (!isDltCommercial) {
            return SmsClassificationResult(
                category = SmsCategory.PERSONAL,
                brandName = resolvedBrand,
                dltEntityId = null,
                normalizedSenderKey = normalizedKey,
                isDltCommercial = false,
            )
        }

        val lowerBody = body.lowercase()
        val hasTransactionalSignal = transactionalKeywords.any { lowerBody.contains(it) }
        val hasPromotionalSignal = promotionalKeywords.any { lowerBody.contains(it) }

        val category = when {
            suffix == "P" && !hasTransactionalSignal -> SmsCategory.PROMOTIONS
            hasPromotionalSignal && !hasStrongTransactionalSignal(lowerBody) -> SmsCategory.PROMOTIONS
            hasTransactionalSignal -> SmsCategory.TRANSACTIONS
            suffix != null -> parseCategory(config.suffixDefaults[suffix]) ?: SmsCategory.PROMOTIONS
            entityRule != null -> parseCategory(entityRule.category) ?: SmsCategory.PROMOTIONS
            else -> SmsCategory.PROMOTIONS
        }

        return SmsClassificationResult(
            category = category,
            brandName = resolvedBrand,
            dltEntityId = entityId,
            normalizedSenderKey = normalizedKey,
            isDltCommercial = true,
        )
    }

    private fun hasStrongTransactionalSignal(lowerBody: String): Boolean {
        return lowerBody.contains("otp") ||
            lowerBody.contains("one time password") ||
            lowerBody.contains("verification code") ||
            lowerBody.contains("debited") ||
            lowerBody.contains("credited") ||
            lowerBody.contains("withdrawn") ||
            lowerBody.contains("avl bal") ||
            lowerBody.contains("available balance") ||
            lowerBody.contains("pnr") ||
            lowerBody.contains("out for delivery") ||
            lowerBody.contains("statement") ||
            lowerBody.contains("bill due") ||
            lowerBody.contains("total due")
    }

    private fun parseCategory(raw: String?): SmsCategory? =
        raw?.let { runCatching { SmsCategory.valueOf(it.uppercase()) }.getOrNull() }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(rawJson: String): SmsClassifier {
            val config = json.decodeFromString<DltRulesConfig>(rawJson)
            return SmsClassifier(config)
        }

        fun fromStream(inputStream: InputStream): SmsClassifier =
            fromJson(inputStream.bufferedReader().use { it.readText() })
    }
}
