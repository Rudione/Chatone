package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.platform.kick.realtime.KickPublication
import io.rudione.chatone.platform.kick.realtime.KickPublicationSubscription
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class KickHistoryBufferTest {
    @Test
    fun laneAcceptsFiveThousandPublicationsBeforeHistoryReturns() = runTest {
        val history = CompletableDeferred<Unit>()
        val result = mutableListOf<Int>()
        val subscription = KickPublicationSubscription(setOf("room.42")) { it.cancelPending() }
        val consumer = launch {
            try {
                history.await()
                result.add(-1)
                subscription.publications.collect { result.add(it.data.getValue("id").jsonPrimitive.int) }
            } finally {
                subscription.close()
            }
        }
        runCurrent()
        repeat(5_000) {
            subscription.publish(KickPublication("room.42", "message", buildJsonObject { put("id", it) }), estimatedCost = 1024)
        }
        assertEquals(0L, subscription.rejectedCount)
        assertEquals(emptyList(), result)
        history.complete(Unit)
        runCurrent()
        assertEquals((-1 until 5000).toList(), result)
        consumer.cancelAndJoin()
    }
}
