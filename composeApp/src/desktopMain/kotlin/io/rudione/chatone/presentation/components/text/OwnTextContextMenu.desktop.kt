package io.rudione.chatone.presentation.components.text

import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.LocalTextContextMenu
import androidx.compose.foundation.text.TextContextMenu
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@OptIn(ExperimentalFoundationApi::class)
private object SilentTextContextMenu : TextContextMenu {
    @Composable
    override fun Area(
        textManager: TextContextMenu.TextManager,
        state: ContextMenuState,
        content: @Composable () -> Unit
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal actual fun OwnTextContextMenu(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextContextMenu provides SilentTextContextMenu,
        LocalTextContextMenuDropdownProvider provides SilentTextContextMenuProvider,
        content = content
    )
}
