package io.rudione.chatone.domain.streamer

import io.rudione.chatone.domain.model.DisplayMessage

data class ChatFeedPrivacy(
    val hideModerationNotices: Boolean = false,
    val hideWhispers: Boolean = false
) {
    val filters: Boolean get() = hideModerationNotices || hideWhispers

    fun allows(message: DisplayMessage): Boolean = when (message) {
        is DisplayMessage.ModerationMsg -> !hideModerationNotices
        is DisplayMessage.WhisperMsg -> !hideWhispers
        else -> true
    }

    companion object {
        fun of(state: StreamerModeState): ChatFeedPrivacy = ChatFeedPrivacy(
            hideModerationNotices = state.moderationNoticesHidden,
            hideWhispers = state.privateMessagesHidden
        )
    }
}
