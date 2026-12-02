package io.rudione.chatone.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.switch_state_on
import chatone.composeapp.generated.resources.switch_state_off
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X

@Composable
fun ChatoneSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed && enabled) PRESSED_THUMB_SCALE else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "thumbScale"
    )
    val changeValue = onCheckedChange?.let { controlToggle(it) }
    val cs = MaterialTheme.colorScheme
    val description = stringResource(if (checked) Res.string.switch_state_on else Res.string.switch_state_off)

    val trackColor by animateColorAsState(
        targetValue = if (checked) cs.primary else cs.surfaceContainerHighest.copy(alpha = 0.6f),
        animationSpec = tween(200),
        label = "trackColor"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) cs.onPrimary else cs.onSurfaceVariant,
        animationSpec = tween(200),
        label = "thumbColor"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = tween(220),
        label = "thumbOffset"
    )
    val borderColor = if (checked) Color.Transparent else cs.outline.copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .semantics { stateDescription = description }
            .alpha(if (enabled) 1f else 0.4f)
            .width(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .drawBehind { drawRect(trackColor) }
            .border(
                width = if (checked) 0.dp else 1.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(24.dp)
            )
            .then(
                if (changeValue != null) Modifier.toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    interactionSource = source,
                    indication = null,
                    onValueChange = changeValue
                ) else Modifier
            )
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .size(24.dp)
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .clip(CircleShape)
                .drawBehind { drawRect(thumbColor) },
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Lucide.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = cs.primary
                )
            } else {
                Icon(
                    imageVector = Lucide.X,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = cs.surfaceContainerHighest
                )
            }
        }
    }
}

private const val PRESSED_THUMB_SCALE = 1.14f
