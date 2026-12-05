package io.rudione.chatone.data.chat.core

import io.rudione.chatone.data.remote.RecentHistoryEvent
import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent

internal class HistoryUnion {
    private val messages = LinkedHashMap<String, ChatMessage>()
    private val events = LinkedHashMap<String, RecentHistoryEvent>()
    private val deleted = HashSet<String>()

    val oldest: Long? get() = messages.values.minOfOrNull { it.timestamp }

    fun add(batch: RecentMessagesResult.Success) {
        batch.messages.forEach { message -> messages.getOrPut(message.id.ifEmpty { "${message.timestamp}:${message.userId}" }) { message } }
        batch.events.forEach { entry -> events.getOrPut(keyOf(entry)) { entry } }
        deleted += batch.deletedMessageIds
    }

    fun covers(from: Long): Boolean = oldest?.let { it <= from } == true

    fun toResult(): RecentMessagesResult.Success = RecentMessagesResult.Success(
        messages = messages.values.sortedBy { it.timestamp },
        deletedMessageIds = deleted.toSet(),
        events = events.values.sortedBy { it.timestamp }
    )

    private fun keyOf(entry: RecentHistoryEvent): String = when (val event = entry.event) {
        is IrcEvent.UserNotice -> event.tags["id"]?.takeIf { it.isNotBlank() }?.let { "notice:$it" }
            ?: "notice:${entry.timestamp}:${event.msgId}"

        is IrcEvent.ClearChat -> "clear:${entry.timestamp}:${event.targetUser.orEmpty()}"
        is IrcEvent.ClearMsg -> "delete:${event.targetMessageId.ifEmpty { entry.timestamp.toString() }}"
        else -> "other:${entry.timestamp}:${event::class.simpleName}"
    }
}
