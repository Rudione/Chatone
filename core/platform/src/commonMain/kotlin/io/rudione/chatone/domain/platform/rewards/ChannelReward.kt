package io.rudione.chatone.domain.platform.rewards

data class ChannelReward(
    val id: String,
    val title: String,
    val description: String,
    val cost: Long,
    val backgroundColor: Long?,
    val enabled: Boolean,
    val paused: Boolean,
    val inputRequired: Boolean,
    val skipQueue: Boolean,
    val manageable: Boolean
)

data class RewardDraft(
    val title: String,
    val cost: Long,
    val description: String = "",
    val backgroundColor: Long? = null,
    val enabled: Boolean = true,
    val paused: Boolean = false,
    val inputRequired: Boolean = false,
    val skipQueue: Boolean = false
)
