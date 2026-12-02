package io.rudione.chatone.domain.streamer

data class StreamerModeOptions(
    val hideTokens: Boolean = true,
    val blurLinkPreviews: Boolean = true,
    val hideThumbnails: Boolean = true,
    val hideAvatars: Boolean = false,
    val hideHeldMessages: Boolean = false,
    val hideModerationNotices: Boolean = false,
    val hidePrivateMessages: Boolean = true,
    val muteMentionSounds: Boolean = true,
    val suppressNotifications: Boolean = true,
    val showStreamUpdates: Boolean = true,
    val trigger: StreamerModeTrigger = StreamerModeTrigger.MANUAL
)

data class StreamerModeState(
    val enabled: Boolean = false,
    val options: StreamerModeOptions = StreamerModeOptions(),
    val autoEnabled: Boolean = false
) {
    val tokensHidden: Boolean get() = enabled && options.hideTokens
    val linkPreviewsBlurred: Boolean get() = enabled && options.blurLinkPreviews
    val thumbnailsHidden: Boolean get() = enabled && options.hideThumbnails
    val avatarsHidden: Boolean get() = enabled && options.hideAvatars
    val heldMessagesHidden: Boolean get() = enabled && options.hideHeldMessages
    val moderationNoticesHidden: Boolean get() = enabled && options.hideModerationNotices
    val privateMessagesHidden: Boolean get() = enabled && options.hidePrivateMessages
    val mentionSoundsMuted: Boolean get() = enabled && options.muteMentionSounds
    val notificationsSuppressed: Boolean get() = enabled && options.suppressNotifications
    val streamUpdatesShown: Boolean get() = enabled && options.showStreamUpdates
}
