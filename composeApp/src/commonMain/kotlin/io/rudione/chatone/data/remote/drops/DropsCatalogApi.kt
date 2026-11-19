package io.rudione.chatone.data.remote.drops

import io.rudione.chatone.data.remote.GqlReply
import io.rudione.chatone.data.remote.ViewerGqlTransport
import io.rudione.chatone.data.remote.arr
import io.rudione.chatone.data.remote.obj
import io.rudione.chatone.data.remote.objects
import io.rudione.chatone.domain.drops.AccountDrops
import io.rudione.chatone.domain.drops.CampaignDetail
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class DropsCatalogApi(private val gql: ViewerGqlTransport) {

    suspend fun accountDrops(token: String): AccountDrops? = coroutineScope {
        val inventory = async { inventoryCampaigns(token) }
        val dashboard = async { dashboardCampaigns(token) }
        val held = inventory.await()
        val open = dashboard.await()
        if (held == null && open == null) return@coroutineScope null
        AccountDrops(
            inProgress = DropsParser.catalog(held),
            available = DropsParser.catalog(open),
            progress = DropsParser.progressOf(open) + DropsParser.progressOf(held),
            progressKnown = held != null
        )
    }

    suspend fun campaignDetail(campaignId: String, token: String): CampaignDetail? {
        val variables = buildJsonObject { put("id", campaignId) }
        for (query in DETAIL_QUERIES) {
            when (val reply = gql.signedIn(token, query, variables)) {
                is GqlReply.Data -> DropsParser.detail(reply.data.obj("currentUser")?.obj("dropCampaign"))?.let { return it }
                is GqlReply.Rejected -> Unit
                GqlReply.Unreachable -> return null
            }
        }
        return null
    }

    private suspend fun inventoryCampaigns(token: String): List<JsonObject>? {
        val reply = gql.signedIn(token, INVENTORY) as? GqlReply.Data ?: return null
        val inventory = reply.data.obj("currentUser")?.obj("inventory") ?: return null
        return inventory.arr("dropCampaignsInProgress").objects()
    }

    private suspend fun dashboardCampaigns(token: String): List<JsonObject>? {
        for (query in DASHBOARD_QUERIES) {
            when (val reply = gql.signedIn(token, query)) {
                is GqlReply.Data -> (reply.data.obj("currentUser")?.get("dropCampaigns") as? JsonArray)?.let { return it.objects() }
                is GqlReply.Rejected -> Unit
                GqlReply.Unreachable -> return null
            }
        }
        return null
    }

    private companion object {
        const val FULL_DROPS = "timeBasedDrops { ${DropsFields.DROP} ${DropsFields.SELF} }"
        const val BARE_DROPS = "timeBasedDrops { ${DropsFields.DROP} }"
        const val INVENTORY =
            "query ChatoneDropInventoryCampaigns { currentUser { id inventory { dropCampaignsInProgress { " +
                "${DropsFields.CATALOG_CAMPAIGN} $FULL_DROPS } } } }"
        val DASHBOARD_QUERIES = listOf(
            "query ChatoneDropDashboard { currentUser { id dropCampaigns { ${DropsFields.CATALOG_CAMPAIGN} $FULL_DROPS } } }",
            "query ChatoneDropDashboardLite { currentUser { id dropCampaigns { ${DropsFields.CATALOG_CAMPAIGN} } } }"
        )
        val DETAIL_QUERIES = listOf(
            "query ChatoneDropCampaign(\$id: ID!) { currentUser { id dropCampaign(id: \$id) { ${DropsFields.CATALOG_CAMPAIGN} $FULL_DROPS } } }",
            "query ChatoneDropCampaignLite(\$id: ID!) { currentUser { id dropCampaign(id: \$id) { ${DropsFields.CATALOG_CAMPAIGN} $BARE_DROPS } } }"
        )
    }
}
