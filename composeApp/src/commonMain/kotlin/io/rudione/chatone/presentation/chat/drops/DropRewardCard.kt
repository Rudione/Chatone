package io.rudione.chatone.presentation.chat.drops

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_claim
import chatone.composeapp.generated.resources.drops_popup_earned
import chatone.composeapp.generated.resources.drops_popup_hide
import chatone.composeapp.generated.resources.drops_popup_ready
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.drops.DropReward
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.FitText
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.expressive.meshHalo
import io.rudione.chatone.presentation.components.expressive.rememberMeshHalo
import org.jetbrains.compose.resources.stringResource

private val CardShape = RoundedCornerShape(18.dp)
private val ImageShape = RoundedCornerShape(12.dp)
private val ClaimInk = Color(0xFF0B1F13)

@Composable
internal fun DropRewardCard(notice: DropNotice, onClaim: () -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val accent = dropAccent(notice.ready)
    val palette = remember(notice.ready) { dropPalette(notice.ready) }
    val halo = rememberMeshHalo(active = notice.popupVisible)
    val reward = notice.event.rewards.firstOrNull()
    Row(
        Modifier
            .widthIn(max = 400.dp)
            .meshHalo(halo, palette, spread = 22.dp, cornerRadius = 18.dp, peakAlpha = 0.42f)
            .clip(CardShape)
            .background(scheme.surfaceContainerHigh)
            .animatedBorder(1.dp, CardShape) { accent.copy(alpha = 0.4f) }
            .padding(start = 10.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DropRewardImage(reward, accent, 44.dp)
        Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                stringResource(if (notice.ready) Res.string.drops_popup_ready else Res.string.drops_popup_earned),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            FitText(
                reward?.name?.ifBlank { null } ?: notice.event.campaignName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 2,
                minFontSize = 11.sp,
                marquee = false
            )
            if (reward != null && notice.event.campaignName.isNotBlank()) {
                Text(
                    notice.event.campaignName,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (notice.ready) {
                Spacer(Modifier.height(4.dp))
                ClaimPill(notice.claiming, onClaim)
            }
        }
        CloseButton(onDismiss)
    }
}

@Composable
internal fun DropRewardImage(reward: DropReward?, accent: Color, size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(ImageShape)
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        val url = reward?.imageUrl
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, modifier = Modifier.size(size - 6.dp))
        } else {
            Icon(Lucide.Gift, null, Modifier.size(size * 0.5f), tint = accent)
        }
    }
}

@Composable
private fun ClaimPill(claiming: Boolean, onClaim: () -> Unit) {
    val click = controlClick({ if (!claiming) onClaim() })
    Box(
        Modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(DropMint)
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !claiming, role = Role.Button, onClick = click)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (claiming) {
            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = ClaimInk)
        } else {
            Text(
                stringResource(Res.string.drops_claim),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = ClaimInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CloseButton(onDismiss: () -> Unit) {
    val click = controlClick(onDismiss)
    val label = stringResource(Res.string.drops_popup_hide)
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = label, onClick = click)
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        Icon(Lucide.X, label, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
