package io.rudione.chatone.presentation.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ModerationTab { GENERAL, BUTTONS, SLIDER, MACROS }

enum class AnchorMark { Pulse, Outline }

@Stable
class SettingsPageState {
    var moderationTab by mutableStateOf(ModerationTab.GENERAL)

    var focusTarget: String? by mutableStateOf(null)
        private set

    var focusRequest by mutableIntStateOf(0)
        private set

    var highlighted: String? by mutableStateOf(null)
        private set

    var mark: AnchorMark? by mutableStateOf(null)
        private set

    fun focus(anchor: String, mark: AnchorMark? = AnchorMark.Pulse) {
        focusTarget = anchor
        highlighted = if (mark != null) anchor else null
        this.mark = mark
        focusRequest++
    }

    fun consume(anchor: String) {
        if (focusTarget == anchor) focusTarget = null
    }
}

val LocalSettingsPage = compositionLocalOf<SettingsPageState?> { null }

@Composable
fun Modifier.settingsAnchor(key: String): Modifier {
    val page = LocalSettingsPage.current ?: return this
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val glow = remember(scope) { AnchorGlow(scope) }
    val accent = MaterialTheme.colorScheme.primary
    if (page.focusTarget == key) {
        LaunchedEffect(page.focusRequest) {
            delay(ANCHOR_SETTLE_MS)
            requester.bringIntoView()
            val mark = page.mark
            page.consume(key)
            glow.play(mark)
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .drawWithContent {
            val amount = if (page.highlighted == key) glow.amount.value else 0f
            val outline = amount > 0f && page.mark == AnchorMark.Outline
            if (amount > 0f && !outline) {
                val corner = CornerRadius(ANCHOR_RADIUS.toPx())
                drawRoundRect(accent.copy(alpha = 0.14f * amount), cornerRadius = corner)
                drawRoundRect(accent.copy(alpha = 0.6f * amount), cornerRadius = corner, style = Stroke(1.5.dp.toPx()))
            }
            drawContent()
            if (outline) drawDashedOutline(accent.copy(alpha = OUTLINE_ALPHA * amount), glow.flow.value)
        }
}

@Stable
private class AnchorGlow(private val scope: CoroutineScope) {
    val amount = Animatable(0f)
    val flow = Animatable(0f)
    private var job: Job? = null

    fun play(mark: AnchorMark?) {
        job?.cancel()
        job = scope.launch {
            launch {
                flow.snapTo(0f)
                if (mark == AnchorMark.Outline) flow.animateTo(1f, tween(OUTLINE_TOTAL_MS, easing = LinearEasing))
            }
            amount.play(mark)
        }
    }
}

private suspend fun Animatable<Float, AnimationVector1D>.play(mark: AnchorMark?) {
    when (mark) {
        AnchorMark.Pulse -> {
            snapTo(1f)
            animateTo(0f, tween(ANCHOR_FADE_MS))
        }
        AnchorMark.Outline -> {
            snapTo(0f)
            animateTo(1f, tween(OUTLINE_IN_MS))
            delay(OUTLINE_HOLD_MS)
            animateTo(0f, tween(OUTLINE_OUT_MS))
        }
        null -> snapTo(0f)
    }
}

private fun DrawScope.drawDashedOutline(color: Color, flow: Float) {
    val dx = OUTLINE_OUTSET_X.toPx()
    val dy = OUTLINE_OUTSET_Y.toPx()
    val stroke = OUTLINE_STROKE.toPx()
    val dash = OUTLINE_DASH.toPx()
    val gap = OUTLINE_GAP.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-dx + stroke / 2f, -dy + stroke / 2f),
        size = Size(size.width + dx * 2f - stroke, size.height + dy * 2f - stroke),
        cornerRadius = CornerRadius(OUTLINE_RADIUS.toPx()),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), -(dash + gap) * OUTLINE_FLOW_CYCLES * flow)
        )
    )
}

private const val ANCHOR_SETTLE_MS = 120L
private const val ANCHOR_FADE_MS = 1_800
private val ANCHOR_RADIUS = 12.dp
private const val OUTLINE_IN_MS = 220
private const val OUTLINE_HOLD_MS = 2_200L
private const val OUTLINE_OUT_MS = 700
private const val OUTLINE_TOTAL_MS = 3_120
private const val OUTLINE_FLOW_CYCLES = 3f
private const val OUTLINE_ALPHA = 0.7f
private val OUTLINE_OUTSET_X = 4.dp
private val OUTLINE_OUTSET_Y = 3.dp
private val OUTLINE_STROKE = 1.2.dp
private val OUTLINE_DASH = 5.dp
private val OUTLINE_GAP = 3.5.dp
private val OUTLINE_RADIUS = 13.dp
