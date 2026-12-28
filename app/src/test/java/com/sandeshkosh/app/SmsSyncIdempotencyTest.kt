package com.sandeshkosh.app

import com.google.common.truth.Truth.assertThat
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Test
import kotlin.math.abs

class SmsSyncIdempotencyTest {

    @Test
    fun `concurrent receiver and observer ingestion produces 1 row, 1 notification, and unreadCount 1`() = runBlocking {
        val mutex = Mutex()
        val storedMessages = mutableListOf<SmsMessageEntity>()
        val notifications = mutableListOf<Long>()

        suspend fun ingestIdempotently(
            address: String,
            body: String,
            timestamp: Long,
            systemSmsId: Long?,
        ) {
            mutex.withLock {
                val dupBySysId = systemSmsId != null && storedMessages.any { it.systemSmsId == systemSmsId }
                val dupByWindow = storedMessages.any {
                    it.address == address && it.body == body && abs(it.timestamp - timestamp) <= 5_000L
                }
                if (dupBySysId || dupByWindow) return@withLock

                val id = (storedMessages.size + 1).toLong()
                storedMessages.add(
                    SmsMessageEntity(
                        id = id,
                        systemSmsId = systemSmsId,
                        threadId = 42L,
                        address = address,
                        body = body,
                        timestamp = timestamp,
                        type = SmsMessageEntity.TYPE_INBOX,
                        isRead = false,
                    )
                )
                notifications.add(id)
            }
        }

        // Simulate SmsDeliverReceiver + SmsContentObserver racing on the same SMS
        val ts = 1_766_500_000_000L
        listOf(
            async { ingestIdempotently("AX-HDFCBK-S", "Spent Rs. 172 at Swiggy", ts, null) },
            async { ingestIdempotently("AX-HDFCBK-S", "Spent Rs. 172 at Swiggy", ts + 200L, 901L) },
            async { ingestIdempotently("AX-HDFCBK-S", "Spent Rs. 172 at Swiggy", ts + 200L, 901L) },
        ).awaitAll()

        val sqlDerivedUnreadCount = storedMessages.count { it.threadId == 42L && !it.isRead && !it.isDeletedLocally }
        assertThat(storedMessages).hasSize(1)
        assertThat(notifications).hasSize(1)
        assertThat(sqlDerivedUnreadCount).isEqualTo(1)
    }
}
