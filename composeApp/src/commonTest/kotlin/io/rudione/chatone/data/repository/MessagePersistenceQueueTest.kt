package io.rudione.chatone.data.repository

import io.rudione.chatone.domain.model.ChatMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import io.rudione.chatone.data.chat.core.ChannelLog
import io.rudione.chatone.data.chat.core.ChatFeed
import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.presentation.chat.feed.ChatFeedFollower
import io.rudione.chatone.presentation.chat.feed.ChatFeedSink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MessagePersistenceQueueTest {
    private fun message(id: Int) = ChatMessage(id.toString(), "42", "alice", "7", "user", "User", "ok", id.toLong())

    @Test
    fun invalidStorageKeysAreCountedBeforeEnqueue() = runTest {
        val saved = mutableListOf<String>()
        val queue = MessagePersistenceQueue(backgroundScope) { batch -> saved += batch.map { it.id } }
        assertFalse(queue.tryEnqueue(message(1).copy(id = "")))
        assertFalse(queue.tryEnqueue(message(1).copy(channelId = "", channelName = "")))
        assertTrue(queue.tryEnqueue(message(2).copy(channelId = "")))
        queue.closeAndDrain()
        assertEquals(listOf("2"), saved)
        assertEquals(2L, queue.invalidKeyCount)
        assertEquals(0L, queue.rejectedCount)
        assertEquals(0L, queue.writeFailureCount)
    }

    @Test
    fun steadyInputAndOrderlyShutdownDrainAllAcceptedIds() = runTest {
        val saved = mutableListOf<Int>()
        val queue = MessagePersistenceQueue(backgroundScope) { batch ->
            assertTrue(batch.size in 1..64)
            saved.addAll(batch.map { it.id.toInt() })
        }
        repeat(50_000) {
            assertTrue(queue.tryEnqueue(message(it)))
            if ((it + 1) % 500 == 0) runCurrent()
            if (it == 4_999) assertEquals((0 until 5_000).toList(), saved)
        }
        queue.enqueue(message(50_000))
        queue.closeAndDrain()
        assertEquals((0..50_000).toList(), saved)
        queue.closeAndDrain()
    }

    @Test
    fun stalledWriterDoesNotStopTheLiveFollowerOrEvictAcceptedMessages() = runTest {
        val log = ChannelLog(2000, 0)
        val head = MutableStateFlow(0L)
        val feed = object : ChatFeed {
            override fun read(channel: String, after: Long?, limit: Int) = log.read(after, limit)
            override fun watch(channel: String) = head
            override fun isContinuous(channel: String, after: Long) = log.isContinuous(after)
            override fun isJoined(channel: String) = true
            override fun coverFrom(channel: String, from: Long) = Unit
        }
        val release = CompletableDeferred<Unit>()
        val saved = mutableListOf<Int>()
        val live = mutableListOf<Int>()
        val queue = MessagePersistenceQueue(backgroundScope) { batch ->
            release.await()
            saved.addAll(batch.map { it.id.toInt() })
        }
        val sink = object : ChatFeedSink {
            override suspend fun onCatchUp(channel: String, history: RecentMessagesResult.Success) = error("catchup")
            override suspend fun onLiveEvent(event: IrcEvent) = error("event")
            override suspend fun onBackfill(channel: String, history: RecentMessagesResult.Success) = error("backfill")
            override fun onTruncated(channel: String) = error("reader stalled")
            override suspend fun onLive(message: ChatMessage) {
                live.add(message.id.toInt())
                queue.enqueue(message)
            }
        }
        val follower = backgroundScope.launch { ChatFeedFollower(feed).follow("alice", sink) }
        runCurrent()
        repeat(20_000) { i ->
            assertTrue(log.accept(message(i), i + 1L, i.toLong()))
            head.value = log.head
            if ((i + 1) % 64 == 0 || i == 4999) runCurrent()
            if (i == 4999) {
                assertEquals(5000, live.size)
                assertEquals(0L, queue.rejectedCount)
                assertTrue(saved.isEmpty())
            }
        }
        runCurrent()
        assertEquals((0 until 20_000).toList(), live)
        assertEquals(0L, queue.rejectedCount)
        follower.cancel()
        release.complete(Unit)
        queue.closeAndDrain()
        assertEquals((0 until 20_000).toList(), saved)
        assertFalse(queue.tryEnqueue(message(10_000)))
    }

    @Test
    fun boundedOverflowKeepsAcceptedPrefixAndFreesBudgetAfterDrain() = runTest {
        val saved = mutableListOf<Int>()
        val queue = MessagePersistenceQueue(backgroundScope) { batch -> saved += batch.map { it.id.toInt() } }
        repeat(20_000) { assertTrue(queue.tryEnqueue(message(it))) }
        assertEquals(0L, queue.rejectedCount)
        runCurrent()
        val large = message(20_000).copy(message = "a".repeat(1024 * 1024))
        repeat(11) { assertTrue(queue.tryEnqueue(large.copy(id = (20_000 + it).toString()))) }
        assertFalse(queue.tryEnqueue(large))
        queue.closeAndDrain()
        assertEquals((0 until 20_000).toList() + (20_000..20_010), saved)
    }

    @Test
    fun twoTransientFailuresThenOneBadRowDoNotLoseTheirNeighbours() = runTest {
        val saved = mutableListOf<Int>()
        var attempts = 0
        val queue = MessagePersistenceQueue(backgroundScope) { batch ->
            if (++attempts <= 2) error("busy")
            require(batch.none { it.id == "85" })
            saved += batch.map { it.id.toInt() }
        }
        repeat(192) { queue.enqueue(message(it)) }
        queue.closeAndDrain()
        assertEquals((0 until 192).filterNot { it == 85 }, saved)
        assertEquals(1L, queue.writeFailureCount)
    }

    @Test
    fun cancelledChildDoesNotKillAnActiveWriter() = runTest {
        var calls = 0
        val saved = mutableListOf<Int>()
        val queue = MessagePersistenceQueue(backgroundScope) { batch ->
            if (++calls == 1) throw kotlinx.coroutines.CancellationException("child operation cancelled")
            saved += batch.map { it.id.toInt() }
        }
        repeat(128) { queue.enqueue(message(it)) }
        queue.closeAndDrain()
        assertEquals((0 until 128).toList(), saved)
        assertEquals(3, calls)
    }

    @Test
    fun singleTransactionFailureIsRecoveredInOrder() = runTest {
        val saved = mutableListOf<Int>()
        var attempts = 0
        val queue = MessagePersistenceQueue(backgroundScope) { batch ->
            if (++attempts == 2) error("synthetic transaction failure")
            saved.addAll(batch.map { it.id.toInt() })
        }
        repeat(5000) {
            queue.enqueue(message(it))
            if (it % 500 == 499) runCurrent()
        }
        queue.closeAndDrain()
        assertEquals((0 until 5000).toList(), saved)
        assertEquals(81, attempts)
    }

    @Test
    fun failedBatchUsesIndividualTransactionsWhenTheyAreAvailable() = runTest {
        val saved = mutableListOf<Int>()
        var rejectedBatches = 0
        val queue = MessagePersistenceQueue(backgroundScope, single = { saved += it.id.toInt() }) { batch ->
            if (batch.first().id == "64") {
                rejectedBatches++
                error("batch unavailable")
            }
            saved.addAll(batch.map { it.id.toInt() })
        }
        repeat(5000) { queue.enqueue(message(it)) }
        queue.closeAndDrain()
        assertEquals(3, rejectedBatches)
        assertEquals(0L, queue.writeFailureCount)
        assertEquals((0 until 5000).toList(), saved)
    }

    @Test
    fun persistentFailureIsBoundedAndDoesNotBlockFollowingTransactions() = runTest {
        val saved = mutableListOf<Int>()
        var failed = 0
        val queue = MessagePersistenceQueue(backgroundScope) { batch ->
            if (batch.first().id == "64") {
                failed++
                error("unavailable")
            }
            saved.addAll(batch.map { it.id.toInt() })
        }
        repeat(5000) {
            queue.enqueue(message(it))
            if (it % 500 == 499) runCurrent()
        }
        queue.closeAndDrain()
        assertEquals(3, failed)
        assertEquals(64L, queue.writeFailureCount)
        assertEquals(0L, queue.rejectedCount)
        assertEquals((0 until 5000).filterNot { it in 64..127 }, saved)
    }
}
