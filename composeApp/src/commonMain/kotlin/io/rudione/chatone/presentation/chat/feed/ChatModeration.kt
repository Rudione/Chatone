package io.rudione.chatone.presentation.chat.feed

import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.model.IrcEvent

internal class ChatModeration private constructor(
    private val deletedIds: Set<String>,
    private val timeouts: Map<String, Long>
) {
    val isEmpty: Boolean get() = deletedIds.isEmpty() && timeouts.isEmpty()

    fun withDeleted(ids: Set<String>): ChatModeration =
        if (ids.isEmpty()) this else ChatModeration(deletedIds + ids, timeouts)

    fun applyTo(messages: List<DisplayMessage>): List<DisplayMessage> {
        if (isEmpty) return messages
        var changed = false
        val marked = messages.map { message ->
            if (message is DisplayMessage.PrivMsg && !message.isDeleted && hits(message)) {
                changed = true
                message.copy(isDeleted = true)
            } else message
        }
        return if (changed) marked else messages
    }

    private fun hits(message: DisplayMessage.PrivMsg): Boolean =
        message.id in deletedIds || timeouts[message.username.lowercase()]?.let { message.timestamp <= it } == true

    companion object {
        val None = ChatModeration(emptySet(), emptyMap())

        fun of(history: RecentMessagesResult.Success): ChatModeration {
            val timeouts = HashMap<String, Long>()
            history.events.forEach { entry ->
                val target =
                    (entry.event as? IrcEvent.ClearChat)?.targetUser?.lowercase() ?: return@forEach
                timeouts[target] = maxOf(timeouts[target] ?: entry.timestamp, entry.timestamp)
            }
            if (history.deletedMessageIds.isEmpty() && timeouts.isEmpty()) return None
            return ChatModeration(history.deletedMessageIds, timeouts)
        }
    }
}
