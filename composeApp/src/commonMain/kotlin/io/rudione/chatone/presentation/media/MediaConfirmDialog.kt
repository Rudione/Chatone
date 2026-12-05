package io.rudione.chatone.presentation.media

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.media_ban_curator
import chatone.composeapp.generated.resources.media_ban_curator_confirm
import chatone.composeapp.generated.resources.media_cancel
import chatone.composeapp.generated.resources.media_confirm
import chatone.composeapp.generated.resources.media_delete_clip
import chatone.composeapp.generated.resources.media_delete_clip_confirm
import org.jetbrains.compose.resources.stringResource

internal enum class PendingAction { DELETE, BAN }

@Composable
internal fun MediaConfirmDialog(
    action: PendingAction?,
    curatorName: String,
    onDismiss: () -> Unit,
    onConfirm: (PendingAction) -> Unit
) {
    if (action == null) return
    val delete = action == PendingAction.DELETE
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (delete) Res.string.media_delete_clip else Res.string.media_ban_curator)) },
        text = {
            Text(
                if (delete) stringResource(Res.string.media_delete_clip_confirm)
                else stringResource(Res.string.media_ban_curator_confirm, curatorName)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(action) }) {
                Text(stringResource(Res.string.media_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.media_cancel)) } }
    )
}
