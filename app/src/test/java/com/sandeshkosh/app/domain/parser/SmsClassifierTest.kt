package com.sandeshkosh.app.domain.parser

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.domain.model.SmsCategory
import org.junit.Before
import org.junit.Test
import java.io.File

class SmsClassifierTest {

    private lateinit var classifier: SmsClassifier

    @Before
    fun setUp() {
        val candidates = listOf(
            File("src/main/assets/rules/dlt_senders.json"),
            File("app/src/main/assets/rules/dlt_senders.json"),
        )
        val rulesFile = candidates.first { it.exists() }
        classifier = SmsClassifier.fromJson(rulesFile.readText())
    }

    @Test
    fun `personal 10 digit and E164 numbers classify as PERSONAL`() {
        val result1 = classifier.classify(
            address = "+919876543210",
            body = "Reached office safely? Did you carry your tiffin today?",
        )
        assertThat(result1.category).isEqualTo(SmsCategory.PERSONAL)
        assertThat(result1.isDltCommercial).isFalse()

        val result2 = classifier.classify(
            address = "9820112233",
            body = "Leaving for Pune at 7 AM, call me once free.",
        )
        assertThat(result2.category).isEqualTo(SmsCategory.PERSONAL)
    }

    @Test
    fun `TRAI DLT bank transaction messages resolve brand and TRANSACTIONS`() {
        val hdfc = classifier.classify(
            address = "AX-HDFCBK-S",
            body = "Rs. 1,450.00 debited from HDFC Bank A/c XX4821 via UPI to Swiggy on 25-12-26. Avl Bal: Rs. 1,42,850.00.",
        )
        assertThat(hdfc.category).isEqualTo(SmsCategory.TRANSACTIONS)
        assertThat(hdfc.brandName).isEqualTo("HDFC Bank")
        assertThat(hdfc.dltEntityId).isEqualTo("HDFCBK")
        assertThat(hdfc.isDltCommercial).isTrue()

        val sbi = classifier.classify(
            address = "VM-SBIINB-S",
            body = "Your OTP for SBI NetBanking login is 482910. Valid for 10 mins.",
        )
        assertThat(sbi.category).isEqualTo(SmsCategory.TRANSACTIONS)
        assertThat(sbi.brandName).isEqualTo("SBI")

        val icici = classifier.classify(
            address = "AD-ICICIB-S",
            body = "Statement for ICICI Bank Coral Card XX3312 generated. Total Due: INR 18,420 by Jan 05.",
        )
        assertThat(icici.category).isEqualTo(SmsCategory.TRANSACTIONS)
        assertThat(icici.brandName).isEqualTo("ICICI Bank")
    }

    @Test
    fun `TRAI DLT travel and delivery OTP messages classify as TRANSACTIONS`() {
        val irctc = classifier.classify(
            address = "JD-IRCTCi-S",
            body = "PNR 4521890312 Confirmed. Train 12124 Deccan Queen, Coach C4 Seat 22.",
        )
        assertThat(irctc.category).isEqualTo(SmsCategory.TRANSACTIONS)
        assertThat(irctc.brandName).isEqualTo("IRCTC")

        val amazonOtp = classifier.classify(
            address = "VK-AMAZON-S",
            body = "Your Amazon delivery OTP is 6914. Share with delivery associate at doorstep.",
        )
        assertThat(amazonOtp.category).isEqualTo(SmsCategory.TRANSACTIONS)
        assertThat(amazonOtp.brandName).isEqualTo("Amazon")
    }

    @Test
    fun `promotional DLT suffix -P and promo blasts on -S classify as PROMOTIONS`() {
        val myntraPromo = classifier.classify(
            address = "AD-MYNTRA-P",
            body = "End of Reason Sale! Flat 50% OFF + extra Rs 300 discount with code STYLE300. Shop now!",
        )
        assertThat(myntraPromo.category).isEqualTo(SmsCategory.PROMOTIONS)
        assertThat(myntraPromo.brandName).isEqualTo("Myntra")

        val swiggyPromoOnServiceRoute = classifier.classify(
            address = "BP-SWIGGY-S",
            body = "FLAT Rs.150 OFF on orders above Rs.499! Use code SWIGGY150 today. T&C apply.",
        )
        assertThat(swiggyPromoOnServiceRoute.category).isEqualTo(SmsCategory.PROMOTIONS)
        assertThat(swiggyPromoOnServiceRoute.brandName).isEqualTo("Swiggy")

        val bankPromoOnServiceRoute = classifier.classify(
            address = "AX-HDFCBK-S",
            body = "Congratulations! You have a pre-approved personal loan offer up to Rs.5,00,000. Apply now!",
        )
        assertThat(bankPromoOnServiceRoute.category).isEqualTo(SmsCategory.PROMOTIONS)
    }

    @Test
    fun `manual user override takes precedence over DLT and keyword rules`() {
        val overridden = classifier.classify(
            address = "BP-ZOMATO-P",
            body = "Flat 40% off on your dinner order! Use code ZOM40.",
            overrideCategory = SmsCategory.PERSONAL,
            overrideBrandName = "Zomato VIP",
        )
        assertThat(overridden.category).isEqualTo(SmsCategory.PERSONAL)
        assertThat(overridden.brandName).isEqualTo("Zomato VIP")
    }

    @Test
    fun `normalizeSenderKey groups DLT circle variants and Indian phone formats`() {
        assertThat(classifier.normalizeSenderKey("AX-HDFCBK-S")).isEqualTo("HDFCBK")
        assertThat(classifier.normalizeSenderKey("VM-HDFCBK-P")).isEqualTo("HDFCBK")
        assertThat(classifier.normalizeSenderKey("JD-IRCTCi-S")).isEqualTo("IRCTCI")
        assertThat(classifier.normalizeSenderKey("+91 98765-43210")).isEqualTo("+919876543210")
        assertThat(classifier.normalizeSenderKey("09876543210")).isEqualTo("+919876543210")
    }
}
