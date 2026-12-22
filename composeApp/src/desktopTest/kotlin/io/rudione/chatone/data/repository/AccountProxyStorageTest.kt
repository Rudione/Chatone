package io.rudione.chatone.data.repository

import com.russhwolf.settings.PreferencesSettings
import io.rudione.chatone.util.security.PlatformSecretCipher
import com.russhwolf.settings.Settings
import io.rudione.chatone.presentation.account.PerAccountSettingsLoader
import io.rudione.chatone.domain.model.AccountProxyConfig
import io.rudione.chatone.util.security.SecretVault
import io.rudione.chatone.util.settings.SettingsBackup
import io.rudione.chatone.util.settings.SettingsImportExport
import kotlinx.serialization.json.JsonPrimitive
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AccountProxyStorageTest {
    init { PlatformSecretCipher.requireTestBackend() }

    @Test
    fun profileAndIdentityCommitTogetherEvenIfTheLastWriteFails() {
        val node = Preferences.userRoot().node("chatone-switch-" + System.nanoTime())
        try {
            val storage = PreferencesSettings(node)
            var fail = ""
            val settings = object : Settings by storage {
                override fun putString(key: String, value: String) {
                    storage.putString(key, value)
                    if (fail == key) { fail = ""; error("failed after write") }
                }
                override fun putBoolean(key: String, value: Boolean) {
                    if (fail == key) { fail = ""; error("failed before write") }
                    storage.putBoolean(key, value)
                }
            }
            val manager = AccountManager(settings)
            val notifications = mutableListOf<String>()
            val loader = PerAccountSettingsLoader(manager, settings) { notifications.add(manager.activeAccountId.value) }
            manager.setActiveAccount("a")
            settings.putString("wallpaper_path", "/demo/a")
            manager.saveSettingsOverrideJson("b", SettingsImportExport.toJson(SettingsBackup()))
            manager.setOverrideEnabled("b", true)
            fail = "account_active_user_id"
            assertFailsWith<IllegalStateException> { loader.switchProfile("a", "b") }
            assertEquals("a", AccountManager(storage).activeAccountId.value)
            assertEquals("a", manager.activeAccountId.value)
            assertEquals("/demo/a", settings.getString("wallpaper_path", ""))
            assertTrue(notifications.isEmpty())
            loader.switchProfile("a", "b")
            assertEquals(listOf("b"), notifications)
            fail = "account_use_override_b"
            assertFalse(loader.trySetOverrideEnabled("b", false))
            assertTrue(manager.isOverrideEnabled("b"))
            assertFalse(settings.hasKey("wallpaper_path"))
            assertEquals(listOf("b"), notifications)
            assertTrue(loader.trySetOverrideEnabled("b", false))
            assertEquals("/demo/a", settings.getString("wallpaper_path", ""))
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun failedReadbackRestoresRawProxyAndDoesNotChangeActiveState() {
        val node = Preferences.userRoot().node("chatone-readback-" + System.nanoTime())
        try {
            val storage = PreferencesSettings(node)
            var failNextRead = false
            val manager = AccountManager(object : Settings by storage {
                override fun putString(key: String, value: String) {
                    storage.putString(key, value)
                    if (key == "account_proxy_a" && value != original) failNextRead = true
                }
                private val original = storage.getStringOrNull("account_proxy_a")
                override fun getStringOrNull(key: String): String? {
                    if (failNextRead) { failNextRead = false; error("readback") }
                    return storage.getStringOrNull(key)
                }
            })
            manager.setActiveAccount("a")
            val proxy = AccountProxyConfig(host = "test.invalid", port = 8080)
            assertFalse(manager.trySaveProxy("a", proxy))
            assertEquals(null, manager.activeProxy.value)
            assertEquals(null, AccountManager(storage).getProxy("a"))
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun assistantNeverRestoresAKeyForADifferentProvider() {
        val node = Preferences.userRoot().node("chatone-provider-" + System.nanoTime())
        try {
            val storage = PreferencesSettings(node)
            val endpoint = "https://cloud.invalid/v1"
            storage.putString("ai_base_url", endpoint)
            storage.putString("ai_api_key", "cv1:missing")
            val locked = AiAssistantController(storage)
            assertFalse(locked.tryUpdateConfig { it.copy(baseUrl = "http://localhost:11434/v1", apiKey = "") })
            assertEquals(endpoint, storage.getStringOrNull("ai_base_url"))
            assertEquals("cv1:missing", storage.getStringOrNull("ai_api_key"))
            storage.putString("ai_api_key", SecretVault.seal("demo-old"))
            var failOnce = true
            val controller = AiAssistantController(object : Settings by storage {
                override fun putString(key: String, value: String) {
                    storage.putString(key, value)
                    if (key == "ai_base_url" && failOnce) { failOnce = false; error("write failed") }
                }
            })
            assertFalse(controller.tryUpdateConfig { it.copy(baseUrl = "https://other.invalid/v1", apiKey = "demo-new") })
            val restored = AiAssistantController(storage).config.value
            assertEquals(endpoint, restored.baseUrl)
            assertEquals("demo-old", restored.apiKey)
            assertTrue(controller.tryUpdateConfig { it.copy(baseUrl = "http://localhost:11434/v1", apiKey = "") })
            assertEquals("", AiAssistantController(storage).config.value.apiKey)
            assertFalse(storage.hasKey("ai_api_key"))
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun typedPreferencesArePreservedWhenApplyingAnotherProfileFails() {
        val node = Preferences.userRoot().node("chatone-test-profile-write-"+System.nanoTime())
        try {
            val current = mutableMapOf<String, Any>(
                "dark_theme" to true,
                "chat_message_scale_percent" to 125,
                "wallpaper_path" to "/demo/old"
            )
            var failNext = true
            val typed = object : Settings by PreferencesSettings(node) {
                override fun hasKey(key: String) = key in current
                override fun getStringOrNull(key: String) = current[key] as String?
                override fun getBooleanOrNull(key: String) = current[key] as Boolean?
                override fun getIntOrNull(key: String) = current[key] as Int?
                override fun getLongOrNull(key: String) = current[key] as Long?
                override fun getFloatOrNull(key: String) = current[key] as Float?
                override fun putString(key: String, value: String) {
                    if (key == "wallpaper_path" && failNext) {
                        failNext = false
                        error("write failed")
                    }
                    current[key] = value
                }
                override fun putBoolean(key: String, value: Boolean) { current[key] = value }
                override fun putInt(key: String, value: Int) { current[key] = value }
                override fun remove(key: String) { current.remove(key) }
            }
            val saved = SettingsImportExport.snapshot(typed)
            assertEquals(JsonPrimitive(true), saved.values["dark_theme"])
            assertEquals(JsonPrimitive(125), saved.values["chat_message_scale_percent"])
            val replacement = saved.copy(values = mapOf(
                "dark_theme" to JsonPrimitive(false),
                "chat_message_scale_percent" to JsonPrimitive(80),
                "wallpaper_path" to JsonPrimitive("/demo/new")
            ))
            assertFailsWith<IllegalStateException> { SettingsImportExport.applyReplace(typed, replacement) }
            assertEquals(saved.values, SettingsImportExport.snapshot(typed).values)
            SettingsImportExport.applyReplace(typed, replacement)
            assertEquals(replacement.values, SettingsImportExport.snapshot(typed).values)
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun invalidScaleDoesNotChangeOtherSettings() {
        val node = Preferences.userRoot().node("chatone-test-import-range-"+System.nanoTime())
        try {
            val settings = PreferencesSettings(node)
            settings.putInt("font_size", 14)
            settings.putFloat("ui_scale", 1f)
            val backup = SettingsBackup(values = mapOf("font_size" to JsonPrimitive(16), "ui_scale" to JsonPrimitive(0f)))
            assertFalse(SettingsImportExport.applyUntrusted(settings, backup))
            assertEquals(14, settings.getInt("font_size", 0))
            assertEquals(1f, settings.getFloat("ui_scale", 0f))
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun unavailableStorageDoesNotReportAProxyChangeOrDisableIt() {
        val node = Preferences.userRoot().node("chatone-test-proxy-error-"+System.nanoTime())
        try {
            val settings = PreferencesSettings(node)
            val manager = AccountManager(settings)
            manager.setActiveAccount("a")
            val proxy = AccountProxyConfig(host = "test.invalid", port = 8080)
            assertTrue(manager.trySaveProxy("a", proxy))
            val readOnly = AccountManager(object : Settings by settings {
                override fun putString(key: String, value: String) = error("read-only")
                override fun remove(key: String) = error("read-only")
            })
            assertFalse(readOnly.trySaveProxy("a", null))
            assertEquals(proxy, readOnly.activeProxy.value)
            assertFalse(readOnly.tryDisableProxy("a"))
            assertFalse(readOnly.trySaveProxy("a", proxy.copy(port = 8081)))
            assertEquals(proxy, readOnly.activeProxy.value)
            assertEquals(proxy, readOnly.getProxy("a"))
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun unreadableProfilesDoNotReplacePreviousSettingsOrSwitchAccount() {
        val node = Preferences.userRoot().node("chatone-test-profiles-"+System.nanoTime())
        try {
            val settings = PreferencesSettings(node)
            val manager = AccountManager(settings)
            manager.setActiveAccount("a")
            val loader = PerAccountSettingsLoader(manager, settings) {}
            val key = "image_uploader_config"
            val broken = """{"extraHeaders":"cv1:missing"}"""
            val other = SettingsImportExport.toJson(SettingsBackup(values = mapOf(key to JsonPrimitive(broken))))
            manager.saveSettingsOverrideJson("b", other)
            manager.setOverrideEnabled("b", true)
            settings.putString("wallpaper_path", "/demo/a")
            assertFailsWith<IllegalStateException> { loader.switchProfile("a", "b") }
            assertEquals("/demo/a", settings.getString("wallpaper_path", ""))
            assertEquals("a", manager.activeAccountId.value)
            assertEquals(other, manager.getSettingsOverrideJson("b"))
            val base = manager.getGlobalBaseJson()
            settings.putString(key, broken)
            assertFailsWith<IllegalStateException> { loader.captureFor("a") }
            assertEquals(base, manager.getGlobalBaseJson())
            settings.putString(key, "cv1:missing")
            assertFailsWith<IllegalStateException> { loader.captureFor("a") }
            assertEquals(base, manager.getGlobalBaseJson())
            settings.remove(key)
            manager.saveSettingsOverrideJson("b", null)
            assertFailsWith<IllegalStateException> { loader.switchProfile("a", "b") }
            assertEquals(null, manager.getSettingsOverrideJson("b"))
            manager.saveSettingsOverrideJson("b", SettingsImportExport.toJson(SettingsBackup()))
            loader.switchProfile("a", "b")
            assertFalse(settings.hasKey("wallpaper_path"))
            loader.switchProfile("b", "a")
            assertEquals("/demo/a", settings.getString("wallpaper_path", ""))
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun uploaderImportIsProtectedAndLocalProfileRoundTripKeepsTheSettings() {
        val node = Preferences.userRoot().node("chatone-test-import-${System.nanoTime()}")
        val key = "image_uploader_config"
        try {
            val settings = PreferencesSettings(node)
            val raw = JsonPrimitive("""{"enabled":true,"requestUrl":"https://test.invalid/demo","extraHeaders":"demo-value"}""")
            SettingsImportExport.applyUntrusted(settings, SettingsBackup(values = mapOf(key to raw)))
            val stored = settings.getString(key, "")
            assertTrue(SecretVault.isSealed(stored))
            assertTrue("demo-value" in SecretVault.open(stored))
            val snapshot = SettingsImportExport.snapshot(settings)
            val exported = SettingsImportExport.toJson(SettingsImportExport.snapshot(settings, redactSecrets = true))
            assertTrue("demo-value" !in exported && "test.invalid" !in exported)
            settings.remove(key)
            SettingsImportExport.applyReplace(settings, snapshot)
            assertEquals(stored, settings.getString(key, ""))
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun specialCharactersRoundTripAndAccountsStaySeparate() {
        val node = Preferences.userRoot().node("chatone-test-proxy-${System.nanoTime()}")
        try {
            val settings = PreferencesSettings(node)
            val proxy = AccountProxyConfig(host = "test.invalid", port = 8080,
                username = "demo\\a", password = "x\n\"y\\z")
            AccountManager(settings).saveProxy("one", proxy)
            val stored = settings.getString("account_proxy_one", "")
            assertTrue(SecretVault.isSealed(stored))
            val reopened = AccountManager(settings)
            assertEquals(proxy, reopened.getProxy("one"))
            assertEquals(null, reopened.getProxy("two"))
            reopened.saveProxy("one", null)
            assertEquals(null, reopened.getProxy("one"))
        } finally {
            node.removeNode()
        }
    }
}
