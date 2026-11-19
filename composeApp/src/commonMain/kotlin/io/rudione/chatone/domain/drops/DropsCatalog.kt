package io.rudione.chatone.domain.drops

import androidx.compose.runtime.Immutable

@Immutable
data class DropsCatalog(
    val ownerId: String,
    override val campaigns: List<DropCampaign> = emptyList(),
    override val progress: Map<String, DropProgress> = emptyMap(),
    override val progressKnown: Boolean = false,
    val joined: Set<String> = emptySet(),
    val loadedAtMs: Long = 0L
) : DropsLedger

@Immutable
data class AccountDrops(
    val inProgress: List<DropCampaign>,
    val available: List<DropCampaign>,
    val progress: Map<String, DropProgress>,
    val progressKnown: Boolean
)

@Immutable
data class CampaignDetail(
    val campaign: DropCampaign,
    val progress: Map<String, DropProgress>
)
