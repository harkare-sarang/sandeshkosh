package com.sandeshkosh.app.data.repository

import com.sandeshkosh.app.data.local.SandeshKoshDatabase
import com.sandeshkosh.app.data.local.dao.CreditCardLimitDao
import com.sandeshkosh.app.data.local.dao.FinancialTransactionDao
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.dao.SmsThreadDao
import com.sandeshkosh.app.data.local.entity.CreditCardLimitEntity
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.DiscoveredFinanceAccount
import com.sandeshkosh.app.domain.model.FinanceHeroSummary
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.FinanceSection
import com.sandeshkosh.app.domain.parser.FinanceParser
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountRepository @Inject constructor(
    private val database: SandeshKoshDatabase,
    private val transactionDao: FinancialTransactionDao,
    private val creditCardLimitDao: CreditCardLimitDao,
    private val reminderDao: ReminderDao,
    private val threadDao: SmsThreadDao,
    private val messageDao: SmsMessageDao,
    private val financeParser: FinanceParser,
    private val preferences: UserPreferencesDataStore,
) {
    fun observeAllTransactions(): Flow<List<FinancialTransactionEntity>> =
        transactionDao.observeAll()

    fun observeUpcomingReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observeUpcoming()

    fun observeManualCreditLimits(): Flow<Map<String, Long>> =
        creditCardLimitDao.observeAll().map { list ->
            list.associate { it.accountKey to it.manualTotalLimitPaise }
        }

    suspend fun setManualCreditLimit(accountKey: String, limitPaise: Long) {
        if (limitPaise <= 0L) {
            creditCardLimitDao.deleteForAccount(accountKey)
        } else {
            creditCardLimitDao.upsert(
                CreditCardLimitEntity(
                    accountKey = accountKey,
                    manualTotalLimitPaise = limitPaise,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun clearManualCreditLimit(accountKey: String) {
        creditCardLimitDao.deleteForAccount(accountKey)
    }

    fun observeDiscoveredSections(): Flow<Map<FinanceSection, List<DiscoveredFinanceAccount>>> =
        combine(
            transactionDao.observeAll(),
            preferences.hiddenFinanceAccounts,
            threadDao.observeThreads(category = null, unreadOnly = true, starredOnly = false),
            observeManualCreditLimits(),
        ) { allTx, hidden, unreadThreads, manualLimits ->
            val unreadIds = unreadThreads.mapTo(mutableSetOf()) { it.threadId }
            FinanceLedgerEngine.discoverAccounts(
                transactions = allTx,
                hiddenKeys = hidden,
                unreadThreadIds = unreadIds,
                manualLimitsByAccountKey = manualLimits,
            )
        }

    fun observeHeroSummary(): Flow<FinanceHeroSummary> =
        combine(
            transactionDao.observeAll(),
            observeDiscoveredSections(),
            reminderDao.observeUpcoming(),
        ) { allTx, sections, upcomingReminders ->
            FinanceLedgerEngine.computeHeroSummary(
                transactions = allTx,
                sections = sections,
                upcomingReminders = upcomingReminders,
            )
        }

    fun observeHiddenAccountCards(): Flow<List<DiscoveredFinanceAccount>> =
        combine(
            transactionDao.observeAll(),
            preferences.hiddenFinanceAccounts,
        ) { allTx, hidden ->
            if (hidden.isEmpty()) emptyList()
            else {
                val all = FinanceLedgerEngine.discoverAccounts(allTx, hiddenKeys = emptySet())
                all.values.flatten().filter { it.accountKey in hidden }
            }
        }

    suspend fun hideAccount(accountKey: String) {
        preferences.setAccountHidden(accountKey, true)
    }

    suspend fun unhideAccount(accountKey: String) {
        preferences.setAccountHidden(accountKey, false)
    }

    private val rescanMutex = Mutex()

    suspend fun ensureFinanceCacheUpToDate(): Boolean = rescanMutex.withLock {
        val currentVersion = preferences.financeEngineVersion.first()
        if (currentVersion >= CURRENT_FINANCE_ENGINE_VERSION) return false
        rescanFinancialSms()
        preferences.setFinanceEngineVersion(CURRENT_FINANCE_ENGINE_VERSION)
        true
    }

    suspend fun rescanFinancialSms(): Int = withContext(Dispatchers.IO) {
        val allActive = messageDao.getAllActiveOnce()
        val parsed = allActive.mapNotNull { msg ->
            financeParser.parse(msg.address, msg.body)?.let { tx ->
                FinancialTransactionEntity(
                    sourceMessageId = msg.id,
                    threadId = msg.threadId,
                    bankName = tx.bankName,
                    accountMask = tx.accountMask,
                    accountType = tx.accountType.name,
                    amountPaise = tx.amountPaise,
                    direction = tx.direction.name,
                    merchantOrCounterparty = tx.merchantOrCounterparty,
                    paymentChannel = tx.paymentChannel,
                    availableBalancePaise = tx.availableBalancePaise,
                    referenceId = tx.referenceId,
                    dedupKey = tx.dedupKey() ?: "MSG:${msg.id}",
                    spendCategory = tx.spendCategory,
                    timestamp = msg.timestamp,
                    isBillSettlement = tx.isBillSettlement,
                    isInternalTransfer = tx.isInternalTransfer,
                )
            }
        }
        val rebuilt = FinanceLedgerEngine.reconcileTransactions(parsed)
        database.withTransaction {
            transactionDao.deleteAll()
            if (rebuilt.isNotEmpty()) {
                transactionDao.insertIgnore(rebuilt)
            }
        }
        preferences.setFinanceEngineVersion(CURRENT_FINANCE_ENGINE_VERSION)
        rebuilt.size
    }

    companion object {
        const val CURRENT_FINANCE_ENGINE_VERSION = 3
    }
}
