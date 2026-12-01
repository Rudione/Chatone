package io.rudione.chatone.presentation.chat.broadcast

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.components.motion.easeOutBack
import io.rudione.chatone.presentation.components.motion.easeOutCubic
import io.rudione.chatone.presentation.components.motion.window

internal const val STREAM_UPDATE_ARRIVAL_MS = 1_250

@Immutable
internal class RowTiming(val start: Float, val end: Float) {
    val strikeEnd: Float get() = start + (end - start) * STRIKE_SHARE
    val rollStart: Float get() = start + (end - start) * ROLL_DELAY_SHARE

    fun strike(t: Float): Float = easeOutCubic(window(t, start, strikeEnd))

    fun roll(t: Float): Float = window(t, rollStart, end)

    fun reveal(t: Float): Float = easeOutCubic(window(t, start, end))

    companion object {
        private const val FIRST_ROW_START = 0.16f
        private const val ROW_STAGGER = 0.12f
        private const val ROW_LENGTH = 0.56f
        private const val STRIKE_SHARE = 0.42f
        private const val ROLL_DELAY_SHARE = 0.34f

        fun forRow(index: Int): RowTiming {
            val start = (FIRST_ROW_START + ROW_STAGGER * index).coerceAtMost(1f - ROW_LENGTH)
            return RowTiming(start, start + ROW_LENGTH)
        }
    }
}

@Composable
internal fun RollingSwap(
    progress: () -> Float,
    timing: RowTiming,
    settled: Boolean,
    old: @Composable (Modifier) -> Unit,
    new: @Composable (Modifier) -> Unit
) {
    if (settled) {
        new(Modifier)
        return
    }
    Box(Modifier.clipToBounds()) {
        old(
            Modifier.graphicsLayer {
                val t = easeOutCubic(timing.roll(progress()))
                translationY = -t * size.height
                alpha = 1f - t
            }
        )
        new(
            Modifier.graphicsLayer {
                val raw = timing.roll(progress())
                translationY = (1f - easeOutBack(raw)) * size.height
                alpha = easeOutCubic(raw)
            }
        )
    }
}

internal fun Modifier.animatedStrike(color: Color, progress: () -> Float, timing: RowTiming): Modifier = drawWithContent {
    drawContent()
    val fraction = timing.strike(progress())
    if (fraction <= 0f) return@drawWithContent
    val y = size.height * STRIKE_HEIGHT
    drawLine(color, Offset(0f, y), Offset(size.width * fraction, y), 1.4.dp.toPx(), StrokeCap.Round)
}

internal fun Modifier.rowReveal(progress: () -> Float, timing: RowTiming): Modifier = graphicsLayer {
    val t = timing.reveal(progress())
    alpha = t
    translationX = (1f - t) * -6.dp.toPx()
}

private const val STRIKE_HEIGHT = 0.56f
