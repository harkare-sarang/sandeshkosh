package com.sandeshkosh.app.data.parser

import com.sandeshkosh.app.data.local.entity.ReminderEntity
import kotlin.math.abs
import kotlin.math.roundToLong

data class ReconciliationOutcome(
    val updatedReminder: ReminderEntity,
    val shouldCancelScheduledNotification: Boolean,
)

/**
 * Matches incoming `BILL_PAYMENT_CONFIRMATION` (and bill-paying `LEDGER_DEBIT`) SMS
 * against open `UPCOMING`, `OVERDUE`, and `PARTIALLY_PAID` reminders.
 */
object BillReconciliationEngine {

    private const val THIRTY_FIVE_DAYS_MILLIS = 35L * 24L * 60L * 60L * 1000L
    private const val TWENTY_FOUR_HOURS_MILLIS = 24L * 60L * 60L * 1000L
    private const val AMOUNT_ABS_TOLERANCE_PAISE = 1000L // Rs. 10

    fun reconcile(
        openReminders: List<ReminderEntity>,
        canonicalBiller: String?,
        incomingAmountPaise: Long?,
        accountMask: String?,
        paymentSmsId: Long,
        paymentTimestampMillis: Long,
    ): ReconciliationOutcome? {
        if (openReminders.isEmpty()) return null
        val normalizedBiller = canonicalBiller?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: return null

        val candidate = findBestMatch(
            openReminders = openReminders,
            normalizedBiller = normalizedBiller,
            incomingAmountPaise = incomingAmountPaise,
            accountMask = accountMask,
            paymentTimestampMillis = paymentTimestampMillis,
        ) ?: return null

        val totalDuePaise = candidate.amountPaise ?: 0L
        val existingPaidPaise = (candidate.paidAmount * 100.0).roundToLong()
        val incomingPaise = incomingAmountPaise ?: totalDuePaise

        // Anti-double-apply: if bank debit + biller confirmation arrive within 24h for the same amount
        // (or the bill is already covered), attach the confirmation SMS ID without adding paidAmount twice.
        val previousPaidAt = candidate.paidAt ?: candidate.paidTimestampMillis
        val alreadyCovered = totalDuePaise > 0L && existingPaidPaise >= (totalDuePaise * 0.98).roundToLong()
        if (previousPaidAt != null &&
            abs(previousPaidAt - paymentTimestampMillis) <= TWENTY_FOUR_HOURS_MILLIS &&
            existingPaidPaise > 0L &&
            (alreadyCovered || amountsClose(existingPaidPaise, incomingPaise))
        ) {
            val updated = candidate.copy(
                status = if (alreadyCovered) "PAID" else candidate.status,
                isCompleted = alreadyCovered || candidate.isCompleted,
                paymentConfirmationSmsId = paymentSmsId,
            )
            return ReconciliationOutcome(
                updatedReminder = updated,
                shouldCancelScheduledNotification = updated.status == "PAID",
            )
        }

        val newPaidPaise = existingPaidPaise + incomingPaise
        val newPaidAmountRupees = newPaidPaise / 100.0

        val isFullyPaid = if (totalDuePaise <= 0L) {
            true
        } else {
            newPaidPaise >= (totalDuePaise * 0.98).roundToLong()
        }

        val updated = if (isFullyPaid) {
            candidate.copy(
                status = "PAID",
                isCompleted = true,
                paidAmount = newPaidAmountRupees,
                paidAt = paymentTimestampMillis,
                paidTimestampMillis = paymentTimestampMillis,
                paymentConfirmationSmsId = paymentSmsId,
            )
        } else {
            candidate.copy(
                status = "PARTIALLY_PAID",
                isCompleted = false,
                paidAmount = newPaidAmountRupees,
                paidAt = paymentTimestampMillis,
                paidTimestampMillis = paymentTimestampMillis,
                paymentConfirmationSmsId = paymentSmsId,
            )
        }

        return ReconciliationOutcome(
            updatedReminder = updated,
            shouldCancelScheduledNotification = isFullyPaid,
        )
    }

    private fun findBestMatch(
        openReminders: List<ReminderEntity>,
        normalizedBiller: String,
        incomingAmountPaise: Long?,
        accountMask: String?,
        paymentTimestampMillis: Long,
    ): ReminderEntity? {
        val eligible = openReminders.filter { reminder ->
            reminder.status in setOf("UPCOMING", "OVERDUE", "PARTIALLY_PAID") &&
                billerMatches(reminder, normalizedBiller)
        }
        if (eligible.isEmpty()) return null

        // Priority 1: Same canonical biller + matching account/consumer/card mask
        if (!accountMask.isNullOrBlank()) {
            val maskMatch = eligible.firstOrNull { reminder ->
                reminder.accountIdentifier?.takeLast(4) == accountMask.takeLast(4)
            }
            if (maskMatch != null) return maskMatch
        }

        // Priority 2: Same canonical biller within +-35 days of due date & amount within +-2% (or +-Rs.10)
        return eligible.firstOrNull { reminder ->
            val refDueTs = reminder.dueDateMillis ?: reminder.dueTimestamp
            val withinDateWindow = abs(refDueTs - paymentTimestampMillis) <= THIRTY_FIVE_DAYS_MILLIS
            if (!withinDateWindow) return@firstOrNull false

            val remainingDuePaise = ((reminder.amountPaise ?: 0L) - (reminder.paidAmount * 100.0).roundToLong())
                .coerceAtLeast(0L)
            if (incomingAmountPaise == null || remainingDuePaise <= 0L) {
                true
            } else {
                amountsClose(remainingDuePaise, incomingAmountPaise) ||
                    (incomingAmountPaise < remainingDuePaise && !accountMask.isNullOrBlank() &&
                        reminder.accountIdentifier?.takeLast(4) == accountMask.takeLast(4))
            }
        }
    }

    private fun billerMatches(reminder: ReminderEntity, normalizedBiller: String): Boolean {
        val title = reminder.title.lowercase()
        val actual = reminder.actualBillerName?.lowercase().orEmpty()
        val canonical = reminder.canonicalKey?.lowercase().orEmpty()
        return actual.contains(normalizedBiller) ||
            title.contains(normalizedBiller) ||
            canonical.contains(normalizedBiller) ||
            normalizedBiller.contains(actual.takeIf { it.isNotBlank() } ?: "___")
    }

    private fun amountsClose(aPaise: Long, bPaise: Long): Boolean {
        val diff = abs(aPaise - bPaise)
        val pctTolerance = (maxOf(aPaise, bPaise) * 0.02).roundToLong()
        return diff <= maxOf(AMOUNT_ABS_TOLERANCE_PAISE, pctTolerance)
    }
}
