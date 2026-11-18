package io.rudione.chatone.presentation.rewardqueue

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.reward_queue_clear_selection
import chatone.composeapp.generated.resources.reward_queue_complete
import chatone.composeapp.generated.resources.reward_queue_complete_all
import chatone.composeapp.generated.resources.reward_queue_confirm_complete
import chatone.composeapp.generated.resources.reward_queue_confirm_complete_text
import chatone.composeapp.generated.resources.reward_queue_confirm_reject
import chatone.composeapp.generated.resources.reward_queue_confirm_reject_text
import chatone.composeapp.generated.resources.reward_queue_reject
import chatone.composeapp.generated.resources.reward_queue_reject_all
import chatone.composeapp.generated.resources.reward_queue_select_all
import chatone.composeapp.generated.resources.reward_queue_selected
import io.rudione.chatone.domain.rewards.QueueResolution
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneButton
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.ConfirmRequest
import io.rudione.chatone.presentation.components.workspace.QuickChip
import io.rudione.chatone.presentation.components.workspace.ToolChip
import io.rudione.chatone.presentation.components.workspace.WorkspaceSuccess
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val FooterWrapWidth = 560.dp

private class BulkAsk(
    val completeTitle: String,
    val rejectTitle: String,
    val completeText: String,
    val rejectText: String,
    val completeLabel: String,
    val rejectLabel: String
) {
    fun request(resolution: QueueResolution, action: () -> Unit): ConfirmRequest = when (resolution) {
        QueueResolution.COMPLETE -> ConfirmRequest(completeTitle, completeText, completeLabel, destructive = false, action = action)
        QueueResolution.REJECT -> ConfirmRequest(rejectTitle, rejectText, rejectLabel, destructive = true, action = action)
    }
}

@Composable
private fun rememberBulkAsk(count: Int): BulkAsk = BulkAsk(
    completeTitle = pluralStringResource(Res.plurals.reward_queue_confirm_complete, count, count),
    rejectTitle = pluralStringResource(Res.plurals.reward_queue_confirm_reject, count, count),
    completeText = stringResource(Res.string.reward_queue_confirm_complete_text),
    rejectText = stringResource(Res.string.reward_queue_confirm_reject_text),
    completeLabel = stringResource(Res.string.reward_queue_complete),
    rejectLabel = stringResource(Res.string.reward_queue_reject)
)

private fun RewardQueueState.allCount(): Int {
    val visibleCount = visible.size
    if (filter.narrowed) return visibleCount
    val known = selectedReward?.pending ?: overview?.totalPending ?: 0
    return maxOf(known, visibleCount)
}

@Composable
internal fun QueueFooter(state: RewardQueueState, onEvent: (RewardQueueEvent) -> Unit, confirm: (ConfirmRequest) -> Unit) {
    AnimatedContent(
        targetState = state.selected.isNotEmpty(),
        transitionSpec = {
            (slideInVertically(tween(240)) { it / 2 } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(160)))
        },
        label = "rewardQueueFooter"
    ) { bulk ->
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (bulk) {
                BulkFooter(state, onEvent, confirm, narrow = maxWidth < FooterWrapWidth)
            } else {
                IdleFooter(state, onEvent, confirm)
            }
        }
    }
}

@Composable
private fun BulkFooter(
    state: RewardQueueState,
    onEvent: (RewardQueueEvent) -> Unit,
    confirm: (ConfirmRequest) -> Unit,
    narrow: Boolean
) {
    val count = state.selected.size
    val ask = rememberBulkAsk(count)
    fun resolve(resolution: QueueResolution) {
        val action = { onEvent(RewardQueueEvent.ResolveSelected(resolution)) }
        if (count > 1) confirm(ask.request(resolution, action)) else action()
    }
    val summary: @Composable RowScope.() -> Unit = {
        Text(
            stringResource(Res.string.reward_queue_selected, count),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        QuickChip(stringResource(Res.string.reward_queue_select_all), selected = false) { onEvent(RewardQueueEvent.SelectAllVisible) }
        QuickChip(stringResource(Res.string.reward_queue_clear_selection), selected = false) { onEvent(RewardQueueEvent.ClearSelection) }
    }
    val actions: @Composable RowScope.() -> Unit = {
        ChatoneButton(
            stringResource(Res.string.reward_queue_complete),
            { resolve(QueueResolution.COMPLETE) },
            enabled = !state.bulkBusy,
            icon = Lucide.Check
        )
        ChatoneButton(
            stringResource(Res.string.reward_queue_reject),
            { resolve(QueueResolution.REJECT) },
            tone = ChatoneButtonTone.Danger,
            enabled = !state.bulkBusy,
            icon = Lucide.X
        )
    }
    if (narrow) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), content = summary)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), content = actions)
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            summary()
            actions()
        }
    }
}

@Composable
private fun IdleFooter(state: RewardQueueState, onEvent: (RewardQueueEvent) -> Unit, confirm: (ConfirmRequest) -> Unit) {
    val ask = rememberBulkAsk(state.allCount())
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
    ) {
        if (state.visible.isEmpty()) return@Row
        ToolChip(
            label = stringResource(Res.string.reward_queue_complete_all),
            tint = WorkspaceSuccess,
            icon = Lucide.Check,
            pending = state.bulkBusy,
            onClick = { confirm(ask.request(QueueResolution.COMPLETE) { onEvent(RewardQueueEvent.ResolveAll(QueueResolution.COMPLETE)) }) }
        )
        ToolChip(
            label = stringResource(Res.string.reward_queue_reject_all),
            tint = MaterialTheme.colorScheme.error,
            icon = Lucide.X,
            pending = state.bulkBusy,
            onClick = { confirm(ask.request(QueueResolution.REJECT) { onEvent(RewardQueueEvent.ResolveAll(QueueResolution.REJECT)) }) }
        )
    }
}
