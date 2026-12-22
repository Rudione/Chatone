package io.rudione.chatone.util.security

import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SecretStorageTest {
    @Test
    fun refusesUnavailableOrUnreadableValuesWithoutFallingBackToInput() {
        assertNull(protectedValue("demo", { null }, { "demo" }))
        assertNull(protectedValue("demo", { "" }, { "demo" }))
        assertNull(protectedValue("demo", { error("locked") }, { null }))
        assertNull(protectedValue("demo", { "payload" }, { null }))
        assertNull(protectedValue("demo", { "payload" }, { "wrong" }))
        assertFailsWith<CancellationException> {
            protectedValue("demo", { throw CancellationException() }, { null })
        }
    }

    @Test
    fun freshInputWithReservedPrefixStillGoesThroughTheBackend() {
        assertEquals("cv1:payload", protectedValue("cv1:demo", { "payload" }, { "cv1:demo" }))
    }
}
