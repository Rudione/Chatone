package io.rudione.chatone.domain.broadcast

class BroadcastTracker(
    private val staleWindowMs: Long = STALE_WINDOW_MS,
    private val maxChannels: Int = MAX_CHANNELS
) {
    private val channels = LinkedHashMap<String, ChannelSlots>()

    fun observe(
        channelId: String,
        reading: BroadcastReading,
        source: BroadcastSource,
        nowMs: Long,
        previous: BroadcastReading? = null
    ): List<BroadcastChange> {
        if (channelId.isBlank()) return emptyList()
        val slots = slotsFor(channelId)
        if (previous != null) slots.seed(previous.normalized())
        val next = reading.normalized()
        return buildList {
            slots.title.advance(next.title, source, nowMs, staleWindowMs)?.let { (before, after) ->
                add(BroadcastChange.Title(before, after))
            }
            slots.category.advance(next.category, source, nowMs, staleWindowMs)?.let { (before, after) ->
                add(BroadcastChange.Category(before, after))
            }
            slots.tags.advance(next.tags, source, nowMs, staleWindowMs)?.let { (before, after) ->
                val known = before.mapTo(HashSet()) { it.lowercase() }
                val kept = after.mapTo(HashSet()) { it.lowercase() }
                add(BroadcastChange.Tags(after.filter { it.lowercase() !in known }, before.filter { it.lowercase() !in kept }))
            }
            slots.language.advance(next.language, source, nowMs, staleWindowMs)?.let { (before, after) ->
                add(BroadcastChange.Language(before, after))
            }
        }
    }

    fun known(channelId: String): BroadcastReading? = channels[channelId]?.snapshot()

    private fun slotsFor(channelId: String): ChannelSlots {
        channels.remove(channelId)?.let { existing ->
            channels[channelId] = existing
            return existing
        }
        while (channels.size >= maxChannels) channels.remove(channels.keys.first())
        return ChannelSlots().also { channels[channelId] = it }
    }

    private fun BroadcastReading.normalized(): BroadcastReading = BroadcastReading(
        title = title?.trim()?.takeIf { it.isNotEmpty() },
        category = category,
        tags = tags?.map { it.trim() }?.filter { it.isNotEmpty() },
        language = language?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    )

    private class ChannelSlots {
        val title = Slot<String> { a, b -> a == b }
        val category = Slot<BroadcastCategoryRef> { a, b -> a.sameAs(b) }
        val tags = Slot<List<String>> { a, b -> a.mapTo(HashSet()) { it.lowercase() } == b.mapTo(HashSet()) { it.lowercase() } }
        val language = Slot<String> { a, b -> a.equals(b, ignoreCase = true) }

        fun seed(reading: BroadcastReading) {
            title.seed(reading.title)
            category.seed(reading.category)
            tags.seed(reading.tags)
            language.seed(reading.language)
        }

        fun snapshot(): BroadcastReading = BroadcastReading(title.value, category.value, tags.value, language.value)
    }

    private class Slot<T : Any>(private val same: (T, T) -> Boolean) {
        var value: T? = null
            private set
        private var superseded: T? = null
        private var supersededAtMs = 0L

        fun seed(candidate: T?) {
            if (value == null && candidate != null) value = candidate
        }

        fun advance(next: T?, source: BroadcastSource, nowMs: Long, staleWindowMs: Long): Pair<T, T>? {
            if (next == null) return null
            val current = value
            if (current == null) {
                value = next
                return null
            }
            if (same(current, next)) {
                if (source == BroadcastSource.POLL) superseded = null
                return null
            }
            val replaced = superseded
            val stale = source == BroadcastSource.POLL && replaced != null &&
                same(replaced, next) && nowMs - supersededAtMs < staleWindowMs
            if (stale) return null
            value = next
            if (source == BroadcastSource.POLL) {
                superseded = null
            } else {
                superseded = current
                supersededAtMs = nowMs
            }
            return current to next
        }
    }

    companion object {
        const val STALE_WINDOW_MS = 5L * 60 * 1000
        private const val MAX_CHANNELS = 64
    }
}
