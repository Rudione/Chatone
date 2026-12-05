package io.rudione.chatone.domain.whisper

import io.rudione.chatone.domain.model.WhisperMessage

data class WhisperPeer(
    val id: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String,
    val color: String?
)

data class WhisperThread(
    val id: String,
    val peer: WhisperPeer,
    val unreadCount: Int,
    val lastMessageId: String?,
    val messages: List<WhisperMessage>
)
