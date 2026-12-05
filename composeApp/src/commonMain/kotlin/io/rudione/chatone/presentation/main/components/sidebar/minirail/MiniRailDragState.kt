package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import kotlin.math.abs

@Stable
internal class MiniRailDragState {
    var dragging by mutableStateOf<String?>(null)
        private set
    var target by mutableStateOf<String?>(null)
        private set
    var offsetX by mutableFloatStateOf(0f)
        private set

    private var startX = 0f
    private val anchors = HashMap<String, LayoutCoordinates>()

    fun place(login: String, coordinates: LayoutCoordinates) {
        anchors[login] = coordinates
    }

    fun start(login: String) {
        dragging = login
        offsetX = 0f
        startX = anchors[login]?.centerX() ?: 0f
        target = null
    }

    fun move(deltaX: Float, reach: Float) {
        val login = dragging ?: return
        offsetX += deltaX
        target = nearest(startX + offsetX, login, reach)
    }

    fun finish(): Pair<String, String>? {
        val from = dragging
        val to = target
        reset()
        return if (from != null && to != null && from != to) from to to else null
    }

    fun reset() {
        dragging = null
        target = null
        offsetX = 0f
        startX = 0f
    }

    private fun nearest(centerX: Float, exclude: String, reach: Float): String? {
        var best: String? = null
        var bestDistance = reach
        val iterator = anchors.entries.iterator()
        while (iterator.hasNext()) {
            val (login, coordinates) = iterator.next()
            val center = coordinates.centerX()
            if (center == null) {
                iterator.remove()
                continue
            }
            if (login == exclude) continue
            val distance = abs(center - centerX)
            if (distance < bestDistance) {
                best = login
                bestDistance = distance
            }
        }
        return best
    }
}

internal fun Modifier.miniRailDraggable(
    login: String,
    drag: MiniRailDragState,
    reach: Float,
    onDrop: (from: String, to: String) -> Unit
): Modifier = onPlaced { drag.place(login, it) }
    .pointerInput(login, drag) {
        detectDragGesturesAfterLongPress(
            onDragStart = { drag.start(login) },
            onDrag = { change, delta ->
                change.consume()
                drag.move(delta.x, reach)
            },
            onDragEnd = { drag.finish()?.let { (from, to) -> onDrop(from, to) } },
            onDragCancel = drag::reset
        )
    }

private fun LayoutCoordinates.centerX(): Float? {
    if (!isAttached) return null
    val bounds = boundsInRoot()
    return bounds.left + bounds.width / 2f
}
