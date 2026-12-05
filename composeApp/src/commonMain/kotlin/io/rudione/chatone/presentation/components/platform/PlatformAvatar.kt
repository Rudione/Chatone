package io.rudione.chatone.presentation.components.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.model.PlatformId

@Composable
internal fun PlatformAvatar(
    url: String?,
    label: String,
    platform: PlatformId?,
    size: Dp,
    modifier: Modifier = Modifier,
    ringColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val brand = platform?.let { platformColor(it) }
    Box(modifier.size(size)) {
        val image = url?.takeIf { it.startsWith("https://") }
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .background((brand ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    alpha = if (dimmed) 0.55f else 1f,
                    modifier = Modifier.size(size).clip(CircleShape)
                )
            } else {
                Text(
                    label.trim().take(1).uppercase().ifEmpty { "?" },
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = brand ?: MaterialTheme.colorScheme.primary
                )
            }
        }
        if (platform != null) PlatformCornerBadge(platform, avatarSize = size, ringColor = ringColor)
    }
}

@Composable
internal fun BoxScope.PlatformCornerBadge(
    platform: PlatformId,
    avatarSize: Dp,
    ringColor: Color,
    corner: Alignment = Alignment.BottomEnd,
    badgeSize: Dp = (avatarSize * BADGE_RATIO).coerceIn(MIN_BADGE, MAX_BADGE)
) {
    val brand = platformColor(platform)
    val glyphTint = remember(brand) { if (brand.luminance() > 0.5f) Color(0xFF0B0B0F) else Color.White }
    val shift = badgeSize * BADGE_OVERHANG
    Box(
        Modifier
            .align(corner)
            .offset(x = if (corner == Alignment.BottomStart || corner == Alignment.TopStart) -shift else shift, y = shift)
            .size(badgeSize)
            .border(1.5.dp, ringColor, CircleShape)
            .padding(1.5.dp)
            .clip(CircleShape)
            .background(brand),
        contentAlignment = Alignment.Center
    ) {
        PlatformMark(platform, size = badgeSize * 0.62f, tint = glyphTint)
    }
}

private const val BADGE_RATIO = 0.42f
private const val BADGE_OVERHANG = 0.18f
private val MIN_BADGE = 12.dp
private val MAX_BADGE = 22.dp
