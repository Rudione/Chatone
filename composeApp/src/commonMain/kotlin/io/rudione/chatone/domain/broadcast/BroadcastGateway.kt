package io.rudione.chatone.domain.broadcast

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.profile.StreamCategory
import kotlinx.coroutines.flow.Flow

enum class BroadcastDenial { SIGNED_OUT, NOT_OWNER, MISSING_SCOPE }

sealed interface BroadcastLoad {
    data class Loaded(val settings: BroadcastSettings) : BroadcastLoad
    data class Denied(val reason: BroadcastDenial) : BroadcastLoad
    data object Failed : BroadcastLoad
}

enum class BroadcastWriteFailure { INVALID, UNAUTHORIZED, FORBIDDEN, TOO_FREQUENT, NETWORK }

sealed interface BroadcastWrite {
    data object Done : BroadcastWrite
    data class Failed(val reason: BroadcastWriteFailure) : BroadcastWrite
}

@Immutable
data class BroadcastLive(val startedAtMs: Long?, val viewers: Int)

interface BroadcastGateway {
    suspend fun load(channelId: String): BroadcastLoad
    suspend fun save(channelId: String, base: BroadcastSettings, patch: BroadcastPatch): BroadcastWrite
    suspend fun searchCategories(query: String): List<StreamCategory>
    suspend fun placeMarker(channelId: String, description: String): Boolean
    fun live(channelLogin: String): Flow<BroadcastLive?>
    fun updates(channelId: String): Flow<StreamUpdate>
}
