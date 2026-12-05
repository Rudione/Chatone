package io.rudione.chatone.presentation.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.ui_menu
import io.rudione.chatone.data.remote.TwitchIrcClient
import io.rudione.chatone.data.remote.dto.ChannelData
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.Macro
import io.rudione.chatone.presentation.channelmenu.ChannelOptionsMenu
import io.rudione.chatone.presentation.channelmenu.busChannelMenu
import io.rudione.chatone.presentation.chat.LocalChatSurfaceStyle
import io.rudione.chatone.presentation.chat.RoomState
import io.rudione.chatone.presentation.chat.drops.DropNotice
import io.rudione.chatone.presentation.chat.multichat.ChatTopBarAddPanelButton
import io.rudione.chatone.presentation.chat.multichat.horizontalMouseWheelScrollModifier
import io.rudione.chatone.presentation.chat.points.PointsClaim
import io.rudione.chatone.presentation.chat.points.PointsGain
import io.rudione.chatone.presentation.components.layout.BreakpointBox
import io.rudione.chatone.presentation.components.AnimatedMenuIcon
import io.rudione.chatone.presentation.components.ChatoneCountBadge
import io.rudione.chatone.presentation.components.LocalSidebarExpanded
import io.rudione.chatone.presentation.components.TactileIconButton
import io.rudione.chatone.presentation.components.TactileIconButtonDefaults
import io.rudione.chatone.presentation.components.onUnclaimedSecondaryClick
import io.rudione.chatone.presentation.stream.StreamWatchButton
import io.rudione.chatone.presentation.theme.LocalWallpaperController
import io.rudione.chatone.presentation.theme.panelBlur
import io.rudione.chatone.presentation.theme.topBarBackgroundColor
import org.jetbrains.compose.resources.stringResource
import io.rudione.chatone.presentation.chat.components.tools.ChatToolDock

@Composable
internal fun ChatTopBar(
    channelLogin: String,
    channelDisplayName: String = "",
    liveStream: ChannelData? = null,
    connectionState: TwitchIrcClient.ConnectionState,
    roomState: RoomState,
    isMod: Boolean,
    modModeEnabled: Boolean,
    modPanelOpen: Boolean = false,
    showRewardQueue: Boolean = false,
    pinnedMacros: List<Macro> = emptyList(),
    onBack: () -> Unit,
    onToggleModMode: () -> Unit,
    onOpenModPanel: () -> Unit = {},
    onExecuteMacro: (Macro) -> Unit = {},
    onEditMacro: (Macro) -> Unit = {},
    onRefresh: () -> Unit = {},
    onReconnect: () -> Unit = {},
    onOpenPointsBits: () -> Unit = {},
    points: TopBarPoints = TopBarPoints(),
    isCompact: Boolean = false,
    showMenuButton: Boolean = false,
    menuBadgeCount: Int = 0,
    barHeight: Dp = ChatTopBarSizing.defaultHeight.dp,
    onOpenStreamDashboard: (() -> Unit)? = null,
    dock: ChatToolDock = ChatToolDock.None
) {
    val topBarWallpaper = LocalWallpaperController.current.state
    val topBarBlur =
        if (topBarWallpaper.glowEffectsEnabled) topBarWallpaper.panelColorConfig.topBarBlurRadius else 0f
    val topBarColor = topBarBackgroundColor(topBarWallpaper, MaterialTheme.colorScheme.surfaceContainer)
    val surfaceStyle = LocalChatSurfaceStyle.current
    val metrics = remember(barHeight) { TopBarMetrics.forHeight(barHeight) }
    val actions = remember(onRefresh, onOpenPointsBits, onToggleModMode, onOpenModPanel, onExecuteMacro, onEditMacro) {
        TopBarActionCallbacks(onRefresh, onOpenPointsBits, onToggleModMode, onOpenModPanel, onExecuteMacro, onEditMacro)
    }
    val channelMenu = remember(channelLogin, isMod, onOpenStreamDashboard) {
        busChannelMenu(channelLogin, canSeeViewers = isMod && ChannelRef.isTwitchKey(channelLogin), onOpenDashboard = onOpenStreamDashboard)
    }
    var barMenuAt by remember { mutableStateOf<Dp?>(null) }
    val density = LocalDensity.current
    val tools = TopBarToolsModel(
        channelLogin = channelLogin,
        isMod = isMod,
        modModeEnabled = modModeEnabled,
        modPanelOpen = modPanelOpen,
        showRewardQueue = showRewardQueue,
        pinnedMacros = pinnedMacros,
        points = points,
        dock = dock
    )

    BreakpointBox<Boolean>(
        bucketOf = { width, _, _ -> width < NarrowBarWidth },
        modifier = Modifier.fillMaxWidth()
    ) { narrowBar, _ ->
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(topBarColor)
                .then(if (topBarBlur > 0f) Modifier.panelBlur(topBarBlur) else Modifier)
                .then(if (metrics.compact) Modifier.topBarFinish() else Modifier)
        )
        val headerScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .height(metrics.barHeight)
                .onUnclaimedSecondaryClick { at -> barMenuAt = with(density) { at.x.toDp() } }
                .then(if (surfaceStyle.scrollableHeader) Modifier.horizontalScroll(headerScrollState) else Modifier)
                .padding(horizontal = if (metrics.compact) 5.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showMenuButton) {
                TopBarMenuButton(onClick = onBack, metrics = metrics, badgeCount = menuBadgeCount)
            }
            ChannelHeaderBlock(
                channelLogin = channelLogin,
                channelDisplayName = channelDisplayName,
                liveStream = liveStream,
                connectionState = connectionState,
                onReconnect = onReconnect,
                channelMenu = channelMenu,
                metrics = metrics,
                singleLine = metrics.barHeight < SingleLineHeaderBelow,
                compactLatency = narrowBar
            )
            val toolbarScrollState = rememberScrollState()
            Row(
                modifier = if (surfaceStyle.scrollableHeader) {
                    Modifier
                } else {
                    Modifier
                        .weight(1f, fill = true)
                        .horizontalScroll(toolbarScrollState)
                        .then(horizontalMouseWheelScrollModifier(toolbarScrollState))
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (surfaceStyle.showWatchButton) {
                    StreamWatchButton(
                        channelLogin = channelLogin,
                        buttonSize = metrics.button,
                        iconSize = metrics.icon + 2.dp
                    )
                }
                TopBarTools(model = tools, metrics = metrics, callbacks = actions)
                ChatTopBarAddPanelButton(
                    currentChannel = channelLogin,
                    buttonSize = metrics.button,
                    iconSize = metrics.icon
                )
            }
        }
        ChannelOptionsMenu(
            expanded = barMenuAt != null,
            onDismissRequest = { barMenuAt = null },
            model = channelMenu,
            offset = DpOffset(barMenuAt ?: 0.dp, 0.dp)
        )
    }
}

