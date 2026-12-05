package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.presentation.components.LiquidGlassSurface
import io.rudione.chatone.presentation.main.MainEvent
import io.rudione.chatone.presentation.main.MainState
import io.rudione.chatone.presentation.main.components.sidebar.rememberMixesPlatforms
import io.rudione.chatone.presentation.theme.ChatoneTheme
import io.rudione.chatone.presentation.theme.LocalWallpaperController
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

@Composable
internal fun MiniRail(
    state: MainState,
    showMenu: Boolean,
    onEvent: (MainEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = remember { MiniRailMetrics.current() }
    val nodes = remember(state.folders, state.openChannels) { miniRailNodes(state.folders, state.openChannels) }
    val showPlatforms = rememberMixesPlatforms(state)
    val drag = remember { MiniRailDragState() }
    val callbacks = rememberMiniRailCallbacks(state, onEvent)
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val revealed = rememberLingering(hovered || metrics.touch || drag.dragging != null)
    val extra = ChatoneTheme.extraColors
    val glow = LocalWallpaperController.current.state.glowEffectsEnabled
    LiquidGlassSurface(
        modifier = modifier
            .then(if (glow) Modifier.shadow(SHADOW, CircleShape, ambientColor = extra.shadowColor, spotColor = extra.elevatedShadow) else Modifier)
            .hoverable(hover),
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        backgroundAlphaHigh = GLASS_HIGH,
        backgroundAlphaLow = GLASS_LOW,
        forceGlass = true
    ) {
        AnimatedContent(
            targetState = state.miniRailCollapsed,
            contentAlignment = Alignment.CenterEnd,
            transitionSpec = {
                (fadeIn(tween(FADE_IN_MS, delayMillis = FADE_DELAY_MS)) +
                    scaleIn(spring(stiffness = Spring.StiffnessMediumLow), MORPH_SCALE, TransformOrigin(1f, 0.5f)))
                    .togetherWith(fadeOut(tween(FADE_OUT_MS)))
                    .using(SizeTransform(clip = true) { _, _ -> spring(dampingRatio = MORPH_DAMPING, stiffness = Spring.StiffnessMediumLow) })
            },
            label = "miniRailMorph"
        ) { collapsed ->
            if (collapsed) {
                MiniRailNub(
                    metrics = metrics,
                    attention = state.unreadMentionsCount > 0 || state.totalUnreadWhispers > 0,
                    onExpand = { onEvent(MainEvent.SetMiniRailCollapsed(false)) }
                )
            } else {
                MiniRailPill(
                    nodes = nodes,
                    activeLogin = state.activeChannelLogin,
                    showPlatforms = showPlatforms,
                    mentions = state.unreadMentionsCount,
                    whispers = state.totalUnreadWhispers,
                    revealed = revealed,
                    showMenu = showMenu,
                    metrics = metrics,
                    drag = drag,
                    callbacks = callbacks
                )
            }
        }
    }
}

@Composable
private fun rememberMiniRailCallbacks(state: MainState, onEvent: (MainEvent) -> Unit): MiniRailCallbacks {
    val registry = koinInject<PlatformRegistry>()
    val uriHandler = LocalUriHandler.current
    val channels by rememberUpdatedState(state.openChannels)
    val send by rememberUpdatedState(onEvent)
    return remember(registry, uriHandler) {
        MiniRailCallbacks(
            onToggleSidebar = { send(MainEvent.ToggleSidebar) },
            onSelect = { send(MainEvent.SelectChannel(it.login)) },
            onToggleFolder = { send(MainEvent.ToggleFolder(it)) },
            onOpenLink = { tab ->
                runCatching { ChannelRef.fromKey(tab.login)?.let(registry::linkOf)?.let(uriHandler::openUri) }
            },
            onReorder = { from, to ->
                val fromIndex = channels.indexOfFirst { it.login == from }
                val toIndex = channels.indexOfFirst { it.login == to }
                if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) send(MainEvent.ReorderChannels(fromIndex, toIndex))
            },
            onMentions = { send(MainEvent.ToggleMentionsFeed) },
            onWhispers = { send(MainEvent.ToggleWhisperPanel) },
            onAddChannel = { send(MainEvent.ShowAddChannelDialog) },
            onCollapse = { send(MainEvent.SetMiniRailCollapsed(true)) }
        )
    }
}

@Composable
private fun rememberLingering(active: Boolean): Boolean {
    var shown by remember { mutableStateOf(active) }
    LaunchedEffect(active) {
        if (active) {
            shown = true
        } else {
            delay(LINGER_MS)
            shown = false
        }
    }
    return shown
}

private val SHADOW = 6.dp
private const val GLASS_HIGH = 0.95f
private const val GLASS_LOW = 0.88f
private const val FADE_IN_MS = 160
private const val FADE_DELAY_MS = 70
private const val FADE_OUT_MS = 90
private const val MORPH_SCALE = 0.82f
private const val MORPH_DAMPING = 0.78f
private const val LINGER_MS = 420L
