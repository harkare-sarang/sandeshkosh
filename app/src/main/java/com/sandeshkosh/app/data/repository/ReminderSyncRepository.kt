package com.sandeshkosh.app.data.repository

import android.app.NotificationManager
import android.content.Context
import androidx.room.withTransaction
import com.sandeshkosh.app.data.local.SandeshKoshDatabase
import com.sandeshkosh.app.data.local.dao.CustomRuleDao
import com.sandeshkosh.app.data.local.dao.FinancialTransactionDao
import com.sandeshkosh.app.data.local.dao.OfferDao
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.dao.SmsThreadDao
import com.sandeshkosh.app.data.local.entity.CustomRuleEntity
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.parser.BillReconciliationEngine
import com.sandeshkosh.app.data.parser.SmsIntent
import com.sandeshkosh.app.data.parser.SmsIntentClassifier
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.FinanceLedgerEngine
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.domain.parser.ReminderParser
import com.sandeshkosh.app.domain.parser.bill.BillReminderPipeline
import com.sandeshkosh.app.domain.parser.bill.BillReminderState
import com.sandeshkosh.app.domain.parser.bill.BillerCategory
import com.sandeshkosh.app.domain.parser.bill.PipelineDecision
import com.sandeshkosh.app.domain.parser.bill.ReminderDeduplicator
import com.sandeshkosh.app.domain.parser.bill.ReminderStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderSyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SandeshKoshDatabase,
    private val threadDao: SmsThreadDao,
    private val messageDao: SmsMessageDao,
    private val financialTransactionDao: FinancialTransactionDao,
    private val reminderDao: ReminderDao,
    private val offerDao: OfferDao,
    private val customRuleDao: CustomRuleDao,
    private val financeParser: FinanceParser,
    private val reminderParser: ReminderParser,
    private val billReminderPipeline: BillReminderPipeline,
    private val preferences: UserPreferencesDataStore,
) {
    fun observeTransactions(): Flow<List<FinancialTransactionEntity>> =
        financialTransactionDao.observeAll()

    fun observeUpcomingReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observeUpcoming()

    fun observePastReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observePast()

    fun observeReminderCount(): Flow<Int> = reminderDao.observeCount()

    fun observeOffers(category: String?): Flow<List<OfferEntity>> =
        offerDao.observeOffers(category)

    suspend fun setReminderCompleted(id: Long, completed: Boolean) = withContext(Dispatchers.IO) {
        val status = if (completed) ReminderStatus.PAID.name else ReminderStatus.UPCOMING.name
        val paidTs = if (completed) System.currentTimeMillis() else null
        reminderDao.setCompletedWithStatus(id, completed, status, paidTs)
    }

    suspend fun addCustomReminder(
        title: String,
        subtitle: String,
        dueDateText: String,
        dueTimestamp: Long,
    ) = withContext(Dispatchers.IO) {
        reminderDao.insertSingle(
            ReminderEntity(
                sourceMessageId = null,
                threadId = null,
                reminderType = "CUSTOM",
                title = title.trim(),
                subtitle = subtitle.trim(),
                dueDateText = dueDateText.trim(),
                dueTimestamp = dueTimestamp,
            )
        )
    }

    suspend fun extractStructuredEntities(
        messagesWithIds: List<Triple<Long, String, SmsMessageEntity>>,
        customRules: List<CustomRuleEntity> = emptyList(),
    ) {
        val transactions = mutableListOf<FinancialTransactionEntity>()
        val offers = mutableListOf<OfferEntity>()

        for ((msgId, brandName, msg) in messagesWithIds) {
            financeParser.parse(msg.address, msg.body)?.let { tx ->
                transactions.add(
                    FinancialTransactionEntity(
                        sourceMessageId = msgId,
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
                        dedupKey = tx.dedupKey() ?: "MSG:$msgId",
                        spendCategory = tx.spendCategory,
                        timestamp = msg.timestamp,
                        isBillSettlement = tx.isBillSettlement,
                        isInternalTransfer = tx.isInternalTransfer,
                    )
                )
            }

            if (msg.category == SmsCategory.PROMOTIONS) {
                reminderParser.parseOffer(msg.address, brandName, msg.body)?.let { offer ->
                    offers.add(
                        OfferEntity(
                            sourceMessageId = msgId,
                            threadId = msg.threadId,
                            brand = offer.brand,
                            category = offer.category,
                            headline = offer.headline,
                            couponCode = offer.couponCode,
                            timestamp = msg.timestamp,
                        )
                    )
                }
            }
        }

        if (transactions.isNotEmpty()) financialTransactionDao.insertIgnore(transactions)
        if (offers.isNotEmpty()) offerDao.insertIgnore(offers)
        processRemindersForMessages(messagesWithIds, customRules)
    }

    suspend fun reindexAllRemindersFromInbox(): Int = withContext(Dispatchers.IO) {
        val allActive = messageDao.getAllActiveOnce()
            .filter { it.type == SmsMessageEntity.TYPE_INBOX }
            .sortedBy { it.timestamp }
        val rules = customRuleDao.getEnabledOnce()
        val threads = threadDao.getAllOnce().associateBy { it.threadId }
        val triples = allActive.map { msg ->
            Triple(msg.id, threads[msg.threadId]?.displayName ?: msg.address, msg)
        }
        val rebuiltTxns = FinanceLedgerEngine.reconcileTransactions(
            allActive.mapNotNull { msg ->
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
        )
        database.withTransaction {
            financialTransactionDao.deleteAll()
            if (rebuiltTxns.isNotEmpty()) {
                financialTransactionDao.insertIgnore(rebuiltTxns)
            }
            reminderDao.deleteAutoExtractedReminders()
            processRemindersForMessages(triples, rules)
        }
        preferences.setReminderEngineVersion(TelephonySmsRepository.CURRENT_REMINDER_ENGINE_VERSION)
        triples.size
    }

    private suspend fun processRemindersForMessages(
        messagesWithIds: List<Triple<Long, String, SmsMessageEntity>>,
        customRules: List<CustomRuleEntity>,
    ) {
        if (messagesWithIds.isEmpty()) return
        val openReminderEntities = reminderDao.getUpcomingBillRemindersOnce().toMutableList()
        val upcomingStates = openReminderEntities
            .map { it.toBillState() }
            .toMutableList()
        val sortedMessages = messagesWithIds.sortedBy { it.third.timestamp }

        for ((msgId, brandName, msg) in sortedMessages) {
            val intentResult = SmsIntentClassifier.classify(msg.address, msg.body)
            if (intentResult.intent == SmsIntent.PRE_DEBIT_REMINDER) {
                val billerName = intentResult.canonicalBiller ?: intentResult.senderInfo.canonicalName
                val dateLabel = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(msg.timestamp))
                val preDebitEntity = ReminderEntity(
                    sourceMessageId = msgId,
                    threadId = msg.threadId,
                    reminderType = "BILL",
                    title = "$billerName Auto-Debit",
                    subtitle = msg.body.take(140),
                    dueDateText = dateLabel,
                    dueTimestamp = msg.timestamp,
                    amountPaise = intentResult.amountPaise,
                    canonicalKey = "PRE_DEBIT:${billerName.uppercase()}:${msg.timestamp / (24L * 3600L * 1000L)}:${intentResult.amountPaise ?: 0L}",
                    actualBillerName = billerName,
                    accountIdentifier = intentResult.accountMask,
                    dueDateMillis = msg.timestamp,
                    status = "UPCOMING",
                    sourceSmsIds = msgId.toString(),
                )
                val insertedId = reminderDao.insertIgnoreSingle(preDebitEntity)
                if (insertedId > 0L) {
                    val saved = preDebitEntity.copy(id = insertedId)
                    openReminderEntities.add(saved)
                    upcomingStates.add(saved.toBillState())
                }
                continue
            }

            if (intentResult.intent == SmsIntent.BILL_PAYMENT_CONFIRMATION ||
                (intentResult.intent == SmsIntent.LEDGER_DEBIT && intentResult.isBillSettlement)
            ) {
                val outcome = BillReconciliationEngine.reconcile(
                    openReminders = openReminderEntities,
                    canonicalBiller = intentResult.canonicalBiller ?: intentResult.senderInfo.canonicalName,
                    incomingAmountPaise = intentResult.amountPaise,
                    accountMask = intentResult.accountMask,
                    paymentSmsId = msgId,
                    paymentTimestampMillis = msg.timestamp,
                )
                if (outcome != null) {
                    reminderDao.updateReminder(outcome.updatedReminder)
                    val idx = openReminderEntities.indexOfFirst { it.id == outcome.updatedReminder.id }
                    if (idx >= 0) {
                        if (outcome.updatedReminder.status == "PAID") {
                            openReminderEntities.removeAt(idx)
                            upcomingStates.removeAt(idx)
                            cancelReminderNotification(outcome.updatedReminder.id)
                        } else {
                            openReminderEntities[idx] = outcome.updatedReminder
                            upcomingStates[idx] = outcome.updatedReminder.toBillState()
                        }
                    }
                    continue
                }
            }

            when (val decision = billReminderPipeline.evaluate(
                smsId = msgId,
                threadId = msg.threadId,
                sender = msg.address,
                body = msg.body,
                messageTimestampMillis = msg.timestamp,
            )) {
                is PipelineDecision.CreateOrMergeBill -> {
                    val matchIdx = ReminderDeduplicator.findMatchingIndex(decision.candidate, upcomingStates)
                    if (matchIdx != null) {
                        val merged = ReminderDeduplicator.mergeCandidate(upcomingStates[matchIdx], decision.candidate)
                        upcomingStates[matchIdx] = merged
                        val entity = merged.toEntity()
                        openReminderEntities[matchIdx] = entity
                        reminderDao.updateReminder(entity)
                    } else {
                        val newState = ReminderDeduplicator.fromNewCandidate(decision.candidate)
                        val entityToInsert = newState.toEntity(primarySourceMsgId = msgId)
                        val insertedId = reminderDao.insertIgnoreSingle(entityToInsert)
                        if (insertedId > 0L) {
                            val savedState = newState.copy(id = insertedId)
                            upcomingStates.add(savedState)
                            openReminderEntities.add(entityToInsert.copy(id = insertedId))
                        }
                    }
                }

                is PipelineDecision.ReconcilePayment -> {
                    val outcome = BillReconciliationEngine.reconcile(
                        openReminders = openReminderEntities,
                        canonicalBiller = decision.biller?.actualBillerName ?: decision.biller?.canonicalBillerCode,
                        incomingAmountPaise = decision.amountPaise,
                        accountMask = decision.accountIdentifier,
                        paymentSmsId = decision.paymentSmsId,
                        paymentTimestampMillis = decision.paymentTimestampMillis,
                    )
                    if (outcome != null) {
                        reminderDao.updateReminder(outcome.updatedReminder)
                        val idx = openReminderEntities.indexOfFirst { it.id == outcome.updatedReminder.id }
                        if (idx >= 0) {
                            if (outcome.updatedReminder.status == "PAID") {
                                openReminderEntities.removeAt(idx)
                                upcomingStates.removeAt(idx)
                                cancelReminderNotification(outcome.updatedReminder.id)
                            } else {
                                openReminderEntities[idx] = outcome.updatedReminder
                                upcomingStates[idx] = outcome.updatedReminder.toBillState()
                            }
                        }
                    }
                }

                is PipelineDecision.DelegateTravelOrDelivery -> {
                    reminderParser.parseReminder(msg.address, msg.body, msg.detectedOtp, msg.timestamp)?.let { rem ->
                        if (rem.type != com.sandeshkosh.app.domain.parser.ReminderType.BILL) {
                            reminderDao.insertIgnoreSingle(
                                ReminderEntity(
                                    sourceMessageId = msgId,
                                    threadId = msg.threadId,
                                    reminderType = rem.type.name,
                                    title = rem.title,
                                    subtitle = rem.subtitle,
                                    dueDateText = rem.dueDateText,
                                    dueTimestamp = msg.timestamp,
                                    amountPaise = rem.amountPaise,
                                    pnrOrTrackingCode = rem.pnrOrTrackingCode,
                                    deliveryOtp = rem.deliveryOtp,
                                    canonicalKey = rem.dedupKey ?: "MSG:$msgId",
                                    sourceSmsIds = msgId.toString(),
                                )
                            )
                        }
                    }
                }

                is PipelineDecision.Ignored -> {
                    val matchedBillRule = matchCustomRule(msg.body, msg.address, customRules)
                        ?.takeIf { it.createBillReminder }
                    if (matchedBillRule != null) {
                        val dateLabel = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(msg.timestamp))
                        reminderDao.insertIgnoreSingle(
                            ReminderEntity(
                                sourceMessageId = msgId,
                                threadId = msg.threadId,
                                reminderType = "BILL",
                                title = "$brandName (${matchedBillRule.keyword})",
                                subtitle = msg.body.take(120),
                                dueDateText = dateLabel,
                                dueTimestamp = msg.timestamp,
                                canonicalKey = "CUSTOM_RULE:${matchedBillRule.id}:$msgId",
                                sourceSmsIds = msgId.toString(),
                            )
                        )
                    }
                }
            }
        }
    }

    private fun matchCustomRule(
        body: String,
        address: String,
        rules: List<CustomRuleEntity>,
    ): CustomRuleEntity? {
        if (rules.isEmpty()) return null
        return rules.firstOrNull { rule ->
            rule.isEnabled &&
                rule.keyword.isNotBlank() &&
                (body.contains(rule.keyword, ignoreCase = true) ||
                    address.contains(rule.keyword, ignoreCase = true))
        }
    }

    private fun cancelReminderNotification(reminderId: Long) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel((reminderId % Int.MAX_VALUE).toInt())
    }

    private fun ReminderEntity.toBillState(): BillReminderState {
        val cat = billerCategory?.let { raw ->
            runCatching { BillerCategory.valueOf(raw) }.getOrNull()
        } ?: BillerCategory.OTHER_BILL
        val st = runCatching { ReminderStatus.valueOf(status) }
            .getOrDefault(if (isCompleted) ReminderStatus.PAID else ReminderStatus.UPCOMING)
        return BillReminderState(
            id = id,
            canonicalKey = canonicalKey ?: "LEGACY:$id",
            billerCategory = cat,
            canonicalBillerCode = actualBillerName ?: title,
            actualBillerName = actualBillerName ?: title,
            subtitle = subtitle,
            accountIdentifier = accountIdentifier,
            amountDuePaise = amountPaise,
            minimumDuePaise = minimumDuePaise,
            dueDateMillis = dueDateMillis,
            dueDateText = dueDateText,
            primaryTimestampMillis = dueTimestamp,
            threadId = threadId,
            status = st,
            sourceSmsIds = sourceSmsIds.split(",").mapNotNull { it.toLongOrNull() }
                .ifEmpty { listOfNotNull(sourceMessageId) },
            viaAggregators = viaAggregators.split(",").map { it.trim() }.filter { it.isNotBlank() },
            isDirectBillerSource = isDirectBillerSource,
            paidTimestampMillis = paidTimestampMillis,
            paymentConfirmationSmsId = paymentConfirmationSmsId,
        )
    }

    private fun BillReminderState.toEntity(primarySourceMsgId: Long? = null): ReminderEntity = ReminderEntity(
        id = id,
        sourceMessageId = primarySourceMsgId ?: sourceSmsIds.firstOrNull(),
        threadId = threadId,
        reminderType = "BILL",
        title = actualBillerName,
        subtitle = subtitle,
        dueDateText = dueDateText,
        dueTimestamp = dueDateMillis ?: primaryTimestampMillis,
        amountPaise = amountDuePaise,
        isCompleted = status == ReminderStatus.PAID || status == ReminderStatus.DISMISSED,
        canonicalKey = canonicalKey,
        billerCategory = billerCategory.name,
        actualBillerName = actualBillerName,
        accountIdentifier = accountIdentifier,
        minimumDuePaise = minimumDuePaise,
        dueDateMillis = dueDateMillis,
        status = status.name,
        sourceSmsIds = sourceSmsIds.joinToString(","),
        viaAggregators = viaAggregators.joinToString(", "),
        isDirectBillerSource = isDirectBillerSource,
        paidTimestampMillis = paidTimestampMillis,
        paymentConfirmationSmsId = paymentConfirmationSmsId,
    )
}
