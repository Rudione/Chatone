package io.rudione.chatone.presentation.components.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.model.PlatformId

@Composable
internal fun PlatformMark(
    platform: PlatformId,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = platformColor(platform)
) {
    val glyph = PlatformGlyphs.of(platform)
    if (glyph != null) {
        Icon(glyph, contentDescription = platformName(platform), modifier = modifier.size(size), tint = tint)
    } else {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Text(
                platform.value.take(1).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = tint
            )
        }
    }
}

internal fun platformColor(platform: PlatformId): Color = when (platform) {
    PlatformId.Twitch -> Color(0xFF9146FF)
    PlatformId.Kick -> Color(0xFF53FC18)
    PlatformId.YouTube -> Color(0xFFFF3B30)
    PlatformId.TikTok -> Color(0xFFFE2C55)
    else -> Color(0xFF9E9E9E)
}

internal fun platformName(platform: PlatformId): String = when (platform) {
    PlatformId.Twitch -> "Twitch"
    PlatformId.Kick -> "Kick"
    PlatformId.YouTube -> "YouTube"
    PlatformId.TikTok -> "TikTok"
    else -> platform.value
}
