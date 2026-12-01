package io.rudione.chatone.domain.platform.rewards

import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.platform.PlatformOutcome

interface ChannelRewards {
    val maxResolveBatch: Int

    suspend fun rewards(owner: AccountRef): PlatformOutcome<List<ChannelReward>>

    suspend fun pending(owner: AccountRef, rewardId: String?, cursor: String?): PlatformOutcome<RedemptionPage>

    suspend fun resolve(owner: AccountRef, redemptionIds: List<String>, accept: Boolean): PlatformOutcome<Set<String>>

    suspend fun create(owner: AccountRef, draft: RewardDraft): PlatformOutcome<ChannelReward>

    suspend fun update(owner: AccountRef, rewardId: String, draft: RewardDraft): PlatformOutcome<ChannelReward>

    suspend fun delete(owner: AccountRef, rewardId: String): PlatformOutcome<Unit>
}
