package io.rudione.chatone.presentation.broadcast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.components.SystemBackHandler
import io.rudione.chatone.presentation.components.rememberScopedViewModelStoreOwner
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.presentation.components.workspace.WorkspaceToast
import io.rudione.chatone.presentation.components.workspace.WorkspaceToastHost
import io.rudione.chatone.presentation.components.workspace.panelEntrance
import io.rudione.chatone.presentation.text.resolve
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val TwoColumnMinWidth = 720.dp
private val SaveBarRoom = 96.dp

@Composable
fun StreamDashboardScreen(
    channelId: String,
    channelLogin: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = rememberScopedViewModelStoreOwner()
    val viewModel: StreamDashboardViewModel = koinViewModel(viewModelStoreOwner = session, key = "dashboard:$channelId") {
        parametersOf(channelId, channelLogin)
    }
    val state by viewModel.state.collectAsState()
    var toast by remember { mutableStateOf<WorkspaceToast?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is StreamDashboardEffect.Toast -> toast = WorkspaceToast(effect.message.resolve(), effect.tone)
            }
        }
    }
    val send: (StreamDashboardEvent) -> Unit = viewModel::sendEvent
    SystemBackHandler(onBack = onClose)
    StreamDashboardLayout(
        state = state,
        send = send,
        toast = toast,
        onToastShown = { toast = null },
        onClose = onClose,
        modifier = modifier
    )
}

@Composable
internal fun StreamDashboardLayout(
    state: StreamDashboardState,
    send: (StreamDashboardEvent) -> Unit,
    toast: WorkspaceToast?,
    onToastShown: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                val save = event.type == KeyEventType.KeyDown && event.key == Key.S && (event.isCtrlPressed || event.isMetaPressed)
                if (save) send(StreamDashboardEvent.Save)
                save
            }
    ) {
        val twoColumns = maxWidth >= TwoColumnMinWidth
        HeaderGlow(pulseKey = state.savedPulse, modifier = Modifier.fillMaxWidth().height(200.dp))
        Column(Modifier.fillMaxSize()) {
            DashboardHeader(channelLogin = state.channelLogin, live = state.live, onClose = onClose)
            when (state.phase) {
                DashboardPhase.LOADING -> DashboardSkeleton(twoColumns)
                DashboardPhase.DENIED -> DashboardDenied(state.denial)
                DashboardPhase.FAILED -> DashboardFailed(onRetry = { send(StreamDashboardEvent.Retry) })
                DashboardPhase.READY -> DashboardContent(state, send, twoColumns, Modifier.weight(1f))
            }
        }
        DashboardSaveBar(
            changes = state.patch.size,
            canSave = state.canSave,
            saving = state.saving,
            onReset = { send(StreamDashboardEvent.Reset) },
            onSave = { send(StreamDashboardEvent.Save) },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        val barShown = state.saving || !state.patch.isEmpty
        WorkspaceToastHost(
            toast = toast,
            onShown = onToastShown,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (barShown) SaveBarHeight + 16.dp else 0.dp)
        )
    }
}

@Composable
private fun DashboardContent(
    state: StreamDashboardState,
    send: (StreamDashboardEvent) -> Unit,
    twoColumns: Boolean,
    modifier: Modifier
) {
    val base = state.base ?: return
    val draft = state.draft ?: return
    val padding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = SaveBarRoom)
    val title: @Composable (Int) -> Unit = { index ->
        DashboardTitleCard(draft.title, changed = draft.title != base.title, send = send, modifier = Modifier.panelEntrance(index))
    }
    val category: @Composable (Int) -> Unit = { index ->
        DashboardCategoryCard(state, base, draft, send, Modifier.panelEntrance(index))
    }
    val tags: @Composable (Int) -> Unit = { index ->
        DashboardTagsCard(state, base, draft, send, Modifier.panelEntrance(index))
    }
    val audience: @Composable (Int) -> Unit = { index ->
        DashboardAudienceCard(base, draft, send, Modifier.panelEntrance(index))
    }
    val marker: @Composable (Int) -> Unit = { index ->
        DashboardMarkerCard(state, send, Modifier.panelEntrance(index))
    }
    if (twoColumns) {
        Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(padding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                title(0)
                category(1)
                tags(2)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(padding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                audience(1)
                marker(2)
            }
        }
    } else {
        Column(
            modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            title(0)
            category(1)
            tags(2)
            audience(3)
            marker(4)
        }
    }
}

@Composable
private fun DashboardSkeleton(twoColumns: Boolean) {
    Box(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 4.dp)) {
        if (twoColumns) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DashboardSkeletonColumn(Modifier.weight(1f), cards = 3)
                DashboardSkeletonColumn(Modifier.weight(1f), cards = 2)
            }
        } else {
            DashboardSkeletonColumn(Modifier.fillMaxWidth(), cards = 4)
        }
    }
}
