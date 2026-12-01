package io.rudione.chatone.presentation.rewardqueue

import chatone.composeapp.generated.resources.reward_queue_empty_hint_platform
import io.rudione.chatone.domain.model.ChannelRef
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.channel_page_ago
import chatone.composeapp.generated.resources.retry
import chatone.composeapp.generated.resources.reward_queue_complete
import chatone.composeapp.generated.resources.reward_queue_empty
import chatone.composeapp.generated.resources.reward_queue_empty_filtered
import chatone.composeapp.generated.resources.reward_queue_empty_hint
import chatone.composeapp.generated.resources.reward_queue_error_load
import chatone.composeapp.generated.resources.reward_queue_reject
import chatone.composeapp.generated.resources.reward_queue_reject_hint
import io.rudione.chatone.domain.model.ChatNoticeUser
import io.rudione.chatone.domain.rewards.QueueRedemption
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.chat.ChatNickname
import io.rudione.chatone.presentation.chat.relativeAge
import io.rudione.chatone.presentation.components.ConfirmRequest
import io.rudione.chatone.presentation.components.HoverTooltipBox
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.components.workspace.FactPill
import io.rudione.chatone.presentation.components.workspace.SelectableCard
import io.rudione.chatone.presentation.components.workspace.SkeletonRows
import io.rudione.chatone.presentation.components.workspace.WorkspaceSuccess
import org.jetbrains.compose.resources.stringResource

private enum class QueueMode { LOADING, ERROR, EMPTY, LIST }

@Composable
internal fun RedemptionList(
    state: RewardQueueState,
    onEvent: (RewardQueueEvent) -> Unit,
    confirm: (ConfirmRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = state.visible
    val mode = when {
        visible.isNotEmpty() -> QueueMode.LIST
        state.loading -> QueueMode.LOADING
        state.failed -> QueueMode.ERROR
        else -> QueueMode.EMPTY
    }
    val selecting = state.selected.isNotEmpty()
    Column(modifier) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "rewardQueueMode",
            modifier = Modifier.weight(1f)
        ) { current ->
            when (current) {
                QueueMode.LOADING -> SkeletonRows(leadingShape = RoundedCornerShape(10.dp))
                QueueMode.ERROR -> EmptyState(
                    icon = Lucide.Gift,
                    title = stringResource(Res.string.reward_queue_error_load),
                    action = stringResource(Res.string.retry) to { onEvent(RewardQueueEvent.Refresh) }
                )
                QueueMode.EMPTY -> EmptyState(
                    icon = Lucide.Gift,
                    title = stringResource(if (state.filter.narrowed) Res.string.reward_queue_empty_filtered else Res.string.reward_queue_empty),
                    hint = when {
                        state.filter.narrowed -> null
                        ChannelRef.isTwitchKey(state.channelId) -> stringResource(Res.string.reward_queue_empty_hint)
                        else -> stringResource(Res.string.reward_queue_empty_hint_platform)
                    }
                )
                QueueMode.LIST -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visible, key = { it.id }, contentType = { "redemption" }) { redemption ->
                        SelectableCard(
                            selected = redemption.id in state.selected,
                            fresh = redemption.id in state.fresh,
                            onClick = { onEvent(RewardQueueEvent.ToggleSelect(redemption.id)) },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(240),
                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                                fadeOutSpec = tween(200)
                            )
                        ) {
                            RedemptionRow(
                                redemption = redemption,
                                selected = redemption.id in state.selected,
                                selecting = selecting,
                                showReward = state.filter.rewardId == null,
                                busy = redemption.id in state.resolving,
                                onEvent = onEvent
                            )
                        }
                    }
                    if (state.hasMore) {
                        item(key = "more", contentType = "more") {
                            LaunchedEffect(state.items.size) { onEvent(RewardQueueEvent.LoadMore) }
                            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
        QueueFooter(state, onEvent, confirm)
    }
}

@Composable
private fun RedemptionRow(
    redemption: QueueRedemption,
    selected: Boolean,
    selecting: Boolean,
    showReward: Boolean,
    busy: Boolean,
    onEvent: (RewardQueueEvent) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val user = redemption.user
    val nick = remember(user) { ChatNoticeUser(user.id, user.login, user.displayName.ifBlank { user.login }, user.color) }
    Row(verticalAlignment = Alignment.Top) {
        AnimatedVisibility(
            visible = selecting,
            enter = expandHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(160)),
            exit = shrinkHorizontally(tween(180)) + fadeOut(tween(120))
        ) {
            Row {
                SelectionMark(selected)
                Spacer(Modifier.width(10.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChatNickname(
                    user = nick,
                    fontSizeSp = 14f,
                    showBadges = true,
                    onClick = { onEvent(RewardQueueEvent.FilterUser(user.id)) },
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    stringResource(Res.string.channel_page_ago, relativeAge(redemption.redeemedAtMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (showReward && redemption.rewardTitle.isNotBlank()) {
                FactPill(redemption.rewardTitle, scheme.tertiary, Lucide.Gift)
            }
            redemption.input?.let { input ->
                Row(Modifier.fillMaxWidth()) {
                    Box(Modifier.width(3.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(scheme.outlineVariant))
                    Spacer(Modifier.width(8.dp))
                    Text(input, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        AnimatedContent(targetState = busy, transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(120)) }, label = "redemptionBusy") { working ->
            if (working) {
                Box(Modifier.size(66.dp, 30.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RoundAction(Lucide.Check, stringResource(Res.string.reward_queue_complete), WorkspaceSuccess) {
                        onEvent(RewardQueueEvent.Resolve(redemption.id, QueueResolution.COMPLETE))
                    }
                    val hint = stringResource(Res.string.reward_queue_reject_hint)
                    HoverTooltipBox(tooltip = { Text(hint, style = MaterialTheme.typography.labelSmall) }) {
                        RoundAction(Lucide.X, stringResource(Res.string.reward_queue_reject), scheme.error) {
                            onEvent(RewardQueueEvent.Resolve(redemption.id, QueueResolution.REJECT))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionMark(selected: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val fill = animateColorAsState(if (selected) primary else MaterialTheme.colorScheme.surfaceContainerHighest, tween(160), label = "selectionMark")
    Box(
        Modifier.padding(top = 1.dp).size(20.dp).clip(RoundedCornerShape(6.dp)).drawBehind { drawRect(fill.value) },
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
            exit = scaleOut(tween(120)) + fadeOut(tween(100))
        ) {
            Icon(Lucide.Check, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, Modifier.size(15.dp), tint = tint)
    }
}
