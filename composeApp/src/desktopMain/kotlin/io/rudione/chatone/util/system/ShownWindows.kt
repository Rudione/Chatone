package io.rudione.chatone.util.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.awt.Frame
import java.awt.event.WindowStateListener

internal object ShownWindows {

    private val minimized = HashMap<Any, Boolean>()
    private val _anyShown = MutableStateFlow(true)

    val anyShown: StateFlow<Boolean> = _anyShown.asStateFlow()

    @Synchronized
    fun update(window: Any, isMinimized: Boolean) {
        minimized[window] = isMinimized
        refresh()
    }

    @Synchronized
    fun remove(window: Any) {
        minimized.remove(window)
        refresh()
    }

    private fun refresh() {
        _anyShown.value = minimized.isEmpty() || minimized.containsValue(false)
    }
}

@Composable
internal fun TrackShownWindow(window: Frame) {
    DisposableEffect(window) {
        val listener = WindowStateListener { ShownWindows.update(window, it.newState.isMinimized()) }
        window.addWindowStateListener(listener)
        ShownWindows.update(window, window.extendedState.isMinimized())
        onDispose {
            window.removeWindowStateListener(listener)
            ShownWindows.remove(window)
        }
    }
}

private fun Int.isMinimized(): Boolean = this and Frame.ICONIFIED != 0
