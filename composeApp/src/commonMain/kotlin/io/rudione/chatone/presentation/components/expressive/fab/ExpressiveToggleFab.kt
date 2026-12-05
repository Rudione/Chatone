package io.rudione.chatone.presentation.components.expressive.fab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.tactilePress

@Composable
internal fun ExpressiveToggleFab(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = ExpressiveFabDefaults.Size
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val morph by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = MORPH_DAMPING, stiffness = Spring.StiffnessMediumLow),
        label = "fabMorph"
    )
    val lift by animateFloatAsState(
        targetValue = if (hovered) HOVER_SCALE else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fabLift"
    )
    val container by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        tween(COLOR_MS),
        label = "fabContainer"
    )
    val content by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
        tween(COLOR_MS),
        label = "fabContent"
    )
    val toggle = controlClick({ onCheckedChange(!checked) })
    Box(
        modifier = modifier
            .size(size)
            .tactilePress(interaction, pressedScale = PRESSED_SCALE)
            .graphicsLayer {
                scaleX = lift
                scaleY = lift
                shape =
                    RoundedCornerShape(lerp(size * REST_CORNER, size / 2, morph.coerceIn(0f, 1f)))
                clip = true
                shadowElevation =
                    (REST_ELEVATION + RAISED_ELEVATION * morph.coerceIn(0f, 1f)).dp.toPx()
            }
            .drawBehind { drawRect(container) }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = toggle
            )
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier
                .size(size * ICON_FRACTION)
                .graphicsLayer { rotationZ = TURN * morph }
        )
    }
}

internal object ExpressiveFabDefaults {
    val Size: Dp = 48.dp
}

private const val MORPH_DAMPING = 0.55f
private const val HOVER_SCALE = 1.05f
private const val PRESSED_SCALE = 0.86f
private const val REST_CORNER = 0.32f
private const val REST_ELEVATION = 3f
private const val RAISED_ELEVATION = 5f
private const val ICON_FRACTION = 0.46f
private const val TURN = 135f
private const val COLOR_MS = 180
