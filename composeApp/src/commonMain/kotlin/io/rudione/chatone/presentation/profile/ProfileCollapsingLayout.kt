package io.rudione.chatone.presentation.profile

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

@Stable
internal class ProfileHeaderState(initialOffset: Float = 0f) {
    var offset by mutableFloatStateOf(initialOffset)
        private set
    var range by mutableFloatStateOf(0f)
        internal set

    val progress: Float get() = if (range <= 0f) 0f else (-offset / range).coerceIn(0f, 1f)

    fun scrollBy(delta: Float): Float {
        val previous = offset.coerceIn(-range, 0f)
        offset = (previous + delta).coerceIn(-range, 0f)
        return offset - previous
    }

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (available.y < 0f) Offset(0f, scrollBy(available.y)) else Offset.Zero

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0f) Offset(0f, scrollBy(available.y)) else Offset.Zero
    }

    companion object {
        val Saver: Saver<ProfileHeaderState, Float> = Saver(save = { it.offset }, restore = { ProfileHeaderState(it) })
    }
}

@Composable
internal fun rememberProfileHeaderState(): ProfileHeaderState =
    rememberSaveable(saver = ProfileHeaderState.Saver) { ProfileHeaderState() }

@Composable
internal fun ProfileCollapsingLayout(
    state: ProfileHeaderState,
    pinnedTop: Dp,
    header: @Composable () -> Unit,
    tabs: @Composable () -> Unit,
    pages: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val drag = rememberDraggableState { state.scrollBy(it) }
    Layout(
        contents = listOf(header, tabs, pages),
        modifier = modifier.clipToBounds()
            .nestedScroll(state.connection)
            .draggable(drag, Orientation.Vertical)
    ) { (headerParts, tabParts, pageParts), constraints ->
        val width = constraints.maxWidth
        val free = Constraints(minWidth = width, maxWidth = width)
        val headerPlaceables = headerParts.map { it.measure(free) }
        val tabPlaceables = tabParts.map { it.measure(free) }
        val headerHeight = headerPlaceables.maxOfOrNull { it.height } ?: 0
        val tabsHeight = tabPlaceables.maxOfOrNull { it.height } ?: 0
        val pinned = pinnedTop.roundToPx()
        val pagesHeight = (constraints.maxHeight - pinned - tabsHeight).coerceAtLeast(0)
        val pagePlaceables = pageParts.map { it.measure(Constraints.fixed(width, pagesHeight)) }
        state.range = (headerHeight - pinned).coerceAtLeast(0).toFloat()
        layout(width, constraints.maxHeight) {
            val shift = state.offset.coerceIn(-state.range, 0f).roundToInt()
            headerPlaceables.forEach { it.place(0, shift) }
            pagePlaceables.forEach { it.place(0, headerHeight + tabsHeight + shift) }
            tabPlaceables.forEach { it.place(0, headerHeight + shift) }
        }
    }
}
