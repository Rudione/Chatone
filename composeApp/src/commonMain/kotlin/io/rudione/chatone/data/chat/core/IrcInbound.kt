package io.rudione.chatone.data.chat.core

import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent

interface IrcInbound {
    fun onMessage(message: ChatMessage)
    fun onEvent(channel: String, timestamp: Long, event: IrcEvent)
    fun onJoined(channel: String)
    fun onParted(channel: String)
    fun onSessionLost()

    data object None : IrcInbound {
        override fun onMessage(message: ChatMessage) = Unit
        override fun onEvent(channel: String, timestamp: Long, event: IrcEvent) = Unit
        override fun onJoined(channel: String) = Unit
        override fun onParted(channel: String) = Unit
        override fun onSessionLost() = Unit
    }
}
