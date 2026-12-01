package io.rudione.chatone.platform.kick.channel

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.map
import io.rudione.chatone.domain.platform.playback.PlaybackLocator
import io.rudione.chatone.domain.platform.playback.PlaybackSource

internal class KickPlaybackLocator(private val resolver: KickChannelResolver) : PlaybackLocator {

    override suspend fun locate(channel: ChannelRef): PlatformOutcome<PlaybackSource?> {
        if (channel.platform != PlatformId.Kick) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        return resolver.resolve(channel.slug, MAX_AGE_MS).map { resolved ->
            resolved.playbackUrl?.takeIf { resolved.live != null }?.let(::PlaybackSource)
        }
    }

    private companion object {
        const val MAX_AGE_MS = 20_000L
    }
}
