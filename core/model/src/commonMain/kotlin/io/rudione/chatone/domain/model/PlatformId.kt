package io.rudione.chatone.domain.model

import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class PlatformId(val value: String) {
    init {
        require(PATTERN.matches(value)) { "Invalid platform id" }
    }

    override fun toString(): String = value

    companion object {
        private val PATTERN = Regex("[a-z][a-z0-9]{1,23}")

        val Twitch = PlatformId("twitch")
        val Kick = PlatformId("kick")
        val YouTube = PlatformId("youtube")
        val TikTok = PlatformId("tiktok")

        fun parse(raw: String): PlatformId? =
            raw.trim().lowercase().takeIf(PATTERN::matches)?.let(::PlatformId)
    }
}
