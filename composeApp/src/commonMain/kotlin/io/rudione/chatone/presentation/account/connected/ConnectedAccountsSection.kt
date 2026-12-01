package io.rudione.chatone.presentation.account.connected

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.accounts_active
import chatone.composeapp.generated.resources.accounts_add
import chatone.composeapp.generated.resources.accounts_remove
import chatone.composeapp.generated.resources.accounts_remove_confirm
import chatone.composeapp.generated.resources.accounts_section_hint
import chatone.composeapp.generated.resources.cancel
import chatone.composeapp.generated.resources.ext_rights_connected
import chatone.composeapp.generated.resources.platform_account_expired
import chatone.composeapp.generated.resources.platform_account_make_active
import chatone.composeapp.generated.resources.platform_account_sign_in_again
import io.rudione.chatone.data.repository.ModerationAuthStore
import io.rudione.chatone.data.repository.AccountManager
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.icons.lucide.ChevronDown
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.LogOut
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.icons.lucide.RotateCcw
import io.rudione.chatone.icons.lucide.ShieldCheck
import io.rudione.chatone.icons.lucide.Star
import io.rudione.chatone.presentation.account.AccountActions
import io.rudione.chatone.presentation.account.QuickRowButton
import io.rudione.chatone.presentation.account.TwitchAccountExtras
import io.rudione.chatone.presentation.components.expressive.PillButton
import io.rudione.chatone.presentation.components.expressive.PillTone
import io.rudione.chatone.presentation.components.platform.PlatformAvatar
import io.rudione.chatone.presentation.components.platform.platformName
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun ConnectedAccountsSection(modifier: Modifier = Modifier) {
    val controller = koinInject<ConnectedAccountsController>()
    val accountManager = koinInject<AccountManager>()
    val accountActions = koinInject<AccountActions>()
    val moderationAuthStore = koinInject<ModerationAuthStore>()
    val accounts by controller.accounts.collectAsState()
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf<ConnectedAccount?>(null) }
    var adding by remember { mutableStateOf(false) }

    ConnectedAccountsList(
        accounts = accounts,
        expandedKey = expanded,
        onToggle = { key -> expanded = if (expanded == key) null else key },
        onActivate = controller::activate,
        onSignInAgain = { adding = true },
        onRemove = { confirmRemove = it },
        onAdd = { adding = true },
        hasExtendedRights = { it.platform == PlatformId.Twitch && moderationAuthStore.hasTokenFor(it.ref.userId) },
        extras = { account ->
            if (account.platform == PlatformId.Twitch) {
                { TwitchAccountExtras(account.ref.userId, accountManager) }
            } else null
        },
        modifier = modifier
    )

    if (adding) {
        AddAccountDialog(onDismiss = { adding = false }, onTwitchAdded = { accountActions.setPrimary(it) })
    }
    confirmRemove?.let { account ->
        RemoveAccountDialog(
            account = account,
            onConfirm = {
                controller.remove(account)
                if (expanded == account.key) expanded = null
                confirmRemove = null
            },
            onDismiss = { confirmRemove = null }
        )
    }
}

@Composable
internal fun ConnectedAccountsList(
    accounts: List<ConnectedAccount>,
    expandedKey: String?,
    onToggle: (String) -> Unit,
    onActivate: (ConnectedAccount) -> Unit,
    onSignInAgain: () -> Unit,
    onRemove: (ConnectedAccount) -> Unit,
    onAdd: () -> Unit,
    hasExtendedRights: (ConnectedAccount) -> Boolean,
    extras: (ConnectedAccount) -> (@Composable () -> Unit)?,
    modifier: Modifier = Modifier
) {
    val multiPerPlatform = remember(accounts) { accounts.groupingBy { it.platform }.eachCount().filterValues { it > 1 }.keys }
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (accounts.size > 1) {
            Text(
                stringResource(Res.string.accounts_section_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        accounts.forEach { account ->
            ConnectedAccountRow(
                account = account,
                showActivePill = account.platform in multiPerPlatform,
                expanded = expandedKey == account.key,
                extendedRights = hasExtendedRights(account),
                onToggle = { onToggle(account.key) },
                onActivate = { onActivate(account) },
                onSignInAgain = onSignInAgain,
                onRemove = { onRemove(account) },
                extras = extras(account)
            )
        }
        PillButton(
            text = stringResource(Res.string.accounts_add),
            onClick = onAdd,
            icon = Lucide.Plus,
            tone = PillTone.Tonal,
            height = 44.dp,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
    }

}

@Composable
private fun RemoveAccountDialog(account: ConnectedAccount, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { PlatformAvatar(account.avatarUrl, account.label, account.platform, 40.dp) },
        title = { Text(stringResource(Res.string.accounts_remove)) },
        text = { Text("${stringResource(Res.string.accounts_remove_confirm)}\n${account.label} · ${platformName(account.platform)}") },
        confirmButton = {
            TextButton(onClick = onConfirm, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(Res.string.accounts_remove))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } }
    )
}

@Composable
private fun ConnectedAccountRow(
    account: ConnectedAccount,
    showActivePill: Boolean,
    expanded: Boolean,
    extendedRights: Boolean,
    onToggle: () -> Unit,
    onActivate: () -> Unit,
    onSignInAgain: () -> Unit,
    onRemove: () -> Unit,
    extras: (@Composable () -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        when {
            expanded -> scheme.surfaceContainerHighest
            account.active -> scheme.primary.copy(alpha = 0.08f)
            else -> scheme.surfaceContainerHigh.copy(alpha = 0.6f)
        },
        tween(220),
        label = "accountRowBg"
    )
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, tween(220), label = "accountChevron")
    Column(Modifier.fillMaxWidth().clip(RowShape).background(background)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformAvatar(account.avatarUrl, account.label, account.platform, 36.dp, ringColor = background, dimmed = account.needsReauth)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountNickname(account, fontSizeSp = 14f, modifier = Modifier.weight(1f, fill = false))
                    if (extendedRights) {
                        Icon(Lucide.ShieldCheck, contentDescription = stringResource(Res.string.ext_rights_connected), tint = scheme.tertiary, modifier = Modifier.size(13.dp))
                    }
                    if (account.active && showActivePill) ActivePill()
                }
                Text(
                    if (account.needsReauth) stringResource(Res.string.platform_account_expired)
                    else "@${account.login} · ${platformName(account.platform)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (account.needsReauth) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Lucide.ChevronDown, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp).rotate(chevron))
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
        ) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
                if (account.needsReauth) QuickRowButton(icon = Lucide.RotateCcw, label = stringResource(Res.string.platform_account_sign_in_again), onClick = onSignInAgain)
                if (!account.active) QuickRowButton(icon = Lucide.Star, label = stringResource(Res.string.platform_account_make_active), onClick = onActivate)
                extras?.invoke()
                QuickRowButton(icon = Lucide.LogOut, label = stringResource(Res.string.accounts_remove), onClick = onRemove, tint = scheme.error)
            }
        }
    }
}

@Composable
private fun ActivePill() {
    Text(
        stringResource(Res.string.accounts_active),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 7.dp, vertical = 1.dp)
    )
}

private val RowShape = RoundedCornerShape(topStart = 18.dp, topEnd = 8.dp, bottomEnd = 18.dp, bottomStart = 8.dp)
