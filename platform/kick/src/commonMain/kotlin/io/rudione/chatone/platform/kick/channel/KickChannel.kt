package io.rudione.chatone.platform.kick.channel

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.channel.LiveInfo
import io.rudione.chatone.domain.platform.chat.ChatModes
import io.rudione.chatone.platform.kick.realtime.KickTopics

internal data class KickChannel(
    val ref: ChannelRef,
    val channelId: Long,
    val userId: Long,
    val roomId: Long,
    val displayName: String,
    val avatarUrl: String,
    val subscriberBadges: List<KickSubscriberBadge>,
    val modes: ChatModes,
    val live: LiveInfo?,
    val playbackUrl: String? = null
) {
    val topics: Set<String> = KickTopics.forChannel(roomId, channelId)

    fun subscriberBadgeFor(months: Int): String? =
        subscriberBadges.lastOrNull { it.months <= months.coerceAtLeast(1) }?.imageUrl
}

internal data class KickSubscriberBadge(val months: Int, val imageUrl: String)
