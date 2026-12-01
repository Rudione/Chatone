package io.rudione.chatone.data.platform.rewards

import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.rewards.ChannelReward
import io.rudione.chatone.domain.platform.rewards.RewardDraft

class PlatformRewardManager(
    private val registry: PlatformRegistry,
    private val accounts: PlatformAccountRepository
) {
    fun isAvailable(channelId: String): Boolean = registry.rewardOwner(accounts, channelId) != null

    suspend fun list(channelId: String): PlatformOutcome<List<ChannelReward>> =
        withOwner(channelId) { it.rewards.rewards(it.account) }

    suspend fun create(channelId: String, draft: RewardDraft): PlatformOutcome<ChannelReward> =
        withOwner(channelId) { it.rewards.create(it.account, draft) }

    suspend fun update(channelId: String, rewardId: String, draft: RewardDraft): PlatformOutcome<ChannelReward> =
        withOwner(channelId) { it.rewards.update(it.account, rewardId, draft) }

    suspend fun delete(channelId: String, rewardId: String): PlatformOutcome<Unit> =
        withOwner(channelId) { it.rewards.delete(it.account, rewardId) }

    private suspend fun <T> withOwner(channelId: String, block: suspend (RewardOwner) -> PlatformOutcome<T>): PlatformOutcome<T> {
        val owner = registry.rewardOwner(accounts, channelId) ?: return PlatformOutcome.Failure(PlatformFailure.Forbidden)
        return block(owner)
    }
}
