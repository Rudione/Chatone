package io.rudione.chatone.presentation.account.connected

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.rudione.chatone.data.remote.emote.SevenTvCosmeticsClient
import io.rudione.chatone.data.repository.AccountNicknameColors
import io.rudione.chatone.domain.model.ChatNoticeUser
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.presentation.chat.ChatNickname
import org.koin.compose.koinInject

@Composable
internal fun AccountNickname(account: ConnectedAccount, fontSizeSp: Float, modifier: Modifier = Modifier) {
    val colors: AccountNicknameColors = koinInject()
    val cosmetics: SevenTvCosmeticsClient = koinInject()
    val paintKey = remember(account.key) { account.sevenTvKey() }
    LaunchedEffect(account.key) {
        colors.request(account.ref)
        paintKey?.let(cosmetics::requestCosmetics)
    }
    val known by colors.colors.collectAsState()
    val user = remember(account, known[account.key], paintKey) {
        ChatNoticeUser(
            userId = paintKey ?: account.key,
            login = account.login,
            displayName = account.label,
            color = known[account.key]
        )
    }
    ChatNickname(user = user, fontSizeSp = fontSizeSp, modifier = modifier)
}

private fun ConnectedAccount.sevenTvKey(): String? = when (platform) {
    PlatformId.Twitch -> ref.userId
    PlatformId.Kick -> "kick:${ref.userId}"
    else -> null
}
