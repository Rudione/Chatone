package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.domain.streamer.OwnStreamStatus
import io.rudione.chatone.util.Result

class HelixOwnStreamStatus(
    private val sessions: ViewerSessionProvider,
    private val api: TwitchApiClient,
    private val board: LiveStreamsBoard
) : OwnStreamStatus {

    override suspend fun isLive(): Boolean? {
        val session = sessions.current() ?: return null
        val result = api.getStreams(session.helixToken, userIds = listOf(session.userId))
        val streams = (result as? Result.Success)?.data?.data ?: return null
        board.publish(listOf(session.login), streams)
        return streams.isNotEmpty()
    }
}
