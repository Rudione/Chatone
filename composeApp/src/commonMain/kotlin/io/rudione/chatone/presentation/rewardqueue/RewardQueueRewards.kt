package io.rudione.chatone.presentation.rewardqueue

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.reward_queue_all
import chatone.composeapp.generated.resources.reward_queue_paused
import chatone.composeapp.generated.resources.reward_queue_requests
import io.rudione.chatone.domain.rewards.QueueReward
import io.rudione.chatone.icons.lucide.Coins
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Pause
import io.rudione.chatone.presentation.components.workspace.CountBadge
import io.rudione.chatone.presentation.components.workspace.SelectableCard
import io.rudione.chatone.presentation.components.workspace.WorkspaceAvatar
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val RewardShape = RoundedCornerShape(11.dp)

@Composable
internal fun RewardPane(state: RewardQueueState, onEvent: (RewardQueueEvent) -> Unit, modifier: Modifier = Modifier) {
    val total = state.overview?.totalPending ?: 0
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "all", contentType = "reward") {
            SelectableCard(selected = state.filter.rewardId == null, fresh = false, onClick = { onEvent(RewardQueueEvent.SelectReward(null)) }) {
                RewardRow(
                    title = stringResource(Res.string.reward_queue_all),
                    subtitle = pluralStringResource(Res.plurals.reward_queue_requests, total, total),
                    imageUrl = null,
                    tint = MaterialTheme.colorScheme.primary,
                    count = total,
                    paused = false
                )
            }
        }
        items(state.rewardsWithRequests, key = { it.id }, contentType = { "reward" }) { reward ->
            SelectableCard(
                selected = state.filter.rewardId == reward.id,
                fresh = false,
                onClick = { onEvent(RewardQueueEvent.SelectReward(reward.id)) },
                modifier = Modifier.animateItem().alpha(if (reward.pending > 0 || state.filter.rewardId == reward.id) 1f else 0.6f)
            ) {
                RewardRow(
                    title = reward.title,
                    subtitle = pluralStringResource(Res.plurals.reward_queue_requests, reward.pending, reward.pending),
                    imageUrl = reward.imageUrl,
                    tint = reward.tint(),
                    count = reward.pending,
                    paused = reward.paused
                )
            }
        }
    }
}

@Composable
private fun RewardRow(title: String, subtitle: String, imageUrl: String?, tint: Color, count: Int, paused: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (imageUrl == null) {
            WorkspaceAvatar(null, title, 38.dp, tint, shape = RewardShape, fill = tint.copy(alpha = 0.22f))
        } else {
            WorkspaceAvatar(imageUrl, title, 38.dp, tint, shape = RewardShape, fill = tint)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (paused) {
                    Icon(Lucide.Pause, null, Modifier.height(11.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Text(stringResource(Res.string.reward_queue_paused), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                } else {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        CountBadge(count = count, tint = tint)
    }
}

@Composable
internal fun RewardChips(state: RewardQueueState, onEvent: (RewardQueueEvent) -> Unit, modifier: Modifier = Modifier) {
    val total = state.overview?.totalPending ?: 0
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "all") {
            RewardChip(stringResource(Res.string.reward_queue_all), total, MaterialTheme.colorScheme.primary, state.filter.rewardId == null) {
                onEvent(RewardQueueEvent.SelectReward(null))
            }
        }
        items(state.rewardsWithRequests.filter { it.pending > 0 || it.id == state.filter.rewardId }, key = { it.id }) { reward ->
            RewardChip(reward.title, reward.pending, reward.tint(), state.filter.rewardId == reward.id, Modifier.animateItem()) {
                onEvent(RewardQueueEvent.SelectReward(reward.id))
            }
        }
    }
}

@Composable
private fun RewardChip(title: String, count: Int, tint: Color, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fill = animateColorAsState(
        if (selected) tint.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        tween(180),
        label = "rewardChipFill"
    )
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .drawBehind { drawRect(fill.value) }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Lucide.Coins, null, Modifier.height(13.dp), tint = tint)
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        CountBadge(count = count, tint = tint)
    }
}

@Composable
private fun QueueReward.tint(): Color = backgroundColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
