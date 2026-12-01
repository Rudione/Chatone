package io.rudione.chatone.presentation.rewardqueue

import androidx.compose.material3.IconButton
import io.rudione.chatone.icons.lucide.Settings
import chatone.composeapp.generated.resources.reward_editor_open
import io.rudione.chatone.presentation.rewardqueue.editor.RewardEditorDialog
import io.rudione.chatone.domain.model.ChannelRef
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.reward_queue_newest
import chatone.composeapp.generated.resources.reward_queue_oldest
import chatone.composeapp.generated.resources.reward_queue_requests
import chatone.composeapp.generated.resources.reward_queue_search
import chatone.composeapp.generated.resources.reward_queue_text_only
import chatone.composeapp.generated.resources.reward_queue_title
import chatone.composeapp.generated.resources.reward_queue_user_filter
import io.rudione.chatone.domain.rewards.QueueOrder
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Search
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.ConfirmGateHost
import io.rudione.chatone.presentation.components.rememberConfirmGate
import io.rudione.chatone.presentation.components.SystemBackHandler
import io.rudione.chatone.presentation.components.rememberScopedViewModelStoreOwner
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.presentation.components.workspace.QuickChip
import io.rudione.chatone.presentation.components.workspace.WorkspaceHeader
import io.rudione.chatone.presentation.components.workspace.WorkspaceToast
import io.rudione.chatone.presentation.components.workspace.WorkspaceToastHost
import io.rudione.chatone.presentation.text.resolve
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val TwoPaneMinWidth = 760.dp
private val RewardPaneWidth = 320.dp

@Composable
fun RewardQueueScreen(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = rememberScopedViewModelStoreOwner()
    val viewModel: RewardQueueViewModel = koinViewModel(viewModelStoreOwner = session, key = "rewards:$channelId") {
        parametersOf(channelId, channelLogin)
    }
    val state by viewModel.state.collectAsState()
    var toast by remember { mutableStateOf<WorkspaceToast?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    val platformChannel = remember(channelLogin) { ChannelRef.fromKey(channelLogin)?.takeUnless { ChannelRef.isTwitchKey(channelLogin) } }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is RewardQueueEffect.Toast -> toast = WorkspaceToast(effect.message.resolve(), effect.tone)
            }
        }
    }
    val send: (RewardQueueEvent) -> Unit = viewModel::sendEvent
    val confirmGate = rememberConfirmGate()
    ConfirmGateHost(confirmGate)
    SystemBackHandler(onBack = { if (state.selected.isNotEmpty()) send(RewardQueueEvent.ClearSelection) else onClose() })

    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val twoPane = maxWidth >= TwoPaneMinWidth
        HeaderGlow(pulseKey = state.fresh.size, modifier = Modifier.fillMaxWidth().height(180.dp))
        Column(Modifier.fillMaxSize()) {
            val total = state.overview?.totalPending ?: 0
            WorkspaceHeader(
                title = stringResource(Res.string.reward_queue_title),
                subtitle = "#${platformChannel?.slug ?: state.channelLogin} · " + pluralStringResource(Res.plurals.reward_queue_requests, total, total),
                liveKey = state.fresh.size,
                onClose = onClose,
                actions = {
                    if (platformChannel != null) {
                        val label = stringResource(Res.string.reward_editor_open)
                        IconButton(onClick = { editorOpen = true }) {
                            Icon(Lucide.Settings, contentDescription = label, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            ) {
                FilterBar(state, send)
            }
            if (twoPane) {
                Row(Modifier.fillMaxSize()) {
                    RewardPane(state, send, Modifier.width(RewardPaneWidth).fillMaxHeight())
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = 4.dp, end = 12.dp, bottom = 12.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        RedemptionList(state, send, confirmGate::ask, Modifier.fillMaxSize())
                    }
                }
            } else {
                RewardChips(state, send, Modifier.fillMaxWidth())
                RedemptionList(state, send, confirmGate::ask, Modifier.fillMaxSize())
            }
        }
        WorkspaceToastHost(toast = toast, onShown = { toast = null }, modifier = Modifier.align(Alignment.BottomCenter))
    }
    if (editorOpen) {
        RewardEditorDialog(
            channelId = channelId,
            onChanged = { send(RewardQueueEvent.Refresh) },
            onDismiss = { editorOpen = false }
        )
    }
}

@Composable
private fun FilterBar(state: RewardQueueState, send: (RewardQueueEvent) -> Unit) {
    val filter = state.filter
    Column(Modifier.fillMaxWidth().padding(end = 6.dp, bottom = 6.dp)) {
        ChatoneTextField(
            value = filter.query,
            onValueChange = { send(RewardQueueEvent.Search(it)) },
            placeholder = stringResource(Res.string.reward_queue_search),
            modifier = Modifier.fillMaxWidth(),
            leading = { Icon(Lucide.Search, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickChip(stringResource(Res.string.reward_queue_text_only), selected = filter.withTextOnly) { send(RewardQueueEvent.ToggleTextOnly) }
            QuickChip(
                stringResource(if (filter.order == QueueOrder.OLDEST) Res.string.reward_queue_oldest else Res.string.reward_queue_newest),
                selected = false
            ) { send(RewardQueueEvent.ToggleOrder) }
            val userName = filter.userId?.let { id -> state.items.firstOrNull { it.user.id == id }?.user?.label }
            AnimatedVisibility(
                visible = userName != null,
                enter = fadeIn(tween(160)) + expandHorizontally(tween(200)),
                exit = fadeOut(tween(120)) + shrinkHorizontally(tween(180))
            ) {
                QuickChip(stringResource(Res.string.reward_queue_user_filter, userName.orEmpty()), selected = true, trailingIcon = Lucide.X) {
                    send(RewardQueueEvent.FilterUser(null))
                }
            }
        }
    }
}
