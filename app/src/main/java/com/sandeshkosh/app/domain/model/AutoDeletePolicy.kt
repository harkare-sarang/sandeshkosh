package com.sandeshkosh.app.domain.model

/**
 * Pure auto-delete eligibility predicate enforcing SandeshKosh's non-negotiable data safety rule:
 * starred/pinned messages are NEVER auto-deleted regardless of OTP or Promo retention settings.
 */
object AutoDeletePolicy {

    fun shouldAutoDeleteOtp(
        hasOtp: Boolean,
        isMessageStarred: Boolean,
        isThreadStarred: Boolean,
        messageTimestamp: Long,
        retentionDays: Int,
        nowMillis: Long,
    ): Boolean {
        if (!hasOtp || retentionDays <= 0) return false
        if (isMessageStarred || isThreadStarred) return false
        val cutoff = nowMillis - retentionDays * MILLIS_PER_DAY
        return messageTimestamp < cutoff
    }

    fun shouldAutoDeletePromo(
        category: SmsCategory,
        isMessageStarred: Boolean,
        isThreadStarred: Boolean,
        messageTimestamp: Long,
        retentionDays: Int,
        nowMillis: Long,
    ): Boolean {
        if (category != SmsCategory.PROMOTIONS || retentionDays <= 0) return false
        if (isMessageStarred || isThreadStarred) return false
        val cutoff = nowMillis - retentionDays * MILLIS_PER_DAY
        return messageTimestamp < cutoff
    }

    const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
}
