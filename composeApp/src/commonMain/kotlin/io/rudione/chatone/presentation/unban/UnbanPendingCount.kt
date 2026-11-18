package io.rudione.chatone.presentation.unban

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.rudione.chatone.data.repository.UnbanRequestsGateway
import io.rudione.chatone.domain.unban.UnbanFilter
import org.koin.compose.koinInject

@Composable
fun rememberUnbanPendingCount(channelId: String): Int? {
    val gateway: UnbanRequestsGateway = koinInject()
    LaunchedEffect(gateway, channelId) {
        if (channelId.isEmpty()) return@LaunchedEffect
        gateway.watch(channelId)
        gateway.list(channelId, UnbanFilter.PENDING, null)
    }
    val counts by gateway.pendingCounts.collectAsState()
    return counts[channelId]
}
