package io.rudione.chatone.presentation.components.expressive.fab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun ExpressiveFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<FabMenuItem>,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    fabSize: Dp = ExpressiveFabDefaults.Size,
    itemGap: Dp = 8.dp
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Bottom
    ) {
        items.forEachIndexed { index, item ->
            key(item.key) {
                FabMenuEntry(
                    item = item,
                    expanded = expanded,
                    order = items.lastIndex - index,
                    gap = itemGap,
                    onClick = {
                        onExpandedChange(false)
                        item.onClick()
                    }
                )
            }
        }
        ExpressiveToggleFab(
            checked = expanded,
            onCheckedChange = onExpandedChange,
            icon = icon,
            contentDescription = contentDescription,
            size = fabSize
        )
    }
}
