package io.rudione.chatone.platform.kick.realtime

import kotlinx.serialization.json.JsonObject

internal sealed interface RealtimeFrame {
    data object Ping : RealtimeFrame
    data class Connected(val silenceLimitMs: Long, val refreshInMs: Long?) : RealtimeFrame
    data class Refreshed(val refreshInMs: Long?) : RealtimeFrame
    data class Subscribed(val topic: String) : RealtimeFrame
    data class Failed(val code: String, val fatal: Boolean) : RealtimeFrame
    data class Publication(
        val topic: String,
        val event: String,
        val data: JsonObject,
        val encodedChars: Int
    ) : RealtimeFrame {
        // Allow for the JSON tree as well as decoded text. One Centrifugo socket
        // frame can contain many separate publications, each with its own weight.
        val estimatedCost: Long get() = 640L + 6L * encodedChars
    }
    data object Disconnected : RealtimeFrame
    data object Ignored : RealtimeFrame
}
