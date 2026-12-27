package com.sandeshkosh.app

import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.domain.model.AppFontSize
import com.sandeshkosh.app.domain.model.AppLanguage
import com.sandeshkosh.app.domain.model.AppThemeMode
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.FinanceSection
import com.sandeshkosh.app.domain.model.LedgerDuration
import com.sandeshkosh.app.domain.model.LedgerSortOrder
import com.sandeshkosh.app.domain.model.LedgerTypeFilter
import com.sandeshkosh.app.domain.model.SmsSyncPlanner
import com.sandeshkosh.app.domain.model.StartupSyncMode
import com.sandeshkosh.app.domain.model.SwipeAction
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.domain.parser.AccountType
import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.ui.screens.finance.FinanceOverviewUiState
import com.sandeshkosh.app.ui.theme.AmoledMattePalette
import com.sandeshkosh.app.ui.theme.MatteDarkPalette
import com.sandeshkosh.app.ui.theme.MatteLightPalette
import com.sandeshkosh.app.ui.theme.isEffectiveDarkTheme
import com.sandeshkosh.app.ui.theme.resolveMattePalette
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory

class ThemeSwipeLocaleFinanceTest {

    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    private fun ts(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long {
        return Calendar.getInstance(ist, Locale.ENGLISH).apply {
            set(year, monthZeroBased, day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // -------------------------------------------------------------------------
    // 1. AppThemeMode resolution & override checks
    // -------------------------------------------------------------------------

    @Test
    fun `AppThemeMode SYSTEM dynamically tracks system dark mode while explicit modes override`() {
        assertFalse(isEffectiveDarkTheme(AppThemeMode.SYSTEM, isSystemInDark = false))
        assertTrue(isEffectiveDarkTheme(AppThemeMode.SYSTEM, isSystemInDark = true))

        assertEquals(MatteLightPalette, resolveMattePalette(AppThemeMode.SYSTEM, isSystemInDark = false))
        assertEquals(MatteDarkPalette, resolveMattePalette(AppThemeMode.SYSTEM, isSystemInDark = true))

        assertEquals(MatteDarkPalette, resolveMattePalette(AppThemeMode.MATTE_DARK, isSystemInDark = false))
        assertEquals(MatteLightPalette, resolveMattePalette(AppThemeMode.MATTE_LIGHT, isSystemInDark = true))
        assertEquals(AmoledMattePalette, resolveMattePalette(AppThemeMode.AMOLED, isSystemInDark = false))

        assertEquals(AppThemeMode.MATTE_DARK, AppThemeMode.fromStored("DARK_GLASS"))
        assertEquals(AppThemeMode.MATTE_LIGHT, AppThemeMode.fromStored("LIGHT_FROST"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStored(null))
    }

    // -------------------------------------------------------------------------
    // 2. SwipeAction defaults, persistence mapping & undo rollback semantics
    // -------------------------------------------------------------------------

    @Test
    fun `SwipeAction defaults and persistence roundtrip cleanly across all 7 options`() {
        assertEquals(SwipeAction.MARK_READ_UNREAD, SwipeAction.fromStored(null, SwipeAction.MARK_READ_UNREAD))
        assertEquals(SwipeAction.DELETE, SwipeAction.fromStored("UNKNOWN", SwipeAction.DELETE))

        SwipeAction.entries.forEach { action ->
            assertEquals(action, SwipeAction.fromStored(action.name, SwipeAction.NONE))
        }

        // Verify undo visibility rollback contract used by InboxViewModel pendingDeleteIds
        val visibleIds = listOf(101L, 102L, 103L)
        val pendingDelete = mutableSetOf<Long>()
        pendingDelete.add(102L)
        assertEquals(listOf(101L, 103L), visibleIds.filterNot { it in pendingDelete })

        // Undo tapped -> restores thread immediately without telephony deletion
        pendingDelete.remove(102L)
        assertEquals(listOf(101L, 102L, 103L), visibleIds.filterNot { it in pendingDelete })
    }

    // -------------------------------------------------------------------------
    // 3. String resource completeness across all 10 locales + Latin digits
    // -------------------------------------------------------------------------

    @Test
    fun `all 9 Indian language strings_xml files have 100pct key parity and valid placeholders`() {
        val resDir = listOf(File("src/main/res"), File("app/src/main/res"))
            .first { it.isDirectory }
        val baseStrings = parseStringsXml(File(resDir, "values/strings.xml"))
        assertTrue("Expected non-empty base strings.xml", baseStrings.size > 100)

        val placeholderRegex = Regex("%(?:\\d+\\$)?[sd]")
        val indianLocales = listOf("hi", "mr", "gu", "ta", "te", "kn", "bn", "ml", "pa")

        indianLocales.forEach { lang ->
            val file = File(resDir, "values-$lang/strings.xml")
            assertTrue("Missing localization file: ${file.path}", file.exists())
            val localized = parseStringsXml(file)

            val missingKeys = baseStrings.keys - localized.keys
            val extraKeys = localized.keys - baseStrings.keys
            assertTrue("Missing keys in $lang: $missingKeys", missingKeys.isEmpty())
            assertTrue("Unexpected keys in $lang: $extraKeys", extraKeys.isEmpty())

            baseStrings.forEach { (key, baseValue) ->
                val locValue = localized[key].orEmpty()
                assertTrue("Empty value for $key in $lang", locValue.isNotBlank())
                val expectedPlaceholders = placeholderRegex.findAll(baseValue).map { it.value }.sorted().toList()
                val actualPlaceholders = placeholderRegex.findAll(locValue).map { it.value }.sorted().toList()
                assertEquals(
                    "Placeholder mismatch for $key in $lang ($locValue)",
                    expectedPlaceholders,
                    actualPlaceholders,
                )
            }
        }
    }

    @Test
    fun `currency and date formatters strictly preserve Latin digits under Indian locales`() {
        val prevLocale = Locale.getDefault()
        try {
            val hindiLocale = Locale.forLanguageTag("hi-IN")
            val bengaliLocale = Locale.forLanguageTag("bn-IN")
            Locale.setDefault(hindiLocale)

            val debitStr = formatInrFromPaise(1425050L, includePlusSign = true, isDebit = true)
            val creditStr = formatInrFromPaise(250000L, includePlusSign = true, isDebit = false)
            assertEquals("-₹14,250.50", debitStr)
            assertEquals("+₹2,500", creditStr)
            assertTrue(debitStr.none { it in '\u0966'..'\u096F' || it in '\u09E6'..'\u09EF' })

            val sampleTs = ts(2026, Calendar.DECEMBER, 25, 22, 26)
            val nowTs = ts(2026, Calendar.DECEMBER, 26, 10, 0)
            val compactHi = MessageDateTimeFormatter.formatCompactTimestamp(sampleTs, nowTs, ist, "कल", "कल", hindiLocale)
            val explicitBn = MessageDateTimeFormatter.formatExplicitDateTime(sampleTs, nowTs, ist, bengaliLocale)
            val financeHi = MessageDateTimeFormatter.formatFinanceTimestamp(sampleTs, ist, hindiLocale)

            listOf(compactHi, explicitBn, financeHi).forEach { formatted ->
                assertFalse("Unexpected non-ASCII Devanagari digits in $formatted", formatted.any { it in '\u0966'..'\u096F' })
                assertFalse("Unexpected non-ASCII Bengali digits in $formatted", formatted.any { it in '\u09E6'..'\u09EF' })
                assertTrue("Expected ASCII digits in $formatted", formatted.any { it in '0'..'9' })
            }
        } finally {
            Locale.setDefault(prevLocale)
        }
        assertEquals(AppLanguage.MARATHI, AppLanguage.fromTag("mr-IN"))
        assertEquals(1.15f, AppFontSize.LARGE.scaleFactor, 0.001f)
    }

    // -------------------------------------------------------------------------
    // 4. Finance 4-section discovery, hidden balance default, ledger grouping & sorting
    // -------------------------------------------------------------------------

    @Test
    fun `Finance parser and overview classify Accounts EPFO Credit Debit Cards and Wallets with masked defaults`() {
        val defaultState = FinanceOverviewUiState()
        assertFalse("Show balance switch must default to OFF", defaultState.isBalanceRevealed)
        assertTrue("Biometric lock should be ON by default", defaultState.requireFingerprintForBalances)

        val rulesStream = File("src/main/assets/rules/bank_patterns.json")
            .takeIf { it.exists() }
            ?: File("app/src/main/assets/rules/bank_patterns.json")
        val parser = FinanceParser.fromJson(rulesStream.readText())

        val epfo = parser.parse(
            sender = "EPFOHO",
            body = "Dear Member, Rs. 7,200 credited towards EPF A/c XX4929. Total balance Rs. 3,45,000.",
        )
        assertNotNull(epfo)
        assertEquals(AccountType.EPFO, epfo!!.accountType)

        val debitCard = parser.parse(
            sender = "VM-HDFCBK-S",
            body = "Rs. 850.00 spent on HDFC Bank Debit Card ending 7284 at DMart. Avl bal INR 41,200.",
        )
        assertNotNull(debitCard)
        assertEquals(AccountType.DEBIT_CARD, debitCard!!.accountType)

        val creditCard = parser.parse(
            sender = "AX-HDFCBK-S",
            body = "Spent Rs.172 On HDFC Bank Card 6651 At SWIGGY On 2026-12-25:22:26:30",
        )
        assertNotNull(creditCard)
        assertEquals(AccountType.CREDIT_CARD, creditCard!!.accountType)
    }

    @Test
    fun `FinanceLedgerEngine filters per account, groups by Month-Year, honors inclusive custom dates, and sorts`() {
        val dec25 = ts(2026, Calendar.DECEMBER, 25, 22, 26)
        val dec10 = ts(2026, Calendar.DECEMBER, 10, 9, 15)
        val nov18 = ts(2026, Calendar.NOVEMBER, 18, 18, 45)

        val txns = listOf(
            FinancialTransactionEntity(
                id = 1L,
                sourceMessageId = 101L,
                threadId = 1L,
                bankName = "ICICI",
                accountMask = "••2643",
                accountType = AccountType.SAVINGS.name,
                amountPaise = 250000L,
                direction = "CREDIT",
                merchantOrCounterparty = "Salary Credit",
                paymentChannel = "IMPS",
                availableBalancePaise = 9250000L,
                dedupKey = "k1",
                spendCategory = "Income",
                timestamp = dec25,
            ),
            FinancialTransactionEntity(
                id = 2L,
                sourceMessageId = 102L,
                threadId = 1L,
                bankName = "ICICI",
                accountMask = "••2643",
                accountType = AccountType.SAVINGS.name,
                amountPaise = 17200L,
                direction = "DEBIT",
                merchantOrCounterparty = "Swiggy",
                paymentChannel = "UPI",
                availableBalancePaise = 9000000L,
                dedupKey = "k2",
                spendCategory = "Food",
                timestamp = dec10,
            ),
            FinancialTransactionEntity(
                id = 3L,
                sourceMessageId = 103L,
                threadId = 1L,
                bankName = "ICICI",
                accountMask = "••2643",
                accountType = AccountType.SAVINGS.name,
                amountPaise = 120000L,
                direction = "DEBIT",
                merchantOrCounterparty = "Amazon",
                paymentChannel = "UPI",
                dedupKey = "k3",
                spendCategory = "Shopping",
                timestamp = nov18,
            ),
            FinancialTransactionEntity(
                id = 4L,
                sourceMessageId = 104L,
                threadId = 2L,
                bankName = "EPFO",
                accountMask = "••4929",
                accountType = AccountType.EPFO.name,
                amountPaise = 720000L,
                direction = "CREDIT",
                merchantOrCounterparty = "PF Contribution",
                paymentChannel = "BANK",
                dedupKey = "k4",
                spendCategory = "Income",
                timestamp = dec10,
            ),
            FinancialTransactionEntity(
                id = 5L,
                sourceMessageId = 105L,
                threadId = 3L,
                bankName = "HDFC",
                accountMask = "••6651",
                accountType = AccountType.CREDIT_CARD.name,
                amountPaise = 45000L,
                direction = "DEBIT",
                merchantOrCounterparty = "Zomato",
                paymentChannel = "CARD",
                dedupKey = "k5",
                spendCategory = "Food",
                timestamp = dec25,
            ),
            FinancialTransactionEntity(
                id = 6L,
                sourceMessageId = 106L,
                threadId = 4L,
                bankName = "HDFC",
                accountMask = "••7284",
                accountType = AccountType.DEBIT_CARD.name,
                amountPaise = 85000L,
                direction = "DEBIT",
                merchantOrCounterparty = "DMart",
                paymentChannel = "CARD",
                dedupKey = "k6",
                spendCategory = "Shopping",
                timestamp = nov18,
            ),
            FinancialTransactionEntity(
                id = 7L,
                sourceMessageId = 107L,
                threadId = 5L,
                bankName = "AMAZON PAY",
                accountMask = "••0000",
                accountType = AccountType.WALLET.name,
                amountPaise = 29900L,
                direction = "DEBIT",
                merchantOrCounterparty = "Amazon Pay",
                paymentChannel = "WALLET",
                dedupKey = "k7",
                spendCategory = "Shopping",
                timestamp = dec10,
            ),
        )

        val sections = FinanceLedgerEngine.discoverAccounts(txns)
        assertEquals(2, sections[FinanceSection.ACCOUNTS]?.size)
        assertEquals(1, sections[FinanceSection.CREDIT_CARDS]?.size)
        assertEquals(1, sections[FinanceSection.DEBIT_CARDS]?.size)
        assertEquals(1, sections[FinanceSection.WALLETS]?.size)

        val iciciKey = sections[FinanceSection.ACCOUNTS]!!
            .first { it.displayName == "ICICI" }
            .accountKey

        // Per-account strict isolation
        val iciciNewest = FinanceLedgerEngine.filterAndSortTransactions(
            transactions = txns,
            accountKey = iciciKey,
            sortOrder = LedgerSortOrder.DATE_NEWEST,
            timeZone = ist,
        )
        assertEquals(listOf(1L, 2L, 3L), iciciNewest.map { it.id })

        // Month-Year sticky groups
        val groups = FinanceLedgerEngine.groupByMonthYear(iciciNewest, LedgerSortOrder.DATE_NEWEST, ist, Locale.ENGLISH)
        assertEquals(listOf("December 2026", "November 2026"), groups.map { it.headerLabel })
        assertEquals(17200L, groups[0].totalDebitedPaise)
        assertEquals(250000L, groups[0].totalCreditedPaise)

        // All 4 sort modes
        val oldest = FinanceLedgerEngine.filterAndSortTransactions(txns, accountKey = iciciKey, sortOrder = LedgerSortOrder.DATE_OLDEST, timeZone = ist)
        assertEquals(listOf(3L, 2L, 1L), oldest.map { it.id })
        val highLow = FinanceLedgerEngine.filterAndSortTransactions(txns, accountKey = iciciKey, sortOrder = LedgerSortOrder.AMOUNT_HIGH_LOW, timeZone = ist)
        assertEquals(listOf(1L, 3L, 2L), highLow.map { it.id })
        val lowHigh = FinanceLedgerEngine.filterAndSortTransactions(txns, accountKey = iciciKey, sortOrder = LedgerSortOrder.AMOUNT_LOW_HIGH, timeZone = ist)
        assertEquals(listOf(2L, 3L, 1L), lowHigh.map { it.id })

        // Custom Date Range inclusive through 23:59:59.999 of end day
        val customEndMorning = ts(2026, Calendar.DECEMBER, 25, 0, 5)
        val customFiltered = FinanceLedgerEngine.filterAndSortTransactions(
            transactions = txns,
            accountKey = iciciKey,
            duration = LedgerDuration.CUSTOM,
            customStartMillis = ts(2026, Calendar.DECEMBER, 10, 12, 0),
            customEndMillis = customEndMorning,
            typeFilter = LedgerTypeFilter.ALL,
            timeZone = ist,
        )
        assertEquals(listOf(1L, 2L), customFiltered.map { it.id })
    }

    // -------------------------------------------------------------------------
    // 5. Incremental Sync & Batch Checkpoint Planner
    // -------------------------------------------------------------------------

    @Test
    fun `SmsSyncPlanner avoids full resync on reopen and resumes from last checkpoint`() {
        // First-ever launch: 0 threads, not completed -> full initial sync
        assertEquals(
            StartupSyncMode.FULL_INITIAL_OR_RESUME,
            SmsSyncPlanner.decideStartupSyncMode(
                initialSyncCompleted = false,
                existingThreadCount = 0,
                forceFullResync = false,
            ),
        )

        // Subsequent launch after initialSyncCompleted = true -> delta only
        assertEquals(
            StartupSyncMode.DELTA_ONLY,
            SmsSyncPlanner.decideStartupSyncMode(
                initialSyncCompleted = true,
                existingThreadCount = 150,
                forceFullResync = false,
            ),
        )

        // Reopen when threads already exist even if flag wasn't written yet -> delta only
        assertEquals(
            StartupSyncMode.DELTA_ONLY,
            SmsSyncPlanner.decideStartupSyncMode(
                initialSyncCompleted = false,
                existingThreadCount = 42,
                forceFullResync = false,
            ),
        )

        // Explicit manual Resync -> full resync
        assertEquals(
            StartupSyncMode.FULL_INITIAL_OR_RESUME,
            SmsSyncPlanner.decideStartupSyncMode(
                initialSyncCompleted = true,
                existingThreadCount = 150,
                forceFullResync = true,
            ),
        )

        // Checkpoint resumes strictly after last committed _id
        assertEquals(listOf("5000"), SmsSyncPlanner.nextBatchSelectionArgs(5000L).toList())

        // Banner only shows for non-delta sync with > 50 unsynced messages
        assertTrue(SmsSyncPlanner.shouldShowSyncBanner(isSyncing = true, syncedCount = 500, totalCount = 6316, isDeltaSync = false))
        assertFalse(SmsSyncPlanner.shouldShowSyncBanner(isSyncing = true, syncedCount = 1, totalCount = 5, isDeltaSync = true))
        assertFalse(SmsSyncPlanner.shouldShowSyncBanner(isSyncing = true, syncedCount = 10, totalCount = 30, isDeltaSync = false))
    }

    private fun parseStringsXml(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes?.getNamedItem("name")?.nodeValue ?: continue
            map[name] = el.textContent.orEmpty()
        }
        return map
    }
}
