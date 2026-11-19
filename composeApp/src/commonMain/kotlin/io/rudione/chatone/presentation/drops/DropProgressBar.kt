package io.rudione.chatone.presentation.drops

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion

@Composable
internal fun DropProgressBar(
    fraction: Float,
    color: Color,
    track: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val still = LocalControlMotion.current == ControlMotion.Reduced
    val shown = remember { Animatable(fraction.coerceIn(0f, 1f)) }
    LaunchedEffect(fraction, still) {
        val target = fraction.coerceIn(0f, 1f)
        if (still) shown.snapTo(target)
        else shown.animateTo(target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow))
    }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {}
            .drawWithCache {
                val radius = CornerRadius(size.height / 2f)
                val fill = Brush.horizontalGradient(listOf(color.copy(alpha = 0.75f), color))
                onDrawBehind {
                    drawRoundRect(track, cornerRadius = radius)
                    val width = size.width * shown.value
                    if (width > 0f) {
                        drawRoundRect(fill, size = Size(width.coerceAtLeast(size.height), size.height), cornerRadius = radius)
                    }
                }
            }
    )
}
