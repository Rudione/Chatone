package io.rudione.chatone.presentation.chat.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_offline
import chatone.composeapp.generated.resources.stream_tooltip_hint
import io.rudione.chatone.data.remote.dto.ChannelData
import org.jetbrains.compose.resources.stringResource

internal val ChannelLiveColor = Color(0xFFE91916)

@Composable
internal fun ChannelStatusDot(
    live: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val offline = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val color by animateColorAsState(
        if (live) ChannelLiveColor else offline,
        tween(STATUS_FADE_MS),
        label = "statusDot"
    )
    val halo by animateFloatAsState(
        if (live) 1f else 0f,
        tween(STATUS_FADE_MS),
        label = "statusHalo"
    )
    Spacer(
        modifier
            .size(size)
            .drawBehind {
                val radius = this.size.minDimension / 2f
                if (halo > 0f) {
                    val reach = radius * HALO_REACH
                    drawCircle(
                        Brush.radialGradient(
                            listOf(color.copy(alpha = HALO_ALPHA * halo), Color.Transparent),
                            center = center,
                            radius = reach
                        ),
                        radius = reach
                    )
                }
                drawCircle(color, radius)
            }
    )
}

@Composable
internal fun ChannelStatusBadge(
    liveStream: ChannelData?,
    dotSize: Dp,
    targetWidth: Dp,
    modifier: Modifier = Modifier
) {
    val offlineLabel = stringResource(Res.string.chat_offline)
    PrefetchStreamPreview(liveStream)
    val target: @Composable () -> Unit = {
        Box(
            modifier = modifier
                .width(targetWidth)
                .semantics { if (liveStream == null) contentDescription = offlineLabel },
            contentAlignment = Alignment.Center
        ) {
            ChannelStatusDot(live = liveStream != null, size = dotSize)
        }
    }
    if (liveStream == null) {
        LiquidGlassTooltipBox(tooltip = offlineLabel, content = target)
    } else {
        LiquidGlassRichTooltipBox(
            tooltipContent = {
                StreamInfoContent(
                    liveStream = liveStream,
                    showPreview = true,
                    footer = stringResource(Res.string.stream_tooltip_hint),
                    modifier = Modifier.width(StreamTooltipWidth)
                )
            },
            content = target
        )
    }
}

private val StreamTooltipWidth = 280.dp
private const val STATUS_FADE_MS = 240
private const val HALO_REACH = 2.4f
private const val HALO_ALPHA = 0.42f
