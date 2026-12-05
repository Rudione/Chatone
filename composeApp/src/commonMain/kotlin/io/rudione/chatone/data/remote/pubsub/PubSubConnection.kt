package io.rudione.chatone.data.remote.pubsub

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import io.rudione.chatone.util.network.NetworkMonitor
import io.rudione.chatone.util.network.SocketPulse
import io.rudione.chatone.util.network.recoverSocket
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock

internal data class TopicTokens(val primary: String, val fallback: String?)

internal class PubSubConnection(
    private val httpClient: HttpClient,
    private val scope: CoroutineScope,
    private val networkMonitor: NetworkMonitor,
    private val onMessage: (topic: String, payload: String) -> Unit
) {
    private val lock = Mutex()
    private var desired: Map<String, TopicTokens> = emptyMap()
    private val listened = HashMap<String, String>()
    private val nonces = HashMap<String, String>()
    private val fellBack = HashSet<String>()
    private var session: WebSocketSession? = null
    private var job: Job? = null
    private var nonceSeq = 0L

    suspend fun update(next: Map<String, TopicTokens>) = lock.withLock {
        fellBack.removeAll { desired[it] != next[it] }
        desired = next
        when {
            next.isEmpty() -> stopLocked()
            job?.isActive != true -> startLocked()
            else -> session?.let { syncLocked(it) }
        }
    }

    private fun startLocked() {
        job = scope.launch {
            networkMonitor.recoverSocket(onFailure = { Napier.w("PubSub connection interrupted: ${it::class.simpleName}", tag = TAG) }) { pulse ->
                httpClient.webSocket(URL) {
                    val socket = this
                    try {
                        lock.withLock {
                            session = socket
                            listened.clear()
                            nonces.clear()
                            syncLocked(socket)
                        }
                        pulse.pingWith { socket.send(Frame.Text(PubSubFrames.PING)) }
                        readLoop(socket, pulse)
                    } finally {
                        withContext(NonCancellable) {
                            lock.withLock {
                                if (session === socket) {
                                    session = null
                                    listened.clear()
                                    nonces.clear()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun stopLocked() {
        job?.cancel()
        job = null
        session = null
        listened.clear()
        nonces.clear()
    }

    private suspend fun syncLocked(socket: WebSocketSession) {
        val removed = listened.keys - desired.keys
        removed.forEach { topic ->
            socket.send(Frame.Text(PubSubFrames.unlisten(nonceFor(topic), topic)))
            listened.remove(topic)
        }
        desired.forEach { (topic, tokens) ->
            val token = tokens.fallback?.takeIf { topic in fellBack } ?: tokens.primary
            val current = listened[topic]
            if (current == token) return@forEach
            if (current != null) socket.send(Frame.Text(PubSubFrames.unlisten(nonceFor(topic), topic)))
            socket.send(Frame.Text(PubSubFrames.listen(nonceFor(topic), topic, token)))
            listened[topic] = token
        }
    }

    private suspend fun readLoop(socket: WebSocketSession, pulse: SocketPulse) = coroutineScope {
        val lastPong = atomic(now())
        val watchdog = launch {
            while (isActive) {
                delay(PING_INTERVAL_MS)
                if (now() - lastPong.value > PONG_TIMEOUT_MS) throw PubSubHeartbeatTimeout()
                socket.send(Frame.Text(PubSubFrames.PING))
            }
        }
        try {
            while (isActive) {
                val frame = withTimeoutOrNull(PONG_TIMEOUT_MS) { socket.incoming.receiveCatching().getOrNull() }
                    ?: throw PubSubHeartbeatTimeout()
                pulse.received()
                if (frame !is Frame.Text) continue
                when (val parsed = PubSubFrames.parse(frame.readText())) {
                    PubSubFrame.Pong -> lastPong.value = now()
                    PubSubFrame.Reconnect -> return@coroutineScope
                    is PubSubFrame.Response -> onResponse(parsed, socket)
                    is PubSubFrame.Message -> onMessage(parsed.topic, parsed.payload)
                    null -> Unit
                }
            }
        } finally {
            watchdog.cancel()
        }
    }

    private suspend fun onResponse(response: PubSubFrame.Response, socket: WebSocketSession) = lock.withLock {
        val topic = nonces.remove(response.nonce) ?: return@withLock
        val error = response.error ?: return@withLock
        Napier.e("PubSub LISTEN error [${topic.substringBefore('.')}]: $error", tag = TAG)
        val tokens = desired[topic] ?: return@withLock
        val fallback = tokens.fallback
        if (error == BAD_AUTH && fallback != null && topic !in fellBack && session === socket) {
            fellBack += topic
            socket.send(Frame.Text(PubSubFrames.listen(nonceFor(topic), topic, fallback)))
            listened[topic] = fallback
        }
    }

    private fun nonceFor(topic: String): String {
        if (nonces.size > MAX_PENDING_NONCES) nonces.clear()
        val nonce = "c${++nonceSeq}"
        nonces[nonce] = topic
        return nonce
    }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private companion object {
        const val TAG = "TwitchPubSub"
        const val URL = "wss://pubsub-edge.twitch.tv/v1"
        const val BAD_AUTH = "ERR_BADAUTH"
        const val PING_INTERVAL_MS = 30_000L
        const val PONG_TIMEOUT_MS = 45_000L
        const val MAX_PENDING_NONCES = 512
    }
}

private class PubSubHeartbeatTimeout : Exception()
