package io.rudione.chatone.platform.kick.realtime

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class KickPublicationBudgetTest {
    @Test
    fun multilineFramesChargeEachPublicationOnceAndDrainInOrder() = runTest {
        val queue = KickPublicationSubscription(setOf("room.42")) { it.cancelPending() }
        val payload = "x".repeat(480)
        val lines = (1..100).map { id ->
            """{"push":{"channel":"room.42","pub":{"data":{"event":"message","data":{"id":$id,"text":"$payload"}}}}}"""
        }
        try {
            val frames = CentrifugoProtocol(Json).decode(lines.joinToString("\n"))
            assertEquals(lines.size, frames.size)
            frames.forEachIndexed { index, frame ->
                val item = frame as RealtimeFrame.Publication
                assertEquals(lines[index].length, item.encodedChars)
                queue.publish(KickPublication(item.topic, item.event, item.data), item.estimatedCost)
            }
            assertEquals(0L, queue.rejectedCount)
            val actual = queue.publications.take(100).toList().map { it.data.getValue("id").jsonPrimitive.content }
            assertEquals((1..100).map { it.toString() }, actual)
        } finally {
            queue.close()
        }
    }
}
