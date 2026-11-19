package io.rudione.chatone.domain.drops

object DropsCatalogLogic {

    fun build(ownerId: String, account: AccountDrops, nowMs: Long): DropsCatalog {
        val joined = account.inProgress.filter { DropsLogic.isRunning(it, nowMs) }.distinctBy { it.id }
        val joinedIds = joined.mapTo(LinkedHashSet()) { it.id }
        val others = account.available
            .filter { it.id !in joinedIds && DropsLogic.isRunning(it, nowMs) }
            .distinctBy { it.id }
        return DropsCatalog(
            ownerId = ownerId,
            campaigns = joined + others,
            progress = account.progress,
            progressKnown = account.progressKnown,
            joined = joinedIds,
            loadedAtMs = nowMs
        )
    }

    fun needsDetail(catalog: DropsCatalog, campaignId: String): Boolean =
        catalog.campaigns.firstOrNull { it.id == campaignId }?.drops?.isEmpty() == true

    fun withDetail(catalog: DropsCatalog, detail: CampaignDetail): DropsCatalog {
        val id = detail.campaign.id
        if (detail.campaign.drops.isEmpty() || catalog.campaigns.none { it.id == id }) return catalog
        val campaigns = catalog.campaigns.map { campaign ->
            if (campaign.id == id) campaign.copy(drops = detail.campaign.drops) else campaign
        }
        return catalog.copy(campaigns = campaigns, progress = catalog.progress + detail.progress)
    }

    fun withWatchedMinutes(catalog: DropsCatalog, dropId: String, minutes: Int): DropsCatalog =
        DropsLogic.watchedEntry(catalog, dropId, minutes)?.let { catalog.copy(progress = catalog.progress + (dropId to it)) } ?: catalog

    fun withClaimable(catalog: DropsCatalog, dropId: String, instanceId: String): DropsCatalog =
        DropsLogic.claimableEntry(catalog, dropId, instanceId)?.let { catalog.copy(progress = catalog.progress + (dropId to it)) } ?: catalog

    fun withClaimed(catalog: DropsCatalog, dropId: String): DropsCatalog =
        DropsLogic.claimedEntry(catalog, dropId)?.let { catalog.copy(progress = catalog.progress + (dropId to it)) } ?: catalog
}
