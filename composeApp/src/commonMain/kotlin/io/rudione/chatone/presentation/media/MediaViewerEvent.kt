package io.rudione.chatone.presentation.media

import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.domain.download.DownloadFormat
import io.rudione.chatone.domain.download.DownloadRange
import io.rudione.chatone.domain.stream.LandscapeChatMode
import io.rudione.chatone.domain.stream.OverlayChatBounds

sealed interface MediaViewerEvent : UiEvent {
    data object Retry : MediaViewerEvent
    data class SelectSource(val index: Int) : MediaViewerEvent
    data object ToggleMute : MediaViewerEvent
    data class SetVolume(val volume: Float) : MediaViewerEvent
    data class SetSpeed(val speed: Float) : MediaViewerEvent
    data object ToggleLooping : MediaViewerEvent
    data class Progress(val positionSeconds: Int) : MediaViewerEvent
    data class Boost(val active: Boolean) : MediaViewerEvent
    data class SetSettingsVisible(val visible: Boolean) : MediaViewerEvent
    data object CycleChatMode : MediaViewerEvent
    data class SetChatMode(val mode: LandscapeChatMode) : MediaViewerEvent
    data class SetSideChatFraction(val fraction: Float) : MediaViewerEvent
    data class SetOverlayBounds(val bounds: OverlayChatBounds) : MediaViewerEvent
    data class SetOverlayLocked(val locked: Boolean) : MediaViewerEvent
    data class SetAmbientLight(val enabled: Boolean) : MediaViewerEvent
    data class OpenDownload(val positionSeconds: Int) : MediaViewerEvent
    data object CloseDownload : MediaViewerEvent
    data class StartDownload(val format: DownloadFormat, val qualityId: String, val range: DownloadRange) : MediaViewerEvent
    data object DeleteClip : MediaViewerEvent
    data object BanCurator : MediaViewerEvent
}
