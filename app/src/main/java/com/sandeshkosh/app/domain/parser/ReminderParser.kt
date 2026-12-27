package com.sandeshkosh.app.domain.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.roundToLong

enum class ReminderType {
    BILL,
    TRAIN,
    FLIGHT,
    DELIVERY,
    CUSTOM,
}

data class ParsedReminder(
    val type: ReminderType,
    val title: String,
    val subtitle: String,
    val dueDateText: String?,
    val amountPaise: Long?,
    val pnrOrTrackingCode: String?,
    val deliveryOtp: String?,
    val dedupKey: String? = null,
)

data class ParsedOffer(
    val brand: String,
    val category: String,
    val headline: String,
    val couponCode: String?,
)

@Serializable
data class UtilityCategoryRule(
    val code: String,
    val label: String,
    val keywords: List<String> = emptyList(),
)

@Serializable
data class BillerAliasRule(
    val code: String,
    val label: String,
    val keywords: List<String> = emptyList(),
    val allowedUtilities: List<String> = emptyList(),
)

@Serializable
data class ReminderRulesConfig(
    val version: Int = 1,
    val billKeywords: List<String> = emptyList(),
    val billExclusionRegexes: List<String> = emptyList(),
    val utilityCategories: List<UtilityCategoryRule> = emptyList(),
    val billerAliases: List<BillerAliasRule> = emptyList(),
    val trainPnrRegex: String,
    val trainNumberRegex: String,
    val flightPnrRegex: String,
    val flightCodeRegex: String,
    val deliveryKeywords: List<String> = emptyList(),
    val trackingCodeRegex: String,
    val amountRegex: String,
    val dueDateRegex: String,
    val offerKeywords: List<String> = emptyList(),
    val couponCodeRegex: String,
)

