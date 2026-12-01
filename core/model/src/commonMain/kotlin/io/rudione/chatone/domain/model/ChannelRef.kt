package io.rudione.chatone.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class ChannelRef(val platform: PlatformId, val slug: String) {
    init {
        require(RefKeys.isValidPart(slug, MAX_SLUG_LENGTH)) { "Invalid channel slug" }
    }

    @Transient
    val key: String = if (platform == PlatformId.Twitch) slug else "${platform.value}${RefKeys.SEPARATOR}$slug"

    companion object {
        const val MAX_SLUG_LENGTH = 100

        fun twitch(login: String): ChannelRef = ChannelRef(PlatformId.Twitch, login)

        fun isTwitchKey(key: String): Boolean = platformOfKey(key) == PlatformId.Twitch

        fun platformOfKey(key: String): PlatformId {
            val index = key.indexOf(RefKeys.SEPARATOR)
            if (index <= 0) return PlatformId.Twitch
            return PlatformId.parse(key.substring(0, index)) ?: PlatformId.Twitch
        }

        fun fromKey(key: String): ChannelRef? {
            if (RefKeys.SEPARATOR !in key) {
                return key.takeIf { RefKeys.isValidPart(it, MAX_SLUG_LENGTH) }?.let(::twitch)
            }
            val (rawPlatform, slug) = RefKeys.split(key) ?: return null
            val platform = PlatformId.parse(rawPlatform) ?: return null
            if (platform == PlatformId.Twitch) return null
            if (!RefKeys.isValidPart(slug, MAX_SLUG_LENGTH)) return null
            return ChannelRef(platform, slug)
        }
    }
}
