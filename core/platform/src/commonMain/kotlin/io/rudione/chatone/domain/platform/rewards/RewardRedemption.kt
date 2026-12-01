package io.rudione.chatone.domain.platform.rewards

import io.rudione.chatone.domain.platform.chat.ChatUser

data class RewardRedemption(
    val id: String,
    val rewardId: String,
    val rewardTitle: String,
    val user: ChatUser,
    val input: String?,
    val redeemedAtMs: Long
)

data class RedemptionPage(
    val items: List<RewardRedemption>,
    val cursor: String?
)
