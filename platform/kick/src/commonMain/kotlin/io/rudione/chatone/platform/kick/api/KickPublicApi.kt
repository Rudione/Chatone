package io.rudione.chatone.platform.kick.api

import io.ktor.http.HttpMethod
import io.ktor.http.encodeURLPathPart
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.platform.kick.api.dto.KickSendResultDto
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class KickPublicApi(private val http: KickHttp) {

    suspend fun sendChat(token: String, broadcasterUserId: Long, content: String, replyTo: String?): PlatformOutcome<Unit> {
        val body = buildJsonObject {
            put("broadcaster_user_id", broadcasterUserId)
            put("content", content)
            put("type", "user")
            replyTo?.let { put("reply_to_message_id", it) }
        }
        return when (val result = http.post("$BASE/chat", body, KickSendResultDto.serializer(), SEND_MAX_BYTES, bearer = token)) {
            is PlatformOutcome.Failure -> result
            is PlatformOutcome.Success ->
                if (result.value.data?.isSent == true) PlatformOutcome.Success(Unit)
                else PlatformOutcome.Failure(PlatformFailure.Unexpected(NOT_SENT))
        }
    }

    suspend fun ban(token: String, broadcasterUserId: Long, userId: Long, durationMinutes: Int?, reason: String?): PlatformOutcome<Unit> {
        val body = buildJsonObject {
            put("broadcaster_user_id", broadcasterUserId)
            put("user_id", userId)
            durationMinutes?.let { put("duration", it) }
            reason?.let { put("reason", it) }
        }
        return http.call(HttpMethod.Post, "$BASE/moderation/bans", body, token)
    }

    suspend fun unban(token: String, broadcasterUserId: Long, userId: Long): PlatformOutcome<Unit> {
        val body = buildJsonObject {
            put("broadcaster_user_id", broadcasterUserId)
            put("user_id", userId)
        }
        return http.call(HttpMethod.Delete, "$BASE/moderation/bans", body, token)
    }

    suspend fun deleteMessage(token: String, messageId: String): PlatformOutcome<Unit> =
        http.call(HttpMethod.Delete, "$BASE/chat/${messageId.encodeURLPathPart()}", null, token)

    private companion object {
        const val BASE = "https://api.kick.com/public/v1"
        const val SEND_MAX_BYTES = 16 * 1024
        const val NOT_SENT = "not_sent"
    }
}
