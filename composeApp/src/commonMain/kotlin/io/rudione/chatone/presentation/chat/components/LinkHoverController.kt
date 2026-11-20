package io.rudione.chatone.presentation.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset

@Immutable
internal data class LinkHover(val owner: Any, val url: String, val pointer: IntOffset)

@Stable
internal class LinkHoverController {
    var current: LinkHover? by mutableStateOf(null)
        private set

    fun hover(owner: Any, url: String?, pointer: IntOffset) {
        val active = current
        current = when {
            url == null -> null
            active != null && active.owner === owner && active.url == url -> active
            else -> LinkHover(owner, url, pointer)
        }
    }

    fun leave(owner: Any) {
        if (current?.owner === owner) current = null
    }

    fun dismiss() {
        current = null
    }
}

internal val LocalLinkHover = staticCompositionLocalOf { LinkHoverController() }

@Stable
internal class LinkHoverHandle(private val controller: LinkHoverController) {
    val active: LinkHover? get() = controller.current?.takeIf { it.owner === this }

    fun hover(url: String?, pointer: IntOffset) = controller.hover(this, url, pointer)

    fun leave() = controller.leave(this)

    fun dismiss() = controller.dismiss()
}

@Composable
internal fun rememberLinkHover(): LinkHoverHandle {
    val controller = LocalLinkHover.current
    val handle = remember(controller) { LinkHoverHandle(controller) }
    DisposableEffect(handle) { onDispose { handle.leave() } }
    return handle
}

internal fun TextLayoutResult.urlAt(text: AnnotatedString, position: Offset): String? {
    val line = getLineForVerticalPosition(position.y)
    if (position.y < getLineTop(line) || position.y > getLineBottom(line)) return null
    if (position.x < getLineLeft(line) || position.x > getLineRight(line)) return null
    val offset = getOffsetForPosition(position)
    return text.getStringAnnotations(URL_TAG, offset, offset).firstOrNull()?.item
}

private const val URL_TAG = "url"
