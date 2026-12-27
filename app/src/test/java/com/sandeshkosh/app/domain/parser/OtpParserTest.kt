package com.sandeshkosh.app.domain.parser

import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import java.io.File

class OtpParserTest {

    private lateinit var parser: OtpParser

    @Before
    fun setUp() {
        val candidates = listOf(
            File("src/main/assets/rules/otp_patterns.json"),
            File("app/src/main/assets/rules/otp_patterns.json"),
        )
        val rulesFile = candidates.first { it.exists() }
        parser = OtpParser.fromJson(rulesFile.readText())
    }

    @Test
    fun `extracts standard 4 to 8 digit Indian bank and delivery OTPs`() {
        assertThat(
            parser.extractOtp("123456 is your OTP for HDFC Bank NetBanking login. Do not share with anyone.")
        ).isEqualTo("123456")

        assertThat(
            parser.extractOtp("G-482910 is your Google verification code.")
        ).isEqualTo("482910")

        assertThat(
            parser.extractOtp("Your Amazon delivery OTP is 4912. Share this code with the delivery associate.")
        ).isEqualTo("4912")

        assertThat(
            parser.extractOtp("Use 884210 to verify your UPI PIN on PhonePe. Valid for 10 mins.")
        ).isEqualTo("884210")

        assertThat(
            parser.extractOtp("Your Aadhaar OTP is 51928312 (valid for 10 minutes).")
        ).isEqualTo("51928312")
    }

    @Test
    fun `extracts OTP when message also contains currency amount or masked account`() {
        val body = "Dear Customer, 739104 is your OTP for txn of Rs. 2,500.00 on HDFC Bank Card XX4821 at Flipkart."
        assertThat(parser.extractOtp(body)).isEqualTo("739104")

        val sbiBody = "OTP for online purchase of INR 14,999.00 using SBI Card ending 9104 is 602941."
        assertThat(parser.extractOtp(sbiBody)).isEqualTo("602941")
    }

    @Test
    fun `ignores currency amounts when no OTP is present`() {
        assertThat(
            parser.extractOtp("Rs. 125000 debited from HDFC Bank A/c XX4821 via NEFT. Avl Bal: Rs. 2,40,000.")
        ).isNull()

        assertThat(
            parser.extractOtp("INR 4500.00 spent on ICICI Coral Card XX3312 at Swiggy.")
        ).isNull()

        assertThat(
            parser.extractOtp("Payment of ₹1250 received from Rahul via Google Pay.")
        ).isNull()
    }

    @Test
    fun `ignores phone numbers, helplines, UTRs, masked accounts, dates, and PNR codes`() {
        assertThat(
            parser.extractOtp("Unauthorized txn? Call 18002586161 or 9876543210 immediately.")
        ).isNull()

        assertThat(
            parser.extractOtp("UPI txn successful. Ref No 412345678901. Txn ID 99887766.")
        ).isNull()

        assertThat(
            parser.extractOtp("Your statement for A/c XX4821 and Card ending 5678 for 12/08/2026 is ready.")
        ).isNull()

        assertThat(
            parser.extractOtp("IRCTC: PNR 4521890312 Confirmed. Train 12124 Deccan Queen, Coach C4 Seat 22.")
        ).isNull()
    }

    @Test
    fun `ignores helpline numbers even in a real OTP message if helpline appears`() {
        val body = "Your SBI NetBanking OTP is 394812. If not requested, call 1800112211."
        assertThat(parser.extractOtp(body)).isEqualTo("394812")
    }
}
