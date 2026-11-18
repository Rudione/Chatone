package io.rudione.chatone.data.remote

import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.domain.unban.UnbanRequestSignal
import io.rudione.chatone.domain.unban.UnbanRequestStatus
import kotlinx.serialization.json.JsonObject

object UnbanEventParser {
    const val CREATE = "channel.unban_request.create"
    const val RESOLVE = "channel.unban_request.resolve"
    const val VERSION = "1"

    fun isUnbanType(type: String?): Boolean = type == CREATE || type == RESOLVE

    fun parse(type: String?, event: JsonObject, nowMs: Long): UnbanRequestSignal? {
        val id = event.str("id")?.takeIf { it.isNotBlank() } ?: return null
        val channelId = event.str("broadcaster_user_id")?.takeIf { it.isNotBlank() } ?: return null
        return when (type) {
            CREATE -> {
                val userId = event.str("user_id")?.takeIf { it.isNotBlank() } ?: return null
                UnbanRequestSignal.Created(
                    UnbanRequest(
                        id = id,
                        channelId = channelId,
                        userId = userId,
                        userLogin = event.str("user_login").orEmpty(),
                        userName = event.str("user_name").orEmpty(),
                        text = event.str("text").orEmpty(),
                        status = UnbanRequestStatus.PENDING,
                        createdAtMs = UnbanRequestsApi.epochOf(event.str("created_at")) ?: nowMs
                    )
                )
            }
            RESOLVE -> UnbanRequestSignal.Resolved(
                channelId = channelId,
                requestId = id,
                status = UnbanRequestStatus.of(event.str("status")).takeIf { it.isResolved } ?: UnbanRequestStatus.CANCELED,
                moderatorName = event.str("moderator_name")?.takeIf { it.isNotBlank() }
                    ?: event.str("moderator_login")?.takeIf { it.isNotBlank() },
                resolutionText = event.str("resolution_text")?.takeIf { it.isNotBlank() },
                resolvedAtMs = nowMs
            )
            else -> null
        }
    }
}
