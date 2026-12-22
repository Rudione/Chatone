package io.rudione.chatone.platform.kick.realtime

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

internal class CentrifugoProtocol(private val json: Json) : RealtimeProtocol {

    private sealed interface Pending {
        data object Connect : Pending
        data object Refresh : Pending
        data class Subscribe(val topic: String) : Pending
    }

    private val lock = SynchronizedObject()
    private val pending = HashMap<Long, Pending>()
    private var nextId = 1L
    private var pongEnabled = false

    override val needsToken: Boolean = true
    override val keepAliveIntervalMs: Long? = null

    override fun connect(token: String?): String? = token?.let {
        command("connect", Pending.Connect) {
            put("token", it)
            put("name", "js")
        }
    }

    override fun subscribe(topic: String): String = command("subscribe", Pending.Subscribe(topic)) {
        put("channel", topic)
        put("flag", 0)
    }

    override fun unsubscribe(topic: String): String = command("unsubscribe", null) { put("channel", topic) }

    override fun refresh(token: String): String = command("refresh", Pending.Refresh) { put("token", token) }

    override fun pong(): String? = synchronized(lock) { if (pongEnabled) EMPTY else null }

    override fun keepAlive(): String? = null

    override fun decode(text: String): List<RealtimeFrame> {
        if (text.length > RealtimeProtocol.MAX_FRAME_CHARS) return listOf(RealtimeFrame.Ignored)
        return text.split('\n').filter { it.isNotBlank() }.map(::decodeLine)
    }

    private fun decodeLine(line: String): RealtimeFrame {
        val root = JsonPayload.parseObject(line, json) ?: return RealtimeFrame.Ignored
        if (root.isEmpty()) return RealtimeFrame.Ping
        val push = root["push"] as? JsonObject
        if (push != null) return decodePush(push, line.length)
        val id = root["id"]?.jsonPrimitive?.longOrNull ?: return RealtimeFrame.Ignored
        val request = synchronized(lock) { pending.remove(id) } ?: return RealtimeFrame.Ignored
        val error = root["error"] as? JsonObject
        if (error != null) {
            val code = error["code"]?.jsonPrimitive?.contentOrNull ?: "unknown"
            return RealtimeFrame.Failed("centrifugo_$code", fatal = request !is Pending.Subscribe || isChatTopic(request.topic))
        }
        return when (request) {
            Pending.Connect -> {
                val reply = root["connect"] as? JsonObject ?: return RealtimeFrame.Failed("connect", fatal = true)
                synchronized(lock) { pongEnabled = reply.bool("pong") }
                val pingSeconds = reply.long("ping")?.coerceIn(0, MAX_PING_SECONDS) ?: DEFAULT_PING_SECONDS
                RealtimeFrame.Connected(
                    silenceLimitMs = (pingSeconds + SILENCE_GRACE_SECONDS) * 1_000,
                    refreshInMs = refreshDelay(reply)
                )
            }
            Pending.Refresh -> {
                val reply = root["refresh"] as? JsonObject ?: return RealtimeFrame.Failed("refresh", fatal = true)
                RealtimeFrame.Refreshed(refreshDelay(reply))
            }
            is Pending.Subscribe -> RealtimeFrame.Subscribed(request.topic)
        }
    }

    private fun decodePush(push: JsonObject, encodedChars: Int): RealtimeFrame {
        if (push.containsKey("disconnect")) return RealtimeFrame.Disconnected
        val topic = push["channel"]?.jsonPrimitive?.contentOrNull ?: return RealtimeFrame.Ignored
        if (push.containsKey("unsubscribe")) {
            return if (isChatTopic(topic)) RealtimeFrame.Disconnected else RealtimeFrame.Ignored
        }
        val publication = (push["pub"] as? JsonObject)?.get("data") as? JsonObject ?: return RealtimeFrame.Ignored
        val event = publication["event"]?.jsonPrimitive?.contentOrNull ?: return RealtimeFrame.Ignored
        val data = JsonPayload.objectOf(publication["data"], json) ?: return RealtimeFrame.Ignored
        return RealtimeFrame.Publication(topic, RealtimeProtocol.eventName(event), data, encodedChars)
    }

    private fun refreshDelay(reply: JsonObject): Long? {
        if (!reply.bool("expires")) return null
        val ttl = reply.long("ttl")?.coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS) ?: DEFAULT_TTL_SECONDS
        return (ttl - REFRESH_MARGIN_SECONDS) * 1_000
    }

    private fun command(name: String, expect: Pending?, body: JsonObjectBuilder.() -> Unit): String = synchronized(lock) {
        val id = nextId++
        if (expect != null) pending[id] = expect
        buildJsonObject {
            putJsonObject(name, body)
            put("id", id)
        }.toString()
    }

    private fun JsonObject.bool(key: String): Boolean = this[key]?.jsonPrimitive?.booleanOrNull == true

    private fun JsonObject.long(key: String): Long? = this[key]?.jsonPrimitive?.longOrNull

    private fun isChatTopic(topic: String): Boolean = KickTopics.isChatTopic(topic)

    private companion object {
        const val EMPTY = "{}"
        const val DEFAULT_PING_SECONDS = 25L
        const val MAX_PING_SECONDS = 300L
        const val SILENCE_GRACE_SECONDS = 15L
        const val DEFAULT_TTL_SECONDS = 1_800L
        const val MIN_TTL_SECONDS = 30L
        const val MAX_TTL_SECONDS = 24L * 60 * 60
        const val REFRESH_MARGIN_SECONDS = 20L
    }
}
