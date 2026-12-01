package io.rudione.chatone.domain.platform.chat

import io.rudione.chatone.domain.model.ChannelRef

interface ChatGateway {
    fun open(channel: ChannelRef, identity: ChatIdentity, includeHistory: Boolean = true): ChatSession
}
