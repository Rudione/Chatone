package io.rudione.chatone.data.platform.rewards

import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.rewards.ChannelRewards

internal class RewardOwner(val account: AccountRef, val rewards: ChannelRewards)

internal fun PlatformRegistry.rewardOwner(accounts: PlatformAccountRepository, channelId: String): RewardOwner? {
    if (ChannelRef.isTwitchKey(channelId)) return null
    val platform = ChannelRef.platformOfKey(channelId)
    val rewards = this[platform]?.rewards ?: return null
    val owner = accounts.active.value[platform]?.takeIf { it.key == channelId } ?: return null
    return RewardOwner(owner, rewards)
}
