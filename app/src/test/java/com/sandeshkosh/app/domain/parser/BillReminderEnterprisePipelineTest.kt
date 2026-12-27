package com.sandeshkosh.app.domain.parser.bill

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class BillReminderEnterprisePipelineTest {

    private lateinit var resolver: BillerResolver
    private lateinit var pipeline: BillReminderPipeline

    private val istZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun istTime(year: Int, month: Int, day: Int, hour: Int = 10, minute: Int = 15): Long {
        return Calendar.getInstance(istZone, Locale.ENGLISH).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis
    }

    private fun simulateInbox(messages: List<Triple<Long, String, String>>, timestamp: Long = istTime(2026, 12, 25)): List<BillReminderState> {
        val stateList = mutableListOf<BillReminderState>()
        messages.forEachIndexed { idx, (msgId, sender, body) ->
            when (val decision = pipeline.evaluate(msgId, threadId = 100L + idx, sender = sender, body = body, messageTimestampMillis = timestamp)) {
                is PipelineDecision.CreateOrMergeBill -> {
                    val matchIdx = ReminderDeduplicator.findMatchingIndex(decision.candidate, stateList)
                    if (matchIdx != null) {
                        stateList[matchIdx] = ReminderDeduplicator.mergeCandidate(stateList[matchIdx], decision.candidate)
                    } else {
                        stateList.add(ReminderDeduplicator.fromNewCandidate(decision.candidate))
                    }
                }
                is PipelineDecision.ReconcilePayment -> {
                    val matchIdx = ReminderDeduplicator.findMatchForPayment(
                        biller = decision.biller,
                        amountPaise = decision.amountPaise,
                        accountIdentifier = decision.accountIdentifier,
                        existingList = stateList,
                    )
                    if (matchIdx != null) {
                        stateList[matchIdx] = stateList[matchIdx].copy(
                            status = ReminderStatus.PAID,
                            paidTimestampMillis = decision.paymentTimestampMillis,
                            paymentConfirmationSmsId = decision.paymentSmsId,
                        )
                    }
                }
                else -> Unit
            }
        }
        return stateList
    }

    @Before
    fun setUp() {
        val candidates = listOf(
            File("src/main/assets/rules/biller_registry.json"),
            File("app/src/main/assets/rules/biller_registry.json"),
        )
        val file = candidates.first { it.exists() }
        resolver = BillerResolver.fromJson(file.readText())
        pipeline = BillReminderPipeline(resolver)
    }

    // --- 1..5: 3-Gateway Deduplication & Airtel Postpaid ---

    @Test
    fun `test01 3-gateway Airtel Postpaid bill collapses into exactly 1 reminder with all 3 SMS linked`() {
        val reminders = simulateInbox(
            listOf(
                Triple(1L, "AD-AIRTEL", "Your Airtel Postpaid bill for 9876543210 of Rs. 1,178.82 is due on 28 Dec 2026."),
                Triple(2L, "AX-AMZPAY", "Amazon Pay: Your Airtel Postpaid bill of INR 1179 is due on 28-Dec-2026. Pay now."),
                Triple(3L, "VM-TATANU", "Tata Neu Reminder: Pay Airtel postpaid bill (9876543210) of Rs 1,178.82 due 28/12/2026."),
            )
        )
        assertThat(reminders).hasSize(1)
        val r = reminders.single()
        assertThat(r.actualBillerName).isEqualTo("Airtel Postpaid Bill")
        assertThat(r.billerCategory).isEqualTo(BillerCategory.POSTPAID_MOBILE)
        assertThat(r.sourceSmsIds).containsExactly(1L, 2L, 3L)
        assertThat(r.amountDuePaise).isEqualTo(117882L)
        assertThat(r.isDirectBillerSource).isTrue()
    }

    @Test
    fun `test02 direct Airtel bill wins priority even when Amazon Pay arrives first`() {
        val reminders = simulateInbox(
            listOf(
                Triple(10L, "AX-AMZPAY", "Amazon Pay: Airtel Postpaid bill of INR 1179 is due on 28-Dec-2026."),
                Triple(11L, "AD-AIRTEL", "Airtel: Your Airtel Postpaid bill for 9876543210 of Rs. 1,178.82 is due on 28 Dec."),
            )
        )
        assertThat(reminders).hasSize(1)
        assertThat(reminders.single().accountIdentifier).isEqualTo("9876543210")
        assertThat(reminders.single().amountDuePaise).isEqualTo(117882L)
        assertThat(reminders.single().isDirectBillerSource).isTrue()
    }

    @Test
    fun `test03 two different Airtel postpaid numbers do not merge when accounts differ`() {
        val reminders = simulateInbox(
            listOf(
                Triple(20L, "AD-AIRTEL", "Your Airtel Postpaid bill for 9876543210 of Rs. 599 is due on 28 Dec."),
                Triple(21L, "AD-AIRTEL", "Your Airtel Postpaid bill for 9811223344 of Rs. 599 is due on 28 Dec."),
            )
        )
        assertThat(reminders).hasSize(2)
    }

    @Test
    fun `test04 PhonePe and Paytm duplicate Airtel Postpaid bills merge cleanly`() {
        val reminders = simulateInbox(
            listOf(
                Triple(25L, "VK-PHONPE", "PhonePe: Airtel Postpaid bill for 9876543210 of Rs 799 is due on 29 Dec."),
                Triple(26L, "JD-PAYTM", "Paytm Reminder: Airtel postpaid bill of Rs. 799.00 due by 29-12-2026."),
            )
        )
        assertThat(reminders).hasSize(1)
        assertThat(reminders.single().viaAggregators).containsAtLeast("PhonePe", "Paytm")
    }

    @Test
    fun `test05 generic postpaid without brand still preserves Postpaid category`() {
        val r = pipeline.evaluate(
            smsId = 30L,
            threadId = 30L,
            sender = "AX-BBPS",
            body = "Reminder: Your Mobile postpaid bill of Rs. 499 is due on 30 Dec 2026.",
            messageTimestampMillis = istTime(2026, 12, 25),
        ) as PipelineDecision.CreateOrMergeBill
        assertThat(r.candidate.billerCategory).isEqualTo(BillerCategory.POSTPAID_MOBILE)
        assertThat(r.candidate.actualBillerName).isEqualTo("Postpaid Bill")
    }

    // --- 6..12: BBPS Aggregator vs Actual Biller De-Aliasing (Electricity, Broadband, Gas, Cards) ---

    @Test
    fun `test06 MSEDCL electricity bill sent via Airtel Thanks never titled Airtel`() {
        val d = pipeline.evaluate(
            smsId = 40L,
            threadId = 40L,
            sender = "AX-AIRTEL",
            body = "Your MSEDCL Electricity bill of Rs 2,450 for consumer 1700123456 is due on 28 Dec. Pay via Airtel Thanks",
            messageTimestampMillis = istTime(2026, 12, 25),
        ) as PipelineDecision.CreateOrMergeBill
        assertThat(d.candidate.billerCategory).isEqualTo(BillerCategory.ELECTRICITY)
        assertThat(d.candidate.actualBillerName).isEqualTo("MSEDCL Electricity Bill")
        assertThat(d.candidate.actualBillerName).doesNotContain("Airtel")
        assertThat(d.candidate.isDirectBillerSource).isFalse()
        assertThat(d.candidate.gatewayName).isEqualTo("Airtel")
    }

    @Test
    fun `test07 MSEDCL electricity via Airtel and generic electricity via Amazon Pay merge into 1 card`() {
        val reminders = simulateInbox(
            listOf(
                Triple(41L, "AX-AIRTEL", "Your MSEDCL Electricity bill of Rs 2,450 for consumer 1700123456 is due on 28 Dec. Pay via Airtel Thanks"),
                Triple(42L, "VM-AMZPAY", "Reminder: Electricity bill of Rs. 2,450 is due on 28-Dec-2026. Pay on Amazon Pay"),
            )
        )
        assertThat(reminders).hasSize(1)
        val merged = reminders.single()
        assertThat(merged.actualBillerName).isEqualTo("MSEDCL Electricity Bill")
        assertThat(merged.billerCategory).isEqualTo(BillerCategory.ELECTRICITY)
        assertThat(merged.sourceSmsIds).containsExactly(41L, 42L)
        assertThat(merged.viaAggregators).containsAtLeast("Airtel", "Amazon Pay")
    }

    @Test
    fun `test08 electricity bill without discom via Amazon Pay titles as Electricity Bill not Amazon Pay`() {
        val d = pipeline.evaluate(
            smsId = 43L,
            threadId = 43L,
            sender = "VK-AZPAY-S",
            body = "Amazon Pay: Pay your electricity bill of Rs 1,850 due by 30 Dec 2026.",
            messageTimestampMillis = istTime(2026, 12, 25),
        ) as PipelineDecision.CreateOrMergeBill
        assertThat(d.candidate.actualBillerName).isEqualTo("Electricity Bill")
        assertThat(d.candidate.actualBillerName).doesNotContain("Amazon")
    }

    @Test
    fun `test09 BESCOM electricity via JioPay titles BESCOM Electricity Bill`() {
        val d = pipeline.evaluate(
            smsId = 44L,
            threadId = 44L,
            sender = "JD-JIOPAY",
            body = "JioPay: Your BESCOM power bill for CA No 8899001122 of Rs 3,120 is due on 29 Dec 2026.",
            messageTimestampMillis = istTime(2026, 12, 25),
        ) as PipelineDecision.CreateOrMergeBill
        assertThat(d.candidate.actualBillerName).isEqualTo("BESCOM Electricity Bill")
        assertThat(d.candidate.accountIdentifier).isEqualTo("8899001122")
    }

    @Test
    fun `test10 Tata Power electricity via Tata Neu resolves to Tata Power Electricity Bill`() {
        val d = pipeline.evaluate(
            smsId = 45L,
            threadId = 45L,
            sender = "VM-TATANU",
            body = "Tata Neu: Your Tata Power electricity bill of Rs 2,900 is due on 02 Jan 2027.",
            messageTimestampMillis = istTime(2026, 12, 25),
        ) as PipelineDecision.CreateOrMergeBill
        assertThat(d.candidate.actualBillerName).isEqualTo("Tata Power Electricity Bill")
        assertThat(d.candidate.billerCategory).isEqualTo(BillerCategory.ELECTRICITY)
    }

    @Test
    fun `test11 MNGL Piped Gas bill via Paytm resolves to MNGL Gas Bill`() {
        val d = pipeline.evaluate(
            smsId = 46L,
            threadId = 46L,
            sender = "JD-PAYTM",
            body = "Paytm: Your MNGL piped gas bill of Rs. 920.50 is due on 30 Dec 2026.",
            messageTimestampMillis = istTime(2026, 12, 25),
        ) as PipelineDecision.CreateOrMergeBill
        assertThat(d.candidate.actualBillerName).isEqualTo("MNGL Gas Bill")
        assertThat(d.candidate.billerCategory).isEqualTo(BillerCategory.GAS)
    }

    @Test
    fun `test12 Airtel Black broadband resolves properly when direct Airtel bill`() {
        val d = pipeline.evaluate(
            smsId = 47L,
            threadId = 47L,
            sender = "AD-AIRTEL-S",
            body = "Your Airtel Black bill of Rs 1,299 is due on 29 Dec 2026.",
            messageTimestampMillis = istTime(2026, 12, 25),
        ) as PipelineDecision.CreateOrMergeBill
        assertThat(d.candidate.actualBillerName).isEqualTo("Airtel Black Bill")
        assertThat(d.candidate.billerCategory).isEqualTo(BillerCategory.BROADBAND)
        assertThat(d.candidate.isDirectBillerSource).isTrue()
    }

    @Test
    fun `test13 ambiguous aggregator message with no biller or utility rejected`() {
        val d = pipeline.evaluate(
            smsId = 48L,
            threadId = 48L,
            sender = "AX-AMZPAY",
            body = "Reminder: Rs. 500 is due on 28 Dec 2026 on Amazon Pay.",
            messageTimestampMillis = istTime(2026, 12, 25),
        )
        assertThat(d).isEqualTo(PipelineDecision.Ignored)
    }

    // --- 14..21: Refunds Hard-Blocked ---

    @Test
    fun `test14 credit card refund completed hard-blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(50L, "AX-HDFCBK-S", "Refund of Rs. 1,499.00 has been credited to your HDFC Credit Card XX3312 on 25-12-2026."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test15 Amazon Pay refund processed hard-blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(51L, "VK-AMZPAY-S", "Amazon Pay: Your refund of Rs. 850.00 has been processed and will reflect by 28-12-2026."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test16 UPI transaction reversal hard-blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(52L, "VM-SBIINB-S", "Reversal of Rs. 420.00 for failed UPI txn is credited back to your A/c XX4410."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test17 Flipkart refund initiated hard-blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(53L, "AD-FLIPKT-S", "Flipkart: Refund of Rs 1,299 initiated for your order. Amount due back by 30 Dec."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test18 credit card statement adjustment refund hard-blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(54L, "AD-ICICIB-S", "ICICI Credit Card XX9012: Refund completed for Rs 2,100.00."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test19 cashback credited confirmation hard-blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(55L, "VK-AMZPAY-S", "Cashback credited! Rs 50 returned to your Amazon Pay wallet for bill payment."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test20 refund SMS even with delivery keywords is hard-blocked`() {
        val intent = SmsIntentClassifier.classify("Your order delivery failed; refund of Rs 999 has been initiated.")
        assertThat(intent).isEqualTo(SmsBillIntent.REFUND_OR_REVERSAL)
    }

    @Test
    fun `test21 returned to your bank account hard-blocked`() {
        val intent = SmsIntentClassifier.classify("Rs. 1,500 returned to your Axis Bank account ending XX1122.")
        assertThat(intent).isEqualTo(SmsBillIntent.REFUND_OR_REVERSAL)
    }

    // --- 22..29: Payment Completions & Auto-Reconciliation ---

    @Test
    fun `test22 HDFC credit card statement creates upcoming reminder then payment confirmation marks it PAID`() {
        val reminders = simulateInbox(
            listOf(
                Triple(60L, "AX-HDFCBK-S", "HDFC Credit Card XX3312 statement generated. Total due Rs 14,250, Min due Rs 720, Due date 05 Jan 2027"),
                Triple(61L, "AX-HDFCBK-S", "Thank you for your payment of Rs. 14,250 towards your HDFC Credit Card XX3312. Payment completed successfully."),
            )
        )
        assertThat(reminders).hasSize(1)
        val cardReminder = reminders.single()
        assertThat(cardReminder.actualBillerName).isEqualTo("HDFC Credit Card Bill (••3312)")
        assertThat(cardReminder.amountDuePaise).isEqualTo(1425000L)
        assertThat(cardReminder.minimumDuePaise).isEqualTo(72000L)
        assertThat(cardReminder.status).isEqualTo(ReminderStatus.PAID)
        assertThat(cardReminder.paymentConfirmationSmsId).isEqualTo(61L)
    }

    @Test
    fun `test23 standalone credit card payment completed SMS produces 0 reminders`() {
        val reminders = simulateInbox(
            listOf(Triple(62L, "AX-HDFCBK-S", "The payment of Rs. 18,420.00 for your HDFC Credit Card XX3312 has been completed on 25-12-2026."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test24 electricity bill reconciled when paid via CRED or Amazon Pay`() {
        val reminders = simulateInbox(
            listOf(
                Triple(63L, "AX-AIRTEL", "Your MSEDCL Electricity bill of Rs 2,450 for consumer 1700123456 is due on 28 Dec. Pay via Airtel Thanks"),
                Triple(64L, "VK-AMZPAY", "We have received your payment of Rs. 2,450 towards MSEDCL Electricity bill. Bill paid!"),
            )
        )
        assertThat(reminders).hasSize(1)
        assertThat(reminders.single().status).isEqualTo(ReminderStatus.PAID)
    }

    @Test
    fun `test25 Airtel postpaid autopay successful marks existing reminder PAID`() {
        val reminders = simulateInbox(
            listOf(
                Triple(65L, "AD-AIRTEL", "Your Airtel Postpaid bill for 9876543210 of Rs. 599 is due on 28 Dec 2026."),
                Triple(66L, "AD-AIRTEL", "Autopay successful! Payment of Rs. 599 for Airtel Postpaid bill is completed."),
            )
        )
        assertThat(reminders).hasSize(1)
        assertThat(reminders.single().status).isEqualTo(ReminderStatus.PAID)
    }

    @Test
    fun `test26 standalone bill paid receipt produces 0 reminders`() {
        val reminders = simulateInbox(
            listOf(Triple(67L, "VK-PHONPE", "PhonePe: Payment of Rs. 799 for Airtel Postpaid bill is successful."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test27 payment for one card does not close another card`() {
        val reminders = simulateInbox(
            listOf(
                Triple(68L, "AX-HDFCBK-S", "HDFC Credit Card XX3312 statement generated. Total due Rs 14,250, Due date 05 Jan 2027"),
                Triple(69L, "AD-ICICIB-S", "Thank you for your payment of Rs. 14,250 towards your ICICI Credit Card XX9012. Payment completed."),
            )
        )
        assertThat(reminders).hasSize(1)
        assertThat(reminders.single().status).isEqualTo(ReminderStatus.UPCOMING)
    }

    @Test
    fun `test28 same bank different card last-4 does not reconcile wrong card`() {
        val reminders = simulateInbox(
            listOf(
                Triple(70L, "AX-HDFCBK-S", "HDFC Credit Card XX3312 statement generated. Total due Rs 5,000, Due date 05 Jan 2027"),
                Triple(71L, "AX-HDFCBK-S", "Payment of Rs. 5,000 credited towards your HDFC Credit Card XX9988. Payment completed."),
            )
        )
        assertThat(reminders).hasSize(1)
        assertThat(reminders.single().status).isEqualTo(ReminderStatus.UPCOMING)
    }

    @Test
    fun `test29 CRED CC bill payment confirmation produces 0 reminders`() {
        val reminders = simulateInbox(
            listOf(Triple(72L, "AX-CRED", "CRED: Payment of Rs. 22,000 to SBI Credit Card XX4411 successfully paid."))
        )
        assertThat(reminders).isEmpty()
    }

    // --- 30..34: Promotional & EMI Traps Blocked ---

    @Test
    fun `test30 convert credit card bill into easy EMIs blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(80L, "AD-ICICIB-S", "Convert your ICICI Credit Card bill of Rs 15,000 into easy EMIs. Apply now!"))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test31 pre-approved loan on Airtel number blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(81L, "AD-AIRTEL", "Pre-approved loan of Rs 2,00,000 on your Airtel number. Avail now with zero fee!"))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test32 cashback offer on electricity bill payment blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(82L, "VK-AMZPAY", "Get Rs 50 cashback on electricity bill payment via Amazon Pay. Offer valid till 31 Dec."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test33 flat percent off promo with bill keyword blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(83L, "BP-ZOMATO-P", "Flat 40% off on your dining bill! Offer valid tonight."))
        )
        assertThat(reminders).isEmpty()
    }

    @Test
    fun `test34 upgrade card eligible promo blocked`() {
        val reminders = simulateInbox(
            listOf(Triple(84L, "AX-AXISBK-P", "You are eligible for an upgrade on your Axis Bank Credit Card. Apply now!"))
        )
        assertThat(reminders).isEmpty()
    }

    // --- 35..38: Stage 3 Precision Extraction (Total vs Min Due, Relative Dates, Accounts) ---

    @Test
    fun `test35 prefers Total Due over Minimum Due even when Minimum Due appears first`() {
        val fields = BillFieldExtractor.extract(
            body = "SBI Card XX7712: Min due Rs 1,200. Total Due Rs 24,500.00. Pay by 05-01-2027.",
            messageTimestampMillis = istTime(2026, 12, 25),
            timeZone = istZone,
        )
        assertThat(fields.amountDuePaise).isEqualTo(2450000L)
        assertThat(fields.minimumDuePaise).isEqualTo(120000L)
        assertThat(fields.accountIdentifier).isEqualTo("7712")
    }

    @Test
    fun `test36 parses tomorrow and today relative to historical message timestamp`() {
        val dec10 = istTime(2026, 12, 10, 9, 0)
        val tomorrowFields = BillFieldExtractor.extract(
            body = "MSEDCL electricity bill of Rs 1,100 due tomorrow.",
            messageTimestampMillis = dec10,
            timeZone = istZone,
        )
        assertThat(tomorrowFields.dueDateText).isEqualTo("11 Dec 2026")

        val todayFields = BillFieldExtractor.extract(
            body = "Airtel Postpaid bill of Rs 599 due today.",
            messageTimestampMillis = dec10,
            timeZone = istZone,
        )
        assertThat(todayFields.dueDateText).isEqualTo("10 Dec 2026")
    }

    @Test
    fun `test37 rolls year forward for Jan due date in December SMS when year omitted`() {
        val dec28 = istTime(2026, 12, 28, 11, 0)
        val fields = BillFieldExtractor.extract(
            body = "HDFC Credit Card XX3312 Total Due Rs 12,000 due on 05 Jan.",
            messageTimestampMillis = dec28,
            timeZone = istZone,
        )
        assertThat(fields.dueDateText).isEqualTo("05 Jan 2027")
    }

    @Test
    fun `test38 parses dot separated and slash separated Indian dates`() {
        val msgTime = istTime(2026, 12, 20)
        val f1 = BillFieldExtractor.extract("Total due Rs 900 due on 28.12.26", msgTime, istZone)
        val f2 = BillFieldExtractor.extract("Total due Rs 900 pay by 28/12/2026", msgTime, istZone)
        assertThat(f1.dueDateText).isEqualTo("28 Dec 2026")
        assertThat(f2.dueDateText).isEqualTo("28 Dec 2026")
    }

    // --- 39..42: MessageDateTimeFormatter Regression Tests ---

    @Test
    fun `test39 compact formatter formats same day as Today and time`() {
        val now = istTime(2026, 12, 25, 22, 0)
        val sameDay = istTime(2026, 12, 25, 10, 15)
        assertThat(MessageDateTimeFormatter.formatCompactTimestamp(sameDay, now, istZone))
            .isEqualTo("Today, 10:15 AM")
    }

    @Test
    fun `test40 compact formatter formats yesterday as Yesterday and time`() {
        val now = istTime(2026, 12, 25, 22, 0)
        val yesterday = istTime(2026, 12, 24, 16, 30)
        assertThat(MessageDateTimeFormatter.formatCompactTimestamp(yesterday, now, istZone))
            .isEqualTo("Yesterday, 4:30 PM")
    }

    @Test
    fun `test41 compact formatter includes date for same-year older messages and year for prior years`() {
        val now = istTime(2026, 12, 25, 22, 0)
        val sameYear = istTime(2026, 12, 21, 10, 15)
        val prevYear = istTime(2025, 12, 21, 10, 15)

        assertThat(MessageDateTimeFormatter.formatCompactTimestamp(sameYear, now, istZone))
            .isEqualTo("21 Dec, 10:15 AM")
        assertThat(MessageDateTimeFormatter.formatCompactTimestamp(prevYear, now, istZone))
            .isEqualTo("21 Dec 2025, 10:15 AM")
    }

    @Test
    fun `test42 day header and finance timestamp show explicit readable dates`() {
        val now = istTime(2026, 12, 25, 22, 0)
        val dec21 = istTime(2026, 12, 21, 10, 15)

        assertThat(MessageDateTimeFormatter.formatDayHeader(now, now, istZone)).isEqualTo("Today")
        assertThat(MessageDateTimeFormatter.formatDayHeader(istTime(2026, 12, 24, 9, 0), now, istZone)).isEqualTo("Yesterday")
        assertThat(MessageDateTimeFormatter.formatDayHeader(dec21, now, istZone)).isEqualTo("21 Dec 2026")
        assertThat(MessageDateTimeFormatter.formatFinanceTimestamp(dec21, istZone)).isEqualTo("21 Dec 2026 • 10:15 AM")
        assertThat(MessageDateTimeFormatter.formatExplicitDateTime(dec21, now, istZone)).isEqualTo("21 Dec, 10:15 AM")
    }
}
