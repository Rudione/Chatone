package io.rudione.chatone.presentation.components.rows

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.chat.components.LiquidGlassTooltipBox
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.presentation.settings.settingsAnchor

@Composable
fun SettingsChipRow(
    title: String,
    help: String? = null,
    chips: @Composable RowScope.() -> Unit
) {
    SettingsRowFrame(anchor = title) {
        SettingsRowTitle(title, help)
        Spacer(Modifier.width(SettingsMetrics.controlGap))
        Row(
            modifier = Modifier
                .clip(ChipGroupShape)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = GROUP_BORDER_ALPHA), ChipGroupShape)
                .padding(ChipGroupInset),
            horizontalArrangement = Arrangement.spacedBy(ChipGap),
            verticalAlignment = Alignment.CenterVertically,
            content = chips
        )
    }
}

@Composable
fun SettingsToggleChip(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    glyph: @Composable (tint: Color) -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        when {
            checked -> scheme.primary.copy(alpha = CHECKED_FILL)
            hovered -> scheme.onSurface.copy(alpha = HOVER_FILL)
            else -> Color.Transparent
        },
        tween(FADE_MS),
        label = "chipFill"
    )
    val tint by animateColorAsState(
        when {
            checked -> scheme.primary
            hovered -> scheme.onSurface
            else -> scheme.onSurfaceVariant
        },
        tween(FADE_MS),
        label = "chipTint"
    )
    LiquidGlassTooltipBox(tooltip = label) {
        Box(
            modifier = Modifier
                .settingsAnchor(label)
                .size(width = ChipWidth, height = ChipHeight)
                .tactilePress(source, pressedScale = 0.88f)
                .clip(ChipShape)
                .drawBehind { drawRect(fill) }
                .toggleable(
                    value = checked,
                    interactionSource = source,
                    indication = null,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange
                )
                .semantics { contentDescription = label }
                .pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center
        ) {
            glyph(tint)
        }
    }
}

private val ChipWidth = if (SettingsMetrics.compact) 30.dp else 44.dp
private val ChipHeight = if (SettingsMetrics.compact) 22.dp else 34.dp
private val ChipShape = RoundedCornerShape(if (SettingsMetrics.compact) 5.dp else 10.dp)
private val ChipGroupShape = RoundedCornerShape(if (SettingsMetrics.compact) 8.dp else 13.dp)
private val ChipGroupInset = 2.dp
private val ChipGap = 2.dp
private const val GROUP_BORDER_ALPHA = 0.1f
private const val CHECKED_FILL = 0.18f
private const val HOVER_FILL = 0.07f
private const val FADE_MS = 140
