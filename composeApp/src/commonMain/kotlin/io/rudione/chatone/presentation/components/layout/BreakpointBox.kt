package io.rudione.chatone.presentation.components.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Dp

@Stable
class MeasuredWidth internal constructor() {
    var value: Dp = Dp.Unspecified
        internal set
}

@Composable
fun <T> BreakpointBox(
    bucketOf: (width: Dp, previous: T?, previousWidth: Dp) -> T,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    propagateMinConstraints: Boolean = false,
    content: @Composable BoxScope.(bucket: T, width: MeasuredWidth) -> Unit
) {
    val latestContent = rememberUpdatedState(content)
    val latestBucketOf = rememberUpdatedState(bucketOf)
    val latestAlignment = rememberUpdatedState(contentAlignment)
    val latestPropagate = rememberUpdatedState(propagateMinConstraints)
    val slot = remember { BreakpointSlot<T>() }
    SubcomposeLayout(modifier) { constraints ->
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth.toDp() else Dp.Infinity
        val previousWidth = slot.width.value
        slot.width.value = width
        val body = slot.bodyFor(latestBucketOf.value(width, slot.bucket, previousWidth)) { bucket ->
            boxBody(bucket, slot.width, latestContent, latestAlignment, latestPropagate)
        }
        val placeables = subcompose(Unit, body).map { it.measure(constraints) }
        val layoutWidth = (placeables.maxOfOrNull { it.width } ?: 0).coerceIn(
            constraints.minWidth,
            constraints.maxWidth
        )
        val layoutHeight = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(
            constraints.minHeight,
            constraints.maxHeight
        )
        layout(layoutWidth, layoutHeight) {
            placeables.forEach { it.place(0, 0) }
        }
    }
}

private fun <T> boxBody(
    bucket: T,
    width: MeasuredWidth,
    content: State<@Composable BoxScope.(T, MeasuredWidth) -> Unit>,
    alignment: State<Alignment>,
    propagate: State<Boolean>
): @Composable () -> Unit = {
    Box(contentAlignment = alignment.value, propagateMinConstraints = propagate.value) {
        content.value(this, bucket, width)
    }
}

private class BreakpointSlot<T> {
    val width = MeasuredWidth()
    var bucket: T? = null
        private set
    private var body: (@Composable () -> Unit)? = null

    fun bodyFor(next: T, build: (T) -> @Composable () -> Unit): @Composable () -> Unit {
        val current = body
        if (current != null && bucket == next) return current
        bucket = next
        return build(next).also { body = it }
    }
}
