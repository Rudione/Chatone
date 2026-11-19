package io.rudione.chatone.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun AdaptiveColumns(
    minColumnWidth: Dp,
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 0.dp,
    verticalGap: Dp = 0.dp,
    maxColumns: Int = Int.MAX_VALUE,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        val gapX = horizontalGap.roundToPx()
        val gapY = verticalGap.roundToPx()
        val bounded = constraints.hasBoundedWidth
        val columns = if (!bounded) 1 else {
            ((constraints.maxWidth + gapX) / (minColumnWidth.roundToPx() + gapX).coerceAtLeast(1))
                .coerceIn(1, maxColumns.coerceAtLeast(1))
                .coerceAtMost(measurables.size)
        }
        val cell = if (bounded) ((constraints.maxWidth - gapX * (columns - 1)) / columns).coerceAtLeast(0) else 0
        val placeables = measurables.map { measurable ->
            measurable.measure(if (bounded) Constraints.fixedWidth(cell) else Constraints())
        }
        val rows = placeables.chunked(columns)
        val heights = rows.map { row -> row.maxOf { it.height } }
        val width = if (bounded) constraints.maxWidth else placeables.maxOf { it.width }
        val height = heights.sum() + gapY * (rows.size - 1)
        layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            rows.forEachIndexed { index, row ->
                row.forEachIndexed { column, placeable -> placeable.placeRelative(column * (cell + gapX), y) }
                y += heights[index] + gapY
            }
        }
    }
}
