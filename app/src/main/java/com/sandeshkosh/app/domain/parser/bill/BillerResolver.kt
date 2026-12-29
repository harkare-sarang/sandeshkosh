package com.sandeshkosh.app.domain.parser.bill

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream

enum class BillerCategory(val defaultTitle: String) {
    CREDIT_CARD("Credit Card Bill"),
    ELECTRICITY("Electricity Bill"),
    POSTPAID_MOBILE("Postpaid Bill"),
    BROADBAND("Broadband Bill"),
    GAS("Gas Bill"),
    WATER("Water Bill"),
    INSURANCE("Insurance Premium"),
    DTH("DTH Bill"),
    LOAN_EMI("Loan EMI"),
    OTHER_BILL("Bill Due"),
}

@Serializable
data class AggregatorRule(
    val code: String,
    val displayName: String,
    val senderKeywords: List<String> = emptyList(),
    val bodyKeywords: List<String> = emptyList(),
)

@Serializable
data class UtilityCategoryRuleConfig(
    val category: String,
    val displayLabel: String,
    val keywords: List<String> = emptyList(),
)

@Serializable
data class BillerRegistryEntry(
    val code: String,
    val displayName: String,
    val shortName: String,
    val category: String,
    val isDualRoleTelecom: Boolean = false,
    val senderTokens: List<String> = emptyList(),
    val bodyAliases: List<String> = emptyList(),
)

@Serializable
data class BillerRegistryConfig(
    val version: Int = 1,
    val aggregators: List<AggregatorRule> = emptyList(),
    val utilityCategories: List<UtilityCategoryRuleConfig> = emptyList(),
    val billers: List<BillerRegistryEntry> = emptyList(),
)

data class ResolvedBiller(
    val category: BillerCategory,
    val actualBillerName: String,
    val canonicalBillerCode: String,
    val isDirectBillerSource: Boolean,
    val gatewayName: String?,
)

/**
 * Stage 2 — Separates BBPS payment aggregators/gateways from actual billers.
 * Enforces the Dual-Role rule so Airtel/Jio never steal ownership of Electricity/Gas/Card bills.
 */
