package io.rudione.chatone.data.remote

import io.ktor.client.request.HttpRequestBuilder
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import io.rudione.chatone.domain.broadcast.BroadcastPatch
import io.rudione.chatone.domain.broadcast.BroadcastRules
import io.rudione.chatone.domain.broadcast.BroadcastSettings
import io.rudione.chatone.domain.broadcast.BroadcastWrite
import io.rudione.chatone.domain.broadcast.BroadcastWriteFailure
import io.rudione.chatone.domain.broadcast.ContentLabel
import io.rudione.chatone.domain.profile.StreamCategory
import io.rudione.chatone.domain.profile.StreamSettings
import io.rudione.chatone.util.link.TwitchLinks
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

class TwitchChannelSettingsClient(private val httpClient: HttpClient, private val clientId: String) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(token: String, broadcasterId: String): StreamSettings? {
        val item = channel(token, broadcasterId) ?: return null
        return StreamSettings(
            title = item.str("title").orEmpty(),
            category = item.category(withArt = false),
            tags = item.strings("tags"),
            language = item.str("broadcaster_language").orEmpty()
        )
    }

    suspend fun loadBroadcast(token: String, broadcasterId: String): BroadcastSettings? {
        val item = channel(token, broadcasterId) ?: return null
        return BroadcastSettings(
            title = item.str("title").orEmpty(),
            category = item.category(withArt = true),
            tags = item.strings("tags"),
            language = item.str("broadcaster_language").orEmpty(),
            labels = item.strings("content_classification_labels").mapNotNullTo(HashSet(), ContentLabel::fromTwitchId),
            brandedContent = item.bool("is_branded_content")
        )
    }

    suspend fun searchCategories(token: String, query: String): List<StreamCategory> {
        val trimmed = query.trim().take(MAX_QUERY)
        if (trimmed.isEmpty()) return emptyList()
        val root = get(token, SEARCH) {
            parameter("query", trimmed)
            parameter("first", SEARCH_LIMIT)
        } ?: return emptyList()
        return root.arr("data").objects().mapNotNull { item ->
            val id = item.str("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            StreamCategory(
                id = id,
                name = item.str("name").orEmpty(),
                artUrl = item.str("box_art_url").orEmpty().replace("{width}", "52").replace("{height}", "72")
            )
        }
    }

    suspend fun update(token: String, broadcasterId: String, settings: StreamSettings): Boolean = try {
        val body = buildJsonObject {
            put("title", settings.title.take(MAX_TITLE))
            settings.category?.let { put("game_id", it.id) }
            if (settings.language.isNotBlank()) put("broadcaster_language", settings.language)
            putJsonArray("tags") { settings.tags.take(MAX_TAGS).forEach { add(it) } }
        }
        val response = httpClient.patch(CHANNELS) {
            header("Authorization", "Bearer $token")
            header("Client-Id", clientId)
            parameter("broadcaster_id", broadcasterId)
            setBody(TextContent(body.toString(), ContentType.Application.Json))
        }
        response.status.isSuccess()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Channel update failed: ${e::class.simpleName}", tag = TAG)
        false
    }

    suspend fun patch(token: String, broadcasterId: String, patch: BroadcastPatch): BroadcastWrite {
        if (patch.isEmpty) return BroadcastWrite.Done
        return try {
            val response = httpClient.patch(CHANNELS) {
                header("Authorization", "Bearer $token")
                header("Client-Id", clientId)
                parameter("broadcaster_id", broadcasterId)
                setBody(TextContent(patchBody(patch).toString(), ContentType.Application.Json))
            }
            val code = response.status.value
            if (response.status.isSuccess()) BroadcastWrite.Done
            else {
                Napier.w("Channel patch rejected: $code", tag = TAG)
                BroadcastWrite.Failed(failureOf(code))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Napier.w("Channel patch failed: ${e::class.simpleName}", tag = TAG)
            BroadcastWrite.Failed(BroadcastWriteFailure.NETWORK)
        }
    }

    private fun patchBody(patch: BroadcastPatch): JsonObject = buildJsonObject {
        patch.title?.let { put("title", BroadcastRules.cleanTitle(it).trim()) }
        patch.category?.let { put("game_id", it.id) }
        patch.language?.let { put("broadcaster_language", it) }
        patch.tags?.let { tags -> putJsonArray("tags") { tags.take(MAX_TAGS).forEach { add(it) } } }
        patch.labels?.let { labels ->
            putJsonArray("content_classification_labels") {
                labels.forEach { (label, enabled) ->
                    addJsonObject {
                        put("id", label.twitchId)
                        put("is_enabled", enabled)
                    }
                }
            }
        }
        patch.brandedContent?.let { put("is_branded_content", it) }
    }

    private fun failureOf(code: Int): BroadcastWriteFailure = when (code) {
        400 -> BroadcastWriteFailure.INVALID
        401 -> BroadcastWriteFailure.UNAUTHORIZED
        403 -> BroadcastWriteFailure.FORBIDDEN
        409, 429 -> BroadcastWriteFailure.TOO_FREQUENT
        else -> BroadcastWriteFailure.NETWORK
    }

    private suspend fun channel(token: String, broadcasterId: String): JsonObject? =
        get(token, CHANNELS) { parameter("broadcaster_id", broadcasterId) }?.arr("data")?.objects()?.firstOrNull()

    private fun JsonObject.category(withArt: Boolean): StreamCategory? {
        val gameId = str("game_id").orEmpty()
        return gameId.takeIf { it.isNotBlank() }?.let {
            StreamCategory(it, str("game_name").orEmpty(), if (withArt) TwitchLinks.boxArtUrl(it).orEmpty() else "")
        }
    }

    private fun JsonObject.strings(key: String): List<String> = arr(key).mapNotNull { (it as? JsonPrimitive)?.content }

    private suspend fun get(token: String, url: String, params: HttpRequestBuilder.() -> Unit): JsonObject? = try {
        val response = httpClient.get(url) {
            header("Authorization", "Bearer $token")
            header("Client-Id", clientId)
            params()
        }
        if (response.status.isSuccess()) json.parseToJsonElement(response.bodyAsText()) as? JsonObject else null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Napier.w("Channel settings request failed: ${e::class.simpleName}", tag = TAG)
        null
    }

    private companion object {
        const val TAG = "ChannelSettings"
        const val CHANNELS = "https://api.twitch.tv/helix/channels"
        const val SEARCH = "https://api.twitch.tv/helix/search/categories"
        const val SEARCH_LIMIT = 8
        const val MAX_QUERY = 60
        const val MAX_TITLE = 140
        const val MAX_TAGS = 10
    }
}
