package io.rudione.chatone.presentation.chat.feed

import io.rudione.chatone.domain.model.DisplayMessage

internal object ChatTimeline {

    class Appended(val messages: List<DisplayMessage>, val evicted: Int)

    fun contains(messages: List<DisplayMessage>, id: String): Boolean {
        var index = messages.lastIndex
        while (index >= 0) {
            if (messages[index].id == id) return true
            index--
        }
        return false
    }

    fun append(messages: List<DisplayMessage>, message: DisplayMessage, cap: Int): Appended? {
        if (contains(messages, message.id)) return null
        val evicted = (messages.size + 1 - cap).coerceIn(0, messages.size)
        val out = ArrayList<DisplayMessage>(messages.size + 1 - evicted)
        for (index in evicted until messages.size) out.add(messages[index])
        out.add(message)
        return Appended(out, evicted)
    }
}
