package io.rudione.chatone.data.local

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatabaseStartupTest {
    @Test
    fun errorBlocksClientsUntilAnExplicitSuccessfulRetry() = runTest {
        var calls = 0
        val startup = DatabaseStartup { if (++calls == 1) error("synthetic migration failure") }
        assertFalse(startup.open())
        assertEquals(DatabaseStartup.State.Failed, startup.state.value)
        assertTrue(startup.open())
        assertEquals(DatabaseStartup.State.Ready, startup.state.value)
        assertFalse(startup.open())
        assertEquals(2, calls)
    }

    @Test
    fun simultaneousRetryCannotStartServicesTwice() = runTest {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val startup = DatabaseStartup { entered.complete(Unit); release.await() }
        val opening = async { startup.open() }
        entered.await()
        assertEquals(DatabaseStartup.State.Opening, startup.state.value)
        assertFalse(startup.open())
        release.complete(Unit)
        assertTrue(opening.await())
    }

    @Test
    fun cancellationIsNotSwallowed() = runTest {
        val startup = DatabaseStartup { throw CancellationException() }
        assertFailsWith<CancellationException> { startup.open() }
        assertEquals(DatabaseStartup.State.Failed, startup.state.value)
    }
}
