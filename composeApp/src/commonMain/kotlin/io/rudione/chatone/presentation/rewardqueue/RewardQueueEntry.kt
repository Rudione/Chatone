package io.rudione.chatone.presentation.rewardqueue

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.mod_panel_reward_queue_none
import chatone.composeapp.generated.resources.reward_queue_requests
import chatone.composeapp.generated.resources.reward_queue_title
import io.rudione.chatone.data.repository.RewardQueueGateway
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.workspace.EntryTile
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Immutable
data class RewardQueueShortcut(val channelId: String, val channelLogin: String, val onOpen: () -> Unit)

@Composable
fun rememberRewardQueueCount(channelId: String, channelLogin: String): Int? {
    val gateway: RewardQueueGateway = koinInject()
    LaunchedEffect(gateway, channelId) {
        if (channelId.isNotEmpty() && channelLogin.isNotEmpty()) gateway.overview(channelId, channelLogin)
    }
    val counts by gateway.pendingCounts.collectAsState()
    return counts[channelId]
}

@Composable
fun RewardQueueEntryTile(shortcut: RewardQueueShortcut, modifier: Modifier = Modifier) {
    val count = rememberRewardQueueCount(shortcut.channelId, shortcut.channelLogin)
    EntryTile(
        icon = Lucide.Gift,
        title = stringResource(Res.string.reward_queue_title),
        subtitle = if (count != null && count > 0) {
            pluralStringResource(Res.plurals.reward_queue_requests, count, count)
        } else {
            stringResource(Res.string.mod_panel_reward_queue_none)
        },
        count = count,
        onClick = shortcut.onOpen,
        modifier = modifier.fillMaxWidth(),
        accent = MaterialTheme.colorScheme.tertiary
    )
}
