package io.rudione.chatone.presentation.components.expressive.fab

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind

@Composable
internal fun FabMenuScrim(visible: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val alpha by animateFloatAsState(
        if (visible) SCRIM_ALPHA else 0f,
        tween(SCRIM_MS),
        label = "fabScrim"
    )
    if (alpha <= 0f && !visible) return
    val color = MaterialTheme.colorScheme.scrim
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .drawBehind { drawRect(color.copy(alpha = alpha)) }
            .then(
                if (visible) Modifier.clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onDismiss
                )
                else Modifier
            )
    )
}

private const val SCRIM_ALPHA = 0.32f
private const val SCRIM_MS = 180
