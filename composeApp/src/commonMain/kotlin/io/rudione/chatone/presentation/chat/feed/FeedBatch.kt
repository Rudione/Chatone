package io.rudione.chatone.presentation.chat.feed

import io.rudione.chatone.data.chat.core.ChatEntry
import io.rudione.chatone.data.remote.RecentHistoryEvent
import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent

internal object FeedBatch {

    fun of(entries: List<ChatEntry>): RecentMessagesResult.Success {
        val messages = ArrayList<ChatMessage>(entries.size)
        val events = ArrayList<RecentHistoryEvent>()
        val deleted = HashSet<String>()
        entries.forEach { entry ->
            when (entry) {
                is ChatEntry.Live -> messages += entry.message
                is ChatEntry.Event -> {
                    events += RecentHistoryEvent(entry.timestamp, entry.event)
                    (entry.event as? IrcEvent.ClearMsg)?.targetMessageId?.takeIf { it.isNotEmpty() }
                        ?.let(deleted::add)
                }

                is ChatEntry.Backfill -> {
                    messages += entry.history.messages
                    events += entry.history.events
                    deleted += entry.history.deletedMessageIds
                }
            }
        }
        return RecentMessagesResult.Success(messages, deleted, events)
    }
}
