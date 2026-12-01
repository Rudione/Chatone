package io.rudione.chatone.presentation.account.connected

import androidx.lifecycle.viewModelScope
import io.rudione.chatone.base.BaseViewModel
import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.data.repository.PlatformLoginController
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformRegistry
import kotlinx.coroutines.launch

class AddAccountViewModel(
    registry: PlatformRegistry,
    private val login: PlatformLoginController,
    private val accounts: PlatformAccountRepository
) : BaseViewModel<AddAccountState, AddAccountEvent, AddAccountEffect>(
    AddAccountState(
        choices = registry.ids
            .filter { it == PlatformId.Twitch || login.supports(it) }
            .map { PlatformChoice(it, available = it == PlatformId.Twitch || login.isAvailable) }
    )
) {
    init {
        subscribeToEvents()
        viewModelScope.launch {
            login.state.collect { current ->
                if (current is PlatformLoginController.State.Done) {
                    accounts.setActive(current.account.ref)
                    login.acknowledge()
                    sendEffect(AddAccountEffect.Done)
                    return@collect
                }
                val step = state.value.step as? AddAccountStep.Browser ?: return@collect
                val phase = current.toPhase() ?: return@collect
                update { it.copy(step = step.copy(phase = phase)) }
            }
        }
    }

    override suspend fun onEvent(event: AddAccountEvent) {
        when (event) {
            is AddAccountEvent.Pick -> pick(event.platform)
            AddAccountEvent.Back -> {
                if (state.value.step is AddAccountStep.Browser) login.cancel()
                update { it.copy(step = AddAccountStep.Pick) }
            }
            AddAccountEvent.Reopen -> login.reopenUrl()?.let { sendEffect(AddAccountEffect.OpenBrowser(it)) }
            AddAccountEvent.Retry -> (state.value.step as? AddAccountStep.Browser)?.let { begin(it.platform) }
        }
    }

    override fun onCleared() {
        if (state.value.step is AddAccountStep.Browser && login.state.value !is PlatformLoginController.State.Finishing) login.cancel()
        super.onCleared()
    }

    private fun pick(platform: PlatformId) {
        val choice = state.value.choices.firstOrNull { it.platform == platform } ?: return
        if (platform == PlatformId.Twitch) {
            update { it.copy(step = AddAccountStep.Twitch) }
            return
        }
        if (!choice.available) {
            update { it.copy(step = AddAccountStep.Browser(platform, SignInPhase.Failed(SignInFailure.UNAVAILABLE))) }
            return
        }
        begin(platform)
    }

    private fun begin(platform: PlatformId) {
        update { it.copy(step = AddAccountStep.Browser(platform, SignInPhase.Preparing)) }
        viewModelScope.launch {
            login.begin(platform)?.let { sendEffect(AddAccountEffect.OpenBrowser(it)) }
        }
    }

    private fun PlatformLoginController.State.toPhase(): SignInPhase? = when (this) {
        PlatformLoginController.State.Idle, is PlatformLoginController.State.Done -> null
        is PlatformLoginController.State.Preparing -> SignInPhase.Preparing
        is PlatformLoginController.State.Waiting -> SignInPhase.Waiting
        is PlatformLoginController.State.Finishing -> SignInPhase.Finishing
        is PlatformLoginController.State.Failed -> SignInPhase.Failed(
            when (reason) {
                PlatformLoginController.Reason.NETWORK -> SignInFailure.NETWORK
                PlatformLoginController.Reason.IDENTITY -> SignInFailure.IDENTITY
                PlatformLoginController.Reason.REJECTED -> SignInFailure.REJECTED
                PlatformLoginController.Reason.UNSUPPORTED, PlatformLoginController.Reason.NO_RETURN_CHANNEL -> SignInFailure.UNAVAILABLE
            }
        )
    }
}
