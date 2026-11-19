package io.rudione.chatone.presentation.chat.drops

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_popup_earned
import chatone.composeapp.generated.resources.drops_popup_ready
import io.rudione.chatone.presentation.chat.SubArrivalMillis
import io.rudione.chatone.presentation.chat.SubTierLook
import io.rudione.chatone.presentation.chat.drawSubGift
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.tactilePress
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal val DropGold = Color(0xFFFFC857)
internal val DropAmber = Color(0xFFFF9F43)
internal val DropMint = Color(0xFF63D68F)
internal val DropTeal = Color(0xFF3CC8C8)

internal fun dropAccent(ready: Boolean): Color = if (ready) DropMint else DropGold

internal fun dropPalette(ready: Boolean): List<Color> =
    if (ready) listOf(DropMint, DropTeal, Color(0xFFB8F5D0), DropMint) else listOf(DropGold, DropAmber, Color(0xFFFFE7A8), DropTeal)

private val EarnedLook = SubTierLook(
    glow = DropGold,
    boxTop = Color(0xFFFFDB8A),
    boxBottom = Color(0xFFE38A1C),
    ribbon = Color(0xFFFFF6E0),
    washStart = DropGold.copy(alpha = 0.12f),
    washEnd = DropGold.copy(alpha = 0.03f),
    rim = null,
    chipInk = DropGold,
    chipStart = DropGold.copy(alpha = 0.2f),
    chipEnd = DropGold.copy(alpha = 0.1f),
    sparkles = 5,
    sweep = 0.2f,
    sweeps = 1,
    numberGlow = 0.5f,
    haloRest = 0.3f,
    outerGlow = null
)

private val ReadyLook = SubTierLook(
    glow = DropMint,
    boxTop = Color(0xFFA6F0C2),
    boxBottom = Color(0xFF1F9D63),
    ribbon = Color(0xFFF2FFF7),
    washStart = DropMint.copy(alpha = 0.12f),
    washEnd = DropMint.copy(alpha = 0.03f),
    rim = null,
    chipInk = DropMint,
    chipStart = DropMint.copy(alpha = 0.2f),
    chipEnd = DropMint.copy(alpha = 0.1f),
    sparkles = 4,
    sweep = 0.18f,
    sweeps = 1,
    numberGlow = 0.4f,
    haloRest = 0.28f,
    outerGlow = null
)

internal fun dropGiftLook(ready: Boolean): SubTierLook = if (ready) ReadyLook else EarnedLook

private const val LOOP_GAP_MS = 500L

@Composable
internal fun DropGiftButton(
    notice: DropNotice,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val still = LocalControlMotion.current == ControlMotion.Reduced
    val arrival = remember(notice.seq) { Animatable(if (still) 1f else 0f) }
    val source = remember { MutableInteractionSource() }
    val look = dropGiftLook(notice.ready)
    val label = stringResource(if (notice.ready) Res.string.drops_popup_ready else Res.string.drops_popup_earned)
    val click = controlClick(onClick)
    if (!still) {
        LaunchedEffect(notice.seq) {
            while (true) {
                arrival.snapTo(0f)
                arrival.animateTo(1f, tween(SubArrivalMillis, easing = LinearEasing))
                delay(LOOP_GAP_MS)
            }
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .tactilePress(source, pressedScale = 0.86f)
            .clip(CircleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = click)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Spacer(
            Modifier
                .size(iconSize * 1.25f)
                .graphicsLayer {}
                .drawBehind { drawSubGift(look, arrival.value) }
        )
    }
}
