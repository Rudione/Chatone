package io.rudione.chatone.presentation.chat.platform

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.profile_tab_messages_count
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.getOrNull
import io.rudione.chatone.presentation.chat.PhoneProfileActions
import io.rudione.chatone.presentation.chat.PhoneProfileHeader
import io.rudione.chatone.presentation.chat.ProfileCardSurface
import io.rudione.chatone.presentation.chat.ProfileModerationStrip
import io.rudione.chatone.presentation.chat.rememberNickColors
import io.rudione.chatone.presentation.chat.rememberUserLogArchive
import io.rudione.chatone.presentation.chat.timeline.ProfileTimelineFeed
import io.rudione.chatone.presentation.chat.timeline.RemoteHistoryPager
import io.rudione.chatone.presentation.chat.timeline.profileAuthor
import io.rudione.chatone.presentation.chat.timeline.rememberTimelineSource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun PlatformUserPopup(
    message: DisplayMessage.PrivMsg,
    channel: ChannelRef,
    channelMessages: List<DisplayMessage>,
    onDismiss: () -> Unit,
    moderation: PlatformUserModeration? = null
) {
    val registry = koinInject<PlatformRegistry>()
    val uriHandler = LocalUriHandler.current
    val profileRef = remember(channel.platform, message.username) {
        runCatching { ChannelRef(channel.platform, message.username) }.getOrNull()
    }
    val profileLink = remember(profileRef) { profileRef?.let(registry::linkOf) }
    val avatarUrl by produceState("", profileRef) {
        val ref = profileRef ?: return@produceState
        value = registry[ref.platform]?.directory?.profile(ref)?.getOrNull()?.avatarUrl.orEmpty()
    }
    val userMessages = remember(channelMessages, message.userId) {
        channelMessages.asSequence()
            .filterIsInstance<DisplayMessage.PrivMsg>()
            .filter { it.userId == message.userId }
            .toList()
            .takeLast(MAX_MESSAGES)
    }
    val nameColor = rememberNickColors().of(message.color, message.username.ifBlank { message.displayName })

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ProfileCardSurface(width = CARD_WIDTH, height = CARD_HEIGHT, onResize = null) {
            Column {
                PhoneProfileHeader(
                    avatarUrl = avatarUrl,
                    displayName = message.displayName,
                    username = message.username,
                    userId = message.userId,
                    color = message.color,
                    badges = message.badges,
                    gqlBadges = emptyList(),
                    accountBadges = emptyList(),
                    sevenTvBadge = null,
                    stats = emptyList(),
                    collapse = { 0f },
                    actions = PhoneProfileActions(
                        onOpenProfile = profileLink?.let { link -> { uriHandler.openUri(link); onDismiss() } },
                        onEdit = null,
                        onDetach = null,
                        reportUrl = null,
                        onDismiss = onDismiss
                    ),
                    platform = channel.platform
                )
                if (moderation != null) {
                    ProfileModerationStrip(
                        canModerate = true,
                        targetIsBroadcaster = message.isBroadcaster,
                        targetBanned = moderation.banned,
                        onTimeout = { seconds -> moderation.onTimeout(seconds); onDismiss() },
                        onBan = { moderation.onBan(); onDismiss() },
                        onUnban = { moderation.onUnban(); onDismiss() }
                    )
                }
                Text(
                    stringResource(Res.string.profile_tab_messages_count, userMessages.size.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 4.dp)
                )
                ProfileTimelineFeed(
                    source = rememberTimelineSource(
                        session = userMessages,
                        local = emptyList(),
                        remote = emptyList(),
                        pager = remember { RemoteHistoryPager(canLoad = false, hasMore = false, isLoading = false, loadMore = {}) },
                        archive = rememberUserLogArchive(channel.key, message.userId)
                    ),
                    author = remember(userMessages, message.userId) {
                        profileAuthor(userMessages, message.userId, message.username, message.displayName, message.color, channel.key)
                    },
                    nameColor = nameColor,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        }
    }
}

internal class PlatformUserModeration(
    val banned: Boolean,
    val onTimeout: (Int) -> Unit,
    val onBan: () -> Unit,
    val onUnban: () -> Unit
)

private const val MAX_MESSAGES = 200
private val CARD_WIDTH = 360.dp
private val CARD_HEIGHT = 520.dp
