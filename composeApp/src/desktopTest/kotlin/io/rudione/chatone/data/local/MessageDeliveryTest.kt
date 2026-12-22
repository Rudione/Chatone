package io.rudione.chatone.data.local

import io.rudione.chatone.data.repository.MessagePersistenceQueue
import io.rudione.chatone.data.repository.persistMessages
import io.rudione.chatone.domain.model.ChatMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MessageDeliveryTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun eventReceiptAndCommitAreMeasuredSeparately() = runTest {
        val file = File.createTempFile("chatone-delivery", ".db")
        try {
            val start = System.nanoTime()
            openDesktopDatabase(file).use { driver ->
                val opened = System.nanoTime()
                val db = ChatoneDatabase(driver)
                val count = 5000
                val received = LongArray(count)
                val committed = LongArray(count)
                val queue = MessagePersistenceQueue(backgroundScope) { batch ->
                    db.persistMessages(batch)
                    val at = System.nanoTime()
                    for (message in batch) committed[message.id.toInt()] = at
                }
                repeat(count) { i ->
                    val event = 1_700_000_000_000L + i
                    received[i] = System.nanoTime()
                    assertTrue(queue.tryEnqueue(ChatMessage(i.toString(), "42", "alice", "7", "user", "User", "ok", event)))
                    if (i % 500 == 499) runCurrent()
                }
                queue.closeAndDrain()
                val elapsed = System.nanoTime() - opened
                val latencies = committed.indices.map { committed[it] - received[it] }.sorted()
                assertTrue(latencies.first() >= 0)
                val rows = db.messageQueries.getMessagesByChannel("42", count.toLong()).executeAsList()
                assertEquals(count, rows.size)
                rows.forEachIndexed { index, row ->
                    assertEquals((count - index - 1).toString(), row.id)
                    assertEquals(1_700_000_000_000L + row.id.toLong(), row.timestamp)
                }
                println("delivery count=$count elapsedNs=$elapsed firstOpenNs=${opened - start} " +
                    "medianNs=${latencies[2499]} p95Ns=${latencies[4749]}")
            }
            val restart = System.nanoTime()
            openDesktopDatabase(file).use { driver ->
                println("delivery reopenNs=${System.nanoTime() - restart}")
                assertEquals(5000L, ChatoneDatabase(driver).messageQueries.countMessagesByChannel("42").executeAsOne())
            }
        } finally {
            file.delete()
        }
    }
}
