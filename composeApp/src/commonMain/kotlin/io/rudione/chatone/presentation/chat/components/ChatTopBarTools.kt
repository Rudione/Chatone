package io.rudione.chatone.presentation.chat.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_macro_tooltip
import chatone.composeapp.generated.resources.main_channel_badges_bits
import chatone.composeapp.generated.resources.points_balance_description
import chatone.composeapp.generated.resources.reward_queue_title
import chatone.composeapp.generated.resources.ui_mod_mode
import chatone.composeapp.generated.resources.ui_mod_panel
import chatone.composeapp.generated.resources.ui_refresh
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.Macro
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.RefreshCw
import io.rudione.chatone.icons.lucide.Swords
import io.rudione.chatone.icons.lucide.Wrench
import io.rudione.chatone.presentation.chat.points.PointsButton
import io.rudione.chatone.presentation.chat.points.claimLabel
import io.rudione.chatone.presentation.chat.points.pointsGainBurst
import io.rudione.chatone.presentation.components.TactileIconButton
import io.rudione.chatone.presentation.components.TactileIconButtonDefaults
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.onSecondaryClick
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.presentation.settings.components.MacroIcon
import io.rudione.chatone.util.format.groupedNumber
import org.jetbrains.compose.resources.stringResource

@Immutable
internal data class TopBarToolsModel(
    val channelLogin: String,
    val isMod: Boolean,
    val modModeEnabled: Boolean,
    val modPanelOpen: Boolean,
    val showRewardQueue: Boolean,
    val pinnedMacros: List<Macro>,
    val points: TopBarPoints
)

@Immutable
internal class TopBarActionCallbacks(
    val onRefresh: () -> Unit,
    val onOpenPointsBits: () -> Unit,
    val onToggleModMode: () -> Unit,
    val onOpenModPanel: () -> Unit,
    val onExecuteMacro: (Macro) -> Unit,
    val onEditMacro: (Macro) -> Unit,
    val onPointsWanted: () -> Unit
)

@Composable
internal fun TopBarTools(
    model: TopBarToolsModel,
    metrics: TopBarMetrics,
    callbacks: TopBarActionCallbacks
) {
    RefreshButton(metrics = metrics, onRefresh = callbacks.onRefresh)
    PointsSlot(points = model.points, metrics = metrics, callbacks = callbacks)
    if (!model.isMod) return
    if (model.pinnedMacros.isNotEmpty()) {
        TopBarDivider(metrics)
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (metrics.compact) 2.dp else 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = if (metrics.compact) 0.dp else 4.dp)
        ) {
            model.pinnedMacros.forEach { macro ->
                LiquidGlassTooltipBox(
                    tooltip = stringResource(
                        Res.string.chat_macro_tooltip,
                        macro.name.ifBlank { macro.icon })
                ) {
                    MacroQuickButton(
                        macro = macro,
                        size = metrics.macro,
                        iconSize = metrics.macroIcon,
                        onRun = { callbacks.onExecuteMacro(macro) },
                        onEdit = { callbacks.onEditMacro(macro) }
                    )
                }
            }
        }
    }
    TopBarDivider(metrics)
    ModTools(model = model, metrics = metrics, callbacks = callbacks)
}

@Composable
private fun RefreshButton(metrics: TopBarMetrics, onRefresh: () -> Unit) {
    var spinning by remember { mutableStateOf(false) }
    val rotation = animateFloatAsState(
        targetValue = if (spinning) 360f else 0f,
        animationSpec = tween(500),
        finishedListener = { spinning = false }
    )
    TactileIconButton(
        onClick = {
            spinning = true
            onRefresh()
        },
        size = metrics.button
    ) { tint ->
        Icon(
            Lucide.RefreshCw,
            contentDescription = stringResource(Res.string.ui_refresh),
            tint = tint,
            modifier = Modifier.size(metrics.icon).graphicsLayer { rotationZ = rotation.value }
        )
    }
}

@Composable
private fun PointsSlot(
    points: TopBarPoints,
    metrics: TopBarMetrics,
    callbacks: TopBarActionCallbacks
) {
    PointsBalanceTooltipBox(points = points, onWanted = callbacks.onPointsWanted) {
        Box(
            modifier = Modifier
                .zIndex(1f)
                .pointsGainBurst(
                    gain = points.gain,
                    color = MaterialTheme.colorScheme.primary,
                    textStyle = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    )
                )
        ) {
            PointsButton(
                claim = points.claim,
                claiming = points.claiming,
                gainSeq = points.gain?.seq?.toInt() ?: 0,
                size = metrics.button,
                iconSize = metrics.icon,
                contentDescription = stringResource(Res.string.main_channel_badges_bits),
                onOpen = callbacks.onOpenPointsBits,
                onClaim = points.onClaim,
                drop = points.drop,
                onDropTap = points.onDropTap
            )
        }
    }
}

