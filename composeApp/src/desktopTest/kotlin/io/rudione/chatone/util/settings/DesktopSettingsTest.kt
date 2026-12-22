package io.rudione.chatone.util.settings

import io.rudione.chatone.data.local.openDesktopDatabase
import io.rudione.chatone.util.system.DesktopReset
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopSettingsTest {
    @Test
    fun legacyReadsAndNewWritesAreScopedAndRemovedKeysStayRemoved() = isolated { root, _ ->
        root.putInt("scrollback_limit", 42)
        root.put("ai_api_key", "cv1:synthetic")
        root.put("otherApp", "untouched")
        val settings = DesktopSettings(root)
        assertEquals(42, settings.getIntOrNull("scrollback_limit"))
        settings.putInt("scrollback_limit", 99)
        assertEquals(42, root.getInt("scrollback_limit", 0))
        assertEquals(99, DesktopSettings(root).getInt("scrollback_limit", 0))
        assertEquals("cv1:synthetic", settings.getStringOrNull("ai_api_key"))
        assertNull(root.get("ai_api_key", null))
        assertEquals("cv1:synthetic", DesktopSettings(root).getStringOrNull("ai_api_key"))
        settings.remove("scrollback_limit")
        assertNull(DesktopSettings(root).getIntOrNull("scrollback_limit"))
        settings.clear()
        assertFalse(settings.hasKey("scrollback_limit"))
        assertEquals("untouched", root.get("otherApp", null))
    }

    @Test
    fun resetWaitsForSqliteDoesNotCrossProfileAndRetriesAfterFailure() = isolated { root, home ->
        val data = home.resolve(".chatone")
        val outside = Files.writeString(home.resolve("sibling"), "keep")
        root.put("unrelated", "keep")
        root.put("ai_api_key", "belongs-to-another-client")
        root.node("other").put("entry", "keep")
        root.put("open_channels", "legacy")
        root.put("account_proxy_1", "cv1:demo")
        val settings = DesktopSettings(root)
        settings.putString("account_active_user_id", "1")
        val db = data.resolve("chatone.db")
        openDesktopDatabase(db.toFile()).use {
            DesktopReset.complete(root, home) { error("no pending operation") }
            DesktopReset.request(root, 123L)
            assertFailsWith<IllegalStateException> {
                DesktopReset.complete(root, home) { error("still in use") }
            }
            assertTrue(Files.exists(db))
            assertEquals("1", settings.getStringOrNull("account_active_user_id"))
        }
        DesktopReset.complete(root, home) { assertEquals(123L, it) }
        assertFalse(Files.exists(data))
        assertEquals("keep", Files.readString(outside))
        assertEquals("keep", root.get("unrelated", null))
        assertEquals("belongs-to-another-client", root.get("ai_api_key", null))
        assertEquals("keep", root.node("other").get("entry", null))
        assertNull(root.get("account_proxy_1", null))
        val fresh = DesktopSettings(root)
        assertNull(fresh.getStringOrNull("account_active_user_id"))
        assertNull(fresh.getStringOrNull("open_channels"))
        fresh.putString("open_channels", "new")
        DesktopReset.complete(root, home) { error("must only run once") }
        assertEquals("new", DesktopSettings(root).getStringOrNull("open_channels"))
    }

    @Test
    fun newProfileNeverReadsOrClearsGlobalSettingsEvenAfterReopening() = isolated { root, home ->
        root.put("ai_api_key", "other-client")
        root.put("open_channels", "foreign")
        DesktopReset.complete(root, home)
        openDesktopDatabase(home.resolve(".chatone/chatone.db").toFile()).close()
        DesktopReset.complete(root, home)
        val settings = DesktopSettings(root)
        assertNull(settings.getStringOrNull("open_channels"))
        assertNull(settings.getStringOrNull("ai_api_key"))
        settings.putString("ai_api_key", "local")
        settings.clear()
        assertEquals("other-client", root.get("ai_api_key", null))
        assertEquals("foreign", root.get("open_channels", null))
    }

    private fun isolated(block: (Preferences, Path) -> Unit) {
        val home = Files.createTempDirectory("chatone-settings-test")
        val root = Preferences.userRoot().node("chatone-test-" + UUID.randomUUID())
        try {
            block(root, home)
        } finally {
            root.removeNode()
            home.toFile().deleteRecursively()
        }
    }
}
