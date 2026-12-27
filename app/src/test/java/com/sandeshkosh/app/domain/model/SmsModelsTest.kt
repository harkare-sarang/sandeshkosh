package com.sandeshkosh.app.domain.model

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.local.entity.SmsThreadEntity
import org.junit.Test

class SmsModelsTest {

    @Test
    fun `SimSlot fromSlotNumber maps 1, 2, and unknown`() {
        assertThat(SimSlot.fromSlotNumber(1)).isEqualTo(SimSlot.SIM_1)
        assertThat(SimSlot.fromSlotNumber(2)).isEqualTo(SimSlot.SIM_2)
        assertThat(SimSlot.fromSlotNumber(0)).isEqualTo(SimSlot.UNKNOWN)
        assertThat(SimSlot.fromSlotNumber(-1)).isEqualTo(SimSlot.UNKNOWN)
    }

    @Test
    fun `SmsThreadEntity toDomain preserves SIM slot, category, and star state`() {
        val entity = SmsThreadEntity(
            threadId = 42L,
            address = "AX-HDFCBK-S",
            displayName = "HDFC Bank",
            snippet = "Rs. 1,450 debited via UPI",
            lastMessageTimestamp = 1766640000000L,
            unreadCount = 2,
            messageCount = 15,
            category = SmsCategory.TRANSACTIONS,
            lastSimSlot = 1,
            isStarred = true,
            hasActiveOtp = true,
        )

        val domain = entity.toDomain()

        assertThat(domain.threadId).isEqualTo(42L)
        assertThat(domain.address).isEqualTo("AX-HDFCBK-S")
        assertThat(domain.category).isEqualTo(SmsCategory.TRANSACTIONS)
        assertThat(domain.lastSimSlot).isEqualTo(SimSlot.SIM_1)
        assertThat(domain.unreadCount).isEqualTo(2)
        assertThat(domain.isStarred).isTrue()
        assertThat(domain.hasActiveOtp).isTrue()
    }

    @Test
    fun `SmsMessageEntity toDomain maps message types to delivery status`() {
        val inbox = SmsMessageEntity(
            id = 1L,
            systemSmsId = 100L,
            threadId = 42L,
            address = "VM-SBIINB-S",
            body = "482910 is your OTP",
            timestamp = 1766640000000L,
            type = SmsMessageEntity.TYPE_INBOX,
            isRead = false,
            simSlot = 2,
            category = SmsCategory.TRANSACTIONS,
            detectedOtp = "482910",
        ).toDomain()

        assertThat(inbox.isIncoming).isTrue()
        assertThat(inbox.status).isEqualTo(SmsDeliveryStatus.RECEIVED)
        assertThat(inbox.simSlot).isEqualTo(SimSlot.SIM_2)
        assertThat(inbox.detectedOtp).isEqualTo("482910")

        val sending = SmsMessageEntity(
            id = 2L,
            threadId = 42L,
            address = "+919876543210",
            body = "On my way",
            timestamp = 1766640001000L,
            type = SmsMessageEntity.TYPE_OUTBOX,
            isRead = true,
            simSlot = 1,
        ).toDomain()

        assertThat(sending.isIncoming).isFalse()
        assertThat(sending.status).isEqualTo(SmsDeliveryStatus.SENDING)
    }
}
