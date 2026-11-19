package io.rudione.chatone.presentation.drops

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.chat.drops.DropGold
import io.rudione.chatone.presentation.chat.drops.DropMint
import io.rudione.chatone.presentation.components.AdaptiveColumns
import io.rudione.chatone.presentation.components.animatedBorder

private val CardShape = RoundedCornerShape(20.dp)
private val DropColumnWidth = 300.dp

@Composable
internal fun DropCampaignCard(
    view: DropCampaignView,
    nowMs: Long,
    claiming: Set<String>,
    onClaim: (String) -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val edge = when {
        view.claimable > 0 -> DropMint.copy(alpha = 0.45f)
        view.section == DropSection.JOINED -> DropGold.copy(alpha = 0.22f)
        else -> scheme.outlineVariant.copy(alpha = 0.25f)
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(scheme.surfaceContainer)
            .animatedBorder(1.dp, CardShape) { edge }
            .padding(vertical = 6.dp)
    ) {
        DropCampaignHeader(view, nowMs, onToggle = if (view.collapsible) onToggle else null)
        if (view.collapsible) CollapsibleBody(view, claiming, onClaim) else CampaignBody(view, claiming, onClaim)
    }
}

@Composable
private fun CollapsibleBody(view: DropCampaignView, claiming: Set<String>, onClaim: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = !view.expanded,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(120))
        ) {
            DropRewardStrip(view)
        }
        AnimatedVisibility(
            visible = view.expanded,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140))
        ) {
            CampaignBody(view, claiming, onClaim)
        }
    }
}

@Composable
private fun CampaignBody(view: DropCampaignView, claiming: Set<String>, onClaim: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        when {
            view.drops.isNotEmpty() -> AdaptiveColumns(minColumnWidth = DropColumnWidth, modifier = Modifier.fillMaxWidth()) {
                view.drops.forEach { status ->
                    key(status.drop.id) {
                        DropRow(
                            status = status,
                            progressKnown = view.progressKnown,
                            claiming = status.drop.id in claiming,
                            onClaim = { onClaim(status.drop.id) }
                        )
                    }
                }
            }
            view.fetching -> Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = DropGold)
            }
        }
        DropCampaignLinks(view.campaign.detailsUrl, view.campaign.accountLinkUrl)
    }
}
