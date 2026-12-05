package io.rudione.chatone.presentation.chat.components.tools

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
internal data class ChatToolDock(val points: Boolean = false, val refresh: Boolean = false) {
    companion object {
        val None = ChatToolDock()
    }
}

internal object ChatToolDocking {
    val SplitWidth: Dp = 480.dp
    private val ToolStep: Dp = 50.dp

    fun forBarWidth(width: Dp, segmented: Boolean): ChatToolDock {
        if (!segmented) return ChatToolDock.None
        return ChatToolDock(
            points = width >= SplitWidth + ToolStep,
            refresh = width >= SplitWidth + ToolStep * 2
        )
    }
}
