package io.rudione.chatone.presentation.components.privacy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.privacy_veil_reveal
import io.rudione.chatone.icons.lucide.Eye
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.util.system.isBackdropBlurSupported
import org.jetbrains.compose.resources.stringResource

@Composable
fun PrivacyVeil(
    veiled: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    eyeSize: Dp = 30.dp,
    onReveal: () -> Unit = {},
    content: @Composable () -> Unit
) {
    var revealed by remember(veiled) { mutableStateOf(!veiled) }
    val cover = remember { Animatable(if (veiled) 1f else 0f) }
    LaunchedEffect(revealed) { cover.animateTo(if (revealed) 0f else 1f, tween(REVEAL_MS)) }
    val covering by remember { derivedStateOf { cover.value > 0f } }
    val scrim = MaterialTheme.colorScheme.surfaceContainerHighest
    val scrimAlpha = if (isBackdropBlurSupported) SCRIM_OVER_BLUR else SCRIM_WITHOUT_BLUR
    Box(modifier = modifier.clip(shape), contentAlignment = Alignment.Center) {
        Box(
            Modifier.graphicsLayer {
                val radius = cover.value * BLUR_RADIUS.toPx()
                renderEffect =
                    if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
            }
        ) { content() }
        if (!revealed || covering) {
            val source = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind { drawRect(scrim.copy(alpha = scrimAlpha * cover.value)) }
                    .then(
                        if (revealed) Modifier
                        else Modifier.clickable(interactionSource = source, indication = null) {
                            revealed = true
                            onReveal()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                VeilEye(size = eyeSize, source = source, alpha = { cover.value })
            }
        }
    }
}

@Composable
private fun VeilEye(size: Dp, source: MutableInteractionSource, alpha: () -> Float) {
    val label = stringResource(Res.string.privacy_veil_reveal)
    val fill = Color.Black.copy(alpha = 0.42f)
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha() }
            .tactilePress(source, pressedScale = 0.86f)
            .clip(CircleShape)
            .drawBehind { drawRect(fill) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Lucide.Eye,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.padding(2.dp).size(size * 0.5f)
        )
    }
}

private const val REVEAL_MS = 260
private const val SCRIM_OVER_BLUR = 0.28f
private const val SCRIM_WITHOUT_BLUR = 0.94f
private val BLUR_RADIUS = 18.dp
