package io.rudione.chatone.domain.platform.emote

data class PlatformEmote(
    val id: String,
    val code: String,
    val imageUrl: String,
    val subscribersOnly: Boolean = false
)

data class PlatformEmotes(
    val channel: List<PlatformEmote>,
    val global: List<PlatformEmote>
)
