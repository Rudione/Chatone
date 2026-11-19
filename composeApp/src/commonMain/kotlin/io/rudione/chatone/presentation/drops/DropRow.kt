package io.rudione.chatone.presentation.drops

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_claim
import io.rudione.chatone.domain.drops.DropGoal
import io.rudione.chatone.domain.drops.DropStage
import io.rudione.chatone.domain.drops.DropStatus
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lock
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.chat.drops.DropGold
import io.rudione.chatone.presentation.chat.drops.DropMint
import io.rudione.chatone.presentation.chat.drops.DropRewardImage
import io.rudione.chatone.presentation.components.FitText
import io.rudione.chatone.presentation.components.controlClick
import org.jetbrains.compose.resources.stringResource

private val ClaimInk = Color(0xFF0B1F13)
private val CountShape = RoundedCornerShape(6.dp)

@Composable
internal fun DropRow(
    status: DropStatus,
    progressKnown: Boolean,
    claiming: Boolean,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val stage = status.stage
    val accent = stageColor(stage, scheme.onSurfaceVariant)
    val faded = stage == DropStage.EXPIRED || stage == DropStage.UPCOMING
    val reward = status.drop.rewards.firstOrNull()
    val title = status.drop.rewards.joinToString { it.name }.ifBlank { status.drop.name }
    val kind = reward?.let { rewardKindLabel(it.kind) }
    val requirement = dropRequirement(status, progressKnown)
    val showBar = progressKnown && (stage == DropStage.IN_PROGRESS || (stage == DropStage.LOCKED && status.goal == DropGoal.COLLECT)) &&
        status.total > 0
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (faded) 0.55f else 1f)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box {
            DropRewardImage(reward, accent, 46.dp)
            val extra = status.drop.rewards.size - 1
            if (extra > 0) {
                Text(
                    "+$extra",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .clip(CountShape)
                        .background(scheme.surfaceContainerHighest)
                        .padding(horizontal = 4.dp)
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FitText(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 2,
                minFontSize = 11.sp,
                marquee = false
            )
            Text(
                if (kind != null) "$kind · $requirement" else requirement,
                style = MaterialTheme.typography.labelMedium,
                color = if (stage == DropStage.IN_PROGRESS) scheme.onSurfaceVariant else accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (showBar) {
                DropProgressBar(
                    fraction = status.fraction,
                    color = DropMint,
                    track = scheme.onSurface.copy(alpha = 0.08f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        when (stage) {
            DropStage.CLAIMABLE -> ClaimButton(claiming, onClaim)
            DropStage.CLAIMED -> StageMark(Lucide.Check, DropGold)
            DropStage.LOCKED -> StageMark(Lucide.Lock, scheme.onSurfaceVariant)
            else -> Unit
        }
    }
}

internal fun stageColor(stage: DropStage, neutral: Color): Color = when (stage) {
    DropStage.CLAIMABLE -> DropMint
    DropStage.CLAIMED -> DropGold
    else -> neutral
}

@Composable
private fun StageMark(icon: ImageVector, tint: Color) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = tint)
    }
}

@Composable
private fun ClaimButton(claiming: Boolean, onClaim: () -> Unit) {
    val click = controlClick({ if (!claiming) onClaim() })
    Box(
        Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(DropMint)
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !claiming, role = Role.Button, onClick = click)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp),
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
