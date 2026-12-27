package com.sandeshkosh.app.domain.parser

import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import java.io.File

class ReminderParserTest {

    private lateinit var parser: ReminderParser

    @Before
    fun setUp() {
        val candidates = listOf(
            File("src/main/assets/rules/reminder_patterns.json"),
            File("app/src/main/assets/rules/reminder_patterns.json"),
        )
        val file = candidates.first { it.exists() }
        parser = ReminderParser.fromJson(file.readText())
    }

    @Test
    fun `parses credit card and electricity bill due reminders`() {
        val ccBill = parser.parseReminder(
            sender = "AX-HDFCBK-S",
            body = "Your HDFC Credit Card XX3312 statement generated. Total Due: ₹18,420.00 by 05-01-2027.",
        )
        assertThat(ccBill).isNotNull()
        assertThat(ccBill!!.type).isEqualTo(ReminderType.BILL)
        assertThat(ccBill.amountPaise).isEqualTo(1842000L)
        assertThat(ccBill.dueDateText).contains("05-01-2027")

        val elecBill = parser.parseReminder(
            sender = "VM-MSEDCL-S",
            body = "MSEDCL Electricity bill of Rs. 2,180 for Consumer 170012345678 is due on 28-12-2026.",
        )
        assertThat(elecBill).isNotNull()
        assertThat(elecBill!!.type).isEqualTo(ReminderType.BILL)
        assertThat(elecBill.amountPaise).isEqualTo(218000L)
    }

    @Test
    fun `parses IRCTC train PNR and train number`() {
        val train = parser.parseReminder(
            sender = "JD-IRCTCi-S",
            body = "PNR:4521890312, TRN:12124 Deccan Queen, DOJ:26-12-2026, PUNE to CSMT, C4 22 CNF",
        )
        assertThat(train).isNotNull()
        assertThat(train!!.type).isEqualTo(ReminderType.TRAIN)
        assertThat(train.pnrOrTrackingCode).isEqualTo("4521890312")
        assertThat(train.title).contains("12124")
    }

    @Test
    fun `parses IndiGo flight itinerary with 6-char PNR and flight code`() {
        val flight = parser.parseReminder(
            sender = "AD-INDIGO-S",
            body = "IndiGo Flight 6E-5342 (PNR: X7K9PQ) BOM to DEL on 29 Dec 2026 departs at 14:30.",
        )
        assertThat(flight).isNotNull()
        assertThat(flight!!.type).isEqualTo(ReminderType.FLIGHT)
        assertThat(flight.pnrOrTrackingCode).isEqualTo("X7K9PQ")
        assertThat(flight.title).contains("6E-5342")
    }

    @Test
    fun `parses e-commerce delivery with OTP and tracking AWB`() {
        val amazon = parser.parseReminder(
            sender = "VK-AMAZON-S",
            body = "Your Amazon order is Out for Delivery today. Share delivery OTP 6914 with associate.",
            detectedOtp = "6914",
        )
        assertThat(amazon).isNotNull()
        assertThat(amazon!!.type).isEqualTo(ReminderType.DELIVERY)
        assertThat(amazon.deliveryOtp).isEqualTo("6914")

        val bluedart = parser.parseReminder(
            sender = "AX-BLUDRT-S",
            body = "BlueDart AWB 77889900112 is out for delivery today.",
        )
        assertThat(bluedart).isNotNull()
        assertThat(bluedart!!.type).isEqualTo(ReminderType.DELIVERY)
        assertThat(bluedart.pnrOrTrackingCode).isEqualTo("77889900112")
    }

    @Test
    fun `parses promotional offers and coupon codes`() {
        val swiggyOffer = parser.parseOffer(
            sender = "BP-SWIGGY-P",
            brandName = "Swiggy",
            body = "FLAT ₹150 OFF on orders above ₹499! Use code SWIGGY150 today.",
        )
        assertThat(swiggyOffer).isNotNull()
        assertThat(swiggyOffer!!.brand).isEqualTo("Swiggy")
        assertThat(swiggyOffer.couponCode).isEqualTo("SWIGGY150")
        assertThat(swiggyOffer.category).isEqualTo("Food")

        val iciciOffer = parser.parseOffer(
            sender = "VK-AZPAY-P",
            brandName = "Amazon Pay",
            body = "10% Instant Discount on ICICI Cards with code ICICI10.",
        )
        assertThat(iciciOffer).isNotNull()
        assertThat(iciciOffer!!.couponCode).isEqualTo("ICICI10")
        assertThat(iciciOffer.category).isEqualTo("Banking")
    }

