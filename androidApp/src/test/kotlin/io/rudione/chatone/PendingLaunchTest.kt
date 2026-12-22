package io.rudione.chatone

import io.rudione.chatone.util.system.NotificationTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PendingLaunchTest {
    private val first = requireNotNull(NotificationTarget.of("alice", "m1"))
    private val latest = requireNotNull(NotificationTarget.of("bob", "m2"))

    @Test
    fun pendingTargetSurvivesRecreationUntilDeliveredExactlyOnce() {
        val opening = PendingLaunch(null, first)
        val afterThemeChange = PendingLaunch(opening.pending, opening.target)
        assertEquals(first, afterThemeChange.take())
        assertNull(afterThemeChange.take())
        assertFalse(afterThemeChange.pending)
        val afterDelivery = PendingLaunch(afterThemeChange.pending, first)
        assertNull(afterDelivery.take())
        afterDelivery.onNewIntent(latest)
        assertEquals(latest, PendingLaunch(afterDelivery.pending, afterDelivery.target).take())
    }

    @Test
    fun launcherIntentDuringRetryDoesNotDiscardChannelOrMessage() {
        val opening = PendingLaunch(null, first)
        opening.onNewIntent(null)
        opening.onNewIntent(NotificationTarget.of("!"))
        val restored = PendingLaunch(opening.pending, opening.target)
        assertEquals(first, restored.take())
        assertNull(restored.target)
        assertNull(restored.take())
    }

    @Test
    fun onlyLatestValidNotificationWinsAndAnEmptyLaunchDoesNotReplayIt() {
        val opening = PendingLaunch(null, first)
        opening.onNewIntent(latest)
        opening.onNewIntent(null)
        assertEquals(latest, opening.take())
        opening.onNewIntent(null)
        assertTrue(opening.pending)
        assertNull(opening.take())
        assertFalse(opening.pending)
    }
}
