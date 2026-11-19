package io.rudione.chatone.presentation.drops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_available
import io.rudione.chatone.presentation.chat.drops.DropRewardImage
import org.jetbrains.compose.resources.pluralStringResource

private const val MAX_THUMBS = 4

@Composable
internal fun DropRewardStrip(view: DropCampaignView) {
    val rewards = remember(view.drops) {
        view.drops.mapNotNull { it.drop.rewards.firstOrNull() }.distinctBy { it.imageUrl ?: it.id }
    }
    if (rewards.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            rewards.take(MAX_THUMBS).forEach { DropRewardImage(it, scheme.onSurfaceVariant, 30.dp) }
            val extra = rewards.size - MAX_THUMBS
            if (extra > 0) {
                Text(
                    "+$extra",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Text(
            pluralStringResource(Res.plurals.drops_available, view.left, view.left),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
