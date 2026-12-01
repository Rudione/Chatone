package io.rudione.chatone.domain.platform.channel

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformOutcome

interface ChannelDirectory {
    suspend fun profile(channel: ChannelRef): PlatformOutcome<ChannelProfile>
}
