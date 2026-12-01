package io.rudione.chatone.data.platform.twitch

import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformDescriptor
import io.rudione.chatone.domain.platform.auth.AccountAuthenticator
import io.rudione.chatone.domain.platform.chat.ChatSender
import io.rudione.chatone.domain.platform.moderation.ChatModeration
import io.rudione.chatone.domain.platform.rewards.ChannelRewards
import io.rudione.chatone.domain.platform.PlatformFeature
import io.rudione.chatone.domain.platform.StreamingPlatform
import io.rudione.chatone.domain.platform.channel.ChannelDirectory
import io.rudione.chatone.domain.platform.channel.ChannelLocator
import io.rudione.chatone.domain.platform.chat.ChatGateway
import io.rudione.chatone.domain.platform.emote.EmoteCatalog
import io.rudione.chatone.domain.platform.playback.PlaybackLocator

class TwitchPlatform : StreamingPlatform {

    override val descriptor: PlatformDescriptor = PlatformDescriptor(
        id = PlatformId.Twitch,
        displayName = "Twitch",
        brandColor = 0xFF9146FF,
        features = PlatformFeature.entries.toSet(),
        maxMessageLength = 500
    )

    override val locator: ChannelLocator = TwitchChannelLocator()

    override val directory: ChannelDirectory? = null

    override val chat: ChatGateway? = null

    override val playback: PlaybackLocator? = null

    override val emotes: EmoteCatalog? = null

    override val auth: AccountAuthenticator? = null

    override val sender: ChatSender? = null

    override val moderation: ChatModeration? = null

    override val rewards: ChannelRewards? = null
}
