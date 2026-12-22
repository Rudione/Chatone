package io.rudione.chatone.platform.kick.realtime

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

internal class PusherProtocol(private val json: Json) : RealtimeProtocol {

    override val needsToken: Boolean = false
    override val keepAliveIntervalMs: Long = KEEP_ALIVE_MS

    override fun connect(token: String?): String? = null

    override fun subscribe(topic: String): String = buildJsonObject {
        put("event", "pusher:subscribe")
        putJsonObject("data") {
            put("auth", "")
            put("channel", topic)
        }
    }.toString()

    override fun unsubscribe(topic: String): String = buildJsonObject {
        put("event", "pusher:unsubscribe")
        putJsonObject("data") { put("channel", topic) }
    }.toString()

    override fun refresh(token: String): String? = null

    override fun pong(): String = PONG

    override fun keepAlive(): String = PING

    override fun decode(text: String): List<RealtimeFrame> {
        val root = JsonPayload.parseObject(text, json) ?: return listOf(RealtimeFrame.Ignored)
        val event = root["event"]?.jsonPrimitive?.contentOrNull ?: return listOf(RealtimeFrame.Ignored)
        val frame = when (event) {
            "pusher:connection_established" -> {
                val timeout = JsonPayload.objectOf(root["data"], json)?.get("activity_timeout")
                    ?.jsonPrimitive?.longOrNull?.coerceIn(MIN_ACTIVITY_S, MAX_ACTIVITY_S) ?: DEFAULT_ACTIVITY_S
                RealtimeFrame.Connected(silenceLimitMs = (timeout + SILENCE_GRACE_S) * 1_000, refreshInMs = null)
            }
            "pusher:ping" -> RealtimeFrame.Ping
            "pusher:pong" -> RealtimeFrame.Ignored
            "pusher:error" -> RealtimeFrame.Failed(
                "pusher_" + (JsonPayload.objectOf(root["data"], json)?.get("code")?.jsonPrimitive?.contentOrNull ?: "unknown"),
                fatal = true
            )
            "pusher_internal:subscription_succeeded" ->
                root["channel"]?.jsonPrimitive?.contentOrNull?.let(RealtimeFrame::Subscribed) ?: RealtimeFrame.Ignored
            else -> {
                val topic = root["channel"]?.jsonPrimitive?.contentOrNull
                val data = JsonPayload.objectOf(root["data"], json)
                if (topic == null || data == null || event.startsWith("pusher")) RealtimeFrame.Ignored
                else RealtimeFrame.Publication(topic, RealtimeProtocol.eventName(event), data, text.length)
            }
        }
        return listOf(frame)
    }

    private companion object {
        const val KEEP_ALIVE_MS = 60_000L
        const val DEFAULT_ACTIVITY_S = 120L
        const val MIN_ACTIVITY_S = 10L
        const val MAX_ACTIVITY_S = 600L
        const val SILENCE_GRACE_S = 30L
        const val PING = """{"event":"pusher:ping","data":{}}"""
        const val PONG = """{"event":"pusher:pong","data":{}}"""
    }
}
