package io.rudione.chatone.presentation.components.channel.picker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.channel.ChannelAvatar
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.tactilePress
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun ChannelPickerTile(
    entry: ChannelPickerEntry,
    selected: Boolean,
    enabled: Boolean,
    order: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(STAGGER_MS * order.coerceAtMost(MAX_STAGGERED))
        appear.animateTo(1f, spring(dampingRatio = APPEAR_DAMPING, stiffness = Spring.StiffnessMediumLow))
    }
    val corner by animateFloatAsState(
        targetValue = if (selected) SELECTED_CORNER else ROUND_CORNER,
        animationSpec = spring(dampingRatio = MORPH_DAMPING, stiffness = Spring.StiffnessMedium),
        label = "tileCorner"
    )
    val dim by animateFloatAsState(
        targetValue = when {
            entry.taken -> TAKEN_ALPHA
            !enabled -> LOCKED_ALPHA
            else -> 1f
        },
        animationSpec = tween(FADE_MS),
        label = "tileDim"
    )
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        tween(FADE_MS),
        label = "tileContainer"
    )
    val labelColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        tween(FADE_MS),
        label = "tileLabel"
    )
    val interaction = remember { MutableInteractionSource() }
    val click = controlClick(onClick)
    Column(
        modifier = modifier
            .width(TILE_WIDTH)
            .graphicsLayer {
                val shown = appear.value
                alpha = shown.coerceIn(0f, 1f) * dim
                scaleX = APPEAR_SCALE + (1f - APPEAR_SCALE) * shown
                scaleY = scaleX
            }
            .tactilePress(interaction, pressedScale = PRESSED_SCALE)
            .clip(RoundedCornerShape(TILE_CORNER))
            .background(container)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !entry.taken,
                role = Role.Checkbox,
                onClick = click
            )
            .pointerHoverIcon(if (enabled && !entry.taken) PointerIcon.Hand else PointerIcon.Default)
            .semantics { this.selected = selected }
            .padding(top = 8.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            ChannelAvatar(
                imageUrl = entry.avatarUrl,
                name = entry.name,
                size = AVATAR,
                shape = RoundedCornerShape(percent = corner.roundToInt()),
                live = entry.live,
                platform = entry.platform,
                ringColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
            SelectionBadge(visible = selected || entry.taken, filled = selected)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = entry.name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BoxScope.SelectionBadge(visible: Boolean, filled: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)),
        exit = scaleOut(tween(FADE_MS)) + fadeOut(tween(FADE_MS)),
        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp)
    ) {
        CheckMark(filled = filled)
    }
}

@Composable
private fun CheckMark(filled: Boolean) {
    val background = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
    val tint = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(CHECK_SIZE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(2.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(Lucide.Check, contentDescription = null, tint = tint, modifier = Modifier.size(10.dp))
    }
}

private const val STAGGER_MS = 18L
private const val MAX_STAGGERED = 14
private const val APPEAR_DAMPING = 0.7f
private const val APPEAR_SCALE = 0.7f
private const val MORPH_DAMPING = 0.5f
private const val ROUND_CORNER = 50f
private const val SELECTED_CORNER = 28f
private const val TAKEN_ALPHA = 0.42f
private const val LOCKED_ALPHA = 0.6f
private const val PRESSED_SCALE = 0.92f
private const val FADE_MS = 140
private val TILE_WIDTH = 72.dp
private val TILE_CORNER = 14.dp
private val AVATAR = 44.dp
private val CHECK_SIZE = 18.dp
