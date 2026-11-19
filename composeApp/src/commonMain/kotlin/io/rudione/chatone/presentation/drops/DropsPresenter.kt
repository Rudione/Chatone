package io.rudione.chatone.presentation.drops

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.drops.DropCampaign
import io.rudione.chatone.domain.drops.DropStage
import io.rudione.chatone.domain.drops.DropStatus
import io.rudione.chatone.domain.drops.DropsCatalog
import io.rudione.chatone.domain.drops.DropsLedger
import io.rudione.chatone.domain.drops.DropsLogic
import io.rudione.chatone.domain.drops.DropsSnapshot

enum class DropSection { CHANNEL, JOINED, OTHER }

@Immutable
data class DropCampaignView(
    val campaign: DropCampaign,
    val drops: List<DropStatus>,
    val claimed: Int,
    val claimable: Int,
    val progressKnown: Boolean,
    val section: DropSection = DropSection.CHANNEL,
    val expanded: Boolean = true,
    val fetching: Boolean = false
) {
    val collapsible: Boolean get() = section != DropSection.CHANNEL
    val left: Int get() = drops.count { it.stage != DropStage.CLAIMED && it.stage != DropStage.EXPIRED }
}

@Immutable
data class DropsCatalogView(
    val joined: List<DropCampaignView> = emptyList(),
    val others: List<DropCampaignView> = emptyList()
)

internal object DropsPresenter {
    fun present(snapshot: DropsSnapshot?, nowMs: Long): List<DropCampaignView> {
        if (snapshot == null) return emptyList()
        return DropsLogic.activeCampaigns(snapshot, nowMs)
            .distinctBy { it.id }
            .map { view(it, snapshot, nowMs, DropSection.CHANNEL, expanded = true, fetching = false) }
            .sortedWith(compareByDescending<DropCampaignView> { it.claimable }.thenBy { it.campaign.endsAtMs })
    }

    fun presentCatalog(
        catalog: DropsCatalog?,
        exclude: Set<String>,
        toggled: Set<String>,
        fetching: Set<String>,
        nowMs: Long
    ): DropsCatalogView {
        if (catalog == null) return DropsCatalogView()
        val (joined, others) = catalog.campaigns
            .filter { it.id !in exclude && DropsLogic.isRunning(it, nowMs) }
            .partition { it.id in catalog.joined }
        return DropsCatalogView(
            joined = joined
                .map { view(it, catalog, nowMs, DropSection.JOINED, expanded = it.id !in toggled, fetching = it.id in fetching) }
                .sortedWith(
                    compareByDescending<DropCampaignView> { it.claimable }
                        .thenByDescending { it.left > 0 }
                        .thenBy { it.campaign.endsAtMs }
                ),
            others = others
                .map { view(it, catalog, nowMs, DropSection.OTHER, expanded = it.id in toggled, fetching = it.id in fetching) }
                .sortedWith(
                    compareByDescending<DropCampaignView> { it.claimable }
                        .thenBy { (it.campaign.gameName ?: it.campaign.name).lowercase() }
                        .thenBy { it.campaign.endsAtMs }
                )
        )
    }

    private fun view(
        campaign: DropCampaign,
        ledger: DropsLedger,
        nowMs: Long,
        section: DropSection,
        expanded: Boolean,
        fetching: Boolean
    ): DropCampaignView {
        val statuses = campaign.drops
            .map { DropsLogic.status(it, ledger, nowMs) }
            .sortedWith(compareBy<DropStatus> { order(it.stage) }.thenByDescending { it.fraction })
        return DropCampaignView(
            campaign = campaign,
            drops = statuses,
            claimed = statuses.count { it.stage == DropStage.CLAIMED },
            claimable = statuses.count { it.stage == DropStage.CLAIMABLE },
            progressKnown = ledger.progressKnown,
            section = section,
            expanded = expanded,
            fetching = fetching
        )
    }

    private fun order(stage: DropStage): Int = when (stage) {
        DropStage.CLAIMABLE -> 0
        DropStage.IN_PROGRESS -> 1
        DropStage.LOCKED -> 2
        DropStage.UPCOMING -> 3
        DropStage.CLAIMED -> 4
        DropStage.EXPIRED -> 5
    }
}
