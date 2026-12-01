package io.rudione.chatone.presentation.broadcast

import androidx.compose.runtime.Composable

@Composable
expect fun StreamDashboardWindow(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit
)
