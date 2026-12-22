package io.rudione.chatone.domain.model

import kotlin.time.Clock

data class WhisperMessage(
    val id: String = "whisper_${Clock.System.now().toEpochMilliseconds()}",
    val fromUserId: String,
    val fromUsername: String,
    val fromDisplayName: String,
    val fromColor: String? = null,
    val fromAvatarUrl: String = "",
    val text: String,
    val timestamp: Long = Clock.System.now().toEpochMilliseconds(),
    val isOwn: Boolean = false
)

data class WhisperConversation(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String = "",
    val color: String? = null,
    val messages: List<WhisperMessage> = emptyList(),
    val unreadCount: Int = 0
) {
    val lastMessage: WhisperMessage? get() = messages.lastOrNull()
}

data class MentionEntry(
    val messageId: String,
    val channelLogin: String,
    val fromUsername: String,
    val fromDisplayName: String,
    val fromColor: String? = null,
    val text: String,
    val timestamp: Long,
    val isRead: Boolean = false
) {
    val key: MentionKey get() = MentionKey(channelLogin, messageId)
}

data class MentionKey(val channelLogin: String, val messageId: String) {
    // Strings are saveable LazyList keys on Android. A length prefix keeps the pair unambiguous.
    val listKey: String get() = "${channelLogin.length}:$channelLogin$messageId"
}
