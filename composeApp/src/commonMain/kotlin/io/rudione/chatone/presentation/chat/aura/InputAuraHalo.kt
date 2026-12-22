package io.rudione.chatone.presentation.chat.aura

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.expressive.MeshGradient
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val PEAK_ALPHA = 0.5f
private const val SLOWMODE_ALPHA = 0.2f
private const val RISE_SECONDS = 0.16f
private const val DECAY_SECONDS = 1.7f
private const val MAX_CHARGE = 2.4f
private const val PULSE_DEPTH = 0.32f
private const val PALETTE_BLEND_SECONDS = 0.55f
private const val SETTLED_STEP_MS = 100L
private const val RESUMED = -1L
private const val TWO_PI = (2 * PI).toFloat()
private const val CONTROL_COLUMNS = 8
private const val CONTROL_ROWS = 2

@Stable
internal class InputAuraState {
    internal var charge by mutableFloatStateOf(0f)
    internal var energy by mutableFloatStateOf(0f)
    internal var pulse by mutableFloatStateOf(0f)
    internal var drift by mutableFloatStateOf(0f)
    internal var blend by mutableFloatStateOf(1f)
    internal var from by mutableStateOf(emptyList<Color>())
    internal var to by mutableStateOf(emptyList<Color>())
    internal var slowmode by mutableFloatStateOf(0f)
    internal var slowmodeTint by mutableStateOf(Color.Transparent)
    internal var moving = true

    internal fun impulse(strength: Float, palette: List<Color>) {
        charge = min(MAX_CHARGE, charge + strength * (1f - charge / (MAX_CHARGE * 1.6f)))
        if (palette != to) {
            from = if (blend < 1f || to.isEmpty()) palette else to
            to = palette
            blend = if (from == to) 1f else 0f
        }
    }

    internal fun advance(seconds: Float) {
        charge *= exp(-seconds / DECAY_SECONDS)
        energy += (charge - energy) * (1f - exp(-seconds / RISE_SECONDS))
        if (energy < 0.002f && charge < 0.002f) {
            energy = 0f
            charge = 0f
        }
        val speed = 0.55f + 0.45f * min(energy, 2f)
        if (moving) {
            pulse = (pulse + seconds * TWO_PI * speed) % TWO_PI
            drift = (drift + seconds * 0.35f) % TWO_PI
        }
        if (blend < 1f) blend = min(1f, blend + seconds / PALETTE_BLEND_SECONDS)
    }

    internal val settled: Boolean get() = charge == 0f && energy == 0f && blend >= 1f

    internal val active: Boolean get() = charge > 0.002f || energy > 0.002f || slowmode > 0.002f || blend < 1f

    internal fun alpha(): Float {
        val glow = 1f - exp(-1.6f * energy)
        val depth = PULSE_DEPTH * ((energy - 0.45f) / 0.9f).coerceIn(0f, 1f)
        val event = PEAK_ALPHA * glow * (1f + depth * sin(pulse))
        return max(event, slowmode * SLOWMODE_ALPHA)
    }

    internal fun colorAt(index: Int): Color {
        if (energy < 0.004f && slowmode > 0f) return slowmodeTint
        val target = to.ifEmpty { listOf(slowmodeTint) }
        val color = target[index.mod(target.size)]
        if (blend >= 1f || from.isEmpty()) return color
        return lerp(from[index.mod(from.size)], color, blend)
    }
}

@Composable
internal fun rememberInputAuraState(
    aura: InputAura?,
    slowmodeActive: Boolean,
    slowmodeFraction: () -> Float,
    slowmodeColor: Color
): InputAuraState {
    val state = remember { InputAuraState() }
    val primary = MaterialTheme.colorScheme.primary
    val reduced = LocalControlMotion.current == ControlMotion.Reduced
    val fraction by rememberUpdatedState(slowmodeFraction)
    val slowActive by rememberUpdatedState(slowmodeActive)
    state.moving = !reduced
    state.slowmodeTint = slowmodeColor
    LaunchedEffect(aura?.startedAtMs) {
        val event = aura ?: return@LaunchedEffect
        state.impulse(event.strength, paletteOf(event.kind, primary))
    }
    LaunchedEffect(state) {
        while (true) {
            snapshotFlow { state.active || slowActive }.filter { it }.first()
            var last = RESUMED
            while (state.active || slowActive) {
                withFrameNanos { now ->
                    val seconds = if (last == RESUMED) 0f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    last = now
                    state.slowmode = if (slowActive) (1f - fraction()).coerceIn(0f, 1f) else 0f
                    state.advance(seconds)
                }
                if (state.settled) {
                    withTimeoutOrNull(SETTLED_STEP_MS) { snapshotFlow { state.settled }.first { !it } }
                    last = RESUMED
                }
            }
        }
    }
    return state
}

