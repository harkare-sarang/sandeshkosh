package com.sandeshkosh.app

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.local.entity.SmsThreadEntity
import com.sandeshkosh.app.data.repository.CrossDeviceRestorePlanner
import com.sandeshkosh.app.data.repository.SkVaultPayload
import com.sandeshkosh.app.data.repository.VaultMessageRecord
import com.sandeshkosh.app.data.repository.VaultThreadRecord
import com.sandeshkosh.app.domain.model.SmsCategory
import org.junit.Test

class VaultBackupRepositoryTest {

    @Test
    fun `cross-device restore skips duplicates, remaps colliding threadIds, and never reuses backup systemSmsId`() {
        val existingThreads = listOf(
            SmsThreadEntity(
                threadId = 10L,
                address = "+919876543210",
                normalizedSender = "9876543210",
                displayName = "Aarav",
                snippet = "Existing hello",
                lastMessageTimestamp = 1_000L,
                unreadCount = 0,
                messageCount = 1,
                category = SmsCategory.PERSONAL,
            )
        )
        val existingMessages = listOf(
            SmsMessageEntity(
                id = 1L,
                systemSmsId = 500L,
                threadId = 10L,
                address = "+919876543210",
                body = "Existing hello",
                timestamp = 1_000L,
                type = SmsMessageEntity.TYPE_INBOX,
                isRead = true,
            )
        )

        // Backup from another device has colliding threadId=10 for a DIFFERENT sender (HDFC)
        // and a duplicate of Aarav's message with a different phone formatting ("9876543210")
        val payload = SkVaultPayload(
            version = 2,
            exportedAt = 9_999L,
            threads = listOf(
                VaultThreadRecord(
                    threadId = 99L,
                    address = "9876543210",
                    normalizedSender = "9876543210",
                    displayName = "Aarav",
                    snippet = "New message",
                    lastMessageTimestamp = 2_000L,
                    unreadCount = 1,
                    messageCount = 2,
                    category = SmsCategory.PERSONAL.name,
                    lastSimSlot = 1,
                    isPinned = false,
                    isStarred = false,
                    isArchived = false,
                    isBlocked = false,
                ),
                VaultThreadRecord(
                    threadId = 10L, // Collides with Aarav's threadId=10 on target device!
                    address = "AX-HDFCBK-S",
                    normalizedSender = "HDFCBK",
                    displayName = "HDFC Bank",
                    snippet = "Spent Rs. 500",
                    lastMessageTimestamp = 3_000L,
                    unreadCount = 1,
                    messageCount = 1,
                    category = SmsCategory.TRANSACTIONS.name,
                    lastSimSlot = 1,
                    isPinned = false,
                    isStarred = false,
                    isArchived = false,
                    isBlocked = false,
                ),
            ),
            messages = listOf(
                VaultMessageRecord(
                    systemSmsId = 500L, // Duplicate of existing message
                    threadId = 99L,
                    address = "9876543210",
                    body = "Existing hello",
                    timestamp = 1_000L,
                    type = SmsMessageEntity.TYPE_INBOX,
                    isRead = true,
                    isStarred = false,
                    subscriptionId = 1,
                    simSlot = 1,
                    category = SmsCategory.PERSONAL.name,
                    detectedOtp = null,
                ),
                VaultMessageRecord(
                    systemSmsId = 777L,
                    threadId = 99L,
                    address = "9876543210",
                    body = "New message",
                    timestamp = 2_000L,
                    type = SmsMessageEntity.TYPE_INBOX,
                    isRead = false,
                    isStarred = false,
                    subscriptionId = 1,
                    simSlot = 1,
                    category = SmsCategory.PERSONAL.name,
                    detectedOtp = null,
                ),
                VaultMessageRecord(
                    systemSmsId = 888L,
                    threadId = 10L, // Colliding backup threadId
                    address = "AX-HDFCBK-S",
                    body = "Spent Rs. 500",
                    timestamp = 3_000L,
                    type = SmsMessageEntity.TYPE_INBOX,
                    isRead = false,
                    isStarred = false,
                    subscriptionId = 1,
                    simSlot = 1,
                    category = SmsCategory.TRANSACTIONS.name,
                    detectedOtp = null,
                ),
            ),
            overrides = emptyList(),
            reminders = emptyList(),
        )

        var nextThread = 200L
        var nextSysId = 9000L
        val plan = CrossDeviceRestorePlanner.plan(
            payload = payload,
            existingThreads = existingThreads,
            existingMessages = existingMessages,
            resolveLocalThreadId = { _, _ -> nextThread++ },
            insertIntoSystemProvider = { msg -> (nextSysId++) to msg.threadId },
        )

        assertThat(plan.skippedDuplicatesCount).isEqualTo(1)
        assertThat(plan.failedCount).isEqualTo(0)
        assertThat(plan.messagesToInsert).hasSize(2)

        val restoredAarav = plan.messagesToInsert.first { it.address == "9876543210" }
        assertThat(restoredAarav.threadId).isEqualTo(10L) // Remapped to existing Aarav thread
        assertThat(restoredAarav.systemSmsId).isEqualTo(9000L) // New device ID, NOT 777L

        val restoredHdfc = plan.messagesToInsert.first { it.address == "AX-HDFCBK-S" }
        assertThat(restoredHdfc.threadId).isEqualTo(200L) // Remapped away from colliding threadId=10
        assertThat(restoredHdfc.systemSmsId).isEqualTo(9001L) // New device ID, NOT 888L
    }
}
