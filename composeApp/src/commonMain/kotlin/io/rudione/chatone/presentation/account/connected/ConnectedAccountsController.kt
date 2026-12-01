package io.rudione.chatone.presentation.account.connected

import io.rudione.chatone.data.repository.AccountManager
import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.model.TwitchAccount
import io.rudione.chatone.presentation.account.AccountActions
import io.rudione.chatone.presentation.account.AccountListLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ConnectedAccountsController(
    loader: AccountListLoader,
    private val accountManager: AccountManager,
    private val accountActions: AccountActions,
    private val platformAccounts: PlatformAccountRepository,
    private val scope: CoroutineScope
) {
    private val twitchAccounts: StateFlow<List<TwitchAccount>> =
        flow { emitAll(loader.list()) }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val accounts: StateFlow<List<ConnectedAccount>> = combine(
        twitchAccounts,
        accountManager.activeAccountId,
        platformAccounts.accounts,
        platformAccounts.active
    ) { twitch, activeTwitch, others, activeOthers ->
        val twitchRows = twitch.map { account ->
            ConnectedAccount(
                ref = AccountRef(PlatformId.Twitch, account.userId),
                login = account.login,
                displayName = account.displayName,
                avatarUrl = account.profileImageUrl,
                active = account.userId == activeTwitch
            )
        }
        val otherRows = others.map { account ->
            ConnectedAccount(
                ref = account.ref,
                login = account.login,
                displayName = account.displayName,
                avatarUrl = account.avatarUrl,
                active = activeOthers[account.ref.platform] == account.ref,
                needsReauth = account.needsReauth
            )
        }
        twitchRows + otherRows
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun activeFor(platform: PlatformId): ConnectedAccount? =
        accounts.value.firstOrNull { it.platform == platform && it.active }

    fun twitchAccount(account: ConnectedAccount): TwitchAccount? =
        if (account.platform != PlatformId.Twitch) null else twitchAccounts.value.firstOrNull { it.userId == account.ref.userId }

    fun activate(account: ConnectedAccount) {
        if (account.active) return
        if (account.platform == PlatformId.Twitch) {
            twitchAccount(account)?.let { accountActions.setPrimary(it) }
        } else {
            platformAccounts.setActive(account.ref)
        }
    }

    fun remove(account: ConnectedAccount) {
        if (account.platform == PlatformId.Twitch) {
            val twitch = twitchAccount(account) ?: return
            accountManager.deleteAllPerAccountData(twitch.userId)
            accountActions.remove(twitch)
        } else {
            scope.launch { platformAccounts.remove(account.ref) }
        }
    }
}
