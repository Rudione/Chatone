package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.model.ChannelFolder
import io.rudione.chatone.icons.lucide.Folder
import io.rudione.chatone.icons.lucide.FolderOpen
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.chat.components.LiquidGlassRichTooltipBox
import io.rudione.chatone.presentation.components.tactilePress
import io.rudione.chatone.presentation.main.components.sidebar.parseFolderColor
import kotlin.math.roundToInt

@Composable
internal fun MiniRailFolderItem(folder: ChannelFolder, metrics: MiniRailMetrics, onToggle: () -> Unit) {
    val tint = remember(folder.color) { parseFolderColor(folder.color) }
    val corner by animateFloatAsState(
        targetValue = if (folder.isExpanded) OPEN_CORNER else CLOSED_CORNER,
        animationSpec = spring(dampingRatio = MORPH_DAMPING, stiffness = Spring.StiffnessMediumLow),
        label = "folderCorner"
    )
    val shape = RoundedCornerShape(percent = corner.roundToInt())
    val interaction = remember { MutableInteractionSource() }
    LiquidGlassRichTooltipBox(
        tooltipContent = { Text(folder.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface) },
        enabled = !metrics.touch
    ) {
        Box(
            modifier = Modifier
                .size(metrics.cell)
                .tactilePress(interaction, pressedScale = PRESSED_SCALE)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(metrics.avatar)
                    .clip(shape)
                    .background(tint.copy(alpha = if (folder.isExpanded) OPEN_FILL else CLOSED_FILL))
                    .border(BORDER, tint.copy(alpha = BORDER_ALPHA), shape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (folder.isExpanded) Lucide.FolderOpen else Lucide.Folder,
                    contentDescription = folder.name,
                    tint = tint,
                    modifier = Modifier.size(metrics.icon * ICON_RATIO)
                )
            }
        }
    }
}


private const val OPEN_CORNER = 30f
private const val CLOSED_CORNER = 50f
private const val MORPH_DAMPING = 0.55f
private const val PRESSED_SCALE = 0.86f
private const val OPEN_FILL = 0.3f
private const val CLOSED_FILL = 0.16f
private const val BORDER_ALPHA = 0.6f
private const val ICON_RATIO = 0.85f
private val BORDER = 1.dp
