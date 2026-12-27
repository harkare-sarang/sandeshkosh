package com.sandeshkosh.app.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TraiSpamReporterTest {

    @Test
    fun `formats official TRAI 1909 DND complaint string`() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            set(2026, Calendar.DECEMBER, 25, 10, 30, 0)
        }
        val body = TraiSpamReporter.buildComplaintSmsBody(
            senderAddress = "AD-LOANPK-P",
            messageSnippet = "Get instant loan, zero paperwork! Click now",
            timestampMillis = cal.timeInMillis,
        )

        assertThat(body).contains(", AD-LOANPK-P, ")
        assertThat(body).endsWith("25/12/26")
        assertThat(body.split(",")).hasSize(3)
    }
}