internal fun Modifier.inputAura(state: InputAuraState, spread: Dp, shapes: (Size) -> List<RoundRect>): Modifier =
    graphicsLayer {}.drawWithCache {
        val reach = spread.toPx()
        val rects = shapes(size).filter { it.width > 0f && it.height > 0f }
        val bounds = rects.fold<RoundRect, Rect?>(null) { acc, rect ->
            val box = Rect(rect.left, rect.top, rect.right, rect.bottom)
            acc?.let { Rect(min(it.left, box.left), min(it.top, box.top), max(it.right, box.right), max(it.bottom, box.bottom)) } ?: box
        }
        val area = bounds?.let { Rect(it.left - reach - 1f, it.top - reach - 1f, it.right + reach + 1f, it.bottom + reach + 1f) }
        val mask = GlowMask(rects, reach)
        val mesh = MeshGradient(rows = CONTROL_ROWS, columns = CONTROL_COLUMNS, subdivisions = 4)
        val layer = Paint()
        onDrawBehind {
            if (area == null) return@onDrawBehind
            val alpha = state.alpha()
            if (alpha <= 0.004f || !mesh.isSupported) return@onDrawBehind
            val drift = state.drift
            for (row in 0..CONTROL_ROWS) {
                for (column in 0..CONTROL_COLUMNS) {
                    val interior = column in 1 until CONTROL_COLUMNS
                    val sway = if (interior) sin(drift * 2f + column * 1.4f) * 0.32f / CONTROL_COLUMNS else 0f
                    val weight = when (row) {
                        0 -> 1f
                        CONTROL_ROWS -> 0.72f
                        else -> 0.86f
                    }
                    mesh.setVertex(
                        row,
                        column,
                        Offset(column.toFloat() / CONTROL_COLUMNS + sway, row.toFloat() / CONTROL_ROWS),
                        state.colorAt(column + row).copy(alpha = weight)
                    )
                }
            }
            layer.alpha = alpha.coerceIn(0f, 1f)
            drawIntoCanvas { canvas ->
                canvas.saveLayer(area, layer)
                mask.draw(this)
                with(mesh) { drawMesh(area, 1f, blendMode = BlendMode.SrcIn) }
                canvas.restore()
            }
        }
    }

private class GlowMask(rects: List<RoundRect>, reach: Float) {
    private val rings: List<Pair<Path, Float>>
    private val cores: List<Path>
    private val width = reach / RINGS + 0.75f

    init {
        val step = reach / RINGS
        rings = rects.flatMap { rect ->
            List(RINGS) { index ->
                val distance = step * (index + 0.5f)
                val t = 1f - distance / reach
                Path().apply { addRoundRect(rect.inflate(distance)) } to t * t * t * (t * (t * 6f - 15f) + 10f)
            }
        }
        cores = rects.map { Path().apply { addRoundRect(it) } }
    }

    fun draw(scope: DrawScope) {
        val stroke = Stroke(width)
        rings.forEach { (path, alpha) -> scope.drawPath(path, Color.White.copy(alpha = alpha), style = stroke) }
        cores.forEach { scope.drawPath(it, Color.White.copy(alpha = CORE_ALPHA)) }
    }

    private fun RoundRect.inflate(by: Float): RoundRect = RoundRect(
        left = left - by,
        top = top - by,
        right = right + by,
        bottom = bottom + by,
        topLeftCornerRadius = CornerRadius(topLeftCornerRadius.x + by),
        topRightCornerRadius = CornerRadius(topRightCornerRadius.x + by),
        bottomRightCornerRadius = CornerRadius(bottomRightCornerRadius.x + by),
        bottomLeftCornerRadius = CornerRadius(bottomLeftCornerRadius.x + by)
    )

    private companion object {
        const val RINGS = 12
        const val CORE_ALPHA = 0.32f
    }
}

internal fun roundedShape(size: Size, radius: Float): List<RoundRect> {
    val corner = min(radius, min(size.width, size.height) / 2f)
    return listOf(RoundRect(0f, 0f, size.width, size.height, corner, corner))
}

private fun paletteOf(kind: InputAuraKind, primary: Color): List<Color> = when (kind) {
    InputAuraKind.GIFT -> listOf(Color(0xFFFFC24B), Color(0xFFFF6FAE), Color(0xFFB98BFF), Color(0xFFFF9F5A))
    InputAuraKind.RAID -> listOf(Color(0xFFFF8A3D), Color(0xFFFF5470), primary, Color(0xFFFFC24B))
    InputAuraKind.ROLE -> listOf(Color(0xFF4CD995), primary, Color(0xFF59D8FF))
    InputAuraKind.MENTION -> listOf(primary, Color(0xFF59D8FF), lerp(primary, Color.White, 0.3f))
}
