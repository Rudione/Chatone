package io.rudione.chatone.data.remote.pubsub

import io.github.aakira.napier.Napier
import io.rudione.chatone.domain.broadcast.BroadcastCategoryRef
import io.rudione.chatone.domain.broadcast.BroadcastReading
import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object BroadcastSettingsParser {
    private const val TAG = "TwitchPubSub"
    private const val TYPE = "broadcast_settings_update"
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(topicChannelId: String, payload: String): IrcEvent.BroadcastSettingsChanged? = try {
        val root = json.parseToJsonElement(payload) as? JsonObject
        val body = (root?.get("data") as? JsonObject) ?: root
        if (body == null || body.text("type")?.equals(TYPE, ignoreCase = true) == false) null
        else IrcEvent.BroadcastSettingsChanged(
            channelId = body.text("channel_id")?.takeIf { it.isNotBlank() } ?: topicChannelId,
            before = BroadcastReading(
                title = body.text("old_status"),
                category = category(body, "old_game_id", "old_game")
            ),
            after = BroadcastReading(
                title = body.text("status"),
                category = category(body, "game_id", "game")
            )
        )
    } catch (e: Exception) {
        Napier.w("PubSub broadcast settings parse failed: ${e::class.simpleName}", tag = TAG)
        null
    }

    private fun category(body: JsonObject, idKey: String, nameKey: String): BroadcastCategoryRef? {
        val id = body.text(idKey)
        val name = body.text(nameKey)
        if (id == null && name == null) return null
        return BroadcastCategoryRef.of(id, name)
    }

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
}
