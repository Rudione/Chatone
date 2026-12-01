package io.rudione.chatone.platform.kick.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class KickRewardListDto(val data: List<KickRewardDto> = emptyList())

@Serializable
internal data class KickRewardItemDto(val data: KickRewardDto? = null)

@Serializable
internal data class KickRewardDto(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val cost: Long = 0,
    @SerialName("background_color") val backgroundColor: String? = null,
    @SerialName("is_enabled") val isEnabled: Boolean = true,
    @SerialName("is_paused") val isPaused: Boolean = false,
    @SerialName("is_user_input_required") val isUserInputRequired: Boolean = false,
    @SerialName("should_redemptions_skip_request_queue") val skipQueue: Boolean = false,
    @SerialName("can_manage") val canManage: Boolean? = null
)

@Serializable
internal data class KickRedemptionPageDto(
    val data: List<KickRedemptionGroupDto> = emptyList(),
    val pagination: KickPaginationDto? = null
)

@Serializable
internal data class KickPaginationDto(@SerialName("next_cursor") val nextCursor: String? = null)

@Serializable
internal data class KickRedemptionGroupDto(
    val reward: KickRewardDto? = null,
    val redemptions: List<KickRedemptionDto> = emptyList()
)

@Serializable
internal data class KickRedemptionDto(
    val id: String = "",
    @SerialName("redeemed_at") val redeemedAt: String? = null,
    val redeemer: KickRedeemerDto? = null,
    val status: String = "",
    @SerialName("user_input") val userInput: String? = null
)

@Serializable
internal data class KickRedeemerDto(@SerialName("user_id") val userId: Long = 0)

@Serializable
internal data class KickResolveResultDto(val data: List<KickFailedRedemptionDto> = emptyList())

@Serializable
internal data class KickFailedRedemptionDto(val id: String = "", val reason: String = "")
