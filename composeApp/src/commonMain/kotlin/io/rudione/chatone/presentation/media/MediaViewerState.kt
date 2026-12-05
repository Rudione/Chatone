package io.rudione.chatone.presentation.media

import androidx.compose.runtime.Immutable
import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.download.DownloadOptions
import io.rudione.chatone.domain.media.MediaDetails
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.stream.LandscapeChatMode
import io.rudione.chatone.domain.stream.StreamPlayerPreferences

enum class ViewerLoad { LOADING, READY, MISSING, FAILED }

@Immutable
data class ReplayEntry(val revealAtMs: Long, val message: DisplayMessage.PrivMsg)

@Immutable
data class DownloadSheetState(
    val positionSeconds: Int,
    val loading: Boolean = true,
    val options: DownloadOptions? = null
)

@Immutable
data class MediaViewerState(
    val load: ViewerLoad = ViewerLoad.LOADING,
    val details: MediaDetails? = null,
    val sourceIndex: Int = 0,
    val muted: Boolean = false,
    val volume: Float = 1f,
    val speed: Float = 1f,
    val looping: Boolean = true,
    val replayMessages: List<ReplayEntry> = emptyList(),
    val replayPrimed: Boolean = false,
    val replayHasClock: Boolean = false,
    val canModerate: Boolean = false,
    val busy: Boolean = false,
    val deleted: Boolean = false,
    val offline: Boolean = false,
    val canDownload: Boolean = false,
    val boosting: Boolean = false,
    val settingsVisible: Boolean = false,
    val chatModeChanges: Int = 0,
    val player: StreamPlayerPreferences = StreamPlayerPreferences(),
    val download: DownloadSheetState? = null
) : UiState {
    val ambientLight: Boolean get() = player.ambientLight
    val chatMode: LandscapeChatMode get() = player.landscapeChatMode
}
