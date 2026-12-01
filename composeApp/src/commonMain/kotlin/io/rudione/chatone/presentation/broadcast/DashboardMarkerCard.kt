package io.rudione.chatone.presentation.broadcast

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_marker_hint
import chatone.composeapp.generated.resources.stream_dashboard_marker_offline
import chatone.composeapp.generated.resources.stream_dashboard_marker_place
import chatone.composeapp.generated.resources.stream_dashboard_marker_placeholder
import chatone.composeapp.generated.resources.stream_dashboard_section_marker
import io.rudione.chatone.icons.lucide.BookmarkPlus
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.expressive.HelpHint
import io.rudione.chatone.presentation.components.expressive.PillButton
import io.rudione.chatone.presentation.components.expressive.PillTone
import io.rudione.chatone.presentation.components.workspace.SectionCard
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DashboardMarkerCard(
    state: StreamDashboardState,
    send: (StreamDashboardEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val live = state.live != null
    val title = stringResource(Res.string.stream_dashboard_section_marker)
    SectionCard(
        modifier = modifier,
        title = title,
        icon = Lucide.BookmarkPlus,
        trailing = { HelpHint(title = title, text = stringResource(Res.string.stream_dashboard_marker_hint), size = 24.dp) }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatoneTextField(
                value = state.markerText,
                onValueChange = { send(StreamDashboardEvent.EditMarker(it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(Res.string.stream_dashboard_marker_placeholder),
                enabled = live,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { send(StreamDashboardEvent.PlaceMarker) })
            )
            PillButton(
                text = stringResource(Res.string.stream_dashboard_marker_place),
                onClick = { send(StreamDashboardEvent.PlaceMarker) },
                modifier = Modifier.fillMaxWidth(),
                icon = Lucide.BookmarkPlus,
                tone = PillTone.Tonal,
                enabled = live && !state.markerBusy,
                loading = state.markerBusy,
                height = 38.dp
            )
            AnimatedVisibility(
                visible = !live,
                enter = fadeIn(tween(160)) + expandVertically(tween(180)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
            ) {
                Text(
                    stringResource(Res.string.stream_dashboard_marker_offline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
