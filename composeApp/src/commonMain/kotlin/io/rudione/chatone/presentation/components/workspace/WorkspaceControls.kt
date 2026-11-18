package io.rudione.chatone.presentation.components.workspace

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.mod_panel_waiting_twitch
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.ChevronRight
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.SendHorizontal
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.controlClick
import io.rudione.chatone.presentation.components.nativeControlPress
import io.rudione.chatone.presentation.components.pressScale
import io.rudione.chatone.presentation.settings.components.MacroIcon
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Clock

private val ChipShape = RoundedCornerShape(50)
private val ChipHeight = 32.dp
private const val ARM_MS = 350L
private const val COOLDOWN_MS = 700L

private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

@Stable
internal class TapGuard(private val armedAtMs: Long) {
    private val lastTap = mutableMapOf<String, Long>()

    fun allow(key: String): Boolean {
        val time = nowMs()
        if (time - armedAtMs < ARM_MS) return false
        val last = lastTap[key]
        if (last != null && time - last < COOLDOWN_MS) return false
        lastTap[key] = time
        return true
    }
}

@Composable
internal fun rememberTapGuard(): TapGuard = remember { TapGuard(nowMs()) }

@Composable
internal fun Modifier.panelEntrance(index: Int): Modifier {
    if (LocalControlMotion.current == ControlMotion.Reduced) return this
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 35L)
        shown.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
    }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = (1f - shown.value) * 10.dp.toPx()
    }
}

@Composable
internal fun ToolChip(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconText: String? = null,
    toggled: Boolean = false,
    pending: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val container = animateColorAsState(
        when {
            toggled -> tint.copy(alpha = if (hovered) 0.26f else 0.18f)
            hovered -> scheme.onSurface.copy(alpha = 0.11f)
            else -> scheme.onSurface.copy(alpha = 0.06f)
        },
        tween(180),
        label = "toolChipFill"
    )
    val edge = animateColorAsState(
        when {
            pending -> tint.copy(alpha = 0.8f)
            toggled -> tint.copy(alpha = 0.5f)
            else -> scheme.outlineVariant.copy(alpha = 0.55f)
        },
        tween(220),
        label = "toolChipEdge"
    )
    val click = controlClick(onClick)
    val waiting = stringResource(Res.string.mod_panel_waiting_twitch)
    Row(
        Modifier
            .height(ChipHeight)
            .nativeControlPress(interaction)
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(ChipShape)
            .drawBehind { drawRect(container.value) }
            .animatedBorder(1.dp, ChipShape) { edge.value }
            .clickable(interaction, indication = null, enabled = !pending, role = Role.Switch, onClick = click)
            .semantics { if (pending) contentDescription = "$label, $waiting" }
            .pointerHoverIcon(if (pending) PointerIcon.Default else PointerIcon.Hand)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        when {
            icon != null -> Icon(icon, null, Modifier.size(14.dp), tint = tint)
            iconText != null -> MacroIcon(iconText, size = 14.dp, fontSize = 13.sp, tint = tint)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (toggled) tint else scheme.onSurface,
            fontWeight = if (toggled) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
        AnimatedContent(
            targetState = when {
                pending -> 2
                toggled -> 1
                else -> 0
            },
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(120))) togetherWith
                    (scaleOut(tween(120)) + fadeOut(tween(100)))
            },
            label = "toolChipMark"
        ) { mark ->
            when (mark) {
                2 -> CircularProgressIndicator(Modifier.size(11.dp), strokeWidth = 1.5.dp, color = tint)
                1 -> Icon(Lucide.Check, null, Modifier.size(12.dp), tint = tint)
                else -> Spacer(Modifier.width(0.dp))
            }
        }
    }
}

