package io.rudione.chatone.presentation.chat.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import io.rudione.chatone.presentation.chat.components.tools.ChatPointsButton
import io.rudione.chatone.presentation.chat.components.tools.ChatRefreshButton
import io.rudione.chatone.presentation.chat.components.tools.ChatToolDock
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_macro_tooltip
import chatone.composeapp.generated.resources.reward_queue_title
import chatone.composeapp.generated.resources.ui_mod_mode
import chatone.composeapp.generated.resources.ui_mod_panel
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.Macro
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Swords
import io.rudione.chatone.icons.lucide.Wrench
import io.rudione.chatone.presentation.components.TactileIconButton
import io.rudione.chatone.presentation.components.TactileIconButtonDefaults
import io.rudione.chatone.presentation.components.animatedBorder
import io.rudione.chatone.presentation.components.onSecondaryClick
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.presentation.settings.components.MacroIcon
import org.jetbrains.compose.resources.stringResource

@Immutable
internal data class TopBarToolsModel(
    val channelLogin: String,
    val isMod: Boolean,
    val modModeEnabled: Boolean,
    val modPanelOpen: Boolean,
    val showRewardQueue: Boolean,
    val pinnedMacros: List<Macro>,
    val points: TopBarPoints,
    val dock: ChatToolDock = ChatToolDock.None
)

@Immutable
internal class TopBarActionCallbacks(
    val onRefresh: () -> Unit,
    val onOpenPointsBits: () -> Unit,
    val onToggleModMode: () -> Unit,
    val onOpenModPanel: () -> Unit,
    val onExecuteMacro: (Macro) -> Unit,
    val onEditMacro: (Macro) -> Unit
)

@Composable
internal fun TopBarTools(
    model: TopBarToolsModel,
    metrics: TopBarMetrics,
    callbacks: TopBarActionCallbacks
) {
    TopBarDockable(visible = !model.dock.refresh) {
        ChatRefreshButton(buttonSize = metrics.button, iconSize = metrics.icon, onRefresh = callbacks.onRefresh)
    }
    TopBarDockable(visible = !model.dock.points) {
        ChatPointsButton(points = model.points, buttonSize = metrics.button, iconSize = metrics.icon, onOpen = callbacks.onOpenPointsBits)
    }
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
private fun TopBarDockable(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(TOOL_FADE_MS)),
        exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(TOOL_FADE_MS))
    ) { content() }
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
private const val TOOL_FADE_MS = 140
