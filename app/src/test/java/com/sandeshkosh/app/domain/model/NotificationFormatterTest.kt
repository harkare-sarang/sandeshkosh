package com.sandeshkosh.app.domain.model

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.domain.parser.OtpParser
import com.sandeshkosh.app.telephony.OtpClipboardHelper
import org.junit.Before
import org.junit.Test
import java.io.File

class NotificationFormatterTest {

    private lateinit var otpParser: OtpParser
    private lateinit var financeParser: FinanceParser

    private fun resolveAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/rules/$name"),
            File("app/src/main/assets/rules/$name"),
        )
        return candidates.first { it.exists() }
    }

    @Before
    fun setUp() {
        otpParser = OtpParser.fromJson(resolveAsset("otp_patterns.json").readText())
        financeParser = FinanceParser.fromJson(resolveAsset("bank_patterns.json").readText())
    }

    @Test
    fun `OTP takes precedence over transaction amount and shows only sender and OTP code`() {
        val content = NotificationFormatter.format(
            address = "AX-HDFCBK-S",
            displayName = "HDFC Bank",
            body = "OTP is 761393 for txn of INR 172.00 at SWIGGY INST on HDFC Bank card ending 6651.",
            category = SmsCategory.TRANSACTIONS,
            otpParser = otpParser,
            financeParser = financeParser,
        )

        assertThat(content.route).isEqualTo(NotificationRoute.OTP)
        assertThat(content.senderName).isEqualTo("HDFC Bank")
        assertThat(content.collapsedHeadline).isEqualTo("761393")
        assertThat(content.otpCode).isEqualTo("761393")
        assertThat(content.transactionTone).isNull()
        assertThat(content.hasCopyOtpAction).isTrue()
        assertThat(content.hasMarkReadAction).isTrue()
        assertThat(content.hasDeleteAction).isTrue()
    }

    @Test
    fun `debit transaction shows only sender and negative red INR amount without decimals for whole rupees`() {
        val content = NotificationFormatter.format(
            address = "AX-HDFCBK-S",
            displayName = "HDFC Bank",
            body = "Spent Rs.172 On HDFC Bank Card 6651 At SWIGGYI14221146 On 2026-12-25:22:26:30",
            category = SmsCategory.TRANSACTIONS,
            otpParser = otpParser,
            financeParser = financeParser,
        )

        assertThat(content.route).isEqualTo(NotificationRoute.TRANSACTION)
        assertThat(content.senderName).isEqualTo("HDFC Bank")
        assertThat(content.collapsedHeadline).isEqualTo("-₹172")
        assertThat(content.transactionTone).isEqualTo(TransactionTone.DEBIT)
        assertThat(content.hasCopyOtpAction).isFalse()
        assertThat(content.hasMarkReadAction).isTrue()
        assertThat(content.hasDeleteAction).isTrue()
    }

    @Test
    fun `credit transaction shows only sender and positive green INR amount stripping trailing zeroes`() {
        val content = NotificationFormatter.format(
            address = "AX-HDFCBK-S",
            displayName = "HDFC Bank",
            body = "Rs. 2,500.00 credited to your HDFC Bank A/c XX4821 via UPI",
            category = SmsCategory.TRANSACTIONS,
            otpParser = otpParser,
            financeParser = financeParser,
        )

        assertThat(content.route).isEqualTo(NotificationRoute.TRANSACTION)
        assertThat(content.senderName).isEqualTo("HDFC Bank")
        assertThat(content.collapsedHeadline).isEqualTo("+₹2,500")
        assertThat(content.transactionTone).isEqualTo(TransactionTone.CREDIT)
    }

    @Test
    fun `refund transaction classifies as green credit keeping non-zero paise`() {
        val content = NotificationFormatter.format(
            address = "AX-HDFCBK-S",
            displayName = "HDFC Bank",
            body = "Refund of Rs. 172.50 processed to HDFC Bank Card 6651",
            category = SmsCategory.TRANSACTIONS,
            otpParser = otpParser,
            financeParser = financeParser,
        )

        assertThat(content.route).isEqualTo(NotificationRoute.TRANSACTION)
        assertThat(content.senderName).isEqualTo("HDFC Bank")
        assertThat(content.collapsedHeadline).isEqualTo("+₹172.50")
        assertThat(content.transactionTone).isEqualTo(TransactionTone.CREDIT)
    }

    @Test
    fun `personal SMS keeps inline reply and promotions stay on silent promo route`() {
        val personal = NotificationFormatter.format(
            address = "+919876543210",
            displayName = "Aarav",
            body = "Hey, reaching home by 8 PM.",
            category = SmsCategory.PERSONAL,
            otpParser = otpParser,
            financeParser = financeParser,
        )
        assertThat(personal.route).isEqualTo(NotificationRoute.PERSONAL)
        assertThat(personal.hasInlineReplyAction).isTrue()

        val promo = NotificationFormatter.format(
            address = "BP-MYNTRA-P",
            displayName = "Myntra",
            body = "End of season sale: Flat 50% off today!",
            category = SmsCategory.PROMOTIONS,
            otpParser = otpParser,
            financeParser = financeParser,
        )
        assertThat(promo.route).isEqualTo(NotificationRoute.PROMOTION)
        assertThat(promo.hasInlineReplyAction).isFalse()
    }

    @Test
    fun `otp and financial notifications mark sensitive lockscreen privacy and suppress api33 toast`() {
        val otp = NotificationFormatter.format(
            address = "AX-HDFCBK-S",
            displayName = "HDFC Bank",
            body = "OTP is 761393 for txn at SWIGGY.",
            category = SmsCategory.TRANSACTIONS,
            otpParser = otpParser,
            financeParser = financeParser,
        )
        assertThat(otp.isSensitivePrivacy).isTrue()
        assertThat(otp.lockScreenPublicText).isEqualTo("New verification code")

        val tx = NotificationFormatter.format(
            address = "AX-HDFCBK-S",
            displayName = "HDFC Bank",
            body = "Spent Rs.172 On HDFC Bank Card 6651 At SWIGGY",
            category = SmsCategory.TRANSACTIONS,
            otpParser = otpParser,
            financeParser = financeParser,
        )
        assertThat(tx.isSensitivePrivacy).isTrue()
        assertThat(tx.lockScreenPublicText).isEqualTo("New financial alert")

        assertThat(OtpClipboardHelper.shouldShowLegacyCopyToast(32)).isTrue()
        assertThat(OtpClipboardHelper.shouldShowLegacyCopyToast(33)).isFalse()
    }
}
