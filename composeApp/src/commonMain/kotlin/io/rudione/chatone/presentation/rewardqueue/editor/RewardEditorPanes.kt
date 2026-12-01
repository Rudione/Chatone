package io.rudione.chatone.presentation.rewardqueue.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.cancel
import chatone.composeapp.generated.resources.delete
import chatone.composeapp.generated.resources.edit
import chatone.composeapp.generated.resources.retry
import chatone.composeapp.generated.resources.reward_editor_cost_value
import chatone.composeapp.generated.resources.reward_editor_empty
import chatone.composeapp.generated.resources.reward_editor_enabled
import chatone.composeapp.generated.resources.reward_editor_error_cost
import chatone.composeapp.generated.resources.reward_editor_error_title
import chatone.composeapp.generated.resources.reward_editor_external
import chatone.composeapp.generated.resources.reward_editor_field_cost
import chatone.composeapp.generated.resources.reward_editor_field_description
import chatone.composeapp.generated.resources.reward_editor_field_title
import chatone.composeapp.generated.resources.reward_editor_input_required
import chatone.composeapp.generated.resources.reward_editor_load_failed
import chatone.composeapp.generated.resources.reward_editor_new
import chatone.composeapp.generated.resources.reward_editor_paused
import chatone.composeapp.generated.resources.reward_editor_skip_queue
import chatone.composeapp.generated.resources.save
import io.rudione.chatone.domain.platform.rewards.ChannelReward
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Pause
import io.rudione.chatone.icons.lucide.Play
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.icons.lucide.Trash2
import io.rudione.chatone.presentation.components.ChatoneSwitch
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.expressive.PillButton
import io.rudione.chatone.presentation.components.expressive.PillTone
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.components.workspace.SkeletonRows
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RewardListPane(state: RewardEditorState, send: (RewardEditorEvent) -> Unit) {
    PillButton(
        text = stringResource(Res.string.reward_editor_new),
        onClick = { send(RewardEditorEvent.New) },
        icon = Lucide.Plus,
        tone = PillTone.Tonal,
        enabled = !state.loading && !state.failed,
        height = 44.dp,
        modifier = Modifier.fillMaxWidth()
    )
    Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 440.dp)) {
        when {
            state.loading -> SkeletonRows(count = 3, leadingShape = RoundedCornerShape(10.dp))
            state.failed -> EmptyState(
                icon = Lucide.Gift,
                title = stringResource(Res.string.reward_editor_load_failed),
                action = stringResource(Res.string.retry) to { send(RewardEditorEvent.Reload) }
            )
            state.rewards.isEmpty() -> EmptyState(icon = Lucide.Gift, title = stringResource(Res.string.reward_editor_empty))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.rewards, key = { it.id }) { reward ->
                    RewardRow(reward = reward, busy = reward.id in state.busy, send = send)
                }
            }
        }
    }
}

@Composable
private fun RewardRow(reward: ChannelReward, busy: Boolean, send: (RewardEditorEvent) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh)
            .clickable(enabled = reward.manageable && !busy, onClickLabel = stringResource(Res.string.edit)) { send(RewardEditorEvent.Edit(reward.id)) }
            .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp)
            .alpha(if (reward.manageable) 1f else 0.7f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(12.dp).clip(CircleShape)
                .background(reward.backgroundColor?.let { Color(it) } ?: scheme.tertiary)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                reward.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (reward.manageable) stringResource(Res.string.reward_editor_cost_value, reward.cost.toString())
                else stringResource(Res.string.reward_editor_external),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }
        if (reward.manageable) {
            Spacer(Modifier.width(6.dp))
            ChatoneSwitch(
                checked = reward.enabled,
                onCheckedChange = { send(RewardEditorEvent.SetEnabled(reward.id, it)) },
                enabled = !busy
            )
            IconButton(onClick = { send(RewardEditorEvent.SetPaused(reward.id, !reward.paused)) }, enabled = !busy, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (reward.paused) Lucide.Play else Lucide.Pause,
                    contentDescription = stringResource(Res.string.reward_editor_paused),
                    modifier = Modifier.size(16.dp),
                    tint = if (reward.paused) scheme.primary else scheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { send(RewardEditorEvent.AskDelete(reward.id)) }, enabled = !busy, modifier = Modifier.size(36.dp)) {
                Icon(Lucide.Trash2, contentDescription = stringResource(Res.string.delete), modifier = Modifier.size(16.dp), tint = scheme.error)
            }
        }
    }
}

@Composable
internal fun RewardFormPane(form: RewardForm, showErrors: Boolean, saving: Boolean, send: (RewardEditorEvent) -> Unit) {
    val errors = if (showErrors) form.errors else emptySet()
    val change: (RewardForm) -> Unit = { send(RewardEditorEvent.ChangeForm(it)) }
    ChatoneTextField(
        value = form.title,
        onValueChange = { change(form.copy(title = it)) },
        label = stringResource(Res.string.reward_editor_field_title),
        hint = if (RewardFormError.TITLE in errors) stringResource(Res.string.reward_editor_error_title) else "${form.title.length}/${RewardForm.MAX_TITLE}",
        isError = RewardFormError.TITLE in errors,
        modifier = Modifier.fillMaxWidth()
    )
    ChatoneTextField(
        value = form.cost,
        onValueChange = { change(form.copy(cost = it)) },
        label = stringResource(Res.string.reward_editor_field_cost),
        hint = if (RewardFormError.COST in errors) stringResource(Res.string.reward_editor_error_cost) else null,
        isError = RewardFormError.COST in errors,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
    ChatoneTextField(
        value = form.description,
        onValueChange = { change(form.copy(description = it)) },
        label = stringResource(Res.string.reward_editor_field_description),
        hint = "${form.description.length}/${RewardForm.MAX_DESCRIPTION}",
        singleLine = false,
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
    SwitchLine(stringResource(Res.string.reward_editor_input_required), form.inputRequired) { change(form.copy(inputRequired = it)) }
    SwitchLine(stringResource(Res.string.reward_editor_skip_queue), form.skipQueue) { change(form.copy(skipQueue = it)) }
    SwitchLine(stringResource(Res.string.reward_editor_enabled), form.enabled) { change(form.copy(enabled = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        PillButton(
            text = stringResource(Res.string.cancel),
            onClick = { send(RewardEditorEvent.CancelForm) },
            tone = PillTone.Ghost,
            height = 44.dp,
            modifier = Modifier.weight(1f)
        )
        PillButton(
            text = stringResource(Res.string.save),
            onClick = { send(RewardEditorEvent.Save) },
            loading = saving,
            height = 44.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        ChatoneSwitch(checked = checked, onCheckedChange = onChange)
    }
}
