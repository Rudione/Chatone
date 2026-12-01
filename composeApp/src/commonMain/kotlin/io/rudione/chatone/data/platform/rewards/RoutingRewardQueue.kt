package io.rudione.chatone.data.platform.rewards

import io.rudione.chatone.data.repository.RewardQueueGateway
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.rewards.QueueOrder
import io.rudione.chatone.domain.rewards.QueueOverview
import io.rudione.chatone.domain.rewards.QueuePage
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.domain.rewards.RewardQueueSignal
import io.rudione.chatone.util.Result
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class RoutingRewardQueue(
    private val twitch: RewardQueueGateway,
    private val platforms: PlatformRewardQueue,
    scope: CoroutineScope
) : RewardQueueGateway {

    override val signals: Flow<RewardQueueSignal> get() = twitch.signals

    override val pendingCounts: StateFlow<Map<String, Int>> =
        combine(twitch.pendingCounts, platforms.pendingCounts) { a, b -> a + b }
            .stateIn(scope, SharingStarted.Eagerly, twitch.pendingCounts.value)

    override suspend fun overview(channelId: String, channelLogin: String): Result<QueueOverview> =
        if (isTwitch(channelId)) twitch.overview(channelId, channelLogin) else platforms.overview(channelId)

    override suspend fun page(channelId: String, channelLogin: String, rewardId: String?, order: QueueOrder, cursor: String?): Result<QueuePage> =
        if (isTwitch(channelId)) twitch.page(channelId, channelLogin, rewardId, order, cursor) else platforms.page(channelId, rewardId, order, cursor)

    override suspend fun resolve(channelId: String, ids: Collection<String>, resolution: QueueResolution): Result<Unit> =
        if (isTwitch(channelId)) twitch.resolve(channelId, ids, resolution) else platforms.resolve(channelId, ids, resolution)

    override suspend fun resolveAll(channelId: String, rewardId: String?, resolution: QueueResolution): Result<Unit> =
        if (isTwitch(channelId)) twitch.resolveAll(channelId, rewardId, resolution) else platforms.resolveAll(channelId, rewardId, resolution)

    private fun isTwitch(channelId: String): Boolean = ChannelRef.isTwitchKey(channelId)
}
