package io.rudione.chatone.util.concurrent

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BudgetedChannelTest {
    @Test
    fun failedOffersDrainAndCancellationReleaseOnlyTheirOwnReservations() = runTest {
        val queue = BudgetedChannel<String>(2, 10)
        assertTrue(queue.trySend("a", 7))
        assertFalse(queue.trySend("too heavy", Long.MAX_VALUE))
        assertFalse(queue.trySend("too heavy", 4))
        assertTrue(queue.trySend("b", 2))
        assertFalse(queue.trySend("full", 1))
        assertEquals(9L, queue.pendingCost)
        assertEquals("a", queue.receiveOrNull())
        assertEquals("b", queue.tryReceive())
        assertTrue(queue.trySend("c", 10))
        queue.close()
        assertEquals(listOf("c"), queue.asFlow().toList())
        assertFalse(queue.trySend("d", 5))
        assertEquals(0L, queue.pendingCost)
        val cancelled = BudgetedChannel<Int>(1, 10)
        assertTrue(cancelled.trySend(1, 10))
        cancelled.cancel()
        assertEquals(0L, cancelled.pendingCost)
    }
}
