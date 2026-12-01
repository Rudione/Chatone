package io.rudione.chatone.presentation.main.components.sidebar

import org.koin.compose.koinInject
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.presentation.components.platform.PlatformCornerBadge
import io.rudione.chatone.presentation.components.motion.IconMotion
import io.rudione.chatone.presentation.components.motion.MotionIcon
import io.rudione.chatone.presentation.components.LocalSidebarExpanded
import io.rudione.chatone.presentation.components.AnimatedMenuIcon
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.add_channel
import chatone.composeapp.generated.resources.chat_mentions_tab
import chatone.composeapp.generated.resources.chat_whisper_tab
import chatone.composeapp.generated.resources.main_collapse_mini_rail
import chatone.composeapp.generated.resources.main_open_sidebar
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.consumeAllChanges
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import io.rudione.chatone.presentation.components.LiquidGlassSurface
import io.rudione.chatone.presentation.theme.ChatoneTheme
import io.rudione.chatone.presentation.theme.LocalWallpaperController
import kotlinx.coroutines.launch
import io.rudione.chatone.presentation.main.MainState
import io.rudione.chatone.presentation.main.MainEvent
import io.rudione.chatone.domain.model.ChannelFolder
import io.rudione.chatone.domain.model.ChannelTab
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.ChatoneCountBadge
import io.rudione.chatone.icons.lucide.AtSign
import io.rudione.chatone.icons.lucide.ChevronLeft
import io.rudione.chatone.icons.lucide.Folder
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessageCircle
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.presentation.components.PortalPopup
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.window.PopupProperties
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MiniRail(
    state: MainState,
    onEvent: (MainEvent) -> Unit,
    modifier: Modifier = Modifier,
    onCollapseRail: () -> Unit = {}
) {
    val extra = ChatoneTheme.extraColors
    val uriHandler = LocalUriHandler.current
    val registry = koinInject<PlatformRegistry>()
    val showPlatforms = rememberMixesPlatforms(state)
    val coroutineScope = rememberCoroutineScope()
    val railScrollState = rememberLazyListState()
    val density = LocalDensity.current

    var railDragLogin by remember { mutableStateOf<String?>(null) }
    var railDragFromIndex by remember { mutableStateOf<Int?>(null) }
    var railDragOffset by remember { mutableStateOf(Offset.Zero) }
    var railDragStartCenterX by remember { mutableStateOf(0f) }
    var railDropTargetLogin by remember { mutableStateOf<String?>(null) }
    val railItemCoordinates = remember { HashMap<String, LayoutCoordinates>() }
    val tooltipOffsetYPx = with(density) { 28.dp.roundToPx() }
    val glowEnabled = LocalWallpaperController.current.state.glowEffectsEnabled

    LiquidGlassSurface(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 22.dp).then(
            if (glowEnabled) Modifier.shadow(
                8.dp,
                RoundedCornerShape(16.dp),
                ambientColor = extra.shadowColor,
                spotColor = extra.elevatedShadow
            ) else Modifier
        ),
        contentPadding = PaddingValues(2.dp),
        backgroundAlphaHigh = 0.95f,
        backgroundAlphaLow = 0.88f,
        forceGlass = true
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            ChatoneIconButton(
                onClick = onCollapseRail,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Lucide.ChevronLeft,
                    contentDescription = stringResource(Res.string.main_collapse_mini_rail),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            ChatoneIconButton(
                onClick = { onEvent(MainEvent.ToggleSidebar) },
                modifier = Modifier.size(34.dp)
            ) {
                AnimatedMenuIcon(
                    expanded = LocalSidebarExpanded.current,
                    contentDescription = stringResource(Res.string.main_open_sidebar),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            LazyRow(
                state = railScrollState,
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(36.dp)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.type == PointerEventType.Scroll) {
                                    val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                    if (delta != 0f) {
                                        coroutineScope.launch {
                                            railScrollState.scrollBy(delta * 5f)
                                        }
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
            ) {
                val railNodes: List<Any> = run {
                    val out = mutableListOf<Any>()
                    val openByKey =
                        state.openChannels.associateBy { it.login.lowercase().removePrefix("#") }
                    val emitted = mutableSetOf<String>()
                    state.folders.forEach { f ->
                        out.add(f)
                        if (f.isExpanded) {
                            f.channels.forEach { fc ->
                                val key = fc.login.lowercase().removePrefix("#")
                                openByKey[key]?.let { out.add(it) }
                                emitted.add(key)
                            }
                        } else {
                            f.channels.forEach {
                                emitted.add(
                                    it.login.lowercase().removePrefix("#")
                                )
                            }
                        }
                    }
                    state.openChannels.forEach { ch ->
                        val key = ch.login.lowercase().removePrefix("#")
                        if (key !in emitted) out.add(ch)
                    }
                    out
                }
                val channelFolderTint: Map<String, Color> = run {
                    val map = mutableMapOf<String, Color>()
                    state.folders.forEach { f ->
                        val tint = runCatching {
                            Color(f.color.removePrefix("#").toLong(16) or 0xFF000000L)
                        }.getOrDefault(Color(0xFF9146FF))
                        f.channels.forEach { fc ->
                            map[fc.login.lowercase().removePrefix("#")] = tint
                        }
                    }
                    map
                }
                items(
                    railNodes,
                    key = { node ->
                        when (node) {
                            is ChannelFolder -> "rail_folder_${node.id}"
                            is ChannelTab -> "rail_ch_${node.login}"
                            else -> node.hashCode().toString()
                        }
                    },
                    contentType = { node -> if (node is ChannelFolder) "rail_folder" else "rail_channel" }
                ) { node ->
                    if (node is ChannelFolder) {
                        val folder = node
                        val parsedColor = parseFolderColor(folder.color)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .width(34.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEvent(MainEvent.ToggleFolder(folder.id)) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(23.dp)
                                    .clip(CircleShape)
                                    .background(parsedColor.copy(alpha = 0.18f))
                                    .border(1.dp, parsedColor.copy(alpha = 0.6f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Lucide.Folder,
                                    contentDescription = folder.name,
                                    tint = parsedColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = folder.name.take(5),
                                style = MaterialTheme.typography.labelSmall,
                                color = parsedColor,
                                fontSize = 7.sp,
                                maxLines = 1
                            )
                        }
                        return@items
                    }
                    val channel = node as ChannelTab
                    val isActive = channel.login == state.activeChannelLogin
                    var showTooltip by remember { mutableStateOf(false) }
                    var tooltipOffset by remember { mutableStateOf(IntOffset.Zero) }
                    val isDraggedItem = railDragLogin == channel.login
                    val isDragTarget = railDropTargetLogin == channel.login && !isDraggedItem
                    val folderTint = channelFolderTint[channel.login.lowercase().removePrefix("#")]

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .then(
                                if (folderTint != null) Modifier.drawBehind {
                                    val lineHeight = 2.dp.toPx()
                                    drawRect(
                                        color = folderTint,
                                        topLeft = Offset(0f, size.height - lineHeight),
                                        size = Size(
                                            size.width,
                                            lineHeight
                                        )
                                    )
                                } else Modifier
                            )
                            .onPlaced { coords -> railItemCoordinates[channel.login] = coords }
                            .pointerInput(channel.login) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        railDragLogin = channel.login
                                        railDragOffset = Offset.Zero
                                        railDragStartCenterX =
                                            railItemCoordinates[channel.login]?.railCenterXInRoot()
                                                ?: 0f
                                        railDropTargetLogin = null
                                        railDragFromIndex =
                                            state.openChannels.indexOfFirst { it.login == channel.login }
                                    },
                                    onDrag = { change, delta ->
                                        change.consume()
                                        railDragOffset += delta
                                        val currentX = railDragStartCenterX + railDragOffset.x
                                        val itemHalfWidthPx = with(density) { 18.dp.toPx() }
                                        railDropTargetLogin = railItemCoordinates.nearestRailItem(
                                            centerX = currentX,
                                            exclude = channel.login,
                                            maxDistance = itemHalfWidthPx
                                        )
                                    },
                                    onDragEnd = {
                                        val fromIdx = railDragFromIndex
                                        val toLogin = railDropTargetLogin
                                        val toIdx = if (toLogin != null)
                                            state.openChannels.indexOfFirst { it.login == toLogin }
                                                .takeIf { it >= 0 }
                                        else null
                                        if (fromIdx != null && toIdx != null && toIdx != fromIdx) {
                                            onEvent(MainEvent.ReorderChannels(fromIdx, toIdx))
                                        }
                                        railDragLogin = null
                                        railDragOffset = Offset.Zero
                                        railDragStartCenterX = 0f
                                        railDropTargetLogin = null
                                        railDragFromIndex = null
                                    },
                                    onDragCancel = {
                                        railDragLogin = null
                                        railDragOffset = Offset.Zero
                                        railDragStartCenterX = 0f
                                        railDropTargetLogin = null
                                        railDragFromIndex = null
                                    }
                                )
                            }
                            .pointerInput(channel.login) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        when (event.type) {
                                            PointerEventType.Enter -> {
                                                val pos = event.changes.firstOrNull()?.position
                                                    ?: Offset.Zero
                                                tooltipOffset = IntOffset(
                                                    pos.x.toInt() - 35,
                                                    pos.y.toInt() - tooltipOffsetYPx
                                                )
                                                showTooltip = true
                                            }

                                            PointerEventType.Move -> {
                                                val pos = event.changes.firstOrNull()?.position
                                                    ?: Offset.Zero
                                                tooltipOffset = IntOffset(
                                                    pos.x.toInt() - 35,
                                                    pos.y.toInt() - tooltipOffsetYPx
                                                )
                                            }

                                            PointerEventType.Exit -> showTooltip = false
                                            PointerEventType.Press -> if (event.buttons.isSecondaryPressed) {
                                                try {
                                                    ChannelRef.fromKey(channel.login)?.let(registry::linkOf)?.let(uriHandler::openUri)
                                                } catch (_: Exception) {
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isDraggedItem -> MaterialTheme.colorScheme.primary.copy(
                                            alpha = 0.35f
                                        )

                                        isDragTarget -> MaterialTheme.colorScheme.secondary.copy(
                                            alpha = 0.25f
                                        )

                                        isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onEvent(MainEvent.SelectChannel(channel.login)) }
                                .then(
                                    if (isActive || isDraggedItem) Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.primary,
                                        CircleShape
                                    ) else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (channel.profileImageUrl.isNotEmpty()) {
                                AsyncImage(
                                    model = channel.profileImageUrl,
                                    contentDescription = channel.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(24.dp).clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = channel.displayName.take(2).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (channel.isLive) {
                            Box(
                                modifier = Modifier.align(Alignment.TopEnd)
                                    .offset(x = 1.dp, y = (-1).dp).size(9.dp).clip(CircleShape)
                                    .background(ChatoneTheme.extraColors.live)
                                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                    .zIndex(2f)
                            )
                        }
                        ChatoneCountBadge(
                            count = channel.unreadCount,
                            modifier = Modifier.align(Alignment.BottomEnd)
                                .offset(x = 1.dp, y = 1.dp)
                                .zIndex(2f)
                        )
                        if (showPlatforms) {
                            PlatformCornerBadge(
                                platform = remember(channel.login) { ChannelRef.platformOfKey(channel.login) },
                                avatarSize = 30.dp,
                                ringColor = MaterialTheme.colorScheme.surfaceContainer,
                                corner = Alignment.BottomStart,
                                badgeSize = 12.dp
                            )
                        }
                        if (showTooltip) {
                            PortalPopup(
                                alignment = Alignment.TopStart,
                                offset = tooltipOffset,
                                properties = PopupProperties(
                                    focusable = false,
                                    dismissOnBackPress = false,
                                    dismissOnClickOutside = false
                                )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.98f))
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                        .shadow(4.dp, RoundedCornerShape(6.dp))
                                        .pointerInput(Unit) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    event.changes.forEach { it.consumeAllChanges() }
                                                }
                                            }
                                        }
                                ) {
                                    Text(
                                        text = channel.displayName.ifBlank { channel.login.replaceFirstChar { char -> char.uppercaseChar() } },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                ChatoneIconButton(
                    onClick = { onEvent(MainEvent.ToggleMentionsFeed) },
                    modifier = Modifier.size(32.dp)
                ) {
                    MotionIcon(
                        imageVector = Lucide.AtSign,
                        motion = IconMotion.Mention,
                        pulse = state.unreadMentionsCount,
                        contentDescription = stringResource(Res.string.chat_mentions_tab),
                        tint = if (state.unreadMentionsCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                ChatoneCountBadge(
                    count = state.unreadMentionsCount,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .offset(x = 1.dp, y = (-1).dp)
                        .zIndex(2f)
                )
            }

            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                ChatoneIconButton(
                    onClick = { onEvent(MainEvent.ToggleWhisperPanel) },
                    modifier = Modifier.size(32.dp)
                ) {
                    MotionIcon(
                        imageVector = Lucide.MessageCircle,
                        motion = IconMotion.Bubble,
                        pulse = state.totalUnreadWhispers,
                        contentDescription = stringResource(Res.string.chat_whisper_tab),
                        tint = if (state.totalUnreadWhispers > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                ChatoneCountBadge(
                    count = state.totalUnreadWhispers,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .offset(x = 1.dp, y = (-1).dp)
                        .zIndex(2f)
                )
            }
            ChatoneIconButton(
                onClick = { onEvent(MainEvent.ShowAddChannelDialog) },
                modifier = Modifier.size(32.dp)
            ) {
                MotionIcon(
                    imageVector = Lucide.Plus,
                    motion = IconMotion.Plus,
                    contentDescription = stringResource(Res.string.add_channel),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun LayoutCoordinates.railCenterXInRoot(): Float? {
    if (!isAttached) return null
    val bounds = boundsInRoot()
    return bounds.left + bounds.width / 2f
}

private fun MutableMap<String, LayoutCoordinates>.nearestRailItem(
    centerX: Float,
    exclude: String,
    maxDistance: Float
): String? {
    var nearest: String? = null
    var nearestDistance = maxDistance
    val iterator = entries.iterator()
    while (iterator.hasNext()) {
        val (login, coordinates) = iterator.next()
        val itemCenter = coordinates.railCenterXInRoot()
        if (itemCenter == null) {
            iterator.remove()
            continue
        }
        if (login == exclude) continue
        val distance = abs(itemCenter - centerX)
        if (distance < nearestDistance) {
            nearest = login
            nearestDistance = distance
        }
    }
    return nearest
}
