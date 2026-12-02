package io.rudione.chatone.presentation.components.rows

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.rudione.chatone.icons.lucide.ChevronsUpDown
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.ChatoneSwitch
import io.rudione.chatone.presentation.components.SettingsCheckbox

@Composable
fun SettingsToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null
) {
    if (SettingsMetrics.compact) {
        SettingsCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            size = SettingsMetrics.checkbox,
            enabled = enabled,
            interactionSource = interactionSource
        )
    } else {
        ChatoneSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            interactionSource = interactionSource
        )
    }
}

@Composable
internal fun SettingsSelectValue(value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .heightIn(min = SettingsMetrics.fieldHeight)
            .widthIn(max = SELECT_MAX_WIDTH)
            .clip(SettingsMetrics.fieldShape)
            .background(scheme.onSurface.copy(alpha = 0.06f))
            .border(1.dp, scheme.onSurface.copy(alpha = 0.09f), SettingsMetrics.fieldShape)
            .padding(start = 9.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HighlightedSettingsText(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(Lucide.ChevronsUpDown, null, Modifier.size(12.dp), tint = scheme.onSurfaceVariant)
    }
}

private val SELECT_MAX_WIDTH = 220.dp
