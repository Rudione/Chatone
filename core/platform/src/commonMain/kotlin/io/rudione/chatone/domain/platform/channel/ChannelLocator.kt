package io.rudione.chatone.domain.platform.channel

import io.rudione.chatone.domain.model.ChannelRef

interface ChannelLocator {
    val hosts: Set<String>

    fun fromName(name: String): ChannelRef?

    fun fromLink(link: ChannelLink): ChannelRef?

    fun linkOf(channel: ChannelRef): String
}