@Composable
internal fun HoldChip(
    label: String,
    holdLabel: String,
    icon: ImageVector,
    tint: Color,
    onConfirmed: () -> Unit,
    holdMillis: Int = 700
) {
    val scheme = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val confirm by rememberUpdatedState(onConfirmed)
    var hinting by remember { mutableStateOf(false) }
    var hintJob by remember { mutableStateOf<Job?>(null) }
    val holding by remember { derivedStateOf { progress.value > 0f } }
    val showHint = hinting || holding
    Row(
        Modifier
            .height(ChipHeight)
            .clip(ChipShape)
            .drawBehind {
                drawRect(tint.copy(alpha = 0.1f).compositeOver(scheme.surfaceContainerHigh))
                val filled = progress.value
                if (filled > 0f) drawRect(tint.copy(alpha = 0.38f), size = Size(size.width * filled, size.height))
            }
            .animatedBorder(1.dp, ChipShape) { tint.copy(alpha = 0.35f + 0.5f * progress.value) }
            .semantics {
                role = Role.Button
                contentDescription = "$label, $holdLabel"
            }
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(holdMillis) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    hintJob?.cancel()
                    val fill = scope.launch {
                        val remaining = ((1f - progress.value) * holdMillis).roundToInt().coerceAtLeast(1)
                        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
                        confirm()
                        progress.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                    }
                    waitForUpOrCancellation()
                    if (progress.value < 1f) {
                        fill.cancel()
                        hinting = true
                        hintJob = scope.launch {
                            progress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            delay(1_000)
                            hinting = false
                        }
                    }
                }
            }
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = tint)
        AnimatedContent(
            targetState = showHint,
            transitionSpec = {
                (slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(160))) togetherWith
                    (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(120)))
            },
            label = "holdChipLabel"
        ) { hint ->
            Text(
                if (hint) holdLabel else label,
                style = MaterialTheme.typography.labelMedium,
                color = if (hint) tint else scheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun EntryTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    count: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    highlight: Boolean = (count ?: 0) > 0
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(count) {
        if ((count ?: 0) <= 0) return@LaunchedEffect
        repeat(2) {
            pulse.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            pulse.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        }
    }
    val click = controlClick(onClick)
    Row(
        modifier
            .nativeControlPress(interaction)
            .pressScale(interaction, pressedScale = 0.98f)
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRect(if (hovered) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh)
                drawRect(
                    Brush.horizontalGradient(
                        0f to accent.copy(alpha = 0.16f + 0.14f * pulse.value),
                        0.7f to Color.Transparent
                    )
                )
            }
            .animatedBorder(1.dp, RoundedCornerShape(16.dp)) {
                accent.copy(alpha = if (highlight) 0.35f + 0.45f * pulse.value else 0.18f)
            }
            .clickable(interaction, indication = null, role = Role.Button, onClick = click)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = accent)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) accent else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CountBadge(count = count, tint = accent) {
            Icon(Lucide.ChevronRight, null, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ToolInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    sendColor: Color,
    onSend: () -> Unit,
    sendIcon: ImageVector = Lucide.SendHorizontal,
    maxLines: Int = 1,
    outerPadding: Boolean = true
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    val scheme = MaterialTheme.colorScheme
    val ready = value.isNotBlank()
    val sendFill = animateColorAsState(if (ready) sendColor else scheme.onSurface.copy(alpha = 0.08f), tween(180), label = "toolSendFill")
    val sendInteraction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (outerPadding) 12.dp else 0.dp, vertical = if (outerPadding) 6.dp else 0.dp),
        verticalAlignment = if (maxLines == 1) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 40.dp, max = if (maxLines > 1) 96.dp else 40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(scheme.surfaceContainerHigh)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant.copy(alpha = 0.55f))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(sendColor),
                singleLine = maxLines == 1,
                maxLines = maxLines,
                keyboardOptions = KeyboardOptions(imeAction = if (maxLines == 1) ImeAction.Send else ImeAction.Default),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .pressScale(sendInteraction, pressedScale = 0.9f)
                .clip(RoundedCornerShape(14.dp))
                .drawBehind { drawRect(sendFill.value) }
                .clickable(sendInteraction, indication = null, enabled = ready, role = Role.Button, onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            Icon(sendIcon, null, Modifier.size(16.dp), tint = if (ready) Color.White else scheme.onSurfaceVariant.copy(alpha = 0.35f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipRow(wrap: Boolean, content: @Composable () -> Unit) {
    if (wrap) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) { content() }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) { content() }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp)
    )
}

@Composable
internal fun SectionDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}
