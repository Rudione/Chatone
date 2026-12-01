package io.rudione.chatone.domain.platform.channel

import io.rudione.chatone.domain.model.ChannelRef

data class ChannelProfile(
    val channel: ChannelRef,
    val platformUserId: String,
    val displayName: String,
    val avatarUrl: String,
    val live: LiveInfo?
)

data class LiveInfo(
    val title: String,
    val category: String,
    val viewerCount: Int,
    val startedAtMs: Long?
)
