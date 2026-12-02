package io.rudione.chatone.data.repository

import com.russhwolf.settings.Settings
import io.rudione.chatone.domain.streamer.StreamerAutomationRules
import io.rudione.chatone.domain.streamer.StreamerModeOptions
import io.rudione.chatone.domain.streamer.StreamerModeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class StreamerModeController(private val settings: Settings) {

    private val _state = MutableStateFlow(load())
    val state: StateFlow<StreamerModeState> = _state.asStateFlow()

    val enabled: Boolean get() = _state.value.enabled
    val options: StreamerModeOptions get() = _state.value.options

    fun setEnabled(value: Boolean) {
        settings.putBoolean(KEY_ENABLED, value)
        settings.putBoolean(KEY_AUTO_ENABLED, false)
        _state.update { it.copy(enabled = value, autoEnabled = false) }
    }

    fun applyAutomatic(wanted: Boolean) {
        val current = _state.value
        when {
            wanted && !current.enabled -> {
                settings.putBoolean(KEY_ENABLED, true)
                settings.putBoolean(KEY_AUTO_ENABLED, true)
                _state.update { it.copy(enabled = true, autoEnabled = true) }
            }
            !wanted && current.enabled && current.autoEnabled -> {
                settings.putBoolean(KEY_ENABLED, false)
                settings.putBoolean(KEY_AUTO_ENABLED, false)
                _state.update { it.copy(enabled = false, autoEnabled = false) }
            }
        }
    }

    fun setOptions(transform: (StreamerModeOptions) -> StreamerModeOptions) {
        val next = transform(_state.value.options)
        BOOLEAN_KEYS.forEach { (key, read) -> settings.putBoolean(key, read(next)) }
        settings.putString(KEY_TRIGGER, next.trigger.name)
        _state.update { current -> current.copy(options = next) }
    }

    fun maskToken(token: String): String =
        if (_state.value.tokensHidden && token.isNotEmpty()) "•".repeat(minOf(token.length, 12)) else token

    private fun load(): StreamerModeState {
        LEGACY_KEYS.forEach(settings::remove)
        val defaults = StreamerModeOptions()
        fun flag(key: String, fallback: Boolean) = settings.getBoolean(key, fallback)
        val enabled = settings.getBoolean(KEY_ENABLED, false)
        return StreamerModeState(
            enabled = enabled,
            autoEnabled = enabled && settings.getBoolean(KEY_AUTO_ENABLED, false),
            options = StreamerModeOptions(
                hideTokens = flag(KEY_HIDE_TOKENS, defaults.hideTokens),
                blurLinkPreviews = flag(KEY_BLUR_LINKS, defaults.blurLinkPreviews),
                hideThumbnails = flag(KEY_HIDE_THUMBS, defaults.hideThumbnails),
                hideAvatars = flag(KEY_HIDE_AVATARS, defaults.hideAvatars),
                hideHeldMessages = flag(KEY_HIDE_HELD, defaults.hideHeldMessages),
                hideModerationNotices = flag(KEY_HIDE_MOD_NOTICES, defaults.hideModerationNotices),
                hidePrivateMessages = flag(KEY_HIDE_PRIVATE_MESSAGES, defaults.hidePrivateMessages),
                muteMentionSounds = flag(KEY_MUTE_MENTIONS, defaults.muteMentionSounds),
                suppressNotifications = flag(KEY_SUPPRESS_NOTIF, defaults.suppressNotifications),
                showStreamUpdates = flag(KEY_STREAM_UPDATES, defaults.showStreamUpdates),
                trigger = StreamerAutomationRules.fromKey(settings.getStringOrNull(KEY_TRIGGER))
            )
        )
    }

    companion object {
        private const val KEY_ENABLED = "streamer_mode_enabled"
        private const val KEY_AUTO_ENABLED = "streamer_mode_auto_enabled"
        private const val KEY_TRIGGER = "streamer_mode_trigger"
        private const val KEY_HIDE_TOKENS = "streamer_mode_hide_tokens"
        private const val KEY_BLUR_LINKS = "streamer_mode_blur_links"
        private const val KEY_HIDE_THUMBS = "streamer_mode_hide_thumbs"
        private const val KEY_HIDE_AVATARS = "streamer_mode_hide_avatars"
        private const val KEY_HIDE_HELD = "streamer_mode_hide_held"
        private const val KEY_HIDE_MOD_NOTICES = "streamer_mode_hide_mod_notices"
        private const val KEY_HIDE_PRIVATE_MESSAGES = "streamer_mode_hide_private_messages"
        private const val KEY_MUTE_MENTIONS = "streamer_mode_mute_mentions"
        private const val KEY_SUPPRESS_NOTIF = "streamer_mode_suppress_notif"
        private const val KEY_STREAM_UPDATES = "streamer_mode_stream_updates"
        private val LEGACY_KEYS = listOf("streamer_mode_hide_mod", "streamer_mode_hide_mod_v2")

        private val BOOLEAN_KEYS: List<Pair<String, (StreamerModeOptions) -> Boolean>> = listOf(
            KEY_HIDE_TOKENS to { it.hideTokens },
            KEY_BLUR_LINKS to { it.blurLinkPreviews },
            KEY_HIDE_THUMBS to { it.hideThumbnails },
            KEY_HIDE_AVATARS to { it.hideAvatars },
            KEY_HIDE_HELD to { it.hideHeldMessages },
            KEY_HIDE_MOD_NOTICES to { it.hideModerationNotices },
            KEY_HIDE_PRIVATE_MESSAGES to { it.hidePrivateMessages },
            KEY_MUTE_MENTIONS to { it.muteMentionSounds },
            KEY_SUPPRESS_NOTIF to { it.suppressNotifications },
            KEY_STREAM_UPDATES to { it.showStreamUpdates }
        )
    }
}
