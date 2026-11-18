package io.rudione.chatone.presentation.rewardqueue

import io.rudione.chatone.base.UIEffect
import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.rewards.QueueFilter
import io.rudione.chatone.domain.rewards.QueueOverview
import io.rudione.chatone.domain.rewards.QueueRedemption
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.domain.rewards.QueueReward
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.text.UiText

data class RewardQueueState(
    val channelId: String,
    val channelLogin: String,
    val overview: QueueOverview? = null,
    val filter: QueueFilter = QueueFilter(),
    val items: List<QueueRedemption> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val cursor: String? = null,
    val hasMore: Boolean = false,
    val failed: Boolean = false,
    val selected: Set<String> = emptySet(),
    val resolving: Set<String> = emptySet(),
    val fresh: Set<String> = emptySet(),
    val bulkBusy: Boolean = false
) : UiState {
    val visible: List<QueueRedemption> get() = items.filter(filter::matches)

    val selectedReward: QueueReward? get() = overview?.rewards?.firstOrNull { it.id == filter.rewardId }

    val rewardsWithRequests: List<QueueReward>
        get() = overview?.rewards.orEmpty().sortedWith(compareByDescending<QueueReward> { it.pending > 0 }.thenBy { it.cost })
}

sealed interface RewardQueueEvent : UiEvent {
    data class SelectReward(val rewardId: String?) : RewardQueueEvent
    data class Search(val query: String) : RewardQueueEvent
    data object ToggleTextOnly : RewardQueueEvent
    data object ToggleOrder : RewardQueueEvent
    data class FilterUser(val userId: String?) : RewardQueueEvent
    data object Refresh : RewardQueueEvent
    data object LoadMore : RewardQueueEvent
    data class ToggleSelect(val redemptionId: String) : RewardQueueEvent
    data object SelectAllVisible : RewardQueueEvent
    data object ClearSelection : RewardQueueEvent
    data class Resolve(val redemptionId: String, val resolution: QueueResolution) : RewardQueueEvent
    data class ResolveSelected(val resolution: QueueResolution) : RewardQueueEvent
    data class ResolveAll(val resolution: QueueResolution) : RewardQueueEvent
}

sealed interface RewardQueueEffect : UIEffect {
    data class Toast(val message: UiText, val tone: ToastTone) : RewardQueueEffect
}
