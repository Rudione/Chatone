package io.rudione.chatone.presentation.unban

import androidx.compose.runtime.Composable

@Composable
expect fun UnbanRequestsWindow(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit
)
