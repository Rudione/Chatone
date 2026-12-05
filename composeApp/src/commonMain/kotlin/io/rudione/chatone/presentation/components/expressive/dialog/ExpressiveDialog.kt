package io.rudione.chatone.presentation.components.expressive.dialog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun ExpressiveDialog(
    onDismissRequest: () -> Unit,
    origin: TransformOrigin = TransformOrigin.Center,
    content: @Composable (dismiss: () -> Unit) -> Unit
) {
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    val dismissed = rememberUpdatedState(onDismissRequest)
    val dismiss = remember(visibility) { { visibility.targetState = false } }
    LaunchedEffect(visibility.isIdle, visibility.currentState) {
        if (visibility.isIdle && !visibility.currentState) dismissed.value()
    }
    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = scaleIn(
                animationSpec = spring(
                    dampingRatio = ENTER_DAMPING,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialScale = ENTER_SCALE,
                transformOrigin = origin
            ) + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / RISE_DIVISOR } +
                    fadeIn(tween(ENTER_FADE_MS)),
            exit = scaleOut(tween(EXIT_MS), targetScale = EXIT_SCALE, transformOrigin = origin) +
                    fadeOut(tween(EXIT_MS))
        ) {
            content(dismiss)
        }
    }
}

private const val ENTER_DAMPING = 0.72f
private const val ENTER_SCALE = 0.86f
private const val EXIT_SCALE = 0.92f
private const val RISE_DIVISOR = 14
private const val ENTER_FADE_MS = 120
private const val EXIT_MS = 130
