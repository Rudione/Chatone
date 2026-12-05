package io.rudione.chatone.presentation.chat.components.tools

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.main_channel_badges_bits
import chatone.composeapp.generated.resources.points_balance_description
import chatone.composeapp.generated.resources.ui_refresh
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.RefreshCw
import io.rudione.chatone.presentation.chat.components.CurrencyIcon
import io.rudione.chatone.presentation.chat.components.LiquidGlassTooltipBox
import io.rudione.chatone.presentation.chat.components.TopBarPoints
import io.rudione.chatone.presentation.chat.points.PointsButton
import io.rudione.chatone.presentation.chat.points.claimLabel
import io.rudione.chatone.presentation.chat.points.pointsGainBurst
import io.rudione.chatone.presentation.components.TactileIconButton
import io.rudione.chatone.util.format.groupedNumber
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ChatRefreshButton(buttonSize: Dp, iconSize: Dp, onRefresh: () -> Unit) {
    var spinning by remember { mutableStateOf(false) }
    val rotation = animateFloatAsState(
        targetValue = if (spinning) FULL_TURN else 0f,
        animationSpec = tween(SPIN_MS),
        finishedListener = { spinning = false }
    )
    TactileIconButton(
        onClick = {
            spinning = true
            onRefresh()
        },
        size = buttonSize
    ) { tint ->
        Icon(
            Lucide.RefreshCw,
            contentDescription = stringResource(Res.string.ui_refresh),
            tint = tint,
            modifier = Modifier.size(iconSize).graphicsLayer { rotationZ = rotation.value }
        )
    }
}

@Composable
internal fun ChatPointsButton(
    points: TopBarPoints,
    buttonSize: Dp,
    iconSize: Dp,
    onOpen: () -> Unit
) {
    PointsBalanceTooltipBox(points = points) {
        Box(
            modifier = Modifier
                .zIndex(1f)
                .pointsGainBurst(
                    gain = points.gain,
                    color = MaterialTheme.colorScheme.primary,
                    textStyle = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    )
                )
        ) {
            PointsButton(
                claim = points.claim,
                claiming = points.claiming,
                gainSeq = points.gain?.seq?.toInt() ?: 0,
                size = buttonSize,
                iconSize = iconSize,
                contentDescription = stringResource(Res.string.main_channel_badges_bits),
                onOpen = onOpen,
                onClaim = points.onClaim,
                drop = points.drop,
                onDropTap = points.onDropTap
            )
        }
    }
}

@Composable
private fun PointsBalanceTooltipBox(points: TopBarPoints, content: @Composable () -> Unit) {
    val fallback = stringResource(Res.string.main_channel_badges_bits)
    LiquidGlassTooltipBox(
        tooltipContent = {
            LaunchedEffect(Unit) { points.onWanted() }
            val balance = points.balance
            val claim = points.claim
            Column {
                if (claim != null) {
                    Text(
                        text = claimLabel(claim),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (balance == null) {
                    if (claim == null) {
                        Text(
                            text = fallback,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    val formatted = groupedNumber(balance)
                    val description =
                        stringResource(Res.string.points_balance_description, formatted)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) {
                            contentDescription = description
                        }
                    ) {
                        CurrencyIcon(
                            "POINTS",
                            points.iconUrl,
                            size = 14,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        content = content
    )
}

private const val FULL_TURN = 360f
private const val SPIN_MS = 500