class ReminderParser(
    private val config: ReminderRulesConfig,
) {
    private val billKeywords = config.billKeywords.map { it.lowercase() }
    private val billExclusionPatterns = config.billExclusionRegexes.map { Pattern.compile(it) }
    private val deliveryKeywords = config.deliveryKeywords.map { it.lowercase() }
    private val offerKeywords = config.offerKeywords.map { it.lowercase() }

    private val trainPnrPattern = Pattern.compile(config.trainPnrRegex)
    private val trainNumberPattern = Pattern.compile(config.trainNumberRegex)
    private val flightPnrPattern = Pattern.compile(config.flightPnrRegex)
    private val flightCodePattern = Pattern.compile(config.flightCodeRegex)
    private val trackingCodePattern = Pattern.compile(config.trackingCodeRegex)
    private val amountPattern = Pattern.compile(config.amountRegex)
    private val dueDatePattern = Pattern.compile(config.dueDateRegex)
    private val couponCodePattern = Pattern.compile(config.couponCodeRegex)

    fun parseReminder(
        sender: String,
        body: String,
        detectedOtp: String? = null,
        messageTimestampMillis: Long = System.currentTimeMillis(),
    ): ParsedReminder? {
        if (body.isBlank()) return null
        val lowerBody = body.lowercase()

        // 1. IRCTC / Indian Railways Train
        val trainPnr = trainPnrPattern.matcher(body).let { if (it.find()) it.group(1) else null }
        if (trainPnr != null || lowerBody.contains("irctc")) {
            val trainNo = trainNumberPattern.matcher(body).let { if (it.find()) it.group(1) else null }
            val due = dueDatePattern.matcher(body).let { if (it.find()) it.group(1)?.trim() else null }
            return ParsedReminder(
                type = ReminderType.TRAIN,
                title = if (trainNo != null) "Train $trainNo • IRCTC" else "IRCTC Train Journey",
                subtitle = body.take(120),
                dueDateText = due,
                amountPaise = null,
                pnrOrTrackingCode = trainPnr,
                deliveryOtp = null,
                dedupKey = trainPnr?.let { "TRAIN|$it" },
            )
        }

        // 2. Domestic / International Flight
        val flightMatch = flightCodePattern.matcher(body)
        if (flightMatch.find()) {
            val flightCode = "${flightMatch.group(1)}-${flightMatch.group(2)}"
            val flightPnr = flightPnrPattern.matcher(body).let { if (it.find()) it.group(1)?.uppercase() else null }
            val due = dueDatePattern.matcher(body).let { if (it.find()) it.group(1)?.trim() else null }
            return ParsedReminder(
                type = ReminderType.FLIGHT,
                title = "Flight $flightCode",
                subtitle = body.take(120),
                dueDateText = due,
                amountPaise = null,
                pnrOrTrackingCode = flightPnr,
                deliveryOtp = null,
                dedupKey = flightPnr?.let { "FLIGHT|$it|$flightCode" },
            )
        }

        // 3. E-commerce Delivery / Delivery OTP
        if (deliveryKeywords.any { lowerBody.contains(it) }) {
            val tracking = trackingCodePattern.matcher(body).let { if (it.find()) it.group(1)?.uppercase() else null }
            val titleBrand = resolveBrandFromSender(sender, body)
            return ParsedReminder(
                type = ReminderType.DELIVERY,
                title = "$titleBrand Delivery",
                subtitle = body.take(120),
                dueDateText = "Today",
                amountPaise = null,
                pnrOrTrackingCode = tracking,
                deliveryOtp = detectedOtp,
                dedupKey = tracking?.let { "DELIVERY|$it" },
            )
        }

        // 4. Utility / Credit Card / EMI Bill Due (excluding paid receipts and refunds)
        if (billKeywords.any { lowerBody.contains(it) }) {
            if (isExcludedPaidOrRefund(body)) return null

            val amountPaise = amountPattern.matcher(body).let { m ->
                if (m.find()) parseAmountToPaise(m.group(1)) else null
            }
            val due = dueDatePattern.matcher(body).let { if (it.find()) it.group(1)?.trim() else null }
            if (amountPaise != null || due != null) {
                val utility = resolveUtilityCategory(lowerBody)
                val biller = resolveBillerFromBody(lowerBody, utility?.code)
                val title = buildBillTitle(utility, biller, sender, body)
                val dedupKey = buildBillDedupKey(
                    utilityCode = utility?.code,
                    billerCode = biller?.code,
                    amountPaise = amountPaise,
                    dueDateText = due,
                    referenceTimestampMillis = messageTimestampMillis,
                )
                return ParsedReminder(
                    type = ReminderType.BILL,
                    title = title,
                    subtitle = body.take(120),
                    dueDateText = due ?: "Upcoming",
                    amountPaise = amountPaise,
                    pnrOrTrackingCode = null,
                    deliveryOtp = null,
                    dedupKey = dedupKey,
                )
            }
        }

        return null
    }

    private fun isExcludedPaidOrRefund(body: String): Boolean =
        billExclusionPatterns.any { it.matcher(body).find() }

    private fun resolveUtilityCategory(lowerBody: String): UtilityCategoryRule? =
        config.utilityCategories.firstOrNull { rule ->
            rule.keywords.any { kw -> lowerBody.contains(kw.lowercase()) }
        }

    private fun resolveBillerFromBody(
        lowerBody: String,
        utilityCode: String?,
    ): BillerAliasRule? {
        return config.billerAliases.firstOrNull { rule ->
            val utilityAllowed = rule.allowedUtilities.isEmpty() ||
                utilityCode == null ||
                utilityCode in rule.allowedUtilities
            utilityAllowed && rule.keywords.any { kw -> lowerBody.contains(kw.lowercase()) }
        }
    }

    private fun buildBillTitle(
        utility: UtilityCategoryRule?,
        biller: BillerAliasRule?,
        sender: String,
        body: String,
    ): String {
        return when {
            utility != null && biller != null -> when (utility.code) {
                "POSTPAID", "BROADBAND", "DTH", "CREDIT_CARD", "INSURANCE" ->
                    "${biller.label} ${utility.label} Bill"
                else -> "${utility.label} Bill • ${biller.label}"
            }
            utility != null -> "${utility.label} Bill"
            biller != null -> "${biller.label} Bill Due"
            else -> "${resolveBrandFromSender(sender, body)} Bill Due"
        }
    }

    private fun buildBillDedupKey(
        utilityCode: String?,
        billerCode: String?,
        amountPaise: Long?,
        dueDateText: String?,
        referenceTimestampMillis: Long,
    ): String {
        val canonUtility = utilityCode ?: "BILL"
        val canonBiller = billerCode ?: "GENERIC"
        val canonAmount = when {
            amountPaise == null -> "NA"
            amountPaise % 100L == 0L -> (amountPaise / 100L).toString()
            else -> amountPaise.toString()
        }
        val canonDue = normalizeDueDateKey(dueDateText, referenceTimestampMillis)
        return "BILL|$canonUtility|$canonBiller|$canonAmount|$canonDue"
    }

    private fun normalizeDueDateKey(dueDateText: String?, referenceTimestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = referenceTimestampMillis }
        val refYear = cal.get(Calendar.YEAR)
        val refMonth = cal.get(Calendar.MONTH) + 1

        if (!dueDateText.isNullOrBlank()) {
            val tokens = dueDateText.trim()
                .split('-', '/', ' ')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (tokens.size >= 2) {
                val day = tokens[0].toIntOrNull()
                val month = tokens[1].toIntOrNull() ?: parseMonthNumber(tokens[1])
                if (day != null && month != null && day in 1..31 && month in 1..12) {
                    val explicitYear = tokens.getOrNull(2)?.toIntOrNull()?.let { y ->
                        if (y < 100) 2000 + y else y
                    }
                    val resolvedYear = explicitYear ?: if (refMonth >= 10 && month <= 3) refYear + 1 else refYear
                    return String.format(Locale.ENGLISH, "%04d-%02d-%02d", resolvedYear, month, day)
                }
            }
        }
        return String.format(Locale.ENGLISH, "CYCLE:%04d-%02d", refYear, refMonth)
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

    fun parseOffer(
        sender: String,
        brandName: String?,
        body: String,
    ): ParsedOffer? {
        if (body.isBlank()) return null
        val lowerBody = body.lowercase()
        if (!offerKeywords.any { lowerBody.contains(it) }) return null

        val coupon = couponCodePattern.matcher(body).let { m ->
            if (m.find()) m.group(1)?.uppercase() else null
        }
        val brand = brandName?.takeIf { it.isNotBlank() } ?: resolveBrandFromSender(sender, body)
        val category = when {
            lowerBody.contains("bank") || lowerBody.contains("card") || lowerBody.contains("icici") ||
                lowerBody.contains("hdfc") || lowerBody.contains("sbi") || lowerBody.contains("upi") -> "Banking"
            lowerBody.contains("swiggy") || lowerBody.contains("zomato") || lowerBody.contains("food") ||
                lowerBody.contains("pizza") || lowerBody.contains("cafe") -> "Food"
            lowerBody.contains("flight") || lowerBody.contains("indigo") || lowerBody.contains("hotel") ||
                lowerBody.contains("bus") || lowerBody.contains("makemytrip") -> "Travel"
            else -> "Shopping"
        }
        val headline = body.lineSequence().firstOrNull { it.isNotBlank() }?.take(96) ?: body.take(96)

        return ParsedOffer(
            brand = brand,
            category = category,
            headline = headline,
            couponCode = coupon,
        )
    }

    private fun resolveBrandFromSender(sender: String, body: String): String {
        val upper = "${sender.uppercase()} ${body.uppercase()}"
        return when {
            upper.contains("HDFC") -> "HDFC"
            upper.contains("ICICI") -> "ICICI"
            upper.contains("SBI") -> "SBI"
            upper.contains("AXIS") -> "Axis Bank"
            upper.contains("MSEDCL") -> "MSEDCL"
            upper.contains("AMAZON") || upper.contains("AZPAY") -> "Amazon"
            upper.contains("FLIPKT") || upper.contains("FLIPKART") -> "Flipkart"
            upper.contains("BLUDRT") || upper.contains("BLUEDART") -> "BlueDart"
            upper.contains("DELHIV") -> "Delhivery"
            upper.contains("SWIGGY") -> "Swiggy"
            upper.contains("ZOMATO") -> "Zomato"
            upper.contains("AIRTEL") -> "Airtel"
            upper.contains("JIO") -> "Jio"
            else -> sender.substringAfter("-").substringBefore("-").ifBlank { sender }
        }
    }

    private fun parseAmountToPaise(raw: String?): Long? {
        val cleaned = raw?.replace(",", "")?.trim() ?: return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return (value * 100.0).roundToLong()
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(rawJson: String): ReminderParser =
            ReminderParser(json.decodeFromString(rawJson))

        fun fromStream(inputStream: InputStream): ReminderParser =
            fromJson(inputStream.bufferedReader().use { it.readText() })
    }
}
