package com.sandeshkosh.app.domain.parser

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.parser.EntityRole
import com.sandeshkosh.app.data.parser.SenderRegistry
import com.sandeshkosh.app.domain.model.AccountStatusLabel
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.FinanceSection
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class FinanceAccountDiscoveryTest {

    private lateinit var parser: FinanceParser
    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    @Before
    fun setUp() {
        val candidates = listOf(
            File("src/main/assets/rules/bank_patterns.json"),
            File("app/src/main/assets/rules/bank_patterns.json"),
        )
        val file = candidates.first { it.exists() }
        parser = FinanceParser.fromJson(file.readText())
    }

    private fun ts(year: Int, monthZeroBased: Int, day: Int, hour: Int = 10, minute: Int = 0): Long {
        return Calendar.getInstance(ist, Locale.ENGLISH).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun entityFromParsed(
        id: Long,
        parsed: ParsedTransaction,
        timestamp: Long,
    ): FinancialTransactionEntity = FinancialTransactionEntity(
        sourceMessageId = id,
        threadId = id,
        bankName = parsed.bankName,
        accountMask = parsed.accountMask,
        accountType = parsed.accountType.name,
        amountPaise = parsed.amountPaise,
        direction = parsed.direction.name,
        merchantOrCounterparty = parsed.merchantOrCounterparty,
        paymentChannel = parsed.paymentChannel,
        availableBalancePaise = parsed.availableBalancePaise,
        referenceId = parsed.referenceId,
        dedupKey = parsed.dedupKey() ?: "MSG:$id",
        spendCategory = parsed.spendCategory,
        timestamp = timestamp,
        isBillSettlement = parsed.isBillSettlement,
        isInternalTransfer = parsed.isInternalTransfer,
    )

    // -------------------------------------------------------------------------
    // 1. DLT Sender Normalization & Bank Mapping
    // -------------------------------------------------------------------------

    @Test
    fun `normalizes all Bank of India DLT variants into a single Bank of India XX1234 account`() {
        val senders = listOf(
            "JD-BOIIND-S",
            "JX-BOIIND-S",
            "VM-BOIIND-S",
            "VK-BOIIND-S",
            "JD-BOIIND",
            "VM-BOIIND",
        )
        val baseTime = ts(2026, Calendar.DECEMBER, 20)
        val entities = senders.mapIndexed { idx, sender ->
            val sms = "Rs. ${500 + idx * 100}.00 debited from your A/c XX1234 on 20-12-26 via UPI to MERCHANT$idx. Avl Bal: Rs. 25,000.00."
            val parsed = parser.parse(sender, sms)
            assertThat(parsed).isNotNull()
            assertThat(parsed!!.bankName).isEqualTo("Bank of India")
            assertThat(parsed.accountMask).isEqualTo("••1234")
            entityFromParsed(idx + 1L, parsed, baseTime + idx * 3_600_000L)
        }

        val sections = FinanceLedgerEngine.discoverAccounts(entities)
        val accounts = sections[FinanceSection.ACCOUNTS].orEmpty()
        assertThat(accounts).hasSize(1)
        assertThat(accounts.first().labelWithMask).isEqualTo("Bank of India XX1234")
        assertThat(accounts.first().transactionCount).isEqualTo(senders.size)
    }

    @Test
    fun `maps expanded Indian bank DLT sender codes cleanly`() {
        val cases = mapOf(
            "AD-CBSSBI-S" to "SBI",
            "VM-SBIPSG-S" to "SBI",
            "JX-CANBNK-S" to "Canara Bank",
            "VD-BARODB-S" to "Bank of Baroda",
            "AD-UNIONB-S" to "Union Bank of India",
            "JK-PNBSMS-S" to "PNB",
            "AX-FEDBNK-S" to "Federal Bank",
            "VM-RBLBNK-S" to "RBL Bank",
        )
        cases.forEach { (sender, expectedBank) ->
            val resolved = SenderRegistry.resolve(sender)
            assertThat(resolved.role).isEqualTo(EntityRole.BANK_OR_CARD_ISSUER)
            assertThat(resolved.canonicalName).isEqualTo(expectedBank)

            val parsed = parser.parse(
                sender,
                "INR 1,200.00 debited from A/c XX4321 via UPI on 28-12-26. Avl Bal INR 14,000.00.",
            )
            assertThat(parsed).isNotNull()
            assertThat(parsed!!.bankName).isEqualTo(expectedBank)
        }
    }

    // -------------------------------------------------------------------------
    // 2. Strict Allowlist for Finance ACCOUNTS
    // -------------------------------------------------------------------------

    @Test
    fun `excludes insurers, telecom billers, ecommerce stores, and gift voucher portals from Finance`() {
        val excludedSamples = listOf(
            "JD-LICIND-S" to "Premium of Rs. 12,500.00 paid for Policy No 88991234 on 20-12-26.",
            "AD-AIRBIL-S" to "Rs. 799.00 paid for your Airtel Postpaid account 99881234.",
            "VM-AIRBLK-S" to "Rs. 1,499.00 paid for Airtel Black A/c 77661234.",
            "JX-BWKOOF-S" to "Order #55441234 of Rs. 1,299.00 paid successfully at Bewakoof.",
            "AD-GYFTRR-S" to "Voucher worth Rs. 2,000.00 paid via GyFTR order 33221234.",
        )

        excludedSamples.forEach { (sender, body) ->
            val parsed = parser.parse(sender, body)
            assertThat(parsed).isNull()
        }
    }

    // -------------------------------------------------------------------------
    // 3. Third-Party Refund Banker & Disbursement Attribution (SBI ITR Refund)
    // -------------------------------------------------------------------------

    @Test
    fun `does not create SBI account for SBI ITR Refund Banker SMS and deduplicates against ICICI credit`() {
        val t1 = ts(2026, Calendar.DECEMBER, 20, 11, 0)
        val t2 = ts(2026, Calendar.DECEMBER, 20, 18, 0)

        val iciciPrior = parser.parse(
            "AD-ICICIB-S",
            "Rs. 500.00 debited from ICICI Bank A/c XX5678 on 18-12-26 via UPI. Avl Bal: Rs. 20,000.00.",
        )!!
        val iciciRefundCredit = parser.parse(
            "AD-ICICIB-S",
            "INR 50,000.00 credited to your ICICI Bank A/c XX5678 on 20-12-26 via NEFT. Avl Bal: Rs. 70,000.00.",
        )!!
        val sbiItrRefund = parser.parse(
            "VM-SBIPSG-S",
            "Dear Taxpayer, Your Income Tax Refund of Rs. 50,000.00 from CPC ITD has been credited to your A/c XX5678 by SBI Refund Banker.",
        )

        // SBI ITR refund must be flagged as third-party disbursement (or excluded from creating SBI XX5678)
        assertThat(sbiItrRefund).isNotNull()
        assertThat(sbiItrRefund!!.isThirdPartyDisbursement).isTrue()

        val allEntities = listOf(
            entityFromParsed(1L, iciciPrior, ts(2026, Calendar.DECEMBER, 18, 9, 0)),
            entityFromParsed(2L, iciciRefundCredit, t1),
            entityFromParsed(3L, sbiItrRefund, t2),
        )

        val reconciled = FinanceLedgerEngine.reconcileTransactions(allEntities)
        val sections = FinanceLedgerEngine.discoverAccounts(reconciled)
        val accounts = sections[FinanceSection.ACCOUNTS].orEmpty()

        // Must NOT create SBI XX5678
        assertThat(accounts.map { it.labelWithMask }).containsExactly("ICICI Bank XX5678")
        // Deduplicated against ICICI's own Rs. 50,000 credit within +/- 48h (so 2 txns, not 3)
        assertThat(accounts.first().transactionCount).isEqualTo(2)
    }

    @Test
    fun `drops unmatched third-party refund banker SMS so no phantom bank account is created`() {
        val sbiItrRefund = parser.parse(
            "VM-CBSSBI-S",
            "Your Income Tax Refund (ITR) of Rs. 18,500.00 has been credited to your A/c XX9012.",
        )
        assertThat(sbiItrRefund).isNotNull()
        assertThat(sbiItrRefund!!.isThirdPartyDisbursement).isTrue()

        val reconciled = FinanceLedgerEngine.reconcileTransactions(
            listOf(entityFromParsed(10L, sbiItrRefund, ts(2026, Calendar.DECEMBER, 22))),
        )
        val sections = FinanceLedgerEngine.discoverAccounts(reconciled)
        assertThat(sections[FinanceSection.ACCOUNTS].orEmpty()).isEmpty()
    }

    // -------------------------------------------------------------------------
    // 4. Prevent Counterparty / Beneficiary Account Leakage
    // -------------------------------------------------------------------------

    @Test
    fun `ignores beneficiary account numbers and binds only first-party account mask`() {
        val sms1 = "Rs. 5,000.00 debited from A/c XX1234 and transferred to A/c XX9012 on 25-12-26. Avl Bal: Rs. 30,000.00."
        val parsed1 = parser.parse("AX-HDFCBK-S", sms1)
        assertThat(parsed1).isNotNull()
        assertThat(parsed1!!.accountMask).isEqualTo("••1234")

        val sms2 = "Transferred Rs. 4,000.00 to A/c XX9012 from your A/c XX1234 via IMPS on 25-12-26."
        val parsed2 = parser.parse("AX-HDFCBK-S", sms2)
        assertThat(parsed2).isNotNull()
        assertThat(parsed2!!.accountMask).isEqualTo("••1234")

        val sms3 = "Rs. 3,000.00 transferred to beneficiary A/c XX9012 via NEFT on 25-12-26."
        val parsed3 = parser.parse("AX-HDFCBK-S", sms3)
        assertThat(parsed3).isNotNull()
        assertThat(parsed3!!.accountMask).isEqualTo("••0000")
    }

    // -------------------------------------------------------------------------
    // 5. Clean Up Orphan / Numberless Bank Rows
    // -------------------------------------------------------------------------

    @Test
    fun `reconciles numberless bank alerts into single numbered account and drops orphan when multiple exist`() {
        val now = ts(2026, Calendar.DECEMBER, 28)

        // Case A: Single numbered HDFC account + 1 numberless HDFC alert -> merge into 1 row
        val hdfcNumbered = FinancialTransactionEntity(
            sourceMessageId = 1L,
            threadId = 1L,
            bankName = "HDFC Bank",
            accountMask = "••1234",
            accountType = AccountType.SAVINGS.name,
            amountPaise = 100000L,
            direction = TransactionDirection.DEBIT.name,
            merchantOrCounterparty = "Swiggy",
            paymentChannel = "UPI",
            availableBalancePaise = 5000000L,
            referenceId = null,
            dedupKey = "MSG:1",
            spendCategory = "Food",
            timestamp = now - 86_400_000L,
        )
        val hdfcNumberless = hdfcNumbered.copy(
            sourceMessageId = 2L,
            accountMask = "••0000",
            availableBalancePaise = null,
            dedupKey = "MSG:2",
            timestamp = now,
        )

        // Case B: Two numbered ICICI accounts + 1 numberless ICICI alert -> no orphan "ICICI Bank" row
        val icici1 = hdfcNumbered.copy(
            sourceMessageId = 3L,
            bankName = "ICICI Bank",
            accountMask = "••5678",
            dedupKey = "MSG:3",
        )
        val icici2 = hdfcNumbered.copy(
            sourceMessageId = 4L,
            bankName = "ICICI Bank",
            accountMask = "••9012",
            dedupKey = "MSG:4",
        )
        val iciciOrphan = hdfcNumbered.copy(
            sourceMessageId = 5L,
            bankName = "ICICI Bank",
            accountMask = "••0000",
            availableBalancePaise = null,
            dedupKey = "MSG:5",
        )

        // Case C: Axis Bank with ONLY a numberless alert and NO Avbl bal -> omitted from ACCOUNTS
        val axisNoBal = hdfcNumbered.copy(
            sourceMessageId = 6L,
            bankName = "Axis Bank",
            accountMask = "••0000",
            availableBalancePaise = null,
            dedupKey = "MSG:6",
        )

        val sections = FinanceLedgerEngine.discoverAccounts(
            listOf(hdfcNumbered, hdfcNumberless, icici1, icici2, iciciOrphan, axisNoBal),
        )
        val accounts = sections[FinanceSection.ACCOUNTS].orEmpty()
        assertThat(accounts.map { it.labelWithMask }).containsExactly(
            "HDFC Bank XX1234",
            "ICICI Bank XX5678",
            "ICICI Bank XX9012",
        )
        assertThat(accounts.first { it.labelWithMask == "HDFC Bank XX1234" }.transactionCount).isEqualTo(2)
    }

    // -------------------------------------------------------------------------
    // 6. Date Formatting, Year Clarity & 3-Letter Months ("Sep" not "Sept")
    // -------------------------------------------------------------------------

    @Test
    fun `formatShortDate shows year for prior years and standardizes September to 3-letter Sep`() {
        val now = ts(2026, Calendar.DECEMBER, 29, 12, 0)
        val sameYearDec = ts(2026, Calendar.DECEMBER, 29, 9, 0)
        val priorYearDec = ts(2025, Calendar.DECEMBER, 19, 9, 0)
        val sameYearSep = ts(2026, Calendar.SEPTEMBER, 15, 9, 0)
        val priorYearSep = ts(2025, Calendar.SEPTEMBER, 8, 9, 0)

        assertThat(
            MessageDateTimeFormatter.formatShortDate(sameYearDec, nowMillis = now, timeZone = ist, locale = Locale.UK)
        ).isEqualTo("29 Dec")
        assertThat(
            MessageDateTimeFormatter.formatShortDate(priorYearDec, nowMillis = now, timeZone = ist, locale = Locale.UK)
        ).isEqualTo("19 Dec 2025")
        assertThat(
            MessageDateTimeFormatter.formatShortDate(sameYearSep, nowMillis = now, timeZone = ist, locale = Locale.UK)
        ).isEqualTo("15 Sep")
        assertThat(
            MessageDateTimeFormatter.formatShortDate(priorYearSep, nowMillis = now, timeZone = ist, locale = Locale.UK)
        ).isEqualTo("08 Sep 2025")
    }

    // -------------------------------------------------------------------------
    // 7. Last Txn Direction & Inactive (>180 days) Partitioning
    // -------------------------------------------------------------------------

    @Test
    fun `tracks latest transaction direction for Last txn accounts and partitions inactive accounts`() {
        val now = ts(2026, Calendar.DECEMBER, 29)
        val activeTx = FinancialTransactionEntity(
            sourceMessageId = 1L,
            threadId = 1L,
            bankName = "HDFC Bank",
            accountMask = "••1234",
            accountType = AccountType.SAVINGS.name,
            amountPaise = 85000L,
            direction = TransactionDirection.DEBIT.name,
            merchantOrCounterparty = "Zomato",
            paymentChannel = "UPI",
            availableBalancePaise = null,
            referenceId = null,
            dedupKey = "MSG:1",
            spendCategory = "Food",
            timestamp = now - 5L * 86_400_000L,
        )
        val oldTx = activeTx.copy(
            sourceMessageId = 2L,
            bankName = "SBI",
            accountMask = "••4321",
            availableBalancePaise = 1200000L,
            dedupKey = "MSG:2",
            timestamp = now - 210L * 86_400_000L,
        )

        val sections = FinanceLedgerEngine.discoverAccounts(listOf(activeTx, oldTx))
        val accounts = sections[FinanceSection.ACCOUNTS].orEmpty()
        val hdfc = accounts.first { it.labelWithMask == "HDFC Bank XX1234" }
        assertThat(hdfc.statusLabel).isEqualTo(AccountStatusLabel.LAST_TXN_ON)
        assertThat(hdfc.latestTransactionDirection).isEqualTo(TransactionDirection.DEBIT)

        val (active, inactive) = FinanceLedgerEngine.partitionByActivity(accounts, nowMillis = now)
        assertThat(active.map { it.labelWithMask }).containsExactly("HDFC Bank XX1234")
        assertThat(inactive.map { it.labelWithMask }).containsExactly("SBI XX4321")
    }

    // -------------------------------------------------------------------------
    // 8. Unified (normalizedBank, last4) Entity Resolution & Card Precedence
    // -------------------------------------------------------------------------

    @Test
    fun `clubs credit card and generic short debit alerts for same bank and last4 under CREDIT_CARDS only`() {
        val t1 = ts(2026, Calendar.DECEMBER, 20, 14, 0)
        val t2 = ts(2026, Calendar.DECEMBER, 21, 18, 0)

        val msg1 = parser.parse(
            "AX-HDFCBK-S",
            "Spent Rs. 1,250 on HDFC Bank Credit Card XX4411 at Swiggy.",
        )
        val msg2 = parser.parse(
            "AX-HDFCBK-S",
            "Rs. 601 debited from HDFC Bank XX4411 via UPI.",
        )
        assertThat(msg1).isNotNull()
        assertThat(msg2).isNotNull()
        assertThat(msg1!!.accountMask).isEqualTo("••4411")
        assertThat(msg2!!.accountMask).isEqualTo("••4411")

        val entities = listOf(
            entityFromParsed(101L, msg1, t1),
            entityFromParsed(102L, msg2, t2),
        )
        val sections = FinanceLedgerEngine.discoverAccounts(entities)

        assertThat(sections[FinanceSection.ACCOUNTS].orEmpty()).isEmpty()
        val creditCards = sections[FinanceSection.CREDIT_CARDS].orEmpty()
        assertThat(creditCards).hasSize(1)
        assertThat(creditCards.first().labelWithMask).isEqualTo("HDFC Bank XX4411")
        assertThat(creditCards.first().transactionCount).isEqualTo(2)

        // Unified ledger lookup returns both transactions
        val ledger = FinanceLedgerEngine.filterAndSortTransactions(
            transactions = entities,
            accountKey = creditCards.first().accountKey,
        )
        assertThat(ledger).hasSize(2)
    }

    @Test
    fun `promotes entity to CREDIT_CARD when generic message arrives first and Credit Card message arrives later`() {
        val tEarlier = ts(2026, Calendar.DECEMBER, 18, 9, 0)
        val tLater = ts(2026, Calendar.DECEMBER, 25, 19, 0)

        val genericFirst = parser.parse(
            "AX-HDFCBK-S",
            "Rs. 601 debited from HDFC Bank XX4411 via UPI.",
        )!!
        val creditCardLater = parser.parse(
            "AX-HDFCBK-S",
            "Spent Rs. 1,250 on HDFC Bank Credit Card XX4411 at Swiggy. Avl Limit Rs. 85,000.",
        )!!

        val entities = listOf(
            entityFromParsed(201L, genericFirst, tEarlier),
            entityFromParsed(202L, creditCardLater, tLater),
        )
        val sections = FinanceLedgerEngine.discoverAccounts(entities)

        assertThat(sections[FinanceSection.ACCOUNTS].orEmpty()).isEmpty()
        val creditCards = sections[FinanceSection.CREDIT_CARDS].orEmpty()
        assertThat(creditCards).hasSize(1)
        assertThat(creditCards.first().labelWithMask).isEqualTo("HDFC Bank XX4411")
        assertThat(creditCards.first().transactionCount).isEqualTo(2)
    }

    @Test
    fun `binds account and debit card masks by proximity without cross-misclassification`() {
        val sms = "Rs. 2,500.00 debited from A/c XX8822 using Debit Card XX9933 on 26-12-26. Avl Bal: Rs. 40,000.00."
        val bindings = parser.extractInstrumentBindings(sms)
        assertThat(bindings).containsEntry("••8822", AccountType.SAVINGS)
        assertThat(bindings).containsEntry("••9933", AccountType.DEBIT_CARD)

        // Primary transaction debited from A/c XX8822 stays SAVINGS (not misclassified as DEBIT_CARD)
        val parsed = parser.parse("AX-HDFCBK-S", sms)
        assertThat(parsed).isNotNull()
        assertThat(parsed!!.accountMask).isEqualTo("••8822")
        assertThat(parsed.accountType).isEqualTo(AccountType.SAVINGS)
    }

    // -------------------------------------------------------------------------
    // 9. Hero Summary Aggregates & Credit Card Utilization
    // -------------------------------------------------------------------------

    @Test
    fun `computes Hero Summary net funds, monthly spend, 7-day capsules, upcoming bills, and card utilization`() {
        val now = ts(2026, Calendar.DECEMBER, 29, 15, 0)
        val savingsAvbl = FinancialTransactionEntity(
            sourceMessageId = 301L,
            threadId = 301L,
            bankName = "HDFC Bank",
            accountMask = "••1430",
            accountType = AccountType.SAVINGS.name,
            amountPaise = 250_000L,
            direction = TransactionDirection.DEBIT.name,
            merchantOrCounterparty = "Swiggy",
            paymentChannel = "UPI",
            availableBalancePaise = 20_000_000L, // ₹2,00,000
            referenceId = null,
            dedupKey = "MSG:301",
            spendCategory = "Food",
            timestamp = ts(2026, Calendar.DECEMBER, 28, 12, 0),
        )
        val savingsNoBal = savingsAvbl.copy(
            sourceMessageId = 302L,
            bankName = "ICICI Bank",
            accountMask = "••2301",
            amountPaise = 150_000L,
            availableBalancePaise = null, // Last txn only -> MUST NOT inflate net available funds
            dedupKey = "MSG:302",
            timestamp = ts(2026, Calendar.DECEMBER, 27, 18, 0),
        )
        val ccWithLimit = FinancialTransactionEntity(
            sourceMessageId = 303L,
            threadId = 303L,
            bankName = "HDFC Bank",
            accountMask = "••6651",
            accountType = AccountType.CREDIT_CARD.name,
            amountPaise = 1_000_000L, // ₹10,000 spent
            direction = TransactionDirection.DEBIT.name,
            merchantOrCounterparty = "Amazon",
            paymentChannel = "CARD",
            availableBalancePaise = 19_000_000L, // ₹1,90,000 available limit -> total ₹2,00,000 (5% util)
            referenceId = null,
            dedupKey = "MSG:303",
            spendCategory = "Shopping",
            timestamp = ts(2026, Calendar.DECEMBER, 26, 14, 0),
        )

        val upcomingBills = listOf(
            ReminderEntity(
                id = 1L,
                reminderType = "BILL",
                title = "MSEDCL Electricity",
                subtitle = "Due 04 Jan",
                dueTimestamp = ts(2027, Calendar.JANUARY, 4),
                amountPaise = 210_000L,
                status = "UPCOMING",
            ),
            ReminderEntity(
                id = 2L,
                reminderType = "BILL",
                title = "Airtel Postpaid",
                subtitle = "Paid",
                dueTimestamp = ts(2026, Calendar.DECEMBER, 26),
                amountPaise = 79_900L,
                isCompleted = true,
                status = "PAID",
            ),
        )

        val txns = listOf(savingsAvbl, savingsNoBal, ccWithLimit)
        val sections = FinanceLedgerEngine.discoverAccounts(
            transactions = txns,
            manualLimitsByAccountKey = mapOf("HDFC BANK|••6651" to 20_000_000L),
        )
        val hero = FinanceLedgerEngine.computeHeroSummary(
            transactions = txns,
            sections = sections,
            upcomingReminders = upcomingBills,
            nowMillis = now,
            timeZone = ist,
        )

        assertThat(hero.netAvailableFundsPaise).isEqualTo(20_000_000L)
        assertThat(hero.currentMonthSpendPaise).isEqualTo(1_400_000L)
        assertThat(hero.weeklyDailySpendsPaise).hasSize(7)
        assertThat(hero.weeklyDailySpendsPaise.sum()).isEqualTo(1_400_000L)
        assertThat(hero.upcomingBillsCount).isEqualTo(1)
        assertThat(hero.upcomingBillsTotalPaise).isEqualTo(210_000L)

        val cc = sections[FinanceSection.CREDIT_CARDS]!!.first()
        assertThat(cc.creditLimitPaise).isEqualTo(20_000_000L)
        assertThat(cc.latestAvailableLimitPaise).isEqualTo(19_000_000L)
        assertThat(cc.creditUtilization).isWithin(0.01f).of(0.05f)
        assertThat(cc.labelWithFourDots).isEqualTo("HDFC Bank ••••6651")
    }
}
