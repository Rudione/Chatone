package io.rudione.chatone.data.remote.drops

import io.rudione.chatone.data.remote.arr
import io.rudione.chatone.data.remote.bool
import io.rudione.chatone.data.remote.int
import io.rudione.chatone.data.remote.obj
import io.rudione.chatone.data.remote.objects
import io.rudione.chatone.data.remote.str
import io.rudione.chatone.domain.drops.CampaignDetail
import io.rudione.chatone.domain.drops.DropCampaign
import io.rudione.chatone.domain.drops.DropProgress
import io.rudione.chatone.domain.drops.DropReward
import io.rudione.chatone.domain.drops.DropRewardKind
import io.rudione.chatone.domain.drops.TimedDrop
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

internal object DropsParser {
    private const val MAX_CAMPAIGNS = 24
    private const val MAX_CATALOG = 160
    private const val MAX_DROPS = 40
    private const val ART_SIZE = "144x192"

    fun campaigns(channel: JsonObject?): List<DropCampaign> =
        channel?.arr("viewerDropCampaigns")?.objects().orEmpty()
            .take(MAX_CAMPAIGNS)
            .mapNotNull { campaign(it, requireDrops = true) }

    fun catalog(nodes: List<JsonObject>?): List<DropCampaign> =
        nodes.orEmpty()
            .filter(::isActive)
            .take(MAX_CATALOG)
            .mapNotNull { campaign(it, requireDrops = false) }

    fun detail(node: JsonObject?): CampaignDetail? {
        val campaign = node?.let { campaign(it, requireDrops = true) } ?: return null
        return CampaignDetail(campaign, progressOf(listOf(node)))
    }

    fun selfProgress(channel: JsonObject?): Map<String, DropProgress> =
        progressOf(channel?.arr("viewerDropCampaigns")?.objects())

    fun inventoryProgress(inventory: JsonObject?): Map<String, DropProgress> =
        progressOf(inventory?.arr("dropCampaignsInProgress")?.objects())

    fun progressOf(campaignNodes: List<JsonObject>?): Map<String, DropProgress> =
        campaignNodes.orEmpty()
            .flatMap { it.arr("timeBasedDrops").objects() }
            .mapNotNull { drop -> drop.str("id")?.let { id -> drop.obj("self")?.let { id to progress(it) } } }
            .toMap()

    private fun campaign(node: JsonObject, requireDrops: Boolean): DropCampaign? {
        val id = node.str("id")?.takeIf { it.isNotBlank() } ?: return null
        val game = node.obj("game")
        val drops = node.arr("timeBasedDrops").objects().take(MAX_DROPS).mapNotNull(::drop)
        if (requireDrops && drops.isEmpty()) return null
        return DropCampaign(
            id = id,
            name = node.str("name").orEmpty().ifBlank { game?.str("displayName").orEmpty() },
            gameName = game?.str("displayName")?.takeIf { it.isNotBlank() },
            gameArtUrl = game?.str("boxArtURL")?.replace("{width}x{height}", ART_SIZE)?.takeIf(::isHttps),
            imageUrl = node.str("imageURL")?.takeIf(::isHttps),
            detailsUrl = node.str("detailsURL")?.takeIf(::isHttps),
            accountLinkUrl = node.str("accountLinkURL")?.takeIf(::isHttps),
            startsAtMs = epoch(node.str("startAt")),
            endsAtMs = epoch(node.str("endAt")),
            drops = drops
        )
    }

    private fun drop(node: JsonObject): TimedDrop? {
        val id = node.str("id")?.takeIf { it.isNotBlank() } ?: return null
        val rewards = node.arr("benefitEdges").objects().mapNotNull { edge ->
            val benefit = edge.obj("benefit") ?: return@mapNotNull null
            DropReward(
                id = benefit.str("id") ?: return@mapNotNull null,
                name = benefit.str("name").orEmpty(),
                imageUrl = benefit.str("imageAssetURL")?.takeIf(::isHttps),
                kind = kindOf(benefit.str("distributionType"))
            )
        }
        return TimedDrop(
            id = id,
            name = node.str("name").orEmpty(),
            requiredMinutes = node.int("requiredMinutesWatched")?.coerceAtLeast(0) ?: 0,
            requiredSubs = node.int("requiredSubs")?.coerceAtLeast(0) ?: 0,
            startsAtMs = epoch(node.str("startAt")),
            endsAtMs = epoch(node.str("endAt")),
            rewards = rewards,
            preconditionIds = node.arr("preconditionDrops").objects().mapNotNull { it.str("id") }
        )
    }

    private fun progress(self: JsonObject): DropProgress = DropProgress(
        watchedMinutes = self.int("currentMinutesWatched")?.coerceAtLeast(0) ?: 0,
        subs = self.int("currentSubs")?.coerceAtLeast(0) ?: 0,
        claimed = self.bool("isClaimed"),
        instanceId = self.str("dropInstanceID")?.takeIf { it.isNotBlank() }?.takeUnless { self.bool("isClaimed") },
        preconditionsMet = self.str("hasPreconditionsMet") != "false"
    )

    private fun isActive(node: JsonObject): Boolean =
        node.str("status")?.uppercase().let { it == null || it == "ACTIVE" }

    private fun kindOf(raw: String?): DropRewardKind = when (raw?.uppercase()) {
        "BADGE" -> DropRewardKind.BADGE
        "EMOTE" -> DropRewardKind.EMOTE
        "DIRECT_ENTITLEMENT", "CODE" -> DropRewardKind.IN_GAME
        else -> DropRewardKind.OTHER
    }

    private fun epoch(raw: String?): Long =
        raw?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() } ?: 0L

    private fun isHttps(url: String): Boolean = url.startsWith("https://") && url.length <= 1024
}
