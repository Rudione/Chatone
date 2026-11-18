package io.rudione.chatone.presentation.unban

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import chatone.composeapp.generated.resources.unban_done_approved
import chatone.composeapp.generated.resources.unban_done_denied
import chatone.composeapp.generated.resources.unban_filter_pending
import chatone.composeapp.generated.resources.unban_filter_resolved
import chatone.composeapp.generated.resources.unban_title
import io.rudione.chatone.domain.unban.UnbanFilter
import io.rudione.chatone.presentation.components.SystemBackHandler
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabSize
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabs
import io.rudione.chatone.presentation.components.rememberScopedViewModelStoreOwner
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.presentation.components.workspace.ToastTone
import io.rudione.chatone.presentation.components.workspace.WorkspaceHeader
import io.rudione.chatone.presentation.components.workspace.WorkspaceToast
import io.rudione.chatone.presentation.components.workspace.WorkspaceToastHost
import io.rudione.chatone.presentation.text.resolve
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
private val TwoPaneMinWidth = 760.dp
private val ListPaneWidth = 360.dp

@Composable
fun UnbanRequestsScreen(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = rememberScopedViewModelStoreOwner()
    val viewModel: UnbanRequestsViewModel = koinViewModel(viewModelStoreOwner = session, key = "unban:$channelId") {
        parametersOf(channelId, channelLogin)
    }
    val state by viewModel.state.collectAsState()
    var toast by remember { mutableStateOf<WorkspaceToast?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            toast = when (effect) {
                is UnbanRequestsEffect.ShowError -> WorkspaceToast(effect.message.resolve(), ToastTone.ERROR)
                is UnbanRequestsEffect.Resolved -> WorkspaceToast(
                    getString(if (effect.approved) Res.string.unban_done_approved else Res.string.unban_done_denied, effect.userName),
                    if (effect.approved) ToastTone.SUCCESS else ToastTone.NEUTRAL
                )
            }
        }
    }
    val send: (UnbanRequestsEvent) -> Unit = viewModel::sendEvent

    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val twoPane = maxWidth >= TwoPaneMinWidth
        SystemBackHandler(onBack = { if (!twoPane && state.detail != null) send(UnbanRequestsEvent.CloseDetail) else onClose() })
        HeaderGlow(pulseKey = state.fresh.size, modifier = Modifier.fillMaxWidth().height(180.dp))
        Column(Modifier.fillMaxSize()) {
            UnbanHeader(state, onClose = onClose, onFilter = { send(UnbanRequestsEvent.SelectFilter(it)) })
            if (twoPane) {
                Row(Modifier.fillMaxSize()) {
                    UnbanRequestList(
                        state = state,
                        onEvent = send,
                        modifier = Modifier.width(ListPaneWidth).fillMaxHeight()
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = 4.dp, end = 12.dp, bottom = 12.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        UnbanDetailPane(state = state, onEvent = send, showBack = false)
                    }
                }
            } else {
                AnimatedContent(
                    targetState = state.detail != null,
                    transitionSpec = {
                        val forward = targetState
                        (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(160)))
                    },
                    label = "unbanPane",
                    modifier = Modifier.fillMaxSize()
                ) { showDetail ->
                    if (showDetail) UnbanDetailPane(state = state, onEvent = send, showBack = true)
                    else UnbanRequestList(state = state, onEvent = send, modifier = Modifier.fillMaxSize())
                }
            }
        }
        WorkspaceToastHost(toast = toast, onShown = { toast = null }, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun UnbanHeader(state: UnbanRequestsState, onClose: () -> Unit, onFilter: (UnbanFilter) -> Unit) {
    WorkspaceHeader(
        title = stringResource(Res.string.unban_title),
        subtitle = "#${state.channelLogin}",
        liveKey = state.fresh.size + state.lingering.size,
        onClose = onClose
    ) {
        ExpressiveTabs(
            tabs = UnbanFilter.entries,
            selected = state.filter,
            onSelect = onFilter,
            label = { filter ->
                when (filter) {
                    UnbanFilter.PENDING -> stringResource(Res.string.unban_filter_pending)
                    UnbanFilter.RESOLVED -> stringResource(Res.string.unban_filter_resolved)
                }
            },
            size = ExpressiveTabSize.Compact,
            badge = { if (it == UnbanFilter.PENDING) state.pendingCount else 0 },
            fill = false
        )
    }
}
