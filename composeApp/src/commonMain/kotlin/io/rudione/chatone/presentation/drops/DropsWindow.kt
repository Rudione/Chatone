package io.rudione.chatone.presentation.drops

import androidx.compose.runtime.Composable

@Composable
expect fun DropsWindow(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit
)
