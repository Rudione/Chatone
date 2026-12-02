package io.rudione.chatone.presentation.components.rows

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.rudione.chatone.presentation.components.ChatoneFieldMetrics
import io.rudione.chatone.presentation.components.LocalChatoneFieldMetrics
import io.rudione.chatone.util.system.isDesktopPlatform

internal object SettingsMetrics {
    val compact: Boolean = isDesktopPlatform
    val rowHorizontal: Dp = if (compact) 10.dp else 16.dp
    val rowVertical: Dp = if (compact) 3.dp else 9.dp
    val rowMinHeight: Dp = if (compact) 30.dp else 52.dp
    val rowInset: Dp = if (compact) 4.dp else 5.dp
    val rowInsetVertical: Dp = if (compact) 1.dp else 2.dp
    val rowShape = RoundedCornerShape(if (compact) 8.dp else 18.dp)
    val controlGap: Dp = if (compact) 8.dp else 12.dp
    val buttonHeight: Dp = if (compact) 28.dp else 40.dp
    val fieldHeight: Dp = if (compact) 26.dp else 40.dp
    val fieldShape = RoundedCornerShape(if (compact) 7.dp else 12.dp)
    val icon: Dp = if (compact) 15.dp else 18.dp
    val helpHint: Dp = if (compact) 20.dp else 28.dp
    val panelGap: Dp = if (compact) 8.dp else 10.dp
    val cardPadding: Dp = if (compact) 10.dp else 14.dp
    val cardSpacing: Dp = if (compact) 6.dp else 8.dp
    val checkbox: Dp = 16.dp
    val sliderWidth: Dp = 156.dp
    val sliderTrack: Dp = if (compact) 3.dp else 4.dp
    val sliderKnob: Dp = if (compact) 12.dp else 16.dp
}

@Composable
internal fun SettingsTypographyScope(content: @Composable () -> Unit) {
    if (!SettingsMetrics.compact) {
        content()
        return
    }
    val base = MaterialTheme.typography
    val compact = remember(base) { base.compactSettings() }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = compact
    ) {
        CompositionLocalProvider(LocalChatoneFieldMetrics provides ChatoneFieldMetrics.Compact, content = content)
    }
}

private fun Typography.compactSettings(): Typography = copy(
    displayLarge = displayLarge.sized(28.sp, 34.sp),
    displayMedium = displayMedium.sized(26.sp, 32.sp),
    displaySmall = displaySmall.sized(24.sp, 30.sp),
    headlineLarge = headlineLarge.sized(22.sp, 28.sp),
    headlineMedium = headlineMedium.sized(20.sp, 26.sp),
    headlineSmall = headlineSmall.sized(18.sp, 24.sp),
    titleLarge = titleLarge.sized(16.sp, 22.sp),
    titleMedium = titleMedium.sized(14.sp, 19.sp),
    titleSmall = titleSmall.sized(13.sp, 18.sp),
    bodyLarge = bodyLarge.sized(13.5.sp, 19.sp),
    bodyMedium = bodyMedium.sized(13.sp, 18.sp),
    bodySmall = bodySmall.sized(11.5.sp, 15.5.sp),
    labelLarge = labelLarge.sized(12.5.sp, 17.sp),
    labelMedium = labelMedium.sized(11.5.sp, 15.sp),
    labelSmall = labelSmall.sized(10.5.sp, 14.sp)
)

private fun TextStyle.sized(size: TextUnit, line: TextUnit): TextStyle =
    copy(fontSize = size, lineHeight = line, letterSpacing = 0.sp)
