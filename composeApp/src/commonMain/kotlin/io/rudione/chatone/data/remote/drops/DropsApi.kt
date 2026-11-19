package io.rudione.chatone.data.remote.drops

import io.rudione.chatone.data.remote.GqlReply
import io.rudione.chatone.data.remote.ViewerGqlTransport
import io.rudione.chatone.data.remote.bool
import io.rudione.chatone.data.remote.int
import io.rudione.chatone.data.remote.obj
import io.rudione.chatone.data.remote.str
import io.rudione.chatone.domain.drops.DropCampaign
import io.rudione.chatone.domain.drops.DropClaimFailure
import io.rudione.chatone.domain.drops.DropClaimResult
import io.rudione.chatone.domain.drops.DropProgress
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class ChannelDrops(
    val campaigns: List<DropCampaign>,
    val progress: Map<String, DropProgress>?
)

data class DropSession(val dropId: String, val watchedMinutes: Int, val requiredMinutes: Int)

class DropsApi(private val gql: ViewerGqlTransport) {

    suspend fun channelDrops(channelLogin: String, token: String?): ChannelDrops? {
        val variables = buildJsonObject { put("login", channelLogin.lowercase()) }
        if (!token.isNullOrBlank()) {
            (gql.signedIn(token, CAMPAIGNS_WITH_PROGRESS, variables) as? GqlReply.Data)
                ?.data?.obj("user")?.obj("channel")
                ?.takeIf { it["viewerDropCampaigns"] is JsonArray }
                ?.let { channel -> return ChannelDrops(DropsParser.campaigns(channel), DropsParser.selfProgress(channel)) }
            (gql.signedIn(token, CAMPAIGNS, variables) as? GqlReply.Data)
                ?.data?.obj("user")?.obj("channel")
                ?.let { channel -> return ChannelDrops(DropsParser.campaigns(channel), inventory(token)) }
        }
        val channel = (gql.anonymous(CAMPAIGNS, variables) as? GqlReply.Data)?.data?.obj("user")?.obj("channel")
            ?: return null
        return ChannelDrops(DropsParser.campaigns(channel), null)
    }

    suspend fun inventory(token: String): Map<String, DropProgress>? {
        val reply = gql.signedIn(token, INVENTORY) as? GqlReply.Data ?: return null
        val inventory = reply.data.obj("currentUser")?.obj("inventory") ?: return null
        return DropsParser.inventoryProgress(inventory)
    }

    suspend fun session(channelId: String, channelLogin: String, token: String): DropSession? {
        val variables = buildJsonObject {
            put("channelId", channelId)
            put("login", channelLogin.lowercase())
        }
        val reply = gql.signedIn(token, SESSION, variables) as? GqlReply.Data ?: return null
        val session = reply.data.obj("currentUser")?.obj("dropCurrentSession") ?: return null
        val dropId = session.str("dropID")?.takeIf { it.isNotBlank() } ?: return null
        return DropSession(
            dropId = dropId,
            watchedMinutes = session.int("currentMinutesWatched")?.coerceAtLeast(0) ?: 0,
            requiredMinutes = session.int("requiredMinutesWatched")?.coerceAtLeast(0) ?: 0
        )
    }

    suspend fun claim(instanceId: String, token: String): DropClaimResult {
        val variables = buildJsonObject { put("id", instanceId) }
        return when (val reply = gql.signedIn(token, CLAIM, variables)) {
            is GqlReply.Data -> {
                val result = reply.data.obj("claimDropRewards")
                val status = result?.str("status")?.uppercase()
                when {
                    result == null -> DropClaimResult.Failed(DropClaimFailure.NO_ACCESS)
                    status == "ELIGIBLE_FOR_ALL" || status == "DROP_INSTANCE_ALREADY_CLAIMED" -> DropClaimResult.Claimed
                    result["isUserAccountConnected"] != null && !result.bool("isUserAccountConnected") ->
                        DropClaimResult.Failed(DropClaimFailure.NEEDS_ACCOUNT_LINK)
                    else -> DropClaimResult.Failed(DropClaimFailure.NOT_READY)
                }
            }
            is GqlReply.Rejected -> DropClaimResult.Failed(
                if (reply.message.contains("auth", ignoreCase = true)) DropClaimFailure.NO_ACCESS else DropClaimFailure.NOT_READY
            )
            GqlReply.Unreachable -> DropClaimResult.Failed(DropClaimFailure.NETWORK)
        }
    }

    private companion object {
        const val CAMPAIGNS =
            "query ChatoneDropCampaigns(\$login: String!) { user(login: \$login) { id channel { id " +
                "viewerDropCampaigns { ${DropsFields.CAMPAIGN} timeBasedDrops { ${DropsFields.DROP} } } } } }"
        const val CAMPAIGNS_WITH_PROGRESS =
            "query ChatoneDropProgress(\$login: String!) { user(login: \$login) { id channel { id " +
                "viewerDropCampaigns { ${DropsFields.CAMPAIGN} timeBasedDrops { ${DropsFields.DROP} ${DropsFields.SELF} } } } } }"
        const val INVENTORY =
            "query ChatoneDropInventory { currentUser { id inventory { dropCampaignsInProgress { id " +
                "timeBasedDrops { id ${DropsFields.SELF} } } } } }"
        const val SESSION =
            "query ChatoneDropSession(\$channelId: ID, \$login: String) { currentUser { id " +
                "dropCurrentSession(channelID: \$channelId, channelLogin: \$login) { dropID currentMinutesWatched requiredMinutesWatched } } }"
        const val CLAIM =
            "mutation ChatoneClaimDrop(\$id: ID!) { claimDropRewards(input: {dropInstanceID: \$id}) { status isUserAccountConnected } }"
    }
}
