package io.rudione.chatone.presentation.main

import androidx.compose.ui.unit.Dp
import io.rudione.chatone.presentation.components.ChatoneBreakpoints
import io.rudione.chatone.presentation.components.ChatoneTileDefaults

internal fun sidebarWidthLimit(available: Dp, isLarge: Boolean): Dp {
    val chrome = ChatoneTileDefaults.outerPadding * 2 + ChatoneTileDefaults.gap
    val reserved = if (isLarge) ChatoneBreakpoints.minPane * 2 else ChatoneBreakpoints.minChatPane
    return (available - chrome - reserved).coerceAtLeast(ChatoneBreakpoints.minPane)
}
