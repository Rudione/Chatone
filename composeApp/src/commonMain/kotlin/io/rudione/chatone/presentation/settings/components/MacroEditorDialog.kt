package io.rudione.chatone.presentation.settings.components

import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.hotkey_conflict
import chatone.composeapp.generated.resources.macro_hotkey_hint
import chatone.composeapp.generated.resources.macro_hotkey_label
import chatone.composeapp.generated.resources.mod_add_step
import chatone.composeapp.generated.resources.mod_edit_macro
import chatone.composeapp.generated.resources.mod_macro_name
import chatone.composeapp.generated.resources.mod_no_steps_yet
import chatone.composeapp.generated.resources.mod_save_macro
import chatone.composeapp.generated.resources.mod_step_count
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import io.rudione.chatone.icons.material.Icons
import io.rudione.chatone.icons.material.filled.Add
import io.rudione.chatone.icons.material.filled.KeyboardArrowDown
import io.rudione.chatone.icons.material.filled.KeyboardArrowUp
import io.rudione.chatone.icons.material.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.rudione.chatone.domain.model.Macro
import io.rudione.chatone.domain.model.MacroStep
import io.rudione.chatone.presentation.components.ChatoneButton
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.ChatoneDialogHeader
import io.rudione.chatone.presentation.components.ChatoneDialogPanel
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.ChatoneListItem
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.rows.HotkeyCaptureField
import io.rudione.chatone.util.platform.rememberInputCapabilities

@Composable
fun MacroEditorDialog(
    macro: Macro,
    onSave: (Macro) -> Unit,
    onDismiss: () -> Unit,
    hotkeyConflict: (String) -> String? = { null }
) {
    val keyboard = rememberInputCapabilities().hardwareKeyboard
    var hotkey by remember(macro.id) { mutableStateOf(macro.hotkey) }
    var steps by remember(macro.id) { mutableStateOf(macro.steps) }
    var macroName by remember(macro.id) { mutableStateOf(macro.name) }
    var macroIcon by remember(macro.id) { mutableStateOf(macro.icon) }
    var showIconPicker by remember { mutableStateOf(false) }
    var showAddStep by remember { mutableStateOf(false) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ChatoneDialogPanel(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
        ) {
            ChatoneDialogHeader(
                title = stringResource(Res.string.mod_edit_macro),
                subtitle = stringResource(Res.string.mod_step_count, steps.size),
                onClose = onDismiss
            )
            ChatoneTextField(
                value = macroName,
                onValueChange = { macroName = it },
                label = stringResource(Res.string.mod_macro_name),
                singleLine = true,
                leading = {
                    MacroIconTile(
                        icon = macroIcon,
                        onClick = { showIconPicker = !showIconPicker },
                        size = 24.dp,
                        selected = showIconPicker
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            AnimatedVisibility(visible = showIconPicker) {
                MacroIconPicker(selected = macroIcon, onSelect = { macroIcon = it })
            }
            if (keyboard) {
                MacroHotkeyRow(
                    hotkey = hotkey,
                    conflict = hotkey.takeIf { it.isNotBlank() }?.let(hotkeyConflict),
                    onChange = { hotkey = it }
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (steps.isEmpty()) {
                    item(contentType = "empty") {
                        Text(
                            stringResource(Res.string.mod_no_steps_yet),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                        )
                    }
                }
                itemsIndexed(steps, contentType = { _, _ -> "step" }) { index, step ->
                    MacroStepRow(
                        step = step,
                        index = index,
                        isFirst = index == 0,
                        isLast = index == steps.lastIndex,
                        onEdit = { editingStepIndex = index },
                        onMoveUp = {
                            if (index > 0) steps =
                                steps.toMutableList().apply { add(index - 1, removeAt(index)) }
                        },
                        onMoveDown = {
                            if (index < steps.lastIndex) {
                                steps =
                                    steps.toMutableList().apply { add(index + 1, removeAt(index)) }
                            }
                        },
                        onDelete = { steps = steps.filterIndexed { i, _ -> i != index } }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatoneButton(
                    text = stringResource(Res.string.mod_add_step),
                    onClick = { showAddStep = true },
                    tone = ChatoneButtonTone.Neutral,
                    icon = Icons.Filled.Add,
                    modifier = Modifier.weight(1f)
                )
                ChatoneButton(
                    text = stringResource(Res.string.mod_save_macro),
                    onClick = {
                        onSave(
                            macro.copy(
                                name = macroName.trim().ifBlank { macro.name },
                                icon = macroIcon,
                                steps = steps,
                                hotkey = hotkey
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showAddStep) {
        MacroStepDialog(
            initialStep = null,
            onConfirm = { step ->
                steps = steps + step
                showAddStep = false
            },
            onDismiss = { showAddStep = false }
        )
    }

    editingStepIndex?.let { index ->
        steps.getOrNull(index)?.let { step ->
            MacroStepDialog(
                initialStep = step,
                onConfirm = { updated ->
                    steps = steps.toMutableList().apply { set(index, updated) }
                    editingStepIndex = null
                },
                onDismiss = { editingStepIndex = null }
            )
        }
    }
}

@Composable
private fun MacroStepRow(
    step: MacroStep,
    index: Int,
    isFirst: Boolean,
    isLast: Boolean,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    ChatoneListItem(
        onClick = onEdit,
        leading = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 14.dp)
                )
                MacroStepBadge(MacroStepKind.of(step))
            }
        },
        trailing = {
            ChatoneIconButton(
                onClick = onMoveUp,
                enabled = !isFirst,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
            ChatoneIconButton(
                onClick = onMoveDown,
                enabled = !isLast,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
            ChatoneIconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    ) {
        Text(
            macroStepDescription(step),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MacroHotkeyRow(
    hotkey: String,
    conflict: String?,
    onChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.macro_hotkey_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                conflict?.let { stringResource(Res.string.hotkey_conflict, it) }
                    ?: stringResource(Res.string.macro_hotkey_hint),
                style = MaterialTheme.typography.bodySmall,
                color = if (conflict != null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HotkeyCaptureField(
            currentHotkey = hotkey,
            requireModifier = true,
            onHotkeyChanged = onChange
        )
    }
}
