package io.rudione.chatone.presentation.chat.multichat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import io.rudione.chatone.presentation.account.AccountInitializer
import io.rudione.chatone.data.repository.AccountManager
import io.rudione.chatone.domain.model.TwitchAccount
import io.rudione.chatone.presentation.account.AccountMigration
import io.rudione.chatone.presentation.account.AccountStateRefresher
import org.koin.compose.koinInject

@Composable
fun MultiChatRootSetup(
    onActiveAccountChanged: (userId: String) -> Unit = {}
) {
    val panelManager: ChatPanelManager = koinInject()
    val lifecycleSync: PanelLifecycleSync = koinInject()
    val accountInit: AccountInitializer = koinInject()
    val accountMigration: AccountMigration = koinInject()
    val accountManager: AccountManager = koinInject()
    val refresher: AccountStateRefresher = koinInject()

    LaunchedEffect(Unit) {
        accountMigration.run {
            accountInit.initialize { activeUserId ->
                onActiveAccountChanged(activeUserId)
            }
        }
        refresher.startPeriodicRefresh()
        lifecycleSync.attach(panelManager)
    }

    val activeId by accountManager.activeAccountId.collectAsState()
    SideEffect(activeId) {
        if (activeId.isNotBlank()) onActiveAccountChanged(activeId)
    }
}

@Composable
internal fun PersistChatPanels(accounts: List<TwitchAccount>, isGuest: Boolean) {
    val accountManager: AccountManager = koinInject()
    val activeId by accountManager.activeAccountId.collectAsState()
    val owner = panelOwner(activeId, isGuest) { id -> accounts.any { it.userId == id } }
    val manager: ChatPanelManager = koinInject()
    val persistence: PanelPersistence = koinInject()
    LaunchedEffect(manager, persistence, owner) {
        if (owner == null) manager.closeAll() else persistence.bind(manager, owner)
    }
}

// Wait for the account list and the active identity to agree. A deleted or
// still-loading profile must not inherit another user's layout.
internal fun panelOwner(activeId: String, isGuest: Boolean, exists: (String) -> Boolean): String? =
    when {
        isGuest -> ""
        activeId.isBlank() || !exists(activeId) -> null
        else -> activeId
    }
