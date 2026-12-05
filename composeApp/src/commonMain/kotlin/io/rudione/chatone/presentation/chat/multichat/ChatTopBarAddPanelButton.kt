package io.rudione.chatone.presentation.chat.multichat

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.multi_chat_add_panel
import chatone.composeapp.generated.resources.multi_chat_no_channels_to_add
import chatone.composeapp.generated.resources.multi_chat_open
import chatone.composeapp.generated.resources.multi_chat_open_count
import chatone.composeapp.generated.resources.multi_chat_slots_left
import io.rudione.chatone.domain.model.ChatPanel
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.presentation.components.TactileIconButton
import io.rudione.chatone.presentation.components.channel.picker.ChannelPickerDialog
import io.rudione.chatone.presentation.main.MainViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ChatTopBarAddPanelButton(
    currentChannel: String,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 30.dp,
    iconSize: Dp = 16.dp
) {
    val panelManager: ChatPanelManager = koinInject()
    val mainViewModel: MainViewModel = koinViewModel()
    val mainState by mainViewModel.state.collectAsState()
    val panels by panelManager.panels.collectAsState()
    var picking by remember { mutableStateOf(false) }

    val entries = remember(mainState.openChannels, panels, currentChannel) {
        panelPickerEntries(mainState.openChannels, panels, currentChannel)
    }
    val room = ChatPanel.MAX_PANELS - panels.size
    val canOpen = room > 0 && entries.any { !it.taken }

    TactileIconButton(
        onClick = { if (canOpen) picking = true },
        size = buttonSize,
        enabled = canOpen,
        modifier = modifier
    ) { tint ->
        Icon(
            Lucide.Plus,
            contentDescription = stringResource(Res.string.multi_chat_add_panel),
            modifier = Modifier.size(iconSize + 1.dp),
            tint = tint
        )
    }

    if (picking) {
        ChannelPickerDialog(
            entries = entries,
            limit = room.coerceAtLeast(0),
            title = stringResource(Res.string.multi_chat_add_panel),
            subtitle = stringResource(Res.string.multi_chat_slots_left, room.coerceAtLeast(0)),
            emptyText = stringResource(Res.string.multi_chat_no_channels_to_add),
            confirmLabel = { count ->
                if (count == 0) stringResource(Res.string.multi_chat_open)
                else stringResource(Res.string.multi_chat_open_count, count)
            },
            onConfirm = { logins -> logins.forEach(panelManager::openPanel) },
            onDismiss = { picking = false }
        )
    }
}
