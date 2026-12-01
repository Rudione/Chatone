package io.rudione.chatone.domain.model

val ChatMessage.platform: PlatformId get() = ChannelRef.platformOfKey(channelName)

fun platformOfScopedId(id: String): PlatformId = ChannelRef.platformOfKey(id)
