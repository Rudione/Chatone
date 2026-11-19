package io.rudione.chatone.presentation.drops

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_collapse
import chatone.composeapp.generated.resources.drops_details
import chatone.composeapp.generated.resources.drops_ends_in
import chatone.composeapp.generated.resources.drops_expand
import chatone.composeapp.generated.resources.drops_link_account
import coil3.compose.AsyncImage
import io.rudione.chatone.icons.lucide.ChevronDown
import io.rudione.chatone.icons.lucide.ExternalLink
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Timer
import io.rudione.chatone.presentation.chat.drops.DropAmber
import io.rudione.chatone.presentation.components.workspace.FactPill
import io.rudione.chatone.presentation.settings.SettingsState
import io.rudione.chatone.presentation.text.timeLeftLabel
import io.rudione.chatone.util.link.openUrl
import org.jetbrains.compose.resources.stringResource

private val ArtShape = RoundedCornerShape(8.dp)
private const val URGENT_MS = 24L * 60 * 60 * 1000

@Composable
internal fun DropCampaignHeader(view: DropCampaignView, nowMs: Long, onToggle: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val campaign = view.campaign
    val toggle = onToggle?.let { action ->
        val label = stringResource(if (view.expanded) Res.string.drops_collapse else Res.string.drops_expand)
        Modifier
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = label, onClick = action)
            .pointerHoverIcon(PointerIcon.Hand)
    } ?: Modifier
    Row(
        Modifier
            .fillMaxWidth()
            .then(toggle)
            .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(width = 34.dp, height = 45.dp).clip(ArtShape).background(scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            val art = campaign.gameArtUrl ?: campaign.imageUrl
            if (art != null) AsyncImage(model = art, contentDescription = null, modifier = Modifier.size(width = 34.dp, height = 45.dp))
            else Icon(Lucide.Gift, null, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
        }
        val left = timeLeftLabel(campaign.endsAtMs, nowMs)
        val timeTint = if (campaign.endsAtMs - nowMs < URGENT_MS) DropAmber else scheme.onSurfaceVariant
        val game = campaign.gameName?.takeIf { it != campaign.name }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                campaign.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (onToggle != null) {
                CompactMeta(game, left, timeTint)
            } else if (game != null) {
                Text(game, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onToggle == null && left != null) {
            FactPill(text = stringResource(Res.string.drops_ends_in, left), tint = timeTint, icon = Lucide.Timer)
        }
        if (onToggle != null) Chevron(view.expanded)
    }
}

@Composable
private fun CompactMeta(game: String?, left: String?, timeTint: Color) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (game != null) {
            Text(
                game,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        if (left != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(Lucide.Timer, null, Modifier.size(11.dp), tint = timeTint)
                Text(left, style = MaterialTheme.typography.labelSmall, color = timeTint, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Chevron(expanded: Boolean) {
    val turn = animateFloatAsState(if (expanded) 180f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "dropChevron")
    Icon(
        Lucide.ChevronDown,
        null,
        Modifier.size(18.dp).graphicsLayer { rotationZ = turn.value },
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun DropCampaignLinks(detailsUrl: String?, accountLinkUrl: String?) {
    if (detailsUrl == null && accountLinkUrl == null) return
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        detailsUrl?.let { LinkChip(stringResource(Res.string.drops_details), it) }
        accountLinkUrl?.let { LinkChip(stringResource(Res.string.drops_link_account), it) }
    }
}

@Composable
private fun LinkChip(label: String, url: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button) { runCatching { openUrl(url, SettingsState.LinkOpenMode.DEFAULT) } }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(Lucide.ExternalLink, null, Modifier.size(13.dp), tint = scheme.onSurfaceVariant)
        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
    }
}
