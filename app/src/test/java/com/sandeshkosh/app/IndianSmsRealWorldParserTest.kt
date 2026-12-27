package com.sandeshkosh.app

import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.parser.BillReconciliationEngine
import com.sandeshkosh.app.data.parser.EntityRole
import com.sandeshkosh.app.data.parser.SenderRegistry
import com.sandeshkosh.app.data.parser.SmsIntent
import com.sandeshkosh.app.data.parser.SmsIntentClassifier
import com.sandeshkosh.app.domain.model.NotificationFormatter
import com.sandeshkosh.app.domain.model.NotificationRoute
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.TransactionTone
import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.domain.parser.TransactionDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IndianSmsRealWorldParserTest {

    private fun loadFinanceParser(): FinanceParser {
        val candidates = listOf(
            File("src/main/assets/rules/bank_patterns.json"),
            File("app/src/main/assets/rules/bank_patterns.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("bank_patterns.json not found for unit test")
        return file.inputStream().use { FinanceParser.fromStream(it) }
    }

    @Test
    fun `trai dlt sender normalization extracts coreSender role and promo suffix`() {
        val s1 = SenderRegistry.resolve("AD-AIRBIL-S")
        val s2 = SenderRegistry.resolve("VM-AIRBIL-S")
        val s3 = SenderRegistry.resolve("AM-AIRBIL")
        assertEquals("AIRBIL", s1.coreSender)
        assertEquals("AIRBIL", s2.coreSender)
        assertEquals("AIRBIL", s3.coreSender)
        assertEquals(EntityRole.TELECOM_BILLER, s1.role)
        assertEquals("Airtel", s1.canonicalName)
        assertFalse(s1.isPromotionalDlt)

        val promo = SenderRegistry.resolve("VM-HDFCBK-P")
        assertEquals("HDFCBK", promo.coreSender)
        assertEquals("P", promo.dltSuffix)
        assertTrue(promo.isPromotionalDlt)
    }

    @Test
    fun `airtel postpaid payment confirmation is never ledger credit and marks reminder paid`() {
        val parser = loadFinanceParser()
        val sender = "AD-AIRBIL-S"
        val body = "Thank you! Payment of Rs. 824.82 received for your Airtel Postpaid account 9876543210."

        // 1. Intent must be BILL_PAYMENT_CONFIRMATION, never LEDGER_CREDIT
        val intentResult = SmsIntentClassifier.classify(sender, body)
        assertEquals(SmsIntent.BILL_PAYMENT_CONFIRMATION, intentResult.intent)
        assertEquals("Airtel", intentResult.canonicalBiller)
        assertEquals(82482L, intentResult.amountPaise)

        // 2. FinanceParser must NOT log biller receipt as a Finance credit
        assertNull(parser.parse(sender, body))

        // 3. Notification must be BILL_PAID in Warm Copper, NEVER green +Rs credit
        val notif = NotificationFormatter.format(
            address = sender,
            displayName = sender,
            body = body,
            category = SmsCategory.TRANSACTIONS,
            financeParser = parser,
        )
        assertEquals(NotificationRoute.BILL_PAID, notif.route)
        assertEquals("Bill Paid • ₹824.82", notif.collapsedHeadline)
        assertEquals("Airtel • Reminder marked paid", notif.reconciledSubtitle)
        assertNull(notif.transactionTone)

        // 4. Reconciliation marks open Airtel Postpaid reminder as PAID
        val dueTs = 1_766_000_000_000L
        val openReminder = ReminderEntity(
            id = 101L,
            reminderType = "BILL",
            title = "Airtel Postpaid Bill",
            subtitle = "Bill generated",
            dueTimestamp = dueTs,
            dueDateMillis = dueTs,
            amountPaise = 82482L,
            actualBillerName = "Airtel",
            status = "UPCOMING",
        )
        val outcome = BillReconciliationEngine.reconcile(
            openReminders = listOf(openReminder),
            canonicalBiller = intentResult.canonicalBiller,
            incomingAmountPaise = intentResult.amountPaise,
            accountMask = intentResult.accountMask,
            paymentSmsId = 500L,
            paymentTimestampMillis = dueTs + 86_400_000L,
        )
        assertNotNull(outcome)
        assertEquals("PAID", outcome!!.updatedReminder.status)
        assertTrue(outcome.updatedReminder.isCompleted)
        assertEquals(824.82, outcome.updatedReminder.paidAmount, 0.01)
        assertEquals(500L, outcome.updatedReminder.paymentConfirmationSmsId)
        assertTrue(outcome.shouldCancelScheduledNotification)
    }

    @Test
    fun `credit card partial then full payment reconciles without double counting`() {
        val parser = loadFinanceParser()
        val dueTs = 1_766_000_000_000L
        val ccReminder = ReminderEntity(
            id = 202L,
            reminderType = "BILL",
            title = "HDFC Credit Card Bill",
            subtitle = "Statement generated",
            dueTimestamp = dueTs,
            dueDateMillis = dueTs,
            amountPaise = 1_000_000L, // Rs. 10,000
            actualBillerName = "HDFC Credit Card",
            accountIdentifier = "6651",
            status = "UPCOMING",
        )

        // Partial payment of Rs. 4,000
        val partialSms = "We have received payment of Rs. 4,000.00 towards your HDFC Bank Credit Card ending 6651."
        val partialIntent = SmsIntentClassifier.classify("VM-HDFCBK-S", partialSms)
        assertEquals(SmsIntent.BILL_PAYMENT_CONFIRMATION, partialIntent.intent)
        assertNull(parser.parse("VM-HDFCBK-S", partialSms))

        val partialOutcome = BillReconciliationEngine.reconcile(
            openReminders = listOf(ccReminder),
            canonicalBiller = partialIntent.canonicalBiller,
            incomingAmountPaise = partialIntent.amountPaise,
            accountMask = partialIntent.accountMask,
            paymentSmsId = 601L,
            paymentTimestampMillis = dueTs + 100_000L,
        )!!
        assertEquals("PARTIALLY_PAID", partialOutcome.updatedReminder.status)
        assertFalse(partialOutcome.updatedReminder.isCompleted)
        assertEquals(4000.0, partialOutcome.updatedReminder.paidAmount, 0.01)
        assertFalse(partialOutcome.shouldCancelScheduledNotification)

        // Remaining Rs. 6,000 via bank debit to CRED (flagged isBillSettlement)
        val bankDebitBody = "Rs. 6,000.00 debited from A/c XX1234 towards CRED Credit Card Bill payment."
        val debitTx = parser.parse("VM-ICICIB-S", bankDebitBody)
        assertNotNull(debitTx)
        assertEquals(TransactionDirection.DEBIT, debitTx!!.direction)
        assertTrue(debitTx.isBillSettlement)

        val fullOutcome = BillReconciliationEngine.reconcile(
            openReminders = listOf(partialOutcome.updatedReminder),
            canonicalBiller = "HDFC Credit Card",
            incomingAmountPaise = 600_000L,
            accountMask = "6651",
            paymentSmsId = 602L,
            paymentTimestampMillis = dueTs + 200_000L,
        )!!
        assertEquals("PAID", fullOutcome.updatedReminder.status)
        assertTrue(fullOutcome.updatedReminder.isCompleted)
        assertEquals(10_000.0, fullOutcome.updatedReminder.paidAmount, 0.01)
        assertTrue(fullOutcome.shouldCancelScheduledNotification)

        // Biller confirmation arriving 2 hours later for the same Rs. 6,000 must NOT double-apply paidAmount
        val dedupOutcome = BillReconciliationEngine.reconcile(
            openReminders = listOf(fullOutcome.updatedReminder.copy(status = "PARTIALLY_PAID", isCompleted = false)),
            canonicalBiller = "HDFC Credit Card",
            incomingAmountPaise = 600_000L,
            accountMask = "6651",
            paymentSmsId = 603L,
            paymentTimestampMillis = dueTs + 200_000L + 7_200_000L,
        )!!
        assertEquals(10_000.0, dedupOutcome.updatedReminder.paidAmount, 0.01)
        assertEquals(603L, dedupOutcome.updatedReminder.paymentConfirmationSmsId)
    }

    @Test
    fun `pre-debit rbi e-mandate alert is not a finance debit`() {
        val parser = loadFinanceParser()
        val sender = "VM-HDFCBK-S"
        val body = "Pre-debit alert: Rs. 599.00 will be debited from your HDFC A/c XX4821 on 28-Dec-2026 towards Netflix standing instruction."
        assertEquals(SmsIntent.PRE_DEBIT_REMINDER, SmsIntentClassifier.classify(sender, body).intent)
        assertNull(parser.parse(sender, body))

        val notif = NotificationFormatter.format(sender, sender, body, SmsCategory.TRANSACTIONS, financeParser = parser)
        assertEquals(NotificationRoute.PRE_DEBIT, notif.route)
        assertEquals("Auto-Debit • ₹599", notif.collapsedHeadline)
    }

    @Test
    fun `failed transaction is excluded from finance ledger`() {
        val parser = loadFinanceParser()
        val sender = "AX-SBIINB-S"
        val body = "Your UPI txn of Rs. 1,200.00 from SBI A/c XX9912 has failed due to bank server timeout."
        assertEquals(SmsIntent.TRANSACTION_FAILED, SmsIntentClassifier.classify(sender, body).intent)
        assertNull(parser.parse(sender, body))

        val notif = NotificationFormatter.format(sender, sender, body, SmsCategory.TRANSACTIONS, financeParser = parser)
        assertEquals(NotificationRoute.FAILED, notif.route)
        assertEquals("Failed • ₹1,200", notif.collapsedHeadline)
    }

    @Test
    fun `otp with transaction amount routes strictly to otp`() {
        val parser = loadFinanceParser()
        val sender = "AX-HDFCBK-S"
        val body = "OTP is 761393 for txn of INR 172.00 at SWIGGY INST on HDFC Bank card ending 6651. Do not share."
        assertEquals(SmsIntent.OTP_AUTH, SmsIntentClassifier.classify(sender, body).intent)
        assertNull(parser.parse(sender, body))

        val notif = NotificationFormatter.format(sender, sender, body, SmsCategory.TRANSACTIONS, preExtractedOtp = "761393", financeParser = parser)
        assertEquals(NotificationRoute.OTP, notif.route)
        assertEquals("761393", notif.collapsedHeadline)
    }

    @Test
    fun `fastag wallet recharge and promotional loan bait are excluded from ledger`() {
        val parser = loadFinanceParser()
        val fastagBody = "Your NHAI FASTag wallet recharged with Rs. 500.00. Updated balance Rs. 750.00."
        assertEquals(SmsIntent.WALLET_RECHARGE_CONFIRMATION, SmsIntentClassifier.classify("VM-IHMCL-S", fastagBody).intent)
        assertNull(parser.parse("VM-IHMCL-S", fastagBody))

        val promoBody = "Congrats! You are eligible for a pre-approved instant loan up to Rs. 5,00,000. Apply now!"
        assertEquals(SmsIntent.PROMOTIONAL_OFFER, SmsIntentClassifier.classify("VM-HDFCBK-P", promoBody).intent)
        assertNull(parser.parse("VM-HDFCBK-P", promoBody))
    }

    @Test
    fun `refund and genuine bank credit are parsed with correct direction`() {
        val parser = loadFinanceParser()
        val refundBody = "Refund of Rs. 172.50 processed to HDFC Bank Card 6651 from Swiggy."
        val refundTx = parser.parse("VM-HDFCBK-S", refundBody)
        assertNotNull(refundTx)
        assertEquals(TransactionDirection.CREDIT, refundTx!!.direction)
        assertEquals("Refund", refundTx.spendCategory)

        val salaryBody = "Rs. 5,000.00 credited to your HDFC Bank A/c XX4821 via UPI."
        val creditTx = parser.parse("VM-HDFCBK-S", salaryBody)
        assertNotNull(creditTx)
        assertEquals(TransactionDirection.CREDIT, creditTx!!.direction)

        val notif = NotificationFormatter.format("VM-HDFCBK-S", "HDFC Bank", salaryBody, SmsCategory.TRANSACTIONS, financeParser = parser)
        assertEquals(NotificationRoute.TRANSACTION, notif.route)
        assertEquals(TransactionTone.CREDIT, notif.transactionTone)
        assertEquals("+₹5,000", notif.collapsedHeadline)
    }
}
