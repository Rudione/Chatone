package io.rudione.chatone.di

import io.rudione.chatone.presentation.rewardqueue.editor.RewardEditorViewModel
import io.rudione.chatone.data.platform.rewards.PlatformRewardManager
import io.rudione.chatone.data.platform.twitch.TwitchPlatform
import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.data.repository.PlatformLoginController
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.auth.AccessTokens
import io.rudione.chatone.platform.kick.KickPlatform
import io.rudione.chatone.presentation.account.connected.AddAccountViewModel
import io.rudione.chatone.presentation.account.connected.ConnectedAccountsController
import io.rudione.chatone.presentation.chat.platform.PlatformChatActions
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val streamingPlatformsModule = module {
    single {
        val scope = this
        KickPlatform.create(
            httpClient = get(),
            scope = get(IoScopeQualifier),
            networkMonitor = get(),
            tokens = AccessTokens { account -> scope.get<PlatformAccountRepository>().accessToken(account) }
        )
    }
    single { PlatformRegistry(listOf(TwitchPlatform(), get<KickPlatform>())) }
    single { PlatformAccountRepository(database = get(), registry = get(), settings = get(), scope = get(IoScopeQualifier)) }
    single { PlatformLoginController(registry = get(), accounts = get(), returnChannel = get(), siteResolver = get()) }
    single { PlatformChatActions(registry = get(), accounts = get()) }
    viewModel { AddAccountViewModel(registry = get(), login = get(), accounts = get()) }
    single {
        ConnectedAccountsController(
            loader = get(),
            accountManager = get(),
            accountActions = get(),
            platformAccounts = get(),
            scope = get(IoScopeQualifier)
        )
    }
    single { PlatformRewardManager(registry = get(), accounts = get()) }
    viewModel { (channelId: String) -> RewardEditorViewModel(channelId = channelId, manager = get()) }
}
