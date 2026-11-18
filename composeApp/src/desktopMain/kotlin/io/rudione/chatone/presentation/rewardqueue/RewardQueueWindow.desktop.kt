package io.rudione.chatone.presentation.rewardqueue

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.reward_queue_title
import io.rudione.chatone.presentation.window.ChatoneDetachedWindow
import io.rudione.chatone.presentation.window.MIN_TOOL_WINDOW_HEIGHT
import io.rudione.chatone.presentation.window.MIN_TOOL_WINDOW_WIDTH
import org.jetbrains.compose.resources.stringResource

@Composable
actual fun RewardQueueWindow(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit
) {
    ChatoneDetachedWindow(
        windowId = "reward-queue",
        title = "Chatone - ${stringResource(Res.string.reward_queue_title)} · #$channelLogin",
        defaultWidth = 1000.dp,
        defaultHeight = 700.dp,
        minWidth = MIN_TOOL_WINDOW_WIDTH,
        minHeight = MIN_TOOL_WINDOW_HEIGHT,
        onCloseRequest = onClose
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            RewardQueueScreen(channelId = channelId, channelLogin = channelLogin, onClose = onClose)
        }
    }
}
