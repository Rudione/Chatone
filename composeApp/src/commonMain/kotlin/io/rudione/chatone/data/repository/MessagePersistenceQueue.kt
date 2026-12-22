package io.rudione.chatone.data.repository

import io.github.aakira.napier.Napier
import io.rudione.chatone.domain.model.ChatMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import io.rudione.chatone.util.concurrent.BudgetedChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ChannelResult
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeSource

class MessagePersistenceQueue internal constructor(
    private val scope: CoroutineScope,
    private val journal: MessageJournal? = null,
    private val single: (suspend (ChatMessage) -> Unit)? = null,
    private val replay: (suspend (List<ChatMessage>) -> Unit)? = null,
    private val persist: suspend (List<ChatMessage>) -> Unit
) {
    constructor(chatRepository: ChatRepository, scope: CoroutineScope) : this(
        scope, MessageJournal(::pendingMessageDirectory), chatRepository::saveMessage,
        (chatRepository as? ChatRepositoryImpl)?.let { repo -> { batch -> repo.recoverMessages(batch) } },
        chatRepository::saveMessages
    )

    companion object {
        private const val TAG = "MessagePersistence"
        private const val COST_LIMIT = 24L * 1024 * 1024
        private const val BATCH_SIZE = 64
        private const val RETRY_MS = 5_000L
    }

    // The byte budget bounds the short hand-off even before the IO dispatcher gets a turn.
    private val pending = BudgetedChannel<ChatMessage>(32_768, COST_LIMIT)
    private val worker by lazy {
        scope.launch {
            if (journal == null) {
                while (true) {
                    val batch = takeBatch() ?: break
                    countLost(persistBatch(batch).size)
                }
            } else runJournal(journal)
        }.also { job -> job.invokeOnCompletion { pending.cancel() } }
    }

    internal fun start() { worker.start() }

    private suspend fun takeBatch(): List<ChatMessage>? {
        val first = pending.receiveOrNull() ?: return null
        val batch = ArrayList<ChatMessage>(BATCH_SIZE)
        batch.add(first)
        while (batch.size < BATCH_SIZE) batch.add(pending.tryReceive() ?: break)
        return batch
    }

    private class Packet(val key: String, val memory: List<ChatMessage>?) {
        var backedUp = memory == null
    }

    private val flights = mutableSetOf<Packet>()
    private val flightLock = Mutex()
    private var closing = false

    // If SQLite is blocked on exit, snapshot even the batch currently in the
    // transaction. The writer acknowledges the copy only after commit.
    private suspend fun checkpoint(store: MessageJournal) = flightLock.withLock {
        closing = true
        for (packet in flights) {
            if (!packet.backedUp) {
                packet.backedUp = guarded("checkpoint") { store.save(packet.key, checkNotNull(packet.memory)) } != null
            }
        }
    }

    // Staging stays runnable when SQLite blocks. The writer receives a single ordered
    // stream of in-memory packets and references to atomically published files.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private suspend fun runJournal(store: MessageJournal) = coroutineScope {
        val retries = ArrayDeque<String>()
        val existing = guarded("scan") { store.existing() }
        var scanPending = existing == null
        val ready = Channel<Packet>(4096)
        val slots = Semaphore(8)
        suspend fun sendMemory(key: String, batch: List<ChatMessage>) {
            val packet = Packet(key, batch)
            flightLock.withLock {
                if (closing) packet.backedUp = guarded("checkpoint") { store.save(key, batch) } != null
                flights.add(packet)
            }
            ready.send(packet)
        }
        launch {
            var sequence = 0L
            try {
                while (true) {
                    val batch = takeBatch() ?: break
                    val key = store.key(sequence++)
                    if (slots.tryAcquire()) {
                        sendMemory(key, batch)
                    } else if (guarded("spill") { store.save(key, batch) } != null) {
                        ready.send(Packet(key, null))
                    } else {
                        // A full or unavailable spool must not discard the accepted batch.
                        slots.acquire()
                        sendMemory(key, batch)
                    }
                }
            } finally { ready.close() }
        }

        suspend fun read(key: String): List<ChatMessage>? {
            return try {
                store.read(key).also {
                    if (it == null) Napier.w("Invalid message segment retained for recovery", tag = TAG)
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                retries.addLast(key)
                Napier.w("Deferred reading pending messages (${e::class.simpleName})", tag = TAG)
                null
            }
        }

        suspend fun recover(key: String) {
            val batch = read(key) ?: return
            val failed = persistBatch(batch, recovering = true)
            if (failed.isEmpty()) {
                guarded("acknowledge") { store.acknowledge(key) }
            } else {
                if (failed.size < batch.size) guarded("isolate") { store.save(key, failed) }
                retries.addLast(key)
            }
        }

        suspend fun retryRound() {
            if (scanPending) {
                val found = guarded("rescan") { store.existing(excludeActiveSession = true) }
                if (found != null) {
                    retries.addAll(found)
                    scanPending = false
                }
            }
            // One pass over the snapshot. Successes drain together, failed keys
            // go to the tail for a later round. Share IO with the live producer.
            repeat(retries.size) { index ->
                recover(retries.removeFirst())
                if (index % 16 == 15) yield()
            }
        }

        for (key in existing.orEmpty()) recover(key)
        var lastRetry = TimeSource.Monotonic.markNow()
        while (true) {
            val waiting = scanPending || retries.isNotEmpty()
            val untilRetry = RETRY_MS - lastRetry.elapsedNow().inWholeMilliseconds
            if (waiting && untilRetry <= 0L) {
                retryRound()
                lastRetry = TimeSource.Monotonic.markNow()
                continue
            }
            val next = if (!waiting) ready.receiveCatching() else select<ChannelResult<Packet>?> {
                ready.onReceiveCatching { it }
                onTimeout(untilRetry) { null }
            }
            if (next == null) {
                retryRound()
                lastRetry = TimeSource.Monotonic.markNow()
                continue
            }
            val packet = next.getOrNull() ?: break
            val batch = packet.memory ?: read(packet.key) ?: continue
            try {
                val failed = persistBatch(batch)
                flightLock.withLock {
                    flights.remove(packet)
                    when {
                        failed.isEmpty() -> if (packet.backedUp) {
                            guarded("acknowledge") { store.acknowledge(packet.key) }
                        }
                        packet.backedUp && failed.size == batch.size -> retries.addLast(packet.key)
                        guarded("save") { store.save(packet.key, failed) } != null -> retries.addLast(packet.key)
                        !packet.backedUp -> countLost(failed.size)
                        else -> retries.addLast(packet.key) // the complete original is still on disk
                    }
                    Unit
                }
            } finally {
                if (packet.memory != null) slots.release()
            }
        }
    }

    private suspend fun <T> guarded(operation: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        Napier.w("Pending message $operation failed (${e::class.simpleName})", tag = TAG)
        null
    }

    private fun countLost(count: Int) {
        if (count == 0) return
        val total = writeFailures.updateAndGet { it + count }
        Napier.w("Both storage paths unavailable, lost=$count, total=$total", tag = TAG)
    }

    // Return only uncommitted rows. Do not retry every row when the store is down.
    private suspend fun persistBatch(batch: List<ChatMessage>, recovering: Boolean = false): List<ChatMessage> {
        repeat(if (recovering) 1 else 3) { attempt ->
            try {
                if (recovering) (replay ?: persist)(batch) else persist(batch)
                return emptyList()
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (e is IllegalArgumentException) {
                    if (batch.size == 1) return batch
                    val mid = batch.size / 2
                    return persistBatch(batch.subList(0, mid), recovering) +
                        persistBatch(batch.subList(mid, batch.size), recovering)
                }
                if (recovering) return batch
                if (attempt == 0) yield()
                if (attempt == 1) delay(50)
            }
        }
        val writeOne = single ?: return batch
        for ((index, message) in batch.withIndex()) {
            if (guarded("individual write") { writeOne(message) } == null) return batch.drop(index)
        }
        return emptyList()
    }

    private val rejected = MutableStateFlow(0L)
    private val writeFailures = MutableStateFlow(0L)
    private val invalidKeys = MutableStateFlow(0L)
    internal val rejectedCount: Long get() = rejected.value
    internal val writeFailureCount: Long get() = writeFailures.value
    internal val invalidKeyCount: Long get() = invalidKeys.value

    // A stalled cache must not stop the bounded Twitch feed or local moderation.
    // Reject new cache writes at capacity, retaining the already accepted FIFO.
    fun enqueue(message: ChatMessage) {
        tryEnqueue(message)
    }

    internal fun tryEnqueue(message: ChatMessage): Boolean {
        if (!message.hasStorageKey()) {
            val count = invalidKeys.updateAndGet { it + 1 }
            if (count == 1L || count % 1024 == 0L) {
                Napier.w("Persistence skipped messages without a key, skipped=$count", tag = TAG)
            }
            return false
        }
        worker.start()
        if (pending.trySend(message, message.queueCost())) return true
        val count = rejected.updateAndGet { it + 1 }
        if (count == 1L || count % 1024 == 0L) {
            Napier.w("Persistence queue full or closed, rejected=$count", tag = TAG)
        }
        return false
    }

    internal suspend fun closeAndDrain() {
        pending.close()
        if (journal != null && withTimeoutOrNull(400L) { worker.join() } == null) {
            scope.launch { checkpoint(journal) }.join()
        }
        worker.join()
    }
}

