package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.chat.ChatConnectionState
import io.rudione.chatone.domain.platform.chat.ChatEvent
import io.rudione.chatone.domain.platform.chat.ChatIdentity
import io.rudione.chatone.domain.platform.chat.ChatSession
import io.rudione.chatone.domain.platform.getOrNull
import io.rudione.chatone.platform.kick.api.KickWebApi
import io.rudione.chatone.platform.kick.channel.KickChannel
import io.rudione.chatone.platform.kick.channel.KickChannelResolver
import io.rudione.chatone.platform.kick.realtime.KickPublication
import io.rudione.chatone.platform.kick.realtime.KickRealtimeClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal class KickChatSession(
    override val channel: ChannelRef,
    override val identity: ChatIdentity,
    private val resolver: KickChannelResolver,
    private val api: KickWebApi,
    private val realtime: KickRealtimeClient,
    private val messages: KickMessageMapper,
    private val mapper: KickEventMapper,
    scope: CoroutineScope,
    private val includeHistory: Boolean = true
) : ChatSession {

    private val output = Channel<ChatEvent>(OUTPUT_CAPACITY, BufferOverflow.DROP_OLDEST)
    override val events: Flow<ChatEvent> = output.receiveAsFlow()

    private val _state = MutableStateFlow<ChatConnectionState>(ChatConnectionState.Connecting)
    override val state: StateFlow<ChatConnectionState> = _state.asStateFlow()

    private val seen = RecentIds(SEEN_CAPACITY)
    private val job: Job = scope.launch { run() }

    override fun close() {
        job.cancel()
        output.close()
    }

    private suspend fun run() {
        val resolved = resolve()?.copy(ref = channel) ?: return
        output.trySend(ChatEvent.ModesChanged(resolved.modes))
        coroutineScope {
            val live = Channel<KickPublication>(LIVE_CAPACITY, BufferOverflow.DROP_OLDEST)
            launch(start = CoroutineStart.UNDISPATCHED) {
                realtime.publications.collect { publication -> if (publication.topic in resolved.topics) live.trySend(publication) }
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                realtime.state.collect { state ->
                    _state.value = if (state == ChatConnectionState.Idle) ChatConnectionState.Connecting else state
                }
            }
            realtime.retain(resolved.topics, resolved.channelId)
            try {
                if (includeHistory) deliverHistory(resolved)
                for (publication in live) {
                    val event = mapper.map(publication, resolved) ?: continue
                    if (event is ChatEvent.Message && !seen.add(event.message.id)) continue
                    output.trySend(event)
                }
            } finally {
                realtime.release(resolved.topics)
            }
        }
    }

    private suspend fun deliverHistory(resolved: KickChannel) {
        val history = withTimeoutOrNull(HISTORY_TIMEOUT_MS) { api.history(resolved.channelId) }?.getOrNull().orEmpty()
        val mapped = history.asSequence()
            .take(MAX_HISTORY)
            .mapNotNull { messages.map(it, resolved) }
            .filter { seen.add(it.id) }
            .sortedBy { it.timestamp }
            .toList()
        output.trySend(ChatEvent.History(mapped))
    }

    private suspend fun resolve(): KickChannel? {
        var attempt = 0
        while (true) {
            when (val outcome = resolver.resolve(channel.slug)) {
                is PlatformOutcome.Success -> return outcome.value
                is PlatformOutcome.Failure -> {
                    if (outcome.failure == PlatformFailure.NotFound || outcome.failure == PlatformFailure.InvalidInput) {
                        _state.value = ChatConnectionState.Failed(outcome.failure)
                        return null
                    }
                    attempt++
                    _state.value = ChatConnectionState.Reconnecting(attempt)
                    delay((BASE_RETRY_MS shl (attempt - 1).coerceAtMost(5)).coerceAtMost(MAX_RETRY_MS))
                }
            }
        }
    }

    private companion object {
        const val OUTPUT_CAPACITY = 2_048
        const val LIVE_CAPACITY = 4_096
        const val SEEN_CAPACITY = 1_024
        const val MAX_HISTORY = 200
        const val HISTORY_TIMEOUT_MS = 10_000L
        const val BASE_RETRY_MS = 2_000L
        const val MAX_RETRY_MS = 60_000L
    }
}
