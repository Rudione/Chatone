package io.rudione.chatone.presentation.components.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.presentation.components.platform.PlatformCornerBadge
import io.rudione.chatone.presentation.theme.ChatoneTheme

@Composable
internal fun ChannelAvatar(
    imageUrl: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    shape: Shape = CircleShape,
    live: Boolean = false,
    platform: PlatformId? = null,
    ringColor: Color = MaterialTheme.colorScheme.surface
) {
    Box(modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl.isNotEmpty()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Text(
                    text = name.take(INITIALS).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (live) {
            val dot = (size * LIVE_DOT_RATIO).coerceIn(MIN_DOT, MAX_DOT)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 1.dp, y = (-1).dp)
                    .size(dot)
                    .zIndex(1f)
                    .clip(CircleShape)
                    .background(ChatoneTheme.extraColors.live)
                    .border(1.5.dp, ringColor, CircleShape)
            )
        }
        if (platform != null) {
            PlatformCornerBadge(
                platform = platform,
                avatarSize = size,
                ringColor = ringColor,
                corner = Alignment.BottomStart
            )
        }
    }
}

private const val INITIALS = 2
private const val LIVE_DOT_RATIO = 0.28f
private val MIN_DOT = 7.dp
private val MAX_DOT = 11.dp
