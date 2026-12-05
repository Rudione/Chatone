package io.rudione.chatone.presentation.settings.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val SettingsPaneHeaderHeight = 34.dp

private const val FRAME_TINT_ALPHA = 0.55f

@Composable
internal fun settingsFrameTint(): Color =
    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = FRAME_TINT_ALPHA)

internal fun Modifier.settingsFrameEndEdge(color: Color, startAt: Dp = 0.dp): Modifier =
    drawWithContent {
        drawContent()
        val stroke = 1.dp.toPx()
        val top = startAt.toPx().coerceAtMost(size.height)
        drawRect(
            color = color,
            topLeft = Offset(size.width - stroke, top),
            size = Size(stroke, size.height - top)
        )
    }

internal fun Modifier.settingsFrameBottomEdge(color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = 1.dp.toPx()
    drawRect(
        color = color,
        topLeft = Offset(0f, size.height - stroke),
        size = Size(size.width, stroke)
    )
}
