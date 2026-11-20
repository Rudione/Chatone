package io.rudione.chatone.presentation.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.rudione.chatone.presentation.components.PortalPopup
import kotlinx.coroutines.delay

private const val SHOW_DELAY_MS = 300L
private const val POINTER_GAP_X = 16
private const val POINTER_GAP_BELOW = 24
private const val POINTER_GAP_ABOVE = 8
private const val EDGE_MARGIN = 8

private val HoverPopupProperties = PopupProperties(
    focusable = false,
    dismissOnBackPress = false,
    dismissOnClickOutside = false,
    clippingEnabled = false
)

@Composable
internal fun LinkHoverAnchor(handle: LinkHoverHandle) {
    val hover by remember(handle) { derivedStateOf { handle.active } }
    val target = hover ?: return
    var shown by remember(target) { mutableStateOf(false) }
    LaunchedEffect(target) {
        delay(SHOW_DELAY_MS)
        shown = true
    }
    if (!shown) return
    val position = remember(target.pointer) { PointerSidePosition(target.pointer) }
    PortalPopup(position, properties = HoverPopupProperties) {
        LinkHoverPopup(url = target.url, onPointerArrived = handle::dismiss)
    }
}

private class PointerSidePosition(private val pointer: IntOffset) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = anchorBounds.left + pointer.x + POINTER_GAP_X
        val below = anchorBounds.top + pointer.y + POINTER_GAP_BELOW
        val above = anchorBounds.top + pointer.y - popupContentSize.height - POINTER_GAP_ABOVE
        val y = if (below + popupContentSize.height > windowSize.height) above else below
        val maxX = windowSize.width - popupContentSize.width - EDGE_MARGIN
        return IntOffset(if (x > maxX) maxX.coerceAtLeast(0) else x, y)
    }
}
