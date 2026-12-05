package io.rudione.chatone.data.chat.core

import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent

sealed interface ChatEntry {
    val seq: Long
    val weight: Int get() = 1

    data class Live(override val seq: Long, val message: ChatMessage) : ChatEntry

    data class Event(override val seq: Long, val timestamp: Long, val event: IrcEvent) : ChatEntry

    data class Backfill(override val seq: Long, val history: RecentMessagesResult.Success) :
        ChatEntry {
        override val weight: Int
            get() = (history.messages.size + history.events.size).coerceAtLeast(1)
    }
}

data class ChatSlice(val entries: List<ChatEntry>, val next: Long?, val truncated: Boolean)
