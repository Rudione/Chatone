package io.rudione.chatone.domain.platform.chat

data class ChatUser(
    val userId: String,
    val login: String,
    val displayName: String,
    val color: String? = null
)
