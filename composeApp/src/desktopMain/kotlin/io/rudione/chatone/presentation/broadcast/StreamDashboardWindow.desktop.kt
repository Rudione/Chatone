package io.rudione.chatone.presentation.broadcast

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_title
import io.rudione.chatone.presentation.window.ChatoneDetachedWindow
import io.rudione.chatone.presentation.window.MIN_TOOL_WINDOW_HEIGHT
import io.rudione.chatone.presentation.window.MIN_TOOL_WINDOW_WIDTH
import org.jetbrains.compose.resources.stringResource

@Composable
actual fun StreamDashboardWindow(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit
) {
    ChatoneDetachedWindow(
        windowId = "stream-dashboard",
        title = "Chatone - ${stringResource(Res.string.stream_dashboard_title)} · #$channelLogin",
        defaultWidth = 900.dp,
        defaultHeight = 680.dp,
        minWidth = MIN_TOOL_WINDOW_WIDTH,
        minHeight = MIN_TOOL_WINDOW_HEIGHT,
        onCloseRequest = onClose
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            StreamDashboardScreen(channelId = channelId, channelLogin = channelLogin, onClose = onClose)
        }
    }
}
