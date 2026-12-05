package io.rudione.chatone.presentation.components.channel.picker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.clear
import chatone.composeapp.generated.resources.follow_picker_nothing_found
import chatone.composeapp.generated.resources.search
import io.rudione.chatone.presentation.components.ChatoneDialogHeader
import io.rudione.chatone.presentation.components.ChatoneDialogPanel
import io.rudione.chatone.presentation.components.expressive.ExpressiveSearchField
import io.rudione.chatone.presentation.components.expressive.PillButton
import io.rudione.chatone.presentation.components.expressive.dialog.ExpressiveDialog
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ChannelPickerDialog(
    entries: List<ChannelPickerEntry>,
    limit: Int,
    title: String,
    emptyText: String,
    confirmLabel: @Composable (count: Int) -> String,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null
) {
    ExpressiveDialog(onDismissRequest = onDismiss) { dismiss ->
        val state = rememberChannelPickerState(entries, limit)
        val single = limit == 1
        ChatoneDialogPanel(Modifier.widthIn(max = PANEL_WIDTH).fillMaxWidth(PANEL_FRACTION)) {
            ChatoneDialogHeader(title = title, onClose = dismiss, subtitle = subtitle)
            if (state.searchable) {
                ExpressiveSearchField(
                    value = state.query,
                    onValueChange = state::updateQuery,
                    placeholder = stringResource(Res.string.search),
                    clearLabel = stringResource(Res.string.clear),
                    height = SEARCH_HEIGHT
                )
            }
            val visible = state.visible
            if (visible.isEmpty()) {
                PickerEmpty(if (state.query.isBlank()) emptyText else stringResource(Res.string.follow_picker_nothing_found))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(TILE_MIN),
                    modifier = Modifier.fillMaxWidth().heightIn(max = GRID_MAX_HEIGHT),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(visible, key = { _, entry -> entry.key }) { index, entry ->
                        Box(Modifier.animateItem(), contentAlignment = Alignment.Center) {
                            ChannelPickerTile(
                                entry = entry,
                                selected = state.isSelected(entry.key),
                                enabled = state.canPick(entry),
                                order = index,
                                onClick = {
                                    if (single) {
                                        onConfirm(listOf(entry.key))
                                        dismiss()
                                    } else {
                                        state.toggle(entry)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            if (!single) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    PillButton(
                        text = confirmLabel(state.selectedCount),
                        onClick = {
                            onConfirm(state.selected)
                            dismiss()
                        },
                        enabled = state.selectedCount > 0,
                        height = CONFIRM_HEIGHT
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerEmpty(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
    )
}

private const val PANEL_FRACTION = 0.92f
private val PANEL_WIDTH = 360.dp
private val TILE_MIN = 72.dp
private val GRID_MAX_HEIGHT = 296.dp
private val SEARCH_HEIGHT = 38.dp
private val CONFIRM_HEIGHT = 38.dp
