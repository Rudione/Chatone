package io.rudione.chatone.presentation.channelmenu

import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.report_on_twitch
import io.rudione.chatone.icons.material.Icons
import io.rudione.chatone.icons.material.outlined.Flag
import io.rudione.chatone.util.link.TwitchLinks
import androidx.compose.ui.platform.LocalUriHandler
import chatone.composeapp.generated.resources.channel_page_menu_profile
import chatone.composeapp.generated.resources.main_channel_badges_bits
import chatone.composeapp.generated.resources.main_toggle_pinned_message
import chatone.composeapp.generated.resources.main_viewers_list
import chatone.composeapp.generated.resources.mute_mentions_for_channel
import chatone.composeapp.generated.resources.screen_chat_menu_close
import chatone.composeapp.generated.resources.screen_chat_menu_open
import chatone.composeapp.generated.resources.stream_dashboard_open
import chatone.composeapp.generated.resources.unmute_mentions_for_channel
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.rudione.chatone.data.repository.MentionMuteRepository
import io.rudione.chatone.icons.lucide.Bell
import io.rudione.chatone.icons.lucide.CircleUser
import io.rudione.chatone.icons.lucide.LayoutDashboard
import io.rudione.chatone.icons.lucide.BellOff
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessageSquare
import io.rudione.chatone.icons.lucide.Pin
import io.rudione.chatone.icons.lucide.Star
import io.rudione.chatone.icons.lucide.User
import io.rudione.chatone.presentation.components.ChatoneDropdownMenu
import io.rudione.chatone.presentation.profile.PageNavigator
import io.rudione.chatone.presentation.screenchat.ScreenChatController
import io.rudione.chatone.util.system.ChannelPanelRequestBus
import org.koin.compose.koinInject

@Immutable
class ChannelMenuActions(
    val onShowViewers: () -> Unit,
    val onSetMentionsMuted: (Boolean) -> Unit,
    val onOpenDashboard: (() -> Unit)? = null
)

@Immutable
class ChannelMenuModel(
    val channelLogin: String,
    val canSeeViewers: Boolean,
    val actions: ChannelMenuActions
)

fun busChannelMenu(channelLogin: String, canSeeViewers: Boolean, onOpenDashboard: (() -> Unit)? = null): ChannelMenuModel =
    ChannelMenuModel(
        channelLogin = channelLogin,
        canSeeViewers = canSeeViewers,
        actions = ChannelMenuActions(
            onShowViewers = { ChannelPanelRequestBus.requestShowChatters(channelLogin) },
            onSetMentionsMuted = { muted ->
                ChannelPanelRequestBus.requestSetMentionsMuted(
                    channelLogin,
                    muted
                )
            },
            onOpenDashboard = onOpenDashboard
        )
    )

@Composable
fun ChannelOptionsMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    model: ChannelMenuModel,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    leadingItems: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null
) {
    val login = model.channelLogin
    val mutes: MentionMuteRepository = koinInject()
    val screenChats: ScreenChatController = koinInject()
    val openScreenChats by screenChats.open.collectAsState()
    val muted = remember(login, expanded) { mutes.isChannelMuted(login) }
    val profiles: PageNavigator = koinInject()
    val uriHandler = LocalUriHandler.current
    ChatoneDropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest, offset = offset) {
        model.actions.onOpenDashboard?.let { openDashboard ->
            ChannelMenuItem(stringResource(Res.string.stream_dashboard_open), Lucide.LayoutDashboard) {
                onDismissRequest()
                openDashboard()
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
        if (profiles.isSupported && login.isNotBlank()) {
            ChannelMenuItem(
                stringResource(Res.string.channel_page_menu_profile),
                Lucide.CircleUser
            ) {
                onDismissRequest()
                profiles.openChannel(login)
            }
        }
        if (leadingItems != null) {
            leadingItems(onDismissRequest)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
        if (screenChats.isSupported) {
            val open = login.lowercase() in openScreenChats
            ChannelMenuItem(
                label = if (open) stringResource(Res.string.screen_chat_menu_close) else stringResource(
                    Res.string.screen_chat_menu_open
                ),
                icon = Lucide.MessageSquare
            ) {
                onDismissRequest()
                screenChats.toggle(login)
            }
        }
        if (model.canSeeViewers) {
            ChannelMenuItem(stringResource(Res.string.main_viewers_list), Lucide.User) {
                onDismissRequest()
                model.actions.onShowViewers()
            }
        }
        ChannelMenuItem(
            label = if (muted) stringResource(Res.string.unmute_mentions_for_channel) else stringResource(
                Res.string.mute_mentions_for_channel
            ),
            icon = if (muted) Lucide.Bell else Lucide.BellOff
        ) {
            onDismissRequest()
            model.actions.onSetMentionsMuted(!muted)
        }
        ChannelMenuItem(stringResource(Res.string.main_channel_badges_bits), Lucide.Star) {
            onDismissRequest()
            ChannelPanelRequestBus.requestOpenPointsBitsPanel(login)
        }
        ChannelMenuItem(stringResource(Res.string.main_toggle_pinned_message), Lucide.Pin) {
            onDismissRequest()
            ChannelPanelRequestBus.requestToggleHiddenEvents(login)
        }
        TwitchLinks.channelUrl(login)?.let { url ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ChannelMenuItem(stringResource(Res.string.report_on_twitch), Icons.Outlined.Flag) {
                onDismissRequest()
                uriHandler.openUri(url)
            }
        }
    }
}

@Composable
fun ChannelMenuItem(label: String, icon: ImageVector?, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = icon?.let { { Icon(it, null, modifier = Modifier.size(16.dp)) } },
        onClick = onClick
    )
}
