package io.rudione.chatone.domain.platform

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.channel.ChannelLink

class PlatformRegistry(platforms: List<StreamingPlatform>) {

    val all: List<StreamingPlatform> = platforms.toList()

    private val byId: Map<PlatformId, StreamingPlatform> = all.associateBy { it.descriptor.id }

    private val byHost: Map<String, StreamingPlatform> = buildMap {
        all.forEach { platform ->
            platform.locator.hosts.forEach { host ->
                require(put(host, platform) == null) { "Host $host is claimed twice" }
            }
        }
    }

    init {
        require(byId.size == all.size) { "Platform ids must be unique" }
    }

    val ids: List<PlatformId> get() = all.map { it.descriptor.id }

    operator fun get(id: PlatformId): StreamingPlatform? = byId[id]

    fun descriptorOf(id: PlatformId): PlatformDescriptor? = byId[id]?.descriptor

    fun locate(input: String, fallback: PlatformId): ChannelRef? {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.length > ChannelLink.MAX_INPUT_LENGTH) return null
        val link = ChannelLink.parse(trimmed)
        if (link != null) return byHost[link.host]?.locator?.fromLink(link)
        return byId[fallback]?.locator?.fromName(trimmed)
    }

    fun linkOf(channel: ChannelRef): String? = byId[channel.platform]?.locator?.linkOf(channel)
}
