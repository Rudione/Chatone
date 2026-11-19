package io.rudione.chatone.presentation.drops

import io.rudione.chatone.base.UiState

data class DropsState(
    val channelId: String,
    val channelLogin: String,
    val campaigns: List<DropCampaignView> = emptyList(),
    val catalog: DropsCatalogView = DropsCatalogView(),
    val toggled: Set<String> = emptySet(),
    val fetching: Set<String> = emptySet(),
    val progressKnown: Boolean = false,
    val loading: Boolean = true,
    val failed: Boolean = false,
    val claiming: Set<String> = emptySet(),
    val nowMs: Long = 0L,
    val liveSeq: Int = 0
) : UiState {
    val rewardsLeft: Int get() = campaigns.sumOf { view -> view.drops.size - view.claimed }
    val hasCatalog: Boolean get() = catalog.joined.isNotEmpty() || catalog.others.isNotEmpty()
    val isEmpty: Boolean get() = campaigns.isEmpty() && !hasCatalog
}
