package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.add_channel
import chatone.composeapp.generated.resources.chat_mentions_tab
import chatone.composeapp.generated.resources.chat_whisper_tab
import chatone.composeapp.generated.resources.main_collapse_mini_rail
import chatone.composeapp.generated.resources.main_open_sidebar
import io.rudione.chatone.domain.model.ChannelTab
import io.rudione.chatone.icons.lucide.AtSign
import io.rudione.chatone.icons.lucide.ChevronRight
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessageCircle
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.presentation.components.AnimatedMenuIcon
import io.rudione.chatone.presentation.components.LocalSidebarExpanded
import io.rudione.chatone.presentation.components.TactileIconButton
import io.rudione.chatone.presentation.components.motion.IconMotion
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class MiniRailCallbacks(
    val onToggleSidebar: () -> Unit,
    val onSelect: (ChannelTab) -> Unit,
    val onToggleFolder: (String) -> Unit,
    val onOpenLink: (ChannelTab) -> Unit,
    val onReorder: (from: String, to: String) -> Unit,
    val onMentions: () -> Unit,
    val onWhispers: () -> Unit,
    val onAddChannel: () -> Unit,
    val onCollapse: () -> Unit
)

@Composable
internal fun MiniRailPill(
    nodes: List<MiniRailNode>,
    activeLogin: String?,
    showPlatforms: Boolean,
    mentions: Int,
    whispers: Int,
    revealed: Boolean,
    showMenu: Boolean,
    metrics: MiniRailMetrics,
    drag: MiniRailDragState,
    callbacks: MiniRailCallbacks
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(metrics.gap),
        modifier = Modifier.height(metrics.height).padding(horizontal = EDGE)
    ) {
        RevealSlot(revealed) {
            MiniRailAction(
                icon = Lucide.ChevronRight,
                motion = IconMotion.Tilt,
                label = stringResource(Res.string.main_collapse_mini_rail),
                metrics = metrics,
                onClick = callbacks.onCollapse
            )
        }
        RevealSlot(revealed) {
            MiniRailAction(
                icon = Lucide.Plus,
                motion = IconMotion.Plus,
                label = stringResource(Res.string.add_channel),
                metrics = metrics,
                onClick = callbacks.onAddChannel
            )
        }
        RevealSlot(revealed || whispers > 0) {
            MiniRailAction(
                icon = Lucide.MessageCircle,
                motion = IconMotion.Bubble,
                label = stringResource(Res.string.chat_whisper_tab),
                metrics = metrics,
                onClick = callbacks.onWhispers,
                count = whispers
            )
        }
        RevealSlot(revealed || mentions > 0) {
            MiniRailAction(
                icon = Lucide.AtSign,
                motion = IconMotion.Mention,
                label = stringResource(Res.string.chat_mentions_tab),
                metrics = metrics,
                onClick = callbacks.onMentions,
                count = mentions
            )
        }
        MiniRailStrip(
            nodes = nodes,
            activeLogin = activeLogin,
            showPlatforms = showPlatforms,
            metrics = metrics,
            drag = drag,
            onSelect = callbacks.onSelect,
            onToggleFolder = callbacks.onToggleFolder,
            onOpenLink = callbacks.onOpenLink,
            onDrop = callbacks.onReorder
        )
        if (showMenu) {
            TactileIconButton(onClick = callbacks.onToggleSidebar, size = metrics.cell) { tint ->
                AnimatedMenuIcon(
                    expanded = LocalSidebarExpanded.current,
                    contentDescription = stringResource(Res.string.main_open_sidebar),
                    tint = tint,
                    modifier = Modifier.size(metrics.icon)
                )
            }
        }
    }
}

@Composable
private fun RowScope.RevealSlot(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandHorizontally(spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) +
            scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), REVEAL_SCALE) +
            fadeIn(tween(REVEAL_FADE_MS)),
        exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMedium)) +
            scaleOut(tween(REVEAL_FADE_MS), REVEAL_SCALE) +
            fadeOut(tween(REVEAL_FADE_MS))
    ) { content() }
}

private val EDGE = 2.dp
private const val REVEAL_SCALE = 0.5f
private const val REVEAL_FADE_MS = 120
