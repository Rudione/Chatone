package io.rudione.chatone.util.settings

import com.russhwolf.settings.Settings
import com.russhwolf.settings.PreferencesSettings
import java.util.prefs.Preferences
import java.nio.file.Files
import java.nio.file.Path
import io.rudione.chatone.util.security.SecretVault

private val desktopSettings by lazy { DesktopSettings(Preferences.userRoot()) }
internal actual fun appSettings(): Settings = desktopSettings

// The no-argument JVM Settings() uses the global Java preferences root.
// Only look up legacy values by a key explicitly requested by Chatone.
internal class DesktopSettings(
    private val legacy: Preferences,
    private val profile: Preferences = legacy.node("io/rudione/chatone"),
    private val data: Preferences = profile.node("data"),
    private val current: Settings = PreferencesSettings(data)
) : Settings by current {
    private val removed = profile.node("removed")
    @Volatile private var useLegacy = !profile.getBoolean(RESET, false)

    private fun source(key: String): Settings {
        if (useLegacy && data.get(key, null) == null && !removed.getBoolean(key, false)) {
            synchronized(this) {
                if (data.get(key, null) == null && !removed.getBoolean(key, false)) {
                    val value = legacy.get(key, null)
                    if (value != null) {
                        data.put(key, value)
                        if (isOwnedSecret(key, value)) {
                            data.flush()
                            check(data.get(key, null) == value)
                            if (legacy.get(key, null) == value) legacy.remove(key)
                            legacy.flush()
                        }
                    }
                }
            }
        }
        return current
    }

    override fun hasKey(key: String): Boolean = source(key).hasKey(key)
    override fun getInt(key: String, defaultValue: Int) = source(key).getInt(key, defaultValue)
    override fun getIntOrNull(key: String) = source(key).getIntOrNull(key)
    override fun getLong(key: String, defaultValue: Long) = source(key).getLong(key, defaultValue)
    override fun getLongOrNull(key: String) = source(key).getLongOrNull(key)
    override fun getFloat(key: String, defaultValue: Float) = source(key).getFloat(key, defaultValue)
    override fun getFloatOrNull(key: String) = source(key).getFloatOrNull(key)
    override fun getDouble(key: String, defaultValue: Double) = source(key).getDouble(key, defaultValue)
    override fun getDoubleOrNull(key: String) = source(key).getDoubleOrNull(key)
    override fun getString(key: String, defaultValue: String) = source(key).getString(key, defaultValue)
    override fun getStringOrNull(key: String) = source(key).getStringOrNull(key)
    override fun getBoolean(key: String, defaultValue: Boolean) = source(key).getBoolean(key, defaultValue)
    override fun getBooleanOrNull(key: String) = source(key).getBooleanOrNull(key)

    @Synchronized
    override fun remove(key: String) {
        if (useLegacy && legacy.get(key, null) != null) {
            removed.putBoolean(key, true)
            if (isOwnedSecret(key, legacy.get(key, null))) legacy.remove(key)
        }
        current.remove(key)
    }

    @Synchronized
    override fun clear() {
        useLegacy = false
        reset(legacy)
    }

    companion object {
        private const val RESET = "legacy_disabled"
        private val privateKeys = setOf(
            "ai_api_key", "giphy_api_key", "image_uploader_config",
            "moderation_first_party_token"
        )
        private val privatePrefixes = listOf(
            "account_proxy_", "moderation_fp_token_", "seventv_vanity_token_"
        )

        // The global root may also contain generic keys such as ai_api_key from
        // unrelated apps. A name match alone never authorizes deleting a value.
        private fun isOwnedSecret(key: String, value: String?) =
            value != null && SecretVault.isSealed(value) &&
                (key in privateKeys || privatePrefixes.any { key.startsWith(it) })

        fun prepare(root: Preferences, home: Path) {
            val profile = root.node("io/rudione/chatone")
            // Decide once, before Koin creates the first SQLite file.
            if (profile.get(RESET, null) == null) {
                val existing = Files.isRegularFile(home.resolve(".chatone/chatone.db"))
                profile.putBoolean(RESET, !existing)
                profile.flush()
            }
        }

        fun reset(root: Preferences) {
            val profile = root.node("io/rudione/chatone")
            if (!profile.getBoolean(RESET, false)) {
                root.keys().filter { isOwnedSecret(it, root.get(it, null)) }.forEach(root::remove)
            }
            profile.putBoolean(RESET, true)
            profile.flush()
            profile.node("data").clear()
            profile.node("removed").clear()
            root.flush()
        }
    }
}
