package com.sandeshkosh.app.domain.parser

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.FinanceMaskFormatter
import com.sandeshkosh.app.domain.model.MerchantNameFormatter
import org.junit.Before
import org.junit.Test
import java.io.File

class AccountDetailAndMerchantTest {

    private lateinit var parser: FinanceParser

    @Before
    fun setUp() {
        val candidates = listOf(
            File("src/main/assets/rules/bank_patterns.json"),
            File("app/src/main/assets/rules/bank_patterns.json"),
        )
        val file = candidates.first { it.exists() }
        parser = FinanceParser.fromJson(file.readText())
    }

    // -------------------------------------------------------------------------
    // 1. First-Party Debit vs. Counterparty Credit Polarity (UPI Debits)
    // -------------------------------------------------------------------------

    @Test
    fun `classifies UPI debit with counterparty credited-to clause as DEBIT and formats merchant`() {
        val sms = "Rs. 325.00 debited from A/c XX1122 via UPI and credited to SUNRISE DAIRY"
        val parsed = parser.parse("JD-BOIIND-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.direction).isEqualTo(TransactionDirection.DEBIT)
        assertThat(parsed.accountMask).isEqualTo("••1122")
        assertThat(parsed.bankName).isEqualTo("Bank of India")
        assertThat(parsed.amountPaise).isEqualTo(32500L)
        assertThat(MerchantNameFormatter.format(parsed.merchantOrCounterparty)).isEqualTo("Sunrise Dairy")
    }

    @Test
    fun `classifies first-party IMPS inflow as CREDIT and formats merchant`() {
        val sms = "Your A/c XX1122 is credited by Rs. 50,000.00 via IMPS from ACME CORP"
        val parsed = parser.parse("JD-BOIIND-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.direction).isEqualTo(TransactionDirection.CREDIT)
        assertThat(parsed.accountMask).isEqualTo("••1122")
        assertThat(parsed.amountPaise).isEqualTo(5_000_000L)
        assertThat(MerchantNameFormatter.format(parsed.merchantOrCounterparty)).isEqualTo("Acme Corp")
    }

    @Test
    fun `classifies Bank of India debit with semicolon credited-to shop clause as DEBIT`() {
        val sms = "Rs. 1,148 debited from BOI A/c XX1122 on 20-Nov; credited to CITY COLLECTION"
        val parsed = parser.parse("VM-BOIIND-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.direction).isEqualTo(TransactionDirection.DEBIT)
        assertThat(parsed.accountMask).isEqualTo("••1122")
        assertThat(parsed.bankName).isEqualTo("Bank of India")
        assertThat(parsed.amountPaise).isEqualTo(114800L)
        assertThat(MerchantNameFormatter.format(parsed.merchantOrCounterparty)).isEqualTo("City Collection")
    }

    // -------------------------------------------------------------------------
    // 2. MerchantNameFormatter Display Formatting
    // -------------------------------------------------------------------------

    @Test
    fun `formats ALL-CAPS merchants to Title Case while preserving acronyms and trimming noise`() {
        assertThat(MerchantNameFormatter.format("SUNRISE DAIRY")).isEqualTo("Sunrise Dairy")
        assertThat(MerchantNameFormatter.format("METRO PHARMACY")).isEqualTo("Metro Pharmacy")
        assertThat(MerchantNameFormatter.format("IRCTC RAIL UPI")).isEqualTo("IRCTC Rail UPI")
        assertThat(MerchantNameFormatter.format("HDFC BANK ATM")).isEqualTo("HDFC Bank ATM")
        assertThat(MerchantNameFormatter.format("UPI/FRESH MART PVT LTD.")).isEqualTo("Fresh Mart PVT LTD")
        assertThat(MerchantNameFormatter.format("KFC INDIA")).isEqualTo("KFC India")
        assertThat(MerchantNameFormatter.initials("Sunrise Dairy")).isEqualTo("SD")
        assertThat(MerchantNameFormatter.initials("IRCTC Rail UPI")).isEqualTo("IR")
    }

    // -------------------------------------------------------------------------
    // 3. Privacy Mask Formatter
    // -------------------------------------------------------------------------

    @Test
    fun `masks all monetary figures cleanly when privacy mask is enabled`() {
        assertThat(FinanceMaskFormatter.formatCurrency(1_944_821L, isMasked = true)).isEqualTo("••••••")
        assertThat(FinanceMaskFormatter.formatCurrency(32_500L, isMasked = true, isDebit = true)).isEqualTo("••••••")
        assertThat(FinanceMaskFormatter.formatCurrency(5_000_000L, isMasked = true, includePlusSign = true)).isEqualTo("••••••")
        assertThat(FinanceMaskFormatter.formatPercent(17, isMasked = true)).isEqualTo("••%")

        assertThat(FinanceMaskFormatter.formatCurrency(1_944_821L, isMasked = false)).isEqualTo("₹19,448.21")
        assertThat(FinanceMaskFormatter.formatCurrency(32_500L, isMasked = false, isDebit = true)).isEqualTo("-₹325")
        assertThat(FinanceMaskFormatter.formatCurrency(5_000_000L, isMasked = false, includePlusSign = true)).isEqualTo("+₹50,000")
        assertThat(FinanceMaskFormatter.formatPercent(17, isMasked = false)).isEqualTo("17%")
    }

    // -------------------------------------------------------------------------
    // 4. Credit Card Limit Math & Graceful Fallback
    // -------------------------------------------------------------------------

    @Test
    fun `computes credit card used, remaining, and utilization from effectiveTotalLimit without fabrication`() {
        // Case A: Manual limit set + latest available limit from SMS
        val summary = FinanceLedgerEngine.computeCreditCardLimitSummary(
            manualTotalLimitPaise = 20_000_000L, // ₹2,00,000
            parsedTotalLimitPaise = null,
            latestAvailableLimitPaise = 16_540_000L, // ₹1,65,400
            currentCycleSpendPaise = 1_845_000L, // ₹18,450
        )
        assertThat(summary.effectiveTotalLimitPaise).isEqualTo(20_000_000L)
        assertThat(summary.remainingLimitPaise).isEqualTo(16_540_000L)
        assertThat(summary.usedLimitPaise).isEqualTo(3_460_000L) // ₹34,600
        assertThat(summary.utilizationPercent).isEqualTo(17)
        assertThat(summary.utilizationFraction).isWithin(0.01f).of(0.173f)

        // Case B: Manual limit set, no AvlLimit SMS -> remaining = total - cycleSpend
        val noAvlSummary = FinanceLedgerEngine.computeCreditCardLimitSummary(
            manualTotalLimitPaise = 10_000_000L,
            parsedTotalLimitPaise = null,
            latestAvailableLimitPaise = null,
            currentCycleSpendPaise = 2_500_000L,
        )
        assertThat(noAvlSummary.remainingLimitPaise).isEqualTo(7_500_000L)
        assertThat(noAvlSummary.usedLimitPaise).isEqualTo(2_500_000L)
        assertThat(noAvlSummary.utilizationPercent).isEqualTo(25)

        // Case C: No manual or parsed total limit -> NEVER fabricate Spend + AvlLimit
        val fallback = FinanceLedgerEngine.computeCreditCardLimitSummary(
            manualTotalLimitPaise = null,
            parsedTotalLimitPaise = null,
            latestAvailableLimitPaise = 16_540_000L,
            currentCycleSpendPaise = 1_845_000L,
        )
        assertThat(fallback.effectiveTotalLimitPaise).isNull()
        assertThat(fallback.usedLimitPaise).isNull()
        assertThat(fallback.utilizationFraction).isNull()
        assertThat(fallback.latestAvailableLimitPaise).isEqualTo(16_540_000L)
    }

    // -------------------------------------------------------------------------
    // 5. Real-World Yes Bank & ICICI Card Merchant + Avl Lmt Parsing (Synthetic)
    // -------------------------------------------------------------------------

    @Test
    fun `parses Yes Bank Avl Lmt and @merchant without capturing helpline number`() {
        val sms = "INR 1,178.82 spent on YES BANK Card X3344 @UPI_KIWI SUBSCRIPTION 29-12-2026 01:16:01 pm. Avl Lmt INR 479,020.18. SMS BLKCC 3344 to 9840909000 if not you"
        val parsed = parser.parse("AX-YESBNK-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.bankName).isEqualTo("Yes Bank")
        assertThat(parsed.accountMask).isEqualTo("••3344")
        assertThat(parsed.accountType).isEqualTo(AccountType.CREDIT_CARD)
        assertThat(parsed.direction).isEqualTo(TransactionDirection.DEBIT)
        assertThat(parsed.amountPaise).isEqualTo(117_882L)
        assertThat(parsed.availableBalancePaise).isEqualTo(47_902_018L)
        assertThat(MerchantNameFormatter.format(parsed.merchantOrCounterparty)).isEqualTo("Kiwi Subscription")

        // Verify limit utilization math: 5,00,000 - 4,79,020.18 = 20,979.82 (4%)
        val summary = FinanceLedgerEngine.computeCreditCardLimitSummary(
            manualTotalLimitPaise = 50_000_000L,
            parsedTotalLimitPaise = null,
            latestAvailableLimitPaise = parsed.availableBalancePaise,
            currentCycleSpendPaise = 1_436_382L,
        )
        assertThat(summary.remainingLimitPaise).isEqualTo(47_902_018L)
        assertThat(summary.usedLimitPaise).isEqualTo(2_097_982L)
        assertThat(summary.utilizationPercent).isEqualTo(4)
    }

    @Test
    fun `parses ICICI Card on-date-on-merchant without capturing block helpline number`() {
        val sms = "INR 116.86 spent using ICICI Bank Card XX3344 on 29-Dec-26 on CLOUDHOSTING. Avl Limit: INR 1,16,329.18. If not you, call 1800 2662/SMS BLOCK 3344 to 9215676766."
        val parsed = parser.parse("VM-ICICIT-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.bankName).isEqualTo("ICICI Bank")
        assertThat(parsed.accountMask).isEqualTo("••3344")
        assertThat(parsed.accountType).isEqualTo(AccountType.CREDIT_CARD)
        assertThat(parsed.amountPaise).isEqualTo(11_686L)
        assertThat(parsed.availableBalancePaise).isEqualTo(11_632_918L)
        assertThat(MerchantNameFormatter.format(parsed.merchantOrCounterparty)).isEqualTo("Cloudhosting")
    }

    @Test
    fun `excludes stale reminders and merchant e-mandates from active credit card statement bills`() {
        val now = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Kolkata"), java.util.Locale.ENGLISH).apply {
            set(2026, java.util.Calendar.DECEMBER, 29, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val staleAzureMandate = com.sandeshkosh.app.data.local.entity.ReminderEntity(
            id = 1L,
            reminderType = "BILL",
            title = "Microsoft Azure Card XX3344",
            subtitle = "Auto-debit standing instruction due 14 May",
            billerCategory = "CREDIT_CARD",
            dueDateText = "14 May",
            dueTimestamp = now - 220L * 86_400_000L,
            dueDateMillis = now - 220L * 86_400_000L,
            amountPaise = 11_634L,
            status = "UPCOMING",
        )
        val activeCardStatement = com.sandeshkosh.app.data.local.entity.ReminderEntity(
            id = 2L,
            reminderType = "BILL",
            title = "ICICI Credit Card (••3344)",
            subtitle = "Total due by 14 Jan 2027",
            billerCategory = "CREDIT_CARD",
            actualBillerName = "ICICI Credit Card",
            dueDateText = "14 Jan 2027",
            dueTimestamp = now + 16L * 86_400_000L,
            dueDateMillis = now + 16L * 86_400_000L,
            amountPaise = 1_861_100L,
            status = "UPCOMING",
        )

        assertThat(FinanceLedgerEngine.isWithinActiveBillWindow(staleAzureMandate, now)).isFalse()
        assertThat(FinanceLedgerEngine.isWithinActiveBillWindow(activeCardStatement, now)).isTrue()
        assertThat(FinanceLedgerEngine.isTrueCreditCardStatementBill(staleAzureMandate)).isFalse()
        assertThat(FinanceLedgerEngine.isTrueCreditCardStatementBill(activeCardStatement)).isTrue()
    }
}