class BillerResolver(
    private val config: BillerRegistryConfig,
) {
    fun resolve(
        sender: String,
        body: String,
        accountIdentifier: String? = null,
    ): ResolvedBiller? {
        val upperSender = sender.uppercase()
        val lowerBody = body.lowercase()

        val detectedAggregator = detectAggregator(upperSender, lowerBody)
        val detectedCategory = detectUtilityCategory(lowerBody)

        // Scan body FIRST for an actual biller compatible with detected utility category
        val matchedBiller = findBillerInBody(lowerBody, detectedCategory)
            ?: if (detectedAggregator == null) findBillerFromSender(upperSender, detectedCategory) else null

        // Zero sender fallback bug: if sender is a known aggregator and neither a biller nor a utility
        // category can be determined from the SMS body, reject as ambiguous.
        if (matchedBiller == null && detectedCategory == null) {
            return null
        }

        val isMerchantMandate = MERCHANT_RECURRING_MANDATE_REGEX.containsMatchIn(lowerBody)
        val rawCategory = matchedBiller?.let { parseCategory(it.category) }
            ?: detectedCategory
            ?: BillerCategory.OTHER_BILL
        val finalCategory = if (rawCategory == BillerCategory.CREDIT_CARD && isMerchantMandate) {
            BillerCategory.OTHER_BILL
        } else {
            rawCategory
        }

        val canonicalCode = if (finalCategory == BillerCategory.OTHER_BILL && isMerchantMandate) {
            "MERCHANT_RECURRING_${accountIdentifier ?: "CARD"}"
        } else {
            matchedBiller?.code ?: "GENERIC_${finalCategory.name}"
        }
        val baseTitle = if (finalCategory == BillerCategory.OTHER_BILL && isMerchantMandate) {
            "Recurring Card Payment"
        } else {
            matchedBiller?.displayName ?: finalCategory.defaultTitle
        }
        val formattedTitle = if (finalCategory == BillerCategory.CREDIT_CARD &&
            !accountIdentifier.isNullOrBlank() &&
            accountIdentifier.length == 4
        ) {
            "$baseTitle (••$accountIdentifier)"
        } else {
            baseTitle
        }

        val isThirdPartyGateway = detectedAggregator != null && !(
            matchedBiller != null &&
                matchedBiller.isDualRoleTelecom &&
                detectedAggregator.code in setOf("AIRTEL_THANKS", "JIOPAY") &&
                matchedBiller.senderTokens.any { upperSender.contains(it) }
            )

        val isDirectSource = when {
            isThirdPartyGateway -> false
            matchedBiller != null && matchedBiller.senderTokens.any { upperSender.contains(it) } -> true
            detectedAggregator == null && matchedBiller != null -> true
            else -> false
        }

        val viaGateway = if (isDirectSource) null else detectedAggregator?.displayName

        return ResolvedBiller(
            category = finalCategory,
            actualBillerName = formattedTitle,
            canonicalBillerCode = canonicalCode,
            isDirectBillerSource = isDirectSource,
            gatewayName = viaGateway,
        )
    }

    private fun detectAggregator(upperSender: String, lowerBody: String): AggregatorRule? {
        return config.aggregators.firstOrNull { agg ->
            agg.senderKeywords.any { upperSender.contains(it) } ||
                agg.bodyKeywords.any { lowerBody.contains(it) }
        }
    }

    private fun detectUtilityCategory(lowerBody: String): BillerCategory? {
        val rule = config.utilityCategories.firstOrNull { cfg ->
            cfg.keywords.any { kw -> lowerBody.contains(kw) }
        } ?: return null
        return parseCategory(rule.category)
    }

    private fun findBillerInBody(
        lowerBody: String,
        detectedCategory: BillerCategory?,
    ): BillerRegistryEntry? {
        // Check explicit category-compatible billers first, preferring longer alias matches
        val candidates = config.billers.filter { entry ->
            val entryCat = parseCategory(entry.category)
            val categoryCompatible = when {
                detectedCategory == null -> true
                entryCat == detectedCategory -> true
                entry.isDualRoleTelecom && detectedCategory in setOf(
                    BillerCategory.POSTPAID_MOBILE,
                    BillerCategory.BROADBAND,
                    BillerCategory.DTH,
                ) -> true
                else -> false
            }
            categoryCompatible && entry.bodyAliases.any { alias -> lowerBody.contains(alias) }
        }
        return candidates.maxByOrNull { entry ->
            entry.bodyAliases.filter { lowerBody.contains(it) }.maxOfOrNull { it.length } ?: 0
        }
    }

    private fun findBillerFromSender(
        upperSender: String,
        detectedCategory: BillerCategory?,
    ): BillerRegistryEntry? {
        return config.billers.firstOrNull { entry ->
            val entryCat = parseCategory(entry.category)
            val categoryCompatible = detectedCategory == null || entryCat == detectedCategory
            categoryCompatible && entry.senderTokens.any { token -> upperSender.contains(token) }
        }
    }

    private fun parseCategory(raw: String): BillerCategory =
        runCatching { BillerCategory.valueOf(raw) }.getOrDefault(BillerCategory.OTHER_BILL)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        private val MERCHANT_RECURRING_MANDATE_REGEX = Regex(
            "(?i)\\b(?:azure|microsoft|netflix|spotify|apple|google\\s+(?:play|one|cloud)|amazon\\s+prime|hotstar|youtube|standing\\s+instruction|e[-\\s]?mandate|si\\s+hub|auto[-\\s]?debit|pre[-\\s]?debit|subscription|recurring\\s+payment)\\b"
        )

        fun fromJson(rawJson: String): BillerResolver =
            BillerResolver(json.decodeFromString(rawJson))

        fun fromStream(inputStream: InputStream): BillerResolver =
            fromJson(inputStream.bufferedReader().use { it.readText() })
    }
}
