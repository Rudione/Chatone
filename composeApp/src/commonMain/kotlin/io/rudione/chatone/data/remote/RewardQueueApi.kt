package io.rudione.chatone.data.remote

import io.rudione.chatone.domain.rewards.QueueFailure
import io.rudione.chatone.domain.rewards.QueueOrder
import io.rudione.chatone.domain.rewards.QueueOverview
import io.rudione.chatone.domain.rewards.QueuePage
import io.rudione.chatone.domain.rewards.QueueRedemption
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.domain.rewards.QueueReward
import io.rudione.chatone.domain.rewards.QueueUser
import io.rudione.chatone.domain.rewards.RewardQueueException
import io.rudione.chatone.util.Result
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.add

class RewardQueueApi(private val gql: ViewerGqlTransport) {

    suspend fun overview(channelLogin: String, channelId: String, token: String): Result<QueueOverview> {
        val variables = buildJsonObject { put("login", channelLogin.lowercase()) }
        return request(OVERVIEW_QUERY, variables, token) { data ->
            val channel = data.obj("user")?.obj("channel") ?: return@request null
            if (channel.str("id")?.let { it != channelId } == true) return@request null
            val settings = channel.obj("communityPointsSettings") ?: return@request null
            val rewards = settings.arr("summarizedRewards").objects().mapNotNull { summary ->
                val node = summary.obj("node") ?: return@mapNotNull null
                QueueReward(
                    id = node.str("id") ?: return@mapNotNull null,
                    title = node.str("title").orEmpty(),
                    prompt = node.str("prompt").orEmpty(),
                    cost = node.int("cost") ?: 0,
                    backgroundColor = colorOf(node.str("backgroundColor")),
                    imageUrl = (node.obj("image") ?: node.obj("defaultImage"))?.let { it.str("url2x") ?: it.str("url") },
                    pending = (summary.int("count") ?: 0).coerceAtLeast(0),
                    capped = summary.bool("isCountAtMaximum"),
                    paused = node.bool("isPaused"),
                    enabled = node.bool("isEnabled")
                )
            }
            QueueOverview(rewards, rewards.sumOf { it.pending }, rewards.any { it.capped })
        }
    }

    suspend fun page(
        channelLogin: String,
        channelId: String,
        rewardId: String?,
        order: QueueOrder,
        cursor: String?,
        token: String
    ): Result<QueuePage> {
        val variables = buildJsonObject {
            put("login", channelLogin.lowercase())
            if (rewardId == null) put("rewardID", JsonNull) else put("rewardID", rewardId)
            if (cursor.isNullOrBlank()) put("cursor", JsonNull) else put("cursor", cursor)
        }
        val query = if (order == QueueOrder.OLDEST) PAGE_OLDEST_QUERY else PAGE_NEWEST_QUERY
        return request(query, variables, token) { data ->
            val channel = data.obj("user")?.obj("channel") ?: return@request null
            if (channel.str("id")?.let { it != channelId } == true) return@request null
            val connection = channel.obj("communityPointsRedemptionQueue") ?: return@request null
            val edges = connection.arr("edges").objects()
            QueuePage(
                items = edges.mapNotNull { edge -> edge.obj("node")?.let(::redemptionOf) },
                cursor = edges.lastOrNull()?.str("cursor"),
                hasMore = connection.obj("pageInfo")?.bool("hasNextPage") == true
            )
        }
    }

    suspend fun resolve(channelId: String, ids: Collection<String>, resolution: QueueResolution, token: String): Result<Unit> {
        ids.distinct().chunked(RESOLVE_BATCH).forEach { batch ->
            val variables = buildJsonObject {
                putJsonObject("input") {
                    put("channelID", channelId)
                    put("oldStatus", "UNFULFILLED")
                    put("newStatus", statusOf(resolution))
                    putJsonArray("redemptionIDs") { batch.forEach { add(it) } }
                }
            }
            val result = mutation(RESOLVE_MUTATION, "updateCommunityPointsCustomRewardRedemptionStatusesByRedemptions", variables, token)
            if (result !is Result.Success) return result
        }
        return Result.Success(Unit)
    }