    @Test
    fun `electricity bill from Airtel or Amazon resolves as Electricity Bill not gateway brand`() {
        val fromAirtel = parser.parseReminder(
            sender = "AD-AIRTEL-S",
            body = "Airtel Thanks: Your MSEDCL Electricity bill of Rs. 2,180.00 for CA 170012345678 is due on 28-12-2026.",
            messageTimestampMillis = 1798156800000L, // Dec 25, 2026
        )
        assertThat(fromAirtel).isNotNull()
        assertThat(fromAirtel!!.type).isEqualTo(ReminderType.BILL)
        assertThat(fromAirtel.title).contains("Electricity")
        assertThat(fromAirtel.title).doesNotContain("Airtel")

        val fromAmazonNoDiscom = parser.parseReminder(
            sender = "VK-AZPAY-S",
            body = "Amazon Pay Reminder: Pay your electricity bill of Rs 1,450 due by 30 Dec.",
            messageTimestampMillis = 1798156800000L,
        )
        assertThat(fromAmazonNoDiscom).isNotNull()
        assertThat(fromAmazonNoDiscom!!.title).contains("Electricity")
        assertThat(fromAmazonNoDiscom.title).doesNotContain("Amazon")
    }

    @Test
    fun `same Airtel postpaid bill across Airtel Amazon Pay and Tata Neu produces identical dedupKey`() {
        val msgTime = 1798156800000L // Dec 25, 2026
        val airtelMsg = parser.parseReminder(
            sender = "AD-AIRTEL-S",
            body = "Hi, your Airtel Postpaid bill for 9876543210 of Rs 599.00 is due on 28 Dec. Pay on Airtel Thanks app.",
            messageTimestampMillis = msgTime,
        )
        val amazonMsg = parser.parseReminder(
            sender = "VK-AZPAY-S",
            body = "Amazon Pay: Your Airtel Postpaid bill (9876543210) of ₹599 due by 28-12-2026. Tap to pay.",
            messageTimestampMillis = msgTime,
        )
        val tataNeuMsg = parser.parseReminder(
            sender = "JD-TATANE-S",
            body = "Reminder: Pay your Airtel postpaid bill of Rs.599.00 due on 28/12/2026 via Tata Neu.",
            messageTimestampMillis = msgTime,
        )

        assertThat(airtelMsg).isNotNull()
        assertThat(amazonMsg).isNotNull()
        assertThat(tataNeuMsg).isNotNull()

        assertThat(airtelMsg!!.title).isEqualTo("Airtel Postpaid Bill")
        assertThat(amazonMsg!!.title).isEqualTo("Airtel Postpaid Bill")
        assertThat(tataNeuMsg!!.title).isEqualTo("Airtel Postpaid Bill")

        assertThat(airtelMsg.dedupKey).isNotNull()
        assertThat(amazonMsg.dedupKey).isEqualTo(airtelMsg.dedupKey)
        assertThat(tataNeuMsg.dedupKey).isEqualTo(airtelMsg.dedupKey)
    }

    @Test
    fun `paid bill and refund confirmations do not create unpaid reminders`() {
        val paidPostpaid = parser.parseReminder(
            sender = "VK-AZPAY-S",
            body = "Thank you! Your Airtel Postpaid bill payment of Rs. 599.00 on 25-12-2026 is successful.",
            messageTimestampMillis = 1798156800000L,
        )
        assertThat(paidPostpaid).isNull()

        val paidCreditCard = parser.parseReminder(
            sender = "AX-HDFCBK-S",
            body = "The payment of Rs. 18,420.00 for your HDFC Credit Card XX3312 has been completed on 25-12-2026.",
            messageTimestampMillis = 1798156800000L,
        )
        assertThat(paidCreditCard).isNull()

        val refundCompleted = parser.parseReminder(
            sender = "VK-AMAZON-S",
            body = "Your refund of Rs. 1,299.00 for order #404-1234 has been completed and credited by 28-12-2026.",
            messageTimestampMillis = 1798156800000L,
        )
        assertThat(refundCompleted).isNull()

        val ccStatementRefund = parser.parseReminder(
            sender = "AD-ICICIB-S",
            body = "Refund of INR 650.00 for ICICI Credit Card bill statement processed successfully.",
            messageTimestampMillis = 1798156800000L,
        )
        assertThat(ccStatementRefund).isNull()
    }
}
