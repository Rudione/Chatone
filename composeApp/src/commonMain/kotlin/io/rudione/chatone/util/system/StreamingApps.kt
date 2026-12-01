package io.rudione.chatone.util.system

import io.rudione.chatone.domain.streamer.StreamingAppProbe

expect fun streamingAppProbe(): StreamingAppProbe

internal object NoStreamingAppProbe : StreamingAppProbe {
    override val isSupported: Boolean = false
    override suspend fun isRunning(): Boolean = false
}
