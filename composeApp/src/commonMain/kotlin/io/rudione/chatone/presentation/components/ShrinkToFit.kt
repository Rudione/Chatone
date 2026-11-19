package io.rudione.chatone.presentation.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

fun Modifier.shrinkToFit(minScale: Float): Modifier = layout { measurable, constraints ->
    val natural = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val limit = constraints.maxWidth
    val scale = if (!constraints.hasBoundedWidth || natural.width <= limit || natural.width == 0) 1f
    else (limit.toFloat() / natural.width).coerceIn(minScale.coerceIn(0.1f, 1f), 1f)
    if (scale >= 1f) {
        val width = natural.width.coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, natural.height) { natural.placeRelative(0, 0) }
    } else {
        val width = (natural.width * scale).roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (natural.height * scale).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            natural.placeRelativeWithLayer((width - natural.width) / 2, (height - natural.height) / 2) {
                scaleX = scale
                scaleY = scale
            }
        }
    }
}
