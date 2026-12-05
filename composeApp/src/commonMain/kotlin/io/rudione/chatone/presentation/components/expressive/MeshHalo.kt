package io.rudione.chatone.presentation.components.expressive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private const val TWO_PI = (2 * PI).toFloat()
private const val HALO_ROWS = 2
private const val HALO_COLUMNS = 6
private const val FADE_IN_SECONDS = 0.4f
private const val FADE_OUT_SECONDS = 1f

@Stable
class MeshHaloState internal constructor() {
    internal var energy by mutableFloatStateOf(0f)
    internal var phase by mutableFloatStateOf(0f)
}

@Composable
fun rememberMeshHalo(active: Boolean, settleMillis: Long = Long.MAX_VALUE): MeshHaloState {
    val state = remember { MeshHaloState() }
    val moving = LocalControlMotion.current != ControlMotion.Reduced
    LaunchedEffect(active, moving, settleMillis) {
        if (!active && state.energy <= 0f) return@LaunchedEffect
        val began = withFrameNanos { it }
        var last = began
        while (true) {
            val running = withFrameNanos { now ->
                val seconds = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                last = now
                val target = if (active) 1f else 0f
                val speed = if (active) FADE_IN_SECONDS else FADE_OUT_SECONDS
                state.energy += (target - state.energy) * (1f - exp(-seconds * 3f / speed))
                if (active && state.energy > 0.995f) state.energy = 1f
                if (!active && state.energy < 0.004f) state.energy = 0f
                if (moving) state.phase = (state.phase + seconds * TWO_PI / 2.8f) % (TWO_PI * 3f)
                val settled = (now - began) / 1_000_000L >= settleMillis && state.energy >= 1f
                if (active) !settled else state.energy > 0f
            }
            if (!running) break
        }
    }
    return state
}

fun Modifier.meshHalo(
    state: MeshHaloState,
    palette: List<Color>,
    spread: Dp,
    cornerRadius: Dp,
    peakAlpha: Float = 0.55f
): Modifier = graphicsLayer {}.drawWithCache {
    val reach = spread.toPx()
    val radius = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
    val area = Rect(-reach, -reach, size.width + reach, size.height + reach)
    val falloff = RoundRectFalloff(size.width, size.height, radius, reach)
    val mesh = MeshGradient(rows = HALO_ROWS, columns = HALO_COLUMNS, subdivisions = 4)
    val colors = palette.ifEmpty { listOf(Color.White) }
    onDrawBehind {
        val energy = state.energy
        if (energy <= 0.004f || !mesh.isSupported) return@onDrawBehind
        val phase = state.phase
        for (row in 0..HALO_ROWS) {
            for (column in 0..HALO_COLUMNS) {
                val interior = column in 1 until HALO_COLUMNS
                val sway = if (interior) {
                    (sin(phase + column * 1.3f) * 0.6f + sin(phase * 0.67f + row * 2.1f) * 0.4f) * 0.35f / HALO_COLUMNS
                } else 0f
                val color = colors[(column + row * 2) % colors.size]
                mesh.setVertex(row, column, Offset(column.toFloat() / HALO_COLUMNS + sway, row.toFloat() / HALO_ROWS), color)
            }
        }
        with(mesh) { drawMesh(area, (peakAlpha * energy).coerceIn(0f, 1f), falloff) }
    }
}

internal class RoundRectFalloff(
    width: Float,
    height: Float,
    private val radius: Float,
    private val reach: Float
) : MeshCoverage {
    private val centerX = width / 2f
    private val centerY = height / 2f
    private val innerHalfWidth = (width / 2f - radius).coerceAtLeast(0f)
    private val innerHalfHeight = (height / 2f - radius).coerceAtLeast(0f)

    override fun at(x: Float, y: Float): Float {
        val dx = max(abs(x - centerX) - innerHalfWidth, 0f)
        val dy = max(abs(y - centerY) - innerHalfHeight, 0f)
        val distance = sqrt(dx * dx + dy * dy) - radius
        if (distance <= 0f) return 1f
        val t = (1f - distance / reach).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t) * t
    }
}
