package com.sandeshkosh.app.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AutoDeletePolicyTest {

    private val now = 1_766_700_000_000L
    private val fourDaysAgo = now - 4 * AutoDeletePolicy.MILLIS_PER_DAY
    private val twentyDaysAgo = now - 20 * AutoDeletePolicy.MILLIS_PER_DAY

    @Test
    fun `deletes unstarred expired OTPs and promotions past retention days`() {
        assertThat(
            AutoDeletePolicy.shouldAutoDeleteOtp(
                hasOtp = true,
                isMessageStarred = false,
                isThreadStarred = false,
                messageTimestamp = fourDaysAgo,
                retentionDays = 3,
                nowMillis = now,
            )
        ).isTrue()

        assertThat(
            AutoDeletePolicy.shouldAutoDeletePromo(
                category = SmsCategory.PROMOTIONS,
                isMessageStarred = false,
                isThreadStarred = false,
                messageTimestamp = twentyDaysAgo,
                retentionDays = 15,
                nowMillis = now,
            )
        ).isTrue()
    }

    @Test
    fun `never deletes starred messages or starred threads even when expired`() {
        assertThat(
            AutoDeletePolicy.shouldAutoDeleteOtp(
                hasOtp = true,
                isMessageStarred = true,
                isThreadStarred = false,
                messageTimestamp = twentyDaysAgo,
                retentionDays = 3,
                nowMillis = now,
            )
        ).isFalse()

        assertThat(
            AutoDeletePolicy.shouldAutoDeletePromo(
                category = SmsCategory.PROMOTIONS,
                isMessageStarred = false,
                isThreadStarred = true,
                messageTimestamp = twentyDaysAgo,
                retentionDays = 15,
                nowMillis = now,
            )
        ).isFalse()
    }

    @Test
    fun `retention zero disables auto-delete`() {
        assertThat(
            AutoDeletePolicy.shouldAutoDeleteOtp(
                hasOtp = true,
                isMessageStarred = false,
                isThreadStarred = false,
                messageTimestamp = twentyDaysAgo,
                retentionDays = 0,
                nowMillis = now,
            )
        ).isFalse()
    }
}
