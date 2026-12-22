package io.rudione.chatone.data.repository

import kotlinx.coroutines.test.runTest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AccountTokenStorageTest {
    @Test
    fun failedLoginRevokesOnlyTheUnstoredGrant() = runTest {
        var revoked = 0
        val saved = storeIssuedGrant(save = { "saved" }, revoke = { revoked++ })
        assertEquals("saved", saved)
        assertEquals(0, revoked)
        assertNull(storeIssuedGrant<String>(
            save = { throw TokenStorageUnavailable() },
            revoke = { revoked++ }
        ))
        assertEquals(1, revoked)
        assertNull(storeIssuedGrant<String>(
            save = { throw TokenStorageUnavailable() },
            revoke = { error("offline") }
        ))
    }

    @Test
    fun unavailableStorageStopsWriteWithoutRevealingInput() {
        for (result in listOf(null, "", "test-value")) {
            val failure = assertFailsWith<TokenStorageUnavailable> {
                protectAccountToken("test-value") { result }
            }
            assertFalse(failure.toString().contains("test-value"))
        }
        assertFailsWith<TokenStorageUnavailable> {
            protectAccountToken("test-value") { error("test-value") }
        }
    }

    @Test
    fun emptyRefreshAndReservedPrefixAreHandledAsInput() {
        assertEquals("", protectAccountToken("") { error("unexpected") })
        assertEquals("cv1:protected", protectAccountToken("cv1:raw") { "cv1:protected" })
    }
}
