package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.rudione.chatone.util.system.isDesktopPlatform

@Immutable
internal data class MiniRailMetrics(
    val height: Dp,
    val cell: Dp,
    val avatar: Dp,
    val icon: Dp,
    val gap: Dp,
    val maxStripWidth: Dp,
    val touch: Boolean
) {
    companion object {
        val Desktop = MiniRailMetrics(26.dp, 22.dp, 18.dp, 13.dp, 2.dp, 300.dp, touch = false)
        val Touch = MiniRailMetrics(34.dp, 30.dp, 24.dp, 17.dp, 3.dp, 360.dp, touch = true)

        fun current(): MiniRailMetrics = if (isDesktopPlatform) Desktop else Touch
    }
}
