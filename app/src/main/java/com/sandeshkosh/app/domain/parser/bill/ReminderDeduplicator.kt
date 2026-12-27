package com.sandeshkosh.app.domain.parser.bill

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class ReminderStatus {
    UPCOMING,
    PAID,
    OVERDUE,
    DISMISSED,
}

data class BillReminderCandidate(
    val sourceSmsId: Long,
    val threadId: Long,
    val messageTimestampMillis: Long,
    val rawBody: String,
    val billerCategory: BillerCategory,
    val canonicalBillerCode: String,
    val actualBillerName: String,
    val accountIdentifier: String?,
    val amountDuePaise: Long?,
    val minimumDuePaise: Long?,
    val dueDateMillis: Long?,
    val dueDateText: String?,
    val isDirectBillerSource: Boolean,
    val gatewayName: String?,
)

data class BillReminderState(
    val id: Long = 0,
    val canonicalKey: String,
    val billerCategory: BillerCategory,
    val canonicalBillerCode: String,
    val actualBillerName: String,
    val subtitle: String,
    val accountIdentifier: String?,
    val amountDuePaise: Long?,
    val minimumDuePaise: Long?,
    val dueDateMillis: Long?,
    val dueDateText: String?,
    val primaryTimestampMillis: Long,
    val threadId: Long?,
    val status: ReminderStatus = ReminderStatus.UPCOMING,
    val sourceSmsIds: List<Long> = emptyList(),
    val viaAggregators: List<String> = emptyList(),
    val isDirectBillerSource: Boolean = false,
    val paidTimestampMillis: Long? = null,
    val paymentConfirmationSmsId: Long? = null,
)

/**
 * Stage 4 — Cross-gateway canonical deduplication, priority merge, and payment auto-reconciliation.
 */
object ReminderDeduplicator {

    private const val AMOUNT_TOLERANCE_PAISE = 100L // ₹1 rounding tolerance
    private const val EXACT_DUE_WINDOW_MS = 7L * 24 * 60 * 60 * 1000
    private const val CROSS_GATEWAY_DUE_WINDOW_MS = 5L * 24 * 60 * 60 * 1000
    private const val ARRIVAL_WINDOW_MS = 10L * 24 * 60 * 60 * 1000

