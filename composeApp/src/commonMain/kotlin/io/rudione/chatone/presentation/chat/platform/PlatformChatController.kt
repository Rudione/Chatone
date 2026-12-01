package io.rudione.chatone.presentation.chat.platform

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.chat.ChatIdentity
import io.rudione.chatone.domain.platform.chat.ChatSession
import io.rudione.chatone.domain.platform.getOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class PlatformChatController(
    private val registry: PlatformRegistry,
    private val scope: CoroutineScope,
    private val listener: PlatformChatListener
) {
    private var session: ChatSession? = null
    private var job: Job? = null

    fun start(channel: ChannelRef) {
        stop()
        val platform = registry[channel.platform]
        val gateway = platform?.chat
        if (gateway == null) {
            listener.onUnavailable(channel)
            return
        }
        val opened = gateway.open(channel, ChatIdentity.Anonymous)
        session = opened
        job = scope.launch {
            launch { listener.onProfile(channel, platform.directory?.profile(channel)?.getOrNull()) }
            launch { platform.emotes?.emotes(channel)?.getOrNull()?.let { listener.onEmotes(channel, it) } }
            launch { opened.state.collect { listener.onState(channel, it) } }
            opened.events.collect { listener.onEvent(channel, it) }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        session?.close()
        session = null
    }
}
