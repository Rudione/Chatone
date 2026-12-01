package io.rudione.chatone.platform.kick.channel

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.channel.ChannelDirectory
import io.rudione.chatone.domain.platform.channel.ChannelProfile
import io.rudione.chatone.domain.platform.map
import io.rudione.chatone.platform.kick.KickIds

internal class KickChannelDirectory(private val resolver: KickChannelResolver) : ChannelDirectory {

    override suspend fun profile(channel: ChannelRef): PlatformOutcome<ChannelProfile> {
        if (channel.platform != PlatformId.Kick) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        return resolver.resolve(channel.slug, PROFILE_MAX_AGE_MS).map { resolved ->
            ChannelProfile(
                channel = resolved.ref,
                platformUserId = KickIds.user(resolved.userId),
                displayName = resolved.displayName,
                avatarUrl = resolved.avatarUrl,
                live = resolved.live
            )
        }
    }

    private companion object {
        const val PROFILE_MAX_AGE_MS = 60_000L
    }
}
