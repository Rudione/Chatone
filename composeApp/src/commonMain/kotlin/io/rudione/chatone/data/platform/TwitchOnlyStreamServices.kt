package io.rudione.chatone.data.platform

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.points.WatchActivitySink
import io.rudione.chatone.domain.stream.StreamAdBreakSource
import io.rudione.chatone.domain.stream.StreamVariant

internal class TwitchOnlyAdBreakSource(private val delegate: StreamAdBreakSource) :
    StreamAdBreakSource {
    override suspend fun adFreeMediaPlaylist(
        channelLogin: String,
        variant: StreamVariant,
        supportedCodecs: String
    ): String? =
        if (ChannelRef.isTwitchKey(channelLogin)) delegate.adFreeMediaPlaylist(
            channelLogin,
            variant,
            supportedCodecs
        ) else null
}

internal class TwitchOnlyWatchActivity(private val delegate: WatchActivitySink) :
    WatchActivitySink {
    override fun onPlayback(channelLogin: String?, playing: Boolean) {
        if (channelLogin == null || ChannelRef.isTwitchKey(channelLogin)) delegate.onPlayback(
            channelLogin,
            playing
        )
        else delegate.onPlayback(null, false)
    }
}
