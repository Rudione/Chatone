package io.rudione.chatone.presentation.settings.sections

import io.rudione.chatone.presentation.components.rows.RowDivider
import io.rudione.chatone.presentation.components.rows.SettingsRowTitle
import io.rudione.chatone.presentation.components.rows.SettingsRowFrame
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.ChatoneButton
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.accounts_title
import chatone.composeapp.generated.resources.settings_account
import chatone.composeapp.generated.resources.settings_cancel
import chatone.composeapp.generated.resources.settings_clear_cache
import chatone.composeapp.generated.resources.settings_clear_cache_desc
import chatone.composeapp.generated.resources.settings_confirm_clear_cache
import chatone.composeapp.generated.resources.settings_logout
import chatone.composeapp.generated.resources.settings_logout_desc
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import io.rudione.chatone.icons.lucide.LogOut
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Trash2
import io.rudione.chatone.presentation.account.connected.ConnectedAccountsSection
import io.rudione.chatone.presentation.settings.SettingsEvent
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.presentation.settings.components.BlockedUsersSection
import io.rudione.chatone.presentation.settings.components.FirstPartyTokenCard
import io.rudione.chatone.presentation.settings.components.SettingsGroup

@Composable
internal fun AccountContent(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsState()

    SettingsGroup(stringResource(Res.string.accounts_title)) {
        ConnectedAccountsSection()
    }
    SettingsGroup(stringResource(Res.string.settings_account)) {
        AccountSessionBody(
            onLogout = { viewModel.sendEvent(SettingsEvent.OnLogoutClicked) },
            onClearCache = { viewModel.sendEvent(SettingsEvent.OnClearCacheClicked) }
        )
    }
    FirstPartyTokenCard()
    SideEffect(Unit) {
        if (state.blockedUsernames.isEmpty() && !state.isLoadingBlockedUsers) {
            viewModel.sendEvent(SettingsEvent.OnLoadBlockedUsers)
        }
    }
    BlockedUsersSection(
        blockedUsernames = state.blockedUsernames,
        showBlockedMode = state.showBlockedMode,
        isLoadingBlockedUsers = state.isLoadingBlockedUsers,
        loadError = state.blockedLoadError,
        onShowBlockedModeChange = { viewModel.sendEvent(SettingsEvent.OnShowBlockedModeChanged(it)) },
        onUnblockUser = { username -> viewModel.sendEvent(SettingsEvent.OnUnblockUserFromSettings(username, "")) },
        onRefresh = { viewModel.sendEvent(SettingsEvent.OnLoadBlockedUsers) }
    )
}

@Composable
private fun AccountSessionBody(onLogout: () -> Unit, onClearCache: () -> Unit) {
    var showClearDialog by remember { mutableStateOf(false) }
    Column {
        DangerAction(
            anchor = stringResource(Res.string.settings_logout),
            description = stringResource(Res.string.settings_logout_desc),
            label = stringResource(Res.string.settings_logout),
            icon = Lucide.LogOut,
            onClick = onLogout
        )
        RowDivider()
        DangerAction(
            anchor = stringResource(Res.string.settings_clear_cache),
            description = stringResource(Res.string.settings_clear_cache_desc),
            label = stringResource(Res.string.settings_clear_cache),
            icon = Lucide.Trash2,
            onClick = { showClearDialog = true }
        )
    }
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(Res.string.settings_clear_cache)) },
            text = { Text(stringResource(Res.string.settings_confirm_clear_cache)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearCache()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(Res.string.settings_clear_cache)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(stringResource(Res.string.settings_cancel)) }
            }
        )
    }
}

@Composable
private fun DangerAction(
    anchor: String,
    description: String,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    SettingsRowFrame(anchor = anchor) {
        SettingsRowTitle(description, null)
        Spacer(Modifier.width(SettingsMetrics.controlGap))
        ChatoneButton(
            text = label,
            onClick = onClick,
            tone = ChatoneButtonTone.Danger,
            icon = icon,
            height = SettingsMetrics.buttonHeight
        )
    }
}
