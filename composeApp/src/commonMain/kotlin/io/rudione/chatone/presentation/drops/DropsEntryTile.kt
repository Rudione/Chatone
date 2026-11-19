package io.rudione.chatone.presentation.drops

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_available
import chatone.composeapp.generated.resources.drops_tile
import io.rudione.chatone.presentation.chat.SubArrivalMillis
import io.rudione.chatone.presentation.chat.drawSubGift
import io.rudione.chatone.presentation.chat.drops.dropAccent
import io.rudione.chatone.presentation.chat.drops.dropGiftLook
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.nativeControlPress
import io.rudione.chatone.presentation.components.pressScale
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
data class DropsShortcut(val available: Int, val claimable: Int, val onOpen: () -> Unit)

private val TileShape = RoundedCornerShape(16.dp)

@Composable
fun DropsEntryTile(shortcut: DropsShortcut, modifier: Modifier = Modifier, showLabel: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ready = shortcut.claimable > 0
    val accent = dropAccent(ready)
    val look = dropGiftLook(ready)
    val still = LocalControlMotion.current == ControlMotion.Reduced
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val arrival = remember { Animatable(1f) }
    val glow = remember { Animatable(0f) }
    LaunchedEffect(shortcut.claimable, still) {
        if (still || !ready) return@LaunchedEffect
        repeat(2) {
            arrival.snapTo(0f)
            glow.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            arrival.animateTo(1f, tween(SubArrivalMillis, easing = LinearEasing))
            glow.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        }
    }
    val title = stringResource(Res.string.drops_tile)
    val label = title + ", " + pluralStringResource(Res.plurals.drops_available, shortcut.available, shortcut.available)
    val click = controlClick(shortcut.onOpen)
    Column(
        modifier
            .width(64.dp)
            .heightIn(min = 58.dp)
            .nativeControlPress(interaction)
            .pressScale(interaction, pressedScale = 0.95f)
            .clip(TileShape)
            .drawBehind {
                drawRect(if (hovered) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh)
                drawRect(Brush.verticalGradient(0f to accent.copy(alpha = 0.18f + 0.14f * glow.value), 0.8f to Color.Transparent))
            }
            .animatedBorder(1.dp, TileShape) { accent.copy(alpha = 0.3f + 0.4f * glow.value) }
            .clickable(interaction, indication = null, role = Role.Button, onClick = click)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Spacer(
            Modifier
                .size(26.dp)
                .graphicsLayer {}
                .drawBehind { drawSubGift(look, arrival.value) }
        )
        Text(
            shortcut.available.coerceAtMost(99).toString(),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (ready) accent else scheme.onSurface,
            maxLines = 1
        )
        if (showLabel) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
