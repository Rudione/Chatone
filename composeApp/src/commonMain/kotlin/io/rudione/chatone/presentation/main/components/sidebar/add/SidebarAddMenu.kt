package io.rudione.chatone.presentation.main.components.sidebar.add

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.main_new_folder
import chatone.composeapp.generated.resources.open_channel_title
import chatone.composeapp.generated.resources.ui_add
import io.rudione.chatone.icons.lucide.FolderPlus
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.icons.lucide.Radio
import io.rudione.chatone.presentation.components.expressive.fab.ExpressiveFabMenu
import io.rudione.chatone.presentation.components.expressive.fab.FabMenuItem
import io.rudione.chatone.presentation.components.expressive.fab.FabMenuScrim
import io.rudione.chatone.util.system.isDesktopPlatform
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun BoxScope.SidebarAddMenu(onAddChannel: () -> Unit, onAddFolder: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val channelLabel = stringResource(Res.string.open_channel_title)
    val folderLabel = stringResource(Res.string.main_new_folder)
    val items = remember(channelLabel, folderLabel, onAddChannel, onAddFolder) {
        listOf(
            FabMenuItem(FOLDER_KEY, Lucide.FolderPlus, folderLabel, onAddFolder),
            FabMenuItem(CHANNEL_KEY, Lucide.Radio, channelLabel, onAddChannel)
        )
    }
    FabMenuScrim(
        visible = expanded,
        onDismiss = { expanded = false },
        modifier = Modifier.matchParentSize()
    )
    Box(Modifier.align(Alignment.BottomEnd).padding(end = EdgePadding, bottom = EdgePadding)) {
        ExpressiveFabMenu(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            items = items,
            icon = Lucide.Plus,
            contentDescription = stringResource(Res.string.ui_add),
            fabSize = SidebarAddMenuDefaults.fabSize
        )
    }
}

internal object SidebarAddMenuDefaults {
    val fabSize: Dp = if (isDesktopPlatform) 42.dp else 52.dp
    val reservedHeight: Dp get() = fabSize + EdgePadding * 2
}

private val EdgePadding = 12.dp
private const val CHANNEL_KEY = "channel"
private const val FOLDER_KEY = "folder"
