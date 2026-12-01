package io.rudione.chatone.domain.platform.playback

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformOutcome

interface PlaybackLocator {
    suspend fun locate(channel: ChannelRef): PlatformOutcome<PlaybackSource?>
}
