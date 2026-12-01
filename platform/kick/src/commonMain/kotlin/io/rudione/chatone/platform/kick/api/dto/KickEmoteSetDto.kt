package io.rudione.chatone.platform.kick.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class KickEmoteSetDto(
    val name: String? = null,
    val slug: String? = null,
    val emotes: List<KickEmoteDto> = emptyList()
)

@Serializable
internal data class KickEmoteDto(
    val id: Long = 0,
    val name: String = "",
    @SerialName("subscribers_only") val subscribersOnly: Boolean = false
)
