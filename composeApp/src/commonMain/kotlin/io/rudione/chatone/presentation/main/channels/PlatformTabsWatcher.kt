package io.rudione.chatone.presentation.main.channels

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.chat.ChatEvent
import io.rudione.chatone.domain.platform.chat.ChatIdentity
import io.rudione.chatone.domain.platform.chat.ChatSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

internal class PlatformTabsWatcher(
    private val registry: PlatformRegistry,
    private val scope: CoroutineScope
) {
    private class Watch(val session: ChatSession, val job: Job)

    private val watches = HashMap<String, Watch>()

    private val _messages = MutableSharedFlow<ChatMessage>(
        extraBufferCapacity = BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val messages: SharedFlow<ChatMessage> = _messages.asSharedFlow()

    fun sync(keys: Set<String>) {
        (watches.keys - keys).forEach(::stop)
        (keys - watches.keys).take(MAX_WATCHED - watches.size.coerceAtMost(MAX_WATCHED)).forEach(::start)
    }

    fun close() {
        watches.keys.toList().forEach(::stop)
    }

    private fun start(key: String) {
        val channel = ChannelRef.fromKey(key)?.takeIf { it.platform != PlatformId.Twitch } ?: return
        val session = registry[channel.platform]?.chat?.open(channel, ChatIdentity.Anonymous, includeHistory = false) ?: return
        val job = scope.launch {
            session.events.collect { event -> if (event is ChatEvent.Message) _messages.emit(event.message) }
        }
        watches[key] = Watch(session, job)
    }

    private fun stop(key: String) {
        val watch = watches.remove(key) ?: return
        watch.job.cancel()
        watch.session.close()
    }

    private companion object {
        const val BUFFER = 512
        const val MAX_WATCHED = 50
    }
}
