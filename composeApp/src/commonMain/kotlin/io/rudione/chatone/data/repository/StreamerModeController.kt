package io.rudione.chatone.data.repository

import com.russhwolf.settings.Settings
import io.rudione.chatone.domain.streamer.StreamerAutomationRules
import io.rudione.chatone.domain.streamer.StreamerModeTrigger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class StreamerModeController(private val settings: Settings) {

    data class Options(
        val hideModActions: Boolean = false,
        val hideTokens: Boolean = true,
        val hideThumbnails: Boolean = true,
        val suppressNotifications: Boolean = true,
        val hidePrivateMessages: Boolean = true,
        val showStreamUpdates: Boolean = true,
        val trigger: StreamerModeTrigger = StreamerModeTrigger.MANUAL
    )

    data class State(val enabled: Boolean, val options: Options, val autoEnabled: Boolean = false) {
        val tokensHidden: Boolean get() = enabled && options.hideTokens
        val thumbnailsHidden: Boolean get() = enabled && options.hideThumbnails
        val modActionsHidden: Boolean get() = enabled && options.hideModActions
        val notificationsSuppressed: Boolean get() = enabled && options.suppressNotifications
        val privateMessagesHidden: Boolean get() = enabled && options.hidePrivateMessages
        val streamUpdatesShown: Boolean get() = enabled && options.showStreamUpdates
    }

    private val _state = MutableStateFlow(load())
    val state: StateFlow<State> = _state.asStateFlow()

    val enabled: Boolean get() = _state.value.enabled
    val options: Options get() = _state.value.options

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

    fun setOptions(transform: (Options) -> Options) {
        val next = transform(_state.value.options)
        settings.putBoolean(KEY_HIDE_MOD, next.hideModActions)
        settings.putBoolean(KEY_HIDE_TOKENS, next.hideTokens)
        settings.putBoolean(KEY_HIDE_THUMBS, next.hideThumbnails)
        settings.putBoolean(KEY_SUPPRESS_NOTIF, next.suppressNotifications)
        settings.putBoolean(KEY_HIDE_PRIVATE_MESSAGES, next.hidePrivateMessages)
        settings.putBoolean(KEY_STREAM_UPDATES, next.showStreamUpdates)
        settings.putString(KEY_TRIGGER, next.trigger.name)
        _state.update { current -> current.copy(options = next) }
    }

    fun maskToken(token: String): String =
        if (enabled && options.hideTokens && token.isNotEmpty()) "•".repeat(
            minOf(
                token.length,
                12
            )
        ) else token

    private fun load(): State = State(
        enabled = settings.getBoolean(KEY_ENABLED, false),
        autoEnabled = settings.getBoolean(KEY_ENABLED, false) && settings.getBoolean(KEY_AUTO_ENABLED, false),
        options = Options(
            hideModActions = settings.getBoolean(KEY_HIDE_MOD, false).also { settings.remove(LEGACY_KEY_HIDE_MOD) },
            hideTokens = settings.getBoolean(KEY_HIDE_TOKENS, true),
            hideThumbnails = settings.getBoolean(KEY_HIDE_THUMBS, true),
            suppressNotifications = settings.getBoolean(KEY_SUPPRESS_NOTIF, true),
            hidePrivateMessages = settings.getBoolean(KEY_HIDE_PRIVATE_MESSAGES, true),
            showStreamUpdates = settings.getBoolean(KEY_STREAM_UPDATES, true),
            trigger = StreamerAutomationRules.fromKey(settings.getStringOrNull(KEY_TRIGGER))
        )
    )

    companion object {
        private const val KEY_ENABLED = "streamer_mode_enabled"
        private const val KEY_HIDE_MOD = "streamer_mode_hide_mod_v2"
        private const val LEGACY_KEY_HIDE_MOD = "streamer_mode_hide_mod"
        private const val KEY_HIDE_TOKENS = "streamer_mode_hide_tokens"
        private const val KEY_HIDE_THUMBS = "streamer_mode_hide_thumbs"
        private const val KEY_SUPPRESS_NOTIF = "streamer_mode_suppress_notif"
        private const val KEY_HIDE_PRIVATE_MESSAGES = "streamer_mode_hide_private_messages"
        private const val KEY_STREAM_UPDATES = "streamer_mode_stream_updates"
        private const val KEY_TRIGGER = "streamer_mode_trigger"
        private const val KEY_AUTO_ENABLED = "streamer_mode_auto_enabled"
    }
}
