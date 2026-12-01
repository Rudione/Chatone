package io.rudione.chatone.data.platform.twitch

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.channel.ChannelLink
import io.rudione.chatone.domain.platform.channel.ChannelLocator

class TwitchChannelLocator : ChannelLocator {

    override val hosts: Set<String> = setOf(MAIN_HOST, PLAYER_HOST)

    override fun fromName(name: String): ChannelRef? =
        name.trim().removePrefix("#").removePrefix("@").lowercase()
            .takeIf(LOGIN::matches)
            ?.let(ChannelRef::twitch)

    override fun fromLink(link: ChannelLink): ChannelRef? {
        val login = when (link.host) {
            PLAYER_HOST -> link.query["channel"]
            MAIN_HOST -> {
                val first = link.segment(0)?.lowercase() ?: return null
                when {
                    first in NESTED_PREFIXES -> link.segment(1)
                    first in RESERVED -> null
                    else -> first
                }
            }
            else -> null
        }
        return login?.let(::fromName)
    }

    override fun linkOf(channel: ChannelRef): String = "https://www.twitch.tv/${channel.slug}"

    private companion object {
        const val MAIN_HOST = "twitch.tv"
        const val PLAYER_HOST = "player.twitch.tv"
        val LOGIN = Regex("[a-z0-9_]{1,25}")
        val NESTED_PREFIXES = setOf("popout", "embed", "moderator")
        val RESERVED = setOf(
            "directory", "videos", "settings", "subscriptions", "inventory", "downloads",
            "jobs", "p", "search", "wallet", "drops", "friends", "messages", "turbo", "prime"
        )
    }
}
