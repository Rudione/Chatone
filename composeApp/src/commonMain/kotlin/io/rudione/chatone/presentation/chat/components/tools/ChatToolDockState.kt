package io.rudione.chatone.presentation.chat.components.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.rudione.chatone.presentation.chat.components.MessageInputMetrics

@Stable
internal class ChatToolDockMeter(
    private val density: State<Density>,
    private val horizontalMargin: State<Dp>,
    private val segmented: State<Boolean>
) {
    private var stackWidthPx by mutableIntStateOf(0)

    val dock: ChatToolDock by derivedStateOf {
        val barWidth = with(density.value) { stackWidthPx.toDp() } - horizontalMargin.value * 2
        ChatToolDocking.forBarWidth(barWidth, segmented.value)
    }

    fun onStackWidth(px: Int) {
        stackWidthPx = px
    }
}

@Composable
internal fun rememberChatToolDockMeter(
    horizontalMargin: Dp,
    inputShown: Boolean
): ChatToolDockMeter {
    val density = rememberUpdatedState(LocalDensity.current)
    val margin = rememberUpdatedState(horizontalMargin)
    val segmented = rememberUpdatedState(inputShown && !MessageInputMetrics.current().touch)
    return remember { ChatToolDockMeter(density, margin, segmented) }
}
