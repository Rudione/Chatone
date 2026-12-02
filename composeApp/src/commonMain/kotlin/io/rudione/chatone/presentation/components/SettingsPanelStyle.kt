package io.rudione.chatone.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.rudione.chatone.util.system.isDesktopPlatform

internal object SettingsPanelShapes {
    private val wide = if (isDesktopPlatform) 14.dp else 26.dp
    private val tight = if (isDesktopPlatform) 6.dp else 12.dp
    private val variants: List<Shape> = listOf(
        RoundedCornerShape(topStart = wide, topEnd = tight, bottomEnd = wide, bottomStart = tight),
        RoundedCornerShape(wide),
        RoundedCornerShape(topStart = tight, topEnd = wide, bottomEnd = tight, bottomStart = wide)
    )

    fun of(seed: String?): Shape = variants[((seed?.hashCode() ?: 0) and Int.MAX_VALUE) % variants.size]
}

@Composable
internal fun Modifier.settingsPanel(seed: String? = null): Modifier {
    val shape = SettingsPanelShapes.of(seed)
    val scheme = MaterialTheme.colorScheme
    return this
        .clip(shape)
        .background(scheme.surfaceContainerHigh.copy(alpha = 0.72f))
        .border(1.dp, Brush.verticalGradient(listOf(scheme.onSurface.copy(alpha = 0.10f), scheme.onSurface.copy(alpha = 0.02f))), shape)
}

class SettingsRevealCounter {
    internal var next = 0
}

val LocalSettingsReveal = staticCompositionLocalOf<SettingsRevealCounter?> { null }

@Composable
internal fun Modifier.settingsReveal(): Modifier {
    val counter = LocalSettingsReveal.current ?: return this
    if (LocalControlMotion.current == ControlMotion.Reduced) return this
    val index = remember(counter) { counter.next++ }
    val progress = remember(counter) { Animatable(0f) }
    LaunchedEffect(counter) {
        progress.animateTo(1f, tween(REVEAL_MS, delayMillis = minOf(index, MAX_STAGGER) * STAGGER_MS, easing = EmphasizedDecelerate))
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * REVEAL_OFFSET.toPx()
        val scale = 0.985f + 0.015f * p
        scaleX = scale
        scaleY = scale
    }
}

private const val MAX_STAGGER = 8
private const val STAGGER_MS = 35
private const val REVEAL_MS = 340
private val REVEAL_OFFSET = 14.dp
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
