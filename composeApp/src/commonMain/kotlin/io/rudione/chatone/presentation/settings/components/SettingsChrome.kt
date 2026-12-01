package io.rudione.chatone.presentation.settings.components

import io.rudione.chatone.presentation.components.SettingsPanelTitle
import io.rudione.chatone.presentation.components.settingsReveal
import io.rudione.chatone.presentation.components.settingsPanel
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.close
import chatone.composeapp.generated.resources.settings_pin_window
import chatone.composeapp.generated.resources.settings_unpin_window
import org.jetbrains.compose.resources.stringResource
import io.rudione.chatone.presentation.settings.settingsAnchor
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import io.rudione.chatone.presentation.chat.components.LiquidGlassTooltipBox
import io.rudione.chatone.presentation.theme.ChatoneIndication
import io.rudione.chatone.presentation.window.windowDragArea
import io.rudione.chatone.presentation.components.rows.HighlightedSettingsText
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Pin
import io.rudione.chatone.icons.lucide.PinOff
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.util.system.isDesktopPlatform
import androidx.compose.ui.graphics.vector.ImageVector

@Composable
internal fun SettingsSurface(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .settingsCard()
            .padding(contentPadding)
    ) {
        content()
    }
}

@Composable
internal fun Modifier.settingsCard(seed: String? = null): Modifier = settingsPanel(seed)

@Composable
internal fun SettingsGroup(title: String? = null, help: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = (if (title != null) Modifier.settingsAnchor(title) else Modifier).fillMaxWidth().settingsReveal()) {
        if (title != null) SettingsPanelTitle(title, help)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .settingsPanel(title)
                .padding(vertical = 4.dp),
            content = content
        )
        Spacer(Modifier.height(if (isDesktopPlatform) 6.dp else 10.dp))
    }
}

@Composable
internal fun SettingsPaneHeader(
    isPinned: Boolean?,
    onTogglePin: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .windowDragArea()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isPinned != null) {
            SettingsPaneIcon(
                icon = if (isPinned) Lucide.PinOff else Lucide.Pin,
                label = if (isPinned) stringResource(Res.string.settings_unpin_window) else stringResource(Res.string.settings_pin_window),
                tint = if (isPinned) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                onClick = onTogglePin
            )
        }
        SettingsPaneIcon(
            icon = Lucide.X,
            label = stringResource(Res.string.close),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onClose
        )
    }
}

@Composable
private fun SettingsPaneIcon(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    LiquidGlassTooltipBox(tooltip = label) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ChatoneIndication,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        }
    }
}

private val TwoColumnBreakpoint = 700.dp
private val ColumnGap = 10.dp

@Composable
internal fun SettingsPair(
    first: @Composable () -> Unit,
    second: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (second == null) {
        Box(modifier = modifier.fillMaxWidth()) { first() }
        return
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= TwoColumnBreakpoint) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ColumnGap),
                verticalAlignment = Alignment.Top
            ) {
                Box(modifier = Modifier.weight(1f)) { first() }
                Box(modifier = Modifier.weight(1f)) { second() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ColumnGap)
            ) {
                first()
                second()
            }
        }
    }
}

@Composable
internal fun <T> SettingsGrid(
    items: List<T>,
    minCellWidth: Dp,
    modifier: Modifier = Modifier,
    spacing: Dp = 6.dp,
    cell: @Composable (T) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = ((maxWidth + spacing) / (minCellWidth + spacing)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            items.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { item -> Box(modifier = Modifier.weight(1f)) { cell(item) } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
