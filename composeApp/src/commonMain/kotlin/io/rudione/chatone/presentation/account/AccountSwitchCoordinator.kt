package io.rudione.chatone.presentation.account

import io.rudione.chatone.data.repository.AccountManager
import io.github.aakira.napier.Napier
import io.rudione.chatone.data.remote.TwitchEventSubClient
import io.rudione.chatone.data.remote.TwitchIrcClient
import io.rudione.chatone.data.remote.TwitchPubSubClient
import io.rudione.chatone.data.repository.EmoteRepository
import io.rudione.chatone.domain.model.TwitchAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock

class AccountSwitchCoordinator(
    private val accountManager: AccountManager,
    private val ircClient: TwitchIrcClient,
    private val pubSubClient: TwitchPubSubClient,
    private val eventSubClient: TwitchEventSubClient,
    private val emoteRepository: EmoteRepository,
    private val perAccountSettings: PerAccountSettingsLoader,
    private val scope: CoroutineScope
) {
    companion object { private const val TAG = "AccountSwitch" }

    private val _isSwitching = MutableStateFlow(false)
    val isSwitching: StateFlow<Boolean> = _isSwitching.asStateFlow()

    private val _lastSwitchedAt = MutableStateFlow(0L)
    val lastSwitchedAt: StateFlow<Long> = _lastSwitchedAt.asStateFlow()

    fun switchTo(account: TwitchAccount, onComplete: (Boolean) -> Unit = {}) {
        if (!_isSwitching.compareAndSet(expect = false, update = true)) {
            Napier.w("Switch already in progress", tag = TAG)
            return
        }
        val alreadyActive = accountManager.activeAccountId.value == account.userId &&
                ircClient.connectionState.value is TwitchIrcClient.ConnectionState.Connected
        if (alreadyActive) {
            Napier.d("Account already active", tag = TAG)
            _isSwitching.value = false
            onComplete(true)
            return
        }
        scope.launch {
            try {
                Napier.d("Switching accounts", tag = TAG)

                // Never activate a new identity with the previous account's profile.
                perAccountSettings.switchProfile(accountManager.activeAccountId.value, account.userId)
                emoteRepository.invalidatePersonalEmotes()

                try { pubSubClient.disconnect() } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Napier.w("PubSub disconnect failed (${e::class.simpleName})", tag = TAG)
                }
                try { eventSubClient.disconnect() } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Napier.w("EventSub disconnect failed (${e::class.simpleName})", tag = TAG)
                }
                try { ircClient.disconnect() } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Napier.w("IRC disconnect failed (${e::class.simpleName})", tag = TAG)
                }

                ircClient.connect(username = account.login, oauthToken = account.accessToken)

                _lastSwitchedAt.value = Clock.System.now().toEpochMilliseconds()
                Napier.d("Account switched", tag = TAG)
                onComplete(true)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Napier.e("Switch failed (${e::class.simpleName})", tag = TAG)
                onComplete(false)
            } finally {
                _isSwitching.value = false
            }
        }
    }
}
