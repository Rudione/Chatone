package io.rudione.chatone.presentation.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.rudione.chatone.presentation.components.shrinkToFit
import io.rudione.chatone.util.icons.TwitchPointsIcon

private val GlyphShape = RoundedCornerShape(6.dp)

@Composable
internal fun RewardGlyph(imageUrl: String?, backgroundColor: Long?, accent: Color, size: Dp) {
    if (!imageUrl.isNullOrBlank()) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            modifier = Modifier
                .size(size + 4.dp)
                .clip(GlyphShape)
                .background(backgroundColor?.let(::Color) ?: accent)
                .padding(2.dp)
        )
    } else {
        Icon(TwitchPointsIcon, contentDescription = null, tint = accent, modifier = Modifier.size(size))
    }
}

@Composable
internal fun RewardCostPill(cost: String, pointsIconUrl: String?, accent: Color, fontSize: Float, minScale: Float = 1f) {
    val style = remember(fontSize, accent) {
        TextStyle(fontSize = (fontSize * 0.85f).sp, fontWeight = FontWeight.Bold, color = accent)
    }
    Row(
        modifier = Modifier
            .shrinkToFit(minScale)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CurrencyIcon("POINTS", pointsIconUrl, size = (fontSize * 0.95f).toInt(), tint = accent)
        Text(cost, style = style, maxLines = 1, softWrap = false)
    }
}
