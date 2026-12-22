package io.rudione.chatone.presentation.chat.multichat

import com.russhwolf.settings.PreferencesSettings
import io.rudione.chatone.data.repository.AccountManager
import java.util.UUID
import java.util.prefs.Preferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class PanelPersistenceTest {
    @Test
    fun activeProfileOwnsPanelsEvenWhenAccountsAreSortedByCreationDate() {
        val accounts = listOf("new", "old")
        assertEquals("old", panelOwner("old", false, accounts::contains))
        assertEquals("new", panelOwner("new", false, accounts::contains))
        assertEquals("", panelOwner("old", true) { false })
        assertNull(panelOwner("", false, accounts::contains))
        assertNull(panelOwner("removed", false, accounts::contains))
    }

    @Test
    fun reorderRestartSwitchProfileAndClear() = runTest {
        val node = Preferences.userRoot().node("chatone-test-" + UUID.randomUUID())
        try {
            val settings = PreferencesSettings(node)
            val manager = ChatPanelManager()
            fun bind(owner: String) = backgroundScope.launch { PanelPersistence(settings).bind(manager, owner) }
            fun logins() = manager.panels.value.map { it.channelLogin }
            val first = bind("42")
            runCurrent()
            manager.openPanel("#Alice")
            manager.openPanel("kick:bob")
            runCurrent()
            manager.reorder(0, 1)
            runCurrent()
            first.cancelAndJoin()
            val guest = bind("")
            runCurrent()
            assertEquals(emptyList(), logins())
            manager.openPanel("demo")
            runCurrent()
            guest.cancelAndJoin()
            val restored = bind("42")
            runCurrent()
            assertEquals(listOf("kick:bob", "alice"), logins())
            manager.closeAll()
            runCurrent()
            restored.cancelAndJoin()
            assertNull(settings.getStringOrNull(AccountManager.panelKey("42")))
            settings.putString(AccountManager.panelKey("43"), "a,A,#a,/,b,c,d,e,f,g,h")
            val next = bind("43")
            runCurrent()
            assertEquals(listOf("a","b","c","d","e","f","g"), logins())
            next.cancelAndJoin()
            AccountManager(settings).deleteAllPerAccountData("43")
            assertNull(settings.getStringOrNull(AccountManager.panelKey("43")))
        } finally {
            node.removeNode()
        }
    }
}
