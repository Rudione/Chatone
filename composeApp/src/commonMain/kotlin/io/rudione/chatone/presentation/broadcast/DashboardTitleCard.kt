package io.rudione.chatone.presentation.broadcast

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_section_title
import chatone.composeapp.generated.resources.stream_dashboard_title_empty
import chatone.composeapp.generated.resources.stream_dashboard_title_placeholder
import io.rudione.chatone.domain.broadcast.BroadcastRules
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Type
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.workspace.SectionCard
import org.jetbrains.compose.resources.stringResource

private const val TITLE_WARN_FROM = 120

@Composable
internal fun DashboardTitleCard(
    title: String,
    changed: Boolean,
    send: (StreamDashboardEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val empty = title.isBlank()
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.stream_dashboard_section_title),
        icon = Lucide.Type,
        trailing = { ChangedMark(changed) }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            ChatoneTextField(
                value = title,
                onValueChange = { send(StreamDashboardEvent.EditTitle(it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(Res.string.stream_dashboard_title_placeholder),
                isError = empty,
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyLarge
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp, start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { EmptyTitleHint(empty) }
                TitleCounter(title.length)
            }
        }
    }
}

@Composable
private fun EmptyTitleHint(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + expandVertically(tween(180)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
    ) {
        Text(
            stringResource(Res.string.stream_dashboard_title_empty),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun TitleCounter(length: Int) {
    val scheme = MaterialTheme.colorScheme
    val tint by animateColorAsState(
        when {
            length >= BroadcastRules.MAX_TITLE -> scheme.error
            length >= TITLE_WARN_FROM -> scheme.tertiary
            else -> scheme.onSurfaceVariant.copy(alpha = 0.7f)
        },
        tween(180),
        label = "titleCounter"
    )
    Text(
        "$length / ${BroadcastRules.MAX_TITLE}",
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = tint
    )
}
