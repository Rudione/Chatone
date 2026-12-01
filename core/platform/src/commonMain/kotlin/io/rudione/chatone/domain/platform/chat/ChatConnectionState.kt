package io.rudione.chatone.domain.platform.chat

import io.rudione.chatone.domain.platform.PlatformFailure

sealed interface ChatConnectionState {
    data object Idle : ChatConnectionState
    data object Connecting : ChatConnectionState
    data object Connected : ChatConnectionState
    data object WaitingForNetwork : ChatConnectionState
    data class Reconnecting(val attempt: Int) : ChatConnectionState
    data class Failed(val failure: PlatformFailure) : ChatConnectionState
}
