package io.rudione.chatone.presentation.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Stable
internal class ProfileBanState {
    private var override by mutableStateOf<Boolean?>(null)

    fun resolve(sessionBanned: Boolean, historyBanned: Boolean): Boolean = override ?: (sessionBanned || historyBanned)

    fun lifted() {
        override = false
    }

    fun observe(sessionBanned: Boolean) {
        if (sessionBanned) override = null
    }
}

@Composable
internal fun rememberProfileBanState(userId: String, sessionBanned: Boolean): ProfileBanState {
    val state = remember(userId) { ProfileBanState() }
    LaunchedEffect(state, sessionBanned) { state.observe(sessionBanned) }
    return state
}
