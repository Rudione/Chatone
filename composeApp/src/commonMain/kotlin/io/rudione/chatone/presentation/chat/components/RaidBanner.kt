package io.rudione.chatone.presentation.chat.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.player_decimal_separator
import chatone.composeapp.generated.resources.raid_banner_heading_to
import chatone.composeapp.generated.resources.raid_banner_sending
import chatone.composeapp.generated.resources.raid_banner_title
import chatone.composeapp.generated.resources.raid_banner_viewers
import chatone.composeapp.generated.resources.raid_canceled
import chatone.composeapp.generated.resources.raid_success
import io.rudione.chatone.domain.raid.ActiveRaid
import io.rudione.chatone.domain.raid.RaidPhase
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Rocket
import io.rudione.chatone.icons.lucide.Users
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.stream.StreamFormatting
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Clock

internal val RaidSent = Color(0xFF3FB950)
private val CardShape = RoundedCornerShape(14.dp)
private const val FADE_OUT_MS = 320

internal fun raidNowMs(): Long = Clock.System.now().toEpochMilliseconds()

@Composable
internal fun RaidBanner(
    raid: ActiveRaid,
    canControl: Boolean,
    onLaunchNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val compact = LocalEventBannerCompact.current
    val animate = LocalEventBannerSelected.current && LocalControlMotion.current != ControlMotion.Reduced
    val accentTarget = when (raid.phase) {
        RaidPhase.COUNTDOWN -> MaterialTheme.colorScheme.primary
        RaidPhase.LAUNCHED -> RaidSent
        RaidPhase.CANCELLED -> MaterialTheme.colorScheme.outline
    }
    val accent = animateColorAsState(accentTarget, tween(420), label = "raidAccent")
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val remaining = rememberRemainingFraction(raid)
    val presence = rememberPresence(raid)
    val rocket = rememberVectorPainter(Lucide.Rocket)
    val flight = remember(raid.startedAtMs) { Animatable(0f) }
    LaunchedEffect(flight, raid.phase, animate) {
        if (raid.phase == RaidPhase.LAUNCHED && animate) flight.animateTo(1f, tween(1_100, easing = FastOutSlowInEasing))
    }
    val showActions = canControl && raid.isCountingDown

    Box(
        modifier
            .fillMaxWidth()
            .padding(eventBannerPadding(compact))
            .graphicsLayer {
                val shown = presence.value
                alpha = shown.coerceIn(0f, 1f)
                scaleX = 0.96f + 0.04f * shown
                scaleY = scaleX
                translationY = (1f - shown) * -6.dp.toPx()
            }
            .clip(CardShape)
            .drawWithCache {
                val tint = accent.value
                val wash = Brush.horizontalGradient(
                    0f to tint.copy(alpha = 0.22f),
                    0.6f to tint.copy(alpha = 0.05f),
                    1f to Color.Transparent
                )
                onDrawBehind {
                    drawRect(surface)
                    drawRect(wash)
                }
            }
            .animatedBorder(1.dp, CardShape) { accent.value.copy(alpha = 0.4f) }
            .drawWithCache {
                val iconSize = Size(18.dp.toPx(), 18.dp.toPx())
                val trail = 34.dp.toPx()
                val trailBrush = Brush.horizontalGradient(listOf(Color.Transparent, RaidSent.copy(alpha = 0.55f)), endX = trail)
                val tint = ColorFilter.tint(RaidSent)
                onDrawWithContent {
                    drawContent()
                    val progress = flight.value
                    if (progress <= 0f || progress >= 1f) return@onDrawWithContent
                    val x = -iconSize.width + (size.width + iconSize.width * 2) * progress
                    val y = size.height / 2f - sin(progress * PI).toFloat() * 8.dp.toPx() - iconSize.height / 2f
                    val fade = (1f - progress * progress).coerceIn(0f, 1f)
                    translate(left = x - trail, top = y + iconSize.height / 2f - 1.dp.toPx()) {
                        drawRect(trailBrush, size = Size(trail, 2.dp.toPx()), alpha = fade)
                    }
                    translate(left = x, top = y) {
                        rotate(45f, pivot = Offset(iconSize.width / 2f, iconSize.height / 2f)) {
                            with(rocket) { draw(iconSize, alpha = fade, colorFilter = tint) }
                        }
                    }
                }
            }
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RaidAvatar(raid, remaining, accent, animate, compact)
                RaidCaption(raid, accentTarget, Modifier.weight(1f))
                if (!compact) {
                    AnimatedVisibility(
                        visible = showActions,
                        enter = fadeIn(tween(180)) + expandHorizontally(tween(220)),
                        exit = fadeOut(tween(160)) + shrinkHorizontally(tween(220))
                    ) { RaidActions(raid, onLaunchNow, onCancel, animate) }
                }
            }
            if (compact) {
                AnimatedVisibility(
                    visible = showActions,
                    enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                    exit = fadeOut(tween(160)) + shrinkVertically(tween(220))
                ) {
                    RaidActions(
                        raid, onLaunchNow, onCancel, animate,
                        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                    )
                }
            }
            RaidProgressLine(raid, remaining, accent, animate)
        }
    }
}

