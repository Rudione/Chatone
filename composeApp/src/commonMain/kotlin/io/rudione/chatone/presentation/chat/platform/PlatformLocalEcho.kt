package io.rudione.chatone.presentation.chat.platform

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.model.PlatformAccount
import io.rudione.chatone.util.chat.plainText

internal object PlatformLocalEcho {
    const val ID_PREFIX = "local_"
    private const val LOOKBACK = 300
    private const val UNMATCHED_WINDOW_MS = 15_000L
    private val SPACES = Regex("\\s+")

    fun build(
        id: String,
        channel: ChannelRef,
        channelId: String,
        selfId: String,
        identity: PlatformAccount?,
        text: String,
        reply: DisplayMessage.PrivMsg?,
        messages: List<DisplayMessage>,
        nowMs: Long
    ): ChatMessage {
        val previous = lastOwn(messages, selfId)
        val login = previous?.username ?: identity?.login.orEmpty()
        return ChatMessage(
            id = id,
            channelId = channelId,
            channelName = channel.key,
            userId = selfId,
            username = login,
            displayName = previous?.displayName ?: identity?.displayName?.takeIf { it.isNotBlank() } ?: login,
            message = text,
            timestamp = nowMs,
            color = previous?.color,
            badges = previous?.badges.orEmpty(),
            isModerator = previous?.isModerator == true,
            isSubscriber = previous?.isSubscriber == true,
            isVip = previous?.isVip == true,
            isBroadcaster = previous?.isBroadcaster == true,
            replyParentMsgId = reply?.id,
            replyParentUserLogin = reply?.username,
            replyParentDisplayName = reply?.displayName,
            replyParentMsgBody = reply?.tokens?.joinToString("") { it.plainText() },
            replyThreadParentMsgId = reply?.let { it.rawMessage?.replyThreadParentMsgId ?: it.id }
        )
    }

    fun indexFor(messages: List<DisplayMessage>, echo: ChatMessage, nowMs: Long): Int {
        if (echo.userId.isEmpty() || echo.id.startsWith(ID_PREFIX)) return -1
        val wanted = normalize(echo.message)
        var sameTextRecent = -1
        var sameText = -1
        var oldestRecent = -1
        val stop = maxOf(0, messages.size - LOOKBACK)
        for (index in messages.lastIndex downTo stop) {
            val message = messages[index] as? DisplayMessage.PrivMsg ?: continue
            if (!message.id.startsWith(ID_PREFIX) || message.userId != echo.userId) continue
            val recent = nowMs - message.timestamp <= UNMATCHED_WINDOW_MS
            val same = normalize(message.rawMessage?.message.orEmpty()) == wanted
            if (same) sameText = index
            if (same && recent) sameTextRecent = index
            if (recent) oldestRecent = index
        }
        return when {
            sameTextRecent >= 0 -> sameTextRecent
            sameText >= 0 -> sameText
            else -> oldestRecent
        }
    }

    private fun lastOwn(messages: List<DisplayMessage>, selfId: String): ChatMessage? {
        val stop = maxOf(0, messages.size - LOOKBACK)
        for (index in messages.lastIndex downTo stop) {
            val message = messages[index] as? DisplayMessage.PrivMsg ?: continue
            if (message.userId == selfId && !message.id.startsWith(ID_PREFIX)) return message.rawMessage
        }
        return null
    }

    private fun normalize(text: String): String = text.trim().replace(SPACES, " ")
}
