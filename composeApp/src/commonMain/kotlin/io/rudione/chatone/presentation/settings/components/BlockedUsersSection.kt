package io.rudione.chatone.presentation.settings.components

import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.blocked_users
import chatone.composeapp.generated.resources.blocked_users_desc
import chatone.composeapp.generated.resources.blocked_users_empty
import chatone.composeapp.generated.resources.blocked_users_empty_hint
import chatone.composeapp.generated.resources.blocked_users_show_messages
import chatone.composeapp.generated.resources.blocked_users_show_messages_broadcaster
import chatone.composeapp.generated.resources.blocked_users_show_messages_mod
import chatone.composeapp.generated.resources.blocked_users_show_messages_never
import chatone.composeapp.generated.resources.cancel
import chatone.composeapp.generated.resources.profile_unblock_confirm_text
import chatone.composeapp.generated.resources.profile_unblock_confirm_title
import chatone.composeapp.generated.resources.unblock_user
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import io.rudione.chatone.icons.material.Icons
import io.rudione.chatone.icons.material.filled.Close
import io.rudione.chatone.icons.material.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.rudione.chatone.presentation.components.rows.ListRow
import io.rudione.chatone.presentation.components.rows.RowDivider
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.components.ChatoneIconButton

@Composable
fun BlockedUsersSection(
    blockedUsernames: List<String>,
    showBlockedMode: Int,
    isLoadingBlockedUsers: Boolean = false,
    loadError: String? = null,
    onShowBlockedModeChange: (Int) -> Unit,
    onUnblockUser: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val modeOptions = listOf(
        stringResource(Res.string.blocked_users_show_messages_never),
        stringResource(Res.string.blocked_users_show_messages_mod),
        stringResource(Res.string.blocked_users_show_messages_broadcaster)
    )
    SettingsGroup(stringResource(Res.string.blocked_users), help = stringResource(Res.string.blocked_users_desc)) {
        ListRow(
            title = stringResource(Res.string.blocked_users_show_messages),
            value = modeOptions.getOrElse(showBlockedMode) { modeOptions.first() },
            options = modeOptions,
            onSelected = onShowBlockedModeChange
        )
        RowDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SettingsMetrics.rowHorizontal, vertical = 4.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BlockedListHeader(count = blockedUsernames.size, loading = isLoadingBlockedUsers, onRefresh = onRefresh)
            when {
                isLoadingBlockedUsers && blockedUsernames.isEmpty() -> Unit
                loadError != null -> BlockedNote(loadError, MaterialTheme.colorScheme.error)
                blockedUsernames.isEmpty() -> {
                    BlockedNote(stringResource(Res.string.blocked_users_empty), MaterialTheme.colorScheme.onSurfaceVariant)
                    BlockedNote(stringResource(Res.string.blocked_users_empty_hint), MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = BlockedListMaxHeight),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(blockedUsernames, key = { it }, contentType = { "user" }) { username ->
                        BlockedUserRow(username = username, onUnblock = { onUnblockUser(username) })
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedListHeader(count: Int, loading: Boolean, onRefresh: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (count > 0) count.toString() else "",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp)
        } else {
            ChatoneIconButton(onClick = onRefresh, modifier = Modifier.size(SettingsMetrics.helpHint + 4.dp)) {
                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BlockedNote(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(bottom = 4.dp))
}

private val BlockedListMaxHeight = 240.dp

@Composable
private fun BlockedUserRow(
    username: String,
    onUnblock: () -> Unit
) {
    var showConfirm by remember { mutableStateOf(false) }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text(stringResource(Res.string.profile_unblock_confirm_title), style = MaterialTheme.typography.titleSmall) },
            text = {
                Text(
                    stringResource(Res.string.profile_unblock_confirm_text, username),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { onUnblock(); showConfirm = false }) {
                    Text(stringResource(Res.string.unblock_user), color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text(stringResource(Res.string.cancel)) }
            }
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SettingsMetrics.fieldShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            username,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        ChatoneIconButton(
            onClick = { showConfirm = true },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                Icons.Filled.Close, null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}
