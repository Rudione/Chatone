package io.rudione.chatone.platform.kick.realtime

import kotlinx.serialization.json.JsonObject

internal data class KickPublication(val topic: String, val event: String, val data: JsonObject)

internal class KickRealtimeException(val code: String) : Exception(code)
