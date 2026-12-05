package io.rudione.chatone.presentation.stream.ambient

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import io.rudione.chatone.presentation.components.expressive.MeshGradient
import io.rudione.chatone.presentation.components.expressive.RoundRectFalloff
import io.rudione.chatone.util.system.isVertexMeshSupported
import kotlin.math.floor

private const val GRID = 4
private const val EDGE_SOFTNESS = 0.08f

internal fun Modifier.ambientVideoHalo(
    ambience: StreamAmbience,
    darkBackground: Boolean,
    spread: Dp,
    cornerRadius: Dp
): Modifier = if (isVertexMeshSupported) ambientMeshHalo(ambience, darkBackground, spread, cornerRadius)
else ambientHalo(ambience, darkBackground, spread)

private fun Modifier.ambientMeshHalo(
    ambience: StreamAmbience,
    darkBackground: Boolean,
    spread: Dp,
    cornerRadius: Dp
): Modifier = drawWithCache {
    val reach = spread.toPx()
    val width = size.width
    val height = size.height
    val radius = cornerRadius.toPx().coerceAtMost(minOf(width, height) / 2f)
    val area = Rect(-reach, -reach, width + reach, height + reach)
    val falloff = RoundRectFalloff(width, height, radius, reach)
    val mesh = MeshGradient(rows = GRID, columns = GRID, subdivisions = 4)
    val blendMode = if (darkBackground) BlendMode.Screen else BlendMode.Multiply
    onDrawBehind {
        val intensity = ambience.visibleIntensity()
        if (intensity <= 0f || reach <= 0f || width <= 0f || height <= 0f) return@onDrawBehind
        val left = ambience.glowColors(AmbientEdge.LEFT, 1f, darkBackground)
        val right = ambience.glowColors(AmbientEdge.RIGHT, 1f, darkBackground)
        val top = ambience.glowColors(AmbientEdge.TOP, 1f, darkBackground)
        val bottom = ambience.glowColors(AmbientEdge.BOTTOM, 1f, darkBackground)
        for (row in 0..GRID) {
            for (column in 0..GRID) {
                val u = column.toFloat() / GRID
                val v = row.toFloat() / GRID
                val fx = ((area.left + u * area.width) / width).coerceIn(0f, 1f)
                val fy = ((area.top + v * area.height) / height).coerceIn(0f, 1f)
                val color = blend(
                    sample(left, fy) to fx,
                    sample(right, fy) to 1f - fx,
                    sample(top, fx) to fy,
                    sample(bottom, fx) to 1f - fy
                )
                mesh.setVertex(row, column, Offset(u, v), color)
            }
        }
        with(mesh) { drawMesh(area, intensity, falloff, blendMode) }
    }
}

private fun sample(stops: List<Color>, fraction: Float): Color {
    if (stops.isEmpty()) return Color.Transparent
    val position = (fraction * stops.size - 0.5f).coerceIn(0f, (stops.size - 1).toFloat())
    val index = floor(position).toInt()
    val next = (index + 1).coerceAtMost(stops.lastIndex)
    return lerp(stops[index], stops[next], position - index)
}

private fun blend(vararg sides: Pair<Color, Float>): Color {
    var red = 0f
    var green = 0f
    var blue = 0f
    var alpha = 0f
    var total = 0f
    sides.forEach { (color, distance) ->
        val reachWeight = 1f / (distance + EDGE_SOFTNESS)
        val weight = reachWeight * reachWeight
        red += color.red * weight
        green += color.green * weight
        blue += color.blue * weight
        alpha += color.alpha * weight
        total += weight
    }
    if (total <= 0f) return Color.Transparent
    return Color(red / total, green / total, blue / total, (alpha / total).coerceIn(0f, 1f))
}