// Estimate retained strings, list entries and positions. This is a queue budget,
// not a measurement of platform heap usage. Do not serialize on the feed thread.
private fun ChatMessage.queueCost(): Long {
    fun String?.charCount64() = this?.length?.toLong() ?: 0L
    val chars = id.charCount64() + channelId.charCount64() + channelName.charCount64() + userId.charCount64() +
        username.charCount64() + displayName.charCount64() + message.charCount64() + color.charCount64() + customRewardId.charCount64() +
        rewardName.charCount64() + replyParentMsgId.charCount64() + replyParentUserLogin.charCount64() +
        replyParentDisplayName.charCount64() + replyParentMsgBody.charCount64() + replyThreadParentMsgId.charCount64() + sourceRoomId.charCount64()
    return 640L + 2 * chars +
        badges.sumOf { 256L + 2 * (it.id.charCount64() + it.version.charCount64() + it.imageUrl.charCount64() + it.tooltip.charCount64() + it.setId.charCount64()) } +
        emotes.sumOf { 192L + it.positions.size * 32L + 2 * (it.id.charCount64() + it.name.charCount64() + it.imageUrl.charCount64()) } +
        gifs.sumOf { 192L + it.positions.size * 32L + 2 * (it.id.charCount64() + it.url.charCount64() + it.title.charCount64()) }
}
