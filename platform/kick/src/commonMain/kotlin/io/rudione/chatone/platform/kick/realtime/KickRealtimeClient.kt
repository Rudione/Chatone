package io.rudione.chatone.platform.kick.realtime

import io.github.aakira.napier.Napier
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.chat.ChatConnectionState
import io.rudione.chatone.platform.kick.api.KickWebApi
import io.rudione.chatone.util.network.NetworkMonitor
import io.rudione.chatone.util.network.recoverSocket
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

internal class KickRealtimeClient(
    private val api: KickWebApi,
    private val scope: CoroutineScope,
    private val networkMonitor: NetworkMonitor,
    private val json: Json,
    private val clientId: String,
    private val openSocket: suspend (String) -> RealtimeSocket,
    private val lingerMs: Long = LINGER_MS
) {
    private class Received(val text: String?)

    private sealed interface TopicCommand {
        data class Subscribe(val topic: String) : TopicCommand
        data class Unsubscribe(val topic: String) : TopicCommand
    }

    private val lock = SynchronizedObject()
    private val topicRefs = HashMap<String, Int>()
    private val commands = Channel<TopicCommand>(Channel.UNLIMITED)
    private var discoveryChannelId = 0L
    private var connectionJob: Job? = null
    private var stopJob: Job? = null

    private val _state = MutableStateFlow<ChatConnectionState>(ChatConnectionState.Idle)
    val state: StateFlow<ChatConnectionState> = _state.asStateFlow()

    private val _publications = MutableSharedFlow<KickPublication>(
        extraBufferCapacity = PUBLICATION_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val publications: SharedFlow<KickPublication> = _publications.asSharedFlow()

    fun retain(topics: Set<String>, channelId: Long) {
        synchronized(lock) { retainLocked(topics, channelId) }
    }

    fun release(topics: Set<String>) {
        synchronized(lock) { releaseLocked(topics) }
    }

    private fun retainLocked(topics: Set<String>, channelId: Long) {
        discoveryChannelId = channelId
        stopJob?.cancel()
        stopJob = null
        topics.forEach { topic ->
            val count = topicRefs[topic] ?: 0
            topicRefs[topic] = count + 1
            if (count == 0) commands.trySend(TopicCommand.Subscribe(topic))
        }
        if (connectionJob?.isActive != true) connectionJob = launchConnection()
    }

    private fun releaseLocked(topics: Set<String>) {
        topics.forEach { topic ->
            val count = topicRefs[topic] ?: return@forEach
            if (count <= 1) {
                topicRefs.remove(topic)
                commands.trySend(TopicCommand.Unsubscribe(topic))
            } else {
                topicRefs[topic] = count - 1
            }
        }
        if (topicRefs.isEmpty() && stopJob == null) {
            stopJob = scope.launch {
                delay(lingerMs)
                stopIfIdle()
            }
        }
    }

    private fun stopIfIdle() {
        synchronized(lock) { stopLocked() }
    }

    private fun stopLocked() {
        if (topicRefs.isNotEmpty()) return
        connectionJob?.cancel()
        connectionJob = null
        stopJob = null
        drainCommands()
        _state.value = ChatConnectionState.Idle
    }

    private fun drainCommands() {
        while (commands.tryReceive().isSuccess) {
            continue
        }
    }

    private fun launchConnection(): Job = scope.launch {
        var attempt = 0
        val networkWatcher = launch {
            networkMonitor.status.collect { status ->
                if (status.available == false) _state.value = ChatConnectionState.WaitingForNetwork
            }
        }
        try {
            networkMonitor.recoverSocket(onFailure = { error ->
                attempt++
                _state.value = ChatConnectionState.Reconnecting(attempt)
                Napier.w("Kick realtime interrupted: ${(error as? KickRealtimeException)?.code ?: error::class.simpleName}", tag = TAG)
            }) {
                if (attempt == 0) _state.value = ChatConnectionState.Connecting
                runConnection(onConnected = { attempt = 0 })
            }
        } finally {
            networkWatcher.cancel()
        }
    }

    private suspend fun runConnection(onConnected: () -> Unit) {
        val channelId = synchronized(lock) { discoveryChannelId }
        val endpoint = api.realtimeEndpoint(channelId, clientId).orThrow()
        val protocol: RealtimeProtocol = when (endpoint) {
            is RealtimeEndpoint.Centrifugo -> CentrifugoProtocol(json)
            is RealtimeEndpoint.Pusher -> PusherProtocol(json)
        }
        val token = if (protocol.needsToken) api.realtimeToken(clientId).orThrow() else null
        val socket = withTimeout(CONNECT_TIMEOUT_MS) { openSocket(endpoint.url) }
        try {
            protocol.connect(token)?.let { socket.send(it) }
            val connected = withTimeout(HANDSHAKE_TIMEOUT_MS) { awaitConnected(socket, protocol) }
            val subscribed = HashSet<String>()
            val desired = synchronized(lock) {
                drainCommands()
                topicRefs.keys.toList()
            }
            desired.forEach { topic ->
                socket.send(protocol.subscribe(topic))
                subscribed += topic
            }
            _state.value = ChatConnectionState.Connected
            onConnected()
            val refreshReplies = Channel<Long?>(Channel.CONFLATED)
            coroutineScope {
                launch { forwardCommands(socket, protocol, subscribed) }
                connected.refreshInMs?.let { first -> launch { refreshLoop(socket, protocol, first, refreshReplies) } }
                protocol.keepAliveIntervalMs?.let { interval -> launch { keepAlive(socket, protocol, interval) } }
                readLoop(socket, protocol, connected.silenceLimitMs, refreshReplies)
            }
        } finally {
            socket.close()
        }
    }

    private suspend fun awaitConnected(socket: RealtimeSocket, protocol: RealtimeProtocol): RealtimeFrame.Connected {
        while (true) {
            val text = socket.receive() ?: throw KickRealtimeException(CLOSED)
            for (frame in protocol.decode(text)) {
                when (frame) {
                    is RealtimeFrame.Connected -> return frame
                    RealtimeFrame.Ping -> protocol.pong()?.let { socket.send(it) }
                    is RealtimeFrame.Failed -> throw KickRealtimeException(frame.code)
                    RealtimeFrame.Disconnected -> throw KickRealtimeException(CLOSED)
                    else -> Unit
                }
            }
        }
    }

    private suspend fun readLoop(
        socket: RealtimeSocket,
        protocol: RealtimeProtocol,
        silenceLimitMs: Long,
        refreshReplies: Channel<Long?>
    ) {
        while (true) {
            val received = withTimeoutOrNull(silenceLimitMs) { Received(socket.receive()) }
                ?: throw KickRealtimeException(SILENCE)
            val text = received.text ?: throw KickRealtimeException(CLOSED)
            for (frame in protocol.decode(text)) {
                when (frame) {
                    RealtimeFrame.Ping -> protocol.pong()?.let { socket.send(it) }
                    is RealtimeFrame.Publication -> _publications.tryEmit(KickPublication(frame.topic, frame.event, frame.data))
                    is RealtimeFrame.Refreshed -> refreshReplies.trySend(frame.refreshInMs)
                    is RealtimeFrame.Failed -> if (frame.fatal) throw KickRealtimeException(frame.code)
                    RealtimeFrame.Disconnected -> throw KickRealtimeException(CLOSED)
                    else -> Unit
                }
            }
        }
    }

    private suspend fun forwardCommands(socket: RealtimeSocket, protocol: RealtimeProtocol, subscribed: MutableSet<String>) {
        for (command in commands) {
            when (command) {
                is TopicCommand.Subscribe -> if (subscribed.add(command.topic)) socket.send(protocol.subscribe(command.topic))
                is TopicCommand.Unsubscribe -> if (subscribed.remove(command.topic)) socket.send(protocol.unsubscribe(command.topic))
            }
        }
    }

    private suspend fun refreshLoop(socket: RealtimeSocket, protocol: RealtimeProtocol, firstDelayMs: Long, replies: Channel<Long?>) {
        var next: Long? = firstDelayMs
        while (next != null) {
            delay(next)
            val token = api.realtimeToken(clientId).orThrow()
            protocol.refresh(token)?.let { socket.send(it) } ?: return
            next = withTimeoutOrNull(HANDSHAKE_TIMEOUT_MS) { replies.receive() } ?: throw KickRealtimeException(REFRESH)
        }
    }

    private suspend fun keepAlive(socket: RealtimeSocket, protocol: RealtimeProtocol, intervalMs: Long) {
        while (true) {
            delay(intervalMs)
            protocol.keepAlive()?.let { socket.send(it) }
        }
    }

    private fun <T> PlatformOutcome<T>.orThrow(): T = when (this) {
        is PlatformOutcome.Success -> value
        is PlatformOutcome.Failure -> throw KickRealtimeException(failure::class.simpleName ?: "failure")
    }

    private companion object {
        const val TAG = "KickRealtime"
        const val LINGER_MS = 20_000L
        const val CONNECT_TIMEOUT_MS = 15_000L
        const val HANDSHAKE_TIMEOUT_MS = 15_000L
        const val PUBLICATION_BUFFER = 2_048
        const val CLOSED = "closed"
        const val SILENCE = "silence"
        const val REFRESH = "refresh"
    }
}
