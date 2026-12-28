package com.sandeshkosh.app

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.repository.OutgoingMultipartTracker
import com.sandeshkosh.app.data.repository.OutgoingPartState
import org.junit.Test

class SmsSendAndMultipartTest {

    @Test
    fun `single-part outbox transitions to SENT on RESULT_OK and FAILED on error`() {
        val initial = OutgoingPartState(
            currentType = SmsMessageEntity.TYPE_OUTBOX,
            partsTotal = 1,
            partsSucceeded = 0,
            partsFailed = 0,
            sendErrorCode = null,
        )

        val sent = OutgoingMultipartTracker.applyPartResult(
            current = initial,
            partSucceeded = true,
            errorCode = null,
            totalPartsFromIntent = 1,
        )
        assertThat(sent.currentType).isEqualTo(SmsMessageEntity.TYPE_SENT)
        assertThat(sent.partsSucceeded).isEqualTo(1)
        assertThat(sent.partsFailed).isEqualTo(0)

        val failed = OutgoingPartTrackerResultHelper(initial, partSucceeded = false, errorCode = 4, totalParts = 1)
        assertThat(failed.currentType).isEqualTo(SmsMessageEntity.TYPE_FAILED)
        assertThat(failed.partsFailed).isEqualTo(1)
        assertThat(failed.sendErrorCode).isEqualTo(4)
    }

    @Test
    fun `multipart sms stays FAILED if part 1 fails even when part 2 succeeds`() {
        val initial = OutgoingPartState(
            currentType = SmsMessageEntity.TYPE_OUTBOX,
            partsTotal = 2,
            partsSucceeded = 0,
            partsFailed = 0,
            sendErrorCode = null,
        )

        // Part 1 fails with SmsManager generic error 1
        val afterPart1Fail = OutgoingMultipartTracker.applyPartResult(
            current = initial,
            partSucceeded = false,
            errorCode = 1,
            totalPartsFromIntent = 2,
        )
        assertThat(afterPart1Fail.currentType).isEqualTo(SmsMessageEntity.TYPE_FAILED)
        assertThat(afterPart1Fail.partsFailed).isEqualTo(1)
        assertThat(afterPart1Fail.sendErrorCode).isEqualTo(1)

        // Part 2 later arrives with RESULT_OK — must NOT overwrite FAILED with SENT!
        val afterPart2Ok = OutgoingMultipartTracker.applyPartResult(
            current = afterPart1Fail,
            partSucceeded = true,
            errorCode = null,
            totalPartsFromIntent = 2,
        )
        assertThat(afterPart2Ok.currentType).isEqualTo(SmsMessageEntity.TYPE_FAILED)
        assertThat(afterPart2Ok.partsSucceeded).isEqualTo(1)
        assertThat(afterPart2Ok.partsFailed).isEqualTo(1)
        assertThat(afterPart2Ok.sendErrorCode).isEqualTo(1)
    }

    @Test
    fun `multipart sms transitions to SENT only after all parts succeed`() {
        val initial = OutgoingPartState(
            currentType = SmsMessageEntity.TYPE_OUTBOX,
            partsTotal = 2,
            partsSucceeded = 0,
            partsFailed = 0,
            sendErrorCode = null,
        )

        val afterPart1 = OutgoingMultipartTracker.applyPartResult(initial, true, null, 2)
        assertThat(afterPart1.currentType).isEqualTo(SmsMessageEntity.TYPE_OUTBOX)
        assertThat(afterPart1.partsSucceeded).isEqualTo(1)

        val afterPart2 = OutgoingMultipartTracker.applyPartResult(afterPart1, true, null, 2)
        assertThat(afterPart2.currentType).isEqualTo(SmsMessageEntity.TYPE_SENT)
        assertThat(afterPart2.partsSucceeded).isEqualTo(2)
        assertThat(afterPart2.partsFailed).isEqualTo(0)
    }

    private fun OutgoingPartTrackerResultHelper(
        state: OutgoingPartState,
        partSucceeded: Boolean,
        errorCode: Int?,
        totalParts: Int,
    ) = OutgoingMultipartTracker.applyPartResult(state, partSucceeded, errorCode, totalParts)
}
