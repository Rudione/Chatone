package io.rudione.chatone.presentation.chat

import io.rudione.chatone.data.remote.dto.ChannelData
import io.rudione.chatone.data.repository.StreamUpdateFeed
import io.rudione.chatone.data.repository.StreamerModeController
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.DisplayMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class StreamUpdateNotices(
    private val scope: CoroutineScope,
    private val feed: StreamUpdateFeed,
    private val streamerMode: StreamerModeController,
    private val getState: () -> ChatState,
    private val onNotice: (DisplayMessage) -> Unit
) {
    init {
        scope.launch {
            feed.updates.collect { update ->
                if (!streamerMode.state.value.streamUpdatesShown) return@collect
                val state = getState()
                if (state.channelId.isEmpty() || update.channelId != state.channelId) return@collect
                if (!ChannelRef.isTwitchKey(state.channelLogin)) return@collect
                onNotice(
                    DisplayMessage.StreamUpdateMsg(
                        id = update.id,
                        timestamp = update.atMs,
                        channel = "#${state.channelLogin}",
                        changes = update.changes
                    )
                )
            }
        }
    }

    fun onReading(stream: ChannelData?) {
        if (stream == null) return
        scope.launch { feed.onPolled(stream) }
    }
}
