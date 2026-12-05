package io.rudione.chatone.domain.follow

import io.rudione.chatone.domain.model.PlatformId

class FollowedChannelsSources(private val byPlatform: Map<PlatformId, FollowedChannelsSource>) {
    operator fun get(platform: PlatformId): FollowedChannelsSource? = byPlatform[platform]
}
