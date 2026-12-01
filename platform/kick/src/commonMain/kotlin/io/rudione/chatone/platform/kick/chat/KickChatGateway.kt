package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.chat.ChatGateway
import io.rudione.chatone.domain.platform.chat.ChatIdentity
import io.rudione.chatone.domain.platform.chat.ChatSession
import io.rudione.chatone.platform.kick.api.KickWebApi
import io.rudione.chatone.platform.kick.channel.KickChannelResolver
import io.rudione.chatone.platform.kick.realtime.KickRealtimeClient
import kotlinx.coroutines.CoroutineScope

internal class KickChatGateway(
    private val resolver: KickChannelResolver,
    private val api: KickWebApi,
    private val realtime: KickRealtimeClient,
    private val messages: KickMessageMapper,
    private val events: KickEventMapper,
    private val scope: CoroutineScope
) : ChatGateway {

    override fun open(channel: ChannelRef, identity: ChatIdentity, includeHistory: Boolean): ChatSession {
        require(channel.platform == PlatformId.Kick) { "Not a Kick channel" }
        return KickChatSession(channel, identity, resolver, api, realtime, messages, events, scope, includeHistory)
    }
}
