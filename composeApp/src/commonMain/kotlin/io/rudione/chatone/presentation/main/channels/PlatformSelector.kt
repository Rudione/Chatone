package io.rudione.chatone.presentation.main.channels

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformDescriptor
import io.rudione.chatone.presentation.components.platform.PlatformMark

@Composable
internal fun PlatformSelector(
    platforms: List<PlatformDescriptor>,
    selected: PlatformId,
    onSelect: (PlatformId) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        platforms.forEach { platform ->
            PlatformPill(
                platform = platform,
                selected = platform.id == selected,
                onClick = { onSelect(platform.id) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PlatformPill(
    platform: PlatformDescriptor,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brand = Color(platform.brandColor)
    val shape = RoundedCornerShape(50)
    val container by animateColorAsState(
        if (selected) brand.copy(alpha = 0.16f) else Color.Transparent,
        tween(180),
        label = "platformPillContainer"
    )
    val outline by animateColorAsState(
        if (selected) brand.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
        tween(180),
        label = "platformPillOutline"
    )
    val label by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(180),
        label = "platformPillLabel"
    )
    Row(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(1.dp, outline, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        PlatformMark(platform.id, size = 14.dp, tint = if (selected) brand else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(
            platform.displayName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = label,
            maxLines = 1
        )
    }
}
