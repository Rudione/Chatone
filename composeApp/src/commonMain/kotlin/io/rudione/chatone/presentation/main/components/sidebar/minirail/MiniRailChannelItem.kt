package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.rudione.chatone.domain.model.ChannelTab
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.presentation.chat.components.LiquidGlassRichTooltipBox
import io.rudione.chatone.presentation.components.channel.ChannelAvatar
import kotlin.math.roundToInt

@Composable
internal fun MiniRailChannelItem(
    tab: ChannelTab,
    active: Boolean,
    folderTint: Color?,
    platform: PlatformId?,
    metrics: MiniRailMetrics,
    drag: MiniRailDragState,
    onSelect: () -> Unit,
    onOpenLink: () -> Unit,
    onDrop: (from: String, to: String) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dragged = drag.dragging == tab.login
    val targeted = drag.target == tab.login && !dragged
    val lift by animateFloatAsState(
        targetValue = when {
            dragged -> DRAG_SCALE
            hovered || targeted -> HOVER_SCALE
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "railLift"
    )
    val corner by animateFloatAsState(
        targetValue = if (active) ACTIVE_CORNER else ROUND_CORNER,
        animationSpec = spring(dampingRatio = MORPH_DAMPING, stiffness = Spring.StiffnessMediumLow),
        label = "railCorner"
    )
    val shape = RoundedCornerShape(percent = corner.roundToInt())
    val ring = when {
        targeted -> MaterialTheme.colorScheme.secondary
        active -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val reach = with(LocalDensity.current) { metrics.cell.toPx() / 2f }
    val name = tab.displayName.ifBlank { tab.login }
    LiquidGlassRichTooltipBox(
        tooltipContent = { Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface) },
        enabled = !metrics.touch && drag.dragging == null
    ) {
        Box(
            modifier = Modifier
                .size(metrics.cell)
                .zIndex(if (dragged) 1f else 0f)
                .graphicsLayer {
                    scaleX = lift
                    scaleY = lift
                    translationX = if (dragged) drag.offsetX else 0f
                }
                .miniRailDraggable(tab.login, drag, reach, onDrop)
                .pointerInput(tab.login) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) onOpenLink()
                        }
                    }
                }
                .hoverable(interaction)
                .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onSelect),
            contentAlignment = Alignment.Center
        ) {
            ChannelAvatar(
                imageUrl = tab.profileImageUrl,
                name = name,
                size = metrics.avatar,
                shape = shape,
                live = tab.isLive,
                platform = platform,
                ringColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.border(RING, ring, shape)
            )
            if (tab.unreadCount > 0 && !active) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-1).dp, y = (-1).dp)
                        .size(UNREAD_DOT)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(UNREAD_RING)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            if (folderTint != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .width(FOLDER_MARK_WIDTH)
                        .height(FOLDER_MARK_HEIGHT)
                        .clip(CircleShape)
                        .background(folderTint)
                )
            }
        }
    }
}

private const val HOVER_SCALE = 1.14f
private const val DRAG_SCALE = 1.22f
private const val MORPH_DAMPING = 0.5f
private const val ROUND_CORNER = 50f
private const val ACTIVE_CORNER = 30f
private val RING = 1.5.dp
private val UNREAD_DOT = 7.dp
private val UNREAD_RING = 1.5.dp
private val FOLDER_MARK_WIDTH = 8.dp
private val FOLDER_MARK_HEIGHT = 2.dp
