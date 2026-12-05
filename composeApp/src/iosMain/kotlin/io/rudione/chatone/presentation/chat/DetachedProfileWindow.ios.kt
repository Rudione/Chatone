package io.rudione.chatone.presentation.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import io.rudione.chatone.domain.model.DisplayMessage

@Composable
actual fun DetachedProfileWindow(
    msg: DisplayMessage.PrivMsg,
    channelMessages: List<DisplayMessage>,
    accessToken: String,
    channelId: String,
    showModActions: Boolean,
    canModerateTarget: Boolean,
    canManageRoles: Boolean,
    isBlocked: Boolean,
    isBanned: Boolean,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onTimeout: (Int) -> Unit,
    onBan: () -> Unit,
    onUnban: () -> Unit,
    onMod: () -> Unit,
    onUnmod: () -> Unit,
    onVip: () -> Unit,
    onUnvip: () -> Unit,
    onWhisper: () -> Unit,
    onClose: () -> Unit
) {
    SideEffect(msg.id) { onClose() }
}
