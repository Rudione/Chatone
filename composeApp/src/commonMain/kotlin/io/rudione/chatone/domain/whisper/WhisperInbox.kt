package io.rudione.chatone.domain.whisper

import io.rudione.chatone.domain.model.WhisperConversation
import io.rudione.chatone.domain.model.WhisperMessage
import kotlin.math.abs

object WhisperInbox {

    private const val MATCH_WINDOW_MS = 120_000L
    private const val MAX_MESSAGES = 200

    fun threadIdOf(selfId: String, peerId: String): String {
        val ordered = listOf(selfId, peerId).sortedWith(compareBy<String>({
            it.toLongOrNull() ?: Long.MAX_VALUE
        }, { it }))
        return ordered.joinToString("_")
    }

    fun applyThreads(
        current: List<WhisperConversation>,
        threads: List<WhisperThread>,
        activeUserId: String?
    ): List<WhisperConversation> {
        if (threads.isEmpty()) return current
        val byUser = LinkedHashMap<String, WhisperConversation>()
        current.forEach { byUser[it.userId] = it }
        threads.forEach { thread ->
            val peer = thread.peer
            val base = byUser[peer.id] ?: WhisperConversation(
                userId = peer.id,
                username = peer.login,
                displayName = peer.displayName.ifBlank { peer.login }
            )
            byUser[peer.id] = base.copy(
                username = base.username.ifBlank { peer.login },
                displayName = base.displayName.ifBlank { peer.displayName.ifBlank { peer.login } },
                avatarUrl = peer.avatarUrl.ifBlank { base.avatarUrl },
                color = base.color ?: peer.color,
                messages = mergeMessages(base.messages, thread.messages),
                unreadCount = if (peer.id == activeUserId) 0 else thread.unreadCount + unseenLocally(
                    base.messages,
                    thread.messages
                )
            )
        }
        return byUser.values.sortedByDescending { it.lastMessage?.timestamp ?: 0L }
    }

    fun mergeMessages(
        local: List<WhisperMessage>,
        remote: List<WhisperMessage>
    ): List<WhisperMessage> {
        if (remote.isEmpty()) return local
        val remoteIds = remote.mapTo(HashSet()) { it.id }
        val keptLocal = local.filter { message ->
            message.id !in remoteIds && remote.none {
                same(
                    message,
                    it
                )
            }
        }
        return (keptLocal + remote).sortedBy { it.timestamp }.takeLast(MAX_MESSAGES)
    }

    private fun unseenLocally(local: List<WhisperMessage>, remote: List<WhisperMessage>): Int {
        val newestRemote = remote.maxOfOrNull { it.timestamp } ?: return 0
        return local.count { message ->
            !message.isOwn && message.timestamp > newestRemote && remote.none { same(message, it) }
        }
    }

    private fun same(a: WhisperMessage, b: WhisperMessage): Boolean =
        a.isOwn == b.isOwn && a.text.trim() == b.text.trim() && abs(a.timestamp - b.timestamp) <= MATCH_WINDOW_MS
}
