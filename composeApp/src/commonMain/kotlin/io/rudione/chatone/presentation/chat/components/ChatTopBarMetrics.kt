package io.rudione.chatone.presentation.chat.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.rudione.chatone.util.system.isDesktopPlatform

object ChatTopBarSizing {
    val defaultHeight: Int = if (isDesktopPlatform) 28 else 36
    val heightRange: IntRange = if (isDesktopPlatform) 24..64 else 28..64

    fun clamp(height: Int): Int = height.coerceIn(heightRange)
}

@Immutable
internal data class TopBarMetrics(
    val barHeight: Dp,
    val button: Dp,
    val icon: Dp,
    val macro: Dp,
    val macroIcon: Dp,
    val title: TextUnit,
    val clusterGap: Dp,
    val compact: Boolean
) {
    companion object {
        fun forHeight(height: Dp, compact: Boolean = isDesktopPlatform): TopBarMetrics =
            if (compact) desktop(height) else touch(height)

        private fun desktop(height: Dp): TopBarMetrics {
            val button = (height - 6.dp).coerceIn(18.dp, 40.dp)
            val macro = (button - 2.dp).coerceAtLeast(16.dp)
            return TopBarMetrics(
                barHeight = height,
                button = button,
                icon = button * 0.6f,
                macro = macro,
                macroIcon = macro * 0.62f,
                title = (height.value * 0.2f + 7.4f).coerceIn(12f, 16f).sp,
                clusterGap = 5.dp,
                compact = true
            )
        }

        private fun touch(height: Dp): TopBarMetrics {
            val button = (height - 6.dp).coerceIn(22.dp, 44.dp)
            val macro = (button - 4.dp).coerceAtLeast(18.dp)
            return TopBarMetrics(
                barHeight = height,
                button = button,
                icon = button * 0.54f,
                macro = macro,
                macroIcon = 14.dp,
                title = 14.sp,
                clusterGap = 4.dp,
                compact = false
            )
        }
    }
}
