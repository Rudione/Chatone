package io.rudione.chatone.presentation.chat.points

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.rudione.chatone.data.remote.dto.PredictionData
import io.rudione.chatone.domain.points.WatchStreak
import io.rudione.chatone.presentation.drops.DropsEntryTile
import io.rudione.chatone.presentation.drops.DropsShortcut
import io.rudione.chatone.presentation.points.WatchStreakCard
import io.rudione.chatone.presentation.rewardqueue.RewardQueueEntryTile
import io.rudione.chatone.presentation.rewardqueue.RewardQueueShortcut

private val TiledMinWidth = 320.dp
private val TileGap = 6.dp

@Immutable
data class PointsSheetExtras(
    val hiddenPrediction: PredictionData? = null,
    val onShowPrediction: () -> Unit = {},
    val autoClaim: Boolean = false,
    val onAutoClaimChange: (Boolean) -> Unit = {},
    val rewardQueue: RewardQueueShortcut? = null,
    val drops: DropsShortcut? = null
)

@Composable
internal fun PointsSheetExtrasBlock(extras: PointsSheetExtras, streak: WatchStreak?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        val drops = extras.drops
        val tiled = drops != null && maxWidth >= TiledMinWidth
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            if (tiled) {
                extras.rewardQueue?.let { RewardQueueEntryTile(it) }
            } else {
                StackedShortcuts(drops, extras.rewardQueue)
            }
            extras.hiddenPrediction?.let { HiddenPredictionCard(it, extras.onShowPrediction) }
            if (tiled && drops != null) {
                TiledRow(drops, extras, streak)
            } else {
                AutoClaimRow(extras.autoClaim, extras.onAutoClaimChange)
                streak?.let { WatchStreakCard(it) }
            }
        }
    }
}

@Composable
private fun TiledRow(drops: DropsShortcut, extras: PointsSheetExtras, streak: WatchStreak?) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(TileGap)
    ) {
        DropsEntryTile(drops, Modifier.width(72.dp).fillMaxHeight(), showLabel = streak != null)
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            AutoClaimRow(extras.autoClaim, extras.onAutoClaimChange, Modifier.weight(1f))
            streak?.let { WatchStreakCard(it) }
        }
    }
}

@Composable
private fun StackedShortcuts(drops: DropsShortcut?, rewardQueue: RewardQueueShortcut?) {
    if (drops == null && rewardQueue == null) return
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(TileGap)
    ) {
        drops?.let { DropsEntryTile(it, Modifier.fillMaxHeight()) }
        rewardQueue?.let { RewardQueueEntryTile(it, Modifier.weight(1f)) }
    }
}
