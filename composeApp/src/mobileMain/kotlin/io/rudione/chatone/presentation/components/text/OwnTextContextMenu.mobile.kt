package io.rudione.chatone.presentation.components.text

import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
internal actual fun OwnTextContextMenu(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextContextMenuDropdownProvider provides SilentTextContextMenuProvider,
        content = content
    )
}
