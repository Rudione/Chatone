package io.rudione.chatone.presentation.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.profile_ban
import chatone.composeapp.generated.resources.profile_unban
import io.rudione.chatone.icons.lucide.CircleCheck
import io.rudione.chatone.icons.lucide.Gavel
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.chat.components.LiquidGlassTooltipBox
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.presentation.theme.ChatoneTheme
import io.rudione.chatone.presentation.theme.LocalChatoneColorTokens
import org.jetbrains.compose.resources.stringResource

internal data class ProfileTimeoutPreset(val seconds: Int, val label: String)

internal val PROFILE_TIMEOUT_PRESETS = listOf(
    ProfileTimeoutPreset(1, "1s"),
    ProfileTimeoutPreset(30, "30s"),
    ProfileTimeoutPreset(60, "1m"),
    ProfileTimeoutPreset(300, "5m"),
    ProfileTimeoutPreset(600, "10m"),
    ProfileTimeoutPreset(1800, "30m"),
    ProfileTimeoutPreset(3600, "1h"),
    ProfileTimeoutPreset(86400, "1d"),
    ProfileTimeoutPreset(604800, "1w"),
    ProfileTimeoutPreset(1_209_600, "2w")
)

@Immutable
internal data class ModerationTone(val timeout: Color?, val ban: Color?, val unban: Color)

@Composable
internal fun rememberModerationTone(): ModerationTone {
    val tokens = LocalChatoneColorTokens.current
    val extra = ChatoneTheme.extraColors
    return remember(tokens, extra.modUnban) {
        ModerationTone(
            timeout = if (tokens.timeoutCustomized) Color(tokens.modTimeout) else null,
            ban = if (tokens.banCustomized) Color(tokens.modBan) else null,
            unban = extra.modUnban
        )
    }
}

@Composable
internal fun ProfileModerationStrip(
    canModerate: Boolean,
    targetIsBroadcaster: Boolean,
    targetBanned: Boolean,
    onTimeout: (Int) -> Unit,
    onBan: () -> Unit,
    onUnban: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!canModerate || targetIsBroadcaster) return
    val tone = rememberModerationTone()
    val height = if (compact) CompactButtonHeight else ButtonHeight
    val toggle: @Composable () -> Unit = {
        BanToggle(banned = targetBanned, tone = tone, height = height, onBan = onBan, onUnban = onUnban)
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 4.dp else 5.dp)
    ) {
        if (!compact && maxWidth >= SingleRowMinWidth) {
            StripRow {
                toggle()
                TimeoutPills(PROFILE_TIMEOUT_PRESETS, tone, height, onTimeout)
            }
        } else {
            val half = (PROFILE_TIMEOUT_PRESETS.size + 1) / 2
            Column(verticalArrangement = Arrangement.spacedBy(ButtonGap)) {
                StripRow {
                    toggle()
                    TimeoutPills(PROFILE_TIMEOUT_PRESETS.take(half), tone, height, onTimeout)
                }
                StripRow {
                    TimeoutPills(PROFILE_TIMEOUT_PRESETS.drop(half), tone, height, onTimeout)
                }
            }
        }
    }
}

@Composable
private fun StripRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGap),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun RowScope.TimeoutPills(
    presets: List<ProfileTimeoutPreset>,
    tone: ModerationTone,
    height: Dp,
    onTimeout: (Int) -> Unit
) {
    presets.forEach { preset ->
        ModerationButton(
            tint = tone.timeout,
            onClick = { onTimeout(preset.seconds) },
            modifier = Modifier.weight(1f).height(height)
        ) { color ->
            Text(
                preset.label,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = color,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun BanToggle(
    banned: Boolean,
    tone: ModerationTone,
    height: Dp,
    onBan: () -> Unit,
    onUnban: () -> Unit
) {
    val label = stringResource(if (banned) Res.string.profile_unban else Res.string.profile_ban)
    LiquidGlassTooltipBox(tooltip = label) {
        ModerationButton(
            tint = if (banned) null else tone.ban,
            onClick = if (banned) onUnban else onBan,
            modifier = Modifier.width(height * TOGGLE_WIDTH_RATIO).height(height)
        ) { color ->
            AnimatedContent(
                targetState = banned,
                transitionSpec = {
                    (scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), 0.5f) + fadeIn(tween(ICON_FADE_MS)))
                        .togetherWith(scaleOut(tween(ICON_FADE_MS), 0.5f) + fadeOut(tween(ICON_FADE_MS)))
                },
                contentAlignment = Alignment.Center,
                label = "banToggle"
            ) { isBanned ->
                Icon(
                    if (isBanned) Lucide.CircleCheck else Lucide.Gavel,
                    contentDescription = label,
                    modifier = Modifier.size(height * ICON_RATIO),
                    tint = if (isBanned) tone.unban else color
                )
            }
        }
    }
}

@Composable
internal fun ModerationButton(
    tint: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Color) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val ink = MaterialTheme.colorScheme.onSurface
    val base = tint ?: ink
    val fill by animateColorAsState(
        base.copy(
            alpha = when {
                pressed -> PRESSED_FILL
                hovered -> HOVER_FILL
                else -> 0f
            }
        ),
        tween(FADE_MS),
        label = "modButtonFill"
    )
    val border by animateColorAsState(
        base.copy(alpha = if (hovered) HOVER_BORDER else if (tint != null) TINTED_BORDER else REST_BORDER),
        tween(FADE_MS),
        label = "modButtonBorder"
    )
    val labelColor by animateColorAsState(
        when {
            tint != null -> tint
            hovered -> ink
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        tween(FADE_MS),
        label = "modButtonContent"
    )
    Box(
        modifier = modifier
            .tactilePress(interaction, pressedScale = 0.9f)
            .clip(ButtonShape)
            .drawBehind { if (fill.alpha > 0f) drawRect(fill) }
            .animatedBorder(1.dp, ButtonShape) { border }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        content(labelColor)
    }
}

private val ButtonShape = RoundedCornerShape(6.dp)
private val ButtonHeight = 22.dp
private val CompactButtonHeight = 20.dp
private val ButtonGap = 3.dp
private val SingleRowMinWidth = 320.dp
private const val TOGGLE_WIDTH_RATIO = 1.25f
private const val ICON_RATIO = 0.6f
private const val ICON_FADE_MS = 120
private const val FADE_MS = 120
private const val HOVER_FILL = 0.08f
private const val PRESSED_FILL = 0.14f
private const val REST_BORDER = 0.14f
private const val TINTED_BORDER = 0.35f
private const val HOVER_BORDER = 0.3f
