package io.rudione.chatone.presentation.broadcast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.rudione.chatone.presentation.components.SystemBarsAppearance
import io.rudione.chatone.presentation.stream.FloatingStreamPlayer
import io.rudione.chatone.presentation.stream.LocalFloatingStreamPlayer

@Composable
actual fun StreamDashboardWindow(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit
) {
    if (LocalFloatingStreamPlayer.current?.isPictureInPicture == true) return
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        SystemBarsAppearance(lightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            StreamDashboardScreen(channelId = channelId, channelLogin = channelLogin, onClose = onClose)
            FloatingStreamPlayer(onExpand = onClose)
        }
    }
}
