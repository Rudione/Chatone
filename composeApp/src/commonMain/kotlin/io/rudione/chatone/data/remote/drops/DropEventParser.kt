package io.rudione.chatone.data.remote.drops

import io.rudione.chatone.domain.model.IrcEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal object DropEventParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(payload: String): IrcEvent? {
        val root = runCatching { json.parseToJsonElement(payload) as? JsonObject }.getOrNull() ?: return null
        val data = root["data"] as? JsonObject ?: return null
        val dropId = data.text("drop_id")?.takeIf { it.isNotBlank() } ?: return null
        val channelId = data.text("channel_id").orEmpty()
        return when (root.text("type")) {
            "drop-progress" -> IrcEvent.DropProgressed(
                dropId = dropId,
                channelId = channelId,
                watchedMinutes = data.text("current_progress_min")?.toIntOrNull()?.coerceAtLeast(0) ?: return null,
                requiredMinutes = data.text("required_progress_min")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            )
            "drop-claim" -> IrcEvent.DropClaimable(
                dropId = dropId,
                channelId = channelId,
                instanceId = data.text("drop_instance_id")?.takeIf { it.isNotBlank() } ?: return null
            )
            else -> null
        }
    }

    private fun JsonObject.text(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()
}
