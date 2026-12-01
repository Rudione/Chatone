package io.rudione.chatone.domain.platform.chat

import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformOutcome

interface ChatSender {
    suspend fun send(channel: ChannelRef, actor: AccountRef, message: OutgoingMessage): PlatformOutcome<Unit>
}
