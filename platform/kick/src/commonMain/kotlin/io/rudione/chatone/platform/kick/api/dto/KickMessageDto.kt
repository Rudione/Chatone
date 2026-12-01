package io.rudione.chatone.platform.kick.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class KickMessageDto(
    val id: String = "",
    val content: String = "",
    val type: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    val sender: KickSenderDto? = null,
    val metadata: JsonElement? = null
)

@Serializable
internal data class KickSenderDto(
    val id: Long = 0,
    val username: String = "",
    val slug: String = "",
    val identity: KickIdentityDto? = null
)

@Serializable
internal data class KickIdentityDto(
    val color: String? = null,
    val badges: List<KickBadgeDto> = emptyList(),
    @SerialName("badges_v2") val badgesV2: List<KickBadgeV2Dto> = emptyList()
)

@Serializable
internal data class KickBadgeDto(
    val type: String = "",
    val text: String = "",
    val count: Int = 0,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
internal data class KickBadgeV2Dto(
    val name: String = "",
    @SerialName("image_url") val imageUrl: String = "",
    val selected: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0,
    val metadata: JsonObject? = null
)

@Serializable
internal data class KickReplyMetadataDto(
    @SerialName("original_message") val originalMessage: KickOriginalMessageDto? = null,
    @SerialName("original_sender") val originalSender: KickSenderDto? = null
)

@Serializable
internal data class KickOriginalMessageDto(
    val id: String = "",
    val content: String = "",
    @SerialName("thread_parent_id") val threadParentId: String? = null
)

@Serializable
internal data class KickHistoryDto(val data: KickHistoryDataDto? = null)

@Serializable
internal data class KickHistoryDataDto(val messages: List<KickMessageDto> = emptyList())
