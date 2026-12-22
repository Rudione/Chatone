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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    private val lock = SynchronizedObject()
    private val subscribers = HashMap<String, MutableSet<KickPublicationSubscription>>()
    private val topicsChanged = Channel<Unit>(Channel.CONFLATED)
    private var discoveryChannelId = 0L
    private var connectionJob: Job? = null
    private var stopJob: Job? = null

    private val _state = MutableStateFlow<ChatConnectionState>(ChatConnectionState.Idle)
    val state: StateFlow<ChatConnectionState> = _state.asStateFlow()

    fun subscribe(topics: Set<String>, channelId: Long): KickPublicationSubscription = synchronized(lock) {
        require(topics.isNotEmpty())
        val subscription = KickPublicationSubscription(topics.toSet(), ::unsubscribe)
        discoveryChannelId = channelId
        stopJob?.cancel()
        stopJob = null
        subscription.topics.forEach { topic ->
            subscribers.getOrPut(topic) { LinkedHashSet() }.add(subscription)
        }
        topicsChanged.trySend(Unit)
        if (connectionJob?.isActive != true) connectionJob = launchConnection()
        subscription
    }

    private fun unsubscribe(subscription: KickPublicationSubscription) {
        synchronized(lock) {
            var removed = false
            subscription.topics.forEach { topic ->
                val listeners = subscribers[topic] ?: return@forEach
                if (listeners.remove(subscription)) removed = true
                if (listeners.isEmpty()) subscribers.remove(topic)
            }
            if (!removed) return
            topicsChanged.trySend(Unit)
            if (subscribers.isEmpty() && stopJob == null) {
                stopJob = scope.launch {
                    delay(lingerMs)
                    synchronized(lock) {
                        if (subscribers.isEmpty()) {
                            connectionJob?.cancel()
                            connectionJob = null
                            stopJob = null
                            _state.value = ChatConnectionState.Idle
                        }
                    }
                }
            }
        }
        // Unregister before canceling. No frame can be routed to a closed subscription.
        subscription.cancelPending()
    }

    private fun publish(publication: KickPublication, estimatedCost: Long) {
        synchronized(lock) {
            // A send may resume an undispatched collector that closes its subscription.
            subscribers[publication.topic]?.toList()?.forEach { listener ->
                if (listener in subscribers[publication.topic].orEmpty()) listener.publish(publication, estimatedCost)
            }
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
            syncTopics(socket, protocol, subscribed)
            _state.value = ChatConnectionState.Connected
            onConnected()
            val refreshReplies = Channel<Long?>(Channel.CONFLATED)
            coroutineScope {
                launch { for (ignored in topicsChanged) syncTopics(socket, protocol, subscribed) }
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
                    is RealtimeFrame.Publication -> publish(
                        KickPublication(frame.topic, frame.event, frame.data),
                        frame.estimatedCost
                    )
                    is RealtimeFrame.Refreshed -> refreshReplies.trySend(frame.refreshInMs)
                    is RealtimeFrame.Failed -> if (frame.fatal) throw KickRealtimeException(frame.code)
                    RealtimeFrame.Disconnected -> throw KickRealtimeException(CLOSED)
                    else -> Unit
                }
            }
        }
    }

    private suspend fun syncTopics(socket: RealtimeSocket, protocol: RealtimeProtocol, subscribed: MutableSet<String>) {
        val desired = synchronized(lock) { subscribers.keys.toSet() }
        for (topic in subscribed - desired) {
            socket.send(protocol.unsubscribe(topic))
            subscribed.remove(topic)
        }
        for (topic in desired - subscribed) {
            socket.send(protocol.subscribe(topic))
            subscribed.add(topic)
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
        const val CLOSED = "closed"
        const val SILENCE = "silence"
        const val REFRESH = "refresh"
    }
}
