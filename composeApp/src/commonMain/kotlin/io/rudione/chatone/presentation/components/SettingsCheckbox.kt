package io.rudione.chatone.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun SettingsCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val motion = remember { CheckboxMotion(checked) }
    LaunchedEffect(checked) { motion.settle(checked) }
    LaunchedEffect(source) { motion.follow(source) }
    val scheme = MaterialTheme.colorScheme
    val colors = CheckboxColors(
        fill = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.38f),
        mark = scheme.onPrimary,
        edge = scheme.onSurfaceVariant.copy(alpha = if (enabled) 0.75f else 0.35f),
        halo = scheme.onSurface
    )
    val change = onCheckedChange?.let { controlToggle(it) }
    Box(
        modifier = modifier
            .size(size + HALO_PAD * 2)
            .then(
                if (change != null) Modifier.toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    interactionSource = source,
                    indication = null,
                    onValueChange = change
                ) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(size + HALO_PAD * 2)
                .drawBehind { drawHalo(colors.halo, motion) }
        )
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    val s = motion.scale.value
                    scaleX = s
                    scaleY = s
                }
                .drawBehind { drawCheckbox(colors, motion) }
        )
    }
}

private class CheckboxColors(val fill: Color, val mark: Color, val edge: Color, val halo: Color)

private class CheckboxMotion(initial: Boolean) {
    private var shown = initial
    val fill = Animatable(if (initial) 1f else 0f)
    val mark = Animatable(if (initial) 1f else 0f)
    val scale = Animatable(1f)
    val halo = Animatable(0f)
    private var hovered = false
    private var pressed = false

    suspend fun settle(checked: Boolean) {
        if (checked == shown) return
        shown = checked
        coroutineScope {
            launch { fill.animateTo(if (checked) 1f else 0f, tween(FILL_MS, easing = Emphasized)) }
            launch {
                if (checked) {
                    mark.snapTo(0f)
                    mark.animateTo(1f, tween(MARK_MS, delayMillis = MARK_DELAY_MS, easing = Emphasized))
                } else {
                    mark.animateTo(0f, tween(UNMARK_MS))
                }
            }
            if (checked && !pressed) launch {
                scale.snapTo(POP_FROM)
                scale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }

    suspend fun follow(source: InteractionSource): Unit = coroutineScope {
        source.interactions.collect { interaction ->
            when (interaction) {
                is HoverInteraction.Enter -> hovered = true
                is HoverInteraction.Exit -> hovered = false
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                else -> return@collect
            }
            val haloTarget = when {
                pressed -> HALO_PRESSED
                hovered -> HALO_HOVER
                else -> 0f
            }
            launch { halo.animateTo(haloTarget, tween(HALO_MS)) }
            launch {
                if (pressed) scale.animateTo(PRESSED_SCALE, spring(stiffness = Spring.StiffnessHigh))
                else scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
            }
        }
    }
}

private fun DrawScope.drawHalo(color: Color, motion: CheckboxMotion) {
    val alpha = motion.halo.value
    if (alpha <= 0.001f) return
    drawCircle(color.copy(alpha = alpha), radius = size.minDimension / 2f)
}

private fun DrawScope.drawCheckbox(colors: CheckboxColors, motion: CheckboxMotion) {
    val f = motion.fill.value
    val cornerPx = (UNCHECKED_CORNER + (CHECKED_CORNER - UNCHECKED_CORNER) * f).toPx()
    val stroke = EDGE.toPx()
    val half = stroke / 2f
    if (f < 0.999f) {
        drawRoundRect(
            color = lerp(colors.edge, colors.fill, f),
            topLeft = Offset(half, half),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius((cornerPx - half).coerceAtLeast(0f)),
            style = Stroke(stroke)
        )
    }
    if (f > 0.001f) {
        val inset = (1f - f) * size.minDimension * 0.5f
        drawRoundRect(
            color = colors.fill,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            cornerRadius = CornerRadius(cornerPx)
        )
    }
    val m = motion.mark.value
    if (m > 0.001f) drawMark(colors.mark, m)
}

private fun DrawScope.drawMark(color: Color, progress: Float) {
    val start = Offset(size.width * 0.24f, size.height * 0.53f)
    val corner = Offset(size.width * 0.43f, size.height * 0.71f)
    val end = Offset(size.width * 0.77f, size.height * 0.31f)
    val first = (corner - start).getDistance()
    val second = (end - corner).getDistance()
    val drawn = (first + second) * progress
    val width = size.width * MARK_WIDTH_FRACTION
    val firstEnd = if (drawn >= first) corner else start + (corner - start) * (drawn / first)
    drawLine(color, start, firstEnd, strokeWidth = width, cap = StrokeCap.Round)
    if (drawn > first) {
        val secondEnd = corner + (end - corner) * ((drawn - first) / second).coerceAtMost(1f)
        drawLine(color, corner, secondEnd, strokeWidth = width, cap = StrokeCap.Round)
    }
}

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val HALO_PAD = 5.dp
private val EDGE = 1.5.dp
private val UNCHECKED_CORNER = 4.dp
private val CHECKED_CORNER = 5.5.dp
private const val MARK_WIDTH_FRACTION = 0.13f
private const val FILL_MS = 160
private const val MARK_MS = 200
private const val MARK_DELAY_MS = 40
private const val UNMARK_MS = 90
private const val HALO_MS = 120
private const val HALO_HOVER = 0.07f
private const val HALO_PRESSED = 0.13f
private const val PRESSED_SCALE = 0.84f
private const val POP_FROM = 0.9f
