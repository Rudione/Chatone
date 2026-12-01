package io.rudione.chatone.domain.platform.chat

data class ChatModes(
    val slowSeconds: Int? = null,
    val followersOnlyMinutes: Int? = null,
    val subscribersOnly: Boolean = false,
    val emotesOnly: Boolean = false
)