@Composable
private fun TopBarMenuButton(onClick: () -> Unit, metrics: TopBarMetrics, badgeCount: Int) {
    Box {
        TactileIconButton(
            onClick = onClick,
            size = metrics.button,
            colors = TactileIconButtonDefaults.colors(content = MaterialTheme.colorScheme.onSurface)
        ) { tint ->
            AnimatedMenuIcon(
                expanded = LocalSidebarExpanded.current,
                contentDescription = stringResource(Res.string.ui_menu),
                tint = tint,
                modifier = Modifier.size(metrics.icon + 2.dp)
            )
        }
        ChatoneCountBadge(
            count = badgeCount,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 3.dp, y = (-2).dp)
        )
    }
}

@Composable
private fun Modifier.topBarFinish(): Modifier {
    val sheen = MaterialTheme.colorScheme.onSurface.copy(alpha = SHEEN_ALPHA)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = HAIRLINE_ALPHA)
    return drawWithCache {
        val glaze = Brush.verticalGradient(listOf(sheen, Color.Transparent))
        val stroke = 1.dp.toPx().coerceAtLeast(1f)
        onDrawBehind {
            drawRect(glaze)
            drawLine(
                hairline,
                Offset(0f, size.height - stroke / 2f),
                Offset(size.width, size.height - stroke / 2f),
                strokeWidth = stroke
            )
        }
    }
}

@Immutable
data class TopBarPoints(
    val balance: Long? = null,
    val iconUrl: String? = null,
    val claim: PointsClaim? = null,
    val claiming: Boolean = false,
    val gain: PointsGain? = null,
    val drop: DropNotice? = null,
    val onWanted: () -> Unit = {},
    val onClaim: () -> Unit = {},
    val onDropTap: () -> Unit = {}
)

private val NarrowBarWidth = 360.dp
private val SingleLineHeaderBelow = 34.dp
private const val SHEEN_ALPHA = 0.028f
private const val HAIRLINE_ALPHA = 0.07f
