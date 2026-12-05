package io.rudione.chatone.presentation.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.stream.LandscapeChatMode
import io.rudione.chatone.domain.stream.StreamPlayerPreferences
import io.rudione.chatone.presentation.stream.ChatModeHint
import io.rudione.chatone.presentation.stream.OverlayChatLook
import io.rudione.chatone.presentation.stream.OverlayChatWindow
import io.rudione.chatone.presentation.stream.SideChatHandle
import io.rudione.chatone.presentation.stream.SideChatPane
import io.rudione.chatone.presentation.stream.ambient.AmbienceViewer
import io.rudione.chatone.presentation.stream.ambient.StreamAmbience
import io.rudione.chatone.presentation.stream.ambient.ambientVideoHalo

@Composable
internal fun MediaLandscapeLayout(
    state: MediaViewerState,
    ambience: StreamAmbience?,
    onEvent: (MediaViewerEvent) -> Unit,
    frame: @Composable (Modifier, @Composable BoxScope.() -> Unit) -> Unit,
    chat: (@Composable (Modifier) -> Unit)?
) {
    val preferences = state.player
    val mode = if (chat == null) LandscapeChatMode.HIDDEN else state.chatMode
    var fraction by remember { mutableFloatStateOf(preferences.sideChatFraction) }
    LaunchedEffect(preferences.sideChatFraction) { fraction = preferences.sideChatFraction }
    var totalWidthPx by remember { mutableIntStateOf(0) }
    if (ambience != null) AmbienceViewer(ambience)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .onSizeChanged { totalWidthPx = it.width }
        ) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val video = Modifier.aspectRatio(16f / 9f)
                    .then(ambience?.let { Modifier.ambientVideoHalo(it, darkBackground = true, spread = HaloSpread, cornerRadius = VideoCorner) } ?: Modifier)
                    .clip(RoundedCornerShape(VideoCorner))
                frame(video) {
                    if (mode == LandscapeChatMode.OVERLAY && chat != null) {
                        OverlayChatWindow(
                            bounds = preferences.overlayBounds,
                            look = OverlayChatLook.from(preferences),
                            locked = preferences.overlayLocked,
                            onBoundsCommitted = { onEvent(MediaViewerEvent.SetOverlayBounds(it)) },
                            onLockedChange = { onEvent(MediaViewerEvent.SetOverlayLocked(it)) },
                            onModeChange = { onEvent(MediaViewerEvent.SetChatMode(it)) },
                            content = chat
                        )
                    }
                    ChatModeHint(state.chatModeChanges, mode)
                }
            }
            if (mode == LandscapeChatMode.SIDE && chat != null) {
                SideChatHandle(
                    onDrag = { delta ->
                        if (totalWidthPx > 0) {
                            fraction = (fraction - delta / totalWidthPx).coerceIn(
                                StreamPlayerPreferences.MIN_SIDE_CHAT_FRACTION,
                                StreamPlayerPreferences.MAX_SIDE_CHAT_FRACTION
                            )
                        }
                    },
                    onDragFinished = { onEvent(MediaViewerEvent.SetSideChatFraction(fraction)) }
                )
                SideChatPane(fraction = { fraction }) { paneModifier ->
                    chat(paneModifier.background(MaterialTheme.colorScheme.surface).padding(top = 4.dp))
                }
            }
        }
    }
}

private val HaloSpread = 40.dp
private val VideoCorner = 14.dp
