package io.rudione.chatone.data.chat.core

import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent

internal class ChannelLog(private val capacity: Int, private var floor: Long) {
    private val entries = ArrayDeque<ChatEntry>()
    private val ids = HashSet<String>()
    private val rate = MessageRate()
    private var weight = 0
    private var lastServerAt: Long? = null
    private var joinedAt = 0L
    private var gapFrom: Long? = null
    private var gapVersion = 0

    var joined = false
        private set
    var filling = false

    val head: Long get() = entries.lastOrNull()?.seq ?: floor

    fun isContinuous(after: Long): Boolean = after >= floor && gapFrom == null

    fun accept(message: ChatMessage, seq: Long, at: Long): Boolean {
        if (message.id.isNotEmpty() && !ids.add(message.id)) return false
        push(ChatEntry.Live(seq, message))
        rate.record(at)
        lastServerAt = maxOf(lastServerAt ?: message.timestamp, message.timestamp)
        return true
    }

    fun record(seq: Long, timestamp: Long, event: IrcEvent) = push(ChatEntry.Event(seq, timestamp, event))

    fun markJoined(at: Long) {
        if (!joined) joinedAt = at
        joined = true
    }

    fun markLost(slackMs: Long) {
        if (!joined) return
        joined = false
        open(lastServerAt ?: (joinedAt - slackMs))
    }

    fun expect(from: Long) = open(from)

    fun pendingGap(at: Long): GapWindow? {
        val from = gapFrom ?: return null
        return GapWindow(from, rate.expectedWithin(at - from), gapVersion)
    }

    fun absorb(history: RecentMessagesResult.Success, window: GapWindow, seq: Long): Boolean {
        val messages = history.messages.filter { it.timestamp >= window.from && (it.id.isEmpty() || it.id !in ids) }
        val events = history.events.filter { it.timestamp >= window.from }
        if (messages.isEmpty() && events.isEmpty() && history.deletedMessageIds.isEmpty()) return false
        messages.forEach { if (it.id.isNotEmpty()) ids += it.id }
        push(ChatEntry.Backfill(seq, RecentMessagesResult.Success(messages, history.deletedMessageIds, events)))
        return true
    }

    fun settle(window: GapWindow) {
        if (gapVersion == window.version) gapFrom = null
    }

    fun read(after: Long?, limit: Int): ChatSlice {
        val start = if (after == null) 0 else firstAfter(after)
        val count = minOf(entries.size - start, limit.coerceAtLeast(0))
        val picked = List(count) { entries[start + it] }
        val next = picked.lastOrNull()?.seq ?: maxOf(after ?: floor, floor)
        return ChatSlice(picked, next, truncated = after != null && after < floor)
    }

    private fun open(from: Long) {
        gapFrom = minOf(gapFrom ?: from, from)
        gapVersion++
    }

    private fun firstAfter(seq: Long): Int {
        var low = 0
        var high = entries.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (entries[mid].seq <= seq) low = mid + 1 else high = mid
        }
        return low
    }

    private fun push(entry: ChatEntry) {
        entries.addLast(entry)
        weight += entry.weight
        while (weight > capacity && entries.size > 1) evictOldest()
    }

    private fun evictOldest() {
        val oldest = entries.removeFirst()
        weight -= oldest.weight
        floor = oldest.seq
        when (oldest) {
            is ChatEntry.Live -> ids.remove(oldest.message.id)
            is ChatEntry.Backfill -> oldest.history.messages.forEach { ids.remove(it.id) }
            is ChatEntry.Event -> Unit
        }
    }
}
