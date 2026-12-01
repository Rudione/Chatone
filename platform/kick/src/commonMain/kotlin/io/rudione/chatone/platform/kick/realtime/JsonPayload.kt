package io.rudione.chatone.platform.kick.realtime

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

internal object JsonPayload {

    fun objectOf(element: JsonElement?, json: Json): JsonObject? = when (element) {
        is JsonObject -> element
        is JsonPrimitive -> element.contentOrNull
            ?.takeIf { element.isString && it.length <= RealtimeProtocol.MAX_FRAME_CHARS }
            ?.let { text -> runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() }
        else -> null
    }

    fun parseObject(text: String, json: Json): JsonObject? =
        if (text.length > RealtimeProtocol.MAX_FRAME_CHARS) null
        else runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
}