@Composable
private fun ModTools(
    model: TopBarToolsModel,
    metrics: TopBarMetrics,
    callbacks: TopBarActionCallbacks
) {
    val modModeLabel = stringResource(Res.string.ui_mod_mode)
    LiquidGlassTooltipBox(tooltip = modModeLabel) {
        TactileIconButton(
            onClick = callbacks.onToggleModMode,
            size = metrics.button,
            checked = model.modModeEnabled
        ) { tint ->
            Icon(
                Lucide.Swords,
                contentDescription = modModeLabel,
                tint = tint,
                modifier = Modifier.size(metrics.icon)
            )
        }
    }
    if (ChannelRef.isTwitchKey(model.channelLogin)) {
        val modPanelLabel = stringResource(Res.string.ui_mod_panel)
        LiquidGlassTooltipBox(tooltip = modPanelLabel) {
            TactileIconButton(
                onClick = callbacks.onOpenModPanel,
                size = metrics.button,
                checked = model.modPanelOpen,
                colors = TactileIconButtonDefaults.colors(
                    checkedContainer = MaterialTheme.colorScheme.secondaryContainer,
                    checkedContent = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) { tint ->
                Icon(
                    Lucide.Wrench,
                    contentDescription = modPanelLabel,
                    tint = tint,
                    modifier = Modifier.size(metrics.icon)
                )
            }
        }
    } else if (model.showRewardQueue) {
        val queueLabel = stringResource(Res.string.reward_queue_title)
        LiquidGlassTooltipBox(tooltip = queueLabel) {
            TactileIconButton(onClick = callbacks.onOpenModPanel, size = metrics.button) { tint ->
                Icon(
                    Lucide.Gift,
                    contentDescription = queueLabel,
                    tint = tint,
                    modifier = Modifier.size(metrics.icon)
                )
            }
        }
    }
}

@Composable
private fun TopBarDivider(metrics: TopBarMetrics) {
    if (!metrics.compact) return
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = DIVIDER_ALPHA)
    Spacer(
        Modifier
            .padding(horizontal = metrics.clusterGap)
            .width(1.dp)
            .height(metrics.button * 0.5f)
            .drawBehind { drawRect(color) }
    )
}

@Composable
private fun PointsBalanceTooltipBox(
    points: TopBarPoints,
    onWanted: () -> Unit,
    content: @Composable () -> Unit
) {
    val fallback = stringResource(Res.string.main_channel_badges_bits)
    LiquidGlassTooltipBox(
        tooltipContent = {
            LaunchedEffect(Unit) { onWanted() }
            val balance = points.balance
            val claim = points.claim
            Column {
                if (claim != null) {
                    Text(
                        text = claimLabel(claim),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (balance == null) {
                    if (claim == null) {
                        Text(
                            text = fallback,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    val formatted = groupedNumber(balance)
                    val description =
                        stringResource(Res.string.points_balance_description, formatted)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) {
                            contentDescription = description
                        }
                    ) {
                        CurrencyIcon(
                            "POINTS",
                            points.iconUrl,
                            size = 14,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MacroQuickButton(
    macro: Macro,
    size: Dp,
    iconSize: Dp,
    onRun: () -> Unit,
    onEdit: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val ink = MaterialTheme.colorScheme.onSurface
    val container = animateColorAsState(
        ink.copy(
            alpha = when {
                pressed -> 0.16f
                hovered -> 0.11f
                else -> 0.055f
            }
        ),
        tween(MACRO_FADE_MS),
        label = "macroContainer"
    )
    val border = animateColorAsState(
        ink.copy(alpha = if (hovered) 0.18f else 0.07f),
        tween(MACRO_FADE_MS),
        label = "macroBorder"
    )
    val shape = remember(size) { RoundedCornerShape(size * MACRO_CORNER) }
    Box(
        modifier = Modifier
            .size(size)
            .tactilePress(interaction, pressedScale = 0.86f)
            .clip(shape)
            .drawBehind { drawRect(container.value) }
            .animatedBorder(1.dp, shape) { border.value }
            .onSecondaryClick(onEdit)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onLongClick = onEdit,
                onClick = onRun
            )
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        MacroIcon(
            macro.icon,
            size = iconSize,
            fontSize = (iconSize.value * 0.86f).sp,
            tint = if (hovered) ink else ink.copy(alpha = 0.86f)
        )
    }
}

private const val DIVIDER_ALPHA = 0.1f
private const val MACRO_FADE_MS = 120
private const val MACRO_CORNER = 0.3f
