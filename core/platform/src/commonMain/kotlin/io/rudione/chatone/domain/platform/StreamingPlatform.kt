package io.rudione.chatone.domain.platform

import io.rudione.chatone.domain.platform.auth.AccountAuthenticator
import io.rudione.chatone.domain.platform.channel.ChannelDirectory
import io.rudione.chatone.domain.platform.channel.ChannelLocator
import io.rudione.chatone.domain.platform.chat.ChatGateway
import io.rudione.chatone.domain.platform.chat.ChatSender
import io.rudione.chatone.domain.platform.moderation.ChatModeration
import io.rudione.chatone.domain.platform.rewards.ChannelRewards
import io.rudione.chatone.domain.platform.emote.EmoteCatalog
import io.rudione.chatone.domain.platform.playback.PlaybackLocator

interface StreamingPlatform {
    val descriptor: PlatformDescriptor
    val locator: ChannelLocator
    val directory: ChannelDirectory?
    val chat: ChatGateway?
    val playback: PlaybackLocator?
    val emotes: EmoteCatalog?
    val auth: AccountAuthenticator?
    val sender: ChatSender?
    val moderation: ChatModeration?
    val rewards: ChannelRewards?
}
