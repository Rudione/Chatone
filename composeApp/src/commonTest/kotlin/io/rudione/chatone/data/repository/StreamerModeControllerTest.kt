package io.rudione.chatone.data.repository

import com.russhwolf.settings.Settings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StreamerModeControllerTest {

    private class InMemorySettings : Settings {
        private val values = HashMap<String, Any>()
        override val keys: Set<String> get() = values.keys
        override val size: Int get() = values.size
        override fun clear() = values.clear()
        override fun remove(key: String) {
            values.remove(key)
        }
        override fun hasKey(key: String): Boolean = key in values
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun getInt(key: String, defaultValue: Int): Int = values[key] as? Int ?: defaultValue
        override fun getIntOrNull(key: String): Int? = values[key] as? Int
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun getLong(key: String, defaultValue: Long): Long = values[key] as? Long ?: defaultValue
        override fun getLongOrNull(key: String): Long? = values[key] as? Long
        override fun putString(key: String, value: String) = put(key, value)
        override fun getString(key: String, defaultValue: String): String = values[key] as? String ?: defaultValue
        override fun getStringOrNull(key: String): String? = values[key] as? String
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun getFloat(key: String, defaultValue: Float): Float = values[key] as? Float ?: defaultValue
        override fun getFloatOrNull(key: String): Float? = values[key] as? Float
        override fun putDouble(key: String, value: Double) = put(key, value)
        override fun getDouble(key: String, defaultValue: Double): Double = values[key] as? Double ?: defaultValue
        override fun getDoubleOrNull(key: String): Double? = values[key] as? Double
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = values[key] as? Boolean ?: defaultValue
        override fun getBooleanOrNull(key: String): Boolean? = values[key] as? Boolean

        private fun put(key: String, value: Any) {
            values[key] = value
        }
    }

    @Test
    fun defaultsHideOnlyWhatShouldNeverReachStream() {
        val settings = InMemorySettings()
        settings.putBoolean("streamer_mode_enabled", true)

        val state = StreamerModeController(settings).state.value

        assertTrue(state.enabled)
        assertTrue(state.linkPreviewsBlurred)
        assertTrue(state.mentionSoundsMuted)
        assertTrue(state.privateMessagesHidden)
        assertFalse(state.moderationNoticesHidden)
        assertFalse(state.avatarsHidden)
        assertFalse(state.heldMessagesHidden)
    }

    @Test
    fun legacyModButtonKeysAreDropped() {
        val settings = InMemorySettings()
        settings.putBoolean("streamer_mode_enabled", true)
        settings.putBoolean("streamer_mode_hide_mod", true)
        settings.putBoolean("streamer_mode_hide_mod_v2", true)

        val state = StreamerModeController(settings).state.value

        assertFalse(state.moderationNoticesHidden)
        assertFalse(settings.hasKey("streamer_mode_hide_mod"))
        assertFalse(settings.hasKey("streamer_mode_hide_mod_v2"))
    }

    @Test
    fun optionsPersistAcrossInstances() {
        val settings = InMemorySettings()
        settings.putBoolean("streamer_mode_enabled", true)
        StreamerModeController(settings).setOptions { it.copy(hideModerationNotices = true, muteMentionSounds = false) }

        val state = StreamerModeController(settings).state.value

        assertTrue(state.moderationNoticesHidden)
        assertFalse(state.mentionSoundsMuted)
    }

    @Test
    fun nothingIsHiddenWhileModeIsOff() {
        val state = StreamerModeController(InMemorySettings()).state.value

        assertFalse(state.linkPreviewsBlurred)
        assertFalse(state.privateMessagesHidden)
        assertFalse(state.mentionSoundsMuted)
    }
}
