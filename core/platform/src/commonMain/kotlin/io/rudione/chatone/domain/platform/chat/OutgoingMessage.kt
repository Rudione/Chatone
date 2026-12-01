package io.rudione.chatone.domain.platform.chat

class OutgoingMessage(
    val text: String,
    val replyToMessageId: String? = null,
    val emoteIds: Map<String, String> = emptyMap(),
    val privileged: Boolean = false
) {
    fun isWithin(limit: Int): Boolean = text.isNotBlank() && text.length <= limit

    override fun toString(): String = "OutgoingMessage(length=${text.length}, reply=${replyToMessageId != null})"
}
