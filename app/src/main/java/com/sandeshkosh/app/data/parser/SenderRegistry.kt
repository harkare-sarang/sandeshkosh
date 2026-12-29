package com.sandeshkosh.app.data.parser

enum class EntityRole {
    BANK_OR_CARD_ISSUER,
    EPFO,
    INSURER,
    TELECOM_BILLER,
    UTILITY_BILLER,
    WALLET_OR_FASTAG,
    PAYMENT_AGGREGATOR,
    MERCHANT,
    UNKNOWN,
}

data class SenderEntity(
    val rawSender: String,
    val coreSender: String,
    val dltSuffix: String?,
    val canonicalName: String,
    val role: EntityRole,
    val isPromotionalDlt: Boolean,
)

/**
 * Normalizes Indian TRAI DLT headers (`XX-CORE-S/T/P/G`) and maps known banks,
 * telecom/utility billers, wallets, FASTag issuers, and BBPS aggregators.
 */
object SenderRegistry {

    private val TRAI_DLT_REGEX = Regex("^[A-Z]{2}-([A-Z0-9]{3,11})(?:-([STPG]))?$")

    private data class RegistryEntry(
        val canonicalName: String,
        val role: EntityRole,
    )

    private val knownSenders: Map<String, RegistryEntry> = mapOf(
        // Telecom & Broadband Billers
        "AIRBIL" to RegistryEntry("Airtel", EntityRole.TELECOM_BILLER),
        "AIRBLK" to RegistryEntry("Airtel", EntityRole.TELECOM_BILLER),
        "AIRTEL" to RegistryEntry("Airtel", EntityRole.TELECOM_BILLER),
        "AIRPOST" to RegistryEntry("Airtel", EntityRole.TELECOM_BILLER),
        "AIRXST" to RegistryEntry("Airtel", EntityRole.TELECOM_BILLER),
        "JIOINF" to RegistryEntry("Jio", EntityRole.TELECOM_BILLER),
        "JIOFIB" to RegistryEntry("Jio", EntityRole.TELECOM_BILLER),
        "JIOBIL" to RegistryEntry("Jio", EntityRole.TELECOM_BILLER),
        "JIOPAY" to RegistryEntry("Jio", EntityRole.TELECOM_BILLER),
        "VICARE" to RegistryEntry("Vi", EntityRole.TELECOM_BILLER),
        "VODAFN" to RegistryEntry("Vi", EntityRole.TELECOM_BILLER),
        "VODA" to RegistryEntry("Vi", EntityRole.TELECOM_BILLER),
        "ACTFIB" to RegistryEntry("ACT Fibernet", EntityRole.TELECOM_BILLER),
        "BSNL" to RegistryEntry("BSNL", EntityRole.TELECOM_BILLER),
        "BSNLMB" to RegistryEntry("BSNL", EntityRole.TELECOM_BILLER),

        // Utility & DTH Billers
        "MSEDCL" to RegistryEntry("MSEDCL", EntityRole.UTILITY_BILLER),
        "MAHAVT" to RegistryEntry("MSEDCL", EntityRole.UTILITY_BILLER),
        "TATPLY" to RegistryEntry("Tata Play", EntityRole.UTILITY_BILLER),
        "TATAPL" to RegistryEntry("Tata Play", EntityRole.UTILITY_BILLER),
        "TSKY" to RegistryEntry("Tata Play", EntityRole.UTILITY_BILLER),
        "BESCOM" to RegistryEntry("BESCOM", EntityRole.UTILITY_BILLER),
        "ADANIE" to RegistryEntry("Adani Electricity", EntityRole.UTILITY_BILLER),
        "TORRNT" to RegistryEntry("Torrent Power", EntityRole.UTILITY_BILLER),
        "MNGL" to RegistryEntry("MNGL", EntityRole.UTILITY_BILLER),
        "IGL" to RegistryEntry("IGL", EntityRole.UTILITY_BILLER),
        "MAHGAS" to RegistryEntry("Mahanagar Gas", EntityRole.UTILITY_BILLER),

        // Insurers (excluded from Finance ACCOUNTS)
        "LICIND" to RegistryEntry("LIC", EntityRole.INSURER),
        "HDFCLF" to RegistryEntry("HDFC Life", EntityRole.INSURER),
        "SBILIF" to RegistryEntry("SBI Life", EntityRole.INSURER),
        "MAXLIF" to RegistryEntry("Max Life", EntityRole.INSURER),
        "ICICIP" to RegistryEntry("ICICI Prudential", EntityRole.INSURER),
        "BALIC" to RegistryEntry("Bajaj Allianz", EntityRole.INSURER),
        "TATAIA" to RegistryEntry("Tata AIA", EntityRole.INSURER),
        "STARHI" to RegistryEntry("Star Health", EntityRole.INSURER),

        // EPFO
        "EPFOHO" to RegistryEntry("EPFO", EntityRole.EPFO),
        "EPFOIN" to RegistryEntry("EPFO", EntityRole.EPFO),
        "EPFO" to RegistryEntry("EPFO", EntityRole.EPFO),

        // Banks & Card Issuers
        "HDFCBK" to RegistryEntry("HDFC Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "HDFCCC" to RegistryEntry("HDFC Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "ICICIB" to RegistryEntry("ICICI Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "ICICIC" to RegistryEntry("ICICI Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "ICICIT" to RegistryEntry("ICICI Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "SBICRD" to RegistryEntry("SBI Card", EntityRole.BANK_OR_CARD_ISSUER),
        "SBIINB" to RegistryEntry("SBI", EntityRole.BANK_OR_CARD_ISSUER),
        "SBIPSG" to RegistryEntry("SBI", EntityRole.BANK_OR_CARD_ISSUER),
        "CBSSBI" to RegistryEntry("SBI", EntityRole.BANK_OR_CARD_ISSUER),
        "SBIUPI" to RegistryEntry("SBI", EntityRole.BANK_OR_CARD_ISSUER),
        "AXISBK" to RegistryEntry("Axis Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "AXISCC" to RegistryEntry("Axis Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "BOIIND" to RegistryEntry("Bank of India", EntityRole.BANK_OR_CARD_ISSUER),
        "KOTAKB" to RegistryEntry("Kotak Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "IDFCFB" to RegistryEntry("IDFC First Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "AMEXIN" to RegistryEntry("Amex", EntityRole.BANK_OR_CARD_ISSUER),
        "INDUSB" to RegistryEntry("IndusInd Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "YESBNK" to RegistryEntry("Yes Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "RBLBNK" to RegistryEntry("RBL Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "PNBSMS" to RegistryEntry("PNB", EntityRole.BANK_OR_CARD_ISSUER),
        "PNBBNK" to RegistryEntry("PNB", EntityRole.BANK_OR_CARD_ISSUER),
        "CANBNK" to RegistryEntry("Canara Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "BARODB" to RegistryEntry("Bank of Baroda", EntityRole.BANK_OR_CARD_ISSUER),
        "BOBTXN" to RegistryEntry("Bank of Baroda", EntityRole.BANK_OR_CARD_ISSUER),
        "BOBSMS" to RegistryEntry("Bank of Baroda", EntityRole.BANK_OR_CARD_ISSUER),
        "UNIONB" to RegistryEntry("Union Bank of India", EntityRole.BANK_OR_CARD_ISSUER),
        "UBININ" to RegistryEntry("Union Bank of India", EntityRole.BANK_OR_CARD_ISSUER),
        "FEDBNK" to RegistryEntry("Federal Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "IDBIBK" to RegistryEntry("IDBI Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "CBINBK" to RegistryEntry("Central Bank of India", EntityRole.BANK_OR_CARD_ISSUER),
        "CITIBK" to RegistryEntry("Citibank", EntityRole.BANK_OR_CARD_ISSUER),
        "SCBANK" to RegistryEntry("Standard Chartered", EntityRole.BANK_OR_CARD_ISSUER),
        "HSBCIN" to RegistryEntry("HSBC", EntityRole.BANK_OR_CARD_ISSUER),
        "DBSBNK" to RegistryEntry("DBS Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "IOBCHN" to RegistryEntry("Indian Overseas Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "MAHABK" to RegistryEntry("Bank of Maharashtra", EntityRole.BANK_OR_CARD_ISSUER),
        "UCOBNK" to RegistryEntry("UCO Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "INDNBK" to RegistryEntry("Indian Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "PSBBNK" to RegistryEntry("Punjab & Sind Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "AUSFBL" to RegistryEntry("AU Small Finance Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "EQUITB" to RegistryEntry("Equitas Bank", EntityRole.BANK_OR_CARD_ISSUER),
        "BANDHN" to RegistryEntry("Bandhan Bank", EntityRole.BANK_OR_CARD_ISSUER),

        // Wallets, FASTag & Aggregators
        "PAYTM" to RegistryEntry("Paytm", EntityRole.WALLET_OR_FASTAG),
        "PYTM" to RegistryEntry("Paytm", EntityRole.WALLET_OR_FASTAG),
        "PHONPE" to RegistryEntry("PhonePe", EntityRole.WALLET_OR_FASTAG),
        "PHONEP" to RegistryEntry("PhonePe", EntityRole.WALLET_OR_FASTAG),
        "GPAY" to RegistryEntry("Google Pay", EntityRole.WALLET_OR_FASTAG),
        "MOBIKW" to RegistryEntry("Mobikwik", EntityRole.WALLET_OR_FASTAG),
        "FASTAG" to RegistryEntry("FASTag", EntityRole.WALLET_OR_FASTAG),
        "IHMCL" to RegistryEntry("FASTag", EntityRole.WALLET_OR_FASTAG),
        "CREDCL" to RegistryEntry("CRED", EntityRole.PAYMENT_AGGREGATOR),
        "AMZPAY" to RegistryEntry("Amazon Pay", EntityRole.PAYMENT_AGGREGATOR),
        "TATNEU" to RegistryEntry("Tata Neu", EntityRole.PAYMENT_AGGREGATOR),
        "BBPS" to RegistryEntry("BBPS", EntityRole.PAYMENT_AGGREGATOR),

        // Common Merchants & Gift Voucher Portals (excluded from Finance ACCOUNTS)
        "SWIGGY" to RegistryEntry("Swiggy", EntityRole.MERCHANT),
        "ZOMATO" to RegistryEntry("Zomato", EntityRole.MERCHANT),
        "AMAZON" to RegistryEntry("Amazon", EntityRole.MERCHANT),
        "FLPKRT" to RegistryEntry("Flipkart", EntityRole.MERCHANT),
        "BWKOOF" to RegistryEntry("Bewakoof", EntityRole.MERCHANT),
        "GYFTRR" to RegistryEntry("GyFTR", EntityRole.MERCHANT),
        "MYNTRA" to RegistryEntry("Myntra", EntityRole.MERCHANT),
        "NYKAA" to RegistryEntry("Nykaa", EntityRole.MERCHANT),
        "MEESHO" to RegistryEntry("Meesho", EntityRole.MERCHANT),
    )

    fun resolve(rawSender: String): SenderEntity {
        val normalized = rawSender.trim().uppercase()
        val match = TRAI_DLT_REGEX.matchEntire(normalized)
        val coreSender: String
        val dltSuffix: String?
        if (match != null) {
            coreSender = match.groupValues[1]
            dltSuffix = match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
        } else {
            coreSender = normalized.replace(Regex("[^A-Z0-9]"), "")
            dltSuffix = null
        }

        val entry = findRegistryEntry(coreSender)
        return SenderEntity(
            rawSender = rawSender,
            coreSender = coreSender,
            dltSuffix = dltSuffix,
            canonicalName = entry?.canonicalName ?: coreSender.ifBlank { rawSender },
            role = entry?.role ?: EntityRole.UNKNOWN,
            isPromotionalDlt = dltSuffix == "P",
        )
    }

    fun isAllowedFinanceRole(role: EntityRole): Boolean = role in setOf(
        EntityRole.BANK_OR_CARD_ISSUER,
        EntityRole.WALLET_OR_FASTAG,
        EntityRole.EPFO,
    )

    private fun findRegistryEntry(coreSender: String): RegistryEntry? {
        knownSenders[coreSender]?.let { return it }
        return knownSenders.entries.firstOrNull { (key, _) ->
            key.length >= 4 && coreSender.contains(key)
        }?.value
    }

    /**
     * Resolves a canonical biller label from sender + body for reconciliation & display.
     */
    fun resolveCanonicalBiller(sender: SenderEntity, body: String): String? {
        val lower = body.lowercase()
        val isCreditCardContext = lower.contains("credit card") || lower.contains("card ending") ||
            lower.contains("card xx") || lower.contains("card *")

        return when {
            lower.contains("airtel") || sender.canonicalName == "Airtel" -> "Airtel"
            lower.contains("msedcl") || lower.contains("mahavitaran") || sender.canonicalName == "MSEDCL" -> "MSEDCL"
            lower.contains("tata play") || lower.contains("tatasky") || sender.canonicalName == "Tata Play" -> "Tata Play"
            lower.contains("jio") || sender.canonicalName == "Jio" -> "Jio"
            lower.contains("vodafone") || Regex("\\bvi\\b").containsMatchIn(lower) || sender.canonicalName == "Vi" -> "Vi"
            lower.contains("bescom") || sender.canonicalName == "BESCOM" -> "BESCOM"
            lower.contains("adani electricity") || sender.canonicalName == "Adani Electricity" -> "Adani Electricity"
            lower.contains("torrent power") || sender.canonicalName == "Torrent Power" -> "Torrent Power"
            lower.contains("mngl") || sender.canonicalName == "MNGL" -> "MNGL"
            lower.contains("igl") || sender.canonicalName == "IGL" -> "IGL"
            lower.contains("act fibernet") || sender.canonicalName == "ACT Fibernet" -> "ACT Fibernet"
            lower.contains("bsnl") || sender.canonicalName == "BSNL" -> "BSNL"
            isCreditCardContext && (lower.contains("hdfc") || sender.canonicalName == "HDFC Bank") -> "HDFC Credit Card"
            isCreditCardContext && (lower.contains("icici") || sender.canonicalName == "ICICI Bank") -> "ICICI Credit Card"
            isCreditCardContext && (lower.contains("sbi") || sender.canonicalName == "SBI Card" || sender.canonicalName == "SBI") -> "SBI Credit Card"
            isCreditCardContext && (lower.contains("axis") || sender.canonicalName == "Axis Bank") -> "Axis Credit Card"
            isCreditCardContext && (lower.contains("kotak") || sender.canonicalName == "Kotak Bank") -> "Kotak Credit Card"
            isCreditCardContext && (lower.contains("amex") || sender.canonicalName == "Amex") -> "Amex Credit Card"
            isCreditCardContext && sender.role == EntityRole.BANK_OR_CARD_ISSUER -> "${sender.canonicalName} Credit Card"
            sender.role == EntityRole.TELECOM_BILLER || sender.role == EntityRole.UTILITY_BILLER -> sender.canonicalName
            else -> null
        }
    }
}
