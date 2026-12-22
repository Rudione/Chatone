package io.rudione.chatone.platform.kick.realtime

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.rudione.chatone.domain.platform.chat.ChatConnectionState
import io.rudione.chatone.platform.kick.api.KickHttp
import io.rudione.chatone.platform.kick.api.KickWebApi
import io.rudione.chatone.util.network.NetworkMonitor
import io.rudione.chatone.util.network.NetworkStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class KickReconnectTest {
    private class Socket : RealtimeSocket {
        val frames = Channel<String>(Channel.UNLIMITED)
        val sent = mutableListOf<String>()
        var closed = false
        override suspend fun receive() = frames.receiveCatching().getOrNull()
        override suspend fun send(text: String) { sent += text }
        override fun close() { closed = true; frames.close() }
        fun message(id: Int, topic: String = "room.42") {
            check(frames.trySend("""{"event":"message","channel":"$topic","data":{"id":$id}}""").isSuccess)
        }
    }

    @Test
    fun reconnectsAndKeepsAStalledSubscriptionFromDroppingOtherReadersFrames() = runTest {
        val dispatcherForTest = StandardTestDispatcher(testScheduler)
        val http = HttpClient(MockEngine) {
            engine {
                dispatcher = dispatcherForTest
                addHandler {
                    respond("""{"data":{"connections":[{"provider":"pusher","credentials":{"app_key":"demo","cluster":"local"}}]}}""")
                }
            }
        }
        try {
            val sockets = mutableListOf<Socket>()
            val network = MutableStateFlow(NetworkStatus(available = true))
            val client = KickRealtimeClient(
                KickWebApi(KickHttp(http, Json)), backgroundScope, NetworkMonitor(backgroundScope, network),
                Json, "00000000-0000-0000-0000-000000000001",
                openSocket = {
                    Socket().also {
                        sockets += it
                        it.frames.trySend("""{"event":"pusher:connection_established","data":{}}""")
                    }
                }, lingerMs = 10
            )
            val topics = setOf("room.42")
            val slow = client.subscribe(topics, 42)
            val sameTopic = client.subscribe(topics, 42)
            val otherTopic = client.subscribe(setOf("room.43"), 43)
            val delivered = mutableListOf<Int>()
            val peer = mutableListOf<Int>()
            val unrelated = mutableListOf<Int>()
            val resume = CompletableDeferred<Unit>()
            backgroundScope.launch {
                slow.publications.collect {
                    val id = it.data.getValue("id").jsonPrimitive.int
                    delivered += id
                    if (id == 2) resume.await()
                }
            }
            backgroundScope.launch {
                sameTopic.publications.collect { peer += it.data.getValue("id").jsonPrimitive.int }
            }
            backgroundScope.launch {
                otherTopic.publications.collect { unrelated += it.data.getValue("id").jsonPrimitive.int }
            }
            runCurrent()
            assertEquals(ChatConnectionState.Connected, client.state.value)
            val first = sockets.single()
            assertEquals(2, first.sent.count { "pusher:subscribe" in it })
            first.frames.trySend("not JSON")
            first.message(1)
            runCurrent()
            assertEquals(listOf(1), delivered)
            assertEquals(listOf(1), peer)
            first.frames.close()
            runCurrent()
            assertTrue(first.closed)
            advanceTimeBy(10_000)
            runCurrent()
            assertEquals(2, sockets.size)
            val second = sockets.last()
            assertEquals(2, second.sent.count { "pusher:subscribe" in it })
            second.message(2)
            runCurrent()
            assertEquals(listOf(1, 2), delivered)
            for (id in 3..9002) {
                second.message(id)
                if (id % 64 == 0) runCurrent()
            }
            second.message(9003, "room.43")
            runCurrent()
            assertEquals((1..9002).toList(), peer)
            assertEquals(listOf(9003), unrelated)
            assertEquals(0L, slow.rejectedCount)
            assertEquals(0L, sameTopic.rejectedCount)
            assertEquals(0L, otherTopic.rejectedCount)
            resume.complete(Unit)
            runCurrent()
            assertEquals((1..9002).toList(), delivered)
            slow.close()
            slow.close()
            runCurrent()
            assertEquals(0, second.sent.count { "pusher:unsubscribe" in it })
            sameTopic.close()
            otherTopic.close()
            advanceTimeBy(11)
            runCurrent()
            assertTrue(second.closed)
            assertEquals(ChatConnectionState.Idle, client.state.value)
        } finally {
            http.close()
        }
    }
}
