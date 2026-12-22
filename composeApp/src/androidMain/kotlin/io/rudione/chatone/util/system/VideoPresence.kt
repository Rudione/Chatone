package io.rudione.chatone.util.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

object VideoPresence {

    private val playing = MutableStateFlow(0)

    val isOnScreen: Flow<Boolean> = playing.map { it > 0 }.distinctUntilChanged()

    internal fun enter() = playing.update { it + 1 }

    internal fun leave() = playing.update { it - 1 }
}

@Composable
internal fun VideoPresenceEffect(isPlaying: Boolean) {
    if (!isPlaying) return
    DisposableEffect(Unit) {
        VideoPresence.enter()
        onDispose { VideoPresence.leave() }
    }
}
