package com.sandeshkosh.app.screenshots

import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.domain.model.AccountStatusLabel
import com.sandeshkosh.app.domain.model.AgentCardPayload
import com.sandeshkosh.app.domain.model.AppFontSize
import com.sandeshkosh.app.domain.model.AppLanguage
import com.sandeshkosh.app.domain.model.AppThemeMode
import com.sandeshkosh.app.domain.model.BreakdownRowItem
import com.sandeshkosh.app.domain.model.CreditCardLimitSummary
import com.sandeshkosh.app.domain.model.DiscoveredFinanceAccount
import com.sandeshkosh.app.domain.model.FinanceHeroSummary
import com.sandeshkosh.app.domain.model.FinanceSection
import com.sandeshkosh.app.domain.model.HardwareBackend
import com.sandeshkosh.app.domain.model.LedgerDuration
import com.sandeshkosh.app.domain.model.MonthlyLedgerGroup
import com.sandeshkosh.app.domain.model.OfflineModelSpec
import com.sandeshkosh.app.domain.model.OfflineModelStatus
import com.sandeshkosh.app.domain.model.OfflineModelTier
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.domain.model.SwipeAction
import com.sandeshkosh.app.domain.model.TxCardItem
import com.sandeshkosh.app.domain.parser.AccountType
import com.sandeshkosh.app.domain.parser.TransactionDirection
import com.sandeshkosh.app.ui.screens.ai.AskAiChatMessage
import com.sandeshkosh.app.ui.screens.ai.AskAiUiState
import com.sandeshkosh.app.ui.screens.ai.OfflineModelManagerUiState
import com.sandeshkosh.app.ui.screens.finance.AccountTransactionsUiState
import com.sandeshkosh.app.ui.screens.finance.FinanceOverviewUiState
import com.sandeshkosh.app.ui.screens.inbox.InboxTab
import com.sandeshkosh.app.ui.screens.inbox.InboxUiState
import com.sandeshkosh.app.ui.screens.offers.OfferCategoryTab
import com.sandeshkosh.app.ui.screens.offers.OffersUiState
import com.sandeshkosh.app.ui.screens.reminders.ReminderTab
import com.sandeshkosh.app.ui.screens.reminders.RemindersUiState
import com.sandeshkosh.app.ui.screens.settings.SettingsUiState
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * 100% fabricated, deterministic Indian sample fixtures for multi-theme screenshots.
 */
