package io.rudione.chatone.data.remote

import io.rudione.chatone.domain.model.Badge
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.rudione.chatone.data.remote.dto.PollChoice
import io.rudione.chatone.data.remote.dto.PollData
import io.rudione.chatone.data.remote.dto.PredictionData
import io.rudione.chatone.data.remote.dto.PredictionOutcome
import io.rudione.chatone.domain.model.ChannelGifConfig
import io.rudione.chatone.domain.model.ChannelGifConfigSource
import io.rudione.chatone.domain.moderation.ChannelRole
import io.rudione.chatone.util.Result
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Instant
import kotlin.random.Random
import io.rudione.chatone.domain.model.ChatViewerRelationship
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder

data class PinnedChatInfo(
    val pinId: String,
    val messageId: String,
    val text: String,
    val authorId: String,
    val authorName: String,
    val authorLogin: String,
    val authorColor: String?,
    val endsAtEpochMs: Long?,
    val pinnedAtEpochMs: Long?,
    val pinnerName: String,
    val pinnerLogin: String,
    val pinnerUserId: String = "",
    val pinnerBadges: List<Badge> = emptyList(),
    val pinnerColor: String? = null
)

data class ModLogMessage(val id: String, val text: String, val sentAtEpochMs: Long?)

data class GqlUserDossier(
    val userId: String,
    val login: String,
    val displayName: String,
    val createdAtEpochMs: Long?,
    val bio: String?,
    val language: String?,
    val teamName: String?,
    val followerCount: Int?,
    val isPartner: Boolean,
    val isAffiliate: Boolean,
    val isStaff: Boolean,
    val hasVideos: Boolean,
    val liveViewers: Int?,
    val liveGame: String?,
    val liveSinceEpochMs: Long?,
    val lastBroadcastEpochMs: Long?,
    val lastBroadcastGame: String?,
    val followedChannelAtEpochMs: Long?,
    val subscriptionTier: String?
) {
    val isStreamer: Boolean
        get() = isPartner || isAffiliate || lastBroadcastEpochMs != null || hasVideos

    val isLive: Boolean get() = liveViewers != null
}

data class GqlDisplayBadge(
    val setId: String,
    val version: String,
    val title: String,
    val description: String?,
    val imageUrl: String
)

data class GqlUsercardMessage(
    val id: String,
    val text: String,
    val sentAtEpochMs: Long?,
    val cursor: String,
    val isDeleted: Boolean,
    val deletedBy: String?
)

data class GqlUsercardMessagePage(
    val messages: List<GqlUsercardMessage>,
    val nextCursor: String?,
    val hasNextPage: Boolean
)

data class GqlTokenIdentity(val userId: String, val login: String, val displayName: String)

data class GqlChannelPointReward(
    val id: String,
    val title: String,
    val prompt: String,
    val cost: Long,
    val pricingType: String,
    val isEnabled: Boolean,
    val isInStock: Boolean,
    val isUserInputRequired: Boolean,
    val imageUrl: String? = null,
    val automaticType: TwitchAutomaticRewardType? = null,
    val backgroundColor: Long? = null,
    val hasCustomImage: Boolean = false
) {
    val isRedeemableInApp: Boolean
        get() = automaticType == null || automaticType.isRedeemableInApp
}

enum class TwitchAutomaticRewardType(val rawValue: String, val isRedeemableInApp: Boolean) {
    SEND_HIGHLIGHTED_MESSAGE("SEND_HIGHLIGHTED_MESSAGE", false),
    RANDOM_SUB_EMOTE_UNLOCK("RANDOM_SUB_EMOTE_UNLOCK", true),
    CHOSEN_SUB_EMOTE_UNLOCK("CHOSEN_SUB_EMOTE_UNLOCK", false),
    CHOSEN_MODIFIED_SUB_EMOTE_UNLOCK("CHOSEN_MODIFIED_SUB_EMOTE_UNLOCK", false),
    SINGLE_MESSAGE_BYPASS_SUB_MODE("SINGLE_MESSAGE_BYPASS_SUB_MODE", false),
    SEND_ANIMATED_MESSAGE("SEND_ANIMATED_MESSAGE", false),
    SEND_GIGANTIFIED_EMOTE("SEND_GIGANTIFIED_EMOTE", false),
    CELEBRATION("CELEBRATION", false);

    companion object {
        fun fromRaw(raw: String?): TwitchAutomaticRewardType? =
            entries.firstOrNull { it.rawValue == raw }
    }
}

data class GqlChannelPointRewardsInfo(
    val channelId: String,
    val balance: Long,
    val rewards: List<GqlChannelPointReward>,
    val currencyIconUrl: String? = null,
    val availableClaimId: String? = null
)

data class GqlChannelPointRedeemResult(val balance: Long)

private fun parseIsoInstantOrNull(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    return try {
        Instant.parse(iso).toEpochMilliseconds()
    } catch (_: Exception) {
        null
    }
}

private fun normalizeGqlToken(raw: String): String {
    var token = raw.trim()
    while (token.isNotEmpty()) {
        val before = token
        if (token.length >= 2 &&
            ((token.startsWith('"') && token.endsWith('"')) || (token.startsWith('\'') && token.endsWith(
                '\''
            )))
        ) {
            token = token.substring(1, token.length - 1).trim()
        }
        if (token.startsWith("Authorization:", ignoreCase = true)) {
            token = token.substring("Authorization:".length).trim()
        }
        if (token.startsWith("OAuth ", ignoreCase = true)) {
            token = token.substring("OAuth ".length).trim()
        }
        if (token.startsWith("Bearer ", ignoreCase = true)) {
            token = token.substring("Bearer ".length).trim()
        }
        if (token.startsWith("oauth:", ignoreCase = true)) {
            token = token.substring("oauth:".length).trim()
        }
        if (token == before) break
    }
    return token
}

private fun randomHexId(): String {
    val bytes = ByteArray(16)
    Random.nextBytes(bytes)
    return bytes.joinToString("") { it.toUByte().toString(16).padStart(2, '0') }
}

private fun randomUuid(): String {
    val bytes = ByteArray(16)
    Random.nextBytes(bytes)
    bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
    bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
    val hex = bytes.joinToString("") { it.toUByte().toString(16).padStart(2, '0') }
    return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-" +
            "${hex.substring(16, 20)}-${hex.substring(20, 32)}"
}

