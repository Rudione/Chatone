package io.rudione.chatone.platform.kick.api

import io.ktor.http.HttpMethod
import io.ktor.http.encodeURLParameter
import io.ktor.http.encodeURLPathPart
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.platform.kick.api.dto.KickRedemptionPageDto
import io.rudione.chatone.platform.kick.api.dto.KickResolveResultDto
import io.rudione.chatone.platform.kick.api.dto.KickRewardItemDto
import io.rudione.chatone.platform.kick.api.dto.KickRewardListDto
import io.rudione.chatone.platform.kick.api.dto.KickUsersDto
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonArray

internal class KickRewardsApi(private val http: KickHttp) {

    suspend fun rewards(token: String): PlatformOutcome<KickRewardListDto> =
        http.get("$BASE/channels/rewards", KickRewardListDto.serializer(), LIST_MAX_BYTES, bearer = token)

    suspend fun create(token: String, body: JsonObject): PlatformOutcome<KickRewardItemDto> =
        http.send(HttpMethod.Post, "$BASE/channels/rewards", body, KickRewardItemDto.serializer(), ITEM_MAX_BYTES, token)

    suspend fun update(token: String, rewardId: String, body: JsonObject): PlatformOutcome<KickRewardItemDto> =
        http.send(HttpMethod.Patch, "$BASE/channels/rewards/${rewardId.encodeURLPathPart()}", body, KickRewardItemDto.serializer(), ITEM_MAX_BYTES, token)

    suspend fun delete(token: String, rewardId: String): PlatformOutcome<Unit> =
        http.call(HttpMethod.Delete, "$BASE/channels/rewards/${rewardId.encodeURLPathPart()}", null, token)

    suspend fun pending(token: String, rewardId: String?, cursor: String?): PlatformOutcome<KickRedemptionPageDto> {
        val query = buildList {
            add("status=pending")
            rewardId?.let { add("reward_id=${it.encodeURLParameter()}") }
            cursor?.let { add("cursor=${it.encodeURLParameter()}") }
        }.joinToString("&")
        return http.get("$BASE/channels/rewards/redemptions?$query", KickRedemptionPageDto.serializer(), PAGE_MAX_BYTES, bearer = token)
    }

    suspend fun resolve(token: String, ids: List<String>, accept: Boolean): PlatformOutcome<KickResolveResultDto> {
        val body = buildJsonObject { put("ids", JsonArray(ids.map(::JsonPrimitive))) }
        val action = if (accept) "accept" else "reject"
        return http.post("$BASE/channels/rewards/redemptions/$action", body, KickResolveResultDto.serializer(), ITEM_MAX_BYTES, bearer = token)
    }

    suspend fun users(token: String, ids: List<Long>): PlatformOutcome<KickUsersDto> =
        http.get("$BASE/users?" + ids.joinToString("&") { "id=$it" }, KickUsersDto.serializer(), LIST_MAX_BYTES, bearer = token)

    private companion object {
        const val BASE = "https://api.kick.com/public/v1"
        const val LIST_MAX_BYTES = 256 * 1024
        const val ITEM_MAX_BYTES = 64 * 1024
        const val PAGE_MAX_BYTES = 1024 * 1024
    }
}
