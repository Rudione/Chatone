package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChannelTab
import io.rudione.chatone.presentation.main.components.sidebar.parseFolderColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun MiniRailStrip(
    nodes: List<MiniRailNode>,
    activeLogin: String?,
    showPlatforms: Boolean,
    metrics: MiniRailMetrics,
    drag: MiniRailDragState,
    onSelect: (ChannelTab) -> Unit,
    onToggleFolder: (String) -> Unit,
    onOpenLink: (ChannelTab) -> Unit,
    onDrop: (from: String, to: String) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(metrics.gap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(metrics.cell)
            .widthIn(max = metrics.maxStripWidth)
            .wheelScroll(listState, scope)
    ) {
        items(
            nodes,
            key = { it.key },
            contentType = { if (it is MiniRailNode.Folder) FOLDER else CHANNEL }) { node ->
            when (node) {
                is MiniRailNode.Folder -> MiniRailFolderItem(node.folder, metrics) {
                    onToggleFolder(
                        node.folder.id
                    )
                }

                is MiniRailNode.Channel -> {
                    val tab = node.tab
                    val tint =
                        remember(node.folderColor) { node.folderColor?.let(::parseFolderColor) }
                    val platform = remember(tab.login, showPlatforms) {
                        if (showPlatforms) ChannelRef.platformOfKey(tab.login) else null
                    }
                    MiniRailChannelItem(
                        tab = tab,
                        active = tab.login == activeLogin,
                        folderTint = tint,
                        platform = platform,
                        metrics = metrics,
                        drag = drag,
                        onSelect = { onSelect(tab) },
                        onOpenLink = { onOpenLink(tab) },
                        onDrop = onDrop
                    )
                }
            }
        }
    }
}

private fun Modifier.wheelScroll(state: LazyListState, scope: CoroutineScope): Modifier =
    pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll) continue
                val delta = event.changes.firstOrNull()?.scrollDelta?.let { it.y + it.x } ?: 0f
                if (delta == 0f) continue
                scope.launch { state.scrollBy(delta * WHEEL_SPEED) }
                event.changes.forEach { it.consume() }
            }
        }
    }

private const val WHEEL_SPEED = 5f
private const val FOLDER = "rail_folder"
private const val CHANNEL = "rail_channel"
