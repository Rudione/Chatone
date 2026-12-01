package io.rudione.chatone.util.system

import io.rudione.chatone.domain.streamer.StreamingAppProbe

actual fun streamingAppProbe(): StreamingAppProbe = NoStreamingAppProbe
