package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.chat.components.LiquidGlassRichTooltipBox
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.motion.IconMotion
import io.rudione.chatone.presentation.components.motion.MotionIcon
import io.rudione.chatone.presentation.components.tactilePress

@Composable
internal fun MiniRailAction(
    icon: ImageVector,
    motion: IconMotion,
    label: String,
    metrics: MiniRailMetrics,
    onClick: () -> Unit,
    count: Int = 0
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val scheme = MaterialTheme.colorScheme
    val tint by animateColorAsState(
        when {
            count > 0 -> scheme.primary
            hovered -> scheme.onSurface
            else -> scheme.onSurfaceVariant
        },
        tween(COLOR_MS),
        label = "railActionTint"
    )
    val fill by animateColorAsState(
        when {
            count > 0 -> scheme.primary.copy(alpha = COUNT_FILL)
            hovered -> scheme.onSurface.copy(alpha = HOVER_FILL)
            else -> Color.Transparent
        },
        tween(COLOR_MS),
        label = "railActionFill"
    )
    val click = controlClick(onClick)
    LiquidGlassRichTooltipBox(
        tooltipContent = { Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurface) },
        enabled = !metrics.touch
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(metrics.cell)
                .tactilePress(interaction, pressedScale = PRESSED_SCALE)
                .clip(CircleShape)
                .background(fill)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = click)
                .pointerHoverIcon(PointerIcon.Hand)
        ) {
            Box(Modifier.size(metrics.cell), contentAlignment = Alignment.Center) {
                MotionIcon(
                    imageVector = icon,
                    motion = motion,
                    pulse = count,
                    contentDescription = label,
                    tint = tint,
                    interactionSource = interaction,
                    modifier = Modifier.size(metrics.icon)
                )
            }
            AnimatedVisibility(
                visible = count > 0,
                enter = expandHorizontally(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(COLOR_MS)),
                exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(COLOR_MS))
            ) {
                Text(
                    text = if (count > MAX_SHOWN) "$MAX_SHOWN+" else count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                    maxLines = 1,
                    modifier = Modifier.padding(end = COUNT_END)
                )
            }
        }
    }
}

private const val COLOR_MS = 140
private const val COUNT_FILL = 0.16f
private const val HOVER_FILL = 0.08f
private const val PRESSED_SCALE = 0.86f
private const val MAX_SHOWN = 99
private val COUNT_END = 7.dp
