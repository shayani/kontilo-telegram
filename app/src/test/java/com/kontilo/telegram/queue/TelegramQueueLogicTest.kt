package com.kontilo.telegram.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the queue state machine rules:
 * - Unsent notifications start with telegramSentAt = null, telegramSending = false
 * - Claiming atomically marks telegramSending = true only if unsent and unclaimed
 * - Marking sent sets telegramSentAt and clears telegramSending = false
 * - Releasing claim sets telegramSending = false without setting telegramSentAt
 * - Sent notifications can never be claimed or sent again
 * - Same-day deduplication matches appName + text in [dayStart, dayEnd)
 */
class TelegramQueueLogicTest {

    data class NotificationState(
        val id: Long,
        val appName: String,
        val text: String,
        val receivedAt: Long,
        var telegramSentAt: Long? = null,
        var telegramSending: Boolean = false
    )

    class SimulatedQueue {
        private val list = mutableListOf<NotificationState>()
        private var nextId = 1L

        fun insert(appName: String, text: String, receivedAt: Long): Long {
            val id = nextId++
            list.add(NotificationState(id, appName, text, receivedAt))
            return id
        }

        fun countDuplicateInDay(appName: String, text: String, dayStart: Long, dayEnd: Long): Int {
            return list.count {
                it.appName == appName && it.text == text && it.receivedAt in dayStart until dayEnd
            }
        }

        fun getUnsent(): List<NotificationState> {
            return list.filter { it.telegramSentAt == null && !it.telegramSending }
                .sortedBy { it.receivedAt }
        }

        fun claimForTelegram(id: Long): Boolean {
            val item = list.find { it.id == id && it.telegramSentAt == null && !it.telegramSending }
            return if (item != null) {
                item.telegramSending = true
                true
            } else {
                false
            }
        }

        fun releaseTelegramClaim(id: Long): Boolean {
            val item = list.find { it.id == id && it.telegramSentAt == null }
            return if (item != null) {
                item.telegramSending = false
                true
            } else {
                false
            }
        }

        fun releaseAllTelegramClaims() {
            list.filter { it.telegramSentAt == null }.forEach { it.telegramSending = false }
        }

        fun markTelegramSent(id: Long, sentAt: Long): Boolean {
            val item = list.find { it.id == id && it.telegramSentAt == null }
            return if (item != null) {
                item.telegramSentAt = sentAt
                item.telegramSending = false
                true
            } else {
                false
            }
        }
    }

    @Test
    fun `claim and send lifecycle transitions states correctly`() {
        val queue = SimulatedQueue()
        val id = queue.insert("Nubank", "Compra de R$ 30,00", 1000L)

        // Initial state
        val unsent = queue.getUnsent()
        assertEquals(1, unsent.size)
        assertEquals(id, unsent[0].id)

        // Claim
        assertTrue(queue.claimForTelegram(id))
        // Cannot be claimed twice concurrently
        assertFalse(queue.claimForTelegram(id))
        // No longer in unsent list while claimed
        assertEquals(0, queue.getUnsent().size)

        // Mark sent
        val now = 2000L
        assertTrue(queue.markTelegramSent(id, now))

        // After completion: unsent is still 0, claim fails
        assertEquals(0, queue.getUnsent().size)
        assertFalse(queue.claimForTelegram(id))
    }

    @Test
    fun `release claim allows retry on transient failure`() {
        val queue = SimulatedQueue()
        val id = queue.insert("Itaú", "PIX R$ 100,00", 1000L)

        // Claim for attempt 1
        assertTrue(queue.claimForTelegram(id))

        // Simulate transient network error -> release claim
        assertTrue(queue.releaseTelegramClaim(id))

        // Available for retry in getUnsent
        val retryList = queue.getUnsent()
        assertEquals(1, retryList.size)
        assertEquals(id, retryList[0].id)

        // Can claim again
        assertTrue(queue.claimForTelegram(id))
        // Mark sent on retry
        assertTrue(queue.markTelegramSent(id, 3000L))
        assertEquals(0, queue.getUnsent().size)
    }

    @Test
    fun `releaseAllTelegramClaims resets in-flight claims without affecting sent items`() {
        val queue = SimulatedQueue()
        val id1 = queue.insert("App1", "Msg 1", 1000L)
        val id2 = queue.insert("App2", "Msg 2", 1100L)

        // id1 was sent
        queue.claimForTelegram(id1)
        queue.markTelegramSent(id1, 1500L)

        // id2 was claimed by a killed worker
        queue.claimForTelegram(id2)
        assertEquals(0, queue.getUnsent().size)

        // Worker restarts and resets orphaned claims
        queue.releaseAllTelegramClaims()

        val unsent = queue.getUnsent()
        assertEquals(1, unsent.size)
        assertEquals(id2, unsent[0].id)
    }

    @Test
    fun `deduplication detects duplicate in same day only`() {
        val queue = SimulatedQueue()
        val dayStart = 100_000L
        val dayEnd = dayStart + 86_400_000L

        queue.insert("Nubank", "Compra de R$ 50,00", dayStart + 5000L)

        // Same app and text in same day -> duplicate
        assertEquals(1, queue.countDuplicateInDay("Nubank", "Compra de R$ 50,00", dayStart, dayEnd))

        // Different text in same day -> not duplicate
        assertEquals(0, queue.countDuplicateInDay("Nubank", "Compra de R$ 60,00", dayStart, dayEnd))

        // Different app in same day -> not duplicate
        assertEquals(0, queue.countDuplicateInDay("Inter", "Compra de R$ 50,00", dayStart, dayEnd))

        // Same text outside the day window -> not duplicate
        assertEquals(0, queue.countDuplicateInDay("Nubank", "Compra de R$ 50,00", dayEnd + 1000L, dayEnd + 86_400_000L))
    }
}