    suspend fun resolveAll(channelId: String, rewardId: String?, resolution: QueueResolution, token: String): Result<Unit> {
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("channelID", channelId)
                put("oldStatus", "UNFULFILLED")
                put("newStatus", statusOf(resolution))
                if (rewardId != null) put("rewardID", rewardId)
            }
        }
        return if (rewardId == null) {
            mutation(RESOLVE_CHANNEL_MUTATION, "updateCommunityPointsCustomRewardRedemptionStatusesByChannel", variables, token)
        } else {
            mutation(RESOLVE_REWARD_MUTATION, "updateCommunityPointsCustomRewardRedemptionStatusesByReward", variables, token)
        }
    }

    private suspend fun <T> request(query: String, variables: JsonObject, token: String, parse: (JsonObject) -> T?): Result<T> =
        when (val reply = gql.signedIn(token, query, variables)) {
            is GqlReply.Data -> parse(reply.data)?.let { Result.Success(it) }
                ?: Result.Error(RewardQueueException(QueueFailure.NO_ACCESS, "Reward queue is unavailable"))
            is GqlReply.Rejected -> Result.Error(RewardQueueException(failureOf(reply.message), reply.message))
            GqlReply.Unreachable -> Result.Error(RewardQueueException(QueueFailure.NETWORK, null))
        }

    private suspend fun mutation(query: String, field: String, variables: JsonObject, token: String): Result<Unit> =
        when (val reply = gql.signedIn(token, query, variables)) {
            is GqlReply.Data -> {
                val code = reply.data.obj(field)?.obj("error")?.str("code")
                if (code == null) Result.Success(Unit) else Result.Error(RewardQueueException(failureOf(code), code))
            }
            is GqlReply.Rejected -> Result.Error(RewardQueueException(failureOf(reply.message), reply.message))
            GqlReply.Unreachable -> Result.Error(RewardQueueException(QueueFailure.NETWORK, null))
        }

    private fun redemptionOf(node: JsonObject): QueueRedemption? {
        val id = node.str("id") ?: return null
        val user = node.obj("user") ?: return null
        val reward = node.obj("reward")
        return QueueRedemption(
            id = id,
            rewardId = reward?.str("id").orEmpty(),
            rewardTitle = reward?.str("title").orEmpty(),
            user = QueueUser(
                id = user.str("id").orEmpty(),
                login = user.str("login").orEmpty(),
                displayName = user.str("displayName").orEmpty(),
                color = user.str("chatColor")
            ),
            input = node.str("input")?.takeIf { it.isNotBlank() },
            redeemedAtMs = UnbanRequestsApi.epochOf(node.str("timestamp")) ?: 0L
        )
    }

    private fun statusOf(resolution: QueueResolution): String = when (resolution) {
        QueueResolution.COMPLETE -> "FULFILLED"
        QueueResolution.REJECT -> "CANCELED"
    }

    private fun colorOf(raw: String?): Long? = raw?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16)?.let { 0xFF000000 or it }

    private fun failureOf(message: String?): QueueFailure {
        val upper = message?.uppercase().orEmpty()
        return when {
            listOf("FORBIDDEN", "UNAUTHORIZED", "PERMISSION", "NOT_AUTHORIZED").any { it in upper } -> QueueFailure.NO_ACCESS
            else -> QueueFailure.UNKNOWN
        }
    }

    private companion object {
        const val RESOLVE_BATCH = 50

        const val OVERVIEW_QUERY = "query ChatoneRewardQueueOverview(\$login: String!) { user(login: \$login) { id channel { id " +
            "communityPointsSettings { isAvailable isEnabled summarizedRewards { count isCountAtMaximum node { " +
            "id title prompt cost backgroundColor isEnabled isPaused image { url url2x } defaultImage { url url2x } } } } } } }"

        private const val PAGE_FIELDS = "first: 50, after: \$cursor) { edges { cursor node { id reward { id title } " +
            "user { id login displayName chatColor } input timestamp } } pageInfo { hasNextPage } } } } }"

        const val PAGE_OLDEST_QUERY = "query ChatoneRewardQueuePage(\$login: String!, \$rewardID: ID, \$cursor: Cursor) { " +
            "user(login: \$login) { id channel { id communityPointsRedemptionQueue(options: { rewardID: \$rewardID, status: UNFULFILLED, order: OLDEST }, " +
            PAGE_FIELDS

        const val PAGE_NEWEST_QUERY = "query ChatoneRewardQueuePage(\$login: String!, \$rewardID: ID, \$cursor: Cursor) { " +
            "user(login: \$login) { id channel { id communityPointsRedemptionQueue(options: { rewardID: \$rewardID, status: UNFULFILLED, order: NEWEST }, " +
            PAGE_FIELDS

        const val RESOLVE_MUTATION = "mutation ChatoneRewardQueueResolve(\$input: UpdateCommunityPointsCustomRewardRedemptionStatusesByRedemptionsInput!) { " +
            "updateCommunityPointsCustomRewardRedemptionStatusesByRedemptions(input: \$input) { error { code } } }"

        const val RESOLVE_REWARD_MUTATION = "mutation ChatoneRewardQueueResolveReward(\$input: UpdateCommunityPointsCustomRewardRedemptionStatusesByRewardInput!) { " +
            "updateCommunityPointsCustomRewardRedemptionStatusesByReward(input: \$input) { error { code } } }"

        const val RESOLVE_CHANNEL_MUTATION = "mutation ChatoneRewardQueueResolveChannel(\$input: UpdateCommunityPointsCustomRewardRedemptionStatusesByChannelInput!) { " +
            "updateCommunityPointsCustomRewardRedemptionStatusesByChannel(input: \$input) { error { code } } }"
    }
}
