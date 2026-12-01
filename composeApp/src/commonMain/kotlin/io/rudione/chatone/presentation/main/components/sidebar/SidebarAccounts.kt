package io.rudione.chatone.presentation.main.components.sidebar

import androidx.compose.ui.graphics.Color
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import chatone.composeapp.generated.resources.accounts_divider
import chatone.composeapp.generated.resources.platform_account_expired
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.ChevronDown
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.presentation.account.connected.AccountNickname
import io.rudione.chatone.presentation.account.connected.ConnectedAccount
import io.rudione.chatone.presentation.components.platform.PlatformAvatar
import io.rudione.chatone.presentation.components.platform.platformName
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SidebarAccountsDrawer(
    accounts: List<ConnectedAccount>,
    onActivate: (ConnectedAccount) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val chevron by animateFloatAsState(if (open) 180f else 0f, tween(220), label = "accountsChevron")
    val tint by animateColorAsState(if (open) scheme.primary else scheme.onSurfaceVariant, tween(200), label = "accountsDividerTint")
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { open = !open }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DividerLine(Modifier.width(14.dp), tint)
            Text(
                stringResource(Res.string.accounts_divider),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Text(
                accounts.size.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.14f)).padding(horizontal = 6.dp, vertical = 1.dp)
            )
            DividerLine(Modifier.weight(1f).padding(horizontal = 8.dp), tint)
            Icon(Lucide.ChevronDown, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp).rotate(chevron))
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(260)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                accounts.forEach { account ->
                    SidebarAccountRow(account, onClick = { onActivate(account) })
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAdd)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Lucide.Plus, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.accounts_add), style = MaterialTheme.typography.bodySmall, color = scheme.primary)
                }
            }
        }
    }
}

@Composable
private fun SidebarAccountRow(account: ConnectedAccount, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (account.active) scheme.primary.copy(alpha = 0.08f) else scheme.surface.copy(alpha = 0f))
            .clickable(enabled = !account.active, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlatformAvatar(account.avatarUrl, account.label, account.platform, 26.dp, ringColor = scheme.surfaceContainer, dimmed = account.needsReauth)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            AccountNickname(account, fontSizeSp = 12.5f)
            Text(
                if (account.needsReauth) stringResource(Res.string.platform_account_expired) else platformName(account.platform),
                style = MaterialTheme.typography.labelSmall,
                color = if (account.needsReauth) scheme.error else scheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
        if (account.active) {
            Icon(Lucide.Check, contentDescription = stringResource(Res.string.accounts_active), tint = scheme.primary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun DividerLine(modifier: Modifier, tint: Color) {
    Box(modifier.height(1.dp).background(tint.copy(alpha = 0.25f)))
}
