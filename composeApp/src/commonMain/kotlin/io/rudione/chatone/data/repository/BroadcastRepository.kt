package io.rudione.chatone.data.repository

import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.TwitchChannelSettingsClient
import io.rudione.chatone.domain.broadcast.BroadcastDenial
import io.rudione.chatone.domain.broadcast.BroadcastGateway
import io.rudione.chatone.domain.broadcast.BroadcastLive
import io.rudione.chatone.domain.broadcast.BroadcastLoad
import io.rudione.chatone.domain.broadcast.BroadcastPatch
import io.rudione.chatone.domain.broadcast.BroadcastRules
import io.rudione.chatone.domain.broadcast.BroadcastSettings
import io.rudione.chatone.domain.broadcast.BroadcastWrite
import io.rudione.chatone.domain.broadcast.BroadcastWriteFailure
import io.rudione.chatone.domain.broadcast.StreamUpdate
import io.rudione.chatone.domain.broadcast.apply
import io.rudione.chatone.domain.profile.StreamCategory
import io.rudione.chatone.util.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

class BroadcastRepository(
    private val sessions: ViewerSessionProvider,
    private val client: TwitchChannelSettingsClient,
    private val helix: TwitchApiClient,
    private val board: LiveStreamsBoard,
    private val feed: StreamUpdateFeed
) : BroadcastGateway {

    override suspend fun load(channelId: String): BroadcastLoad {
        val session = when (val access = access(channelId)) {
            is Access.Granted -> access.session
            is Access.Denied -> return BroadcastLoad.Denied(access.reason)
        }
        val settings = client.loadBroadcast(session.helixToken, channelId) ?: return BroadcastLoad.Failed
        return BroadcastLoad.Loaded(settings)
    }

    override suspend fun save(channelId: String, base: BroadcastSettings, patch: BroadcastPatch): BroadcastWrite {
        val session = (access(channelId) as? Access.Granted)?.session
            ?: return BroadcastWrite.Failed(BroadcastWriteFailure.UNAUTHORIZED)
        val result = client.patch(session.helixToken, channelId, patch)
        if (result == BroadcastWrite.Done) feed.onEdited(channelId, base.toReading(), base.apply(patch).toReading())
        return result
    }

    override suspend fun searchCategories(query: String): List<StreamCategory> {
        val trimmed = query.trim().take(BroadcastRules.MAX_SEARCH)
        if (trimmed.isEmpty()) return emptyList()
        val session = sessions.current() ?: return emptyList()
        return client.searchCategories(session.helixToken, trimmed)
    }

    override suspend fun placeMarker(channelId: String, description: String): Boolean {
        val session = (access(channelId) as? Access.Granted)?.session ?: return false
        val text = BroadcastRules.cleanMarker(description).trim()
        return helix.createStreamMarker(session.helixToken, channelId, text) is Result.Success
    }

    override fun live(channelLogin: String): Flow<BroadcastLive?> =
        board.freshReadings(channelLogin, LIVE_READING_MAX_AGE_MS)
            .map { reading ->
                reading.stream?.let { stream ->
                    BroadcastLive(
                        startedAtMs = runCatching { Instant.parse(stream.startedAt).toEpochMilliseconds() }.getOrNull(),
                        viewers = stream.viewerCount
                    )
                }
            }
            .distinctUntilChanged()

    override fun updates(channelId: String): Flow<StreamUpdate> = feed.updates.filter { it.channelId == channelId }

    private suspend fun access(channelId: String): Access {
        val session = sessions.current() ?: return Access.Denied(BroadcastDenial.SIGNED_OUT)
        return when {
            channelId.isBlank() || session.userId != channelId -> Access.Denied(BroadcastDenial.NOT_OWNER)
            session.scopes.isNotEmpty() && !session.hasScope(MANAGE_SCOPE) -> Access.Denied(BroadcastDenial.MISSING_SCOPE)
            else -> Access.Granted(session)
        }
    }

    private sealed interface Access {
        data class Granted(val session: ViewerSession) : Access
        data class Denied(val reason: BroadcastDenial) : Access
    }

    private companion object {
        const val MANAGE_SCOPE = "channel:manage:broadcast"
        const val LIVE_READING_MAX_AGE_MS = 10L * 60 * 1000
    }
}