object FakeScreenshotFixtures {

    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    val fixedNowMs: Long = Calendar.getInstance(ist, Locale.ENGLISH).apply {
        set(2026, Calendar.DECEMBER, 28, 9, 15, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun offsetMinutes(minutesAgo: Int): Long = fixedNowMs - minutesAgo * 60_000L
    private fun offsetHours(hoursAgo: Int): Long = fixedNowMs - hoursAgo * 3_600_000L
    private fun offsetDays(daysAgo: Int, hour: Int = 18, minute: Int = 30): Long =
        Calendar.getInstance(ist, Locale.ENGLISH).apply {
            timeInMillis = fixedNowMs
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }.timeInMillis

    val allThreads: List<SmsThread> = listOf(
        SmsThread(
            threadId = 1L,
            address = "AX-HDFCBK-S",
            normalizedSender = "HDFCBK",
            displayName = "HDFC Bank",
            snippet = "OTP is 482910 for txn of INR 420.00 at Swiggy on HDFC Bank card ending 1234.",
            lastMessageTimestamp = offsetMinutes(2),
            unreadCount = 1,
            messageCount = 4,
            category = SmsCategory.TRANSACTIONS,
            lastSimSlot = SimSlot.SIM_1,
            hasActiveOtp = true,
        ),
        SmsThread(
            threadId = 2L,
            address = "VM-HDFCBK-S",
            normalizedSender = "HDFCBK_TX",
            displayName = "HDFC Bank",
            snippet = "Spent Rs. 1,250.00 On HDFC Bank Card 1234 At Blinkit On 28-12-26.",
            lastMessageTimestamp = offsetMinutes(35),
            unreadCount = 1,
            messageCount = 12,
            category = SmsCategory.TRANSACTIONS,
            lastSimSlot = SimSlot.SIM_1,
        ),
        SmsThread(
            threadId = 3L,
            address = "+919820000101",
            normalizedSender = "9820000101",
            displayName = "Ananya Verma",
            snippet = "Hey! Are we still meeting at 7 PM for dinner near Indiranagar?",
            lastMessageTimestamp = offsetHours(2),
            unreadCount = 2,
            messageCount = 18,
            category = SmsCategory.PERSONAL,
            lastSimSlot = SimSlot.SIM_1,
            isStarred = true,
        ),
        SmsThread(
            threadId = 4L,
            address = "AD-MSEDCL-S",
            normalizedSender = "MSEDCL",
            displayName = "MSEDCL",
            snippet = "Your electricity bill of Rs. 2,450.00 is due on 04 Jan 2027. Pay before due date.",
            lastMessageTimestamp = offsetDays(1, 19, 40),
            unreadCount = 0,
            messageCount = 3,
            category = SmsCategory.TRANSACTIONS,
            lastSimSlot = SimSlot.SIM_2,
        ),
        SmsThread(
            threadId = 5L,
            address = "VM-ICICIB-S",
            normalizedSender = "ICICIB",
            displayName = "ICICI Bank",
            snippet = "Rs. 85,000.00 credited to your ICICI Bank A/c XX9012 via NEFT.",
            lastMessageTimestamp = offsetDays(1, 14, 15),
            unreadCount = 0,
            messageCount = 9,
            category = SmsCategory.TRANSACTIONS,
            lastSimSlot = SimSlot.SIM_1,
        ),
        SmsThread(
            threadId = 6L,
            address = "AD-AIRBIL-S",
            normalizedSender = "AIRBIL",
            displayName = "Airtel",
            snippet = "Thank you! Payment of Rs. 799.00 received for your Airtel Postpaid account.",
            lastMessageTimestamp = offsetDays(2, 11, 20),
            unreadCount = 0,
            messageCount = 6,
            category = SmsCategory.TRANSACTIONS,
            lastSimSlot = SimSlot.SIM_2,
        ),
        SmsThread(
            threadId = 7L,
            address = "+919820000102",
            normalizedSender = "9820000102",
            displayName = "Rohan Kulkarni",
            snippet = "Sent the train PNR details for next weekend's Pune trip.",
            lastMessageTimestamp = offsetDays(2, 9, 5),
            unreadCount = 1,
            messageCount = 7,
            category = SmsCategory.PERSONAL,
            lastSimSlot = SimSlot.SIM_1,
        ),
        SmsThread(
            threadId = 8L,
            address = "AD-SWIGGY-P",
            normalizedSender = "SWIGGY",
            displayName = "Swiggy",
            snippet = "Flat 50% off on dinner tonight! Use code SWIGGY50 on orders above Rs. 299.",
            lastMessageTimestamp = offsetDays(3, 17, 0),
            unreadCount = 0,
            messageCount = 5,
            category = SmsCategory.PROMOTIONS,
            lastSimSlot = SimSlot.SIM_2,
        ),
    )

    val personalThreads: List<SmsThread> = listOf(
        allThreads[2],
        allThreads[6],
        SmsThread(
            threadId = 9L,
            address = "+919820000103",
            normalizedSender = "9820000103",
            displayName = "Mom",
            snippet = "Call me once you reach office safely.",
            lastMessageTimestamp = offsetDays(1, 10, 10),
            unreadCount = 1,
            messageCount = 42,
            category = SmsCategory.PERSONAL,
            lastSimSlot = SimSlot.SIM_1,
            isPinned = true,
        ),
        SmsThread(
            threadId = 10L,
            address = "+919820000104",
            normalizedSender = "9820000104",
            displayName = "Vikram Mehta",
            snippet = "Shared the updated flat maintenance receipt.",
            lastMessageTimestamp = offsetDays(3, 16, 45),
            unreadCount = 0,
            messageCount = 5,
            category = SmsCategory.PERSONAL,
            lastSimSlot = SimSlot.SIM_1,
        ),
    )

    val transactionThreads: List<SmsThread> = allThreads.filter { it.category == SmsCategory.TRANSACTIONS }

    val promoThreads: List<SmsThread> = listOf(
        allThreads[7],
        SmsThread(
            threadId = 11L,
            address = "AD-AMAZON-P",
            normalizedSender = "AMAZON",
            displayName = "Amazon",
            snippet = "Great Republic Sale: Flat ₹300 OFF on electronics. Use code AMZ300.",
            lastMessageTimestamp = offsetDays(1, 12, 0),
            unreadCount = 0,
            messageCount = 3,
            category = SmsCategory.PROMOTIONS,
            lastSimSlot = SimSlot.SIM_2,
        ),
        SmsThread(
            threadId = 12L,
            address = "AD-ZOMATO-P",
            normalizedSender = "ZOMATO",
            displayName = "Zomato",
            snippet = "Weekend Feast: Flat 40% off up to Rs. 150. Use code ZOM40 today.",
            lastMessageTimestamp = offsetDays(2, 19, 0),
            unreadCount = 0,
            messageCount = 2,
            category = SmsCategory.PROMOTIONS,
            lastSimSlot = SimSlot.SIM_2,
        ),
    )

    fun inboxUiState(tab: InboxTab): InboxUiState = InboxUiState(
        selectedTab = tab,
        unreadOnly = false,
        unreadCounts = mapOf(
            SmsCategory.PERSONAL to 2,
            SmsCategory.TRANSACTIONS to 2,
            SmsCategory.PROMOTIONS to 0,
        ),
        hasSmsPermissions = true,
        isDefaultSmsApp = true,
        swipeRightAction = SwipeAction.MARK_READ_UNREAD,
        swipeLeftAction = SwipeAction.DELETE,
    )

    val sampleAccounts: List<DiscoveredFinanceAccount> = listOf(
        DiscoveredFinanceAccount(
            accountKey = "HDFC BANK|••5678",
            displayName = "HDFC Bank",
            accountMask = "••5678",
            section = FinanceSection.ACCOUNTS,
            accountType = AccountType.SAVINGS,
            latestBalanceOrSpentPaise = 14_250_000L, // ₹1,42,500
            statusLabel = AccountStatusLabel.AVBL_BAL_ON,
            statusDateMillis = offsetHours(3),
            hasUnreadActivity = true,
            transactionCount = 14,
            latestTransactionDirection = TransactionDirection.CREDIT,
        ),
        DiscoveredFinanceAccount(
            accountKey = "ICICI BANK|••9012",
            displayName = "ICICI Bank",
            accountMask = "••9012",
            section = FinanceSection.ACCOUNTS,
            accountType = AccountType.SAVINGS,
            latestBalanceOrSpentPaise = 245_000L, // -₹2,450
            statusLabel = AccountStatusLabel.LAST_TXN_ON,
            statusDateMillis = offsetDays(1, 14, 15),
            hasUnreadActivity = false,
            transactionCount = 9,
            latestTransactionDirection = TransactionDirection.DEBIT,
        ),
        DiscoveredFinanceAccount(
            accountKey = "SBI|••4321",
            displayName = "SBI",
            accountMask = "••4321",
            section = FinanceSection.ACCOUNTS,
            accountType = AccountType.SAVINGS,
            latestBalanceOrSpentPaise = 1_850_000L, // ₹18,500
            statusLabel = AccountStatusLabel.AVBL_BAL_ON,
            statusDateMillis = offsetDays(240, 11, 0),
            hasUnreadActivity = false,
            transactionCount = 3,
            latestTransactionDirection = TransactionDirection.CREDIT,
        ),
        DiscoveredFinanceAccount(
            accountKey = "HDFC BANK|••1234",
            displayName = "HDFC Bank",
            accountMask = "••1234",
            section = FinanceSection.CREDIT_CARDS,
            accountType = AccountType.CREDIT_CARD,
            latestBalanceOrSpentPaise = 1_450_000L, // ₹14,500
            statusLabel = AccountStatusLabel.LAST_TXN_ON,
            statusDateMillis = offsetMinutes(35),
            hasUnreadActivity = true,
            transactionCount = 18,
            latestTransactionDirection = TransactionDirection.DEBIT,
            creditLimitPaise = 20_000_000L, // ₹2,00,000
            latestAvailableLimitPaise = 16_540_000L, // ₹1,65,400
            latestAvailableLimitTimestampMillis = offsetMinutes(35),
            creditUtilization = 0.173f,
        ),
        DiscoveredFinanceAccount(
            accountKey = "AXIS BANK|••3456",
            displayName = "Axis Bank",
            accountMask = "••3456",
            section = FinanceSection.DEBIT_CARDS,
            accountType = AccountType.DEBIT_CARD,
            latestBalanceOrSpentPaise = 320_000L, // -₹3,200
            statusLabel = AccountStatusLabel.LAST_TXN_ON,
            statusDateMillis = offsetDays(2, 16, 0),
            hasUnreadActivity = false,
            transactionCount = 4,
            latestTransactionDirection = TransactionDirection.DEBIT,
        ),
    )

    val sampleHeroSummary = FinanceHeroSummary(
        netAvailableFundsPaise = 14_250_000L, // ₹1,42,500.00
        hasAvailableBalance = true,
        currentMonthSpendPaise = 3_425_000L, // ₹34,250
        monthlyBaselinePaise = 5_000_000L,
        spendProgress = 0.68f,
        safePercent = 84,
        weeklyDailySpendsPaise = listOf(420_000L, 280_000L, 510_000L, 340_000L, 690_000L, 460_000L, 190_000L),
        upcomingBillsCount = 3,
        upcomingBillsTotalPaise = 1_240_000L, // ₹12,400
    )

    val financeUiState = FinanceOverviewUiState(
        isBalanceRevealed = true,
        requireFingerprintForBalances = true,
        sections = mapOf(
            FinanceSection.ACCOUNTS to sampleAccounts.filter { it.section == FinanceSection.ACCOUNTS },
            FinanceSection.CREDIT_CARDS to sampleAccounts.filter { it.section == FinanceSection.CREDIT_CARDS },
            FinanceSection.DEBIT_CARDS to sampleAccounts.filter { it.section == FinanceSection.DEBIT_CARDS },
        ),
        heroSummary = sampleHeroSummary,
    )

    val financeMaskedUiState = financeUiState.copy(isBalanceRevealed = false)

    val sampleTransactions: List<FinancialTransactionEntity> = listOf(
        FinancialTransactionEntity(
            id = 1L,
            sourceMessageId = 10L,
            threadId = 2L,
            bankName = "HDFC Bank",
            accountMask = "••1234",
            accountType = AccountType.CREDIT_CARD.name,
            amountPaise = 42_000L, // ₹420
            direction = "DEBIT",
            merchantOrCounterparty = "Swiggy",
            paymentChannel = "CARD",
            dedupKey = "TX1",
            spendCategory = "Food",
            timestamp = offsetMinutes(25),
        ),
        FinancialTransactionEntity(
            id = 2L,
            sourceMessageId = 11L,
            threadId = 2L,
            bankName = "HDFC Bank",
            accountMask = "••1234",
            accountType = AccountType.CREDIT_CARD.name,
            amountPaise = 125_000L, // ₹1,250
            direction = "DEBIT",
            merchantOrCounterparty = "Blinkit",
            paymentChannel = "CARD",
            dedupKey = "TX2",
            spendCategory = "Groceries",
            timestamp = offsetHours(4),
        ),
        FinancialTransactionEntity(
            id = 3L,
            sourceMessageId = 12L,
            threadId = 5L,
            bankName = "ICICI Bank",
            accountMask = "••9012",
            accountType = AccountType.SAVINGS.name,
            amountPaise = 8_500_000L, // ₹85,000
            direction = "CREDIT",
            merchantOrCounterparty = "Salary NEFT",
            paymentChannel = "NEFT",
            availableBalancePaise = 8_500_000L,
            dedupKey = "TX3",
            spendCategory = "Salary",
            timestamp = offsetDays(1, 14, 15),
        ),
        FinancialTransactionEntity(
            id = 4L,
            sourceMessageId = 13L,
            threadId = 2L,
            bankName = "HDFC Bank",
            accountMask = "••1234",
            accountType = AccountType.CREDIT_CARD.name,
            amountPaise = 64_000L, // ₹640
            direction = "DEBIT",
            merchantOrCounterparty = "BookMyShow",
            paymentChannel = "CARD",
            dedupKey = "TX4",
            spendCategory = "Entertainment",
            timestamp = offsetDays(2, 20, 10),
        ),
    )

    val accountLedgerUiState = AccountTransactionsUiState(
        isCrossAccountMode = false,
        accountInfo = sampleAccounts[0],
        allAccounts = sampleAccounts,
        isBalanceRevealed = true,
        requireFingerprintForBalances = true,
        totalDebitedPaise = 1_450_000L,
        totalCreditedPaise = 8_500_000L,
        transactionCount = sampleTransactions.size,
        monthlyGroups = listOf(
            MonthlyLedgerGroup(
                monthYearKey = 202612L,
                headerLabel = "December 2026",
                totalDebitedPaise = 231_000L,
                totalCreditedPaise = 8_500_000L,
                transactions = sampleTransactions,
            )
        ),
    )

    val accountLedgerMaskedUiState = accountLedgerUiState.copy(isBalanceRevealed = false)

    val creditCardWithLimitUiState = AccountTransactionsUiState(
        isCrossAccountMode = false,
        accountInfo = sampleAccounts[3],
        allAccounts = sampleAccounts,
        isBalanceRevealed = true,
        requireFingerprintForBalances = true,
        duration = LedgerDuration.THIS_MONTH,
        totalDebitedPaise = 1_845_000L,
        totalCreditedPaise = 0L,
        transactionCount = sampleTransactions.size,
        monthlyGroups = accountLedgerUiState.monthlyGroups,
        creditCardLimitSummary = CreditCardLimitSummary(
            effectiveTotalLimitPaise = 20_000_000L,
            latestAvailableLimitPaise = 16_540_000L,
            remainingLimitPaise = 16_540_000L,
            usedLimitPaise = 3_460_000L,
            utilizationFraction = 0.173f,
            utilizationPercent = 17,
        ),
        hasManualCreditLimit = true,
        activeStatementDueBill = ReminderEntity(
            id = 99L,
            reminderType = "BILL",
            title = "HDFC Credit Card",
            subtitle = "Due 02 Jan",
            dueDateText = "02 Jan",
            dueTimestamp = offsetDays(-4, 10, 0),
            amountPaise = 1_240_000L,
            status = "UPCOMING",
        ),
    )

    val creditCardNoLimitUiState = creditCardWithLimitUiState.copy(
        creditCardLimitSummary = CreditCardLimitSummary(
            effectiveTotalLimitPaise = null,
            latestAvailableLimitPaise = 16_540_000L,
            remainingLimitPaise = 16_540_000L,
            usedLimitPaise = null,
            utilizationFraction = null,
            utilizationPercent = null,
        ),
        hasManualCreditLimit = false,
    )

    val creditCardMaskedUiState = creditCardWithLimitUiState.copy(isBalanceRevealed = false)

    val remindersUiState = RemindersUiState(
        selectedTab = ReminderTab.UPCOMING,
        reminders = listOf(
            ReminderEntity(
                id = 1L,
                threadId = 4L,
                reminderType = "BILL",
                title = "MSEDCL Electricity Bill",
                subtitle = "Consumer ••4410 • Synced via Airtel & Amazon Pay",
                dueDateText = "04 Jan",
                dueTimestamp = offsetDays(-7, 10, 0),
                amountPaise = 245_000L, // ₹2,450
                billerCategory = "ELECTRICITY",
                actualBillerName = "MSEDCL Electricity Bill",
                status = "UPCOMING",
            ),
            ReminderEntity(
                id = 2L,
                threadId = 1L,
                reminderType = "BILL",
                title = "HDFC Credit Card (••1234)",
                subtitle = "Statement generated • Min due ₹725",
                dueDateText = "08 Jan",
                dueTimestamp = offsetDays(-11, 10, 0),
                amountPaise = 1_450_000L, // ₹14,500
                billerCategory = "CREDIT_CARD",
                actualBillerName = "HDFC Credit Card",
                accountIdentifier = "1234",
                status = "UPCOMING",
            ),
            ReminderEntity(
                id = 3L,
                threadId = 7L,
                reminderType = "TRAIN",
                title = "Deccan Queen (12123)",
                subtitle = "CSMT → Pune Jn • Coach C4, Seat 22",
                dueDateText = "02 Jan",
                dueTimestamp = offsetDays(-5, 17, 10),
                pnrOrTrackingCode = "8412903412",
                status = "UPCOMING",
            ),
            ReminderEntity(
                id = 4L,
                threadId = 6L,
                reminderType = "BILL",
                title = "Airtel Postpaid Bill",
                subtitle = "Paid on 26 Dec • Auto-reconciled from AD-AIRBIL-S",
                dueDateText = "26 Dec",
                dueTimestamp = offsetDays(2, 11, 20),
                amountPaise = 79_900L, // ₹799
                billerCategory = "POSTPAID_MOBILE",
                actualBillerName = "Airtel Postpaid",
                status = "PAID",
                isCompleted = true,
                paidAmount = 799.0,
            ),
        ),
    )

    val offersUiState = OffersUiState(
        selectedCategory = OfferCategoryTab.ALL,
        offers = listOf(
            OfferEntity(1L, 100L, 8L, "Swiggy", "FOOD", "Flat 50% off on dinner orders above ₹299", "SWIGGY50", offsetHours(5)),
            OfferEntity(2L, 101L, 11L, "Amazon", "SHOPPING", "Save ₹300 on electronics & accessories", "AMZ300", offsetDays(1, 12, 0)),
            OfferEntity(3L, 102L, 12L, "HDFC Bank", "BANKING", "10% instant cashback on HDFC Credit Card EMI", "HDFC10", offsetDays(2, 15, 0)),
            OfferEntity(4L, 103L, 13L, "MakeMyTrip", "TRAVEL", "Flat ₹1,200 off on domestic flights", "MMTFLY", offsetDays(3, 10, 0)),
        ),
    )

    val askAiLockedUiState = AskAiUiState(
        activeModelName = null,
        requireFingerprintForBalances = true,
        isBalanceRevealed = false,
        messages = listOf(
            AskAiChatMessage(id = 1L, isUser = true, text = "What is my HDFC Savings balance?", timestamp = offsetMinutes(3)),
            AskAiChatMessage(
                id = 2L,
                isUser = false,
                text = "Account balances are protected by your biometric lock.",
                timestamp = offsetMinutes(3),
                cards = listOf(AgentCardPayload.BiometricLockCard(pendingQuery = "What is my HDFC Savings balance?")),
            ),
        ),
    )

    val askAiSpendUiState = AskAiUiState(
        activeModelName = "Qwen3 1.7B",
        requireFingerprintForBalances = true,
        isBalanceRevealed = true,
        messages = listOf(
            AskAiChatMessage(id = 1L, isUser = true, text = "Show my December spend summary", timestamp = offsetMinutes(2)),
            AskAiChatMessage(
                id = 2L,
                isUser = false,
                text = "You spent ₹2,310 across 3 card transactions in December 2026.",
                timestamp = offsetMinutes(2),
                cards = listOf(
                    AgentCardPayload.SpendingBreakdownCard(
                        title = "December 2026 Spend",
                        rangeLabel = "Dec 2026",
                        grandTotalPaise = 231_000L,
                        groupBy = "MERCHANT",
                        rows = listOf(
                            BreakdownRowItem("Blinkit", 125_000L, 1),
                            BreakdownRowItem("BookMyShow", 64_000L, 1),
                            BreakdownRowItem("Swiggy", 42_000L, 1),
                        ),
                    ),
                    AgentCardPayload.TransactionsCard(
                        title = "Matched Transactions",
                        accountLabel = "All Accounts",
                        rangeLabel = "Dec 2026",
                        totalDebitPaise = 231_000L,
                        totalCreditPaise = 0L,
                        averagePaise = 77_000L,
                        count = 2,
                        transactions = listOf(
                            TxCardItem(1L, 10L, 2L, "Swiggy", 42_000L, "DEBIT", "HDFC Bank", "••1234", offsetMinutes(25), "CARD"),
                            TxCardItem(2L, 11L, 2L, "Blinkit", 125_000L, "DEBIT", "HDFC Bank", "••1234", offsetHours(4), "CARD"),
                        ),
                    ),
                ),
            ),
        ),
    )

    val askAiThinkingUiState = AskAiUiState(
        activeModelName = "Qwen3 1.7B",
        requireFingerprintForBalances = true,
        isBalanceRevealed = true,
        isGenerating = true,
        messages = listOf(
            AskAiChatMessage(id = 1L, isUser = true, text = "How much did I spend on food delivery this month?", timestamp = offsetMinutes(1)),
            AskAiChatMessage(id = 2L, isUser = false, text = "", timestamp = offsetMinutes(1), isStreaming = true),
        ),
    )

    val offlineModelsUiState = OfflineModelManagerUiState(
        activeEngineName = "Qwen3 1.7B (INT4)",
        activeSizeLabel = "932 MB",
        hardwareBackend = HardwareBackend.AUTO_GPU_TO_CPU,
        models = listOf(
            OfflineModelStatus(
                spec = OfflineModelSpec(
                    id = "qwen3-1.7b",
                    displayName = "Qwen3 1.7B (INT4)",
                    sizeLabel = "932 MB",
                    approxSizeBytes = 932_000_000L,
                    ramGuidance = "Best for 6–8 GB RAM",
                    capabilityNote = "Balanced multi-filter spends & bill queries",
                    fileName = "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
                    tier = OfflineModelTier.BALANCED,
                ),
                isInstalled = true,
                isRecommended = true,
                isActive = true,
                localPath = "/data/user/0/com.sandeshkosh.app/files/models/qwen3.litertlm",
                actualSizeBytes = 932_000_000L,
            ),
            OfflineModelStatus(
                spec = OfflineModelSpec(
                    id = "qwen3-0.6b",
                    displayName = "Qwen3 0.6B (INT4)",
                    sizeLabel = "328 MB",
                    approxSizeBytes = 328_000_000L,
                    ramGuidance = "Best for 4–6 GB RAM",
                    capabilityNote = "Lightweight & fast tool calling",
                    fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
                    tier = OfflineModelTier.LIGHTWEIGHT,
                ),
                isInstalled = false,
                isRecommended = false,
                isActive = false,
                localPath = null,
                actualSizeBytes = 0L,
            ),
        ),
    )

    val settingsUiState = SettingsUiState(
        themeMode = AppThemeMode.SYSTEM,
        appLanguage = AppLanguage.ENGLISH,
        fontSize = AppFontSize.DEFAULT,
        showOffersTab = true,
        swipeRightAction = SwipeAction.MARK_READ_UNREAD,
        swipeLeftAction = SwipeAction.DELETE,
        otpRetentionDays = 3,
        promoRetentionDays = 15,
        protectStarred = true,
        biometricFinanceLock = true,
        blockedCount = 2,
    )
}
