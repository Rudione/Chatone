package io.rudione.chatone.data.remote

import io.rudione.chatone.domain.model.WhisperMessage
import io.rudione.chatone.domain.whisper.WhisperPeer
import io.rudione.chatone.domain.whisper.WhisperThread
import io.rudione.chatone.util.Result
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

class WhisperThreadsException(message: String?) : Exception(message)

class WhisperThreadsApi(private val gql: ViewerGqlTransport) {

    suspend fun threads(token: String, selfId: String, limit: Int = THREADS_LIMIT): Result<List<WhisperThread>> {
        val variables = buildJsonObject { put("first", limit) }
        return request(THREADS_QUERY, variables, token) { data ->
            val user = data.obj("currentUser") ?: return@request null
            if (user.str("id")?.let { it != selfId } == true) return@request null
            user.obj("whisperThreads")?.arr("edges")?.objects().orEmpty().mapNotNull { edge ->
                edge.obj("node")?.let { threadOf(it, selfId, withMessages = false) }
            }
        }
    }

    suspend fun thread(token: String, threadId: String, selfId: String, limit: Int = MESSAGES_LIMIT): Result<WhisperThread> {
        val variables = buildJsonObject {
            put("id", threadId)
            put("first", limit)
        }
        return request(THREAD_QUERY, variables, token) { data ->
            data.obj("whisperThread")?.let { threadOf(it, selfId, withMessages = true) }
        }
    }

    suspend fun markRead(token: String, threadId: String, lastMessageId: String): Result<Int> {
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("threadID", threadId)
                put("lastReadMessageID", lastMessageId)
            }
        }
        return request(MARK_READ_MUTATION, variables, token) { data ->
            data.obj("updateWhisperThread")?.obj("thread")?.int("unreadMessagesCount") ?: 0
        }
    }

    private suspend fun <T> request(query: String, variables: JsonObject, token: String, parse: (JsonObject) -> T?): Result<T> =
        when (val reply = gql.signedIn(token, query, variables)) {
            is GqlReply.Data -> parse(reply.data)?.let { Result.Success(it) } ?: Result.Error(WhisperThreadsException("no whisper data"))
            is GqlReply.Rejected -> Result.Error(WhisperThreadsException(reply.message))
            GqlReply.Unreachable -> Result.Error(WhisperThreadsException(null))
        }

    private fun threadOf(node: JsonObject, selfId: String, withMessages: Boolean): WhisperThread? {
        val id = node.str("id") ?: return null
        if (node.bool("isArchived")) return null
        val participants = node.arr("participants").objects()
        val peerNode = participants.firstOrNull { it.str("id") != selfId } ?: return null
        val peer = WhisperPeer(
            id = peerNode.str("id") ?: return null,
            login = peerNode.str("login").orEmpty(),
            displayName = peerNode.str("displayName").orEmpty(),
            avatarUrl = peerNode.str("profileImageURL").orEmpty(),
            color = peerNode.str("chatColor")?.takeIf { it.isNotBlank() }
        )
        val self = participants.firstOrNull { it.str("id") == selfId }
        val nodes = if (withMessages) {
            node.obj("messages")?.arr("edges")?.objects().orEmpty().mapNotNull { it.obj("node") }
        } else {
            listOfNotNull(node.obj("lastMessage"))
        }
        val last = node.obj("lastMessage")
        return WhisperThread(
            id = id,
            peer = peer,
            unreadCount = (node.int("unreadMessagesCount") ?: 0).coerceAtLeast(0),
            lastMessageId = last?.str("id") ?: nodes.maxByOrNull { sentAtOf(it) ?: 0L }?.str("id"),
            messages = nodes.mapNotNull { messageOf(it, peer, self, selfId) }
        )
    }

    private fun messageOf(node: JsonObject, peer: WhisperPeer, self: JsonObject?, selfId: String): WhisperMessage? {
        val id = node.str("id") ?: return null
        if (node.str("deletedAt") != null) return null
        val text = node.obj("content")?.str("content")?.takeIf { it.isNotBlank() } ?: return null
        val sentAt = sentAtOf(node) ?: return null
        val own = node.obj("from")?.str("id") == selfId
        return WhisperMessage(
            id = "$REMOTE_PREFIX$id",
            fromUserId = if (own) selfId else peer.id,
            fromUsername = if (own) self?.str("login").orEmpty() else peer.login,
            fromDisplayName = if (own) self?.str("displayName").orEmpty() else peer.displayName,
            fromColor = if (own) self?.str("chatColor") else peer.color,
            fromAvatarUrl = if (own) self?.str("profileImageURL").orEmpty() else peer.avatarUrl,
            text = text,
            timestamp = sentAt,
            isOwn = own
        )
    }

    private fun sentAtOf(node: JsonObject): Long? = UnbanRequestsApi.epochOf(node.str("sentAt"))

    private companion object {
        const val REMOTE_PREFIX = "tw_"
        const val THREADS_LIMIT = 20
        const val MESSAGES_LIMIT = 50

        const val PARTICIPANT = "participants { id login displayName profileImageURL(width: 70) chatColor }"
        const val MESSAGE = "id from { id } content { content } sentAt deletedAt"

        val THREADS_QUERY = """
            query ChatoneWhisperThreads(${'$'}first: Int) {
              currentUser {
                id
                whisperThreads(first: ${'$'}first) {
                  edges { node { id unreadMessagesCount isArchived $PARTICIPANT lastMessage { $MESSAGE } } }
                }
              }
            }
        """.trimIndent()

        val THREAD_QUERY = """
            query ChatoneWhisperThread(${'$'}id: ID!, ${'$'}first: Int) {
              whisperThread(id: ${'$'}id) {
                id unreadMessagesCount isArchived $PARTICIPANT
                lastMessage { $MESSAGE }
                messages(first: ${'$'}first) { edges { node { $MESSAGE } } }
              }
            }
        """.trimIndent()

        const val MARK_READ_MUTATION =
            "mutation ChatoneWhisperRead(\$input: UpdateWhisperThreadInput!) { updateWhisperThread(input: \$input) { thread { id unreadMessagesCount } } }"
    }
}
