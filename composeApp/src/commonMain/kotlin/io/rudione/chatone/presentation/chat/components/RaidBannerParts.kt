package io.rudione.chatone.presentation.chat.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.raid_cancel
import chatone.composeapp.generated.resources.raid_now
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.raid.ActiveRaid
import io.rudione.chatone.domain.raid.RaidAction
import io.rudione.chatone.domain.raid.RaidPhase
import io.rudione.chatone.domain.raid.RaidTarget
import io.rudione.chatone.icons.lucide.CircleCheck
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Rocket
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.nativeControlPress
import org.jetbrains.compose.resources.stringResource

private val PillShape = RoundedCornerShape(50)
private val ActionHeight = 30.dp

@Composable
internal fun RaidAvatar(
    raid: ActiveRaid,
    remaining: Animatable<Float, AnimationVector1D>,
    accent: State<Color>,
    animate: Boolean,
    compact: Boolean
) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val ping = if (animate && raid.isCountingDown) {
        rememberInfiniteTransition(label = "raidPing").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_600, easing = LinearOutSlowInEasing)),
            label = "raidPingWave"
        )
    } else null
    Box(
        Modifier
            .size(if (compact) 36.dp else 40.dp)
            .graphicsLayer {}
            .drawBehind {
                val stroke = 2.5.dp.toPx()
                val radius = (size.minDimension - stroke) / 2f
                ping?.let { wave ->
                    val t = wave.value
                    drawCircle(
                        accent.value.copy(alpha = (1f - t) * 0.45f),
                        radius = radius * (0.9f + 0.4f * t),
                        style = Stroke(1.5.dp.toPx())
                    )
                }
                drawCircle(track.copy(alpha = 0.5f), radius = radius, style = Stroke(stroke))
                drawArc(
                    color = accent.value,
                    startAngle = -90f,
                    sweepAngle = 360f * remaining.value,
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            },
        contentAlignment = Alignment.Center
    ) {
        TargetAvatar(
            target = raid.target,
            grayscale = raid.phase == RaidPhase.CANCELLED,
            modifier = Modifier.padding(5.dp).fillMaxSize().clip(CircleShape)
        )
        AnimatedVisibility(
            visible = raid.phase == RaidPhase.LAUNCHED,
            enter = scaleIn(spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
            modifier = Modifier.align(Alignment.BottomEnd)
        ) {
            Icon(
                Lucide.CircleCheck,
                contentDescription = null,
                tint = RaidSent,
                modifier = Modifier.size(15.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            )
        }
    }
}

@Composable
private fun TargetAvatar(target: RaidTarget, grayscale: Boolean, modifier: Modifier) {
    val url = target.avatarUrl
    if (url == null) {
        Box(modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)), contentAlignment = Alignment.Center) {
            Text(
                target.label.take(1).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        return
    }
    val filter = remember(grayscale) {
        if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    }
    AsyncImage(
        model = url,
        contentDescription = target.label,
        contentScale = ContentScale.Crop,
        colorFilter = filter,
        modifier = modifier
    )
}

@Composable
internal fun RaidActions(
    raid: ActiveRaid,
    onLaunchNow: () -> Unit,
    onCancel: () -> Unit,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val compact = LocalEventBannerCompact.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        RaidLaunchButton(raid, onLaunchNow, animate, if (compact) Modifier.weight(1f) else Modifier)
        RaidCancelButton(
            busy = raid.pendingAction == RaidAction.CANCEL,
            enabled = raid.pendingAction == null,
            onClick = onCancel,
            modifier = if (compact) Modifier.weight(1f) else Modifier
        )
    }
}

@Composable
private fun RaidLaunchButton(raid: ActiveRaid, onClick: () -> Unit, animate: Boolean, modifier: Modifier) {
    val unlocked by rememberRaidReached(raid.launchUnlocksAtMs, active = true)
    val charge = remember(raid.startedAtMs) {
        val span = (raid.launchUnlocksAtMs - raid.startedAtMs).coerceAtLeast(1L)
        Animatable(((raidNowMs() - raid.startedAtMs).toFloat() / span).coerceIn(0f, 1f))
    }
    LaunchedEffect(charge) {
        val left = raid.launchUnlocksAtMs - raidNowMs()
        if (left > 0L) charge.animateTo(1f, tween(left.toInt(), easing = LinearEasing)) else charge.snapTo(1f)
    }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(unlocked, animate) {
        if (!unlocked || !animate) return@LaunchedEffect
        pop.animateTo(1.08f, tween(120))
        pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
    }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val busy = raid.pendingAction == RaidAction.LAUNCH
    val enabled = unlocked && raid.pendingAction == null
    val primary = MaterialTheme.colorScheme.primary
    val fill = animateColorAsState(
        when {
            !unlocked -> primary.copy(alpha = 0.14f)
            hovered && enabled -> primary.copy(alpha = 0.85f)
            else -> primary
        },
        tween(220),
        label = "raidLaunchFill"
    )
    val content = if (unlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val click = controlClick(onClick)
    Box(
        modifier
            .height(ActionHeight)
            .nativeControlPress(interaction)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
            .clip(PillShape)
            .drawBehind {
                drawRect(fill.value)
                val charged = charge.value
                if (charged < 1f) drawRect(primary.copy(alpha = 0.3f), size = Size(size.width * charged, size.height))
            }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = click)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        ActionLabel(busy, content) {
            Icon(Lucide.Rocket, contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                stringResource(Res.string.raid_now),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RaidCancelButton(busy: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val error = MaterialTheme.colorScheme.error
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val fill = animateColorAsState(error.copy(alpha = if (hovered && enabled) 0.16f else 0.08f), tween(160), label = "raidCancelFill")
    val content = if (enabled || busy) error else error.copy(alpha = 0.45f)
    val click = controlClick(onClick)
    Box(
        modifier
            .height(ActionHeight)
            .nativeControlPress(interaction)
            .clip(PillShape)
            .drawBehind { drawRect(fill.value) }
            .animatedBorder(1.dp, PillShape) { error.copy(alpha = 0.4f) }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = click)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        ActionLabel(busy, content) {
            Icon(Lucide.X, contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                stringResource(Res.string.raid_cancel),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActionLabel(busy: Boolean, color: Color, content: @Composable () -> Unit) {
    AnimatedContent(
        targetState = busy,
        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
        contentAlignment = Alignment.Center,
        label = "raidActionBusy"
    ) { loading ->
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = color)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) { content() }
        }
    }
}

@Composable
internal fun RaidProgressLine(
    raid: ActiveRaid,
    remaining: Animatable<Float, AnimationVector1D>,
    accent: State<Color>,
    animate: Boolean
) {
    val timeUp by rememberRaidReached(raid.endsAtMs, raid.isCountingDown)
    val sweep = if (animate && raid.isCountingDown) {
        rememberInfiniteTransition(label = "raidSweep").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(if (timeUp) 1_100 else 2_200, easing = LinearEasing)),
            label = "raidSweepOffset"
        )
    } else null
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .graphicsLayer {}
            .drawWithCache {
                val band = 64.dp.toPx()
                val glint = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent),
                    endX = band
                )
                onDrawBehind {
                    val color = accent.value
                    drawRect(color.copy(alpha = 0.14f))
                    val filled = if (timeUp && raid.isCountingDown) size.width else size.width * remaining.value
                    if (filled <= 0f) return@onDrawBehind
                    drawRect(color.copy(alpha = if (timeUp && raid.isCountingDown) 0.45f else 1f), size = Size(filled, size.height))
                    val offset = sweep?.value ?: return@onDrawBehind
                    clipRect(right = filled) {
                        translate(left = -band + (filled + band) * offset) { drawRect(glint, size = Size(band, size.height)) }
                    }
                }
            }
    )
}
