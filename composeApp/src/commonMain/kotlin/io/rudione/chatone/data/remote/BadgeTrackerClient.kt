package io.rudione.chatone.data.remote

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.rudione.chatone.domain.laboratory.badges.AvailableBadge
import io.rudione.chatone.domain.laboratory.badges.BadgeCatalog
import io.rudione.chatone.util.link.OutboundUrlPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

class BadgeTrackerClient(private val httpClient: HttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun availableBadges(): List<AvailableBadge>? = try {
        val response = httpClient.get(TRACKER_URL) {
            header(HttpHeaders.Accept, "application/json")
            timeout { requestTimeoutMillis = TIMEOUT_MS }
        }
        if (!response.status.isSuccess()) null else parse(response.bodyAsText())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Badge tracker failed: ${e::class.simpleName}", tag = TAG)
        null
    }

    internal fun parse(body: String): List<AvailableBadge>? {
        if (body.length > MAX_BODY_CHARS) return null
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        val items = root["badges"] as? JsonArray ?: return null
        val seen = HashSet<String>()
        return items.asSequence()
            .mapNotNull { it as? JsonObject }
            .filter { it.flag("available") }
            .mapNotNull(::badgeOf)
            .filter { seen.add(it.key) }
            .take(MAX_BADGES)
            .toList()
    }

    private fun badgeOf(node: JsonObject): AvailableBadge? {
        val setId = node.text("setId")?.takeIf { SET_ID.matches(it) } ?: return null
        val version = node.text("version")?.takeIf { VERSION.matches(it) } ?: "1"
        val title = node.text("title")?.trim()?.take(MAX_TITLE)?.takeIf { it.isNotEmpty() } ?: return null
        val description = node.text("description")?.trim()?.take(MAX_DESCRIPTION).orEmpty()
        return AvailableBadge(
            setId = setId,
            version = version,
            title = title,
            description = description,
            imageUrl = node.text("image")?.takeIf { it.startsWith("https://") && it.length <= MAX_URL && OutboundUrlPolicy.isFetchAllowed(it) },
            methods = node.strings("methods").mapNotNull(BadgeCatalog::methodOf).distinct(),
            cost = BadgeCatalog.costOf(node.strings("costs")),
            categoryName = node.text("categoryName")?.trim()?.take(MAX_TITLE)?.takeIf { it.isNotEmpty() && it != "null" },
            startsAtMs = node.seconds("startAt"),
            endsAtMs = node.seconds("endAt"),
            collectors = (node["collectors"] as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 },
            watchMinutes = BadgeCatalog.watchMinutes(description)
        )
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    private fun JsonObject.flag(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull == true

    private fun JsonObject.seconds(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull?.takeIf { it in 1..MAX_EPOCH_SECONDS }?.times(1000)

    private fun JsonObject.strings(key: String): List<String> =
        (this[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.take(MAX_TAGS)

    private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()

    private companion object {
        const val TAG = "BadgeTracker"
        const val TRACKER_URL = "https://www.badgehq.xyz/api/badges/tracker"
        const val TIMEOUT_MS = 15_000L
        const val MAX_BODY_CHARS = 4_000_000
        const val MAX_BADGES = 300
        const val MAX_TITLE = 120
        const val MAX_DESCRIPTION = 600
        const val MAX_URL = 1024
        const val MAX_TAGS = 8
        const val MAX_EPOCH_SECONDS = 4_102_444_800L
        val SET_ID = Regex("^[A-Za-z0-9_.-]{1,100}$")
        val VERSION = Regex("^[A-Za-z0-9_.-]{1,40}$")
    }
}
