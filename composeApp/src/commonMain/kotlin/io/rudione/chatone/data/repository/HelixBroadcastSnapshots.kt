package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.TwitchChannelSettingsClient
import io.rudione.chatone.domain.broadcast.BroadcastCategoryRef
import io.rudione.chatone.domain.broadcast.BroadcastReading
import io.rudione.chatone.domain.broadcast.BroadcastSnapshotSource

class HelixBroadcastSnapshots(
    private val sessions: ViewerSessionProvider,
    private val client: TwitchChannelSettingsClient
) : BroadcastSnapshotSource {

    override suspend fun read(channelId: String): BroadcastReading? {
        val session = sessions.current() ?: return null
        val settings = client.load(session.helixToken, channelId) ?: return null
        return BroadcastReading(
            title = settings.title,
            category = settings.category?.let { BroadcastCategoryRef.of(it.id, it.name) } ?: BroadcastCategoryRef.None,
            tags = settings.tags,
            language = settings.language
        )
    }
}
