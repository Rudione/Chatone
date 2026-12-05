package io.rudione.chatone.data.chat.core

import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.time.Clock

data class ChatCorePolicy(
    val capacity: Int = 2_000,
    val settleMs: Long = 1_500,
    val retryDelaysMs: List<Long> = listOf(3_000, 10_000, 30_000),
    val clockSlackMs: Long = 5_000
)

class ChatCore internal constructor(
    private val scope: CoroutineScope,
    private val filler: GapFiller,
    private val policy: ChatCorePolicy,
    private val now: () -> Long,
    private val watchContext: CoroutineContext
) : IrcInbound, ChatFeed {

    constructor(scope: CoroutineScope, filler: GapFiller) :
        this(scope, filler, ChatCorePolicy(), { Clock.System.now().toEpochMilliseconds() }, Dispatchers.Default)

    private val lock = SynchronizedObject()
    private val logs = HashMap<String, ChannelLog>()
    private val parted = HashSet<String>()
    private var seq = 0L
    private val revision = MutableStateFlow(0L)

    override fun onMessage(message: ChatMessage) {
        val key = ChannelKey.of(message.channelName) ?: return
        synchronized(lock) {
            if (key in parted) return
            if (logOf(key).accept(message, seq + 1, now())) publish()
        }
    }

    override fun onEvent(channel: String, timestamp: Long, event: IrcEvent) {
        val key = ChannelKey.of(channel) ?: return
        synchronized(lock) {
            if (key in parted) return
            logOf(key).record(seq + 1, timestamp, event)
            publish()
        }
    }

    override fun onJoined(channel: String) {
        val key = ChannelKey.of(channel) ?: return
        synchronized(lock) {
            parted.remove(key)
            val log = logOf(key)
            log.markJoined(now())
            scheduleFill(key, log)
        }
    }

    override fun onParted(channel: String) {
        val key = ChannelKey.of(channel) ?: return
        synchronized(lock) {
            parted.add(key)
            logs.remove(key)
        }
    }

    override fun onSessionLost() {
        synchronized(lock) { logs.values.forEach { it.markLost(policy.clockSlackMs) } }
    }

    override fun read(channel: String, after: Long?, limit: Int): ChatSlice {
        val key = ChannelKey.of(channel) ?: return ChatSlice(emptyList(), after, truncated = false)
        return synchronized(lock) { logs[key]?.read(after, limit) } ?: ChatSlice(emptyList(), after, truncated = false)
    }

    override fun watch(channel: String): Flow<Long> {
        val key = ChannelKey.of(channel) ?: return emptyFlow()
        return revision
            .map { synchronized(lock) { logs[key]?.head } ?: Long.MIN_VALUE }
            .distinctUntilChanged()
            .flowOn(watchContext)
    }

    override fun isContinuous(channel: String, after: Long): Boolean {
        val key = ChannelKey.of(channel) ?: return false
        return synchronized(lock) { logs[key]?.isContinuous(after) } == true
    }

    override fun isJoined(channel: String): Boolean {
        val key = ChannelKey.of(channel) ?: return false
        return synchronized(lock) { logs[key]?.joined } == true
    }

    override fun coverFrom(channel: String, from: Long) {
        val key = ChannelKey.of(channel) ?: return
        synchronized(lock) {
            parted.remove(key)
            val log = logOf(key)
            log.expect(from)
            scheduleFill(key, log)
        }
    }

    private fun logOf(key: String): ChannelLog = logs.getOrPut(key) { ChannelLog(policy.capacity, ++seq) }

    private fun publish() {
        seq++
        revision.value = seq
    }

    private fun scheduleFill(key: String, log: ChannelLog) {
        if (!log.joined || log.filling || log.pendingGap(now()) == null) return
        log.filling = true
        scope.launch { fill(key, log) }
    }

    private suspend fun fill(key: String, log: ChannelLog) {
        var failures = 0
        try {
            delay(policy.settleMs)
            while (true) {
                val window = synchronized(lock) { nextWindow(key, log) } ?: return
                val history = fetch(key, window)
                if (history == null) {
                    val pause = policy.retryDelaysMs.getOrNull(failures++)
                    if (pause == null) {
                        synchronized(lock) { log.filling = false }
                        return
                    }
                    delay(pause)
                    continue
                }
                failures = 0
                synchronized(lock) {
                    if (logs[key] !== log) return
                    if (log.absorb(history, window, seq + 1)) publish()
                    log.settle(window)
                }
            }
        } catch (e: CancellationException) {
            synchronized(lock) { log.filling = false }
            throw e
        }
    }

    private fun nextWindow(key: String, log: ChannelLog): GapWindow? {
        val window = if (logs[key] === log && log.joined) log.pendingGap(now()) else null
        if (window == null) log.filling = false
        return window
    }

    private suspend fun fetch(key: String, window: GapWindow): RecentMessagesResult.Success? = try {
        filler.fill(key, window)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Gap fill failed for $key: ${e::class.simpleName}", tag = TAG)
        null
    }

    private companion object {
        const val TAG = "ChatCore"
    }
}
