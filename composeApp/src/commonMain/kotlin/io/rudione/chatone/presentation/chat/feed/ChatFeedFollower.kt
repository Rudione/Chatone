package io.rudione.chatone.presentation.chat.feed

import io.rudione.chatone.data.chat.core.ChatEntry
import io.rudione.chatone.data.chat.core.ChatFeed

internal class ChatFeedFollower(private val feed: ChatFeed) {
    private val cursors = HashMap<String, Long>()

    fun resumable(channel: String): Boolean {
        val cursor = cursors[keyOf(channel)] ?: return false
        return feed.isContinuous(channel, cursor)
    }

    fun forget(channel: String) {
        cursors.remove(keyOf(channel))
    }

    suspend fun follow(channel: String, sink: ChatFeedSink) {
        val key = keyOf(channel)
        val backlog = feed.read(channel, cursors[key])
        if (backlog.entries.isNotEmpty()) sink.onCatchUp(channel, FeedBatch.of(backlog.entries))
        backlog.next?.let { cursors[key] = it }
        feed.watch(channel).collect { drain(channel, key, sink) }
    }

    private suspend fun drain(channel: String, key: String, sink: ChatFeedSink) {
        while (true) {
            val slice = feed.read(channel, cursors[key], LIVE_SLICE)
            if (slice.truncated) sink.onTruncated(channel)
            if (slice.entries.isEmpty()) {
                slice.next?.let { cursors[key] = it }
                return
            }
            slice.entries.forEach { entry ->
                when (entry) {
                    is ChatEntry.Live -> sink.onLive(entry.message)
                    is ChatEntry.Event -> sink.onLiveEvent(entry.event)
                    is ChatEntry.Backfill -> sink.onBackfill(channel, entry.history)
                }
                cursors[key] = entry.seq
            }
        }
    }

    private fun keyOf(channel: String): String = channel.removePrefix("#").lowercase()

    private companion object {
        const val LIVE_SLICE = 256
    }
}
