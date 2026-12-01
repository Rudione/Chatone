package io.rudione.chatone.platform.kick.realtime

import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.cancel

internal interface RealtimeSocket {
    suspend fun receive(): String?
    suspend fun send(text: String)
    fun close()
}

internal class KtorRealtimeSocket(private val session: DefaultClientWebSocketSession) : RealtimeSocket {
    override suspend fun receive(): String? {
        for (frame in session.incoming) {
            if (frame is Frame.Text) {
                if (frame.data.size > RealtimeProtocol.MAX_FRAME_CHARS * 4) continue
                return frame.readText()
            }
        }
        return null
    }

    override suspend fun send(text: String) {
        session.send(Frame.Text(text))
    }

    override fun close() {
        session.cancel()
    }
}
