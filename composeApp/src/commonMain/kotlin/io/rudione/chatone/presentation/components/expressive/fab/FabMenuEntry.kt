package io.rudione.chatone.presentation.components.expressive.fab

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.tactilePress
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun FabMenuEntry(
    item: FabMenuItem,
    expanded: Boolean,
    order: Int,
    gap: Dp,
    onClick: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        if (expanded) {
            delay(STAGGER_MS * order)
            progress.animateTo(
                1f,
                spring(dampingRatio = ENTER_DAMPING, stiffness = Spring.StiffnessMediumLow)
            )
        } else {
            progress.animateTo(
                0f,
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val click = controlClick(onClick)
    Row(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val shown = progress.value.coerceIn(0f, 1f)
                val height = ((placeable.height + gap.roundToPx()) * shown).roundToInt()
                layout(if (shown > 0f) placeable.width else 0, height) {
                    placeable.placeRelativeWithLayer(0, 0) {
                        alpha = shown
                        val scale = MIN_SCALE + (1f - MIN_SCALE) * progress.value
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(1f, 1f)
                        translationY = (1f - progress.value) * RISE.toPx()
                    }
                }
            }
            .tactilePress(interaction, pressedScale = PRESSED_SCALE)
            .shadow(ENTRY_ELEVATION, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = expanded,
                role = Role.Button,
                onClick = click
            )
            .pointerHoverIcon(PointerIcon.Hand)
            .height(ENTRY_HEIGHT)
            .padding(start = 14.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1
        )
    }
}

private const val STAGGER_MS = 45L
private const val ENTER_DAMPING = 0.62f
private const val MIN_SCALE = 0.55f
private const val PRESSED_SCALE = 0.92f
private val RISE = 14.dp
private val ENTRY_HEIGHT = 40.dp
private val ENTRY_ELEVATION = 4.dp