class TwitchGqlClient(
    private val httpClient: HttpClient,
    private val tokenResolver: FirstPartyTokenResolver = FirstPartyTokenResolver(httpClient)
) : ChannelGifConfigSource {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val sessionId = randomHexId()
    private val deviceId = randomHexId()

    private suspend fun persisted(
        operationName: String,
        sha256Hash: String,
        token: String,
        buildVariables: JsonObjectBuilder.() -> Unit
    ): Result<JsonArray> {
        return try {
            val body = buildJsonArray {
                addJsonObject {
                    put("operationName", operationName)
                    put("variables", buildJsonObject(buildVariables))
                    putJsonObject("extensions") {
                        putJsonObject("persistedQuery") {
                            put("version", 1)
                            put("sha256Hash", sha256Hash)
                        }
                    }
                }
            }
            val client = tokenResolver.clientFor(normalizeGqlToken(token))
            val response = httpClient.post(GQL_ENDPOINT) {
                sessionHeaders(client, token)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonArray.serializer(), body))
            }
            val text = response.bodyAsText()
            if (!response.status.isSuccess()) {
                Napier.w("GQL $operationName HTTP ${response.status.value}: $text", tag = TAG)
                return Result.Error(Exception("HTTP ${response.status.value}"))
            }
            Result.Success(json.parseToJsonElement(text).jsonArray)
        } catch (e: Exception) {
            Napier.w("GQL $operationName failed: ${e.message}", tag = TAG)
            Result.Error(e)
        }
    }

    private suspend fun persistedTvBatch(
        entries: List<Triple<String, String, JsonObject>>,
        token: String
    ): Result<JsonArray> {
        return try {
            val body = buildJsonArray {
                entries.forEach { (operationName, sha256Hash, variables) ->
                    addJsonObject {
                        put("operationName", operationName)
                        put("variables", variables)
                        putJsonObject("extensions") {
                            putJsonObject("persistedQuery") {
                                put("version", 1)
                                put("sha256Hash", sha256Hash)
                            }
                        }
                    }
                }
            }
            val response = httpClient.post(GQL_ENDPOINT) {
                sessionHeaders(TwitchFirstPartyClient.TV, token)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonArray.serializer(), body))
            }
            val text = response.bodyAsText()
            if (!response.status.isSuccess()) {
                Napier.w("GQL TV batch HTTP ${response.status.value}: $text", tag = TAG)
                return Result.Error(Exception("HTTP ${response.status.value}"))
            }
            Result.Success(json.parseToJsonElement(text).jsonArray)
        } catch (e: Exception) {
            Napier.w("GQL TV batch failed: ${e.message}", tag = TAG)
            Result.Error(e)
        }
    }

    private fun JsonArray.dataNodeForOperation(operationName: String): JsonObject? {
        forEach { el ->
            val obj = el as? JsonObject ?: return@forEach
            val opName =
                (obj["extensions"] as? JsonObject)?.get("operationName")?.let { it as? JsonPrimitive }?.contentOrNull
            if (opName != null && opName.equals(operationName, ignoreCase = true)) return obj
        }
        return firstDataNode()
    }

    suspend fun pinMessage(
        channelId: String,
        messageId: String,
        durationSeconds: Int,
        token: String
    ): Result<String?> {
        val r = persisted("PinChatMessage", PIN_HASH, token) {
            putJsonObject("input") {
                put("channelID", channelId)
                put("messageID", messageId)
                put("type", "MOD")
                if (durationSeconds > 0) put("durationSeconds", durationSeconds)
            }
        }
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstOrNull()?.jsonObject
        val gqlError = node?.get("errors")
        if (gqlError != null) return Result.Error(Exception(gqlError.toString()))
        val pinId = node?.get("data")?.jsonObject
            ?.get("pinChatMessage")?.jsonObject
            ?.get("pinnedMessage")?.jsonObject
            ?.get("id")?.jsonPrimitive?.contentOrNull
        return Result.Success(pinId)
    }

    suspend fun unpinMessage(pinId: String, token: String): Result<Unit> {
        val r = persisted("unpinChatMessage", UNPIN_HASH, token) {
            putJsonObject("input") {
                put("id", pinId)
                put("reason", "UNPIN")
            }
        }
        return if (r is Result.Error) r else Result.Success(Unit)
    }

    suspend fun getCurrentPinId(channelId: String, token: String): String? {
        val r = persisted("GetPinnedChat", GET_PIN_HASH, token) {
            put("channelID", channelId)
            put("count", 1)
        }
        if (r !is Result.Success) return null
        return r.data.firstOrNull()?.asObjectOrNull()
            ?.get("data")?.asObjectOrNull()
            ?.get("channel")?.asObjectOrNull()
            ?.get("pinnedChatMessages")?.asObjectOrNull()
            ?.get("edges")?.asArrayOrNull()?.firstOrNull()?.asObjectOrNull()
            ?.get("node")?.asObjectOrNull()
            ?.get("id")?.jsonPrimitive?.contentOrNull
    }

    suspend fun getPinnedChat(channelId: String, token: String): PinnedChatInfo? {
        val r = persisted("GetPinnedChat", GET_PIN_HASH, token) {
            put("channelID", channelId)
            put("count", 1)
        }
        if (r !is Result.Success) return null
        val node = r.data.firstOrNull()?.asObjectOrNull()
            ?.get("data")?.asObjectOrNull()
            ?.get("channel")?.asObjectOrNull()
            ?.get("pinnedChatMessages")?.asObjectOrNull()
            ?.get("edges")?.asArrayOrNull()?.firstOrNull()?.asObjectOrNull()
            ?.get("node")?.asObjectOrNull() ?: return null

        val pinId = node["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val pinnedMessage = node["pinnedMessage"]?.asObjectOrNull()
        val sender = pinnedMessage?.get("sender")?.asObjectOrNull()
        val pinnedBy = node["pinnedBy"]?.asObjectOrNull()
        val authorName = sender?.get("displayName")?.jsonPrimitive?.contentOrNull.orEmpty()
        val authorLogin = sender?.get("login")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() } ?: authorName
        val pinnerName = pinnedBy?.get("displayName")?.jsonPrimitive?.contentOrNull.orEmpty()
        val pinnerLogin = pinnedBy?.get("login")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() } ?: pinnerName

        return PinnedChatInfo(
            pinId = pinId,
            messageId = pinnedMessage?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty(),
            text = pinnedMessage?.get("content")?.asObjectOrNull()
                ?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty(),
            authorId = sender?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty(),
            authorName = authorName,
            authorLogin = authorLogin,
            authorColor = sender?.get("chatColor")?.jsonPrimitive?.contentOrNull,
            endsAtEpochMs = parseIsoInstantOrNull(node["endsAt"]?.jsonPrimitive?.contentOrNull),
            pinnedAtEpochMs = parseIsoInstantOrNull(node["updatedAt"]?.jsonPrimitive?.contentOrNull),
            pinnerName = pinnerName,
            pinnerLogin = pinnerLogin,
            pinnerUserId = pinnedBy?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty(),
            pinnerBadges = pinnedChatBadges(pinnedBy),
            pinnerColor = pinnedBy?.get("chatColor")?.jsonPrimitive?.contentOrNull
        )
    }

    suspend fun claimCommunityPoints(
        channelId: String,
        claimId: String,
        token: String
    ): Result<Unit> {
        val r = persisted("ClaimCommunityPoints", CLAIM_POINTS_HASH, token) {
            putJsonObject("input") {
                put("channelID", channelId)
                put("claimID", claimId)
            }
        }
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstOrNull()?.jsonObject
        node?.get("errors")?.let { return Result.Error(Exception(it.toString())) }
        return Result.Success(Unit)
    }

    suspend fun createRaid(sourceId: String, targetId: String, token: String): Result<String> {
        val r = persisted("chatCreateRaid", CREATE_RAID_HASH, token) {
            putJsonObject("input") {
                put("sourceID", sourceId)
                put("targetID", targetId)
            }
        }
        if (r is Result.Error) return r
        val response = (r as Result.Success).data
        response.raidMutationFailure()?.let { return Result.Error(Exception(it)) }
        val raidId = response.firstDataNode()?.get("data")?.asObjectOrNull()
            ?.get("createRaid")?.asObjectOrNull()
            ?.get("raid")?.asObjectOrNull()
            ?.get("id")?.jsonPrimitive?.contentOrNull
        return if (raidId != null) Result.Success(raidId) else Result.Error(Exception("Failed to start raid"))
    }

    suspend fun isChannelEditor(channelLogin: String, channelId: String, token: String): Result<Boolean> {
        if (channelLogin.isBlank() || channelId.isBlank() || token.isBlank()) {
            return Result.Error(Exception("Missing channel or token"))
        }
        val r = inlineQuery(CHANNEL_EDITOR_QUERY, token, buildJsonObject { put("login", channelLogin.lowercase()) })
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val channel = node?.get("data")?.asObjectOrNull()?.get("user")?.asObjectOrNull()
            ?: return Result.Error(Exception("Channel not found"))
        if (channel["id"]?.jsonPrimitive?.contentOrNull != channelId) {
            return Result.Error(Exception("Channel mismatch"))
        }
        val isEditor = channel["self"]?.asObjectOrNull()?.get("isEditor")?.jsonPrimitive?.booleanOrNull == true
        return Result.Success(isEditor)
    }

    private fun JsonArray.raidMutationFailure(): String? {
        val node = firstDataNode() ?: return "Empty response"
        (node["errors"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { errors ->
            return errors.first().asObjectOrNull()?.get("message")?.jsonPrimitive?.contentOrNull ?: errors.toString()
        }
        val data = node["data"]?.asObjectOrNull() ?: return "Empty response"
        for (payload in data.values) {
            val error = payload.asObjectOrNull()?.get("error") ?: continue
            if (error is JsonNull) continue
            return (error as? JsonPrimitive)?.contentOrNull
                ?: error.asObjectOrNull()?.let { obj ->
                    listOf("code", "message", "reason").firstNotNullOfOrNull { key ->
                        obj[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    }
                }
                ?: error.toString()
        }
        return null
    }

    suspend fun setChannelRole(
        channelId: String,
        targetLogin: String,
        role: ChannelRole,
        granted: Boolean,
        token: String
    ): Result<Unit> {
        val mutation = RoleMutation.of(role, granted)
        val r = persisted(mutation.operation, mutation.hash, token) {
            putJsonObject("input") {
                put("channelID", channelId)
                put(mutation.targetField, targetLogin.lowercase())
            }
        }
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstOrNull()?.jsonObject
            ?: return Result.Error(Exception("Empty response"))
        node["errors"]?.let { errors ->
            val message = (errors as? JsonArray)?.firstOrNull()?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            return Result.Error(Exception(message ?: errors.toString()))
        }
        val payload = node["data"]?.jsonObject?.get(mutation.payload) as? JsonObject
            ?: return Result.Error(Exception("No ${mutation.payload} payload"))
        val error = payload["error"]
        if (error != null && error !is JsonNull) {
            val code = (error as? JsonObject)?.let { obj ->
                obj["code"]?.jsonPrimitive?.contentOrNull ?: obj["message"]?.jsonPrimitive?.contentOrNull
            } ?: error.toString()
            return Result.Error(Exception(code))
        }
        return Result.Success(Unit)
    }

    private enum class RoleMutation(
        val operation: String,
        val hash: String,
        val payload: String,
        val targetField: String
    ) {
        MOD("ModUser", MOD_USER_HASH, "modUser", "targetLogin"),
        UNMOD("UnmodUser", UNMOD_USER_HASH, "unmodUser", "targetLogin"),
        VIP("VIPUser", VIP_USER_HASH, "grantVIP", "granteeLogin"),
        UNVIP("UnVIPUser", UNVIP_USER_HASH, "revokeVIP", "revokeeLogin");

        companion object {
            fun of(role: ChannelRole, granted: Boolean): RoleMutation = when (role) {
                ChannelRole.MODERATOR -> if (granted) MOD else UNMOD
                ChannelRole.VIP -> if (granted) VIP else UNVIP
            }
        }
    }

    suspend fun cancelRaidGql(sourceId: String, token: String): Result<Unit> =
        raidControl("CancelRaid", CANCEL_RAID_HASH, sourceId, token)

    suspend fun goRaidNow(sourceId: String, token: String): Result<Unit> =
        raidControl("GoRaid", GO_RAID_HASH, sourceId, token)

    private suspend fun raidControl(operation: String, hash: String, sourceId: String, token: String): Result<Unit> {
        val r = persisted(operation, hash, token) {
            putJsonObject("input") {
                put("sourceID", sourceId)
            }
        }
        if (r is Result.Error) return r
        (r as Result.Success).data.raidMutationFailure()?.let { return Result.Error(Exception(it)) }
        return Result.Success(Unit)
    }

    suspend fun getLatestModLogMessageBySender(
        channelId: String,
        senderId: String,
        token: String
    ): ModLogMessage? {
        val r = persisted("ViewerCardModLogsMessagesBySender", MODLOG_HASH, token) {
            put("channelID", channelId)
            put("senderID", senderId)
        }
        if (r !is Result.Success) return null
        val edges = r.data.firstOrNull()?.jsonObject
            ?.get("data")?.jsonObject
            ?.get("viewerCardModLogs")?.jsonObject
            ?.get("messages")?.jsonObject
            ?.get("edges")?.jsonArray ?: return null
        for (edge in edges) {
            val node = edge.jsonObject["node"]?.jsonObject ?: continue
            val isDeleted =
                node["isDeleted"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
            if (isDeleted) continue
            val id = node["id"]?.jsonPrimitive?.contentOrNull ?: continue
            if (id.isBlank()) continue
            val text =
                node["content"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
            val sentAt = parseIsoInstantOrNull(node["sentAt"]?.jsonPrimitive?.contentOrNull)
            return ModLogMessage(id, text, sentAt)
        }
        return null
    }

    suspend fun getUsercardMessagesBySender(
        channelId: String,
        senderId: String,
        cursor: String?,
        token: String
    ): GqlUsercardMessagePage? {
        val variables = buildJsonObject {
            put("channelID", channelId)
            put("senderID", senderId)
            if (!cursor.isNullOrBlank()) put("cursor", cursor)
        }
        val r = persistedTvBatch(
            listOf(Triple("ViewerCardModLogsMessagesBySender", MODLOG_HASH, variables)),
            token
        )
        if (r !is Result.Success) return null
        val messagesNode = r.data.dataNodeForOperation("ViewerCardModLogsMessagesBySender")
            ?.get("data")?.asObjectOrNull()
            ?.get("viewerCardModLogs")?.asObjectOrNull()
            ?.get("messages")?.asObjectOrNull() ?: return null
        val edges = messagesNode["edges"]?.asArrayOrNull() ?: return null
        val hasNextPage = messagesNode["pageInfo"]?.asObjectOrNull()
            ?.get("hasNextPage")?.asPrimitiveOrNull()?.contentOrNull?.toBooleanStrictOrNull() ?: false

        val messages = edges.mapNotNull { edge ->
            val entry = edge.asObjectOrNull() ?: return@mapNotNull null
            val node = entry["node"]?.asObjectOrNull() ?: return@mapNotNull null
            val id = node["id"]?.asPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null
            if (id.isBlank()) return@mapNotNull null
            GqlUsercardMessage(
                id = id,
                text = node["content"]?.asObjectOrNull()?.get("text")?.asPrimitiveOrNull()?.contentOrNull.orEmpty(),
                sentAtEpochMs = parseIsoInstantOrNull(node["sentAt"]?.asPrimitiveOrNull()?.contentOrNull),
                cursor = entry["cursor"]?.asPrimitiveOrNull()?.contentOrNull.orEmpty(),
                isDeleted = node["isDeleted"]?.asPrimitiveOrNull()?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                deletedBy = node["lastUpdatedBy"]?.asObjectOrNull()?.get("displayName")?.asPrimitiveOrNull()?.contentOrNull
            )
        }
        return GqlUsercardMessagePage(
            messages = messages,
            nextCursor = messages.lastOrNull()?.cursor,
            hasNextPage = hasNextPage
        )
    }

    suspend fun getModLogSummary(channelId: String, targetId: String, token: String): GqlModLogSummary? {
        if (channelId.isBlank() || targetId.isBlank() || token.isBlank()) return null
        val variables = buildJsonObject {
            put("channelID", channelId)
            put("targetID", targetId)
        }
        val r = inlineQuery(MOD_LOG_SUMMARY_QUERY, token, variables)
        if (r !is Result.Success) return null
        val node = r.data.firstDataNode()
        val modLogs = node?.get("data")?.asObjectOrNull()?.get("viewerCardModLogs")?.asObjectOrNull()
        if (modLogs == null) {
            Napier.w("Mod logs unavailable: ${node?.gqlErrorOrNull()}", tag = TAG)
            return null
        }
        val summary = ModLogSummaryParser.parse(modLogs, targetId)
        if (summary == null) Napier.w("Mod logs denied for this account", tag = TAG)
        return summary
    }

    suspend fun getChannelRewardTitles(channelLogin: String): Map<String, String>? {
        if (channelLogin.isBlank()) return null
        return try {
            val body = buildJsonObject {
                put("query", CHANNEL_REWARD_TITLES_QUERY)
                putJsonObject("variables") { put("login", channelLogin.lowercase()) }
            }
            val response = httpClient.post(GQL_ENDPOINT) {
                header("Client-Id", TwitchFirstPartyClient.WEB.clientId)
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
            if (!response.status.isSuccess()) return null
            val rewards = json.parseToJsonElement(response.bodyAsText()).asObjectOrNull()
                ?.get("data")?.asObjectOrNull()
                ?.get("channel")?.asObjectOrNull()
                ?.get("communityPointsSettings")?.asObjectOrNull()
                ?.get("customRewards")?.asArrayOrNull() ?: return null
            rewards.mapNotNull { element ->
                val reward = element.asObjectOrNull() ?: return@mapNotNull null
                val id = reward["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = reward["title"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                id to title
            }.toMap()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.w("Reward titles request failed: ${e.message}", tag = TAG)
            null
        }
    }

    suspend fun getChannelPointRewardsGql(
        channelLogin: String,
        token: String
    ): GqlChannelPointRewardsInfo? {
        val variables = buildJsonObject {
            put("channelLogin", channelLogin)
            putJsonArray("includeGoalTypes") { add("CREATOR"); add("BOOST") }
        }
        val r = persistedTvBatch(
            listOf(Triple("ChannelPointsContext", CHANNEL_POINTS_CONTEXT_HASH, variables)),
            token
        )
        if (r !is Result.Success) return null
        val node = r.data.dataNodeForOperation("ChannelPointsContext") ?: return null
        node.gqlErrorOrNull()?.let { return null }
        val data = node["data"]?.asObjectOrNull() ?: return null
        val community = data["community"]?.asObjectOrNull() ?: return null
        val channel = community["channel"]?.asObjectOrNull() ?: return null
        val settings = channel["communityPointsSettings"]?.asObjectOrNull() ?: return null
        val self = channel["self"]?.asObjectOrNull()
        val communityPoints = self?.get("communityPoints")?.asObjectOrNull()
        val balance = communityPoints?.get("balance")?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
        val availableClaimId = communityPoints?.get("availableClaim")?.asObjectOrNull()
            ?.get("id")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

        val customRewards = settings["customRewards"]?.asArrayOrNull().orEmpty()
            .mapNotNull { it.asObjectOrNull()?.let(::customRewardFromJson) }
        val automaticRewards = settings["automaticRewards"]?.asArrayOrNull().orEmpty()
            .mapNotNull { it.asObjectOrNull()?.let(::automaticRewardFromJson) }
        val rewards = customRewards + automaticRewards
        val settingsImageObj = settings["image"] as? JsonObject
        val currencyIconUrl = settingsImageObj?.get("png")?.jsonPrimitive?.contentOrNull
            ?: settingsImageObj?.get("url")?.jsonPrimitive?.contentOrNull

        return GqlChannelPointRewardsInfo(
            channelId = community["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            balance = balance,
            currencyIconUrl = currencyIconUrl,
            rewards = rewards,
            availableClaimId = availableClaimId
        )
    }

    private fun customRewardFromJson(obj: JsonObject): GqlChannelPointReward? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val pricingType = obj["pricingType"]?.jsonPrimitive?.contentOrNull ?: "POINTS"
        val cost = obj["cost"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
        if ((pricingType != "POINTS" && pricingType != "BITS") || cost <= 0) return null
        return GqlChannelPointReward(
            id = id,
            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            prompt = obj["prompt"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            cost = cost,
            pricingType = pricingType,
            isEnabled = obj.boolOrNull("isEnabled") == true && obj.boolOrNull("isPaused") != true,
            isInStock = obj.boolOrNull("isInStock") ?: true,
            isUserInputRequired = obj.boolOrNull("isUserInputRequired") ?: false,
            imageUrl = rewardImageUrl(obj),
            backgroundColor = parseHexColor(obj.stringOrNull("backgroundColor")),
            hasCustomImage = obj["image"] is JsonObject
        )
    }

    private fun automaticRewardFromJson(obj: JsonObject): GqlChannelPointReward? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val type = TwitchAutomaticRewardType.fromRaw(
            obj["type"]?.jsonPrimitive?.contentOrNull
        ) ?: return null
        val pricingType = obj["pricingType"]?.jsonPrimitive?.contentOrNull ?: "POINTS"
        val costKey = if (pricingType == "BITS") "bitsCost" else "cost"
        val defaultCostKey = if (pricingType == "BITS") "defaultBitsCost" else "defaultCost"
        val cost = obj.longOrNull(costKey)?.takeIf { it > 0 } ?: obj.longOrNull(defaultCostKey) ?: 0L
        if (cost <= 0) return null
        return GqlChannelPointReward(
            id = id,
            title = "",
            prompt = "",
            cost = cost,
            pricingType = pricingType,
            isEnabled = obj.boolOrNull("isEnabled") ?: false,
            isInStock = obj.boolOrNull("isInStock") ?: true,
            isUserInputRequired = false,
            imageUrl = rewardImageUrl(obj),
            automaticType = type,
            backgroundColor = parseHexColor(obj.stringOrNull("backgroundColor") ?: obj.stringOrNull("defaultBackgroundColor")),
            hasCustomImage = obj["image"] is JsonObject
        )
    }

    private fun rewardImageUrl(obj: JsonObject): String? {
        val image = obj["image"] as? JsonObject
        val defaultImage = obj["defaultImage"] as? JsonObject
        return image?.get("url4x")?.jsonPrimitive?.contentOrNull
            ?: image?.get("url2x")?.jsonPrimitive?.contentOrNull
            ?: defaultImage?.get("url4x")?.jsonPrimitive?.contentOrNull
            ?: defaultImage?.get("url2x")?.jsonPrimitive?.contentOrNull
    }

    private fun JsonObject.boolOrNull(key: String): Boolean? =
        this[key]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.longOrNull(key: String): Long? = stringOrNull(key)?.toLongOrNull()

    private fun parseHexColor(raw: String?): Long? {
        val hex = raw?.removePrefix("#")?.takeIf { it.length == 6 } ?: return null
        return hex.toLongOrNull(16)?.let { 0xFF000000 or it }
    }

    suspend fun unlockRandomSubEmoteGql(
        channelId: String,
        cost: Long,
        token: String
    ): Result<Unit> {
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("channelID", channelId)
                put("cost", cost)
                put("transactionID", randomHexId())
            }
        }
        val r = inlineQuery(UNLOCK_RANDOM_SUB_EMOTE_MUTATION, token, variables)
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val payload = node?.get("data")?.jsonObject
            ?.get("unlockRandomSubscriberEmote")?.jsonObject
            ?: return Result.Error(Exception("Failed to redeem reward"))
        val error = payload["error"]
        if (error != null && error !is JsonNull) {
            val message = error.jsonObject["code"]?.jsonPrimitive?.contentOrNull
                ?: error.jsonObject["message"]?.jsonPrimitive?.contentOrNull
            return Result.Error(Exception(message ?: "Failed to redeem reward"))
        }
        return Result.Success(Unit)
    }

    suspend fun redeemCustomRewardGql(
        channelId: String,
        reward: GqlChannelPointReward,
        textInput: String,
        token: String
    ): Result<GqlChannelPointRedeemResult> {
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("channelID", channelId)
                put("cost", reward.cost)
                put("pricingType", reward.pricingType)
                put("rewardID", reward.id)
                put("title", reward.title)
                put("transactionID", randomHexId())
                if (reward.prompt.isNotBlank()) put("prompt", reward.prompt)
                if (textInput.isNotBlank()) put("textInput", textInput)
            }
        }
        val r = persistedTvBatch(
            listOf(Triple("RedeemCustomReward", REDEEM_CUSTOM_REWARD_HASH, variables)),
            token
        )
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.dataNodeForOperation("RedeemCustomReward")
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val payload =
            node?.get("data")?.jsonObject?.get("redeemCommunityPointsCustomReward")?.jsonObject
        val err = payload?.get("error")
        if (err != null && err !is JsonNull) {
            val msg = err.jsonObject["message"]?.jsonPrimitive?.contentOrNull
                ?: err.jsonObject["code"]?.jsonPrimitive?.contentOrNull
            return Result.Error(Exception(msg ?: "Failed to redeem reward"))
        }
        if (payload == null) return Result.Error(Exception("Failed to redeem reward"))
        val balance = payload["balance"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
        return Result.Success(GqlChannelPointRedeemResult(balance))
    }

    private suspend fun inlineQuery(
        query: String,
        token: String,
        variables: JsonObject = buildJsonObject { }
    ): Result<JsonArray> {
        return try {
            val body = buildJsonArray {
                addJsonObject {
                    put("query", query)
                    put("variables", variables)
                }
            }
            val client = tokenResolver.clientFor(normalizeGqlToken(token))
            val response = httpClient.post(GQL_ENDPOINT) {
                sessionHeaders(client, token)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonArray.serializer(), body))
            }
            val text = response.bodyAsText()
            if (!response.status.isSuccess()) {
                Napier.w("GQL inline HTTP ${response.status.value}: $text", tag = TAG)
                return Result.Error(Exception("HTTP ${response.status.value}"))
            }
            Result.Success(json.parseToJsonElement(text).jsonArray)
        } catch (e: Exception) {
            Napier.w("GQL inline query failed: ${e.message}", tag = TAG)
            Result.Error(e)
        }
    }

    private fun HttpRequestBuilder.sessionHeaders(client: TwitchFirstPartyClient, token: String) {
        header("Client-Id", client.clientId)
        header("Client-Session-Id", sessionId)
        header("Client-Version", CLIENT_VERSION)
        client.origin?.let { header("Origin", it) }
        client.referer?.let { header("Referer", it) }
        header("User-Agent", client.userAgent)
        header("X-Device-Id", deviceId)
        header("Authorization", "OAuth ${normalizeGqlToken(token)}")
    }

    private fun HttpRequestBuilder.firstPartyHeaders(
        profile: GqlClientProfile,
        token: String,
        integrityToken: String?
    ) {
        header("Client-Id", profile.clientId)
        header("User-Agent", profile.userAgent)
        header("X-Device-Id", deviceId)
        header("Authorization", "OAuth ${normalizeGqlToken(token)}")
        if (profile.webHeaders) {
            header("Client-Session-Id", sessionId)
            header("Client-Version", CLIENT_VERSION)
        }
        integrityToken?.let { header("Client-Integrity", it) }
    }

    private suspend fun inlineProfileQuery(
        query: String,
        token: String,
        variables: JsonObject,
        profile: GqlClientProfile,
        integrityToken: String? = null
    ): Result<JsonArray> {
        return try {
            val body = buildJsonArray {
                addJsonObject {
                    put("query", query)
                    put("variables", variables)
                }
            }
            val response = httpClient.post(GQL_ENDPOINT) {
                firstPartyHeaders(profile, token, integrityToken)
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonArray.serializer(), body))
            }
            val text = response.bodyAsText()
            if (!response.status.isSuccess()) {
                Napier.w(
                    "GQL ${profile.label} HTTP ${response.status.value}: $text",
                    tag = TAG
                )
                val failure = if (response.status == HttpStatusCode.Unauthorized) {
                    GqlUnauthorizedException()
                } else {
                    Exception("HTTP ${response.status.value}")
                }
                return Result.Error(failure)
            }
            Result.Success(json.parseToJsonElement(text).jsonArray)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.w("GQL ${profile.label} query failed: ${e.message}", tag = TAG)
            Result.Error(e)
        }
    }

    private suspend fun integrityToken(profile: GqlClientProfile, token: String): String? {
        return try {
            val response = httpClient.post(INTEGRITY_ENDPOINT) {
                firstPartyHeaders(profile, token, null)
                contentType(ContentType.Application.Json)
                setBody("{}")
            }
            val text = response.bodyAsText()
            if (!response.status.isSuccess()) {
                Napier.w("GQL integrity HTTP ${response.status.value}: $text", tag = TAG)
                return null
            }
            json.parseToJsonElement(text).jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Napier.w("GQL integrity request failed: ${e.message}", tag = TAG)
            null
        }
    }

    override suspend fun channelGifConfig(channelId: String, token: String): Result<ChannelGifConfig> {
        if (channelId.isBlank() || token.isBlank()) return Result.Error(Exception("Missing channel or token"))
        val variables = buildJsonObject { put("channelID", channelId) }
        val r = inlineQuery(GIF_PICKER_CONFIG_QUERY, token, variables)
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val config = node?.get("data")?.asObjectOrNull()?.get("gifPickerConfig")?.asObjectOrNull()
            ?: return Result.Error(Exception("Empty gifPickerConfig response"))
        fun field(key: String) = config[key] as? JsonPrimitive
        val apiKey = field("apiKey")?.contentOrNull?.takeIf { it.length <= MAX_GIF_API_KEY_LENGTH }.orEmpty()
        val rating = when (field("contentRating")?.contentOrNull) {
            "PG_13" -> "pg-13"
            "G_PG" -> "pg"
            else -> "g"
        }
        return Result.Success(
            ChannelGifConfig(
                enabled = field("isEnabled")?.booleanOrNull == true && field("isAllowlisted")?.booleanOrNull == true,
                apiKey = apiKey,
                rating = rating
            )
        )
    }

    suspend fun sendGifMessage(
        channelId: String,
        gifId: String,
        gifUrl: String,
        token: String
    ): Result<Unit> {
        if (channelId.isBlank() || gifId.isBlank() || gifUrl.isBlank()) {
            return Result.Error(Exception("Invalid GIF payload"))
        }
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("channelID", channelId)
                put("gifID", gifId)
                put("gifURL", gifUrl)
            }
        }

        val r = firstPartyMutation(SEND_GIF_MUTATION, variables, token, payloadKey = "sendGifMessage")
        if (r is Result.Error) {
            return if (r.exception is GqlIntegrityRejectedException) Result.Error(SendGifException(INTEGRITY_FAILED_CODE)) else r
        }
        val error = (r as Result.Success).data["error"]
        if (error != null && error !is JsonNull) {
            val code = error.jsonPrimitive.contentOrNull ?: "SEND_FAILED"
            return Result.Error(SendGifException(code))
        }
        return Result.Success(Unit)
    }

    suspend fun getViewerChatRelationship(channelId: String, token: String): Result<ChatViewerRelationship> {
        if (channelId.isBlank() || token.isBlank()) return Result.Error(Exception("Missing channel or token"))
        val query = "query ChatoneViewerChatAccess(\$channelID: ID!) { currentUser { relationship(targetUserID: \$channelID) { followedAt subscriptionBenefit { tier } } } }"
        val result = inlineQuery(query, token, buildJsonObject { put("channelID", channelId) })
        if (result !is Result.Success) return Result.Error(result.exceptionOrNull() ?: Exception("Viewer relationship unavailable"))
        val node = result.data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val relationship = node?.get("data")?.asObjectOrNull()
            ?.get("currentUser")?.asObjectOrNull()?.get("relationship")?.asObjectOrNull()
            ?: return Result.Error(Exception("No viewer relationship"))
        val tier = relationship["subscriptionBenefit"]?.asObjectOrNull()
            ?.get("tier")?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
        return Result.Success(ChatViewerRelationship(
            followedAtEpochMs = parseIsoInstantOrNull(relationship["followedAt"]?.jsonPrimitive?.contentOrNull),
            subscriptionTier = if (tier >= 1000) tier / 1000 else tier
        ))
    }

    suspend fun isFollowing(channelId: String, token: String): Result<Boolean> {
        if (channelId.isBlank() || token.isBlank()) return Result.Error(Exception("Missing channel or token"))
        val r = inlineQuery(FOLLOW_STATE_QUERY, token, buildJsonObject { put("id", channelId) })
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val self = node?.get("data")?.asObjectOrNull()
            ?.get("user")?.asObjectOrNull()
            ?.get("self")?.asObjectOrNull()
            ?: return Result.Error(Exception("No viewer relationship"))
        return Result.Success(self["follower"] is JsonObject)
    }

    suspend fun setFollowing(channelId: String, follow: Boolean, token: String): Result<Unit> {
        if (channelId.isBlank() || token.isBlank()) return Result.Error(Exception("Missing channel or token"))
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("targetID", channelId)
                if (follow) put("disableNotifications", false)
            }
        }
        val r = if (follow) firstPartyMutation(FOLLOW_MUTATION, variables, token, payloadKey = "followUser")
        else firstPartyMutation(UNFOLLOW_MUTATION, variables, token, payloadKey = "unfollowUser")
        if (r is Result.Error) return r
        val error = (r as Result.Success).data["error"] as? JsonObject
        if (error != null) {
            return Result.Error(Exception(error["code"]?.jsonPrimitive?.contentOrNull ?: "FOLLOW_FAILED"))
        }
        return Result.Success(Unit)
    }

    suspend fun firstPartyCall(
        query: String,
        variables: JsonObject,
        token: String,
        payloadKey: String
    ): Result<JsonObject> = firstPartyMutation(query, variables, token, payloadKey)

    private suspend fun firstPartyMutation(
        query: String,
        variables: JsonObject,
        token: String,
        payloadKey: String
    ): Result<JsonObject> {
        var lastError: Result.Error? = null
        val owner = tokenResolver.clientFor(normalizeGqlToken(token)).clientId
        for (profile in FIRST_PARTY_MUTATION_PROFILES.sortedByDescending { it.clientId == owner }) {
            val integrity = if (profile.useIntegrity) {
                integrityToken(profile, token) ?: continue
            } else {
                null
            }
            val r = inlineProfileQuery(
                query = query,
                token = token,
                variables = variables,
                profile = profile,
                integrityToken = integrity
            )
            if (r is Result.Error) {
                lastError = r
                continue
            }
            val node = (r as Result.Success).data.firstDataNode()
            if (node.isIntegrityRejection()) {
                Napier.w("$payloadKey: ${profile.label} rejected by the integrity gate", tag = TAG)
                lastError = Result.Error(GqlIntegrityRejectedException())
                continue
            }
            node?.gqlErrorOrNull()?.let {
                Napier.w("$payloadKey: ${profile.label} answered $it", tag = TAG)
                return Result.Error(GqlServerException(it))
            }
            val payload = node?.get("data")?.asObjectOrNull()?.get(payloadKey)?.asObjectOrNull()
                ?: return Result.Error(Exception("Empty $payloadKey response"))
            Napier.d("$payloadKey: ${profile.label} passed the integrity gate", tag = TAG)
            return Result.Success(payload)
        }
        return lastError ?: Result.Error(GqlIntegrityRejectedException())
    }

    private fun JsonObject?.isIntegrityRejection(): Boolean {
        val errors = this?.get("errors")?.jsonArray ?: return false
        return errors.any { entry ->
            val obj = entry as? JsonObject ?: return@any false
            val code = obj["extensions"]?.jsonObject?.get("code")?.jsonPrimitive?.contentOrNull
            val message = obj["message"]?.jsonPrimitive?.contentOrNull
            code == "IntegrityCheckFailed" || message?.contains("integrity", ignoreCase = true) == true
        }
    }

    private fun JsonArray.firstDataNode() = firstOrNull() as? JsonObject
    private fun JsonObject.gqlErrorOrNull(): String? =
        get("errors")?.let { it.toString() }

    private fun JsonElement.asObjectOrNull(): JsonObject? = this as? JsonObject
    private fun JsonElement.asArrayOrNull(): JsonArray? = this as? JsonArray
    private fun JsonElement.asPrimitiveOrNull(): JsonPrimitive? = this as? JsonPrimitive

    suspend fun validateCustomToken(token: String): GqlTokenIdentity? {
        val q = "query ChatoneValidateToken { currentUser { id login displayName } }"
        val r = inlineQuery(q, token)
        if (r !is Result.Success) return null
        val node = r.data.firstDataNode() ?: return null
        if (node.gqlErrorOrNull() != null) return null
        val user = node["data"]?.jsonObject?.get("currentUser")?.jsonObject ?: return null
        val id = user["id"]?.jsonPrimitive?.contentOrNull ?: return null
        if (id.isBlank()) return null
        return GqlTokenIdentity(
            userId = id,
            login = user["login"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            displayName = user["displayName"]?.jsonPrimitive?.contentOrNull.orEmpty()
        )
    }

    suspend fun getUserDossier(
        login: String,
        channelId: String,
        token: String
    ): GqlUserDossier? {
        if (login.isBlank()) return null
        val relationship = if (channelId.isNotBlank()) {
            "relationship(targetUserID: \$channelID) { followedAt subscriptionBenefit { tier } }"
        } else ""

        val query = """
            query ChatoneUserDossier(${'$'}login: String!${if (relationship.isNotEmpty()) ", \$channelID: ID!" else ""}) {
              user(login: ${'$'}login) {
                id login displayName createdAt description language
                primaryTeam { name }
                roles { isPartner isAffiliate isStaff }
                followers { totalCount }
                videos(first: 1) { edges { node { id } } }
                stream { viewersCount createdAt game { name } }
                lastBroadcast { startedAt game { name } }
                $relationship
              }
            }
        """.trimIndent()

        val variables = buildJsonObject {
            put("login", login.lowercase())
            if (relationship.isNotEmpty()) put("channelID", channelId)
        }

        val r = inlineQuery(query, token, variables)
        if (r !is Result.Success) return null
        val user = r.data.firstDataNode()
            ?.get("data")?.asObjectOrNull()
            ?.get("user")?.asObjectOrNull() ?: return null

        val id = user["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val roles = user["roles"]?.asObjectOrNull()
        val stream = user["stream"]?.asObjectOrNull()
        val lastBroadcast = user["lastBroadcast"]?.asObjectOrNull()
        val rel = user["relationship"]?.asObjectOrNull()

        return GqlUserDossier(
            userId = id,
            login = user["login"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            displayName = user["displayName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            createdAtEpochMs = parseIsoInstantOrNull(user["createdAt"]?.jsonPrimitive?.contentOrNull),
            bio = user["description"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            language = user["language"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            teamName = user["primaryTeam"]?.asObjectOrNull()
                ?.get("name")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
            followerCount = user["followers"]?.asObjectOrNull()
                ?.get("totalCount")?.jsonPrimitive?.intOrNull,
            isPartner = roles?.get("isPartner")?.jsonPrimitive?.booleanOrNull == true,
            isAffiliate = roles?.get("isAffiliate")?.jsonPrimitive?.booleanOrNull == true,
            isStaff = roles?.get("isStaff")?.jsonPrimitive?.booleanOrNull == true,
            hasVideos = user["videos"]?.asObjectOrNull()
                ?.get("edges")?.asArrayOrNull()?.isNotEmpty() == true,
            liveViewers = stream?.get("viewersCount")?.jsonPrimitive?.intOrNull,
            liveGame = stream?.get("game")?.asObjectOrNull()
                ?.get("name")?.jsonPrimitive?.contentOrNull,
            liveSinceEpochMs = parseIsoInstantOrNull(stream?.get("createdAt")?.jsonPrimitive?.contentOrNull),
            lastBroadcastEpochMs = parseIsoInstantOrNull(
                lastBroadcast?.get("startedAt")?.jsonPrimitive?.contentOrNull
            ),
            lastBroadcastGame = lastBroadcast?.get("game")?.asObjectOrNull()
                ?.get("name")?.jsonPrimitive?.contentOrNull,
            followedChannelAtEpochMs = parseIsoInstantOrNull(
                rel?.get("followedAt")?.jsonPrimitive?.contentOrNull
            ),
            subscriptionTier = rel?.get("subscriptionBenefit")?.asObjectOrNull()
                ?.get("tier")?.jsonPrimitive?.contentOrNull
        )
    }

    suspend fun getAutoModProfile(
        login: String,
        channelLogin: String,
        channelId: String,
        token: String
    ): AutoModProfile? {
        if (login.isBlank() || channelLogin.isBlank() || channelId.isBlank()) return null
        val variables = buildJsonObject {
            put("login", login.lowercase())
            put("channelLogin", channelLogin.lowercase())
            put("channelID", channelId)
        }
        val r = inlineQuery(AutoModProfileParser.QUERY, token, variables)
        if (r !is Result.Success) return null
        val user = r.data.firstDataNode()
            ?.get("data")?.asObjectOrNull()
            ?.get("user")?.asObjectOrNull() ?: return null
        return AutoModProfileParser.parse(user)
    }

    suspend fun getUserDisplayBadges(
        login: String,
        channelLogin: String,
        token: String
    ): List<GqlDisplayBadge> {
        if (login.isBlank()) return emptyList()
        val scoped = channelLogin.isNotBlank()
        val badgesField =
            if (scoped) "displayBadges(channelLogin: \$channelLogin)" else "displayBadges"

        val query = """
            query ChatoneUserBadges(${'$'}login: String!${if (scoped) ", \$channelLogin: String!" else ""}) {
              user(login: ${'$'}login) {
                id
                $badgesField { setID version title description imageURL }
              }
            }
        """.trimIndent()

        val variables = buildJsonObject {
            put("login", login.lowercase())
            if (scoped) put("channelLogin", channelLogin.lowercase())
        }

        val r = inlineQuery(query, token, variables)
        if (r !is Result.Success) return emptyList()
        val badges = r.data.firstDataNode()
            ?.get("data")?.asObjectOrNull()
            ?.get("user")?.asObjectOrNull()
            ?.get("displayBadges")?.asArrayOrNull() ?: return emptyList()

        return badges.mapNotNull { element ->
            val node = element.asObjectOrNull() ?: return@mapNotNull null
            val imageUrl = node["imageURL"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val setId = node["setID"]?.jsonPrimitive?.contentOrNull.orEmpty()
            GqlDisplayBadge(
                setId = setId,
                version = node["version"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                title = node["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: setId,
                description = node["description"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() },
                imageUrl = upscaleBadgeUrl(imageUrl)
            )
        }
    }

    private fun upscaleBadgeUrl(url: String): String =
        if (url.endsWith("/1")) url.dropLast(1) + "2" else url

    suspend fun createPollGql(
        channelId: String,
        title: String,
        choices: List<String>,
        durationSeconds: Int,
        pointsPerVote: Int?,
        token: String
    ): Result<Unit> {
        val r = persisted("CreatePoll", CREATE_POLL_HASH, token) {
            putJsonObject("input") {
                put("title", title)
                put("durationSeconds", durationSeconds)
                put("ownedBy", channelId)
                put("multichoiceEnabled", true)
                put("isCommunityPointsVotingEnabled", pointsPerVote != null)
                put("communityPointsCost", pointsPerVote ?: 0)
                putJsonArray("choices") {
                    choices.forEach { c -> addJsonObject { put("title", c) } }
                }
            }
        }
        return finishPollMutation(r, "createPoll", "Failed to create poll")
    }

    suspend fun getViewablePollGql(channelLogin: String, token: String): PollData? {
        val r = persisted("ChannelPollContext_GetViewablePoll", GET_VIEWABLE_POLL_HASH, token) {
            put("login", channelLogin)
        }
        if (r !is Result.Success) return null
        val data = r.data.firstDataNode()?.get("data")?.asObjectOrNull() ?: return null
        val context = data["channel"]?.asObjectOrNull() ?: data["user"]?.asObjectOrNull() ?: return null
        val poll = context["viewablePoll"]?.asObjectOrNull() ?: return null
        val id = poll["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = poll["title"]?.jsonPrimitive?.contentOrNull ?: return null
        val choices = poll["choices"]?.asArrayOrNull()?.mapNotNull { c ->
            val co = c.asObjectOrNull() ?: return@mapNotNull null
            val cid = co["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val votes = co["votes"]?.asObjectOrNull()
            PollChoice(
                id = cid,
                title = co["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                votes = votes?.get("base")?.jsonPrimitive?.intOrNull ?: 0,
                channelPointsVotes = votes?.get("communityPoints")?.jsonPrimitive?.intOrNull ?: 0
            )
        }.orEmpty()
        if (choices.isEmpty()) return null
        val settings = poll["settings"]?.asObjectOrNull()
        val cpVotes = settings?.get("communityPointsVotes")?.asObjectOrNull()
        val remainingMs = poll["remainingDurationMilliseconds"]?.jsonPrimitive?.longOrNull
        val selfChoiceId = poll["self"]?.asObjectOrNull()
            ?.get("voter")?.asObjectOrNull()
            ?.get("choices")?.asArrayOrNull()?.firstOrNull()?.asObjectOrNull()
            ?.get("pollChoice")?.asObjectOrNull()
            ?.get("id")?.jsonPrimitive?.contentOrNull
        return PollData(
            id = id,
            title = title,
            choices = choices,
            channelPointsVotingEnabled = cpVotes?.get("isEnabled")?.jsonPrimitive?.booleanOrNull
                ?: false,
            channelPointsPerVote = cpVotes?.get("cost")?.jsonPrimitive?.intOrNull ?: 0,
            status = poll["status"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            duration = ((remainingMs ?: 0L) / 1000L).toInt(),
            selfVoteChoiceId = selfChoiceId,
            remainingMs = remainingMs,
            receivedAtMs = Clock.System.now().toEpochMilliseconds()
        )
    }

    suspend fun terminatePollGql(
        pollId: String,
        currentUserId: String?,
        token: String
    ): Result<Unit> {
        val entries = buildList {
            add(
                Triple(
                    "TerminatePoll",
                    TERMINATE_POLL_HASH,
                    buildJsonObject { putJsonObject("input") { put("pollID", pollId) } }
                )
            )
            if (!currentUserId.isNullOrBlank()) {
                add(
                    Triple(
                        "Core_Services_Spade_ChatEvent_User",
                        SPADE_CHAT_EVENT_HASH,
                        buildJsonObject { put("id", currentUserId) }
                    )
                )
            }
        }
        val r = persistedTvBatch(entries, token)
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.dataNodeForOperation("TerminatePoll")
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val returnedPollId = node?.get("data")?.jsonObject
            ?.get("terminatePoll")?.jsonObject
            ?.get("poll")?.jsonObject
            ?.get("id")?.jsonPrimitive?.contentOrNull
        if (returnedPollId.isNullOrEmpty() || returnedPollId != pollId) {
            return Result.Error(Exception("Failed to end poll"))
        }
        return Result.Success(Unit)
    }

    suspend fun archivePollGql(pollId: String, token: String): Result<Unit> {
        val r = persisted("ArchivePoll", ARCHIVE_POLL_HASH, token) {
            putJsonObject("input") { put("pollID", pollId) }
        }
        return finishPollMutation(r, "archivePoll", "Failed to delete poll")
    }

    suspend fun voteInPollGql(
        pollId: String,
        choiceId: String,
        userId: String,
        extraVotes: Int,
        pointsPerVote: Int?,
        token: String
    ): Result<Unit> {
        if (extraVotes > 0 && (pointsPerVote == null || pointsPerVote <= 0)) {
            return Result.Error(Exception("Paid voting is enabled, but the point cost is unknown"))
        }
        val variables = buildJsonObject {
            putJsonObject("input") {
                put("pollID", pollId)
                put("choiceID", choiceId)
                put("userID", userId)
                put("voteID", randomUuid())
                if (extraVotes > 0) {
                    putJsonObject("tokens") { put("channelPoints", extraVotes * pointsPerVote!!) }
                }
            }
        }
        val r = inlineQuery(VOTE_IN_POLL_MUTATION, token, variables)
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val payload = node?.get("data")?.jsonObject?.get("voteInPoll")?.jsonObject
        val err = payload?.get("error")
        if (err != null && err !is JsonNull) {
            val code = err.jsonObject["code"]?.jsonPrimitive?.contentOrNull
            return Result.Error(Exception(code ?: "Failed to vote"))
        }
        return Result.Success(Unit)
    }

    private fun finishPollMutation(
        r: Result<JsonArray>,
        field: String,
        failMsg: String
    ): Result<Unit> {
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val payload = node?.get("data")?.jsonObject?.get(field)?.jsonObject
        val err = payload?.get("error")
        if (err != null && err !is JsonNull) {
            val msg = err.jsonObject["message"]?.jsonPrimitive?.contentOrNull
                ?: err.jsonObject["code"]?.jsonPrimitive?.contentOrNull
            return Result.Error(Exception(msg ?: failMsg))
        }
        return Result.Success(Unit)
    }

    suspend fun createPredictionGql(
        channelId: String,
        title: String,
        outcomes: List<String>,
        windowSeconds: Int,
        token: String
    ): Result<Unit> {
        val r = persisted("createPredictionEvent", CREATE_PREDICTION_HASH, token) {
            putJsonObject("input") {
                put("channelID", channelId)
                put("title", title)
                put("predictionWindowSeconds", windowSeconds)
                putJsonArray("outcomes") {
                    outcomes.forEachIndexed { i, o ->
                        addJsonObject {
                            put("title", o)
                            put("color", if (i % 2 == 0) "BLUE" else "PINK")
                        }
                    }
                }
            }
        }
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val payload = node?.get("data")?.jsonObject?.get("createPredictionEvent")?.jsonObject
        val err = payload?.get("error")
        if (err != null && err !is JsonNull) {
            val msg = err.jsonObject["message"]?.jsonPrimitive?.contentOrNull
                ?: err.jsonObject["code"]?.jsonPrimitive?.contentOrNull
            return Result.Error(Exception(msg ?: "Failed to create prediction"))
        }
        return Result.Success(Unit)
    }

    suspend fun getActivePredictionGql(channelLogin: String, token: String): PredictionData? {
        val q = """
            query ChannelPointsPredictionContext(${'$'}channelLogin: String!) {
              channel(name: ${'$'}channelLogin) {
                id
                activePredictionEvents {
                  id title status predictionWindowSeconds createdAt lockedAt
                  outcomes { id title color totalUsers totalPoints }
                }
                lockedPredictionEvents {
                  id title status predictionWindowSeconds createdAt lockedAt
                  outcomes { id title color totalUsers totalPoints }
                }
              }
            }
        """.trimIndent()
        val r = inlineQuery(q, token, buildJsonObject { put("channelLogin", channelLogin) })
        if (r !is Result.Success) return null
        val channel = r.data.firstDataNode()?.get("data")?.asObjectOrNull()?.get("channel")?.asObjectOrNull()
            ?: return null
        val events = (channel["activePredictionEvents"]?.asArrayOrNull()?.toList().orEmpty()) +
                (channel["lockedPredictionEvents"]?.asArrayOrNull()?.toList().orEmpty())
        val ev = events.firstOrNull()?.asObjectOrNull() ?: return null
        val id = ev["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = ev["title"]?.jsonPrimitive?.contentOrNull ?: return null
        val outcomes = ev["outcomes"]?.asArrayOrNull()?.mapNotNull { o ->
            val oo = o.asObjectOrNull() ?: return@mapNotNull null
            val oid = oo["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            PredictionOutcome(
                id = oid,
                title = oo["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                users = oo["totalUsers"]?.jsonPrimitive?.intOrNull ?: 0,
                channelPoints = oo["totalPoints"]?.jsonPrimitive?.intOrNull ?: 0,
                color = oo["color"]?.jsonPrimitive?.contentOrNull ?: "BLUE"
            )
        }.orEmpty()
        if (outcomes.isEmpty()) return null
        return PredictionData(
            id = id,
            title = title,
            outcomes = outcomes,
            predictionWindow = ev["predictionWindowSeconds"]?.jsonPrimitive?.intOrNull ?: 0,
            status = ev["status"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            createdAt = ev["createdAt"]?.jsonPrimitive?.contentOrNull,
            lockedAt = ev["lockedAt"]?.jsonPrimitive?.contentOrNull
        )
    }

    suspend fun lockPredictionGql(eventId: String, token: String): Result<Unit> {
        val r = persisted("LockPrediction", LOCK_PREDICTION_HASH, token) {
            putJsonObject("input") { put("id", eventId) }
        }
        if (r is Result.Error) return r
        (r as Result.Success).data.firstDataNode()?.gqlErrorOrNull()
            ?.let { return Result.Error(Exception(it)) }
        return Result.Success(Unit)
    }

    suspend fun cancelPredictionGql(eventId: String, token: String): Result<Unit> {
        val r = persisted("DeletePrediction", DELETE_PREDICTION_HASH, token) {
            putJsonObject("input") { put("id", eventId) }
        }
        if (r is Result.Error) return r
        (r as Result.Success).data.firstDataNode()?.gqlErrorOrNull()
            ?.let { return Result.Error(Exception(it)) }
        return Result.Success(Unit)
    }

    suspend fun resolvePredictionGql(
        eventId: String,
        outcomeId: String,
        token: String
    ): Result<Unit> {
        val r = persisted("ResolvePrediction", RESOLVE_PREDICTION_HASH, token) {
            putJsonObject("input") {
                put("eventID", eventId)
                put("outcomeID", outcomeId)
            }
        }
        if (r is Result.Error) return r
        (r as Result.Success).data.firstDataNode()?.gqlErrorOrNull()
            ?.let { return Result.Error(Exception(it)) }
        return Result.Success(Unit)
    }

    suspend fun makePredictionGql(
        eventId: String,
        outcomeId: String,
        points: Int,
        token: String
    ): Result<Unit> {
        val r = persisted("MakePrediction", MAKE_PREDICTION_HASH, token) {
            putJsonObject("input") {
                put("eventID", eventId)
                put("outcomeID", outcomeId)
                put("points", points)
                put("transactionID", randomUuid().replace("-", ""))
            }
        }
        if (r is Result.Error) return r
        val node = (r as Result.Success).data.firstDataNode()
        node?.gqlErrorOrNull()?.let { return Result.Error(Exception(it)) }
        val payload = node?.get("data")?.jsonObject?.get("makePrediction")?.jsonObject
        val err = payload?.get("error")
        if (err != null && err !is JsonNull) {
            val code = err.jsonObject["code"]?.jsonPrimitive?.contentOrNull
            return Result.Error(Exception(code ?: "Failed to place prediction"))
        }
        return Result.Success(Unit)
    }

    companion object {
        private const val TAG = "TwitchGql"
        private const val GQL_ENDPOINT = "https://gql.twitch.tv/gql"
        private const val CLIENT_VERSION = "ef928475-9403-42f2-8a34-55784bd08e16"
        private const val INTEGRITY_ENDPOINT = "https://gql.twitch.tv/integrity"
        private const val INTEGRITY_FAILED_CODE = "INTEGRITY_CHECK_FAILED"
        private const val ANDROID_CLIENT_ID = "kd1unb4b3q4t58fwlpcbzcbnm76a8fp"
        private const val IOS_CLIENT_ID = "851cqzxpb9bqu9z6galvkkzsc5dy24"
        private const val ANDROID_USER_AGENT = "tv.twitch.android.app/24.2.0/2402000 (Linux; U; Android 13)"
        private const val IOS_USER_AGENT = "Twitch/1400 CFNetwork/1494.0.7 Darwin/23.4.0"
        private val FIRST_PARTY_MUTATION_PROFILES = listOf(
            GqlClientProfile("android", ANDROID_CLIENT_ID, ANDROID_USER_AGENT),
            GqlClientProfile("ios", IOS_CLIENT_ID, IOS_USER_AGENT),
            GqlClientProfile("tv", TwitchFirstPartyClient.TV.clientId, TwitchFirstPartyClient.TV.userAgent),
            GqlClientProfile(
                "web",
                TwitchFirstPartyClient.WEB.clientId,
                TwitchFirstPartyClient.WEB.userAgent,
                webHeaders = true,
                useIntegrity = true
            )
        )
        private const val MAX_GIF_API_KEY_LENGTH = 512
        private const val GIF_PICKER_CONFIG_QUERY =
            "query ChatoneGifPickerConfig(\$channelID: ID!) { " +
                    "gifPickerConfig(channelID: \$channelID) { isEnabled isAllowlisted apiKey contentRating } }"
        private const val FOLLOW_STATE_QUERY =
            "query ChatoneFollowState(\$id: ID!) { user(id: \$id) { self { follower { followedAt } } } }"
        private const val FOLLOW_MUTATION =
            "mutation ChatoneFollowUser(\$input: FollowUserInput!) { " +
                    "followUser(input: \$input) { follow { followedAt } error { code } } }"
        private const val UNFOLLOW_MUTATION =
            "mutation ChatoneUnfollowUser(\$input: UnfollowUserInput!) { " +
                    "unfollowUser(input: \$input) { follow { followedAt } } }"
        private const val SEND_GIF_MUTATION =
            "mutation ChatoneSendGif(\$input: SendGifMessageInput!) { " +
                    "sendGifMessage(input: \$input) { error } }"
        private const val SPADE_CHAT_EVENT_HASH =
            "9cb0f182474382a0e72e817318460eeefc7c1cab0d163ac064a603d850b085ea"
        private const val PIN_HASH =
            "214191369c21f1ad67ac074795d53832329c70e4088c979040c9f86334a7d736"
        private const val UNPIN_HASH =
            "86409b9c86510bdc9f2c6d8e58fdc4041963c001de53577160ab649e03334511"
        private const val GET_PIN_HASH =
            "2d099d4c9b6af80a07d8440140c4f3dbb04d516b35c401aab7ce8f60765308d5"
        private const val MODLOG_HASH =
            "eb4e9869e1bb0b3ed553e1ed657fa09f8553781093569c3a5813ad09ee9c0776"
        private const val MOD_LOG_ACTIONS_FRAGMENT =
            "fragment chatoneModActions on ModLogsTargetedActionsResult { " +
                    "... on ModLogsTargetedActionsError { code } " +
                    "... on ModLogsTargetedActionsConnection { count edges { node { id type timestamp " +
                    "localizedLabel { fallbackString localizedStringFragments { token { " +
                    "... on ModActionsLocalizedTextToken { text } ... on User { id login } } } } } } } }"
        private const val MOD_LOG_SUMMARY_QUERY =
            "query ChatoneModLogSummary(\$channelID: ID!, \$targetID: ID!) { " +
                    "viewerCardModLogs(channelID: \$channelID, targetID: \$targetID) { " +
                    "messages(first: 1, excludeModActions: true) { " +
                    "... on ViewerCardModLogsMessagesConnection { count } ... on ViewerCardModLogsMessagesError { code } } " +
                    "bans: targetedActions(first: 99, type: BAN) { ...chatoneModActions } " +
                    "timeouts: targetedActions(first: 99, type: TIMEOUT) { ...chatoneModActions } " +
                    "unbans: targetedActions(first: 99, type: UNBAN) { ...chatoneModActions } " +
                    "untimeouts: targetedActions(first: 99, type: UNTIMEOUT) { ...chatoneModActions } " +
                    "warnings: targetedActions(first: 99, type: WARN) { ...chatoneModActions } } } " +
                    MOD_LOG_ACTIONS_FRAGMENT
        private const val CHANNEL_REWARD_TITLES_QUERY =
            "query ChatoneRewardTitles(\$login: String!) { channel(name: \$login) { " +
                    "communityPointsSettings { customRewards { id title } } } }"
        private const val CLAIM_POINTS_HASH =
            "46aaeebe02c99afdf4fc97c7c0cba964124bf6b0af229395f1f6d1feed05b3d0"
        private const val CREATE_RAID_HASH =
            "f4fc7ac482599d81dfb6aa37100923c8c9edeea9ca2be854102a6339197f840a"
        private const val CANCEL_RAID_HASH =
            "42a2a699ac85256d72fff2471c75803f7ffbc767ba790725de5ad5d6e0163648"
        private const val GO_RAID_HASH =
            "878ca88bed0c5a5f0687ad07562cffc0bf6a3136f15e5015c0f5f5f7f367f70a"
        private const val CHANNEL_EDITOR_QUERY =
            "query ChatoneChannelEditor(\$login: String!) { user(login: \$login) { id self { isEditor } } }"
        private const val MOD_USER_HASH =
            "46da4ec4229593fe4b1bce911c75625c299638e228262ff621f80d5067695a8a"
        private const val UNMOD_USER_HASH =
            "1ed42ccb3bc3a6e79f51e954a2df233827f94491fbbb9bd05b22b1aaaf219b8b"
        private const val VIP_USER_HASH =
            "e8c397f1ed8b1fdbaa201eedac92dd189ecfb2d828985ec159d4ae77f9920170"
        private const val UNVIP_USER_HASH =
            "2ce4fcdf6667d013aa1f820010e699d1d4abdda55e26539ecf4efba8aff2d661"

        private const val CREATE_POLL_HASH =
            "4b1461a13fe166a59044961db192747d606f71a89abc3bfdecf79fe862d205cf"
        private const val GET_VIEWABLE_POLL_HASH =
            "e83188a3836c636393df3191665e543a03733d7c51d3ade3d85e42aa46c2bf55"
        private const val TERMINATE_POLL_HASH =
            "2701ef0594dae5f532ce68e58cc3036a6d020755eef49927f98c14017fd819b2"
        private const val ARCHIVE_POLL_HASH =
            "444ead3d68d94601cb66519e36c9f6c6fd9ba8b827a4299b8ed3604e57918d92"
        private const val CREATE_PREDICTION_HASH =
            "92268878ac4abe722bcdcba85a4e43acdd7a99d86b05851759e1d8f385cc32ea"
        private const val LOCK_PREDICTION_HASH =
            "1f2b1eb44af35f055308e78ffbe81c2f958408f9b32d076a759a84ab213285d4"
        private const val DELETE_PREDICTION_HASH =
            "35d375614e426624456ee7be4a2e0fbc0a410c0a91c21f6044cb3cd5c38c4e4d"
        private const val RESOLVE_PREDICTION_HASH =
            "10c803ec11bb8c2957d66bc6a47349dc3c5f51d694585b5ebc37ba656da413c1"
        private const val MAKE_PREDICTION_HASH =
            "b44682ecc88358817009f20e69d75081b1e58825bb40aa53d5dbadcc17c881d8"
        private val VOTE_IN_POLL_MUTATION = """
            mutation VoteInPoll(${'$'}input: VoteInPollInput!) {
                voteInPoll(input: ${'$'}input) {
                    error { code }
                }
            }
        """.trimIndent()
        private val UNLOCK_RANDOM_SUB_EMOTE_MUTATION = """
            mutation ChatoneUnlockRandomSubEmote(${'$'}input: UnlockRandomSubscriberEmoteInput!) {
              unlockRandomSubscriberEmote(input: ${'$'}input) {
                error { code }
                emote { id token }
              }
            }
        """.trimIndent()
        private const val CHANNEL_POINTS_CONTEXT_HASH =
            "7fe050e3761eb2cf258d70ee1a21cbd76fa8cf3d7e7b12fc437e7029d446b5e3"
        private const val REDEEM_CUSTOM_REWARD_HASH =
            "d56249a7adb4978898ea3412e196688d4ac3cea1c0c2dfd65561d229ea5dcc42"
    }
}

private data class GqlClientProfile(
    val label: String,
    val clientId: String,
    val userAgent: String,
    val webHeaders: Boolean = false,
    val useIntegrity: Boolean = false
)

class SendGifException(val code: String) : Exception(code)

class GqlIntegrityRejectedException : Exception("Rejected by the Twitch integrity check")

class GqlUnauthorizedException : Exception("Twitch rejected the token for this client")

class GqlServerException(errors: String) : Exception(errors)