@Composable
private fun rememberRemainingFraction(raid: ActiveRaid): Animatable<Float, AnimationVector1D> {
    val fraction = remember(raid.startedAtMs, raid.endsAtMs) {
        Animatable(((raid.endsAtMs - raidNowMs()).toFloat() / raid.durationMs).coerceIn(0f, 1f))
    }
    LaunchedEffect(fraction, raid.phase) {
        when (raid.phase) {
            RaidPhase.COUNTDOWN -> {
                val left = raid.endsAtMs - raidNowMs()
                if (left > 0L) fraction.animateTo(0f, tween(left.toInt(), easing = LinearEasing)) else fraction.snapTo(0f)
            }
            RaidPhase.LAUNCHED -> fraction.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
            RaidPhase.CANCELLED -> fraction.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        }
    }
    return fraction
}

@Composable
private fun rememberPresence(raid: ActiveRaid): Animatable<Float, AnimationVector1D> {
    val presence = remember(raid.startedAtMs) { Animatable(0f) }
    LaunchedEffect(presence, raid.finishedAtMs) {
        presence.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
        val finishedAt = raid.finishedAtMs ?: return@LaunchedEffect
        delay((finishedAt + raid.lingerMs - FADE_OUT_MS - raidNowMs()).coerceAtLeast(0L))
        presence.animateTo(0f, tween(FADE_OUT_MS, easing = FastOutSlowInEasing))
    }
    return presence
}

@Composable
internal fun rememberRaidReached(atMs: Long, active: Boolean): State<Boolean> =
    produceState(initialValue = raidNowMs() >= atMs, atMs, active) {
        value = raidNowMs() >= atMs
        if (!active || value) return@produceState
        delay(atMs - raidNowMs())
        value = true
    }

@Composable
private fun RaidCaption(raid: ActiveRaid, accent: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AnimatedContent(
            targetState = raid.phase,
            transitionSpec = {
                (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith
                    (slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(160))) using
                    SizeTransform(clip = false)
            },
            label = "raidTitle"
        ) { phase ->
            val label = raid.target.label
            val title = when (phase) {
                RaidPhase.COUNTDOWN -> stringResource(Res.string.raid_banner_title, label)
                RaidPhase.LAUNCHED -> stringResource(Res.string.raid_success)
                RaidPhase.CANCELLED -> stringResource(Res.string.raid_canceled)
            }
            val styled = remember(title, label, accent, phase) {
                buildAnnotatedString {
                    val at = title.indexOf(label).takeIf { phase == RaidPhase.COUNTDOWN && label.isNotEmpty() } ?: -1
                    if (at < 0) {
                        append(title)
                    } else {
                        append(title.substring(0, at))
                        withStyle(SpanStyle(color = accent)) { append(label) }
                        append(title.substring(at + label.length))
                    }
                }
            }
            Text(
                styled,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        RaidSubtitle(raid)
    }
}

@Composable
private fun RaidSubtitle(raid: ActiveRaid) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.labelSmall
    val timeUp by rememberRaidReached(raid.endsAtMs, raid.isCountingDown)
    when {
        raid.phase == RaidPhase.LAUNCHED -> Text(
            stringResource(Res.string.raid_banner_heading_to, raid.target.label),
            style = style, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        raid.phase == RaidPhase.CANCELLED -> Text(
            "@${raid.target.login.ifEmpty { raid.target.label }}",
            style = style, color = muted.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        timeUp -> Text(stringResource(Res.string.raid_banner_sending), style = style, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            RaidTimer(raid.endsAtMs)
            if (raid.viewerCount > 0) {
                Text("·", style = style, color = muted)
                Icon(
                    Lucide.Users,
                    contentDescription = stringResource(Res.string.raid_banner_viewers),
                    tint = muted,
                    modifier = Modifier.size(12.dp)
                )
                RaidViewerCount(raid.viewerCount)
            }
        }
    }
}

@Composable
private fun RaidTimer(endsAtMs: Long) {
    val seconds by produceState(initialValue = secondsUntil(endsAtMs), endsAtMs) {
        while (true) {
            val left = endsAtMs - raidNowMs()
            value = secondsUntil(endsAtMs)
            if (left <= 0L) break
            delay((left - 1L) % 1_000L + 1L)
        }
    }
    val color = if (seconds <= 10L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Text(
        "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
        color = color
    )
}

private fun secondsUntil(atMs: Long): Long = ((atMs - raidNowMs() + 999L) / 1_000L).coerceAtLeast(0L)

@Composable
private fun RaidViewerCount(count: Int) {
    val separator = stringResource(Res.string.player_decimal_separator).firstOrNull() ?: '.'
    AnimatedContent(
        targetState = StreamFormatting.compactCount(count, separator),
        transitionSpec = {
            (slideInVertically(tween(220)) { it } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(tween(180)) { -it } + fadeOut(tween(140)))
        },
        label = "raidViewers"
    ) { text ->
        Text(
            text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
