package io.rudione.chatone.data.repository

import io.rudione.chatone.domain.model.ChatMessage
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class MessageJournalTest {
    @Test
    fun fullSegmentWithOneInvalidRowReplaysAllItsNeighboursAndOnlyKeepsTheFailure() = runTest {
        val dir = Files.createTempDirectory("chatone-replay-split").toFile()
        try {
            val journal = MessageJournal { dir.path }
            journal.save(journal.key(1), (0..63).map(::message))
            val saved = mutableListOf<Int>()
            MessagePersistenceQueue(backgroundScope, journal = MessageJournal { dir.path }) { batch ->
                require(batch.none { it.id == "21" })
                saved += batch.map { it.id.toInt() }
            }.closeAndDrain()
            assertEquals((0..63).filterNot { it == 21 }, saved)
            val remaining = MessageJournal { dir.path }
            assertEquals(listOf(message(21)), remaining.read(remaining.existing().single()))
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun temporaryDirectoryFailureRetriesAndDrainsAllRecoveredFilesWithoutFiveSecondsPerFile() = runTest {
        val dir = Files.createTempDirectory("chatone-rescan").toFile()
        try {
            val seed = MessageJournal { dir.path }
            repeat(24) { seed.save(seed.key(it.toLong()), listOf(message(it))) }
            var unavailable = true
            val store = MessageJournal { check(!unavailable); dir.path }
            val saved = mutableListOf<Int>()
            val queue = MessagePersistenceQueue(backgroundScope, journal = store) { batch ->
                saved += batch.map { it.id.toInt() }
            }
            queue.start()
            runCurrent()
            assertTrue(saved.isEmpty())
            unavailable = false
            advanceTimeBy(5001)
            runCurrent()
            assertEquals((0..23).toList(), saved)
            queue.closeAndDrain()
            assertTrue(dir.listFiles()!!.isEmpty())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun temporarilyUnreadableFileIsRetriedWhileTheApplicationStaysOpen() = runTest {
        val dir = Files.createTempDirectory("chatone-reread").toFile()
        try {
            val store = MessageJournal { dir.path }
            store.save(store.key(1), listOf(message(1)))
            val file = dir.listFiles()!!.single()
            val parked = dir.resolve("held")
            assertTrue(file.renameTo(parked))
            val saved = mutableListOf<Int>()
            val queue = MessagePersistenceQueue(backgroundScope, journal = store) { batch ->
                saved += batch.map { it.id.toInt() }
            }
            queue.start()
            runCurrent()
            assertTrue(saved.isEmpty())
            assertTrue(parked.renameTo(file))
            advanceTimeBy(5001)
            runCurrent()
            assertEquals(listOf(1), saved)
            queue.closeAndDrain()
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun interruptedTemporaryFilesReserveSpaceButAreNeverReplayed() = runTest {
        val dir = Files.createTempDirectory("chatone-temporary").toFile()
        try {
            val store = MessageJournal { dir.path }
            val temp = dir.resolve(store.key(0) + ".tmp")
            temp.writeText("interrupted")
            assertTrue(store.existing().isEmpty())
            assertEquals(temp.length(), store.reservedBytes)
            store.save(store.key(1), listOf(message(1)))
            store.acknowledge(store.key(1))
            assertEquals(temp.length(), store.reservedBytes)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun shutdownWithStuckTransactionCheckpointsMemoryAndDiskInOriginalOrder() = runTest {
        val dir = Files.createTempDirectory("chatone-checkpoint").toFile()
        val io = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            val stuck = CompletableDeferred<Unit>()
            val q = MessagePersistenceQueue(io, journal = MessageJournal { dir.path }) { stuck.await() }
            repeat(1024) { q.enqueue(message(it)) }
            runCurrent()
            assertNull(withTimeoutOrNull(2000L) { q.closeAndDrain() })
            io.cancel()
            runCurrent()
            val saved = mutableListOf<Int>()
            MessagePersistenceQueue(backgroundScope, journal = MessageJournal { dir.path }) { batch ->
                saved += batch.map { it.id.toInt() }
            }.closeAndDrain()
            assertEquals((0 until 1024).toList(), saved)
            assertTrue(dir.listFiles()!!.isEmpty())
        } finally {
            io.cancel()
            dir.deleteRecursively()
        }
    }

    @Test
    fun unavailableJournalDoesNotDisableWorkingSqliteOrSilentlyAcknowledgeDoubleFailure() = runTest {
        val unavailable = Files.createTempFile("chatone-journal", ".file").toFile()
        try {
            val saved = mutableListOf<Int>()
            val q = MessagePersistenceQueue(backgroundScope, journal = MessageJournal { unavailable.path }) { batch ->
                if (batch.first().id == "0") error("offline")
                saved += batch.map { it.id.toInt() }
            }
            repeat(2048) { q.enqueue(message(it)) }
            q.closeAndDrain()
            assertEquals(64L, q.writeFailureCount)
            assertEquals((64 until 2048).toList(), saved)
        } finally { unavailable.delete() }
    }

    @Test
    fun unreadableSegmentIsPreservedAndDoesNotStarveOtherBatches() = runTest {
        val dir = Files.createTempDirectory("chatone-malformed").toFile()
        try {
            val journal = MessageJournal { dir.path }
            val damaged = dir.resolve(journal.key(0))
            damaged.writeText("{")
            journal.save(journal.key(1), listOf(message(1)))
            val saved = mutableListOf<String>()
            val q = MessagePersistenceQueue(backgroundScope, journal = MessageJournal { dir.path }) { batch ->
                saved += batch.map { it.id }
            }
            q.enqueue(message(2))
            q.closeAndDrain()
            assertEquals(listOf("1", "2"), saved)
            assertEquals("{", damaged.readText())
        } finally { dir.deleteRecursively() }
    }

    private fun message(id: Int) = ChatMessage(id.toString(), "42", "alice", "7", "user", "User", "ok$id", id.toLong())

    @Test
    fun pausedWriterSpillsInOrderAndRemovesFilesOnlyAfterSuccessfulDelivery() = runTest {
        val dir = Files.createTempDirectory("chatone-stall").toFile()
        try {
            val gate = CompletableDeferred<Unit>()
            val saved = mutableListOf<ChatMessage>()
            val q = MessagePersistenceQueue(backgroundScope, journal = MessageJournal { dir.path }) { batch ->
                gate.await()
                saved += batch
            }
            repeat(50_000) {
                assertTrue(q.tryEnqueue(message(it)))
                if (it % 256 == 255) runCurrent()
            }
            runCurrent()
            assertTrue(dir.listFiles()!!.isNotEmpty())
            assertTrue(saved.isEmpty())
            gate.complete(Unit)
            q.closeAndDrain()
            assertEquals((0 until 50_000).map(::message), saved)
            assertTrue(dir.listFiles()!!.isEmpty())
            assertEquals(0L, q.writeFailureCount)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun unavailableStorageSurvivesShutdownAndReplaysEvenWithoutNewMessages() = runTest {
        val dir = Files.createTempDirectory("chatone-replay").toFile()
        try {
            fun journal() = MessageJournal { dir.path }
            var attempts = 0
            val broken = MessagePersistenceQueue(backgroundScope, journal = journal(), single = { error("offline") }) {
                attempts++
                error("offline")
            }
            repeat(192) { broken.enqueue(message(it)) }
            broken.closeAndDrain()
            assertTrue(attempts in 1..9)
            assertEquals(0L, broken.writeFailureCount)
            assertTrue(dir.listFiles()!!.isNotEmpty())
            val saved = mutableListOf<ChatMessage>()
            val reopened = MessagePersistenceQueue(backgroundScope, journal = journal()) { saved += it }
            reopened.start()
            runCurrent()
            assertEquals((0 until 192).map(::message), saved)
            reopened.closeAndDrain()
            assertTrue(dir.listFiles()!!.isEmpty())
            MessagePersistenceQueue(backgroundScope, journal = journal()) { saved += it }.closeAndDrain()
            assertEquals(192, saved.size)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun isolatedPoisonRecordStaysRecoverableWithoutBlockingLaterBatches() = runTest {
        val dir = Files.createTempDirectory("chatone-invalid").toFile()
        try {
            val saved = mutableListOf<String>()
            val q = MessagePersistenceQueue(backgroundScope, journal = MessageJournal { dir.path }) { batch ->
                require(batch.none { it.id == "85" })
                saved += batch.map { it.id }
            }
            repeat(192) { q.enqueue(message(it)) }
            q.closeAndDrain()
            assertEquals((0 until 192).filterNot { it == 85 }.map { it.toString() }, saved)
            val restored = mutableListOf<String>()
            MessagePersistenceQueue(backgroundScope, journal = MessageJournal { dir.path }) { batch ->
                restored += batch.map { it.id }
            }.closeAndDrain()
            assertEquals(listOf("85"), restored)
            assertTrue(dir.listFiles()!!.isEmpty())
        } finally { dir.deleteRecursively() }
    }
}
