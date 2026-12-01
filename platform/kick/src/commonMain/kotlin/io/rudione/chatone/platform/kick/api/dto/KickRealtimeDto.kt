package io.rudione.chatone.platform.kick.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class KickConnectionResponseDto(val data: KickConnectionDataDto? = null)

@Serializable
internal data class KickConnectionDataDto(val connections: List<KickConnectionDto> = emptyList())

@Serializable
internal data class KickConnectionDto(
    val provider: String = "",
    val credentials: KickCredentialsDto? = null
)

@Serializable
internal data class KickCredentialsDto(
    val url: String? = null,
    @SerialName("app_key") val appKey: String? = null,
    val cluster: String? = null
)

@Serializable
internal data class KickRealtimeTokenResponseDto(val data: KickRealtimeTokenDto? = null)

@Serializable
internal data class KickRealtimeTokenDto(val token: String = "")
