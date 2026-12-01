package io.rudione.chatone.platform.kick.channel

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.channel.ChannelLink
import io.rudione.chatone.domain.platform.channel.ChannelLocator

class KickChannelLocator : ChannelLocator {

    override val hosts: Set<String> = setOf(HOST)

    override fun fromName(name: String): ChannelRef? =
        name.trim().removePrefix("@").lowercase()
            .takeIf(SLUG::matches)
            ?.let { ChannelRef(PlatformId.Kick, it) }

    override fun fromLink(link: ChannelLink): ChannelRef? {
        if (link.host != HOST) return null
        val first = link.segment(0)?.lowercase() ?: return null
        val slug = when (first) {
            POPOUT -> link.segment(1)
            in RESERVED -> null
            else -> first
        }
        return slug?.let(::fromName)
    }

    override fun linkOf(channel: ChannelRef): String = "https://kick.com/${channel.slug}"

    private companion object {
        const val HOST = "kick.com"
        const val POPOUT = "popout"
        val SLUG = Regex("[a-z0-9][a-z0-9_-]{0,29}")
        val RESERVED = setOf(
            "browse", "categories", "category", "following", "search", "settings", "dashboard",
            "video", "clips", "terms-of-service", "privacy-policy", "community-guidelines", "dmca-policy",
            "help", "drops", "subscriptions", "messages", "notifications", "api", "emotes"
        )
    }
}
