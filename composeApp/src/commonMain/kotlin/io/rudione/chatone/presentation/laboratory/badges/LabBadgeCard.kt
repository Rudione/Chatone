package io.rudione.chatone.presentation.laboratory.badges

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.lab_badges_owned
import chatone.composeapp.generated.resources.lab_badges_until
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.laboratory.badges.AvailableBadge
import io.rudione.chatone.domain.laboratory.badges.BadgeCatalog
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.ChevronDown
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.expressive.meshHalo
import io.rudione.chatone.presentation.components.expressive.rememberMeshHalo
import io.rudione.chatone.presentation.text.shortDateTime
import org.jetbrains.compose.resources.stringResource

private val CardShape = RoundedCornerShape(18.dp)
private val ImageShape = RoundedCornerShape(10.dp)
private const val HALO_SETTLE_MS = 2_500L

@Composable
internal fun LabBadgeCard(
    badge: AvailableBadge,
    expanded: Boolean,
    nowMs: Long,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val accent = costAccent(badge.cost)
    val palette = remember(badge.cost) { costPalette(badge.cost) }
    val halo = rememberMeshHalo(active = expanded, settleMillis = HALO_SETTLE_MS)
    val chevron = animateFloatAsState(if (expanded) 180f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "badgeChevron")
    Column(
        modifier
            .fillMaxWidth()
            .meshHalo(halo, palette, spread = 16.dp, cornerRadius = 18.dp, peakAlpha = 0.34f)
            .clip(CardShape)
            .background(scheme.surfaceContainer)
            .animatedBorder(1.dp, CardShape) { accent.copy(alpha = if (expanded) 0.45f else 0.12f) }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onToggle)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(40.dp).clip(ImageShape).background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                badge.imageUrl?.let { AsyncImage(model = it, contentDescription = null, modifier = Modifier.size(32.dp)) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    badge.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                BadgeMeta(badge, nowMs)
            }
            if (badge.owned) OwnedMark()
            Icon(
                Lucide.ChevronDown,
                null,
                Modifier.size(18.dp).graphicsLayer { rotationZ = chevron.value },
                tint = scheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140))
        ) {
            LabBadgeDetails(badge, nowMs, accent)
        }
    }
}

@Composable
private fun BadgeMeta(badge: AvailableBadge, nowMs: Long) {
    val scheme = MaterialTheme.colorScheme
    val soon = BadgeCatalog.endingSoon(badge, nowMs)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        badge.methods.forEach { method ->
            Icon(methodIcon(method), methodText(method), Modifier.size(13.dp), tint = scheme.onSurfaceVariant)
        }
        costText(badge.cost)?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = costAccent(badge.cost), maxLines = 1)
        }
        badge.endsAtMs?.let { ends ->
            Text(
                stringResource(Res.string.lab_badges_until, shortDateTime(ends)),
                style = MaterialTheme.typography.labelSmall,
                color = if (soon) LabAmber else scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OwnedMark() {
    val label = stringResource(Res.string.lab_badges_owned)
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(LabMint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Lucide.Check, label, Modifier.size(13.dp), tint = LabMint)
    }
}
