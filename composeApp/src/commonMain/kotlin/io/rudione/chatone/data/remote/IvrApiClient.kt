package io.rudione.chatone.data.remote

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class SubAgeInfo(
    val cumulativeMonths: Int,
    val streakMonths: Int,
    val tier: String?,
    val hidden: Boolean,
    val gifterName: String? = null,
    val followedAt: String? = null
)

class IvrApiClient(private val httpClient: HttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun getSubAge(userLogin: String, channelLogin: String): SubAgeInfo? {
        return try {
            val raw = httpClient
                .get("https://api.ivr.fi/v2/twitch/subage/$userLogin/$channelLogin")
                .bodyAsText()
            val root = json.parseToJsonElement(raw).jsonObject
            val hidden =
                root["statusHidden"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
            val cumulative = root["cumulative"]?.let { el ->
                (el as? JsonObject
                    ?: el.takeIf { it !is JsonNull }?.jsonObject)
                    ?.get("months")?.jsonPrimitive?.intOrNull
            } ?: 0
            val streak = root["streak"]?.let { el ->
                (el as? JsonObject)?.get("months")?.jsonPrimitive?.intOrNull
            } ?: 0
            val meta = root["meta"] as? JsonObject
            val tier = meta?.get("tier")?.jsonPrimitive?.contentOrNull
            val gifter = meta?.get("gifter") as? JsonObject
            SubAgeInfo(
                cumulativeMonths = cumulative,
                streakMonths = streak,
                tier = tier,
                hidden = hidden,
                gifterName = (gifter?.get("displayName") ?: gifter?.get("login"))?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() },
                followedAt = (root["followedAt"] as? JsonPrimitive)?.contentOrNull
            )
        } catch (e: Exception) {
            Napier.w("IVR subage failed: ${e.message}", tag = "IvrApi")
            null
        }
    }
}
