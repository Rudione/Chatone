package io.rudione.chatone.presentation.unban

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.unban_status_acknowledged
import chatone.composeapp.generated.resources.unban_status_approved
import chatone.composeapp.generated.resources.unban_status_canceled
import chatone.composeapp.generated.resources.unban_status_denied
import io.rudione.chatone.domain.unban.UnbanRequestStatus
import io.rudione.chatone.presentation.components.workspace.WorkspaceSuccess
import org.jetbrains.compose.resources.StringResource

internal val UnbanApproved: Color = WorkspaceSuccess

@Composable
internal fun statusColor(status: UnbanRequestStatus): Color = when (status) {
    UnbanRequestStatus.PENDING -> MaterialTheme.colorScheme.primary
    UnbanRequestStatus.APPROVED -> UnbanApproved
    UnbanRequestStatus.DENIED -> MaterialTheme.colorScheme.error
    UnbanRequestStatus.ACKNOWLEDGED, UnbanRequestStatus.CANCELED -> MaterialTheme.colorScheme.outline
}

internal fun statusLabel(status: UnbanRequestStatus): StringResource? = when (status) {
    UnbanRequestStatus.PENDING -> null
    UnbanRequestStatus.APPROVED -> Res.string.unban_status_approved
    UnbanRequestStatus.DENIED -> Res.string.unban_status_denied
    UnbanRequestStatus.ACKNOWLEDGED -> Res.string.unban_status_acknowledged
    UnbanRequestStatus.CANCELED -> Res.string.unban_status_canceled
}
