package com.sandeshkosh.app.domain.parser

import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import java.io.File

class FinanceParserTest {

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

    @Test
    fun `parses HDFC UPI debit with merchant, balance, UTR reference, and Food category`() {
        val sms = "Rs. 1,450.00 debited from HDFC Bank A/c **4821 via UPI to VPA swiggy@axisbank on 25-12-26. Ref 635910284712. Avl Bal: Rs. 1,42,850.00."
        val parsed = parser.parse("AX-HDFCBK-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.bankName).isEqualTo("HDFC Bank")
        assertThat(parsed.accountMask).isEqualTo("••4821")
        assertThat(parsed.accountType).isEqualTo(AccountType.SAVINGS)
        assertThat(parsed.amountPaise).isEqualTo(145000L)
        assertThat(parsed.direction).isEqualTo(TransactionDirection.DEBIT)
        assertThat(parsed.paymentChannel).isEqualTo("UPI")
        assertThat(parsed.merchantOrCounterparty.lowercase()).contains("swiggy")
        assertThat(parsed.availableBalancePaise).isEqualTo(14285000L)
        assertThat(parsed.referenceId).isEqualTo("635910284712")
        assertThat(parsed.spendCategory).isEqualTo("Food")
    }

    @Test
    fun `parses SBI NEFT salary credit with Indian comma formatting`() {
        val sms = "INR 1,15,000.00 credited to SBI A/c XX9104 on 25-12-26 via NEFT from ACME TECH (Ref 412345678901). Avl Bal INR 1,69,190.00."
        val parsed = parser.parse("VM-SBIINB-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.bankName).isEqualTo("SBI")
        assertThat(parsed.accountMask).isEqualTo("••9104")
        assertThat(parsed.amountPaise).isEqualTo(11500000L)
        assertThat(parsed.direction).isEqualTo(TransactionDirection.CREDIT)
        assertThat(parsed.paymentChannel).isEqualTo("NEFT")
        assertThat(parsed.availableBalancePaise).isEqualTo(16919000L)
        assertThat(parsed.referenceId).isEqualTo("412345678901")
    }

    @Test
    fun `parses ICICI Credit Card spend and categorizes Utilities`() {
        val sms = "ICICI Bank Credit Card XX3312 has been used for a transaction of INR 2,180.00 on 24-12-26 at MSEDCL ELECTRICITY. Avl Lmt: INR 1,81,580.00."
        val parsed = parser.parse("AD-ICICIB-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.bankName).isEqualTo("ICICI Bank")
        assertThat(parsed.accountMask).isEqualTo("••3312")
        assertThat(parsed.accountType).isEqualTo(AccountType.CREDIT_CARD)
        assertThat(parsed.amountPaise).isEqualTo(218000L)
        assertThat(parsed.direction).isEqualTo(TransactionDirection.DEBIT)
        assertThat(parsed.paymentChannel).isEqualTo("CARD")
        assertThat(parsed.spendCategory).isEqualTo("Utilities")
    }

    @Test
    fun `parses Axis Bank ATM withdrawal`() {
        val sms = "Rs 5000.00 withdrawn from Axis Bank A/c XX7711 at ATM PUNE on 24-12-26. Bal: Rs 34,200.50"
        val parsed = parser.parse("JK-AXISBK-S", sms)

        assertThat(parsed).isNotNull()
        assertThat(parsed!!.bankName).isEqualTo("Axis Bank")
        assertThat(parsed.accountMask).isEqualTo("••7711")
        assertThat(parsed.amountPaise).isEqualTo(500000L)
        assertThat(parsed.direction).isEqualTo(TransactionDirection.DEBIT)
        assertThat(parsed.paymentChannel).isEqualTo("ATM")
        assertThat(parsed.availableBalancePaise).isEqualTo(3420050L)
    }

    @Test
    fun `produces identical deduplication key for matching UTR across bank and UPI SMS`() {
        val bankSms = parser.parse(
            "AX-HDFCBK-S",
            "Rs. 640 debited from HDFC Bank A/c **4821 via UPI to Swiggy. Ref 635910284799.",
        )
        val upiSms = parser.parse(
            "AD-GPAY-S",
            "Paid Rs. 640.00 to Swiggy via UPI Ref 635910284799.",
        )
        assertThat(bankSms).isNotNull()
        assertThat(upiSms).isNotNull()
        assertThat(bankSms!!.dedupKey()).isEqualTo(upiSms!!.dedupKey())
    }

    @Test
    fun `ignores OTP requests, promotional loan offers, and failed transactions`() {
        assertThat(
            parser.parse("AX-HDFCBK-S", "739104 is your OTP for txn of Rs. 2,500.00 at Flipkart.")
        ).isNull()
        assertThat(
            parser.parse("AX-HDFCBK-P", "Pre-approved personal loan up to Rs. 5,00,000! Apply now.")
        ).isNull()
        assertThat(
            parser.parse("VM-SBIINB-S", "Transaction of Rs. 1,200.00 at Amazon failed due to insufficient balance.")
        ).isNull()
    }
}
