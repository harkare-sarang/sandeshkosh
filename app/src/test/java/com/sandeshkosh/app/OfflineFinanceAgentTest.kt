package com.sandeshkosh.app

import com.sandeshkosh.app.data.ai.AgentSessionSecurityState
import com.sandeshkosh.app.data.ai.DeterministicFinanceQueryEngine
import com.sandeshkosh.app.data.ai.FinanceToolSet
import com.sandeshkosh.app.data.ai.OfflineModelManager
import com.sandeshkosh.app.data.local.dao.FinancialTransactionDao
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SearchMessageTuple
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.domain.model.AgentCardPayload
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.parser.AccountType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class OfflineFinanceAgentTest {

    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    private fun ts(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(ist, Locale.ENGLISH).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun sampleTxns(): List<FinancialTransactionEntity> = listOf(
        FinancialTransactionEntity(
            id = 1L,
            sourceMessageId = 101L,
            threadId = 1L,
            bankName = "HDFC",
            accountMask = "••6651",
            accountType = AccountType.CREDIT_CARD.name,
            amountPaise = 45000L, // ₹450
            direction = "DEBIT",
            merchantOrCounterparty = "Swiggy",
            paymentChannel = "CARD",
            availableBalancePaise = null,
            dedupKey = "t1",
            spendCategory = "Food",
            timestamp = ts(2026, Calendar.DECEMBER, 20),
        ),
        FinancialTransactionEntity(
            id = 2L,
            sourceMessageId = 102L,
            threadId = 1L,
            bankName = "HDFC",
            accountMask = "••6651",
            accountType = AccountType.CREDIT_CARD.name,
            amountPaise = 55000L, // ₹550
            direction = "DEBIT",
            merchantOrCounterparty = "Swiggy",
            paymentChannel = "CARD",
            availableBalancePaise = null,
            dedupKey = "t2",
            spendCategory = "Food",
            timestamp = ts(2026, Calendar.DECEMBER, 22),
        ),
        FinancialTransactionEntity(
            id = 3L,
            sourceMessageId = 103L,
            threadId = 2L,
            bankName = "ICICI",
            accountMask = "••2643",
            accountType = AccountType.SAVINGS.name,
            amountPaise = 245000L, // ₹2,450
            direction = "DEBIT",
            merchantOrCounterparty = "MSEDCL Electricity",
            paymentChannel = "UPI",
            availableBalancePaise = 8500000L, // ₹85,000
            dedupKey = "t3",
            spendCategory = "Utilities",
            timestamp = ts(2026, Calendar.DECEMBER, 15),
        ),
        FinancialTransactionEntity(
            id = 4L,
            sourceMessageId = 104L,
            threadId = 2L,
            bankName = "ICICI",
            accountMask = "••2643",
            accountType = AccountType.SAVINGS.name,
            amountPaise = 120000L, // ₹1,200
            direction = "DEBIT",
            merchantOrCounterparty = "Amazon",
            paymentChannel = "UPI",
            availableBalancePaise = 8745000L,
            dedupKey = "t4",
            spendCategory = "Shopping",
            timestamp = ts(2026, Calendar.NOVEMBER, 18),
        ),
    )

    private fun sampleReminders(): List<ReminderEntity> = listOf(
        ReminderEntity(
            id = 1L,
            sourceMessageId = 201L,
            threadId = 10L,
            reminderType = "BILL",
            title = "Airtel Postpaid Bill",
            subtitle = "Due 28 Dec",
            amountPaise = 117900L,
            dueTimestamp = ts(2026, Calendar.DECEMBER, 28),
            dueDateText = "28 Dec 2026",
            isCompleted = false,
            actualBillerName = "Airtel Postpaid",
            billerCategory = "POSTPAID_MOBILE",
            status = "UPCOMING",
        ),
        ReminderEntity(
            id = 2L,
            sourceMessageId = 202L,
            threadId = 11L,
            reminderType = "BILL",
            title = "MSEDCL Electricity Bill",
            subtitle = "Paid via UPI",
            amountPaise = 245000L,
            dueTimestamp = ts(2026, Calendar.DECEMBER, 15),
            dueDateText = "15 Dec 2026",
            isCompleted = true,
            actualBillerName = "MSEDCL Electricity",
            billerCategory = "ELECTRICITY",
            status = "PAID",
            paidTimestampMillis = ts(2026, Calendar.DECEMBER, 15),
        ),
    )

    private fun buildToolSet(
        securityState: AgentSessionSecurityState = AgentSessionSecurityState(),
        biometricLockRequired: Boolean = true,
    ): FinanceToolSet {
        val txDao = FakeTransactionDao(sampleTxns())
        val remDao = FakeReminderDao(sampleReminders())
        val msgDao = Proxy.newProxyInstance(
            SmsMessageDao::class.java.classLoader,
            arrayOf(SmsMessageDao::class.java),
        ) { _, method, _ ->
            if (method.name == "searchMessagesOnce") {
                listOf(
                    SearchMessageTuple(
                        id = 301L,
                        threadId = 20L,
                        address = "JD-IRCTCi-S",
                        displayName = "IRCTC",
                        body = "PNR 4512890312 Confirmed for 28 Dec",
                        timestamp = ts(2026, Calendar.DECEMBER, 24),
                        simSlot = 1,
                        category = SmsCategory.TRANSACTIONS,
                        isStarred = false,
                    )
                )
            } else {
                emptyList<Any>()
            }
        } as SmsMessageDao

        return FinanceToolSet(
            transactionDao = txDao,
            reminderDao = remDao,
            messageDao = msgDao,
            securityState = securityState,
            isBiometricLockRequired = { biometricLockRequired },
        )
    }

    @Test
    fun `FinanceToolSet computes exact SQL totals, bill history, and period comparisons`() {
        val toolSet = buildToolSet()
        toolSet.beginTurn("Swiggy December")

        val swiggyJson = Json.parseToJsonElement(
            toolSet.queryTransactions(
                startDate = "2026-12-01",
                endDate = "2026-12-31",
                merchant = "Swiggy",
            )
        ).jsonObject
        assertEquals(2, swiggyJson["transactionCount"]?.jsonPrimitive?.intOrNull)
        assertEquals("₹1,000", swiggyJson["totalDebit"]?.jsonPrimitive?.contentOrNull)
        assertEquals("₹500", swiggyJson["averageAmount"]?.jsonPrimitive?.contentOrNull)

        val billsJson = Json.parseToJsonElement(toolSet.queryBills(status = "ALL")).jsonObject
        assertEquals(2, billsJson["billCount"]?.jsonPrimitive?.intOrNull)
        assertEquals("₹2,450", billsJson["paidAmount"]?.jsonPrimitive?.contentOrNull)
        assertEquals("₹1,179", billsJson["dueAmount"]?.jsonPrimitive?.contentOrNull)

        val elecHistory = Json.parseToJsonElement(toolSet.getBillPaymentHistory(billerOrCategory = "electricity")).jsonObject
        assertEquals(1, elecHistory["paidBillCount"]?.jsonPrimitive?.intOrNull)
        assertEquals(1, elecHistory["ledgerPaymentCount"]?.jsonPrimitive?.intOrNull)
        assertEquals("₹2,450", elecHistory["totalPaid"]?.jsonPrimitive?.contentOrNull)

        val cmp = Json.parseToJsonElement(
            toolSet.comparePeriods(
                periodAStart = "2026-11-01",
                periodAEnd = "2026-11-30",
                periodBStart = "2026-12-01",
                periodBEnd = "2026-12-31",
            )
        ).jsonObject
        // Nov: ₹1,200; Dec: ₹3,450 -> delta ₹2,250 INCREASED
        assertEquals("₹1,200", cmp["periodATotal"]?.jsonPrimitive?.contentOrNull)
        assertEquals("₹3,450", cmp["periodBTotal"]?.jsonPrimitive?.contentOrNull)
        assertEquals("₹2,250", cmp["delta"]?.jsonPrimitive?.contentOrNull)
        assertEquals("INCREASED", cmp["direction"]?.jsonPrimitive?.contentOrNull)
    }

    @Test
    fun `FinanceToolSet enforces biometric lock on account balances until unlocked`() {
        val securityState = AgentSessionSecurityState()
        val toolSet = buildToolSet(securityState = securityState, biometricLockRequired = true)
        toolSet.beginTurn("What is my ICICI balance?")

        val locked = Json.parseToJsonElement(toolSet.getAccountBalances("ICICI")).jsonObject
        assertEquals("LOCKED_BIOMETRIC_REQUIRED", locked["status"]?.jsonPrimitive?.contentOrNull)
        val lockedCards = toolSet.drainCards()
        assertTrue(lockedCards.single() is AgentCardPayload.BiometricLockCard)

        securityState.setBalanceRevealed(true)
        toolSet.beginTurn("What is my ICICI balance?")
        val unlocked = Json.parseToJsonElement(toolSet.getAccountBalances("ICICI")).jsonObject
        assertEquals("UNLOCKED", unlocked["status"]?.jsonPrimitive?.contentOrNull)
        val unlockedCards = toolSet.drainCards()
        assertTrue(unlockedCards.single() is AgentCardPayload.BalancesCard)
    }

    @Test
    fun `DeterministicFinanceQueryEngine resolves natural queries with zero LLM installed`() {
        val toolSet = buildToolSet()
        val engine = DeterministicFinanceQueryEngine(toolSet)
        val dec26 = ts(2026, Calendar.DECEMBER, 26)

        val billsRes = engine.execute("Bills due this week", nowMillis = dec26, timeZone = ist)
        assertTrue(billsRes.summary.contains("1 bill"))
        assertTrue(billsRes.cards.any { it is AgentCardPayload.BillsSummaryCard })

        val swiggyRes = engine.execute("Total spend on Swiggy this month", nowMillis = dec26, timeZone = ist)
        assertTrue(swiggyRes.summary.contains("₹1,000"))
        assertTrue(swiggyRes.cards.any { it is AgentCardPayload.TransactionsCard })

        val topRes = engine.execute("Top merchants this month", nowMillis = dec26, timeZone = ist)
        assertTrue(topRes.summary.contains("₹3,450"))
        assertTrue(topRes.cards.any { it is AgentCardPayload.SpendingBreakdownCard })
    }

    @Test
    fun `OfflineModelManager RAM recommendation and file validation work accurately`() {
        assertEquals("qwen3_0_6b_int4", OfflineModelManager.recommendedModelIdForRamGb(4.0))
        assertEquals("qwen3_1_7b_int4", OfflineModelManager.recommendedModelIdForRamGb(8.0))
        assertEquals("gemma_4_e2b", OfflineModelManager.recommendedModelIdForRamGb(12.0))

        assertTrue(OfflineModelManager.isValidLitertLmFileName("Qwen3-1.7B.litertlm"))
        assertFalse(OfflineModelManager.isValidLitertLmFileName("model.gguf"))
    }
}

private class FakeTransactionDao(
    private val items: List<FinancialTransactionEntity>,
) : FinancialTransactionDao {
    override fun observeAll(): Flow<List<FinancialTransactionEntity>> = flowOf(items)
    override suspend fun getAllOnce(): List<FinancialTransactionEntity> = items
    override suspend fun insertIgnore(items: List<FinancialTransactionEntity>) = Unit
    override suspend fun insertIgnoreSingle(item: FinancialTransactionEntity) = Unit
    override suspend fun deleteAll() = Unit
}

private class FakeReminderDao(
    private val items: List<ReminderEntity>,
) : ReminderDao {
    override fun observeUpcoming(): Flow<List<ReminderEntity>> = flowOf(items.filter { !it.isCompleted })
    override fun observePast(): Flow<List<ReminderEntity>> = flowOf(items.filter { it.isCompleted })
    override suspend fun getUpcomingBillRemindersOnce(): List<ReminderEntity> = items.filter { !it.isCompleted }
    override suspend fun getAllOnce(): List<ReminderEntity> = items
    override fun observeCount(): Flow<Int> = flowOf(items.size)
    override suspend fun insertIgnore(items: List<ReminderEntity>) = Unit
    override suspend fun insertIgnoreSingle(item: ReminderEntity): Long = 0L
    override suspend fun insertSingle(item: ReminderEntity): Long = 0L
    override suspend fun updateReminder(item: ReminderEntity) = Unit
    override suspend fun setCompletedWithStatus(id: Long, completed: Boolean, status: String, paidTs: Long?) = Unit
    override suspend fun deleteAutoExtractedReminders() = Unit
}
