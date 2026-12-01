package io.rudione.chatone.domain.platform.chat

import io.rudione.chatone.domain.model.ChannelRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ChatSession {
    val channel: ChannelRef
    val identity: ChatIdentity
    val state: StateFlow<ChatConnectionState>
    val events: Flow<ChatEvent>

    fun close()
}
