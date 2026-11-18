package io.rudione.chatone.presentation.rewardqueue

import androidx.compose.runtime.Composable

@Composable
expect fun RewardQueueWindow(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit
)
