package io.rudione.chatone.presentation.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.abs
import androidx.compose.runtime.Composable

enum class ChatoneWindowSize { Compact, Expanded, Large }

object ChatoneBreakpoints {
    val expanded: Dp = 820.dp
    val large: Dp = 1300.dp

    val minPane: Dp = 200.dp
    val minChatPane: Dp = 400.dp
    val railWidth: Dp = 40.dp
    val dockWidth: Dp = 380.dp
    val dockWidthWide: Dp = 440.dp

    val hysteresis: Dp = 24.dp

    fun of(width: Dp): ChatoneWindowSize = when {
        width >= large -> ChatoneWindowSize.Large
        width >= expanded -> ChatoneWindowSize.Expanded
        else -> ChatoneWindowSize.Compact
    }

    fun of(width: Dp, previous: ChatoneWindowSize?, previousWidth: Dp): ChatoneWindowSize {
        val raw = of(width)
        val gradual = previousWidth.isSpecified && abs(width.value - previousWidth.value) <= hysteresis.value
        if (previous == null || !gradual || raw >= previous) return raw
        return minOf(of(width + hysteresis), previous)
    }
}

val LocalWindowSize = staticCompositionLocalOf { ChatoneWindowSize.Expanded }

enum class DockPanel { None, Settings, Automod, Assistant, Moderation, Emotes, Points }

@Stable
class DockHost {
    var panel by mutableStateOf(DockPanel.None)
        private set
    var channelLogin by mutableStateOf<String?>(null)
        private set
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set
    var torn by mutableStateOf(DockPanel.None)
        private set
    var tornContent by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set

    fun tearOut() {
        if (panel == DockPanel.None) return
        torn = panel
        tornContent = content
        panel = DockPanel.None
        content = null
    }

    fun closeTorn() {
        torn = DockPanel.None
        tornContent = null
    }

    fun openWith(target: DockPanel, body: @Composable () -> Unit) {
        panel = target
        content = body
    }

    fun open(target: DockPanel, login: String? = null) {
        panel = target
        channelLogin = login
    }

    fun close() {
        panel = DockPanel.None
        content = null
    }

    fun closeIf(target: DockPanel) {
        if (panel == target) close()
    }
}

val LocalDockHost = staticCompositionLocalOf<DockHost?> { null }

fun DockHost?.evictedFrom(target: DockPanel, wasDocked: Boolean): Boolean =
    this != null && wasDocked && panel != target && torn != target

object DockState {
    var large by mutableStateOf(false)
}