    fun computeCanonicalKey(
        category: BillerCategory,
        billerCode: String,
        accountIdentifier: String?,
        amountDuePaise: Long?,
        dueDateMillis: Long?,
        referenceTimestampMillis: Long,
    ): String {
        val normAccount = accountIdentifier?.takeLast(4)?.ifBlank { null } ?: "NOACC"
        val normAmount = when {
            amountDuePaise == null -> "NA"
            else -> ((amountDuePaise + 50L) / 100L).toString()
        }
        val dateAnchor = dueDateMillis ?: referenceTimestampMillis
        val dateKey = if (dueDateMillis != null) {
            SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(dateAnchor))
        } else {
            "CYCLE:" + SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(Date(dateAnchor))
        }
        return "BILL|${category.name}|$billerCode|$normAccount|$normAmount|$dateKey"
    }

    fun findMatchingIndex(
        candidate: BillReminderCandidate,
        existingList: List<BillReminderState>,
    ): Int? {
        existingList.forEachIndexed { index, existing ->
            if (existing.status == ReminderStatus.PAID || existing.status == ReminderStatus.DISMISSED) {
                return@forEachIndexed
            }
            if (existing.billerCategory != candidate.billerCategory) return@forEachIndexed
            if (!areBillersCompatible(existing.canonicalBillerCode, candidate.canonicalBillerCode)) {
                return@forEachIndexed
            }

            val existingAccount = existing.accountIdentifier
            val candidateAccount = candidate.accountIdentifier

            if (!existingAccount.isNullOrBlank() && !candidateAccount.isNullOrBlank()) {
                if (accountsMatch(existingAccount, candidateAccount) &&
                    datesWithinWindow(existing, candidate, EXACT_DUE_WINDOW_MS) &&
                    amountsCompatible(existing.amountDuePaise, candidate.amountDuePaise)
                ) {
                    return index
                }
            } else {
                // Cross-gateway match when one aggregator omits consumer/mobile number
                val bothHaveAmount = existing.amountDuePaise != null && candidate.amountDuePaise != null
                if (bothHaveAmount &&
                    amountsCompatible(existing.amountDuePaise, candidate.amountDuePaise) &&
                    datesWithinWindow(existing, candidate, CROSS_GATEWAY_DUE_WINDOW_MS)
                ) {
                    return index
                }
            }
        }
        return null
    }

    fun mergeCandidate(
        existing: BillReminderState,
        candidate: BillReminderCandidate,
    ): BillReminderState {
        val candidateWinsTitle = when {
            candidate.isDirectBillerSource && !existing.isDirectBillerSource -> true
            candidate.isDirectBillerSource == existing.isDirectBillerSource ->
                !candidate.canonicalBillerCode.startsWith("GENERIC_") &&
                    existing.canonicalBillerCode.startsWith("GENERIC_")
            else -> false
        }

        val winningBillerName = if (candidateWinsTitle) candidate.actualBillerName else existing.actualBillerName
        val winningBillerCode = if (candidateWinsTitle) candidate.canonicalBillerCode else existing.canonicalBillerCode
        val winningAccount = existing.accountIdentifier ?: candidate.accountIdentifier
        val winningAmount = if (candidate.isDirectBillerSource && candidate.amountDuePaise != null) {
            candidate.amountDuePaise
        } else {
            existing.amountDuePaise ?: candidate.amountDuePaise
        }
        val winningMinDue = existing.minimumDuePaise ?: candidate.minimumDuePaise
        val winningDueMillis = existing.dueDateMillis ?: candidate.dueDateMillis
        val winningDueText = existing.dueDateText ?: candidate.dueDateText

        val mergedSmsIds = (existing.sourceSmsIds + candidate.sourceSmsId).distinct()
        val candidateSourceLabel = candidate.gatewayName
            ?: if (candidate.isDirectBillerSource) extractDirectSourceLabel(candidate.actualBillerName) else null
        val mergedAggregators = buildList {
            addAll(existing.viaAggregators)
            if (!candidateSourceLabel.isNullOrBlank() && candidateSourceLabel !in existing.viaAggregators) {
                add(candidateSourceLabel)
            }
        }

        return existing.copy(
            canonicalBillerCode = winningBillerCode,
            actualBillerName = winningBillerName,
            subtitle = if (candidateWinsTitle) candidate.rawBody.take(120) else existing.subtitle,
            accountIdentifier = winningAccount,
            amountDuePaise = winningAmount,
            minimumDuePaise = winningMinDue,
            dueDateMillis = winningDueMillis,
            dueDateText = winningDueText,
            threadId = if (candidate.isDirectBillerSource) candidate.threadId else (existing.threadId ?: candidate.threadId),
            sourceSmsIds = mergedSmsIds,
            viaAggregators = mergedAggregators,
            isDirectBillerSource = existing.isDirectBillerSource || candidate.isDirectBillerSource,
        )
    }

    fun findMatchForPayment(
        biller: ResolvedBiller?,
        amountPaise: Long?,
        accountIdentifier: String?,
        existingList: List<BillReminderState>,
    ): Int? {
        if (biller == null && amountPaise == null) return null
        existingList.forEachIndexed { index, existing ->
            if (existing.status == ReminderStatus.PAID || existing.status == ReminderStatus.DISMISSED) {
                return@forEachIndexed
            }
            if (biller != null) {
                if (existing.billerCategory != biller.category) return@forEachIndexed
                if (!areBillersCompatible(existing.canonicalBillerCode, biller.canonicalBillerCode)) {
                    return@forEachIndexed
                }
            }
            if (!existing.accountIdentifier.isNullOrBlank() && !accountIdentifier.isNullOrBlank()) {
                if (!accountsMatch(existing.accountIdentifier, accountIdentifier)) {
                    return@forEachIndexed
                }
            }
            if (existing.amountDuePaise != null && amountPaise != null) {
                if (abs(existing.amountDuePaise - amountPaise) > AMOUNT_TOLERANCE_PAISE) {
                    return@forEachIndexed
                }
            }
            return index
        }
        return null
    }

    fun fromNewCandidate(candidate: BillReminderCandidate): BillReminderState {
        val initialSources = buildList {
            candidate.gatewayName?.let { add(it) }
                ?: if (candidate.isDirectBillerSource) {
                    add(extractDirectSourceLabel(candidate.actualBillerName))
                } else Unit
        }
        return BillReminderState(
            canonicalKey = computeCanonicalKey(
                category = candidate.billerCategory,
                billerCode = candidate.canonicalBillerCode,
                accountIdentifier = candidate.accountIdentifier,
                amountDuePaise = candidate.amountDuePaise,
                dueDateMillis = candidate.dueDateMillis,
                referenceTimestampMillis = candidate.messageTimestampMillis,
            ),
            billerCategory = candidate.billerCategory,
            canonicalBillerCode = candidate.canonicalBillerCode,
            actualBillerName = candidate.actualBillerName,
            subtitle = candidate.rawBody.take(120),
            accountIdentifier = candidate.accountIdentifier,
            amountDuePaise = candidate.amountDuePaise,
            minimumDuePaise = candidate.minimumDuePaise,
            dueDateMillis = candidate.dueDateMillis,
            dueDateText = candidate.dueDateText ?: "Upcoming",
            primaryTimestampMillis = candidate.dueDateMillis ?: candidate.messageTimestampMillis,
            threadId = candidate.threadId,
            status = ReminderStatus.UPCOMING,
            sourceSmsIds = listOf(candidate.sourceSmsId),
            viaAggregators = initialSources,
            isDirectBillerSource = candidate.isDirectBillerSource,
        )
    }

    private fun extractDirectSourceLabel(billerTitle: String): String =
        billerTitle.substringBefore(" ").ifBlank { billerTitle }

    private fun areBillersCompatible(codeA: String, codeB: String): Boolean =
        codeA == codeB || codeA.startsWith("GENERIC_") || codeB.startsWith("GENERIC_")

    private fun accountsMatch(accA: String, accB: String): Boolean {
        val a = accA.trim()
        val b = accB.trim()
        if (a == b) return true
        return a.length >= 4 && b.length >= 4 && a.takeLast(4) == b.takeLast(4)
    }

    private fun amountsCompatible(amountA: Long?, amountB: Long?): Boolean {
        if (amountA == null || amountB == null) return true
        return abs(amountA - amountB) <= AMOUNT_TOLERANCE_PAISE
    }

    private fun datesWithinWindow(
        existing: BillReminderState,
        candidate: BillReminderCandidate,
        dueWindowMs: Long,
    ): Boolean {
        val d1 = existing.dueDateMillis
        val d2 = candidate.dueDateMillis
        if (d1 != null && d2 != null) {
            return abs(d1 - d2) <= dueWindowMs
        }
        return abs(existing.primaryTimestampMillis - candidate.messageTimestampMillis) <= ARRIVAL_WINDOW_MS
    }
}
