package io.rudione.chatone.presentation.chat.platform

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.channel.ChannelProfile
import io.rudione.chatone.domain.platform.chat.ChatConnectionState
import io.rudione.chatone.domain.platform.chat.ChatEvent
import io.rudione.chatone.domain.platform.emote.PlatformEmotes

internal interface PlatformChatListener {
    fun onUnavailable(channel: ChannelRef)
    suspend fun onProfile(channel: ChannelRef, profile: ChannelProfile?)
    suspend fun onEmotes(channel: ChannelRef, emotes: PlatformEmotes)
    fun onState(channel: ChannelRef, state: ChatConnectionState)
    suspend fun onEvent(channel: ChannelRef, event: ChatEvent)
}
