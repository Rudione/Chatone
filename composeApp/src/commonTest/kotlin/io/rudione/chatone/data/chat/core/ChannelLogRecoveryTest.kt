package io.rudione.chatone.data.chat.core

import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.ChatMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ChannelLogRecoveryTest {
    private fun msg(id: String, time: Long) =
        ChatMessage(id, "42", "alice", "7", "user", "User", "same", time)

    @Test
    fun reconnectMergesOnlyMissingMessagesAndPreservesLiveOrder() {
        val log = ChannelLog(20, 0)
        log.markJoined(0)
        log.accept(msg("m1", 10), 1, 10)
        log.markLost(0)
        log.markJoined(25)
        log.accept(msg("m3", 30), 2, 30)
        val window = assertNotNull(log.pendingGap(31))
        assertEquals(10L, window.from)
        val union = HistoryUnion()
        union.add(RecentMessagesResult.Success(listOf(msg("m3", 30), msg("m2", 20))))
        union.add(RecentMessagesResult.Success(listOf(msg("m2", 20), msg("old", 9))))
        assertTrue(log.absorb(union.toResult(), window, 3))
        assertFalse(log.absorb(union.toResult(), window, 4))
        log.settle(window)
        assertTrue(log.isContinuous(1))
        val entries = log.read(null, 10).entries
        assertEquals(listOf("m1", "m3"), entries.filterIsInstance<ChatEntry.Live>().map { it.message.id })
        assertEquals(listOf("m2"), (entries.last() as ChatEntry.Backfill).history.messages.map { it.id })
    }

    @Test
    fun historyCannotFillBeforeTheLastObservedTimestamp() {
        val log = ChannelLog(20, 0)
        log.markJoined(0)
        log.accept(msg("m3", 30), 1, 30)
        log.markLost(0)
        val gap = assertNotNull(log.pendingGap(31))
        assertFalse(log.absorb(RecentMessagesResult.Success(listOf(msg("m2", 20))), gap, 2))
    }

    @Test
    fun evictionMakesOldCursorDiscontinuousAndReleasesId() {
        val log = ChannelLog(1, 0)
        assertTrue(log.accept(msg("m1", 10), 1, 10))
        assertFalse(log.accept(msg("m1", 10), 2, 11))
        log.accept(msg("m2", 20), 3, 20)
        assertTrue(log.read(0, 5).truncated)
        assertTrue(log.accept(msg("m1", 10), 4, 30))
    }
}
