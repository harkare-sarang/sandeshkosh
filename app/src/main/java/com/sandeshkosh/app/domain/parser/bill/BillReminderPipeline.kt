package com.sandeshkosh.app.domain.parser.bill

sealed interface PipelineDecision {
    data object Ignored : PipelineDecision

    data class CreateOrMergeBill(
        val candidate: BillReminderCandidate,
    ) : PipelineDecision

    data class ReconcilePayment(
        val biller: ResolvedBiller?,
        val amountPaise: Long?,
        val accountIdentifier: String?,
        val paymentSmsId: Long,
        val paymentTimestampMillis: Long,
    ) : PipelineDecision

    data object DelegateTravelOrDelivery : PipelineDecision
}

/**
 * Orchestrates Stages 1 -> 2 -> 3 for incoming and historical bill SMS.
 */
class BillReminderPipeline(
    private val billerResolver: BillerResolver,
) {
    fun evaluate(
        smsId: Long,
        threadId: Long,
        sender: String,
        body: String,
        messageTimestampMillis: Long,
    ): PipelineDecision {
        return when (SmsIntentClassifier.classify(body)) {
            SmsBillIntent.REFUND_OR_REVERSAL,
            SmsBillIntent.PROMO_OR_EMI_OFFER,
            SmsBillIntent.NONE -> PipelineDecision.Ignored

            SmsBillIntent.TRAVEL_OR_DELIVERY -> PipelineDecision.DelegateTravelOrDelivery

            SmsBillIntent.PAYMENT_COMPLETED -> {
                val fields = BillFieldExtractor.extract(body, messageTimestampMillis)
                val biller = billerResolver.resolve(sender, body, fields.accountIdentifier)
                PipelineDecision.ReconcilePayment(
                    biller = biller,
                    amountPaise = fields.amountDuePaise,
                    accountIdentifier = fields.accountIdentifier,
                    paymentSmsId = smsId,
                    paymentTimestampMillis = messageTimestampMillis,
                )
            }

            SmsBillIntent.BILL_DUE -> {
                val fields = BillFieldExtractor.extract(body, messageTimestampMillis)
                val biller = billerResolver.resolve(sender, body, fields.accountIdentifier)
                    ?: return PipelineDecision.Ignored

                // Stage 3 confidence gate: require at least amountDue or dueDate
                if (fields.amountDuePaise == null && fields.dueDateMillis == null) {
                    return PipelineDecision.Ignored
                }

                PipelineDecision.CreateOrMergeBill(
                    BillReminderCandidate(
                        sourceSmsId = smsId,
                        threadId = threadId,
                        messageTimestampMillis = messageTimestampMillis,
                        rawBody = body,
                        billerCategory = biller.category,
                        canonicalBillerCode = biller.canonicalBillerCode,
                        actualBillerName = biller.actualBillerName,
                        accountIdentifier = fields.accountIdentifier,
                        amountDuePaise = fields.amountDuePaise,
                        minimumDuePaise = fields.minimumDuePaise,
                        dueDateMillis = fields.dueDateMillis,
                        dueDateText = fields.dueDateText,
                        isDirectBillerSource = biller.isDirectBillerSource,
                        gatewayName = biller.gatewayName,
                    )
                )
            }
        }
    }
}
