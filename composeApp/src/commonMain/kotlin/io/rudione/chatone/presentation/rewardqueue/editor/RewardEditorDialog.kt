package io.rudione.chatone.presentation.rewardqueue.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.cancel
import chatone.composeapp.generated.resources.close
import chatone.composeapp.generated.resources.delete
import chatone.composeapp.generated.resources.reward_editor_delete_confirm
import chatone.composeapp.generated.resources.reward_editor_note
import chatone.composeapp.generated.resources.reward_editor_title
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.platform.PlatformMark
import io.rudione.chatone.presentation.components.platform.platformName
import io.rudione.chatone.presentation.components.workspace.WorkspaceToast
import io.rudione.chatone.presentation.components.workspace.WorkspaceToastHost
import io.rudione.chatone.presentation.text.resolve
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RewardEditorDialog(channelId: String, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val viewModel: RewardEditorViewModel =
        koinViewModel(key = "reward-editor:$channelId") { parametersOf(channelId) }
    val state by viewModel.state.collectAsState()
    var toast by remember { mutableStateOf<WorkspaceToast?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is RewardEditorEffect.Toast -> toast =
                    WorkspaceToast(effect.message.resolve(), effect.tone)

                RewardEditorEffect.Changed -> onChanged()
            }
        }
    }
    val platform = ChannelRef.platformOfKey(channelId)
    val send: (RewardEditorEvent) -> Unit = viewModel::sendEvent

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.padding(16.dp).widthIn(max = 480.dp).fillMaxWidth()
                .heightIn(max = 640.dp)
        ) {
            Box {
                Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlatformMark(platform, size = 18.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(Res.string.reward_editor_title),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Lucide.X,
                                contentDescription = stringResource(Res.string.close),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        stringResource(Res.string.reward_editor_note, platformName(platform)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp, bottom = 12.dp)
                    )
                    AnimatedContent(
                        targetState = state.form != null,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "rewardEditorMode"
                    ) { editing ->
                        Column(
                            Modifier.padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val form = state.form
                            if (editing && form != null) {
                                RewardFormPane(
                                    form = form,
                                    showErrors = state.showErrors,
                                    saving = state.saving,
                                    send = send
                                )
                            } else {
                                RewardListPane(state = state, send = send)
                            }
                        }
                    }
                }
                WorkspaceToastHost(
                    toast = toast,
                    onShown = { toast = null },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    state.confirmDelete?.let { reward ->
        AlertDialog(
            onDismissRequest = { send(RewardEditorEvent.DismissDelete) },
            title = { Text(stringResource(Res.string.reward_editor_delete_confirm, reward.title)) },
            confirmButton = {
                TextButton(
                    onClick = { send(RewardEditorEvent.ConfirmDelete) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(Res.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { send(RewardEditorEvent.DismissDelete) }) {
                    Text(
                        stringResource(Res.string.cancel)
                    )
                }
            }
        )
    }
}
