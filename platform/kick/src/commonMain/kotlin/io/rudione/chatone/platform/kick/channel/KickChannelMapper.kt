package io.rudione.chatone.platform.kick.channel

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.channel.LiveInfo
import io.rudione.chatone.domain.platform.chat.ChatModes
import io.rudione.chatone.platform.kick.KickUrls
import io.rudione.chatone.platform.kick.api.dto.KickChannelDto
import io.rudione.chatone.platform.kick.api.dto.KickChatroomDto
import io.rudione.chatone.platform.kick.api.dto.KickLivestreamDto
import io.rudione.chatone.platform.kick.chat.KickText
import kotlin.time.Instant

internal object KickChannelMapper {
    private const val MAX_BADGES = 32
    private const val MAX_NAME = 40
    private const val MAX_TITLE = 300
    private val SLUG = Regex("[a-z0-9][a-z0-9_-]{0,29}")

    fun map(dto: KickChannelDto): KickChannel? {
        val slug = dto.slug.lowercase().takeIf(SLUG::matches) ?: return null
        val roomId = dto.chatroom?.id?.takeIf { it > 0 } ?: return null
        if (dto.id <= 0 || dto.userId <= 0) return null
        return KickChannel(
            ref = ChannelRef(PlatformId.Kick, slug),
            channelId = dto.id,
            userId = dto.userId,
            roomId = roomId,
            displayName = KickText.clean(dto.user?.username.orEmpty(), MAX_NAME).ifEmpty { slug },
            avatarUrl = KickUrls.image(dto.user?.profilePic).orEmpty(),
            subscriberBadges = dto.subscriberBadges.asSequence()
                .take(MAX_BADGES)
                .mapNotNull { badge -> KickUrls.image(badge.badgeImage?.src)?.let { KickSubscriberBadge(badge.months.coerceAtLeast(1), it) } }
                .sortedBy { it.months }
                .toList(),
            modes = dto.chatroom.toModes(),
            live = dto.livestream?.takeIf { it.isLive }?.toLive(),
            playbackUrl = KickUrls.playback(dto.playbackUrl)
        )
    }

    private fun KickChatroomDto.toModes() = ChatModes(
        slowSeconds = messageInterval.takeIf { slowMode && it > 0 },
        followersOnlyMinutes = followingMinDuration.takeIf { followersMode }?.coerceAtLeast(0),
        subscribersOnly = subscribersMode,
        emotesOnly = emotesMode
    )

    private fun KickLivestreamDto.toLive() = LiveInfo(
        title = KickText.clean(sessionTitle, MAX_TITLE),
        category = KickText.clean(categories.firstOrNull()?.name.orEmpty(), MAX_NAME * 2),
        viewerCount = viewerCount.coerceAtLeast(0),
        startedAtMs = startTime?.let(::parseStart)
    )

    private fun parseStart(raw: String): Long? = runCatching {
        Instant.parse(if ('T' in raw) raw else raw.replace(' ', 'T') + "Z").toEpochMilliseconds()
    }.getOrNull()
}
