package io.rudione.chatone.data.remote

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.rudione.chatone.domain.unban.BanRecord
import io.rudione.chatone.domain.unban.HistoryPage
import io.rudione.chatone.domain.unban.ModeratorComment
import io.rudione.chatone.domain.unban.UnbanException
import io.rudione.chatone.domain.unban.UnbanFailure
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.domain.unban.UnbanRequestPage
import io.rudione.chatone.domain.unban.UnbanRequestStatus
import io.rudione.chatone.util.Result
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Instant

class UnbanRequestsApi(
    private val httpClient: HttpClient,
    private val clientId: String,
    private val gql: ViewerGqlTransport
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun list(
        token: String,
        channelId: String,
        moderatorId: String,
        status: UnbanRequestStatus,
        cursor: String?
    ): Result<UnbanRequestPage> = helix("list unban requests") {
        httpClient.get("$HELIX/moderation/unban_requests") {
            auth(token)
            parameter("broadcaster_id", channelId)
            parameter("moderator_id", moderatorId)
            parameter("status", status.name.lowercase())
            parameter("first", PAGE_SIZE)
            if (!cursor.isNullOrBlank()) parameter("after", cursor)
        }
    }.map { root ->
        UnbanRequestPage(
            requests = root.arr("data").objects().mapNotNull { requestOf(it, channelId) },
            cursor = root.obj("pagination")?.str("cursor")?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun resolveWithHelix(
        token: String,
        channelId: String,
        moderatorId: String,
        requestId: String,
        approve: Boolean,
        note: String?
    ): Result<Unit> = helix("resolve unban request") {
        httpClient.patch("$HELIX/moderation/unban_requests") {
            auth(token)
            parameter("broadcaster_id", channelId)
            parameter("moderator_id", moderatorId)
            parameter("unban_request_id", requestId)
            parameter("status", if (approve) "approved" else "denied")
            if (!note.isNullOrBlank()) parameter("resolution_text", note.take(MAX_NOTE))
        }
    }.map { }

    suspend fun banOf(token: String, channelId: String, userId: String): Result<BanRecord?> = helix("read ban") {
        httpClient.get("$HELIX/moderation/banned") {
            auth(token)
            parameter("broadcaster_id", channelId)
            parameter("user_id", userId)
        }
    }.map { root ->
        root.arr("data").objects().firstOrNull()?.let { ban ->
            BanRecord(
                reason = ban.str("reason")?.takeIf { it.isNotBlank() },
                bannedAtMs = epochOf(ban.str("created_at")),
                moderatorName = ban.str("moderator_name") ?: ban.str("moderator_login"),
                expiresAtMs = epochOf(ban.str("expires_at"))
            )
        }
    }

    suspend fun resolveWithGql(token: String, requestId: String, approve: Boolean, note: String?): Result<Unit> {
        val field = if (approve) "approveUnbanRequest" else "denyUnbanRequest"
        val input = if (approve) "ApproveUnbanRequestInput" else "DenyUnbanRequestInput"
        val query = "mutation ChatoneResolveUnban(\$input: $input!) { $field(input: \$input) { unbanRequest { id status } error { code } } }"
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("id", requestId)
                if (note.isNullOrBlank()) put("resolverMessage", JsonNull) else put("resolverMessage", note.take(MAX_NOTE))
            }
        }
        return when (val reply = gql.signedIn(token, query, variables)) {
            is GqlReply.Data -> {
                val payload = reply.data.obj(field)
                val code = payload?.obj("error")?.str("code")
                when {
                    code != null -> Result.Error(UnbanException(failureOf(code), code))
                    payload?.obj("unbanRequest")?.str("id") != requestId ->
                        Result.Error(UnbanException(UnbanFailure.UNKNOWN, "Twitch did not confirm"))
                    else -> Result.Success(Unit)
                }
            }
            is GqlReply.Rejected -> Result.Error(UnbanException(failureOf(reply.message), reply.message))
            GqlReply.Unreachable -> Result.Error(UnbanException(UnbanFailure.NETWORK, null))
        }
    }

    suspend fun comments(token: String, channelId: String, userId: String, cursor: String?): Result<HistoryPage<ModeratorComment>> {
        val query = "query ChatoneModComments(\$channelID: ID!, \$targetID: ID!, \$cursor: Cursor) { " +
            "viewerCardModLogs(channelID: \$channelID, targetID: \$targetID) { comments(first: 50, after: \$cursor) { " +
            "__typename ... on ModLogsCommentConnection { edges { cursor node { id timestamp text author { login displayName chatColor } } } pageInfo { hasNextPage } } " +
            "... on ModLogsCommentsError { code } } } }"
        val variables = buildJsonObject {
            put("channelID", channelId)
            put("targetID", userId)
            if (cursor.isNullOrBlank()) put("cursor", JsonNull) else put("cursor", cursor)
        }
        return when (val reply = gql.signedIn(token, query, variables)) {
            is GqlReply.Data -> {
                val connection = reply.data.obj("viewerCardModLogs")?.obj("comments")
                    ?: return Result.Success(HistoryPage(emptyList(), null, false))
                connection.str("code")?.let { return Result.Error(UnbanException(failureOf(it), it)) }
                val edges = connection.arr("edges").objects()
                Result.Success(
                    HistoryPage(
                        items = edges.mapNotNull { edge -> edge.obj("node")?.let(::commentOf) },
                        cursor = edges.lastOrNull()?.str("cursor"),
                        hasMore = connection.obj("pageInfo")?.bool("hasNextPage") == true
                    )
                )
            }
            is GqlReply.Rejected -> Result.Error(UnbanException(failureOf(reply.message), reply.message))
            GqlReply.Unreachable -> Result.Error(UnbanException(UnbanFailure.NETWORK, null))
        }
    }

    suspend fun addComment(token: String, channelId: String, userId: String, text: String): Result<ModeratorComment> {
        val query = "mutation ChatoneAddModComment(\$input: CreateModeratorCommentInput!) { createModeratorComment(input: \$input) { " +
            "comment { id timestamp text author { login displayName chatColor } } } }"
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("channelID", channelId)
                put("targetID", userId)
                put("text", text.take(MAX_NOTE))
                put("isShareable", false)
            }
        }
        return when (val reply = gql.signedIn(token, query, variables)) {
            is GqlReply.Data -> reply.data.obj("createModeratorComment")?.obj("comment")?.let(::commentOf)
                ?.let { Result.Success(it) }
                ?: Result.Error(UnbanException(UnbanFailure.UNKNOWN, "Twitch did not return the comment"))
            is GqlReply.Rejected -> Result.Error(UnbanException(failureOf(reply.message), reply.message))
            GqlReply.Unreachable -> Result.Error(UnbanException(UnbanFailure.NETWORK, null))
        }
    }

    private fun requestOf(item: JsonObject, channelId: String): UnbanRequest? {
        val id = item.str("id")?.takeIf { it.isNotBlank() } ?: return null
        val userId = item.str("user_id")?.takeIf { it.isNotBlank() } ?: return null
        return UnbanRequest(
            id = id,
            channelId = item.str("broadcaster_id") ?: channelId,
            userId = userId,
            userLogin = item.str("user_login").orEmpty(),
            userName = item.str("user_name").orEmpty(),
            text = item.str("text").orEmpty(),
            status = UnbanRequestStatus.of(item.str("status")),
            createdAtMs = epochOf(item.str("created_at")) ?: 0L,
            resolvedAtMs = epochOf(item.str("resolved_at")),
            resolverName = item.str("moderator_name")?.takeIf { it.isNotBlank() },
            resolutionText = item.str("resolution_text")?.takeIf { it.isNotBlank() }
        )
    }

    private fun commentOf(node: JsonObject): ModeratorComment? {
        val id = node.str("id") ?: return null
        val author = node.obj("author")
        return ModeratorComment(
            id = id,
            authorName = author?.str("displayName") ?: author?.str("login").orEmpty(),
            authorColor = author?.str("chatColor"),
            text = node.str("text").orEmpty(),
            createdAtMs = epochOf(node.str("timestamp"))
        )
    }

    private suspend fun helix(action: String, call: suspend () -> HttpResponse): Result<JsonObject> = try {
        val response = call()
        val body = response.bodyAsText()
        if (response.status.isSuccess()) {
            Result.Success(runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: JsonObject(emptyMap()))
        } else {
            val message = runCatching { (json.parseToJsonElement(body) as? JsonObject)?.str("message") }.getOrNull()
            Napier.w("Failed to $action: ${response.status.value} $message", tag = TAG)
            val failure = when (response.status.value) {
                401, 403 -> UnbanFailure.NO_ACCESS
                400, 409 -> UnbanFailure.ALREADY_RESOLVED.takeIf { message?.contains("resolved", ignoreCase = true) == true }
                    ?: UnbanFailure.UNKNOWN
                else -> UnbanFailure.UNKNOWN
            }
            Result.Error(UnbanException(failure, message ?: "HTTP ${response.status.value}"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Failed to $action: ${e.message}", tag = TAG)
        Result.Error(UnbanException(UnbanFailure.NETWORK, e.message))
    }

    private fun HttpRequestBuilder.auth(token: String) {
        header("Authorization", "Bearer $token")
        header("Client-Id", clientId)
    }

    private inline fun <T, R> Result<T>.map(transform: (T) -> R): Result<R> = when (this) {
        is Result.Success -> Result.Success(transform(data))
        is Result.Error -> this
        Result.Loading -> Result.Loading
    }

    companion object {
        private const val TAG = "UnbanRequestsApi"
        private const val HELIX = "https://api.twitch.tv/helix"
        private const val PAGE_SIZE = 50
        private const val MAX_NOTE = 500

        internal fun epochOf(iso: String?): Long? =
            iso?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }

        internal fun failureOf(code: String?): UnbanFailure {
            val upper = code?.uppercase().orEmpty()
            return when {
                "RESOLVED" in upper || "NOT_PENDING" in upper -> UnbanFailure.ALREADY_RESOLVED
                listOf("FORBIDDEN", "UNAUTHORIZED", "PERMISSION", "NOT_AUTHORIZED").any { it in upper } -> UnbanFailure.NO_ACCESS
                else -> UnbanFailure.UNKNOWN
            }
        }
    }
}
