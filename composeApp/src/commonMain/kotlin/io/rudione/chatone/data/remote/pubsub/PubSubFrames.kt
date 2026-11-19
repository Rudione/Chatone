package io.rudione.chatone.data.remote.pubsub

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal sealed interface PubSubFrame {
    data object Pong : PubSubFrame
    data object Reconnect : PubSubFrame
    data class Response(val nonce: String, val error: String?) : PubSubFrame
    data class Message(val topic: String, val payload: String) : PubSubFrame
}

internal object PubSubFrames {
    private val json = Json { ignoreUnknownKeys = true }

    const val PING = "{\"type\":\"PING\"}"

    fun listen(nonce: String, topic: String, token: String): String = command("LISTEN", nonce, topic, token)

    fun unlisten(nonce: String, topic: String): String = command("UNLISTEN", nonce, topic, null)

    fun parse(raw: String): PubSubFrame? {
        val root = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
        return when (root.string("type")) {
            "PONG" -> PubSubFrame.Pong
            "RECONNECT" -> PubSubFrame.Reconnect
            "RESPONSE" -> PubSubFrame.Response(
                nonce = root.string("nonce").orEmpty(),
                error = root.string("error")?.takeIf { it.isNotEmpty() }
            )
            "MESSAGE" -> {
                val data = root["data"] as? JsonObject ?: return null
                val topic = data.string("topic") ?: return null
                val payload = data.string("message") ?: return null
                PubSubFrame.Message(topic, payload)
            }
            else -> null
        }
    }

    private fun command(type: String, nonce: String, topic: String, token: String?): String = buildJsonObject {
        put("type", type)
        put("nonce", nonce)
        putJsonObject("data") {
            putJsonArray("topics") { add(JsonPrimitive(topic)) }
            if (token != null) put("auth_token", token)
        }
    }.toString()

    private fun JsonObject.string(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()
}
