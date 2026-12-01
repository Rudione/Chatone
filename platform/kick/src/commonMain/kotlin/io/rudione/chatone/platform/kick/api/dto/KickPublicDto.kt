package io.rudione.chatone.platform.kick.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class KickSendResultDto(val data: KickSendDataDto? = null)

@Serializable
internal data class KickSendDataDto(
    @SerialName("is_sent") val isSent: Boolean = false,
    @SerialName("message_id") val messageId: String? = null
)
