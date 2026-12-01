package io.rudione.chatone.presentation.account.connected

import io.rudione.chatone.base.UIEffect
import io.rudione.chatone.base.UiEvent
import io.rudione.chatone.base.UiState
import io.rudione.chatone.domain.model.PlatformId

enum class SignInFailure { REJECTED, NETWORK, IDENTITY, UNAVAILABLE }

sealed interface SignInPhase {
    data object Preparing : SignInPhase
    data object Waiting : SignInPhase
    data object Finishing : SignInPhase
    data class Failed(val failure: SignInFailure) : SignInPhase
}

sealed interface AddAccountStep {
    data object Pick : AddAccountStep
    data object Twitch : AddAccountStep
    data class Browser(val platform: PlatformId, val phase: SignInPhase) : AddAccountStep
}

data class PlatformChoice(val platform: PlatformId, val available: Boolean)

data class AddAccountState(
    val step: AddAccountStep = AddAccountStep.Pick,
    val choices: List<PlatformChoice> = emptyList()
) : UiState

sealed interface AddAccountEvent : UiEvent {
    data class Pick(val platform: PlatformId) : AddAccountEvent
    data object Back : AddAccountEvent
    data object Reopen : AddAccountEvent
    data object Retry : AddAccountEvent
}

sealed interface AddAccountEffect : UIEffect {
    class OpenBrowser(val url: String) : AddAccountEffect {
        override fun toString(): String = "OpenBrowser"
    }
    data object Done : AddAccountEffect
}
