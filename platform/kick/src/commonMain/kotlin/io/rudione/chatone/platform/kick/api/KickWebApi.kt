package io.rudione.chatone.platform.kick.api

import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.failureOrNull
import io.rudione.chatone.domain.platform.map
import io.rudione.chatone.platform.kick.api.dto.KickChannelDto
import io.rudione.chatone.platform.kick.api.dto.KickConnectionResponseDto
import io.rudione.chatone.platform.kick.api.dto.KickEmoteSetDto
import io.rudione.chatone.platform.kick.api.dto.KickHistoryDto
import io.rudione.chatone.platform.kick.api.dto.KickMessageDto
import io.rudione.chatone.platform.kick.api.dto.KickRealtimeTokenResponseDto
import io.rudione.chatone.platform.kick.realtime.RealtimeEndpoint
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal class KickWebApi(private val http: KickHttp) {

    suspend fun channel(slug: String): PlatformOutcome<KickChannelDto> {
        if (!SLUG.matches(slug)) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        val direct = http.get("$SITE/api/v2/channels/$slug", KickChannelDto.serializer(), CHANNEL_MAX_BYTES)
        if (direct.failureOrNull() != PlatformFailure.NotFound || '_' !in slug) return direct
        return http.get("$SITE/api/v2/channels/${slug.replace('_', '-')}", KickChannelDto.serializer(), CHANNEL_MAX_BYTES)
    }

    suspend fun emoteSets(slug: String): PlatformOutcome<List<KickEmoteSetDto>> {
        if (!SLUG.matches(slug)) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        return http.get("$SITE/emotes/$slug", ListSerializer(KickEmoteSetDto.serializer()), EMOTES_MAX_BYTES)
    }

    suspend fun history(channelId: Long): PlatformOutcome<List<KickMessageDto>> {
        if (channelId <= 0) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        return http.get("$WEB/api/v1/chat/$channelId/history", KickHistoryDto.serializer(), HISTORY_MAX_BYTES)
            .map { it.data?.messages.orEmpty() }
    }

    suspend fun realtimeEndpoint(channelId: Long, clientId: String): PlatformOutcome<RealtimeEndpoint> {
        if (channelId <= 0 || !CLIENT_ID.matches(clientId)) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        val body = buildJsonObject {
            putJsonObject("client") {
                put("id", clientId)
                put("type", "web")
            }
            putJsonObject("capabilities") {
                putJsonArray("accepted_providers") {
                    addJsonObject { put("provider", "centrifugo") }
                    addJsonObject { put("provider", "pusher") }
                }
            }
        }
        val response = http.post(
            "$WEB/api/v1/realtime/channels/$channelId/chat/connection",
            body,
            KickConnectionResponseDto.serializer(),
            REALTIME_MAX_BYTES
        )
        return when (response) {
            is PlatformOutcome.Failure -> response
            is PlatformOutcome.Success -> response.value.data?.connections.orEmpty().firstNotNullOfOrNull { connection ->
                val credentials = connection.credentials ?: return@firstNotNullOfOrNull null
                when (connection.provider) {
                    "centrifugo" -> credentials.url?.let(RealtimeEndpoint::centrifugo)
                    "pusher" -> {
                        val key = credentials.appKey ?: return@firstNotNullOfOrNull null
                        val cluster = credentials.cluster ?: return@firstNotNullOfOrNull null
                        RealtimeEndpoint.pusher(key, cluster)
                    }
                    else -> null
                }
            }?.let { PlatformOutcome.Success(it) } ?: PlatformOutcome.Failure(PlatformFailure.Unexpected(NO_ENDPOINT))
        }
    }

    suspend fun realtimeToken(clientId: String): PlatformOutcome<String> {
        if (!CLIENT_ID.matches(clientId)) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        val response = http.post(
            "$WEB/api/v1/realtime/auth/connection",
            buildJsonObject { put("client_id", clientId) },
            KickRealtimeTokenResponseDto.serializer(),
            REALTIME_MAX_BYTES
        )
        return when (response) {
            is PlatformOutcome.Failure -> response
            is PlatformOutcome.Success -> response.value.data?.token
                ?.takeIf { it.isNotBlank() && it.length <= MAX_TOKEN_LENGTH }
                ?.let { PlatformOutcome.Success(it) }
                ?: PlatformOutcome.Failure(PlatformFailure.Unexpected(NO_TOKEN))
        }
    }

    private companion object {
        const val SITE = "https://kick.com"
        const val WEB = "https://web.kick.com"
        const val CHANNEL_MAX_BYTES = 256 * 1024
        const val EMOTES_MAX_BYTES = 1024 * 1024
        const val HISTORY_MAX_BYTES = 512 * 1024
        const val REALTIME_MAX_BYTES = 64 * 1024
        const val MAX_TOKEN_LENGTH = 8 * 1024
        const val NO_ENDPOINT = "no_endpoint"
        const val NO_TOKEN = "no_token"
        val SLUG = Regex("[a-z0-9][a-z0-9_-]{0,29}")
        val CLIENT_ID = Regex("[a-f0-9-]{36}")
    }
}
