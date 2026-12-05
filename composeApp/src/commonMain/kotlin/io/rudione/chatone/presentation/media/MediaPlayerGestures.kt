package io.rudione.chatone.presentation.media

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

private const val BOOST_EDGE_FRACTION = 0.3f

@Composable
internal fun Modifier.mediaPlayerGestures(
    onTap: () -> Unit,
    onDoubleTap: (() -> Unit)?,
    onBoost: (Boolean) -> Unit
): Modifier {
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val boost by rememberUpdatedState(onBoost)
    val doubleTapEnabled = onDoubleTap != null
    return pointerInput(doubleTapEnabled) {
        var boosting = false
        detectTapGestures(
            onTap = { tap() },
            onDoubleTap = if (doubleTapEnabled) ({ doubleTap?.invoke() }) else null,
            onLongPress = { offset ->
                if (offset.x >= size.width * (1f - BOOST_EDGE_FRACTION)) {
                    boosting = true
                    boost(true)
                }
            },
            onPress = {
                try {
                    tryAwaitRelease()
                } finally {
                    if (boosting) {
                        boosting = false
                        boost(false)
                    }
                }
            }
        )
    }
}
