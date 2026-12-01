package io.rudione.chatone.domain.platform.emote

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformOutcome

interface EmoteCatalog {
    suspend fun emotes(channel: ChannelRef): PlatformOutcome<PlatformEmotes>
}
