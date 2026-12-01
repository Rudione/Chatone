package io.rudione.chatone.platform.kick.realtime

internal interface RealtimeProtocol {
    val needsToken: Boolean
    val keepAliveIntervalMs: Long?

    fun connect(token: String?): String?
    fun subscribe(topic: String): String
    fun unsubscribe(topic: String): String
    fun refresh(token: String): String?
    fun pong(): String?
    fun keepAlive(): String?
    fun decode(text: String): List<RealtimeFrame>

    companion object {
        const val MAX_FRAME_CHARS = 512 * 1024
        private const val EVENT_NAMESPACE = "App\\Events\\"

        fun eventName(raw: String): String = raw.removePrefix(EVENT_NAMESPACE)
    }
}
