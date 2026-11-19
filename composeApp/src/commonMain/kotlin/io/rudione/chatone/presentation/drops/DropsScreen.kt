package io.rudione.chatone.presentation.drops

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_available
import chatone.composeapp.generated.resources.drops_empty_hint
import chatone.composeapp.generated.resources.drops_empty_title
import chatone.composeapp.generated.resources.drops_load_failed
import chatone.composeapp.generated.resources.drops_progress_hint
import chatone.composeapp.generated.resources.drops_progress_unknown
import chatone.composeapp.generated.resources.drops_title
import chatone.composeapp.generated.resources.retry
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Timer
import io.rudione.chatone.presentation.chat.drops.DropAmber
import io.rudione.chatone.presentation.chat.drops.DropGold
import io.rudione.chatone.presentation.chat.drops.DropMint
import io.rudione.chatone.presentation.chat.drops.DropTeal
import io.rudione.chatone.presentation.components.SystemBackHandler
import io.rudione.chatone.presentation.components.rememberScopedViewModelStoreOwner
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.presentation.components.workspace.SkeletonRows
import io.rudione.chatone.presentation.components.workspace.WorkspaceHeader
import io.rudione.chatone.presentation.components.workspace.WorkspaceToast
import io.rudione.chatone.presentation.components.workspace.WorkspaceToastHost
import io.rudione.chatone.presentation.text.resolve
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val DropsAccents = listOf(DropGold, DropTeal, DropMint, DropAmber)

@Composable
fun DropsScreen(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = rememberScopedViewModelStoreOwner()
    val viewModel: DropsViewModel = koinViewModel(viewModelStoreOwner = session, key = "drops:$channelId") {
        parametersOf(channelId, channelLogin)
    }
    val state by viewModel.state.collectAsState()
    var toast by remember { mutableStateOf<WorkspaceToast?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is DropsEffect.Toast -> toast = WorkspaceToast(effect.message.resolve(), effect.tone)
            }
        }
    }
    SystemBackHandler(onBack = onClose)
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        HeaderGlow(pulseKey = state.liveSeq, accents = DropsAccents, modifier = Modifier.fillMaxWidth().height(180.dp))
        Column(Modifier.fillMaxSize()) {
            val left = state.rewardsLeft
            WorkspaceHeader(
                title = stringResource(Res.string.drops_title),
                subtitle = "#${state.channelLogin} · " + pluralStringResource(Res.plurals.drops_available, left, left),
                liveKey = state.liveSeq,
                onClose = onClose
            ) {
                ProgressHint(state.progressKnown || state.campaigns.isEmpty())
            }
            DropsBody(state, viewModel::sendEvent)
        }
        WorkspaceToastHost(toast = toast, onShown = { toast = null }, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ProgressHint(known: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(end = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Lucide.Timer, null, Modifier.size(14.dp), tint = if (known) DropMint else DropAmber)
        Text(
            stringResource(if (known) Res.string.drops_progress_hint else Res.string.drops_progress_unknown),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DropsBody(state: DropsState, send: (DropsEvent) -> Unit) {
    when {
        state.loading -> SkeletonRows(count = 4, modifier = Modifier.padding(12.dp))
        state.isEmpty -> EmptyState(
            icon = Lucide.Gift,
            title = stringResource(if (state.failed) Res.string.drops_load_failed else Res.string.drops_empty_title),
            hint = if (state.failed) null else stringResource(Res.string.drops_empty_hint),
            action = if (state.failed) stringResource(Res.string.retry) to { send(DropsEvent.Refresh) } else null
        )
        else -> DropsContent(state, send)
    }
}
