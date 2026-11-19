package io.rudione.chatone.presentation.chat.points

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.actions_auto_claim
import chatone.composeapp.generated.resources.actions_auto_claim_hint
import io.rudione.chatone.presentation.components.ChatoneSwitch
import io.rudione.chatone.presentation.components.expressive.HelpHint
import org.jetbrains.compose.resources.stringResource

private val RowShape = RoundedCornerShape(16.dp)

@Composable
internal fun AutoClaimRow(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(Res.string.actions_auto_claim)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(ClaimGreen),
            contentAlignment = Alignment.Center
        ) {
            Spacer(Modifier.size(16.dp).drawBehind { drawChest(ClaimInk, hop = 0f, open = 0f) })
        }
        Spacer(Modifier.width(10.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                modifier = Modifier.weight(1f, fill = false)
            )
            HelpHint(title = title, text = stringResource(Res.string.actions_auto_claim_hint), size = 26.dp)
        }
        ChatoneSwitch(checked = checked, onCheckedChange = onChange)
    }
}
