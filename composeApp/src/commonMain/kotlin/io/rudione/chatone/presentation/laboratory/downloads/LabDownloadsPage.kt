package io.rudione.chatone.presentation.laboratory.downloads

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.cancel
import chatone.composeapp.generated.resources.lab_downloads_all
import chatone.composeapp.generated.resources.lab_downloads_any_date
import chatone.composeapp.generated.resources.lab_downloads_clips
import chatone.composeapp.generated.resources.lab_downloads_delete
import chatone.composeapp.generated.resources.lab_downloads_delete_text
import chatone.composeapp.generated.resources.lab_downloads_delete_title
import chatone.composeapp.generated.resources.lab_downloads_empty_hint
import chatone.composeapp.generated.resources.lab_downloads_empty_title
import chatone.composeapp.generated.resources.lab_downloads_nothing_here
import chatone.composeapp.generated.resources.lab_downloads_streams
import chatone.composeapp.generated.resources.lab_downloads_total
import io.rudione.chatone.domain.download.DownloadKindFilter
import io.rudione.chatone.icons.lucide.Download
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.ChatoneChip
import io.rudione.chatone.presentation.components.rememberScopedViewModelStoreOwner
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.media.byteSizeText
import io.rudione.chatone.presentation.profile.PageNavigator
import io.rudione.chatone.presentation.profile.formatDay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

@Composable
internal fun LabDownloadsPage(modifier: Modifier = Modifier) {
    val owner = rememberScopedViewModelStoreOwner()
    val viewModel: LabDownloadsViewModel = koinViewModel(viewModelStoreOwner = owner)
    val state by viewModel.state.collectAsState()
    val navigator = koinInject<PageNavigator>()
    val send: (LabDownloadsEvent) -> Unit = viewModel::sendEvent
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is LabDownloadsEffect.Open -> navigator.openDownload(effect.id)
            }
        }
    }
    if (!state.hasAny) {
        EmptyState(
            icon = Lucide.Download,
            title = stringResource(Res.string.lab_downloads_empty_title),
            hint = stringResource(Res.string.lab_downloads_empty_hint),
            modifier = modifier.fillMaxSize()
        )
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "filters") { Filters(state, send) }
        if (state.visible.isEmpty()) {
            item(key = "nothing") {
                Text(
                    stringResource(Res.string.lab_downloads_nothing_here),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        items(state.visible, key = { it.id }) { download ->
            LabDownloadCard(download, send, Modifier.animateItem())
        }
    }
    if (state.confirmDelete != null) {
        AlertDialog(
            onDismissRequest = { send(LabDownloadsEvent.DismissDelete) },
            title = { Text(stringResource(Res.string.lab_downloads_delete_title)) },
            text = { Text(stringResource(Res.string.lab_downloads_delete_text)) },
            confirmButton = {
                TextButton(onClick = { send(LabDownloadsEvent.ConfirmDelete) }) {
                    Text(stringResource(Res.string.lab_downloads_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { send(LabDownloadsEvent.DismissDelete) }) { Text(stringResource(Res.string.cancel)) } }
        )
    }
}

@Composable
private fun Filters(state: LabDownloadsState, send: (LabDownloadsEvent) -> Unit) {
    val today = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.lab_downloads_total, byteSizeText(state.totalBytes)),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DownloadKindFilter.entries.forEach { kind ->
                val count = state.counts[kind] ?: 0
                ChatoneChip("${kindLabel(kind)} · $count", { send(LabDownloadsEvent.SelectKind(kind)) }, selected = state.kind == kind)
            }
        }
        if (state.days.size > 1) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChatoneChip(stringResource(Res.string.lab_downloads_any_date), { send(LabDownloadsEvent.SelectDay(null)) }, selected = state.day == null)
                state.days.forEach { day ->
                    ChatoneChip(dayLabel(day, today), { send(LabDownloadsEvent.SelectDay(day)) }, selected = state.day == day)
                }
            }
        }
    }
}

@Composable
private fun kindLabel(kind: DownloadKindFilter): String = stringResource(
    when (kind) {
        DownloadKindFilter.ALL -> Res.string.lab_downloads_all
        DownloadKindFilter.STREAMS -> Res.string.lab_downloads_streams
        DownloadKindFilter.CLIPS -> Res.string.lab_downloads_clips
    }
)

internal fun dayLabel(day: LocalDate, today: LocalDate): String =
    if (day.year == today.year) formatDay(day).substringBeforeLast('.') else formatDay(day)
